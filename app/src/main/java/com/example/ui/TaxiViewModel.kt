package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.RideSoundEvent
import com.example.audio.RideSoundManager
import com.example.data.AdminBroadcast
import com.example.data.AppReleaseConfig
import com.example.data.BidStatus
import com.example.data.BroadcastAudience
import com.example.data.BroadcastType
import com.example.data.ChatMessage
import com.example.data.DriverApplication
import com.example.data.DriverApprovalStatus
import com.example.data.DriverDocType
import com.example.data.EarningsEntry
import com.example.data.LostItemCategory
import com.example.data.LostItemChatMessage
import com.example.data.LostItemChatThread
import com.example.data.LostItemReport
import com.example.data.LostItemStatus
import com.example.data.ManualTrip
import com.example.data.MoroccanPhoneHelper
import com.example.data.NadorLocations
import com.example.data.OnlineDriver
import com.example.data.RIDE_REQUEST_TTL_MS
import com.example.location.GeoPoint
import com.example.notifications.RideNotificationHelper
import com.example.data.PrivateUserInfo
import com.example.data.RegisteredPassengerItem
import com.example.data.RideBid
import com.example.data.RideContactInfo
import com.example.data.RideRating
import com.example.data.RideRequest
import com.example.data.RideStatus
import com.example.data.SosAlert
import com.example.data.SosStatus
import com.example.data.TaxiRepository
import com.example.data.TaxiShareMode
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
    LOST_FOUND("الضائعات"),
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
    val isAdmin: Boolean = false,
    private val appContext: Context? = null,
    private val initialPhoneNumber: String = ""
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(TaxiTab.RADAR)
    val selectedTab: StateFlow<TaxiTab> = _selectedTab.asStateFlow()

    private val _taxiFilter = MutableStateFlow(TaxiFilter.ALL)
    val taxiFilter: StateFlow<TaxiFilter> = _taxiFilter.asStateFlow()

    private val _selectedRideIdOnMap = MutableStateFlow<String?>(null)
    val selectedRideIdOnMap: StateFlow<String?> = _selectedRideIdOnMap.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _isSendingMessage = MutableStateFlow(false)
    val isSendingMessage: StateFlow<Boolean> = _isSendingMessage.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    private val _soundEvent = MutableSharedFlow<RideSoundEvent>(extraBufferCapacity = 6)
    val soundEvent: SharedFlow<RideSoundEvent> = _soundEvent.asSharedFlow()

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
    private var hasLoadedInitialPassengerRides = false
    private val previousPassengerRideStatuses = mutableMapOf<String, RideStatus>()
    private var hasLoadedInitialDriverRides = false
    private val previousDriverRideStatuses = mutableMapOf<String, RideStatus>()
    private val emittedSoundKeys = mutableSetOf<String>()
    private var trackedChatRideId: String? = null
    private val seenChatMessageIds = mutableSetOf<String>()
    private var lastSyncedDriverLocation: GeoPoint? = null
    private var lastSyncedDriverLocationMs: Long = 0L
    private var lastSyncedRideLocation: GeoPoint? = null
    private var lastSyncedRideLocationMs: Long = 0L
    private var lastSyncedRideId: String? = null
    private var hasLoadedInitialOpenRideAlerts = false
    private val alertedOpenRideIds = mutableSetOf<String>()
    private var sharedContactRideKey: String? = null
    private val expiredCancelRequestedIds = mutableSetOf<String>()
    private var hasLoadedInitialSosAlerts = false
    private val alertedSosAlertIds = mutableSetOf<String>()
    private var lastSyncedSosLocation: GeoPoint? = null
    private var lastSyncedSosLocationMs: Long = 0L

    private val _pendingRateRide = MutableStateFlow<RideRequest?>(null)
    val pendingRateRide: StateFlow<RideRequest?> = _pendingRateRide.asStateFlow()

    private val _focusedSosAlertId = MutableStateFlow<String?>(null)
    val focusedSosAlertId: StateFlow<String?> = _focusedSosAlertId.asStateFlow()

    val isSosAlarmPlaying: StateFlow<Boolean> = RideSoundManager.isSosAlarmPlaying

    val userProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catchFirestore("observeUserProfile")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val appRelease: StateFlow<AppReleaseConfig?> =
        repository.observeAppRelease(currentUserId)
            .catch { error ->
                val fs = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fs == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing appRelease", fs ?: error)
                emit(null)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val adminBroadcast: StateFlow<AdminBroadcast?> =
        repository.observeAdminBroadcast(currentUserId)
            .catch { error ->
                val fs = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fs == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing adminBroadcast", fs ?: error)
                emit(null)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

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

    val adminPassengers: StateFlow<UiState<List<RegisteredPassengerItem>>> =
        if (isAdmin) {
            combine(
                repository.observeRegisteredPassengers(currentUserId),
                repository.observeAllPrivateInfosForAdmin(currentUserId)
                    .catch { error ->
                        val fs = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fs == null && error is CancellationException) throw error
                        Log.w(TAG, "Error observing admin private infos", fs ?: error)
                        emit(emptyMap())
                    }
            ) { profiles, privateInfos ->
                val list = profiles.map { profile ->
                    val uid = profile.userId.ifBlank { profile.id }
                    RegisteredPassengerItem(
                        userId = uid,
                        profile = profile,
                        privateInfo = privateInfos[uid]
                    )
                }
                UiState.Success(list) as UiState<List<RegisteredPassengerItem>>
            }
                .catchFirestore("observeRegisteredPassengers")
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
        } else {
            MutableStateFlow<UiState<List<RegisteredPassengerItem>>>(UiState.Success(emptyList())).asStateFlow()
        }

    val adminAllRides: StateFlow<UiState<List<RideRequest>>> =
        if (isAdmin) {
            repository.observeAllRidesForAdmin(currentUserId)
                .map<List<RideRequest>, UiState<List<RideRequest>>> { UiState.Success(it) }
                .catchFirestore("observeAllRidesForAdmin")
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
        } else {
            MutableStateFlow<UiState<List<RideRequest>>>(UiState.Success(emptyList())).asStateFlow()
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

    val lockedDriverTaxiType: StateFlow<TaxiType?> =
        myDriverApplication.map { appState ->
            val app = (appState as? UiState.Success)?.data
            app?.let { TaxiType.safeValueOf(it.taxiType) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val isDriverTaxiTypeLocked: StateFlow<Boolean> =
        lockedDriverTaxiType
            .map { it != null }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val openRides: StateFlow<UiState<List<RideRequest>>> =
        combine(userProfile, myDriverApplication, isDriverApproved) { pState, appState, approved ->
            val profile = (pState as? UiState.Success)?.data
            val app = (appState as? UiState.Success)?.data
            val isDriver = profile != null && UserRole.safeValueOf(profile.role) == UserRole.DRIVER
            if (!isDriver || !approved) {
                null
            } else {
                app?.let { TaxiType.safeValueOf(it.taxiType) } ?: TaxiType.safeValueOf(profile.taxiType)
            }
        }
            .flatMapLatest { driverTaxiType ->
                if (driverTaxiType == null) {
                    flowOf<UiState<List<RideRequest>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeOpenRides(currentUserId, driverTaxiType)
                        .map<List<RideRequest>, UiState<List<RideRequest>>> { UiState.Success(it) }
                        .catchFirestore("observeOpenRides")
                }
            }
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

    val rideRatings: StateFlow<List<RideRating>> =
        repository.observeAllRideRatings(currentUserId)
            .catch { error ->
                val fs = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fs == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing rideRatings", fs ?: error)
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val driverRatingStats: StateFlow<Map<String, Pair<Double, Int>>> =
        rideRatings.map { list ->
            list.groupBy { it.driverId }
                .mapValues { (_, items) ->
                    val avg = items.map { it.rating.toDouble() }.average()
                    avg to items.size
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    val ratedRideIds: StateFlow<Set<String>> =
        rideRatings.map { list -> list.map { it.rideId }.toSet() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val lostItems: StateFlow<UiState<List<LostItemReport>>> =
        repository.observeLostItems(currentUserId)
            .map<List<LostItemReport>, UiState<List<LostItemReport>>> { UiState.Success(it) }
            .catchFirestore("observeLostItems")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val _selectedLostChatItem = MutableStateFlow<LostItemReport?>(null)
    val selectedLostChatItem: StateFlow<LostItemReport?> = _selectedLostChatItem.asStateFlow()

    private val _selectedLostChatParticipantId = MutableStateFlow<String?>(null)
    val selectedLostChatParticipantId: StateFlow<String?> = _selectedLostChatParticipantId.asStateFlow()

    private val _isSendingLostMessage = MutableStateFlow(false)
    val isSendingLostMessage: StateFlow<Boolean> = _isSendingLostMessage.asStateFlow()

    val lostItemThreads: StateFlow<List<LostItemChatThread>> =
        _selectedLostChatItem
            .flatMapLatest { item ->
                if (item == null || (item.reporterId != currentUserId && !isAdmin)) {
                    flowOf(emptyList())
                } else {
                    repository.observeLostItemThreads(
                        userId = currentUserId,
                        itemId = item.id,
                        isAdmin = isAdmin && item.reporterId != currentUserId
                    ).catch { error ->
                        val fs = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fs == null && error is CancellationException) throw error
                        Log.w(TAG, "Error observing lost item threads", fs ?: error)
                        emit(emptyList())
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val lostItemMessages: StateFlow<List<LostItemChatMessage>> =
        combine(_selectedLostChatItem, _selectedLostChatParticipantId) { item, participantId ->
            if (item == null || participantId.isNullOrBlank()) null else item.id to participantId
        }
            .flatMapLatest { pair ->
                if (pair == null) {
                    flowOf(emptyList())
                } else {
                    repository.observeLostItemMessages(currentUserId, pair.first, pair.second)
                        .catch { error ->
                            val fs = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (fs == null && error is CancellationException) throw error
                            Log.w(TAG, "Error observing lost item messages", fs ?: error)
                            emit(emptyList())
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    init {
        // Only publish drivers to /onlineDrivers after explicit admin approval
        viewModelScope.launch {
            combine(userProfile, isDriverApproved, myDriverApplication) { pState, approved, appState ->
                Triple(pState, approved, (appState as? UiState.Success)?.data)
            }
                .collect { (state, approved, app) ->
                    val profile = (state as? UiState.Success)?.data ?: return@collect
                    val effectiveProfile = if (app != null) {
                        profile.copy(taxiType = app.taxiType)
                    } else profile
                    if (UserRole.safeValueOf(effectiveProfile.role) == UserRole.DRIVER) {
                        val lockedFilter = when (TaxiType.safeValueOf(effectiveProfile.taxiType)) {
                            TaxiType.PETIT -> TaxiFilter.PETIT
                            TaxiType.GRAND -> TaxiFilter.GRAND
                        }
                        if (_taxiFilter.value != lockedFilter) {
                            _taxiFilter.value = lockedFilter
                        }
                    } else if (_selectedTab.value == TaxiTab.EARNINGS) {
                        _selectedTab.value = TaxiTab.RADAR
                    }
                    val syncKey = "${approved}_${effectiveProfile.role}_${effectiveProfile.online}_${effectiveProfile.taxiType}_${effectiveProfile.taxiNumber}_${effectiveProfile.vehicleModel}_${effectiveProfile.preferredZone}_${effectiveProfile.displayName}"
                    if (syncKey != presenceSyncedForKey) {
                        presenceSyncedForKey = syncKey
                        repository.syncOnlineDriverPresence(effectiveProfile, canGoOnline = approved)
                    }
                }
        }
        // Automatically move passenger to Active Ride tab & play custom ride sounds on status changes
        viewModelScope.launch {
            passengerRides.collect { state ->
                val rides = (state as? UiState.Success)?.data ?: return@collect
                if (!hasLoadedInitialPassengerRides) {
                    hasLoadedInitialPassengerRides = true
                    previousPassengerRideStatuses.clear()
                    rides.forEach { ride ->
                        previousPassengerRideStatuses[ride.id] = RideStatus.safeValueOf(ride.status)
                    }
                    previousPassengerOpenRideId = rides.firstOrNull {
                        RideStatus.safeValueOf(it.status) == RideStatus.OPEN
                    }?.id
                    return@collect
                }

                val openRide = rides.firstOrNull { RideStatus.safeValueOf(it.status) == RideStatus.OPEN }
                val acceptedNow = previousPassengerOpenRideId?.let { prevId ->
                    rides.firstOrNull { it.id == prevId && RideStatus.safeValueOf(it.status).isActive }
                }
                if (acceptedNow != null) {
                    emitSoundOnce(acceptedNow.id, RideSoundEvent.ACCEPTED)
                    emitMessage("قبل السائق ${acceptedNow.assignedDriverName.ifBlank { "طاكسي" }} رحلتك!")
                    _selectedTab.value = TaxiTab.ACTIVE
                }

                rides.forEach { ride ->
                    val currentStatus = RideStatus.safeValueOf(ride.status)
                    val prevStatus = previousPassengerRideStatuses[ride.id]
                    if (prevStatus != currentStatus) {
                        when (currentStatus) {
                            RideStatus.ACCEPTED, RideStatus.EN_ROUTE -> {
                                if (prevStatus == RideStatus.OPEN || prevStatus == null) {
                                    emitSoundOnce(ride.id, RideSoundEvent.ACCEPTED)
                                }
                            }
                            RideStatus.ARRIVED -> {
                                emitSoundOnce(ride.id, RideSoundEvent.ARRIVED)
                                emitMessage("وصل السائق ${ride.assignedDriverName.ifBlank { "طاكسي" }} إلى نقطة الانطلاق!")
                            }
                            RideStatus.IN_PROGRESS -> {
                                emitSoundOnce(ride.id, RideSoundEvent.DEPARTURE)
                                emitMessage("انطلقت رحلتك — طريق السلامة!")
                            }
                            RideStatus.COMPLETED -> {
                                if (prevStatus != null && prevStatus.isActive && !ratedRideIds.value.contains(ride.id)) {
                                    _pendingRateRide.value = ride
                                }
                            }
                            else -> Unit
                        }
                    }
                }

                previousPassengerRideStatuses.clear()
                rides.forEach { ride ->
                    previousPassengerRideStatuses[ride.id] = RideStatus.safeValueOf(ride.status)
                }
                previousPassengerOpenRideId = openRide?.id
            }
        }
        // Play accepted sound for drivers when a passenger accepts their bid
        viewModelScope.launch {
            driverRides.collect { state ->
                val rides = (state as? UiState.Success)?.data ?: return@collect
                if (!hasLoadedInitialDriverRides) {
                    hasLoadedInitialDriverRides = true
                    previousDriverRideStatuses.clear()
                    rides.forEach { ride ->
                        previousDriverRideStatuses[ride.id] = RideStatus.safeValueOf(ride.status)
                    }
                    return@collect
                }
                rides.forEach { ride ->
                    val currentStatus = RideStatus.safeValueOf(ride.status)
                    val prevStatus = previousDriverRideStatuses[ride.id]
                    if (prevStatus == null && (currentStatus == RideStatus.ACCEPTED || currentStatus == RideStatus.EN_ROUTE)) {
                        emitSoundOnce(ride.id, RideSoundEvent.ACCEPTED)
                    }
                }
                previousDriverRideStatuses.clear()
                rides.forEach { ride ->
                    previousDriverRideStatuses[ride.id] = RideStatus.safeValueOf(ride.status)
                }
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

    // Real-time chat messages for the currently active ride (passenger <-> assigned driver)
    val activeRideMessages: StateFlow<List<ChatMessage>> =
        combine(userProfile, driverRides, passengerRides) { pState, dState, paState ->
            val role = UserRole.safeValueOf((pState as? UiState.Success)?.data?.role)
            val rides = if (role == UserRole.DRIVER) {
                (dState as? UiState.Success)?.data.orEmpty()
            } else {
                (paState as? UiState.Success)?.data.orEmpty()
            }
            val active = rides.firstOrNull { RideStatus.safeValueOf(it.status).isActive }
            active?.let { it.id to role }
        }
            .flatMapLatest { pair ->
                if (pair == null || pair.first.isBlank()) {
                    flowOf(emptyList())
                } else {
                    repository.observeRideMessages(pair.first, currentUserId, pair.second)
                        .catch { error ->
                            val fs = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (fs == null && error is CancellationException) throw error
                            Log.w(TAG, "Error observing active ride messages", fs ?: error)
                            emit(emptyList())
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    init {
        // Play customizable alert sound on newly arrived chat messages from the other party
        viewModelScope.launch {
            activeRideMessages.collect { messages ->
                if (messages.isEmpty()) {
                    trackedChatRideId = null
                    seenChatMessageIds.clear()
                    return@collect
                }
                val rideId = messages.first().rideId
                if (rideId != trackedChatRideId) {
                    val wasEmpty = trackedChatRideId == null
                    trackedChatRideId = rideId
                    seenChatMessageIds.clear()
                    messages.forEach { if (it.id.isNotBlank()) seenChatMessageIds.add(it.id) }
                    val first = messages.singleOrNull()
                    val isFreshIncoming = wasEmpty && first != null &&
                        first.senderId != currentUserId &&
                        first.createdAt?.toDate()?.time?.let {
                            (System.currentTimeMillis() - it) in 0L..15_000L
                        } == true
                    if (isFreshIncoming) {
                        _soundEvent.tryEmit(RideSoundEvent.NEW_MESSAGE)
                    }
                    return@collect
                }
                val hasNewIncoming = messages.any { msg ->
                    msg.id.isNotBlank() &&
                        seenChatMessageIds.add(msg.id) &&
                        msg.senderId != currentUserId
                }
                if (hasNewIncoming) {
                    _soundEvent.tryEmit(RideSoundEvent.NEW_MESSAGE)
                }
            }
        }
        // Keep active-ride confirmed passenger phone synced securely ONLY with the assigned driver
        viewModelScope.launch {
            combine(userProfile, privateInfo, passengerRides) { pState, infoState, paState ->
                Triple(
                    (pState as? UiState.Success)?.data,
                    (infoState as? UiState.Success)?.data,
                    (paState as? UiState.Success)?.data.orEmpty()
                )
            }.collect { (profile, info, rides) ->
                if (profile == null || UserRole.safeValueOf(profile.role) != UserRole.PASSENGER) return@collect
                if (info == null || !info.phoneConfirmed || !MoroccanPhoneHelper.isValid(info.phone)) return@collect
                val active = rides.firstOrNull {
                    RideStatus.safeValueOf(it.status).isActive && it.assignedDriverId.isNotBlank()
                } ?: return@collect
                val key = "${active.id}_${active.assignedDriverId}_${info.phone}"
                if (key != sharedContactRideKey) {
                    sharedContactRideKey = key
                    repository.saveRidePassengerContact(active, info.phone)
                }
            }
        }
        // Background-alive local notifications for drivers when new unexpired OPEN rides of their OWN taxi class arrive
        viewModelScope.launch {
            combine(
                repository.observeUserProfile(currentUserId).catch { emit(null) },
                repository.observeMyDriverApplication(currentUserId).catch { emit(null) }
            ) { profile, app ->
                val isDriver = profile != null && UserRole.safeValueOf(profile.role) == UserRole.DRIVER
                val approved = isAdmin || (app != null && DriverApprovalStatus.safeValueOf(app.status) == DriverApprovalStatus.APPROVED)
                val isOnline = profile?.online == true
                if (!isDriver || !approved || !isOnline) {
                    null
                } else {
                    app?.let { TaxiType.safeValueOf(it.taxiType) } ?: TaxiType.safeValueOf(profile.taxiType)
                }
            }.flatMapLatest { driverTaxiType ->
                if (driverTaxiType == null) {
                    flowOf<List<RideRequest>?>(null)
                } else {
                    repository.observeOpenRides(currentUserId, driverTaxiType)
                        .catch { emit(emptyList()) }
                }
            }.collect { rides ->
                if (rides == null) {
                    hasLoadedInitialOpenRideAlerts = false
                    alertedOpenRideIds.clear()
                    return@collect
                }
                val now = System.currentTimeMillis()
                val freshOpen = rides.filter { ride ->
                    val created = ride.createdAt?.toDate()?.time ?: now
                    ride.passengerId != currentUserId &&
                        (now - created) < RIDE_REQUEST_TTL_MS
                }
                if (!hasLoadedInitialOpenRideAlerts) {
                    hasLoadedInitialOpenRideAlerts = true
                    alertedOpenRideIds.clear()
                    freshOpen.forEach { alertedOpenRideIds.add(it.id) }
                    return@collect
                }
                freshOpen.forEach { ride ->
                    if (alertedOpenRideIds.add(ride.id)) {
                        if (!com.example.service.DriverOnlineService.isRunning) {
                            appContext?.let { ctx ->
                                RideNotificationHelper.showNewRideNotification(ctx, ride)
                            }
                            emitSoundOnce("newride_${ride.id}", RideSoundEvent.NEW_MESSAGE)
                        }
                    }
                }
            }
        }
        // Background-alive emergency SOS siren + high-priority notification strictly for approved drivers of the SAME taxi class
        viewModelScope.launch {
            combine(
                repository.observeUserProfile(currentUserId).catch { emit(null) },
                repository.observeMyDriverApplication(currentUserId).catch { emit(null) }
            ) { profile, app ->
                val isDriver = profile != null && UserRole.safeValueOf(profile.role) == UserRole.DRIVER
                val approved = isAdmin || (app != null && DriverApprovalStatus.safeValueOf(app.status) == DriverApprovalStatus.APPROVED)
                if (!isDriver || !approved) {
                    null
                } else {
                    app?.let { TaxiType.safeValueOf(it.taxiType) } ?: TaxiType.safeValueOf(profile.taxiType)
                }
            }.flatMapLatest { driverTaxiType ->
                if (driverTaxiType == null) {
                    flowOf<List<SosAlert>?>(null)
                } else {
                    repository.observeActiveSosAlerts(currentUserId, driverTaxiType)
                        .catch { emit(emptyList()) }
                }
            }.collect { alerts ->
                if (alerts == null) {
                    hasLoadedInitialSosAlerts = false
                    alertedSosAlertIds.clear()
                    RideSoundManager.stopSosAlarm()
                    return@collect
                }
                val colleagueAlerts = alerts.filter { it.driverId != currentUserId }
                val activeIds = colleagueAlerts.map { it.id.ifBlank { it.driverId } }.toSet()

                // Cancel notifications for resolved alerts
                val resolvedIds = alertedSosAlertIds - activeIds
                resolvedIds.forEach { id ->
                    appContext?.let { ctx -> RideNotificationHelper.cancelSosNotification(ctx, id) }
                }
                alertedSosAlertIds.retainAll(activeIds)

                if (colleagueAlerts.isEmpty()) {
                    hasLoadedInitialSosAlerts = true
                    RideSoundManager.stopSosAlarm()
                    return@collect
                }

                // Sound alarm for any newly arrived colleague SOS (including alerts already active on first open!)
                val shouldRingNow = colleagueAlerts.any { alert ->
                    val id = alert.id.ifBlank { alert.driverId }
                    if (alertedSosAlertIds.add(id)) {
                        if (!com.example.service.DriverOnlineService.isRunning) {
                            appContext?.let { ctx ->
                                RideNotificationHelper.showSosAlertNotification(ctx, alert)
                            }
                        }
                        true
                    } else {
                        false
                    }
                }
                hasLoadedInitialSosAlerts = true
                if (shouldRingNow && !com.example.service.DriverOnlineService.isRunning) {
                    appContext?.let { ctx -> RideSoundManager.startSosAlarm(ctx) }
                }
            }
        }
    }

    // Live class-isolated SOS alerts stream (empty for passengers & unapproved drivers)
    val activeSosAlerts: StateFlow<List<SosAlert>> =
        combine(userProfile, myDriverApplication, isDriverApproved) { pState, appState, approved ->
            val profile = (pState as? UiState.Success)?.data
            val app = (appState as? UiState.Success)?.data
            val isDriver = profile != null && UserRole.safeValueOf(profile.role) == UserRole.DRIVER
            if (!isDriver || !approved) {
                null
            } else {
                app?.let { TaxiType.safeValueOf(it.taxiType) } ?: TaxiType.safeValueOf(profile.taxiType)
            }
        }
            .flatMapLatest { driverTaxiType ->
                if (driverTaxiType == null) {
                    flowOf(emptyList())
                } else {
                    repository.observeActiveSosAlerts(currentUserId, driverTaxiType)
                        .catch { error ->
                            val fs = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (fs == null && error is CancellationException) throw error
                            Log.w(TAG, "Error observing SOS alerts", fs ?: error)
                            emit(emptyList())
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val myActiveSosAlert: StateFlow<SosAlert?> =
        activeSosAlerts
            .map { alerts -> alerts.firstOrNull { it.driverId == currentUserId } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val colleagueSosAlerts: StateFlow<List<SosAlert>> =
        activeSosAlerts
            .map { alerts -> alerts.filter { it.driverId != currentUserId } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    // Confirmed passenger phone for the active ride (readable strictly by passenger & assigned driver)
    val activeRideContact: StateFlow<RideContactInfo?> =
        combine(userProfile, driverRides, passengerRides) { pState, dState, paState ->
            val role = UserRole.safeValueOf((pState as? UiState.Success)?.data?.role)
            val rides = if (role == UserRole.DRIVER) {
                (dState as? UiState.Success)?.data.orEmpty()
            } else {
                (paState as? UiState.Success)?.data.orEmpty()
            }
            val active = rides.firstOrNull { RideStatus.safeValueOf(it.status).isActive && it.assignedDriverId.isNotBlank() }
            active?.let { it.id to role }
        }
            .flatMapLatest { pair ->
                if (pair == null || pair.first.isBlank()) {
                    flowOf(null)
                } else {
                    repository.observeRidePassengerContact(pair.first, currentUserId, pair.second)
                        .catch { error ->
                            val fs = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (fs == null && error is CancellationException) throw error
                            Log.w(TAG, "Error observing ride contact", fs ?: error)
                            emit(null)
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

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
        val currentRole = (userProfile.value as? UiState.Success)?.data?.let {
            UserRole.safeValueOf(it.role)
        }
        if (tab == TaxiTab.EARNINGS && currentRole != UserRole.DRIVER) {
            _selectedTab.value = TaxiTab.RADAR
            return
        }
        _selectedTab.value = tab
    }

    fun selectFilter(filter: TaxiFilter) {
        val currentRole = (userProfile.value as? UiState.Success)?.data?.let {
            UserRole.safeValueOf(it.role)
        }
        val lockedType = lockedDriverTaxiType.value
        if (currentRole == UserRole.DRIVER && lockedType != null) {
            _taxiFilter.value = if (lockedType == TaxiType.PETIT) TaxiFilter.PETIT else TaxiFilter.GRAND
            return
        }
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
        cinFrontBase64: String?,
        cinBackBase64: String?,
        trustLicenseBase64: String?,
        taxiPhotoBase64: String?,
        agrementNumber: String = "",
        trustLicenseExpiry: String = "",
        insuranceExpiry: String = ""
    ) {
        val trimmedPhone = phone.trim()
        if (trimmedPhone.isNotEmpty() && !MoroccanPhoneHelper.isValid(trimmedPhone)) {
            _onboardingError.value = "يرجى إدخال رقم هاتف مغربي صحيح (مثال: 0612345678 أو +212612345678)"
            return
        }
        if (role == UserRole.DRIVER && !isAdmin) {
            if (taxiNumber.trim().isEmpty()) {
                _onboardingError.value = "يرجى إدخال رقم المأذونية"
                return
            }
            if (cinFrontBase64.isNullOrBlank() || cinBackBase64.isNullOrBlank()) {
                _onboardingError.value = "يرجى إرفاق صورتي البطاقة الوطنية (الأمام والخلف)"
                return
            }
            if (trustLicenseBase64.isNullOrBlank()) {
                _onboardingError.value = "يرجى إرفاق صورة رخصة الثقة"
                return
            }
            if (taxiPhotoBase64.isNullOrBlank()) {
                _onboardingError.value = "يرجى إرفاق صورة واضحة لسيارة الأجرة تبين رقم المأذونية"
                return
            }
        }
        viewModelScope.launch {
            _isBusy.value = true
            _onboardingError.value = null
            val hasValidPhone = trimmedPhone.isNotEmpty() && MoroccanPhoneHelper.isValid(trimmedPhone)
            val savedPhone = if (hasValidPhone) MoroccanPhoneHelper.toE164(trimmedPhone) else trimmedPhone
            repository.createConfirmedProfile(
                displayName = displayName,
                email = initialEmail,
                phone = savedPhone,
                role = role,
                taxiType = taxiType,
                taxiNumber = taxiNumber,
                vehicleModel = vehicleModel,
                preferredZone = preferredZone,
                isAdminAccount = isAdmin,
                cinFrontBase64 = cinFrontBase64,
                cinBackBase64 = cinBackBase64,
                trustLicenseBase64 = trustLicenseBase64,
                taxiPhotoBase64 = taxiPhotoBase64,
                phoneConfirmed = hasValidPhone,
                agrementNumber = agrementNumber,
                trustLicenseExpiry = trustLicenseExpiry,
                insuranceExpiry = insuranceExpiry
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
        cinFrontBase64: String?,
        cinBackBase64: String?,
        trustLicenseBase64: String?,
        taxiPhotoBase64: String?,
        agrementNumber: String = "",
        trustLicenseExpiry: String = "",
        insuranceExpiry: String = ""
    ) {
        val trimmedPhone = phone.trim()
        if (trimmedPhone.isNotEmpty() && !MoroccanPhoneHelper.isValid(trimmedPhone)) {
            emitMessage("يرجى إدخال رقم هاتف مغربي صحيح (مثال: 0612345678)")
            return
        }
        val existing = (myDriverApplication.value as? UiState.Success)?.data
        if (taxiNumber.trim().isEmpty()) {
            emitMessage("يرجى إدخال رقم المأذونية")
            return
        }
        if ((cinFrontBase64.isNullOrBlank() && existing?.hasCinFront != true) ||
            (cinBackBase64.isNullOrBlank() && existing?.hasCinBack != true)
        ) {
            emitMessage("يرجى إرفاق صورتي البطاقة الوطنية (الأمام والخلف)")
            return
        }
        if (trustLicenseBase64.isNullOrBlank() && existing?.hasTrustLicense != true) {
            emitMessage("يرجى إرفاق صورة رخصة الثقة")
            return
        }
        if (taxiPhotoBase64.isNullOrBlank() && existing?.hasTaxiPhoto != true) {
            emitMessage("يرجى إرفاق صورة واضحة لسيارة الأجرة تبين رقم المأذونية")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val effectiveTaxiType = existing?.let { TaxiType.safeValueOf(it.taxiType) } ?: taxiType
            val savedPhone = if (trimmedPhone.isNotEmpty()) MoroccanPhoneHelper.toE164(trimmedPhone) else ""
            repository.submitDriverApplication(
                displayName = displayName,
                phone = savedPhone,
                email = initialEmail,
                taxiType = effectiveTaxiType,
                taxiNumber = taxiNumber,
                vehicleModel = vehicleModel,
                preferredZone = preferredZone,
                cinFrontBase64 = cinFrontBase64,
                cinBackBase64 = cinBackBase64,
                trustLicenseBase64 = trustLicenseBase64,
                taxiPhotoBase64 = taxiPhotoBase64,
                existingApp = existing,
                agrementNumber = agrementNumber,
                trustLicenseExpiry = trustLicenseExpiry,
                insuranceExpiry = insuranceExpiry
            ).onSuccess {
                emitMessage("تم إرسال بياناتك ووثائقك بنجاح! طلبك الآن قيد مراجعة الإدارة")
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
        val profile = currentProfileOrDefault()
        val effectiveDriverType = lockedDriverTaxiType.value ?: TaxiType.safeValueOf(profile.taxiType)
        viewModelScope.launch {
            repository.setOnlineStatus(online, profile.copy(taxiType = effectiveDriverType.name), canGoOnline = isDriverApproved.value)
                .onSuccess {
                    appContext?.let { ctx ->
                        if (online) {
                            com.example.service.DriverOnlineService.start(ctx, currentUserId, effectiveDriverType)
                        } else {
                            com.example.service.DriverOnlineService.stop(ctx)
                        }
                    }
                    emitMessage(
                        if (online) "أصبحت الآن متصلاً وتبقى متصلاً في الخلفية حتى عند إغلاق التطبيق"
                        else "تم تحويل حالتك إلى غير متصل وإيقاف الاتصال في الخلفية"
                    )
                }
                .onFailure { emitMessage(friendlyFirestoreErrorMessage(it)) }
        }
    }

    fun switchRole(role: UserRole) {
        viewModelScope.launch {
            repository.switchRole(role, currentProfileOrDefault(), canGoOnline = isDriverApproved.value)
                .onSuccess {
                    if (role == UserRole.PASSENGER) {
                        appContext?.let { ctx -> com.example.service.DriverOnlineService.stop(ctx) }
                    }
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
        val profile = currentProfileOrDefault()
        val effectiveDriverType = lockedDriverTaxiType.value ?: TaxiType.safeValueOf(profile.taxiType)
        if (TaxiType.safeValueOf(ride.taxiType) != effectiveDriverType) {
            emitMessage("هذا الطلب يخص صنف سيارة أجرة مختلف عن حسابك")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.acceptRideAtOfferedFare(ride, profile.copy(taxiType = effectiveDriverType.name))
                .onSuccess {
                    emitSoundOnce(ride.id, RideSoundEvent.ACCEPTED)
                    _userLocation.value?.let { pt ->
                        lastSyncedRideId = ride.id
                        lastSyncedRideLocation = pt
                        lastSyncedRideLocationMs = System.currentTimeMillis()
                        viewModelScope.launch {
                            repository.updateActiveRideDriverLocation(ride.id, pt.latitude, pt.longitude)
                        }
                    }
                    emitMessage("تم قبول الرحلة بسعر ${ride.offeredFareDh} د.م.!")
                    _selectedTab.value = TaxiTab.ACTIVE
                }
                .onFailure { emitMessage(friendlyFirestoreErrorMessage(it)) }
            _isBusy.value = false
        }
    }

    fun submitBid(ride: RideRequest, bidFareDh: Long, etaMinutes: Long) {
        val profile = currentProfileOrDefault()
        val effectiveDriverType = lockedDriverTaxiType.value ?: TaxiType.safeValueOf(profile.taxiType)
        if (TaxiType.safeValueOf(ride.taxiType) != effectiveDriverType) {
            emitMessage("لا يمكنك تقديم عرض لطلب يخص صنف سيارة أجرة مختلف")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitOrUpdateBid(ride, profile.copy(taxiType = effectiveDriverType.name), bidFareDh, etaMinutes)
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

    fun updateRideStatus(rideId: String, nextStatus: RideStatus, cancellationReason: String = "") {
        val profile = currentProfileOrDefault()
        val roleName = UserRole.safeValueOf(profile.role).name
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateRideStatus(
                rideId = rideId,
                nextStatus = nextStatus,
                cancelledByRole = if (nextStatus == RideStatus.CANCELLED) roleName else null,
                cancelledByName = if (nextStatus == RideStatus.CANCELLED) profile.displayName else null,
                cancellationReason = if (nextStatus == RideStatus.CANCELLED) cancellationReason else null
            )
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
                    when (nextStatus) {
                        RideStatus.ARRIVED -> emitSoundOnce(rideId, RideSoundEvent.ARRIVED)
                        RideStatus.IN_PROGRESS -> emitSoundOnce(rideId, RideSoundEvent.DEPARTURE)
                        else -> Unit
                    }
                    if (nextStatus == RideStatus.COMPLETED && UserRole.safeValueOf(currentProfileOrDefault().role) == UserRole.DRIVER) {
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
        if (UserRole.safeValueOf(profile.role) != UserRole.DRIVER) return

        val now = System.currentTimeMillis()

        // 1) Always push live GPS directly to active ride so the passenger tracks smoothly in real time
        val activeRide = (driverRides.value as? UiState.Success)?.data
            ?.firstOrNull { RideStatus.safeValueOf(it.status).isActive }
        if (activeRide != null && activeRide.assignedDriverId == currentUserId) {
            val rideChanged = lastSyncedRideId != activeRide.id
            val prevRidePt = if (rideChanged) null else lastSyncedRideLocation
            val movedForRide = prevRidePt == null || com.example.location.LocationHelper.distanceKm(
                prevRidePt.latitude,
                prevRidePt.longitude,
                point.latitude,
                point.longitude
            ) >= 0.008
            if (prevRidePt == null || (now - lastSyncedRideLocationMs >= 3000L && movedForRide) || now - lastSyncedRideLocationMs >= 12000L) {
                lastSyncedRideId = activeRide.id
                lastSyncedRideLocation = point
                lastSyncedRideLocationMs = now
                viewModelScope.launch {
                    repository.updateActiveRideDriverLocation(activeRide.id, point.latitude, point.longitude)
                }
            }
        }

        // 2) Keep public onlineDrivers presence updated when online & approved
        if (isDriverApproved.value && profile.online) {
            val prev = lastSyncedDriverLocation
            val movedEnough = prev == null || com.example.location.LocationHelper.distanceKm(
                prev.latitude,
                prev.longitude,
                point.latitude,
                point.longitude
            ) >= 0.02
            if (prev == null || (now - lastSyncedDriverLocationMs >= 5000L && movedEnough) || now - lastSyncedDriverLocationMs >= 20000L) {
                lastSyncedDriverLocation = point
                lastSyncedDriverLocationMs = now
                viewModelScope.launch {
                    repository.updateOnlineDriverLocation(point.latitude, point.longitude)
                }
            }
        }

        // 3) If driver's own SOS alert is ACTIVE, keep streaming exact live GPS coordinates to same-class colleagues
        if (myActiveSosAlert.value != null) {
            val prevSos = lastSyncedSosLocation
            val movedForSos = prevSos == null || com.example.location.LocationHelper.distanceKm(
                prevSos.latitude,
                prevSos.longitude,
                point.latitude,
                point.longitude
            ) >= 0.008
            if (prevSos == null || (now - lastSyncedSosLocationMs >= 4000L && movedForSos) || now - lastSyncedSosLocationMs >= 10000L) {
                lastSyncedSosLocation = point
                lastSyncedSosLocationMs = now
                viewModelScope.launch {
                    repository.updateSosLocation(point.latitude, point.longitude)
                }
            }
        }
    }

    fun triggerDriverSos(rideId: String = "", area: String = "", note: String = "") {
        val profile = (userProfile.value as? UiState.Success)?.data ?: return
        if (UserRole.safeValueOf(profile.role) != UserRole.DRIVER) {
            emitMessage("زر الطوارئ مخصص للسائقين فقط")
            return
        }
        if (!isDriverApproved.value) {
            emitMessage("حساب السائق قيد المراجعة — زر الطوارئ متاح بعد موافقة الإدارة")
            return
        }
        val taxiType = lockedDriverTaxiType.value ?: TaxiType.safeValueOf(profile.taxiType)
        val point = _userLocation.value ?: com.example.location.LocationHelper.NADOR_CENTER
        val cleanArea = area.trim().ifBlank { profile.preferredZone.ifBlank { "الناظور" } }
        viewModelScope.launch {
            _isBusy.value = true
            repository.sendSosAlert(
                profile = profile,
                taxiType = taxiType,
                lat = point.latitude,
                lng = point.longitude,
                area = cleanArea,
                rideId = rideId,
                note = note
            ).onSuccess {
                lastSyncedSosLocation = point
                lastSyncedSosLocationMs = System.currentTimeMillis()
                emitMessage("تم إرسال نداء الطوارئ مع موقعك المباشر لجميع سائقي ${taxiType.labelAr}!")
            }.onFailure {
                emitMessage(friendlyFirestoreErrorMessage(it))
            }
            _isBusy.value = false
        }
    }

    fun resolveMySos() {
        viewModelScope.launch {
            _isBusy.value = true
            repository.resolveSosAlert()
                .onSuccess {
                    lastSyncedSosLocation = null
                    emitMessage("تم إيقاف نداء الطوارئ — حمداً لله على سلامتك!")
                }
                .onFailure {
                    emitMessage(friendlyFirestoreErrorMessage(it))
                }
            _isBusy.value = false
        }
    }

    fun silenceSosAlarm() {
        RideSoundManager.stopSosAlarm()
    }

    fun focusSosAlertOnMap(alertId: String) {
        _focusedSosAlertId.value = alertId
        _selectedTab.value = TaxiTab.RADAR
    }

    fun clearFocusedSosAlert() {
        _focusedSosAlertId.value = null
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
        shareMode: TaxiShareMode = TaxiShareMode.SHARED,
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
                shareMode = shareMode,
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

    fun updateOpenRideOffer(
        rideId: String,
        newFareDh: Long,
        note: String,
        taxiType: TaxiType = TaxiType.PETIT
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateOpenRideOffer(rideId, newFareDh, note, taxiType)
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
                    emitSoundOnce(ride.id, RideSoundEvent.ACCEPTED)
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

    fun sendChatMessage(ride: RideRequest, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val profile = currentProfileOrDefault()
        val role = UserRole.safeValueOf(profile.role)
        viewModelScope.launch {
            _isSendingMessage.value = true
            repository.sendRideMessage(
                ride = ride,
                senderName = profile.displayName,
                senderRole = role,
                text = clean
            ).onFailure {
                emitMessage(friendlyFirestoreErrorMessage(it))
            }
            _isSendingMessage.value = false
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
        online: Boolean,
        phoneConfirmed: Boolean? = null
    ) {
        val trimmedPhone = phone.trim()
        if (trimmedPhone.isNotEmpty() && !MoroccanPhoneHelper.isValid(trimmedPhone)) {
            emitMessage("يرجى إدخال رقم هاتف مغربي صحيح (مثال: 0612345678 أو +212612345678)")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val effectiveTaxiType = lockedDriverTaxiType.value ?: taxiType
            val profileRes = repository.updateProfile(
                displayName = displayName,
                role = role,
                taxiType = effectiveTaxiType,
                taxiNumber = taxiNumber,
                licenseNumber = licenseNumber,
                vehicleModel = vehicleModel,
                preferredZone = preferredZone,
                online = online,
                canGoOnline = isDriverApproved.value
            )
            val hasValidPhone = trimmedPhone.isNotEmpty() && MoroccanPhoneHelper.isValid(trimmedPhone)
            val savedPhone = if (hasValidPhone) MoroccanPhoneHelper.toE164(trimmedPhone) else trimmedPhone
            val resolvedConfirmed = phoneConfirmed ?: hasValidPhone
            val phoneRes = repository.updatePrivatePhone(savedPhone, initialEmail, resolvedConfirmed)
            if (profileRes.isSuccess && phoneRes.isSuccess) {
                emitMessage("تم حفظ البيانات بنجاح")
            } else {
                val err = profileRes.exceptionOrNull() ?: phoneRes.exceptionOrNull()
                if (err != null) emitMessage(friendlyFirestoreErrorMessage(err))
            }
            _isBusy.value = false
        }
    }

    fun saveAvatarPhoto(base64: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateAvatarBase64(base64)
                .onSuccess {
                    emitMessage(if (base64.isBlank()) "تمت إزالة الصورة الشخصية" else "تم تحديث الصورة الشخصية بنجاح")
                }
                .onFailure { emitMessage(friendlyFirestoreErrorMessage(it)) }
            _isBusy.value = false
        }
    }

    fun confirmCustomerPhone(phone: String) {
        val clean = phone.trim()
        if (!MoroccanPhoneHelper.isValid(clean)) {
            emitMessage("يرجى إدخال رقم مغربي صحيح (مثال: 0612345678 أو +212612345678)")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.updatePrivatePhone(MoroccanPhoneHelper.toE164(clean), initialEmail, phoneConfirmed = true)
                .onSuccess { emitMessage("تم تأكيد وحفظ رقم هاتفك بنجاح") }
                .onFailure { emitMessage(friendlyFirestoreErrorMessage(it)) }
            _isBusy.value = false
        }
    }

    fun requestRateRide(ride: RideRequest) {
        _pendingRateRide.value = ride
    }

    fun dismissRateDialog() {
        _pendingRateRide.value = null
    }

    fun submitRideRating(ride: RideRequest, stars: Int, comment: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitRideRating(ride, stars, comment)
                .onSuccess {
                    _pendingRateRide.value = null
                    emitMessage("شكراً لك! تم تسجيل تقييمك بنجاح")
                }
                .onFailure { emitMessage(friendlyFirestoreErrorMessage(it)) }
            _isBusy.value = false
        }
    }

    fun autoCancelExpiredRide(ride: RideRequest) {
        if (RideStatus.safeValueOf(ride.status) != RideStatus.OPEN) return
        if (ride.passengerId != currentUserId) return
        if (!expiredCancelRequestedIds.add(ride.id)) return
        viewModelScope.launch {
            repository.updateRideStatus(
                rideId = ride.id,
                nextStatus = RideStatus.CANCELLED,
                cancelledByRole = "SYSTEM",
                cancelledByName = "انتهاء المهلة التلقائية",
                cancellationReason = "انتهت مدة الطلب (5 دقائق) دون قبول عرض"
            )
                .onSuccess {
                    emitMessage("انتهت مدة الطلب (5 دقائق) — يمكنك إرسال طلب جديد في أي وقت")
                }
                .onFailure {
                    expiredCancelRequestedIds.remove(ride.id)
                }
        }
    }

    fun createLostItem(
        title: String,
        category: LostItemCategory,
        description: String,
        area: String,
        rideDateLabel: String,
        contactHint: String
    ) {
        val profile = currentProfileOrDefault()
        viewModelScope.launch {
            _isBusy.value = true
            repository.createLostItem(
                reporterName = profile.displayName,
                reporterRole = UserRole.safeValueOf(profile.role),
                title = title,
                category = category,
                description = description,
                area = area,
                rideDateLabel = rideDateLabel,
                contactHint = contactHint
            ).onSuccess {
                emitMessage("تم نشر بلاغ الضائعات بنجاح")
            }.onFailure {
                emitMessage(friendlyFirestoreErrorMessage(it))
            }
            _isBusy.value = false
        }
    }

    fun updateLostItemStatus(itemId: String, status: LostItemStatus) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateLostItemStatus(itemId, status)
                .onSuccess { emitMessage("تم تحديث حالة البلاغ") }
                .onFailure { emitMessage(friendlyFirestoreErrorMessage(it)) }
            _isBusy.value = false
        }
    }

    fun deleteLostItem(itemId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteLostItem(itemId)
                .onSuccess {
                    if (_selectedLostChatItem.value?.id == itemId) {
                        closeLostItemChat()
                    }
                    emitMessage("تم حذف البلاغ")
                }
                .onFailure { emitMessage(friendlyFirestoreErrorMessage(it)) }
            _isBusy.value = false
        }
    }

    fun openLostItemChat(item: LostItemReport) {
        _selectedLostChatItem.value = item
        _selectedLostChatParticipantId.value = if (item.reporterId == currentUserId) {
            null // Reporter opens thread picker to reply to all people who reached out
        } else {
            currentUserId // Any driver/passenger enters their private 1-to-1 chat with the reporter
        }
    }

    fun selectLostChatThread(participantId: String) {
        _selectedLostChatParticipantId.value = participantId
    }

    fun backToLostChatThreads() {
        _selectedLostChatParticipantId.value = null
    }

    fun closeLostItemChat() {
        _selectedLostChatItem.value = null
        _selectedLostChatParticipantId.value = null
    }

    fun sendLostItemChatMessage(text: String) {
        val item = _selectedLostChatItem.value ?: return
        val participantId = _selectedLostChatParticipantId.value ?: return
        val clean = text.trim()
        if (clean.isEmpty()) return
        val profile = currentProfileOrDefault()
        viewModelScope.launch {
            _isSendingLostMessage.value = true
            repository.sendLostItemMessage(
                item = item,
                participantId = participantId,
                senderName = profile.displayName,
                senderRole = UserRole.safeValueOf(profile.role),
                text = clean
            ).onFailure {
                emitMessage(friendlyFirestoreErrorMessage(it))
            }
            _isSendingLostMessage.value = false
        }
    }

    fun publishAppRelease(
        latestVersionCode: Long,
        latestVersionName: String,
        title: String,
        releaseNotes: String,
        updateUrl: String,
        forceUpdate: Boolean
    ) {
        if (!isAdmin) {
            emitMessage("هذه العملية متاحة لأدمن البرنامج فقط")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.publishAppRelease(
                latestVersionCode = latestVersionCode,
                latestVersionName = latestVersionName,
                title = title,
                releaseNotes = releaseNotes,
                updateUrl = updateUrl,
                forceUpdate = forceUpdate
            )
            result.onSuccess {
                emitMessage("تم نشر التحديث الجديد لجميع المستخدمين فوراً!")
            }.onFailure { err ->
                emitMessage(err.message ?: friendlyFirestoreErrorMessage(err))
            }
            _isBusy.value = false
        }
    }

    fun clearAppRelease() {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.clearAppRelease()
                .onSuccess { emitMessage("تم إيقاف إشعار الإصدار الجديد") }
                .onFailure { emitMessage(friendlyFirestoreErrorMessage(it)) }
            _isBusy.value = false
        }
    }

    fun publishAdminBroadcast(
        title: String,
        message: String,
        audience: BroadcastAudience,
        type: BroadcastType,
        actionUrl: String,
        actionLabel: String
    ) {
        if (!isAdmin) {
            emitMessage("هذه العملية متاحة لأدمن البرنامج فقط")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.publishAdminBroadcast(
                title = title,
                message = message,
                audience = audience,
                type = type,
                actionUrl = actionUrl,
                actionLabel = actionLabel
            )
            result.onSuccess {
                emitMessage("تم إرسال الإشعار المباشر للمستخدمين فوراً!")
            }.onFailure { err ->
                emitMessage(err.message ?: friendlyFirestoreErrorMessage(err))
            }
            _isBusy.value = false
        }
    }

    fun deactivateAdminBroadcast() {
        if (!isAdmin) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.deactivateAdminBroadcast()
                .onSuccess { emitMessage("تم إيقاف الإشعار النشط") }
                .onFailure { emitMessage(friendlyFirestoreErrorMessage(it)) }
            _isBusy.value = false
        }
    }

    private fun emitMessage(message: String) {
        _snackbarMessage.tryEmit(message)
    }

    private fun emitSoundOnce(rideId: String, event: RideSoundEvent) {
        val key = "${rideId}_${event.key}"
        if (emittedSoundKeys.add(key)) {
            if (emittedSoundKeys.size > 100) {
                emittedSoundKeys.clear()
                emittedSoundKeys.add(key)
            }
            _soundEvent.tryEmit(event)
        }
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
