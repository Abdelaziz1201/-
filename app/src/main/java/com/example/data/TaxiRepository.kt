package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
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

    fun observeOnlineDrivers(userId: String): Flow<List<OnlineDriver>> =
        db.collection("onlineDrivers")
            .whereEqualTo("online", true)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(OnlineDriver::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                logStreamErrorIfActive(userId, error, OperationType.LIST, "onlineDrivers?online=true")
                throw error
            }

    // ─── Driver Verification & Admin Approval ───────────────────────────────

    fun observeMyDriverApplication(userId: String): Flow<DriverApplication?> =
        db.collection("driverApplications").document(userId)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(DriverApplication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logStreamErrorIfActive(userId, error, OperationType.GET, "driverApplications/$userId")
                throw error
            }

    fun observeAllDriverApplications(adminUid: String): Flow<List<DriverApplication>> =
        db.collection("driverApplications")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(DriverApplication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareBy<DriverApplication> {
                            when (DriverApprovalStatus.safeValueOf(it.status)) {
                                DriverApprovalStatus.PENDING -> 0
                                DriverApprovalStatus.REJECTED -> 1
                                DriverApprovalStatus.APPROVED -> 2
                            }
                        }.thenByDescending { it.submittedAt?.toDate()?.time ?: 0L }
                    )
            }
            .catch { error ->
                logStreamErrorIfActive(adminUid, error, OperationType.LIST, "driverApplications")
                throw error
            }

    fun observeRegisteredPassengers(adminUid: String): Flow<List<UserProfile>> =
        db.collection("users")
            .whereEqualTo("role", UserRole.PASSENGER.name)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: it.updatedAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                logStreamErrorIfActive(adminUid, error, OperationType.LIST, "users?role=PASSENGER")
                throw error
            }

    fun observeAllPrivateInfosForAdmin(adminUid: String): Flow<Map<String, PrivateUserInfo>> =
        db.collectionGroup("private")
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    val info = doc.toObject(PrivateUserInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: return@mapNotNull null
                    val uid = info.userId.ifBlank { doc.reference.parent.parent?.id.orEmpty() }
                    if (uid.isBlank()) null else uid to info.copy(userId = uid)
                }.toMap()
            }
            .catch { error ->
                logStreamErrorIfActive(adminUid, error, OperationType.LIST, "collectionGroup(private)")
                throw error
            }

    fun observeAllRidesForAdmin(adminUid: String): Flow<List<RideRequest>> =
        db.collection("rideRequests")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(RideRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                logStreamErrorIfActive(adminUid, error, OperationType.LIST, "rideRequests(admin)")
                throw error
            }

    suspend fun fetchDriverDocImages(driverId: String): Result<Map<DriverDocType, String>> {
        var docPath = "driverApplications/$driverId/docs"
        return try {
            requireUserId()
            val snapshot = db.collection("driverApplications")
                .document(driverId)
                .collection("docs")
                .get()
                .await()
            val result = mutableMapOf<DriverDocType, String>()
            snapshot.documents.forEach { doc ->
                val type = DriverDocType.fromKey(doc.id) ?: return@forEach
                val base64 = doc.getString("imageBase64").orEmpty()
                if (base64.isNotBlank()) result[type] = base64
            }
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitDriverApplication(
        displayName: String,
        phone: String,
        email: String,
        taxiType: TaxiType,
        taxiNumber: String,
        vehicleModel: String,
        preferredZone: String,
        cinFrontBase64: String?,
        cinBackBase64: String?,
        trustLicenseBase64: String?,
        taxiPhotoBase64: String?,
        existingApp: DriverApplication?,
        agrementNumber: String = "",
        trustLicenseExpiry: String = "",
        insuranceExpiry: String = ""
    ): Result<Unit> {
        var docPath = "driverApplications/unknown"
        return try {
            val uid = requireUserId()
            val safeTaxiNumber = taxiNumber.trim().take(20)
            require(safeTaxiNumber.isNotEmpty()) { "يرجى إدخال رقم سيارة الأجرة" }
            val safeName = displayName.trim().ifBlank { "سائق طاكسي" }.take(60)
            val safeZone = preferredZone.trim().ifBlank { NadorLocations.operatingZones.first() }.take(50)
            val safeVehicle = vehicleModel.trim().ifBlank { "Dacia Logan" }.take(50)
            val safeAgrement = agrementNumber.trim().take(30)
            val safeTrustExp = trustLicenseExpiry.trim().take(20)
            val safeInsExp = insuranceExpiry.trim().take(20)

            val appRef = db.collection("driverApplications").document(uid)
            docPath = appRef.path

            val hasCinFront = !cinFrontBase64.isNullOrBlank() || (existingApp?.hasCinFront == true)
            val hasCinBack = !cinBackBase64.isNullOrBlank() || (existingApp?.hasCinBack == true)
            val hasTrustLicense = !trustLicenseBase64.isNullOrBlank() || (existingApp?.hasTrustLicense == true)
            val hasTaxiPhoto = !taxiPhotoBase64.isNullOrBlank() || (existingApp?.hasTaxiPhoto == true)

            val effectiveTaxiType = existingApp?.let { TaxiType.safeValueOf(it.taxiType) } ?: taxiType
            val batch = db.batch()
            val appPayload = mutableMapOf<String, Any>(
                "driverId" to uid,
                "displayName" to safeName,
                "taxiNumber" to safeTaxiNumber,
                "agrementNumber" to safeAgrement,
                "trustLicenseExpiry" to safeTrustExp,
                "insuranceExpiry" to safeInsExp,
                "vehicleModel" to safeVehicle,
                "preferredZone" to safeZone,
                "status" to DriverApprovalStatus.PENDING.name,
                "hasCinFront" to hasCinFront,
                "hasCinBack" to hasCinBack,
                "hasTrustLicense" to hasTrustLicense,
                "hasTaxiPhoto" to hasTaxiPhoto,
                "submittedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingApp == null) {
                appPayload["taxiType"] = effectiveTaxiType.name
            }
            if (phone.isNotBlank()) appPayload["phone"] = phone.trim().take(24)
            if (email.isNotBlank()) appPayload["email"] = email.trim().take(120)

            if (existingApp == null) {
                batch.set(appRef, appPayload)
            } else {
                batch.update(appRef, appPayload)
            }

            // Write each newly captured document image into its own owner+admin-only subdocument
            mapOf(
                DriverDocType.CIN_FRONT to cinFrontBase64,
                DriverDocType.CIN_BACK to cinBackBase64,
                DriverDocType.TRUST_LICENSE to trustLicenseBase64,
                DriverDocType.TAXI_PHOTO to taxiPhotoBase64
            ).forEach { (docType, base64) ->
                if (!base64.isNullOrBlank()) {
                    val docRef = appRef.collection("docs").document(docType.key)
                    batch.set(
                        docRef,
                        mapOf(
                            "driverId" to uid,
                            "docType" to docType.key,
                            "imageBase64" to base64,
                            "mimeType" to "image/jpeg",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            // Keep user's profile updated & offline while awaiting admin review
            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            if (userSnap.exists()) {
                val userUpdate = mutableMapOf<String, Any>(
                    "displayName" to safeName,
                    "role" to UserRole.DRIVER.name,
                    "taxiNumber" to safeTaxiNumber,
                    "licenseNumber" to safeAgrement,
                    "vehicleModel" to safeVehicle,
                    "preferredZone" to safeZone,
                    "online" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (existingApp == null) {
                    userUpdate["taxiType"] = effectiveTaxiType.name
                }
                batch.update(userRef, userUpdate)
            }
            // Remove from live onlineDrivers until approved by admin
            batch.delete(db.collection("onlineDrivers").document(uid))

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun reviewDriverApplication(
        driverId: String,
        decision: DriverApprovalStatus,
        adminNote: String
    ): Result<Unit> {
        var docPath = "driverApplications/$driverId"
        return try {
            requireUserId()
            require(driverId.isNotBlank())
            val ref = db.collection("driverApplications").document(driverId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "status" to decision.name,
                    "adminNote" to adminNote.trim().take(250),
                    "reviewedAt" to FieldValue.serverTimestamp(),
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

    suspend fun createConfirmedProfile(
        displayName: String,
        email: String,
        phone: String,
        role: UserRole,
        taxiType: TaxiType,
        taxiNumber: String,
        vehicleModel: String,
        preferredZone: String,
        isAdminAccount: Boolean = false,
        cinFrontBase64: String? = null,
        cinBackBase64: String? = null,
        trustLicenseBase64: String? = null,
        taxiPhotoBase64: String? = null,
        phoneConfirmed: Boolean = false,
        agrementNumber: String = "",
        trustLicenseExpiry: String = "",
        insuranceExpiry: String = ""
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val safeName = displayName.trim().ifBlank {
                if (role == UserRole.DRIVER) "سائق طاكسي" else "راكب"
            }.take(60)
            val safeZone = preferredZone.trim().ifBlank { NadorLocations.operatingZones.first() }.take(50)
            val safeTaxiNumber = taxiNumber.trim().take(20)
            val safeAgrement = agrementNumber.trim().take(30)
            val safeTrustExp = trustLicenseExpiry.trim().take(20)
            val safeInsExp = insuranceExpiry.trim().take(20)
            val safeVehicle = vehicleModel.trim().ifBlank {
                if (role == UserRole.DRIVER) "Dacia Logan" else ""
            }.take(50)
            val userRef = db.collection("users").document(uid)
            val piiRef = userRef.collection("private").document("info")
            val presenceRef = db.collection("onlineDrivers").document(uid)
            docPath = userRef.path

            // New drivers are NOT auto-approved (only the verified admin can bypass for testing)
            val autoOnline = role == UserRole.DRIVER && isAdminAccount

            val batch = db.batch()
            batch.set(
                userRef,
                mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "role" to role.name,
                    "taxiType" to taxiType.name,
                    "taxiNumber" to safeTaxiNumber,
                    "licenseNumber" to safeAgrement,
                    "vehicleModel" to safeVehicle,
                    "preferredZone" to safeZone,
                    "online" to autoOnline,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val piiPayload = mutableMapOf<String, Any>(
                "userId" to uid,
                "email" to email.trim().take(120),
                "phone" to phone.trim().take(24),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (phoneConfirmed && phone.trim().isNotBlank()) {
                piiPayload["phoneConfirmed"] = true
                piiPayload["phoneConfirmedAt"] = FieldValue.serverTimestamp()
            }
            batch.set(piiRef, piiPayload)

            if (role == UserRole.DRIVER && !isAdminAccount && safeTaxiNumber.isNotEmpty()) {
                val appRef = db.collection("driverApplications").document(uid)
                val appPayload = mutableMapOf<String, Any>(
                    "driverId" to uid,
                    "displayName" to safeName,
                    "taxiType" to taxiType.name,
                    "taxiNumber" to safeTaxiNumber,
                    "agrementNumber" to safeAgrement,
                    "trustLicenseExpiry" to safeTrustExp,
                    "insuranceExpiry" to safeInsExp,
                    "vehicleModel" to safeVehicle,
                    "preferredZone" to safeZone,
                    "status" to DriverApprovalStatus.PENDING.name,
                    "hasCinFront" to !cinFrontBase64.isNullOrBlank(),
                    "hasCinBack" to !cinBackBase64.isNullOrBlank(),
                    "hasTrustLicense" to !trustLicenseBase64.isNullOrBlank(),
                    "hasTaxiPhoto" to !taxiPhotoBase64.isNullOrBlank(),
                    "submittedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (phone.isNotBlank()) appPayload["phone"] = phone.trim().take(24)
                if (email.isNotBlank()) appPayload["email"] = email.trim().take(120)
                batch.set(appRef, appPayload)

                mapOf(
                    DriverDocType.CIN_FRONT to cinFrontBase64,
                    DriverDocType.CIN_BACK to cinBackBase64,
                    DriverDocType.TRUST_LICENSE to trustLicenseBase64,
                    DriverDocType.TAXI_PHOTO to taxiPhotoBase64
                ).forEach { (docType, base64) ->
                    if (!base64.isNullOrBlank()) {
                        batch.set(
                            appRef.collection("docs").document(docType.key),
                            mapOf(
                                "driverId" to uid,
                                "docType" to docType.key,
                                "imageBase64" to base64,
                                "mimeType" to "image/jpeg",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }

            if (autoOnline) {
                batch.set(
                    presenceRef,
                    buildOnlineDriverPayload(
                        uid = uid,
                        displayName = safeName,
                        taxiType = taxiType,
                        taxiNumber = safeTaxiNumber,
                        vehicleModel = safeVehicle.ifBlank { "Dacia Logan" },
                        preferredZone = safeZone,
                        online = true
                    )
                )
            } else {
                batch.delete(presenceRef)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncOnlineDriverPresence(profile: UserProfile, canGoOnline: Boolean): Result<Unit> {
        var docPath = "onlineDrivers/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("onlineDrivers").document(uid)
            docPath = ref.path
            val isDriverOnline = canGoOnline && UserRole.safeValueOf(profile.role) == UserRole.DRIVER && profile.online
            if (isDriverOnline) {
                ref.set(
                    buildOnlineDriverPayload(
                        uid = uid,
                        displayName = profile.displayName.ifBlank { "سائق طاكسي" },
                        taxiType = TaxiType.safeValueOf(profile.taxiType),
                        taxiNumber = profile.taxiNumber,
                        vehicleModel = profile.vehicleModel,
                        preferredZone = profile.preferredZone.ifBlank { NadorLocations.operatingZones.first() },
                        online = true
                    )
                ).await()
            } else {
                ref.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateOnlineDriverLocation(lat: Double, lng: Double): Result<Unit> {
        var docPath = "onlineDrivers/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("onlineDrivers").document(uid)
            docPath = ref.path
            val safeLat = lat.coerceIn(-90.0, 90.0)
            val safeLng = lng.coerceIn(-180.0, 180.0)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "lat" to safeLat,
                        "lng" to safeLng,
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

    private fun buildOnlineDriverPayload(
        uid: String,
        displayName: String,
        taxiType: TaxiType,
        taxiNumber: String,
        vehicleModel: String,
        preferredZone: String,
        online: Boolean,
        lat: Double? = null,
        lng: Double? = null
    ): Map<String, Any> {
        val safeZone = preferredZone.trim().ifBlank { NadorLocations.operatingZones.first() }.take(50)
        val payload = mutableMapOf<String, Any>(
            "driverId" to uid,
            "displayName" to displayName.trim().ifBlank { "سائق طاكسي" }.take(60),
            "taxiType" to taxiType.name,
            "taxiNumber" to taxiNumber.trim().take(20),
            "vehicleModel" to vehicleModel.trim().take(50),
            "preferredZone" to safeZone,
            "zoneKey" to NadorLocations.zoneKeyFor(safeZone),
            "online" to online,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (lat != null && lng != null) {
            payload["lat"] = lat.coerceIn(-90.0, 90.0)
            payload["lng"] = lng.coerceIn(-180.0, 180.0)
        }
        return payload
    }

    suspend fun updateProfile(
        displayName: String,
        role: UserRole,
        taxiType: TaxiType,
        taxiNumber: String,
        licenseNumber: String,
        vehicleModel: String,
        preferredZone: String,
        online: Boolean,
        canGoOnline: Boolean = false
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            val presenceRef = db.collection("onlineDrivers").document(uid)
            docPath = ref.path
            val safeName = displayName.trim().ifBlank {
                if (role == UserRole.DRIVER) "سائق طاكسي" else "راكب"
            }.take(60)
            val safeZone = preferredZone.trim().ifBlank { NadorLocations.operatingZones.first() }.take(50)
            val effectiveOnline = role == UserRole.DRIVER && online && canGoOnline
            val snap = ref.get().await()
            val appSnap = db.collection("driverApplications").document(uid).get().await()
            val isLocked = appSnap.exists()
            val lockedType = if (appSnap.exists() && !appSnap.getString("taxiType").isNullOrBlank()) {
                TaxiType.safeValueOf(appSnap.getString("taxiType"))
            } else {
                taxiType
            }
            val batch = db.batch()
            if (snap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to safeName,
                    "role" to role.name,
                    "taxiNumber" to taxiNumber.trim().take(20),
                    "licenseNumber" to licenseNumber.trim().take(30),
                    "vehicleModel" to vehicleModel.trim().take(50),
                    "preferredZone" to safeZone,
                    "online" to effectiveOnline,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!isLocked) {
                    updates["taxiType"] = lockedType.name
                }
                batch.update(ref, updates)
            } else {
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "role" to role.name,
                        "taxiType" to lockedType.name,
                        "taxiNumber" to taxiNumber.trim().take(20),
                        "licenseNumber" to licenseNumber.trim().take(30),
                        "vehicleModel" to vehicleModel.trim().take(50),
                        "preferredZone" to safeZone,
                        "online" to effectiveOnline,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (effectiveOnline) {
                batch.set(
                    presenceRef,
                    buildOnlineDriverPayload(
                        uid = uid,
                        displayName = safeName,
                        taxiType = lockedType,
                        taxiNumber = taxiNumber,
                        vehicleModel = vehicleModel,
                        preferredZone = safeZone,
                        online = true
                    )
                )
            } else {
                batch.delete(presenceRef)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setOnlineStatus(
        online: Boolean,
        currentProfile: UserProfile,
        canGoOnline: Boolean = false
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            val presenceRef = db.collection("onlineDrivers").document(uid)
            docPath = ref.path
            val effectiveOnline = online && canGoOnline && UserRole.safeValueOf(currentProfile.role) == UserRole.DRIVER
            val batch = db.batch()
            batch.update(
                ref,
                mapOf(
                    "online" to effectiveOnline,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (effectiveOnline) {
                batch.set(
                    presenceRef,
                    buildOnlineDriverPayload(
                        uid = uid,
                        displayName = currentProfile.displayName.ifBlank { "سائق طاكسي" },
                        taxiType = TaxiType.safeValueOf(currentProfile.taxiType),
                        taxiNumber = currentProfile.taxiNumber,
                        vehicleModel = currentProfile.vehicleModel,
                        preferredZone = currentProfile.preferredZone,
                        online = true
                    )
                )
            } else {
                batch.delete(presenceRef)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun switchRole(
        role: UserRole,
        currentProfile: UserProfile,
        canGoOnline: Boolean = false
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            val presenceRef = db.collection("onlineDrivers").document(uid)
            docPath = ref.path
            val batch = db.batch()
            val effectiveOnline = role == UserRole.DRIVER && currentProfile.online && canGoOnline
            batch.update(
                ref,
                mapOf(
                    "role" to role.name,
                    "online" to effectiveOnline,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (effectiveOnline) {
                batch.set(
                    presenceRef,
                    buildOnlineDriverPayload(
                        uid = uid,
                        displayName = currentProfile.displayName.ifBlank { "سائق طاكسي" },
                        taxiType = TaxiType.safeValueOf(currentProfile.taxiType),
                        taxiNumber = currentProfile.taxiNumber,
                        vehicleModel = currentProfile.vehicleModel,
                        preferredZone = currentProfile.preferredZone,
                        online = true
                    )
                )
            } else {
                batch.delete(presenceRef)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateAvatarBase64(avatarBase64: String): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "avatarBase64" to avatarBase64,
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

    suspend fun updatePrivatePhone(
        phone: String,
        email: String,
        phoneConfirmed: Boolean? = null
    ): Result<Unit> {
        var docPath = "users/unknown/private/info"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("private").document("info")
            docPath = ref.path
            val normalizedPhone = if (phone.isBlank()) "" else MoroccanPhoneHelper.normalize(phone).take(24)
            val snap = ref.get().await()
            if (snap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "phone" to normalizedPhone,
                    "email" to email.trim().take(120),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (phoneConfirmed != null) {
                    updates["phoneConfirmed"] = phoneConfirmed
                    if (phoneConfirmed) {
                        updates["phoneConfirmedAt"] = FieldValue.serverTimestamp()
                    }
                }
                ref.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "phone" to normalizedPhone,
                    "email" to email.trim().take(120),
                    "phoneConfirmed" to (phoneConfirmed == true),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (phoneConfirmed == true) {
                    payload["phoneConfirmedAt"] = FieldValue.serverTimestamp()
                }
                ref.set(payload).await()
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

    // Aligned strictly with allow list: resource.data.status == 'OPEN' && driverMatchesRideTaxiType(uid, resource.data.taxiType)
    fun observeOpenRides(userId: String, taxiType: TaxiType): Flow<List<RideRequest>> =
        db.collection("rideRequests")
            .whereEqualTo("status", RideStatus.OPEN.name)
            .whereEqualTo("taxiType", taxiType.name)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(RideRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                logStreamErrorIfActive(userId, error, OperationType.LIST, "rideRequests?status=OPEN&taxiType=${taxiType.name}")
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
        pickupArea: String,
        pickupKey: String,
        pickupLat: Double?,
        pickupLng: Double?,
        dropoffArea: String,
        dropoffKey: String,
        dropoffLat: Double?,
        dropoffLng: Double?,
        distanceKm: Double,
        taxiType: TaxiType,
        shareMode: TaxiShareMode = TaxiShareMode.SHARED,
        passengersCount: Long,
        offeredFareDh: Long,
        note: String
    ): Result<String> {
        var docPath = "rideRequests"
        return try {
            val uid = requireUserId()
            val ref = db.collection("rideRequests").document()
            docPath = ref.path
            val minFare = NadorLocations.minFareDh(taxiType).toLong()
            val payload = mutableMapOf<String, Any>(
                "passengerId" to uid,
                "passengerName" to passengerName.trim().ifBlank { "راكب" }.take(60),
                "pickupArea" to pickupArea.trim().ifBlank { "الناظور" }.take(80),
                "dropoffArea" to dropoffArea.trim().ifBlank { "وجهة في الناظور" }.take(80),
                "pickupKey" to pickupKey.trim().ifBlank { "CENTRE" }.take(40),
                "dropoffKey" to dropoffKey.trim().ifBlank { "CORNICHE" }.take(40),
                "taxiType" to taxiType.name,
                "shareMode" to shareMode.name,
                "passengersCount" to passengersCount.coerceIn(1L, 6L),
                "offeredFareDh" to offeredFareDh.coerceIn(minFare, 2000L),
                "distanceKm" to distanceKm.coerceIn(0.1, 200.0),
                "status" to RideStatus.OPEN.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (pickupLat != null && pickupLng != null) {
                payload["pickupLat"] = pickupLat.coerceIn(-90.0, 90.0)
                payload["pickupLng"] = pickupLng.coerceIn(-180.0, 180.0)
            }
            if (dropoffLat != null && dropoffLng != null) {
                payload["dropoffLat"] = dropoffLat.coerceIn(-90.0, 90.0)
                payload["dropoffLng"] = dropoffLng.coerceIn(-180.0, 180.0)
            }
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

    suspend fun updateOpenRideOffer(
        rideId: String,
        offeredFareDh: Long,
        note: String,
        taxiType: TaxiType = TaxiType.PETIT
    ): Result<Unit> {
        var docPath = "rideRequests/$rideId"
        return try {
            requireUserId()
            require(rideId.isNotBlank())
            val ref = db.collection("rideRequests").document(rideId)
            docPath = ref.path
            val minFare = NadorLocations.minFareDh(taxiType).toLong()
            val updates = mutableMapOf<String, Any>(
                "offeredFareDh" to offeredFareDh.coerceIn(minFare, 2000L),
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
            val rideTaxiType = TaxiType.safeValueOf(ride.taxiType)
            val driverTaxiType = TaxiType.safeValueOf(driverProfile.taxiType)
            require(rideTaxiType == driverTaxiType) {
                "لا يمكن قبول طلب يخص صنف سيارة أجرة مختلف"
            }
            val ref = db.collection("rideRequests").document(ride.id)
            docPath = ref.path
            ref.update(
                mapOf(
                    "status" to RideStatus.ACCEPTED.name,
                    "assignedDriverId" to uid,
                    "assignedDriverName" to driverProfile.displayName.trim().ifBlank { "سائق طاكسي" }.take(60),
                    "assignedTaxiNumber" to driverProfile.taxiNumber.trim().take(20),
                    "agreedFareDh" to ride.offeredFareDh,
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

    suspend fun updateRideStatus(
        rideId: String,
        nextStatus: RideStatus,
        cancelledByRole: String? = null,
        cancelledByName: String? = null,
        cancellationReason: String? = null
    ): Result<Unit> {
        var docPath = "rideRequests/$rideId"
        return try {
            val uid = requireUserId()
            require(rideId.isNotBlank())
            val ref = db.collection("rideRequests").document(rideId)
            docPath = ref.path
            val payload = mutableMapOf<String, Any>(
                "status" to nextStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (nextStatus == RideStatus.CANCELLED) {
                val roleValue = cancelledByRole?.takeIf { it in setOf("PASSENGER", "DRIVER", "SYSTEM") }
                    ?: UserRole.PASSENGER.name
                payload["cancelledByRole"] = roleValue
                payload["cancelledById"] = uid
                cancelledByName?.trim()?.takeIf { it.isNotBlank() }?.let {
                    payload["cancelledByName"] = it.take(60)
                }
                cancellationReason?.trim()?.takeIf { it.isNotBlank() }?.let {
                    payload["cancellationReason"] = it.take(250)
                }
            }
            ref.update(payload).await()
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
            .whereEqualTo("passengerId", passengerId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(RideBid::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.rideId == rideId }
                    .sortedBy { it.bidFareDh }
            }
            .catch { error ->
                logStreamErrorIfActive(passengerId, error, OperationType.LIST, "rideBids?passengerId=$passengerId")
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
            val rideTaxiType = TaxiType.safeValueOf(ride.taxiType)
            val driverTaxiType = TaxiType.safeValueOf(driverProfile.taxiType)
            require(rideTaxiType == driverTaxiType) {
                "لا يمكن تقديم عرض لطلب يخص صنف سيارة أجرة مختلف"
            }
            val bidId = "${ride.id}_$uid"
            val ref = db.collection("rideBids").document(bidId)
            docPath = ref.path
            val existing = ref.get().await()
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
            val minFare = NadorLocations.minFareDh(TaxiType.safeValueOf(ride.taxiType)).toLong()
            batch.update(
                rideRef,
                mapOf(
                    "status" to RideStatus.ACCEPTED.name,
                    "assignedDriverId" to bid.driverId,
                    "assignedDriverName" to bid.driverName.trim().ifBlank { "سائق طاكسي" }.take(60),
                    "assignedTaxiNumber" to bid.taxiNumber.trim().take(20),
                    "agreedFareDh" to bid.bidFareDh.coerceIn(minFare, 2000L),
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

    suspend fun updateActiveRideDriverLocation(
        rideId: String,
        lat: Double,
        lng: Double
    ): Result<Unit> {
        var docPath = "rideRequests/$rideId"
        return try {
            requireUserId()
            if (rideId.isBlank()) return Result.success(Unit)
            val ref = db.collection("rideRequests").document(rideId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "driverLat" to lat.coerceIn(-90.0, 90.0),
                    "driverLng" to lng.coerceIn(-180.0, 180.0),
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

    // ─── In-Ride Live Chat ──────────────────────────────────────────────────

    fun observeRideMessages(
        rideId: String,
        currentUserId: String,
        role: UserRole
    ): Flow<List<ChatMessage>> {
        val filterField = if (role == UserRole.DRIVER) "driverId" else "passengerId"
        return db.collection("rideRequests")
            .document(rideId)
            .collection("messages")
            .whereEqualTo(filterField, currentUserId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }
            .catch { error ->
                logStreamErrorIfActive(
                    currentUserId,
                    error,
                    OperationType.LIST,
                    "rideRequests/$rideId/messages?$filterField=$currentUserId"
                )
                throw error
            }
    }

    suspend fun sendRideMessage(
        ride: RideRequest,
        senderName: String,
        senderRole: UserRole,
        text: String
    ): Result<Unit> {
        var docPath = "rideRequests/${ride.id}/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(500)
            require(cleanText.isNotEmpty()) { "يرجى كتابة رسالة" }
            require(ride.id.isNotBlank()) { "الرحلة غير صالحة" }
            require(ride.passengerId.isNotBlank() && ride.assignedDriverId.isNotBlank()) {
                "لا يمكن إرسال رسائل قبل قبول الرحلة"
            }
            val safeName = senderName.trim()
                .ifBlank { if (senderRole == UserRole.DRIVER) "سائق طاكسي" else "راكب" }
                .take(60)
            val msgRef = db.collection("rideRequests")
                .document(ride.id)
                .collection("messages")
                .document()
            docPath = msgRef.path
            msgRef.set(
                mapOf(
                    "rideId" to ride.id,
                    "passengerId" to ride.passengerId,
                    "driverId" to ride.assignedDriverId,
                    "senderId" to uid,
                    "senderName" to safeName,
                    "senderRole" to senderRole.name,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // ─── Admin Remote Updates & Live Broadcasts (/appConfig) ────────────────

    fun observeAppRelease(userId: String): Flow<AppReleaseConfig?> =
        db.collection("appConfig").document("appRelease")
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(AppReleaseConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logStreamErrorIfActive(userId, error, OperationType.GET, "appConfig/appRelease")
                throw error
            }

    fun observeAdminBroadcast(userId: String): Flow<AdminBroadcast?> =
        db.collection("appConfig").document("broadcast")
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(AdminBroadcast::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logStreamErrorIfActive(userId, error, OperationType.GET, "appConfig/broadcast")
                throw error
            }

    suspend fun publishAppRelease(
        latestVersionCode: Long,
        latestVersionName: String,
        title: String,
        releaseNotes: String,
        updateUrl: String,
        forceUpdate: Boolean
    ): Result<Unit> {
        val docPath = "appConfig/appRelease"
        return try {
            val uid = requireUserId()
            val cleanCode = latestVersionCode.coerceIn(1L, 99999L)
            val cleanName = latestVersionName.trim().take(24)
            val cleanTitle = title.trim().take(80)
            val cleanNotes = releaseNotes.trim().take(600)
            val cleanUrl = updateUrl.trim().take(300)
            require(cleanName.isNotEmpty()) { "يرجى إدخال اسم الإصدار" }
            require(cleanTitle.isNotEmpty()) { "يرجى إدخال عنوان التحديث" }
            require(cleanNotes.isNotEmpty()) { "يرجى كتابة وصف التحديث" }
            require(cleanUrl.isEmpty() || isValidHttpsUrl(cleanUrl)) {
                "يجب أن يبدأ الرابط بـ https://"
            }
            val payload = mutableMapOf<String, Any>(
                "latestVersionCode" to cleanCode,
                "latestVersionName" to cleanName,
                "title" to cleanTitle,
                "releaseNotes" to cleanNotes,
                "forceUpdate" to forceUpdate,
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanUrl.isNotEmpty()) {
                payload["updateUrl"] = cleanUrl
            }
            db.collection("appConfig").document("appRelease").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearAppRelease(): Result<Unit> {
        val docPath = "appConfig/appRelease"
        return try {
            requireUserId()
            db.collection("appConfig").document("appRelease").delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun publishAdminBroadcast(
        title: String,
        message: String,
        audience: BroadcastAudience,
        type: BroadcastType,
        actionUrl: String,
        actionLabel: String
    ): Result<Unit> {
        val docPath = "appConfig/broadcast"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            val cleanMessage = message.trim().take(600)
            val cleanUrl = actionUrl.trim().take(300)
            val cleanLabel = actionLabel.trim().take(40)
            require(cleanTitle.isNotEmpty()) { "يرجى إدخال عنوان الإشعار" }
            require(cleanMessage.isNotEmpty()) { "يرجى كتابة نص الإشعار أو التحديث" }
            require(cleanUrl.isEmpty() || isValidHttpsUrl(cleanUrl)) {
                "يجب أن يبدأ الرابط بـ https://"
            }
            val broadcastId = "bc_${System.currentTimeMillis()}"
            val payload = mutableMapOf<String, Any>(
                "broadcastId" to broadcastId,
                "title" to cleanTitle,
                "message" to cleanMessage,
                "targetAudience" to audience.name,
                "broadcastType" to type.name,
                "active" to true,
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanUrl.isNotEmpty()) {
                payload["actionUrl"] = cleanUrl
            }
            if (cleanLabel.isNotEmpty()) {
                payload["actionLabel"] = cleanLabel
            }
            db.collection("appConfig").document("broadcast").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deactivateAdminBroadcast(): Result<Unit> {
        val docPath = "appConfig/broadcast"
        return try {
            requireUserId()
            db.collection("appConfig").document("broadcast").delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun isValidHttpsUrl(url: String): Boolean {
        val regex = Regex("^https://[A-Za-z0-9._~:/?#\\[\\]@!$&'()*+,;=%-]+$")
        return regex.matches(url)
    }

    // ─── Active-Ride Confirmed Passenger Phone Sharing ───────────────────────

    fun observeRidePassengerContact(
        rideId: String,
        currentUserId: String,
        role: UserRole
    ): Flow<RideContactInfo?> {
        val filterField = if (role == UserRole.DRIVER) "driverId" else "passengerId"
        return db.collection("rideRequests")
            .document(rideId)
            .collection("contact")
            .whereEqualTo(filterField, currentUserId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(RideContactInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .firstOrNull { it.id == "passenger" || it.passengerPhone.isNotBlank() }
            }
            .catch { error ->
                logStreamErrorIfActive(
                    currentUserId,
                    error,
                    OperationType.LIST,
                    "rideRequests/$rideId/contact?$filterField=$currentUserId"
                )
                throw error
            }
    }

    suspend fun saveRidePassengerContact(
        ride: RideRequest,
        passengerPhone: String
    ): Result<Unit> {
        var docPath = "rideRequests/${ride.id}/contact/passenger"
        return try {
            val uid = requireUserId()
            val normalized = MoroccanPhoneHelper.normalize(passengerPhone).take(24)
            if (ride.id.isBlank() || ride.assignedDriverId.isBlank() || normalized.length < 9) {
                return Result.success(Unit)
            }
            val ref = db.collection("rideRequests")
                .document(ride.id)
                .collection("contact")
                .document("passenger")
            docPath = ref.path
            ref.set(
                mapOf(
                    "rideId" to ride.id,
                    "passengerId" to uid,
                    "driverId" to ride.assignedDriverId,
                    "passengerPhone" to normalized,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // ─── Ride Ratings (/rideRatings) ─────────────────────────────────────────

    fun observeAllRideRatings(userId: String): Flow<List<RideRating>> =
        db.collection("rideRatings")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(RideRating::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                logStreamErrorIfActive(userId, error, OperationType.LIST, "rideRatings")
                throw error
            }

    suspend fun submitRideRating(
        ride: RideRequest,
        stars: Int,
        comment: String
    ): Result<Unit> {
        val docPath = "rideRatings/${ride.id}"
        return try {
            val uid = requireUserId()
            require(ride.id.isNotBlank() && ride.assignedDriverId.isNotBlank()) {
                "الرحلة غير مكتملة أو لا يوجد سائق مسجل"
            }
            val safeStars = stars.coerceIn(1, 5).toLong()
            val cleanComment = comment.trim().take(300)
            val payload = mutableMapOf<String, Any>(
                "rideId" to ride.id,
                "passengerId" to uid,
                "driverId" to ride.assignedDriverId,
                "rating" to safeStars,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (cleanComment.isNotEmpty()) {
                payload["comment"] = cleanComment
            }
            db.collection("rideRatings").document(ride.id).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // ─── Lost & Found Board (/lostItems) ─────────────────────────────────────

    fun observeLostItems(userId: String): Flow<List<LostItemReport>> =
        db.collection("lostItems")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(LostItemReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                logStreamErrorIfActive(userId, error, OperationType.LIST, "lostItems")
                throw error
            }

    suspend fun createLostItem(
        reporterName: String,
        reporterRole: UserRole,
        title: String,
        category: LostItemCategory,
        description: String,
        area: String,
        rideDateLabel: String,
        contactHint: String
    ): Result<Unit> {
        var docPath = "lostItems"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "يرجى كتابة اسم الغرض المفقود" }
            val ref = db.collection("lostItems").document()
            docPath = ref.path
            val payload = mutableMapOf<String, Any>(
                "reporterId" to uid,
                "reporterName" to reporterName.trim().ifBlank { "مستخدم" }.take(60),
                "reporterRole" to reporterRole.name,
                "title" to cleanTitle,
                "category" to category.name,
                "status" to LostItemStatus.OPEN.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (description.isNotBlank()) payload["description"] = description.trim().take(400)
            if (area.isNotBlank()) payload["area"] = area.trim().take(80)
            if (rideDateLabel.isNotBlank()) payload["rideDateLabel"] = rideDateLabel.trim().take(60)
            if (contactHint.isNotBlank()) payload["contactHint"] = contactHint.trim().take(80)
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLostItemStatus(itemId: String, nextStatus: LostItemStatus): Result<Unit> {
        val docPath = "lostItems/$itemId"
        return try {
            requireUserId()
            require(itemId.isNotBlank())
            db.collection("lostItems").document(itemId).update(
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

    suspend fun deleteLostItem(itemId: String): Result<Unit> {
        val docPath = "lostItems/$itemId"
        return try {
            requireUserId()
            require(itemId.isNotBlank())
            db.collection("lostItems").document(itemId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeLostItemThreads(
        userId: String,
        itemId: String,
        isAdmin: Boolean
    ): Flow<List<LostItemChatThread>> {
        val base = db.collection("lostItems").document(itemId).collection("threads")
        val query = if (isAdmin) base else base.whereEqualTo("reporterId", userId)
        return query.snapshots()
            .map { snapshot ->
                snapshot.toObjects(LostItemChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                logStreamErrorIfActive(userId, error, OperationType.LIST, "lostItems/$itemId/threads")
                throw error
            }
    }

    fun observeLostItemMessages(
        userId: String,
        itemId: String,
        participantId: String
    ): Flow<List<LostItemChatMessage>> =
        db.collection("lostItems")
            .document(itemId)
            .collection("threads")
            .document(participantId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(LostItemChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logStreamErrorIfActive(
                    userId,
                    error,
                    OperationType.LIST,
                    "lostItems/$itemId/threads/$participantId/messages"
                )
                throw error
            }

    suspend fun sendLostItemMessage(
        item: LostItemReport,
        participantId: String,
        senderName: String,
        senderRole: UserRole,
        text: String
    ): Result<Unit> {
        var docPath = "lostItems/${item.id}/threads/$participantId"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(500)
            require(item.id.isNotBlank() && participantId.isNotBlank()) { "معرف البلاغ أو المحادثة غير صالح" }
            require(cleanText.isNotEmpty()) { "يرجى كتابة رسالة" }
            val safeName = senderName.trim().ifBlank { "مستخدم" }.take(60)
            val threadRef = db.collection("lostItems")
                .document(item.id)
                .collection("threads")
                .document(participantId)
            val msgRef = threadRef.collection("messages").document()
            docPath = msgRef.path

            val threadSnap = threadRef.get().await()
            val batch = db.batch()
            if (!threadSnap.exists()) {
                require(uid == participantId && item.reporterId != uid) { "لا يمكنك بدء محادثة مع نفسك" }
                batch.set(
                    threadRef,
                    mapOf(
                        "itemId" to item.id,
                        "reporterId" to item.reporterId,
                        "participantId" to participantId,
                        "participantName" to safeName,
                        "participantRole" to senderRole.name,
                        "lastMessage" to cleanText,
                        "lastSenderId" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val updates = mutableMapOf<String, Any>(
                    "lastMessage" to cleanText,
                    "lastSenderId" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (uid == participantId) {
                    updates["participantName"] = safeName
                }
                batch.update(threadRef, updates)
            }
            batch.set(
                msgRef,
                mapOf(
                    "itemId" to item.id,
                    "threadId" to participantId,
                    "senderId" to uid,
                    "senderName" to safeName,
                    "senderRole" to senderRole.name,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // ─── Driver-Only, Class-Isolated Emergency SOS (/sosAlerts/{driverId}) ───

    fun observeActiveSosAlerts(
        userId: String,
        taxiType: TaxiType
    ): Flow<List<SosAlert>> =
        db.collection("sosAlerts")
            .whereEqualTo("status", SosStatus.ACTIVE.name)
            .whereEqualTo("taxiType", taxiType.name)
            .snapshots()
            .map { snapshot ->
                val now = System.currentTimeMillis()
                snapshot.toObjects(SosAlert::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { alert ->
                        val created = alert.createdAt?.toDate()?.time ?: now
                        (now - created) < SOS_ALERT_TTL_MS
                    }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                logStreamErrorIfActive(
                    userId,
                    error,
                    OperationType.LIST,
                    "sosAlerts?status=ACTIVE&taxiType=${taxiType.name}"
                )
                throw error
            }

    suspend fun sendSosAlert(
        profile: UserProfile,
        taxiType: TaxiType,
        lat: Double,
        lng: Double,
        area: String,
        rideId: String,
        note: String
    ): Result<Unit> {
        var docPath = "sosAlerts/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("sosAlerts").document(uid)
            docPath = ref.path
            val safeLat = lat.coerceIn(-90.0, 90.0)
            val safeLng = lng.coerceIn(-180.0, 180.0)
            val safeName = profile.displayName.trim().ifBlank { "سائق طاكسي" }.take(60)
            val existingSnap = ref.get().await()
            if (!existingSnap.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "driverId" to uid,
                    "driverName" to safeName,
                    "taxiType" to taxiType.name,
                    "lat" to safeLat,
                    "lng" to safeLng,
                    "status" to SosStatus.ACTIVE.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (profile.taxiNumber.isNotBlank()) payload["taxiNumber"] = profile.taxiNumber.trim().take(20)
                if (profile.vehicleModel.isNotBlank()) payload["vehicleModel"] = profile.vehicleModel.trim().take(50)
                if (area.isNotBlank()) payload["area"] = area.trim().take(100)
                if (rideId.isNotBlank()) payload["rideId"] = rideId.trim().take(128)
                if (note.isNotBlank()) payload["note"] = note.trim().take(160)
                ref.set(payload).await()
            } else {
                val existingStatus = existingSnap.getString("status") ?: SosStatus.RESOLVED.name
                val updates = mutableMapOf<String, Any>(
                    "driverName" to safeName,
                    "lat" to safeLat,
                    "lng" to safeLng,
                    "status" to SosStatus.ACTIVE.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                updates["taxiNumber"] = profile.taxiNumber.trim().take(20)
                updates["vehicleModel"] = profile.vehicleModel.trim().take(50)
                updates["area"] = area.trim().take(100)
                updates["rideId"] = rideId.trim().take(128)
                updates["note"] = note.trim().take(160)
                if (existingStatus == SosStatus.RESOLVED.name) {
                    updates["createdAt"] = FieldValue.serverTimestamp()
                    updates["taxiType"] = taxiType.name
                }
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSosLocation(
        lat: Double,
        lng: Double,
        area: String? = null
    ): Result<Unit> {
        var docPath = "sosAlerts/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("sosAlerts").document(uid)
            docPath = ref.path
            val updates = mutableMapOf<String, Any>(
                "lat" to lat.coerceIn(-90.0, 90.0),
                "lng" to lng.coerceIn(-180.0, 180.0),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!area.isNullOrBlank()) updates["area"] = area.trim().take(100)
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun resolveSosAlert(): Result<Unit> {
        var docPath = "sosAlerts/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("sosAlerts").document(uid)
            docPath = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                return Result.success(Unit)
            }
            ref.update(
                mapOf(
                    "status" to SosStatus.RESOLVED.name,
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
