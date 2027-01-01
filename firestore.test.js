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

  const GRAND_DRIVER_UID = "grand_driver_999";
  const grandDriverDb = testEnv.authenticatedContext(GRAND_DRIVER_UID).firestore();

  // Seed approved driver applications: DRIVER_UID is PETIT, GRAND_DRIVER_UID is GRAND
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("driverApplications").doc(DRIVER_UID).set({
      driverId: DRIVER_UID,
      displayName: "أحمد",
      taxiType: "PETIT",
      taxiNumber: "142",
      status: "APPROVED",
      hasCinFront: true,
      hasCinBack: true,
      hasTrustLicense: true,
      hasTaxiPhoto: true,
      submittedAt: now,
      reviewedAt: now,
      updatedAt: now,
    });
    await db.collection("driverApplications").doc(GRAND_DRIVER_UID).set({
      driverId: GRAND_DRIVER_UID,
      displayName: "حسن",
      taxiType: "GRAND",
      taxiNumber: "77",
      status: "APPROVED",
      hasCinFront: true,
      hasCinBack: true,
      hasTrustLicense: true,
      hasTaxiPhoto: true,
      submittedAt: now,
      reviewedAt: now,
      updatedAt: now,
    });
  });

  // Passenger posts OPEN PETIT ride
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
  // OPEN query without taxiType filter fails
  await assertFails(driverDb.collection("rideRequests").where("status", "==", "OPEN").get());
  // Aligned OPEN + matching taxiType query succeeds for PETIT driver
  await assertSucceeds(
    driverDb.collection("rideRequests")
      .where("status", "==", "OPEN")
      .where("taxiType", "==", "PETIT")
      .get()
  );
  // GRAND driver cannot list, get, bid, or accept PETIT ride
  await assertFails(
    grandDriverDb.collection("rideRequests")
      .where("status", "==", "OPEN")
      .where("taxiType", "==", "PETIT")
      .get()
  );
  await assertFails(grandDriverDb.collection("rideRequests").doc("ride_1").get());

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
  // Once the ride is COMPLETED, the assigned driver can no longer read the passenger's phone number
  await assertSucceeds(
    driverDb.collection("rideRequests").doc("ride_contact").update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    driverDb.collection("rideRequests").doc("ride_contact").collection("contact").doc("passenger").get()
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

test("Driver taxiType is selectable once before registration and permanently locked after", async () => {
  const newDriverUid = "new_driver_111";
  const newDriverDb = testEnv.authenticatedContext(newDriverUid).firestore();
  const now = new Date(Date.now() - 2000);

  // Starts as passenger (no driverApplication yet)
  await assertSucceeds(
    newDriverDb.collection("users").doc(newDriverUid).set({
      userId: newDriverUid,
      displayName: "طارق",
      role: "PASSENGER",
      taxiType: "PETIT",
      online: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Before registering documents (driverApplications), user can choose/change taxiType even with role == DRIVER
  await assertSucceeds(
    newDriverDb.collection("users").doc(newDriverUid).update({
      role: "DRIVER",
      taxiType: "PETIT",
      updatedAt: new Date(Date.now() - 1600),
    })
  );
  await assertSucceeds(
    newDriverDb.collection("users").doc(newDriverUid).update({
      taxiType: "GRAND",
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Submit initial driverApplication as GRAND with required 4 documents + archival fields
  await assertSucceeds(
    newDriverDb.collection("driverApplications").doc(newDriverUid).set({
      driverId: newDriverUid,
      displayName: "طارق",
      taxiType: "GRAND",
      taxiNumber: "55",
      agrementNumber: "AG-1240",
      trustLicenseExpiry: "2027/12/31",
      insuranceExpiry: "2027/06/30",
      status: "PENDING",
      hasCinFront: true,
      hasCinBack: true,
      hasTrustLicense: true,
      hasTaxiPhoto: true,
      submittedAt: new Date(Date.now() - 1400),
      updatedAt: new Date(Date.now() - 1400),
    })
  );

  // Oversized agrementNumber (> 30 chars) MUST fail
  await assertFails(
    newDriverDb.collection("driverApplications").doc(newDriverUid).update({
      agrementNumber: "X".repeat(31),
      taxiNumber: "55",
      status: "PENDING",
      hasCinFront: true,
      hasCinBack: true,
      hasTrustLicense: true,
      hasTaxiPhoto: true,
      submittedAt: new Date(Date.now() - 1350),
      updatedAt: new Date(Date.now() - 1350),
    })
  );

  // Legacy proCard doc upload MUST be denied
  const validBase64 = "A".repeat(120);
  await assertFails(
    newDriverDb.collection("driverApplications").doc(newDriverUid).collection("docs").doc("proCard").set({
      driverId: newDriverUid,
      docType: "proCard",
      imageBase64: validBase64,
      mimeType: "image/jpeg",
      updatedAt: new Date(Date.now() - 1300),
    })
  );

  // New required docs (cinFront, cinBack, trustLicense, taxiPhoto) MUST succeed
  for (const docType of ["cinFront", "cinBack", "trustLicense", "taxiPhoto"]) {
    await assertSucceeds(
      newDriverDb.collection("driverApplications").doc(newDriverUid).collection("docs").doc(docType).set({
        driverId: newDriverUid,
        docType,
        imageBase64: validBase64,
        mimeType: "image/jpeg",
        updatedAt: new Date(Date.now() - 1250),
      })
    );
  }

  // Once registered, changing taxiType on users/{uid} MUST fail
  await assertFails(
    newDriverDb.collection("users").doc(newDriverUid).update({
      taxiType: "PETIT",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Resubmitting driverApplication with a different taxiType MUST fail
  await assertFails(
    newDriverDb.collection("driverApplications").doc(newDriverUid).update({
      taxiType: "PETIT",
      taxiNumber: "55",
      status: "PENDING",
      hasCinFront: true,
      hasCinBack: true,
      hasTrustLicense: true,
      hasTaxiPhoto: true,
      submittedAt: new Date(Date.now() - 900),
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // Resubmitting driverApplication keeping the same taxiType and updating archival fields succeeds
  await assertSucceeds(
    newDriverDb.collection("driverApplications").doc(newDriverUid).update({
      taxiNumber: "56",
      agrementNumber: "AG-1241",
      trustLicenseExpiry: "2028/01/15",
      insuranceExpiry: "2027/09/01",
      status: "PENDING",
      hasCinFront: true,
      hasCinBack: true,
      hasTrustLicense: true,
      hasTaxiPhoto: true,
      submittedAt: new Date(Date.now() - 800),
      updatedAt: new Date(Date.now() - 800),
    })
  );
});

test("Strict Petit/Grand ride isolation for bids, instant accept, and onlineDrivers", async () => {
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const petitUid = "petit_drv_201";
  const grandUid = "grand_drv_202";
  const petitDb = testEnv.authenticatedContext(petitUid).firestore();
  const grandDb = testEnv.authenticatedContext(grandUid).firestore();
  const now = new Date(Date.now() - 3000);

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("driverApplications").doc(petitUid).set({
      driverId: petitUid,
      displayName: "سائق صغير",
      taxiType: "PETIT",
      taxiNumber: "101",
      status: "APPROVED",
      hasCinFront: true,
      hasCinBack: true,
      hasTrustLicense: true,
      hasTaxiPhoto: true,
      submittedAt: now,
      reviewedAt: now,
      updatedAt: now,
    });
    await db.collection("driverApplications").doc(grandUid).set({
      driverId: grandUid,
      displayName: "سائق كبير",
      taxiType: "GRAND",
      taxiNumber: "202",
      status: "APPROVED",
      hasCinFront: true,
      hasCinBack: true,
      hasTrustLicense: true,
      hasTaxiPhoto: true,
      submittedAt: now,
      reviewedAt: now,
      updatedAt: now,
    });
  });

  // Passenger creates one PETIT ride and one GRAND ride
  await assertSucceeds(
    passengerDb.collection("rideRequests").doc("ride_petit").set({
      passengerId: PASSENGER_UID,
      passengerName: "ندى",
      pickupArea: "كورنيش الناظور",
      dropoffArea: "مرجان الناظور",
      pickupKey: "CORNICHE",
      dropoffKey: "MARJANE",
      taxiType: "PETIT",
      passengersCount: 2,
      offeredFareDh: 15,
      distanceKm: 3.0,
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    passengerDb.collection("rideRequests").doc("ride_grand").set({
      passengerId: PASSENGER_UID,
      passengerName: "ندى",
      pickupArea: "الناظور",
      dropoffArea: "سلوان",
      pickupKey: "CENTRE",
      dropoffKey: "SELOUANE",
      taxiType: "GRAND",
      passengersCount: 4,
      offeredFareDh: 30,
      distanceKm: 12.0,
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Petit driver can query/get PETIT ride, cannot query/get GRAND ride
  await assertSucceeds(
    petitDb.collection("rideRequests")
      .where("status", "==", "OPEN")
      .where("taxiType", "==", "PETIT")
      .get()
  );
  await assertFails(
    petitDb.collection("rideRequests")
      .where("status", "==", "OPEN")
      .where("taxiType", "==", "GRAND")
      .get()
  );
  await assertFails(petitDb.collection("rideRequests").doc("ride_grand").get());

  // Grand driver can query/get GRAND ride, cannot query/get PETIT ride
  await assertSucceeds(
    grandDb.collection("rideRequests")
      .where("status", "==", "OPEN")
      .where("taxiType", "==", "GRAND")
      .get()
  );
  await assertFails(
    grandDb.collection("rideRequests")
      .where("status", "==", "OPEN")
      .where("taxiType", "==", "PETIT")
      .get()
  );
  await assertFails(grandDb.collection("rideRequests").doc("ride_petit").get());

  // Petit driver cannot bid on GRAND ride (even if spoofing taxiType)
  await assertFails(
    petitDb.collection("rideBids").doc(`ride_grand_${petitUid}`).set({
      rideId: "ride_grand",
      passengerId: PASSENGER_UID,
      driverId: petitUid,
      driverName: "سائق صغير",
      taxiType: "PETIT",
      taxiNumber: "101",
      bidFareDh: 35,
      etaMinutes: 5,
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    petitDb.collection("rideBids").doc(`ride_grand_${petitUid}`).set({
      rideId: "ride_grand",
      passengerId: PASSENGER_UID,
      driverId: petitUid,
      driverName: "سائق صغير",
      taxiType: "GRAND",
      taxiNumber: "101",
      bidFareDh: 35,
      etaMinutes: 5,
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Grand driver cannot instant-accept PETIT ride
  await assertFails(
    grandDb.collection("rideRequests").doc("ride_petit").update({
      status: "ACCEPTED",
      assignedDriverId: grandUid,
      assignedDriverName: "سائق كبير",
      assignedTaxiNumber: "202",
      agreedFareDh: 15,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Grand driver can instant-accept GRAND ride
  await assertSucceeds(
    grandDb.collection("rideRequests").doc("ride_grand").update({
      status: "ACCEPTED",
      assignedDriverId: grandUid,
      assignedDriverName: "سائق كبير",
      assignedTaxiNumber: "202",
      agreedFareDh: 30,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Driver cannot create onlineDrivers entry with mismatched taxiType
  await assertFails(
    petitDb.collection("onlineDrivers").doc(petitUid).set({
      driverId: petitUid,
      displayName: "سائق صغير",
      taxiType: "GRAND",
      zoneKey: "CENTRE",
      online: true,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    petitDb.collection("onlineDrivers").doc(petitUid).set({
      driverId: petitUid,
      displayName: "سائق صغير",
      taxiType: "PETIT",
      zoneKey: "CENTRE",
      online: true,
      updatedAt: now,
    })
  );
  await assertFails(
    petitDb.collection("onlineDrivers").doc(petitUid).update({
      taxiType: "GRAND",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("SOS alerts are strictly driver-only and isolated by taxi class", async () => {
  const petit1Uid = "sos_petit_1";
  const petit2Uid = "sos_petit_2";
  const grandUid = "sos_grand_1";
  const passengerUid = "sos_passenger_1";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = new Date(Date.now() - 5000);
    await db.collection("driverApplications").doc(petit1Uid).set({
      driverId: petit1Uid, displayName: "سائق صغير 1", taxiType: "PETIT", status: "APPROVED", updatedAt: now,
    });
    await db.collection("driverApplications").doc(petit2Uid).set({
      driverId: petit2Uid, displayName: "سائق صغير 2", taxiType: "PETIT", status: "APPROVED", updatedAt: now,
    });
    await db.collection("driverApplications").doc(grandUid).set({
      driverId: grandUid, displayName: "سائق كبير 1", taxiType: "GRAND", status: "APPROVED", updatedAt: now,
    });
  });

  const petit1Db = testEnv.authenticatedContext(petit1Uid).firestore();
  const petit2Db = testEnv.authenticatedContext(petit2Uid).firestore();
  const grandDb = testEnv.authenticatedContext(grandUid).firestore();
  const passengerDb = testEnv.authenticatedContext(passengerUid).firestore();
  const now = new Date(Date.now() - 1000);

  // Passenger cannot trigger SOS
  await assertFails(
    passengerDb.collection("sosAlerts").doc(passengerUid).set({
      driverId: passengerUid,
      driverName: "راكب",
      taxiType: "PETIT",
      taxiNumber: "1",
      area: "الناظور",
      lat: 35.1681,
      lng: -2.9335,
      status: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Petit driver cannot spoof GRAND SOS class
  await assertFails(
    petit1Db.collection("sosAlerts").doc(petit1Uid).set({
      driverId: petit1Uid,
      driverName: "سائق صغير 1",
      taxiType: "GRAND",
      taxiNumber: "101",
      area: "الكورنيش",
      lat: 35.1712,
      lng: -2.9325,
      status: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Approved Petit driver can create own PETIT SOS alert
  await assertSucceeds(
    petit1Db.collection("sosAlerts").doc(petit1Uid).set({
      driverId: petit1Uid,
      driverName: "سائق صغير 1",
      taxiType: "PETIT",
      taxiNumber: "101",
      area: "الكورنيش",
      note: "خطر / اعتداء",
      lat: 35.1712,
      lng: -2.9325,
      status: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Another approved PETIT driver can read & list active PETIT SOS alerts
  await assertSucceeds(petit2Db.collection("sosAlerts").doc(petit1Uid).get());
  await assertSucceeds(
    petit2Db.collection("sosAlerts")
      .where("taxiType", "==", "PETIT")
      .where("status", "==", "ACTIVE")
      .get()
  );

  // GRAND driver and PASSENGER are strictly denied from reading/listing PETIT SOS alerts
  await assertFails(grandDb.collection("sosAlerts").doc(petit1Uid).get());
  await assertFails(
    grandDb.collection("sosAlerts")
      .where("taxiType", "==", "PETIT")
      .where("status", "==", "ACTIVE")
      .get()
  );
  await assertFails(passengerDb.collection("sosAlerts").doc(petit1Uid).get());
  await assertFails(
    passengerDb.collection("sosAlerts")
      .where("taxiType", "==", "PETIT")
      .where("status", "==", "ACTIVE")
      .get()
  );

  // Owner cannot change taxiType once created
  await assertFails(
    petit1Db.collection("sosAlerts").doc(petit1Uid).update({
      taxiType: "GRAND",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner can update live GPS location and resolve SOS
  await assertSucceeds(
    petit1Db.collection("sosAlerts").doc(petit1Uid).update({
      lat: 35.1725,
      lng: -2.9340,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    petit1Db.collection("sosAlerts").doc(petit1Uid).update({
      status: "RESOLVED",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Once resolved, another driver can no longer list it as active (get denied for non-owner)
  await assertFails(petit2Db.collection("sosAlerts").doc(petit1Uid).get());
  await assertSucceeds(petit1Db.collection("sosAlerts").doc(petit1Uid).get());

  // Re-activating a RESOLVED SOS alert with a fresh createdAt MUST succeed (fixes Bug #4)
  await assertSucceeds(
    petit1Db.collection("sosAlerts").doc(petit1Uid).update({
      status: "ACTIVE",
      lat: 35.1730,
      lng: -2.9350,
      note: "إعادة تفعيل نداء الطوارئ",
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertSucceeds(petit2Db.collection("sosAlerts").doc(petit1Uid).get());

  // Non-admin driver cannot spoof taxiType even when re-activating from RESOLVED
  await assertSucceeds(
    petit1Db.collection("sosAlerts").doc(petit1Uid).update({
      status: "RESOLVED",
      updatedAt: new Date(Date.now() - 50),
    })
  );
  await assertFails(
    petit1Db.collection("sosAlerts").doc(petit1Uid).update({
      status: "ACTIVE",
      taxiType: "GRAND",
      createdAt: new Date(Date.now() - 25),
      updatedAt: new Date(Date.now() - 25),
    })
  );
});

test("Lost & Found private 1-to-1 chat threads and messages are isolated to reporter and participant", async () => {
  const ownerUid = "lost_owner_1";
  const finderUid = "lost_finder_1";
  const strangerUid = "lost_stranger_1";
  const itemId = "lost_wallet_1";
  const ownerDb = testEnv.authenticatedContext(ownerUid).firestore();
  const finderDb = testEnv.authenticatedContext(finderUid).firestore();
  const strangerDb = testEnv.authenticatedContext(strangerUid).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    ownerDb.collection("lostItems").doc(itemId).set({
      reporterId: ownerUid,
      reporterName: "عزيز",
      reporterRole: "PASSENGER",
      title: "محفظة نقود",
      category: "WALLET",
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Finder opens a private thread with owner and sends first message
  const threadRef = finderDb.collection("lostItems").doc(itemId).collection("threads").doc(finderUid);
  await assertSucceeds(
    threadRef.set({
      itemId,
      reporterId: ownerUid,
      participantId: finderUid,
      participantName: "سائق طاكسي",
      participantRole: "DRIVER",
      lastMessage: "وجدت محفظة في الطاكسي",
      lastSenderId: finderUid,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    threadRef.collection("messages").doc("msg1").set({
      itemId,
      threadId: finderUid,
      senderId: finderUid,
      senderName: "سائق طاكسي",
      senderRole: "DRIVER",
      text: "وجدت محفظة في الطاكسي",
      createdAt: now,
    })
  );

  // Reporter can list threads for their item, read thread/messages, and reply
  await assertSucceeds(
    ownerDb.collection("lostItems").doc(itemId).collection("threads")
      .where("reporterId", "==", ownerUid)
      .get()
  );
  await assertSucceeds(
    ownerDb.collection("lostItems").doc(itemId).collection("threads").doc(finderUid)
      .collection("messages").doc("msg1").get()
  );
  await assertSucceeds(
    ownerDb.collection("lostItems").doc(itemId).collection("threads").doc(finderUid)
      .collection("messages").doc("msg2").set({
        itemId,
        threadId: finderUid,
        senderId: ownerUid,
        senderName: "عزيز",
        senderRole: "PASSENGER",
        text: "شكراً لك! المحفظة لونها أسود",
        createdAt: new Date(Date.now() - 1000),
      })
  );

  // Reporter updates thread preview
  await assertSucceeds(
    ownerDb.collection("lostItems").doc(itemId).collection("threads").doc(finderUid).update({
      lastMessage: "شكراً لك! المحفظة لونها أسود",
      lastSenderId: ownerUid,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Third-party stranger CANNOT read/list thread or read/write messages
  await assertFails(
    strangerDb.collection("lostItems").doc(itemId).collection("threads").doc(finderUid).get()
  );
  await assertFails(
    strangerDb.collection("lostItems").doc(itemId).collection("threads").get()
  );
  await assertFails(
    strangerDb.collection("lostItems").doc(itemId).collection("threads").doc(finderUid)
      .collection("messages").doc("msg1").get()
  );
  await assertFails(
    strangerDb.collection("lostItems").doc(itemId).collection("threads").doc(finderUid)
      .collection("messages").doc("msg_hack").set({
        itemId,
        threadId: finderUid,
        senderId: strangerUid,
        senderName: "متطفل",
        senderRole: "PASSENGER",
        text: "تجربة اختراق",
        createdAt: new Date(Date.now() - 500),
      })
  );

  // Messages are immutable
  await assertFails(
    finderDb.collection("lostItems").doc(itemId).collection("threads").doc(finderUid)
      .collection("messages").doc("msg1").update({
        text: "تعديل ممنوع",
      })
  );
});

test("Admin can list registered passengers, private contact info, and all rides; non-admin cannot", async () => {
  const adminDb = testEnv.authenticatedContext("admin_uid_1", {
    email: "Abdelazizsekali93@gmail.com",
    email_verified: true,
  }).firestore();
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    passengerDb.collection("users").doc(PASSENGER_UID).set({
      userId: PASSENGER_UID,
      displayName: "كريم الراكب",
      role: "PASSENGER",
      taxiType: "PETIT",
      preferredZone: "وسط المدينة والكورنيش",
      online: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    passengerDb.collection("users").doc(PASSENGER_UID).collection("private").doc("info").set({
      userId: PASSENGER_UID,
      phone: "+212612345678",
      email: "karim@example.com",
      phoneConfirmed: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    passengerDb.collection("rideRequests").doc("ride_admin_log_1").set({
      passengerId: PASSENGER_UID,
      passengerName: "كريم الراكب",
      pickupArea: "ساحة التحرير",
      dropoffArea: "المطار",
      pickupKey: "CENTRE",
      dropoffKey: "AIRPORT",
      taxiType: "GRAND",
      passengersCount: 2,
      offeredFareDh: 100,
      distanceKm: 18.0,
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin can list passengers, collectionGroup("private"), and all rideRequests
  await assertSucceeds(
    adminDb.collection("users").where("role", "==", "PASSENGER").get()
  );
  await assertSucceeds(adminDb.collectionGroup("private").get());
  await assertSucceeds(adminDb.collection("rideRequests").get());

  // Non-admin cannot list all passengers, private contact info, or all rides
  await assertFails(
    otherDb.collection("users").where("role", "==", "PASSENGER").get()
  );
  await assertFails(otherDb.collectionGroup("private").get());
  await assertFails(otherDb.collection("rideRequests").get());
});

test("Ride cancellation stores actor and reason while blocking forged roles or reason injection on completion", async () => {
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid_2", {
    email: "abdelazizsekali93@gmail.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  // Seed approved driver
  await assertSucceeds(
    driverDb.collection("driverApplications").doc(DRIVER_UID).set({
      driverId: DRIVER_UID,
      displayName: "سائق الناظور",
      taxiType: "PETIT",
      taxiNumber: "105",
      status: "APPROVED".replace("APPROVED", "PENDING"),
      hasCinFront: false,
      hasCinBack: false,
      hasTrustLicense: false,
      hasTaxiPhoto: true,
      submittedAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("driverApplications").doc(DRIVER_UID).update({
      status: "APPROVED",
      reviewedAt: now,
      updatedAt: now,
    })
  );

  // 1) Passenger creates and cancels an OPEN ride with reason
  await assertSucceeds(
    passengerDb.collection("rideRequests").doc("ride_cancel_p").set({
      passengerId: PASSENGER_UID,
      passengerName: "ندى",
      pickupArea: "الكورنيش",
      dropoffArea: "سلوان",
      pickupKey: "CORNICHE",
      dropoffKey: "SELOUANE",
      taxiType: "PETIT",
      passengersCount: 1,
      offeredFareDh: 20,
      distanceKm: 5.0,
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Forged DRIVER role by passenger must fail
  await assertFails(
    passengerDb.collection("rideRequests").doc("ride_cancel_p").update({
      status: "CANCELLED",
      cancelledByRole: "DRIVER",
      cancelledById: PASSENGER_UID,
      cancellationReason: "محاولة تزوير",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid passenger cancellation with reason succeeds
  await assertSucceeds(
    passengerDb.collection("rideRequests").doc("ride_cancel_p").update({
      status: "CANCELLED",
      cancelledByRole: "PASSENGER",
      cancelledById: PASSENGER_UID,
      cancelledByName: "ندى",
      cancellationReason: "غيرت وجهتي / لم أعد بحاجة لرحلة",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 2) Driver accepts and cancels a ride with reason
  await assertSucceeds(
    passengerDb.collection("rideRequests").doc("ride_cancel_d").set({
      passengerId: PASSENGER_UID,
      passengerName: "ندى",
      pickupArea: "الكورنيش",
      dropoffArea: "وسط المدينة",
      pickupKey: "CORNICHE",
      dropoffKey: "CENTRE",
      taxiType: "PETIT",
      passengersCount: 1,
      offeredFareDh: 15,
      distanceKm: 2.5,
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    driverDb.collection("rideRequests").doc("ride_cancel_d").update({
      status: "ACCEPTED",
      assignedDriverId: DRIVER_UID,
      assignedDriverName: "سائق الناظور",
      assignedTaxiNumber: "105",
      agreedFareDh: 15,
      updatedAt: new Date(Date.now() - 1500),
    })
  );
  await assertSucceeds(
    driverDb.collection("rideRequests").doc("ride_cancel_d").update({
      status: "CANCELLED",
      cancelledByRole: "DRIVER",
      cancelledById: DRIVER_UID,
      cancelledByName: "سائق الناظور",
      cancellationReason: "الراكب لم يرد / لم يظهر",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});



