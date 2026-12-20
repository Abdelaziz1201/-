package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class TaxiRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before writing.")

    // ─── Profiles & Private PII ─────────────────────────────────────────────

    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logStreamErrorIfActive(userId, error, OperationType.GET, "users/$userId")
                throw error
            }

    fun observePrivateInfo(userId: String): Flow<PrivateUserInfo?> =
        db.collection("users").document(userId).collection("private").document("info")
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(PrivateUserInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logStreamErrorIfActive(userId, error, OperationType.GET, "users/$userId/private/info")
                throw error
            }

    suspend fun ensureUserProfile(
        displayName: String,
        email: String
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val existingSnap = ref.get().await()
            if (!existingSnap.exists()) {
                val safeName = displayName.trim().ifBlank { "سائق طاكسي" }.take(60)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "role" to UserRole.DRIVER.name,
                    "taxiType" to TaxiType.PETIT.name,
                    "taxiNumber" to "",
                    "licenseNumber" to "",
                    "vehicleModel" to "Dacia Logan",
                    "preferredZone" to NadorLocations.operatingZones.first(),
                    "online" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            val piiRef = ref.collection("private").document("info")
            val piiSnap = piiRef.get().await()
            if (!piiSnap.exists()) {
                val piiPayload = mapOf(
                    "userId" to uid,
                    "email" to email.trim().take(120),
                    "phone" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                piiRef.set(piiPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        displayName: String,
        role: UserRole,
        taxiType: TaxiType,
        taxiNumber: String,
        licenseNumber: String,
        vehicleModel: String,
        preferredZone: String,
        online: Boolean
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val safeName = displayName.trim().ifBlank { "سائق طاكسي" }.take(60)
            ref.update(
                mapOf(
                    "displayName" to safeName,
                    "role" to role.name,
                    "taxiType" to taxiType.name,
                    "taxiNumber" to taxiNumber.trim().take(20),
                    "licenseNumber" to licenseNumber.trim().take(30),
                    "vehicleModel" to vehicleModel.trim().take(50),
                    "preferredZone" to preferredZone.trim().take(50),
                    "online" to online,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setOnlineStatus(online: Boolean): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "online" to online,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun switchRole(role: UserRole): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "role" to role.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePrivatePhone(phone: String, email: String): Result<Unit> {
        var docPath = "users/unknown/private/info"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("private").document("info")
            docPath = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "phone" to phone.trim().take(24),
                        "email" to email.trim().take(120),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "phone" to phone.trim().take(24),
                        "email" to email.trim().take(120),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // ─── Manual Street-Hail Trips (Driver Earnings Ledger) ──────────────────

    fun observeManualTrips(userId: String): Flow<List<ManualTrip>> =
        db.collection("users").document(userId).collection("manualTrips")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ManualTrip::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                logStreamErrorIfActive(userId, error, OperationType.LIST, "users/$userId/manualTrips")
                throw error
            }

    suspend fun addManualTrip(
        pickup: String,
        dropoff: String,
        fareDh: Long,
        taxiType: TaxiType,
        passengersCount: Long,
        note: String
    ): Result<Unit> {
        var docPath = "users/unknown/manualTrips"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("manualTrips").document()
            docPath = ref.path
            val minFare = NadorLocations.minFareDh(taxiType).toLong()
            val validFare = fareDh.coerceIn(minFare, 2000L)
            val validPassengers = passengersCount.coerceIn(1L, 6L)
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "pickup" to pickup.trim().ifBlank { "وسط المدينة" }.take(80),
                "dropoff" to dropoff.trim().ifBlank { "الكورنيش" }.take(80),
                "fareDh" to validFare,
                "taxiType" to taxiType.name,
                "passengersCount" to validPassengers,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (note.isNotBlank()) {
                payload["note"] = note.trim().take(200)
            }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteManualTrip(tripId: String): Result<Unit> {
        var docPath = "users/unknown/manualTrips/$tripId"
        return try {
            val uid = requireUserId()
            require(tripId.isNotBlank())
            val ref = db.collection("users").document(uid).collection("manualTrips").document(tripId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ─── Ride Requests (Live Dispatch) ──────────────────────────────────────

    // Aligned strictly with allow list: resource.data.status == 'OPEN'
    fun observeOpenRides(userId: String): Flow<List<RideRequest>> =
        db.collection("rideRequests")
            .whereEqualTo("status", RideStatus.OPEN.name)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(RideRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                logStreamErrorIfActive(userId, error, OperationType.LIST, "rideRequests?status=OPEN")
                throw error
            }

    // Aligned strictly with allow list: resource.data.assignedDriverId == request.auth.uid
    fun observeDriverRides(driverId: String): Flow<List<RideRequest>> =
        db.collection("rideRequests")
            .whereEqualTo("assignedDriverId", driverId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(RideRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                logStreamErrorIfActive(driverId, error, OperationType.LIST, "rideRequests?assignedDriverId=$driverId")
                throw error
            }

    // Aligned strictly with allow list: resource.data.passengerId == request.auth.uid
    fun observePassengerRides(passengerId: String): Flow<List<RideRequest>> =
        db.collection("rideRequests")
            .whereEqualTo("passengerId", passengerId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(RideRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                logStreamErrorIfActive(passengerId, error, OperationType.LIST, "rideRequests?passengerId=$passengerId")
                throw error
            }

    suspend fun createRideRequest(
        passengerName: String,
        pickup: NadorLandmark,
        dropoff: NadorLandmark,
        taxiType: TaxiType,
        passengersCount: Long,
        offeredFareDh: Long,
        note: String
    ): Result<String> {
        var docPath = "rideRequests"
        return try {
            val uid = requireUserId()
            val ref = db.collection("rideRequests").document()
            docPath = ref.path
            val distance = NadorLocations.estimateDistanceKm(pickup.key, dropoff.key)
            val minFare = NadorLocations.minFareDh(taxiType).toLong()
            val payload = mutableMapOf<String, Any>(
                "passengerId" to uid,
                "passengerName" to passengerName.trim().ifBlank { "راكب" }.take(60),
                "pickupArea" to pickup.nameAr.take(80),
                "dropoffArea" to dropoff.nameAr.take(80),
                "pickupKey" to pickup.key.take(40),
                "dropoffKey" to dropoff.key.take(40),
                "taxiType" to taxiType.name,
                "passengersCount" to passengersCount.coerceIn(1L, 6L),
                "offeredFareDh" to offeredFareDh.coerceIn(minFare, 2000L),
                "distanceKm" to distance.coerceIn(0.1, 200.0),
                "status" to RideStatus.OPEN.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (note.isNotBlank()) {
                payload["note"] = note.trim().take(200)
            }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateOpenRideOffer(rideId: String, offeredFareDh: Long, note: String): Result<Unit> {
        var docPath = "rideRequests/$rideId"
        return try {
            requireUserId()
            require(rideId.isNotBlank())
            val ref = db.collection("rideRequests").document(rideId)
            docPath = ref.path
            val updates = mutableMapOf<String, Any>(
                "offeredFareDh" to offeredFareDh.coerceIn(NadorLocations.MIN_FARE_PETIT_DH.toLong(), 2000L),
                "note" to note.trim().take(200),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun acceptRideAtOfferedFare(
        ride: RideRequest,
        driverProfile: UserProfile
    ): Result<Unit> {
        var docPath = "rideRequests/${ride.id}"
        return try {
            val uid = requireUserId()
            require(ride.id.isNotBlank())
            val ref = db.collection("rideRequests").document(ride.id)
            docPath = ref.path
            ref.update(
                mapOf(
                    "status" to RideStatus.ACCEPTED.name,
                    "assignedDriverId" to uid,
                    "assignedDriverName" to driverProfile.displayName.trim().ifBlank { "سائق طاكسي" }.take(60),
                    "assignedTaxiNumber" to driverProfile.taxiNumber.trim().take(20),
                    "agreedFareDh" to ride.offeredFareDh.coerceIn(5L, 2000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateRideStatus(rideId: String, nextStatus: RideStatus): Result<Unit> {
        var docPath = "rideRequests/$rideId"
        return try {
            requireUserId()
            require(rideId.isNotBlank())
            val ref = db.collection("rideRequests").document(rideId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "status" to nextStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // ─── Ride Bids (Counter-Offers) ─────────────────────────────────────────

    // Aligned strictly with allow list: resource.data.driverId == request.auth.uid
    fun observeDriverBids(driverId: String): Flow<List<RideBid>> =
        db.collection("rideBids")
            .whereEqualTo("driverId", driverId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(RideBid::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                logStreamErrorIfActive(driverId, error, OperationType.LIST, "rideBids?driverId=$driverId")
                throw error
            }

    // Aligned strictly with allow list: resource.data.passengerId == request.auth.uid
    fun observePassengerBidsForRide(passengerId: String, rideId: String): Flow<List<RideBid>> =
        db.collection("rideBids")
            .whereEqualTo("rideId", rideId)
            .whereEqualTo("passengerId", passengerId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(RideBid::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.bidFareDh }
            }
            .catch { error ->
                logStreamErrorIfActive(passengerId, error, OperationType.LIST, "rideBids?rideId=$rideId")
                throw error
            }

    suspend fun submitOrUpdateBid(
        ride: RideRequest,
        driverProfile: UserProfile,
        bidFareDh: Long,
        etaMinutes: Long
    ): Result<Unit> {
        var docPath = "rideBids/unknown"
        return try {
            val uid = requireUserId()
            require(ride.id.isNotBlank())
            val bidId = "${ride.id}_$uid"
            val ref = db.collection("rideBids").document(bidId)
            docPath = ref.path
            val existing = ref.get().await()
            val rideTaxiType = TaxiType.safeValueOf(ride.taxiType)
            val driverTaxiType = TaxiType.safeValueOf(driverProfile.taxiType)
            val minFare = maxOf(
                NadorLocations.minFareDh(rideTaxiType),
                NadorLocations.minFareDh(driverTaxiType)
            ).toLong()
            val safeFare = bidFareDh.coerceIn(minFare, 2000L)
            val safeEta = etaMinutes.coerceIn(1L, 90L)
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "bidFareDh" to safeFare,
                        "etaMinutes" to safeEta,
                        "status" to BidStatus.PENDING.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val payload = mapOf(
                    "rideId" to ride.id,
                    "passengerId" to ride.passengerId,
                    "driverId" to uid,
                    "driverName" to driverProfile.displayName.trim().ifBlank { "سائق طاكسي" }.take(60),
                    "taxiType" to TaxiType.safeValueOf(driverProfile.taxiType).name,
                    "taxiNumber" to driverProfile.taxiNumber.trim().take(20),
                    "vehicleModel" to driverProfile.vehicleModel.trim().take(50),
                    "bidFareDh" to safeFare,
                    "etaMinutes" to safeEta,
                    "status" to BidStatus.PENDING.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun withdrawBid(bidId: String): Result<Unit> {
        var docPath = "rideBids/$bidId"
        return try {
            requireUserId()
            val ref = db.collection("rideBids").document(bidId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "status" to BidStatus.WITHDRAWN.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun passengerAcceptBid(ride: RideRequest, bid: RideBid): Result<Unit> {
        var docPath = "rideRequests/${ride.id}"
        return try {
            requireUserId()
            val batch = db.batch()
            val rideRef = db.collection("rideRequests").document(ride.id)
            val bidRef = db.collection("rideBids").document(bid.id)
            docPath = rideRef.path
            batch.update(
                rideRef,
                mapOf(
                    "status" to RideStatus.ACCEPTED.name,
                    "assignedDriverId" to bid.driverId,
                    "assignedDriverName" to bid.driverName.trim().ifBlank { "سائق طاكسي" }.take(60),
                    "assignedTaxiNumber" to bid.taxiNumber.trim().take(20),
                    "agreedFareDh" to bid.bidFareDh.coerceIn(5L, 2000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                bidRef,
                mapOf(
                    "status" to BidStatus.ACCEPTED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun passengerRejectBid(bidId: String): Result<Unit> {
        var docPath = "rideBids/$bidId"
        return try {
            requireUserId()
            val ref = db.collection("rideBids").document(bidId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "status" to BidStatus.REJECTED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(
        expectedUid: String,
        error: Throwable,
        operationType: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val toLog = firestoreError ?: error
        if (auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(toLog, operationType, path)
        }
    }
}
