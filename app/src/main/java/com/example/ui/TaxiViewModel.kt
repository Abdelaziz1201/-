package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BidStatus
import com.example.data.DriverApplication
import com.example.data.DriverApprovalStatus
import com.example.data.DriverDocType
import com.example.data.EarningsEntry
import com.example.data.ManualTrip
import com.example.data.NadorLocations
import com.example.data.OnlineDriver
import com.example.location.GeoPoint
import com.example.data.PrivateUserInfo
import com.example.data.RideBid
import com.example.data.RideRequest
import com.example.data.RideStatus
import com.example.data.TaxiRepository
import com.example.data.TaxiType
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.data.friendlyFirestoreErrorMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class TaxiTab(val labelAr: String) {
    RADAR("الطلبات"),
    ACTIVE("رحلتي"),
    EARNINGS("المداخيل"),
    ADMIN("الإدارة"),
    PROFILE("حسابي")
}

enum class TaxiFilter(val labelAr: String) {
    ALL("الكل"),
    PETIT("طاكسي صغير"),
    GRAND("طاكسي كبير")
}

@OptIn(ExperimentalCoroutinesApi::class)
class TaxiViewModel(
    private val repository: TaxiRepository,
    val currentUserId: String,
    private val initialDisplayName: String,
    private val initialEmail: String,
    val isAdmin: Boolean = false
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(TaxiTab.RADAR)
    val selectedTab: StateFlow<TaxiTab> = _selectedTab.asStateFlow()

    private val _taxiFilter = MutableStateFlow(TaxiFilter.ALL)
    val taxiFilter: StateFlow<TaxiFilter> = _taxiFilter.asStateFlow()

    private val _selectedRideIdOnMap = MutableStateFlow<String?>(null)
    val selectedRideIdOnMap: StateFlow<String?> = _selectedRideIdOnMap.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    private val _onboardingError = MutableStateFlow<String?>(null)
    val onboardingError: StateFlow<String?> = _onboardingError.asStateFlow()

    private val _userLocation = MutableStateFlow<GeoPoint?>(null)
    val userLocation: StateFlow<GeoPoint?> = _userLocation.asStateFlow()

    private val _selectedDriverDocs = MutableStateFlow<Map<DriverDocType, String>?>(null)
    val selectedDriverDocs: StateFlow<Map<DriverDocType, String>?> = _selectedDriverDocs.asStateFlow()

    private val _isLoadingDocs = MutableStateFlow(false)
    val isLoadingDocs: StateFlow<Boolean> = _isLoadingDocs.asStateFlow()

    private var presenceSyncedForKey: String? = null
    private var previousPassengerOpenRideId: String? = null

    val userProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catchFirestore("observeUserProfile")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val myDriverApplication: StateFlow<UiState<DriverApplication?>> =
        repository.observeMyDriverApplication(currentUserId)
            .map<DriverApplication?, UiState<DriverApplication?>> { UiState.Success(it) }
            .catchFirestore("observeMyDriverApplication")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val allDriverApplications: StateFlow<UiState<List<DriverApplication>>> =
        if (isAdmin) {
            repository.observeAllDriverApplications(currentUserId)
                .map<List<DriverApplication>, UiState<List<DriverApplication>>> { UiState.Success(it) }
                .catchFirestore("observeAllDriverApplications")
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
        } else {
            MutableStateFlow<UiState<List<DriverApplication>>>(UiState.Success(emptyList())).asStateFlow()
        }

    val isDriverApproved: StateFlow<Boolean> =
        myDriverApplication
            .map { state ->
                isAdmin || (state as? UiState.Success)?.data?.let {
                    DriverApprovalStatus.safeValueOf(it.status) == DriverApprovalStatus.APPROVED
                } == true
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), isAdmin)

    val privateInfo: StateFlow<UiState<PrivateUserInfo?>> =
        repository.observePrivateInfo(currentUserId)
            .map<PrivateUserInfo?, UiState<PrivateUserInfo?>> { UiState.Success(it) }
            .catchFirestore("observePrivateInfo")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val onlineDrivers: StateFlow<UiState<List<OnlineDriver>>> =
        repository.observeOnlineDrivers(currentUserId)
            .map<List<OnlineDriver>, UiState<List<OnlineDriver>>> { UiState.Success(it) }
            .catchFirestore("observeOnlineDrivers")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val openRides: StateFlow<UiState<List<RideRequest>>> =
        repository.observeOpenRides(currentUserId)
            .map<List<RideRequest>, UiState<List<RideRequest>>> { UiState.Success(it) }
            .catchFirestore("observeOpenRides")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val driverRides: StateFlow<UiState<List<RideRequest>>> =
        repository.observeDriverRides(currentUserId)
            .map<List<RideRequest>, UiState<List<RideRequest>>> { UiState.Success(it) }
            .catchFirestore("observeDriverRides")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val passengerRides: StateFlow<UiState<List<RideRequest>>> =
        repository.observePassengerRides(currentUserId)
            .map<List<RideRequest>, UiState<List<RideRequest>>> { UiState.Success(it) }
            .catchFirestore("observePassengerRides")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val driverBids: StateFlow<UiState<List<RideBid>>> =
        repository.observeDriverBids(currentUserId)
            .map<List<RideBid>, UiState<List<RideBid>>> { UiState.Success(it) }
            .catchFirestore("observeDriverBids")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val manualTrips: StateFlow<UiState<List<ManualTrip>>> =
        repository.observeManualTrips(currentUserId)
            .map<List<ManualTrip>, UiState<List<ManualTrip>>> { UiState.Success(it) }
            .catchFirestore("observeManualTrips")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    init {
        // Only publish drivers to /onlineDrivers after explicit admin approval
        viewModelScope.launch {
            combine(userProfile, isDriverApproved) { pState, approved -> pState to approved }
                .collect { (state, approved) ->
                    val profile = (state as? UiState.Success)?.data ?: return@collect
                    val syncKey = "${approved}_${profile.role}_${profile.online}_${profile.taxiType}_${profile.taxiNumber}_${profile.preferredZone}_${profile.displayName}"
                    if (syncKey != presenceSyncedForKey) {
                        presenceSyncedForKey = syncKey
                        repository.syncOnlineDriverPresence(profile, canGoOnline = approved)
                    }
                }
        }
        // Automatically move passenger to Active Ride tab the moment a driver accepts their open ride
        viewModelScope.launch {
            passengerRides.collect { state ->
                val rides = (state as? UiState.Success)?.data ?: return@collect
                val openRide = rides.firstOrNull { RideStatus.safeValueOf(it.status) == RideStatus.OPEN }
                val acceptedNow = previousPassengerOpenRideId?.let { prevId ->
                    rides.firstOrNull { it.id == prevId && RideStatus.safeValueOf(it.status).isActive }
                }
                if (acceptedNow != null) {
                    emitMessage("قبل السائق ${acceptedNow.assignedDriverName.ifBlank { "طاكسي" }} رحلتك!")
                    _selectedTab.value = TaxiTab.ACTIVE
                }
                previousPassengerOpenRideId = openRide?.id
            }
        }
    }

    // Watch bids for passenger's latest OPEN ride request
    val passengerBidsForCurrentRide: StateFlow<List<RideBid>> =
        passengerRides
            .flatMapLatest { state ->
                val openRide = (state as? UiState.Success)?.data
                    ?.firstOrNull { RideStatus.safeValueOf(it.status) == RideStatus.OPEN }
                if (openRide == null) {
                    flowOf(emptyList())
                } else {
                    repository.observePassengerBidsForRide(currentUserId, openRide.id)
                        .catch { error ->
                            val fs = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (fs == null && error is CancellationException) throw error
                            Log.w(TAG, "Error observing passenger bids", fs ?: error)
                            emit(emptyList())
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    // Combined driver earnings ledger (completed app rides + manual street-hail trips)
    val earningsEntries: StateFlow<List<EarningsEntry>> =
        combine(driverRides, manualTrips) { driverState, manualState ->
            val appTrips = (driverState as? UiState.Success)?.data.orEmpty()
                .filter { RideStatus.safeValueOf(it.status) == RideStatus.COMPLETED }
                .map { ride ->
                    EarningsEntry(
                        id = "app_${ride.id}",
                        pickup = ride.pickupArea,
                        dropoff = ride.dropoffArea,
                        fareDh = if (ride.agreedFareDh > 0L) ride.agreedFareDh else ride.offeredFareDh,
                        taxiType = TaxiType.safeValueOf(ride.taxiType),
                        sourceLabel = "تطبيق",
                        timestampMillis = ride.updatedAt?.toDate()?.time
                            ?: ride.createdAt?.toDate()?.time
                            ?: System.currentTimeMillis()
                    )
                }
            val streetTrips = (manualState as? UiState.Success)?.data.orEmpty()
                .map { trip ->
                    EarningsEntry(
                        id = "manual_${trip.id}",
                        pickup = trip.pickup,
                        dropoff = trip.dropoff,
                        fareDh = trip.fareDh,
                        taxiType = TaxiType.safeValueOf(trip.taxiType),
                        sourceLabel = "شارع",
                        timestampMillis = trip.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                }
            (appTrips + streetTrips).sortedByDescending { it.timestampMillis }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    fun selectTab(tab: TaxiTab) {
        _selectedTab.value = tab
    }

    fun selectFilter(filter: TaxiFilter) {
        _taxiFilter.value = filter
    }

    fun selectRideOnMap(rideId: String?) {
        _selectedRideIdOnMap.value = rideId
    }

    private fun currentProfileOrDefault(): UserProfile {
        return (userProfile.value as? UiState.Success)?.data
            ?: UserProfile(
                userId = currentUserId,
                displayName = initialDisplayName.ifBlank { "سائق الناظور" },
                role = UserRole.DRIVER.name,
                taxiType = TaxiType.PETIT.name
            )
    }

    fun confirmOnboarding(
        displayName: String,
        phone: String,
        role: UserRole,
        taxiType: TaxiType,
        taxiNumber: String,
        vehicleModel: String,
        preferredZone: String,
        cinBase64: String?,
        proCardBase64: String?,
        trustLicenseBase64: String?
    ) {
        if (role == UserRole.DRIVER && !isAdmin) {
            if (taxiNumber.trim().isEmpty()) {
                _onboardingError.value = "يرجى إدخال رقم سيارة الأجرة"
                return
            }
            if (cinBase64.isNullOrBlank() || proCardBase64.isNullOrBlank() || trustLicenseBase64.isNullOrBlank()) {
                _onboardingError.value = "يرجى إرفاق صور البطاقة الوطنية وبطاقة السائق المهني ورخصة الثقة"
                return
            }
        }
        viewModelScope.launch {
            _isBusy.value = true
            _onboardingError.value = null
            repository.createConfirmedProfile(
                displayName = displayName,
                email = initialEmail,
                phone = phone,
                role = role,
                taxiType = taxiType,
                taxiNumber = taxiNumber,
                vehicleModel = vehicleModel,
                preferredZone = preferredZone,
                isAdminAccount = isAdmin,
                cinBase64 = cinBase64,
                proCardBase64 = proCardBase64,
                trustLicenseBase64 = trustLicenseBase64
            ).onSuccess {
                _selectedTab.value = TaxiTab.RADAR
                emitMessage(
                    when {
                        role == UserRole.PASSENGER -> "مرحباً بك! يمكنك الآن رؤية السائقين وطلب رحلتك"
                        isAdmin -> "مرحباً بك في حساب الإدارة!"
                        else -> "تم إرسال طلبك ووثائقك بنجاح — بانتظار موافقة مسؤول التطبيق"
                    }
                )
            }.onFailure {
                val msg = friendlyFirestoreErrorMessage(it)
                _onboardingError.value = msg
                emitMessage(msg)
            }
            _isBusy.value = false
        }
    }

    fun submitDriverVerification(
        displayName: String,
        phone: String,
        taxiType: TaxiType,
        taxiNumber: String,
        vehicleModel: String,
        preferredZone: String,
        cinBase64: String?,
        proCardBase64: String?,
        trustLicenseBase64: String?
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val existing = (myDriverApplication.value as? UiState.Success)?.data
            repository.submitDriverApplication(
                displayName = displayName,
                phone = phone,
                email = initialEmail,
                taxiType = taxiType,
                taxiNumber = taxiNumber,
                vehicleModel = vehicleModel,
                preferredZone = preferredZone,
                cinBase64 = cinBase64,
                proCardBase64 = proCardBase64,
                trustLicenseBase64 = trustLicenseBase64,
                existingApp = existing
            ).onSuccess {
                emitMessage("تم إرسال وثائقك بنجاح! طلبك الآن قيد مراجعة الإدارة")
            }.onFailure {
                emitMessage(friendlyFirestoreErrorMessage(it))
            }
            _isBusy.value = false
        }
    }

    fun loadDriverDocs(driverId: String) {
        viewModelScope.launch {
            _isLoadingDocs.value = true
            _selectedDriverDocs.value = null
            repository.fetchDriverDocImages(driverId)
                .onSuccess { _selectedDriverDocs.value = it }
                .onFailure { emitMessage(friendlyFirestoreErrorMessage(it)) }
            _isLoadingDocs.value = false
        }
    }

    fun clearDriverDocs() {
        _selectedDriverDocs.value = null
    }

    fun reviewDriverApplication(driverId: String, decision: DriverApprovalStatus, note: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.reviewDriverApplication(driverId, decision, note)
                .onSuccess {
                    emitMessage(
                        if (decision == DriverApprovalStatus.APPROVED) "تمت الموافقة على السائق وتفعيل حسابه بنجاح!"
                        else "تم رفض طلب السائق وإرسال ملاحظتك إليه"
                    )
                }
                .onFailure { emitMessage(friendlyFirestoreErrorMessage(it)) }
            _isBusy.value = false
        }
    }

    fun toggleOnline(online: Boolean) {
        if (online && !isDriverApproved.value) {
            emitMessage("لا يمكنك الاتصال قبل موافقة الإدارة على وثائقك")
            return
        }
        viewModelScope.launch {
            repository.setOnlineStatus(online, currentProfileOrDefault(), canGoOnline = isDriverApproved.value)
                .onSuccess {
                    emitMessage(if (online) "أصبحت الآن متصلاً وتظهر للركاب في الناظور" else "تم تحويل حالتك إلى غير متصل")
                }
                .onFailure { emitMessage(friendlyFirestoreErrorMessage(it)) }
        }
    }

    fun switchRole(role: UserRole) {
        viewModelScope.launch {
            repository.switchRole(role, currentProfileOrDefault(), canGoOnline = isDriverApproved.value)
                .onSuccess {
                    emitMessage(
                        if (role == UserRole.DRIVER) {
                            if (isDriverApproved.value) "تم التبديل إلى وضع السائق"
                            else "يرجى إكمال وثائق السائق وانتظار موافقة الإدارة"
                        } else "تم التبديل إلى وضع الراكب (لطلب طاكسي)"
                    )
                    _selectedTab.value = TaxiTab.RADAR
                }
                .onFailure { emitMessage(friendlyFirestoreErrorMessage(it)) }
        }
    }

    fun acceptRideAtOffer(ride: RideRequest) {
        if (!isDriverApproved.value) {
            emitMessage("حساب السائق قيد المراجعة — لا يمكن قبول الرحلات قبل موافقة الإدارة")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.acceptRideAtOfferedFare(ride, currentProfileOrDefault())
                .onSuccess {
                    emitMessage("تم قبول الرحلة بسعر ${ride.offeredFareDh} د.م.!")
                    _selectedTab.value = TaxiTab.ACTIVE
                }
                .onFailure { emitMessage(friendlyFirestoreErrorMessage(it)) }
            _isBusy.value = false
        }
    }

    fun submitBid(ride: RideRequest, bidFareDh: Long, etaMinutes: Long) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitOrUpdateBid(ride, currentProfileOrDefault(), bidFareDh, etaMinutes)
                .onSuccess {
                    emitMessage("تم إرسال عرضك بـ $bidFareDh د.م. بنجاح")
                }
                .onFailure { emitMessage(friendlyFirestoreErrorMessage(it)) }
            _isBusy.value = false
        }
    }

    fun withdrawBid(bid: RideBid) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.withdrawBid(bid.id)
                .onSuccess { emitMessage("تم سحب عرضك") }
                .onFailure { emitMessage(friendlyFirestoreErrorMessage(it)) }
            _isBusy.value = false
        }
    }

    fun updateRideStatus(rideId: String, nextStatus: RideStatus) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateRideStatus(rideId, nextStatus)
                .onSuccess {
                    val msg = when (nextStatus) {
                        RideStatus.EN_ROUTE -> "تم إبلاغ الراكب أنك في الطريق"
                        RideStatus.ARRIVED -> "تم إبلاغ الراكب بوصولك"
                        RideStatus.IN_PROGRESS -> "بداية الرحلة — طريق السلامة!"
                        RideStatus.COMPLETED -> "تم إتمام الرحلة وإضافتها لمداخيلك"
                        RideStatus.CANCELLED -> "تم إلغاء الرحلة"
                        else -> "تم تحديث حالة الرحلة"
                    }
                    emitMessage(msg)
                    if (nextStatus == RideStatus.COMPLETED) {
                        _selectedTab.value = TaxiTab.EARNINGS
                    }
                }
                .onFailure { emitMessage(friendlyFirestoreErrorMessage(it)) }
            _isBusy.value = false
        }
    }

    fun updateUserLocation(point: GeoPoint) {
        _userLocation.value = point
        val profile = (userProfile.value as? UiState.Success)?.data ?: return
        if (isDriverApproved.value && UserRole.safeValueOf(profile.role) == UserRole.DRIVER && profile.online) {
            viewModelScope.launch {
                repository.updateOnlineDriverLocation(point.latitude, point.longitude)
            }
        }
    }

    fun showMessage(message: String) {
        emitMessage(message)
    }

    fun createPassengerRide(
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
        passengersCount: Long,
        offeredFareDh: Long,
        note: String
    ) {
        val cleanPickup = pickupArea.trim()
        val cleanDropoff = dropoffArea.trim()
        if (cleanPickup.isEmpty() || cleanDropoff.isEmpty()) {
            emitMessage("يرجى تحديد نقطة الانطلاق والوجهة")
            return
        }
        if (cleanPickup.equals(cleanDropoff, ignoreCase = true) && pickupKey != "CUSTOM" && pickupKey == dropoffKey) {
            emitMessage("يرجى اختيار وجهة مختلفة عن نقطة الانطلاق")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val name = currentProfileOrDefault().displayName.ifBlank { "راكب" }
            repository.createRideRequest(
                passengerName = name,
                pickupArea = cleanPickup,
                pickupKey = pickupKey,
                pickupLat = pickupLat,
                pickupLng = pickupLng,
                dropoffArea = cleanDropoff,
                dropoffKey = dropoffKey,
                dropoffLat = dropoffLat,
                dropoffLng = dropoffLng,
                distanceKm = distanceKm,
                taxiType = taxiType,
                passengersCount = passengersCount,
                offeredFareDh = offeredFareDh,
                note = note
            )
                .onSuccess {
                    emitMessage("تم نشر طلبك بنجاح! بانتظار عروض السائقين")
                }
                .onFailure { emitMessage(friendlyFirestoreErrorMessage(it)) }
            _isBusy.value = false
        }
    }

    fun updateOpenRideOffer(rideId: String, newFareDh: Long, note: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateOpenRideOffer(rideId, newFareDh, note)
                .onSuccess { emitMessage("تم تحديث السعر المقترح إلى $newFareDh د.م.") }
                .onFailure { emitMessage(friendlyFirestoreErrorMessage(it)) }
            _isBusy.value = false
        }
    }

    fun passengerAcceptBid(ride: RideRequest, bid: RideBid) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.passengerAcceptBid(ride, bid)
                .onSuccess {
                    emitMessage("تم قبول عرض السائق ${bid.driverName} بـ ${bid.bidFareDh} د.م.")
                    _selectedTab.value = TaxiTab.ACTIVE
                }
                .onFailure { emitMessage(friendlyFirestoreErrorMessage(it)) }
            _isBusy.value = false
        }
    }

    fun passengerRejectBid(bid: RideBid) {
        viewModelScope.launch {
            repository.passengerRejectBid(bid.id)
                .onSuccess { emitMessage("تم رفض العرض") }
                .onFailure { emitMessage(friendlyFirestoreErrorMessage(it)) }
        }
    }

    fun addManualTrip(
        pickup: String,
        dropoff: String,
        fareDh: Long,
        taxiType: TaxiType,
        passengersCount: Long,
        note: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.addManualTrip(pickup, dropoff, fareDh, taxiType, passengersCount, note)
                .onSuccess { emitMessage("تم تسجيل الرحلة ($fareDh د.م.) في مداخيلك") }
                .onFailure { emitMessage(friendlyFirestoreErrorMessage(it)) }
            _isBusy.value = false
        }
    }

    fun deleteManualTrip(tripId: String) {
        viewModelScope.launch {
            repository.deleteManualTrip(tripId)
                .onSuccess { emitMessage("تم حذف السجل") }
                .onFailure { emitMessage(friendlyFirestoreErrorMessage(it)) }
        }
    }

    fun saveDriverProfile(
        displayName: String,
        role: UserRole,
        taxiType: TaxiType,
        taxiNumber: String,
        licenseNumber: String,
        vehicleModel: String,
        preferredZone: String,
        phone: String,
        online: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val profileRes = repository.updateProfile(
                displayName = displayName,
                role = role,
                taxiType = taxiType,
                taxiNumber = taxiNumber,
                licenseNumber = licenseNumber,
                vehicleModel = vehicleModel,
                preferredZone = preferredZone,
                online = online,
                canGoOnline = isDriverApproved.value
            )
            val phoneRes = repository.updatePrivatePhone(phone, initialEmail)
            if (profileRes.isSuccess && phoneRes.isSuccess) {
                emitMessage("تم حفظ بيانات السائق بنجاح")
            } else {
                val err = profileRes.exceptionOrNull() ?: phoneRes.exceptionOrNull()
                if (err != null) emitMessage(friendlyFirestoreErrorMessage(err))
            }
            _isBusy.value = false
        }
    }

    private fun emitMessage(message: String) {
        _snackbarMessage.tryEmit(message)
    }

    private fun <T> kotlinx.coroutines.flow.Flow<UiState<T>>.catchFirestore(
        label: String
    ): kotlinx.coroutines.flow.Flow<UiState<T>> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error in $label", rootError)
        emit(UiState.Error(friendlyFirestoreErrorMessage(rootError)))
    }

    private companion object {
        const val TAG = "TaxiViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
