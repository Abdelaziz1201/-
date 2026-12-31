const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const PASSENGER_UID = "passenger_123";
const DRIVER_UID = "driver_456";
const OTHER_UID = "other_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write rideRequests or users", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("rideRequests").where("status", "==", "OPEN").get());
  await assertFails(unauthDb.collection("users").doc(DRIVER_UID).get());
});

test("User profile and private PII isolation", async () => {
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    driverDb.collection("users").doc(DRIVER_UID).set({
      userId: DRIVER_UID,
      displayName: "أحمد الناظوري",
      role: "DRIVER",
      taxiType: "PETIT",
      taxiNumber: "142",
      online: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Other user cannot read driver profile or private info
  await assertFails(otherDb.collection("users").doc(DRIVER_UID).get());

  // Private PII doc
  await assertSucceeds(
    driverDb.collection("users").doc(DRIVER_UID).collection("private").doc("info").set({
      userId: DRIVER_UID,
      phone: "+212600000000",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    otherDb.collection("users").doc(DRIVER_UID).collection("private").doc("info").get()
  );

  // Future timestamp rejected
  await assertFails(
    driverDb.collection("users").doc(DRIVER_UID).update({
      online: false,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Manual street-hail trips are owner-scoped", async () => {
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    driverDb.collection("users").doc(DRIVER_UID).collection("manualTrips").doc("trip_1").set({
      userId: DRIVER_UID,
      pickup: "ساحة التحرير",
      dropoff: "حي المطار",
      fareDh: 15,
      taxiType: "PETIT",
      passengersCount: 2,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    driverDb.collection("users").doc(DRIVER_UID).collection("manualTrips").get()
  );
  await assertFails(
    otherDb.collection("users").doc(DRIVER_UID).collection("manualTrips").get()
  );
  // Petit Taxi below minimum fare (9 DH) must be rejected
  await assertFails(
    driverDb.collection("users").doc(DRIVER_UID).collection("manualTrips").doc("trip_low").set({
      userId: DRIVER_UID,
      pickup: "ساحة التحرير",
      dropoff: "حي المطار",
      fareDh: 8,
      taxiType: "PETIT",
      passengersCount: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Full ride request & bidding lifecycle", async () => {
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const now = new Date(Date.now() - 3000);

  // Passenger posts OPEN ride
  await assertSucceeds(
    passengerDb.collection("rideRequests").doc("ride_1").set({
      passengerId: PASSENGER_UID,
      passengerName: "كريم",
      pickupArea: "كورنيش الناظور",
      dropoffArea: "حي المطار",
      pickupKey: "CORNICHE",
      dropoffKey: "HAY_EL_MATAR",
      taxiType: "PETIT",
      passengersCount: 1,
      offeredFareDh: 15,
      distanceKm: 3.4,
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unfiltered list fails
  await assertFails(driverDb.collection("rideRequests").get());
  // Aligned OPEN query succeeds
  await assertSucceeds(driverDb.collection("rideRequests").where("status", "==", "OPEN").get());

  // Reject ghost field on create
  await assertFails(
    passengerDb.collection("rideRequests").doc("ride_ghost").set({
      id: "ride_ghost",
      passengerId: PASSENGER_UID,
      passengerName: "كريم",
      pickupArea: "كورنيش الناظور",
      dropoffArea: "حي المطار",
      pickupKey: "CORNICHE",
      dropoffKey: "HAY_EL_MATAR",
      taxiType: "PETIT",
      passengersCount: 1,
      offeredFareDh: 15,
      distanceKm: 3.4,
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Driver places counter-offer bid
  const bidId = `ride_1_${DRIVER_UID}`;
  await assertSucceeds(
    driverDb.collection("rideBids").doc(bidId).set({
      rideId: "ride_1",
      passengerId: PASSENGER_UID,
      driverId: DRIVER_UID,
      driverName: "أحمد",
      taxiType: "PETIT",
      taxiNumber: "142",
      bidFareDh: 20,
      etaMinutes: 4,
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Third user cannot read the bid
  await assertFails(otherDb.collection("rideBids").doc(bidId).get());

  // Passenger queries bids for ride_1 and accepts
  await assertSucceeds(
    passengerDb.collection("rideBids")
      .where("rideId", "==", "ride_1")
      .where("passengerId", "==", PASSENGER_UID)
      .get()
  );

  await assertSucceeds(
    passengerDb.collection("rideRequests").doc("ride_1").update({
      status: "ACCEPTED",
      assignedDriverId: DRIVER_UID,
      assignedDriverName: "أحمد",
      assignedTaxiNumber: "142",
      agreedFareDh: 20,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Other driver cannot modify accepted ride
  await assertFails(
    otherDb.collection("rideRequests").doc("ride_1").update({
      status: "IN_PROGRESS",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Assigned driver progresses ride to COMPLETED
  await assertSucceeds(
    driverDb.collection("rideRequests").doc("ride_1").update({
      status: "IN_PROGRESS",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  // Assigned driver streams live GPS coordinates during active ride
  await assertSucceeds(
    driverDb.collection("rideRequests").doc("ride_1").update({
      driverLat: 35.1712,
      driverLng: -2.9325,
      updatedAt: new Date(Date.now() - 350),
    })
  );
  // Other user cannot spoof driver coordinates
  await assertFails(
    otherDb.collection("rideRequests").doc("ride_1").update({
      driverLat: 35.1700,
      driverLng: -2.9300,
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(
    driverDb.collection("rideRequests").doc("ride_1").update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Terminal state lock prevents further updates
  await assertFails(
    driverDb.collection("rideRequests").doc("ride_1").update({
      status: "CANCELLED",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Participant-only live chat messages during active rides", async () => {
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    passengerDb.collection("rideRequests").doc("ride_chat").set({
      passengerId: PASSENGER_UID,
      passengerName: "سلمى",
      pickupArea: "ساحة التحرير",
      dropoffArea: "مرجان الناظور",
      pickupKey: "CENTRE",
      dropoffKey: "MARJANE",
      taxiType: "PETIT",
      passengersCount: 1,
      offeredFareDh: 15,
      distanceKm: 2.5,
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Passenger accepts driver so chat opens
  await assertSucceeds(
    passengerDb.collection("rideRequests").doc("ride_chat").update({
      status: "ACCEPTED",
      assignedDriverId: DRIVER_UID,
      assignedDriverName: "محمد",
      assignedTaxiNumber: "50",
      agreedFareDh: 15,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  const msgRef = passengerDb.collection("rideRequests").doc("ride_chat").collection("messages").doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      rideId: "ride_chat",
      passengerId: PASSENGER_UID,
      driverId: DRIVER_UID,
      senderId: PASSENGER_UID,
      senderName: "سلمى",
      senderRole: "PASSENGER",
      text: "أنا أمام الباب الرئيسي",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Assigned driver can reply and list with matching whereEqualTo
  await assertSucceeds(
    driverDb.collection("rideRequests").doc("ride_chat").collection("messages").doc("msg_2").set({
      rideId: "ride_chat",
      passengerId: PASSENGER_UID,
      driverId: DRIVER_UID,
      senderId: DRIVER_UID,
      senderName: "محمد",
      senderRole: "DRIVER",
      text: "أنا قريب، دقيقتان إن شاء الله",
      createdAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    driverDb.collection("rideRequests").doc("ride_chat").collection("messages")
      .where("driverId", "==", DRIVER_UID)
      .get()
  );
  await assertSucceeds(
    passengerDb.collection("rideRequests").doc("ride_chat").collection("messages")
      .where("passengerId", "==", PASSENGER_UID)
      .get()
  );

  // Third party cannot read or send chat messages
  await assertFails(
    otherDb.collection("rideRequests").doc("ride_chat").collection("messages").doc("msg_1").get()
  );
  await assertFails(
    otherDb.collection("rideRequests").doc("ride_chat").collection("messages").doc("msg_3").set({
      rideId: "ride_chat",
      passengerId: PASSENGER_UID,
      driverId: DRIVER_UID,
      senderId: OTHER_UID,
      senderName: "متطفل",
      senderRole: "PASSENGER",
      text: "رسالة غير مصرح بها",
      createdAt: new Date(Date.now() - 300),
    })
  );

  // Messages are immutable (cannot update or delete)
  await assertFails(msgRef.update({ text: "معدل" }));
  await assertFails(msgRef.delete());
});

test("Only verified admin can publish app releases and broadcasts; signed-in users can read", async () => {
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: "Abdelazizsekali93@gmail.com",
    email_verified: true,
  }).firestore();
  const userDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  // Unauthenticated cannot read
  await assertFails(unauthDb.collection("appConfig").doc("appRelease").get());

  // Non-admin cannot publish release or broadcast
  await assertFails(
    userDb.collection("appConfig").doc("appRelease").set({
      latestVersionCode: 6,
      latestVersionName: "5.1",
      title: "تحديث مزيف",
      releaseNotes: "وصف",
      forceUpdate: false,
      updatedBy: PASSENGER_UID,
      updatedAt: now,
    })
  );

  // Admin can publish valid release with HTTPS URL
  await assertSucceeds(
    adminDb.collection("appConfig").doc("appRelease").set({
      latestVersionCode: 6,
      latestVersionName: "5.1",
      title: "تحديث جديد متوفر",
      releaseNotes: "تحسين الخريطة وإضافة أصوات جديدة",
      updateUrl: "https://github.com/example/taxi-nador/releases/latest",
      forceUpdate: false,
      updatedBy: "admin_uid",
      updatedAt: now,
    })
  );

  // Non-HTTPS URL rejected even for admin
  await assertFails(
    adminDb.collection("appConfig").doc("appRelease").set({
      latestVersionCode: 6,
      latestVersionName: "5.1",
      title: "تحديث غير آمن",
      releaseNotes: "وصف",
      updateUrl: "javascript:alert(1)",
      forceUpdate: false,
      updatedBy: "admin_uid",
      updatedAt: now,
    })
  );

  // Signed-in users can read the release
  await assertSucceeds(userDb.collection("appConfig").doc("appRelease").get());

  // Admin can publish live broadcast and clear it
  await assertSucceeds(
    adminDb.collection("appConfig").doc("broadcast").set({
      broadcastId: "bc_test_001",
      title: "إشعار هام",
      message: "تم تحسين التتبع المباشر للرحلات",
      targetAudience: "ALL",
      broadcastType: "UPDATE",
      actionUrl: "https://example.com/update",
      actionLabel: "التفاصيل",
      active: true,
      updatedBy: "admin_uid",
      updatedAt: now,
    })
  );
  await assertSucceeds(userDb.collection("appConfig").doc("broadcast").get());
  await assertFails(
    userDb.collection("appConfig").doc("broadcast").update({ active: false, updatedAt: now })
  );
});

test("Profile avatar and confirmed phone fields are owner-only", async () => {
  const userDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    userDb.collection("users").doc(PASSENGER_UID).set({
      userId: PASSENGER_UID,
      displayName: "مريم",
      role: "PASSENGER",
      taxiType: "PETIT",
      online: false,
      avatarBase64: "data_compact_jpeg_base64_placeholder",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    userDb.collection("users").doc(PASSENGER_UID).collection("private").doc("info").set({
      userId: PASSENGER_UID,
      phone: "+212612345678",
      phoneConfirmed: true,
      phoneConfirmedAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Active-ride contact sharing is restricted strictly to passenger and assigned driver", async () => {
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    passengerDb.collection("rideRequests").doc("ride_contact").set({
      passengerId: PASSENGER_UID,
      passengerName: "كريم",
      pickupArea: "ساحة التحرير",
      dropoffArea: "كورنيش الناظور",
      pickupKey: "CENTRE",
      dropoffKey: "CORNICHE",
      taxiType: "PETIT",
      passengersCount: 1,
      offeredFareDh: 15,
      distanceKm: 2.0,
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    passengerDb.collection("rideRequests").doc("ride_contact").update({
      status: "ACCEPTED",
      assignedDriverId: DRIVER_UID,
      assignedDriverName: "رشيد",
      assignedTaxiNumber: "88",
      agreedFareDh: 15,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  const contactRef = passengerDb.collection("rideRequests").doc("ride_contact").collection("contact").doc("passenger");
  await assertSucceeds(
    contactRef.set({
      rideId: "ride_contact",
      passengerId: PASSENGER_UID,
      driverId: DRIVER_UID,
      passengerPhone: "+212612345678",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    driverDb.collection("rideRequests").doc("ride_contact").collection("contact").doc("passenger").get()
  );
  await assertFails(
    otherDb.collection("rideRequests").doc("ride_contact").collection("contact").doc("passenger").get()
  );
});

test("Ride ratings are immutable and only allowed by passenger on COMPLETED rides", async () => {
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    passengerDb.collection("rideRequests").doc("ride_rate").set({
      passengerId: PASSENGER_UID,
      passengerName: "ياسين",
      pickupArea: "حي المطار",
      dropoffArea: "مرجان الناظور",
      pickupKey: "HAY_EL_MATAR",
      dropoffKey: "MARJANE",
      taxiType: "PETIT",
      passengersCount: 1,
      offeredFareDh: 15,
      distanceKm: 3.1,
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    passengerDb.collection("rideRequests").doc("ride_rate").update({
      status: "ACCEPTED",
      assignedDriverId: DRIVER_UID,
      assignedDriverName: "سعيد",
      assignedTaxiNumber: "19",
      agreedFareDh: 15,
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  // Cannot rate before COMPLETED
  await assertFails(
    passengerDb.collection("rideRatings").doc("ride_rate").set({
      rideId: "ride_rate",
      passengerId: PASSENGER_UID,
      driverId: DRIVER_UID,
      rating: 5,
      comment: "ممتاز",
      createdAt: new Date(Date.now() - 1500),
    })
  );
  await assertSucceeds(
    driverDb.collection("rideRequests").doc("ride_rate").update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    passengerDb.collection("rideRatings").doc("ride_rate").set({
      rideId: "ride_rate",
      passengerId: PASSENGER_UID,
      driverId: DRIVER_UID,
      rating: 5,
      comment: "سائق محترم وسريع",
      createdAt: new Date(Date.now() - 500),
    })
  );
  // Immutable
  await assertFails(
    passengerDb.collection("rideRatings").doc("ride_rate").update({ rating: 3 })
  );
  await assertSucceeds(driverDb.collection("rideRatings").doc("ride_rate").get());
});

test("Lost items board is readable by signed-in users and editable only by owner", async () => {
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    passengerDb.collection("lostItems").doc("item_1").set({
      reporterId: PASSENGER_UID,
      reporterName: "فاطمة",
      reporterRole: "PASSENGER",
      title: "محفظة سوداء",
      category: "WALLET",
      description: "نسيتها في المقعد الخلفي لطاكسي صغير",
      area: "كورنيش الناظور",
      rideDateLabel: "اليوم مساء",
      contactHint: "تواصل معي عبر المحفظة",
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(otherDb.collection("lostItems").get());
  await assertFails(
    otherDb.collection("lostItems").doc("item_1").update({ status: "FOUND", updatedAt: now })
  );
  await assertSucceeds(
    passengerDb.collection("lostItems").doc("item_1").update({ status: "FOUND", updatedAt: now })
  );
  await assertFails(otherDb.collection("lostItems").doc("item_1").delete());
  await assertSucceeds(passengerDb.collection("lostItems").doc("item_1").delete());
});
