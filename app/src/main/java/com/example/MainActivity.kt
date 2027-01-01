package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalTaxi
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.audio.RideSoundEvent
import com.example.audio.RideSoundManager
import com.example.auth.requiresEmailVerification
import com.example.auth.signOut
import com.example.location.LocationHelper
import com.example.notifications.RideNotificationHelper
import com.example.data.AdminConfig
import com.example.data.DriverApprovalStatus
import com.example.data.TaxiRepository
import com.example.data.UiState
import com.example.data.UserRole
import com.example.ui.TaxiTab
import com.example.ui.TaxiViewModel
import com.example.ui.components.AdminBroadcastDialog
import com.example.ui.components.AppReleaseUpdateDialog
import com.example.ui.components.AppUpdatePrefs
import com.example.ui.components.BrandSplashScreen
import com.example.ui.components.RideRatingDialog
import com.example.ui.components.SosAlertBanner
import com.example.ui.components.appliesToRole
import com.example.ui.components.isNewerReleaseAvailable
import com.example.ui.components.openSafeHttpsUrl
import com.example.ui.screens.ActiveRideScreen
import com.example.ui.screens.AdminApprovalScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DriverVerificationScreen
import com.example.ui.screens.EarningsScreen
import com.example.ui.screens.EmailVerificationGateScreen
import com.example.ui.screens.LostFoundScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RadarScreen
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.i18n.AppLanguageManager
import com.example.i18n.LocalAppLanguage
import com.example.i18n.localizedLabel
import com.example.i18n.tr
import com.example.ui.theme.AppThemeManager
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.TaxiNadorTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val pendingSosAlertId = androidx.compose.runtime.mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppLanguageManager.ensureLoaded(this)
        AppThemeManager.ensureLoaded(this)
        RideNotificationHelper.ensureChannel(this)
        extractSosIntentExtra(intent)
        enableEdgeToEdge()
        setContent {
            val currentLang by AppLanguageManager.language.collectAsStateWithLifecycle()
            val themeMode by AppThemeManager.themeMode.collectAsStateWithLifecycle()
            val darkTheme = when (themeMode) {
                AppThemeMode.DARK -> true
                AppThemeMode.LIGHT -> false
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            val layoutDirection = if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            val sosAlertFromIntent by pendingSosAlertId
            CompositionLocalProvider(
                LocalAppLanguage provides currentLang,
                LocalLayoutDirection provides layoutDirection
            ) {
                TaxiNadorTheme(darkTheme = darkTheme) {
                    TaxiNadorAppRoot(
                        pendingSosAlertId = sosAlertFromIntent,
                        onConsumedSosAlertId = { pendingSosAlertId.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractSosIntentExtra(intent)
    }

    private fun extractSosIntentExtra(intent: Intent?) {
        val alertId = intent?.getStringExtra(RideNotificationHelper.EXTRA_SOS_ALERT_ID)
        if (!alertId.isNullOrBlank()) {
            pendingSosAlertId.value = alertId
            intent.removeExtra(RideNotificationHelper.EXTRA_SOS_ALERT_ID)
        }
    }
}

@Composable
private fun TaxiNadorAppRoot(
    pendingSosAlertId: String? = null,
    onConsumedSosAlertId: () -> Unit = {}
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    var emailVerifiedTick by remember { mutableStateOf(0) }
    var pendingPhoneForOnboarding by remember { mutableStateOf("") }
    var showSplash by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        if (showSplash) {
            delay(3000L)
            showSplash = false
        }
    }

    LaunchedEffect(user?.uid, user?.isAnonymous) {
        if (user == null || user.isAnonymous) {
            pendingPhoneForOnboarding = ""
        }
    }

    Crossfade(
        targetState = showSplash,
        animationSpec = tween(durationMillis = 350),
        label = "startup_splash_crossfade"
    ) { isSplashVisible ->
        if (isSplashVisible) {
            BrandSplashScreen()
        } else if (user == null || user.isAnonymous) {
        AuthScreen(onAuthSuccess = { prefilledPhone ->
            if (prefilledPhone.isNotBlank()) {
                pendingPhoneForOnboarding = prefilledPhone
            }
            currentUser = Firebase.auth.currentUser
            emailVerifiedTick++
        })
    } else if (remember(user.uid, user.isEmailVerified, emailVerifiedTick) { user.requiresEmailVerification() }) {
        EmailVerificationGateScreen(
            email = user.email.orEmpty(),
            onVerified = {
                currentUser = Firebase.auth.currentUser
                emailVerifiedTick++
            },
            onSignOut = {
                com.example.service.DriverOnlineService.stop(context)
                pendingPhoneForOnboarding = ""
                signOut(credentialManager, scope)
            }
        )
    } else {
        key(user.uid) {
            AuthenticatedTaxiApp(
                currentUserId = user.uid,
                displayName = user.displayName.orEmpty(),
                email = user.email.orEmpty(),
                isEmailVerified = user.isEmailVerified,
                phoneNumber = user.phoneNumber.orEmpty().ifBlank { pendingPhoneForOnboarding },
                pendingSosAlertId = pendingSosAlertId,
                onConsumedSosAlertId = onConsumedSosAlertId,
                onClearPendingPhone = { pendingPhoneForOnboarding = "" }
            )
        }
        }
    }
}

@Composable
private fun AuthenticatedTaxiApp(
    currentUserId: String,
    displayName: String,
    email: String,
    isEmailVerified: Boolean,
    phoneNumber: String = "",
    pendingSosAlertId: String? = null,
    onConsumedSosAlertId: () -> Unit = {},
    onClearPendingPhone: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val isAdmin = remember(email, isEmailVerified) {
        AdminConfig.isAdmin(email, isEmailVerified)
    }

    val viewModel: TaxiViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                TaxiViewModel(
                    repository = TaxiRepository(db),
                    currentUserId = currentUserId,
                    initialDisplayName = displayName,
                    initialEmail = email,
                    isAdmin = isAdmin,
                    appContext = app.applicationContext,
                    initialPhoneNumber = phoneNumber
                )
            }
        }
    )

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val taxiFilter by viewModel.taxiFilter.collectAsStateWithLifecycle()
    val selectedRideIdOnMap by viewModel.selectedRideIdOnMap.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val onboardingError by viewModel.onboardingError.collectAsStateWithLifecycle()
    val userLocation by viewModel.userLocation.collectAsStateWithLifecycle()

    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val myDriverAppState by viewModel.myDriverApplication.collectAsStateWithLifecycle()
    val allDriverAppsState by viewModel.allDriverApplications.collectAsStateWithLifecycle()
    val adminPassengersState by viewModel.adminPassengers.collectAsStateWithLifecycle()
    val adminAllRidesState by viewModel.adminAllRides.collectAsStateWithLifecycle()
    val isDriverApproved by viewModel.isDriverApproved.collectAsStateWithLifecycle()
    val selectedDriverDocs by viewModel.selectedDriverDocs.collectAsStateWithLifecycle()
    val isLoadingDocs by viewModel.isLoadingDocs.collectAsStateWithLifecycle()
    val privateInfoState by viewModel.privateInfo.collectAsStateWithLifecycle()
    val onlineDriversState by viewModel.onlineDrivers.collectAsStateWithLifecycle()
    val openRidesState by viewModel.openRides.collectAsStateWithLifecycle()
    val driverRidesState by viewModel.driverRides.collectAsStateWithLifecycle()
    val passengerRidesState by viewModel.passengerRides.collectAsStateWithLifecycle()
    val driverBidsState by viewModel.driverBids.collectAsStateWithLifecycle()
    val passengerBids by viewModel.passengerBidsForCurrentRide.collectAsStateWithLifecycle()
    val activeRideMessages by viewModel.activeRideMessages.collectAsStateWithLifecycle()
    val isSendingMessage by viewModel.isSendingMessage.collectAsStateWithLifecycle()
    val earningsEntries by viewModel.earningsEntries.collectAsStateWithLifecycle()
    val appRelease by viewModel.appRelease.collectAsStateWithLifecycle()
    val adminBroadcast by viewModel.adminBroadcast.collectAsStateWithLifecycle()
    val driverRatingStats by viewModel.driverRatingStats.collectAsStateWithLifecycle()
    val ratedRideIds by viewModel.ratedRideIds.collectAsStateWithLifecycle()
    val lostItemsState by viewModel.lostItems.collectAsStateWithLifecycle()
    val selectedLostChatItem by viewModel.selectedLostChatItem.collectAsStateWithLifecycle()
    val selectedLostChatParticipantId by viewModel.selectedLostChatParticipantId.collectAsStateWithLifecycle()
    val lostItemThreads by viewModel.lostItemThreads.collectAsStateWithLifecycle()
    val lostItemMessages by viewModel.lostItemMessages.collectAsStateWithLifecycle()
    val isSendingLostMessage by viewModel.isSendingLostMessage.collectAsStateWithLifecycle()
    val activeRideContact by viewModel.activeRideContact.collectAsStateWithLifecycle()
    val pendingRateRide by viewModel.pendingRateRide.collectAsStateWithLifecycle()
    val lockedDriverTaxiType by viewModel.lockedDriverTaxiType.collectAsStateWithLifecycle()
    val isDriverTaxiTypeLocked by viewModel.isDriverTaxiTypeLocked.collectAsStateWithLifecycle()
    val activeSosAlerts by viewModel.activeSosAlerts.collectAsStateWithLifecycle()
    val myActiveSosAlert by viewModel.myActiveSosAlert.collectAsStateWithLifecycle()
    val colleagueSosAlerts by viewModel.colleagueSosAlerts.collectAsStateWithLifecycle()
    val focusedSosAlertId by viewModel.focusedSosAlertId.collectAsStateWithLifecycle()
    val isSosAlarmPlaying by viewModel.isSosAlarmPlaying.collectAsStateWithLifecycle()
    val themeMode by AppThemeManager.themeMode.collectAsStateWithLifecycle()

    LaunchedEffect(pendingSosAlertId) {
        if (!pendingSosAlertId.isNullOrBlank()) {
            viewModel.focusSosAlertOnMap(pendingSosAlertId)
            viewModel.selectTab(TaxiTab.RADAR)
            onConsumedSosAlertId()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Gracefully continue whether granted or denied */ }

    var dismissedBroadcastId by remember(context) {
        mutableStateOf(AppUpdatePrefs.getDismissedBroadcastId(context))
    }
    var dismissedReleaseCode by remember(context) {
        mutableStateOf(AppUpdatePrefs.getDismissedVersionCode(context))
    }
    var forceShowReleaseDialog by remember { mutableStateOf(false) }
    var forceShowBroadcastDialog by remember { mutableStateOf(false) }
    var lastAlertedBroadcastId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        RideSoundManager.ensureLoaded(context)
        viewModel.soundEvent.collect { event ->
            RideSoundManager.play(context, event)
        }
    }

    // Global foreground live GPS stream across all tabs (Radar, Active Ride, Chat, Profile)
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasLiveLocationPermission by remember {
        mutableStateOf(LocationHelper.hasLocationPermission(context))
    }
    var isLiveGpsEnabled by remember {
        mutableStateOf(LocationHelper.isLocationServiceEnabled(context))
    }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasLiveLocationPermission = LocationHelper.hasLocationPermission(context)
                isLiveGpsEnabled = LocationHelper.isLocationServiceEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(hasLiveLocationPermission, isLiveGpsEnabled, context) {
        if (!hasLiveLocationPermission || !isLiveGpsEnabled) return@LaunchedEffect
        LocationHelper.observeLocationUpdates(
            context = context,
            intervalMs = 2500L,
            minDistanceMeters = 2f
        ).collect { point ->
            viewModel.updateUserLocation(point)
        }
    }

    when (val currentProfileState = profileState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.CircularProgressIndicator()
            }
            return
        }

        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.foundation.layout.Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = currentProfileState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.titleMedium
                    )
                    androidx.compose.material3.OutlinedButton(
                        onClick = {
                            com.example.service.DriverOnlineService.stop(context)
                            onClearPendingPhone()
                            signOut(credentialManager, scope)
                        }
                    ) {
                        Text("تسجيل الخروج والمحاولة مجدداً")
                    }
                }
            }
            return
        }

        is UiState.Success -> {
            if (currentProfileState.data == null) {
                OnboardingScreen(
                    initialDisplayName = displayName,
                    email = email,
                    isEmailVerified = isEmailVerified,
                    initialPhoneNumber = phoneNumber,
                    isAdminAccount = isAdmin,
                    isBusy = isBusy,
                    errorMessage = onboardingError,
                    onConfirm = viewModel::confirmOnboarding,
                    onSignOut = {
                        com.example.service.DriverOnlineService.stop(context)
                        onClearPendingPhone()
                        signOut(credentialManager, scope)
                    }
                )
                return
            }
        }
    }

    val profile = (profileState as? UiState.Success)?.data
    val myDriverApp = (myDriverAppState as? UiState.Success)?.data
    val privateInfo = (privateInfoState as? UiState.Success)?.data
    val activeRole = UserRole.safeValueOf(profile?.role)
    val visibleTabs = remember(isAdmin, activeRole) {
        TaxiTab.entries.filter { tab ->
            when (tab) {
                TaxiTab.ADMIN -> isAdmin
                TaxiTab.EARNINGS -> activeRole == UserRole.DRIVER
                TaxiTab.LOST_FOUND -> activeRole == UserRole.PASSENGER
                else -> true
            }
        }
    }
    val needsDriverVerification = activeRole == UserRole.DRIVER && !isDriverApproved

    LaunchedEffect(activeRole, isDriverApproved, profile?.online, lockedDriverTaxiType) {
        val isDriverOnline = activeRole == UserRole.DRIVER && isDriverApproved && (profile?.online == true)
        if (isDriverOnline) {
            val driverType = lockedDriverTaxiType ?: com.example.data.TaxiType.safeValueOf(profile?.taxiType)
            com.example.service.DriverOnlineService.start(context, currentUserId, driverType)
        } else {
            com.example.service.DriverOnlineService.stop(context)
        }
    }

    LaunchedEffect(activeRole, isDriverApproved) {
        if (activeRole == UserRole.DRIVER && isDriverApproved &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !RideNotificationHelper.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(activeRole, selectedTab) {
        if (activeRole != UserRole.DRIVER && selectedTab == TaxiTab.EARNINGS) {
            viewModel.selectTab(TaxiTab.RADAR)
        }
    }

    val activeBroadcastForRole = remember(adminBroadcast, activeRole) {
        adminBroadcast?.takeIf { it.appliesToRole(activeRole) }
    }
    LaunchedEffect(activeBroadcastForRole?.broadcastId) {
        val bc = activeBroadcastForRole ?: return@LaunchedEffect
        if (bc.broadcastId != dismissedBroadcastId && bc.broadcastId != lastAlertedBroadcastId) {
            lastAlertedBroadcastId = bc.broadcastId
            RideSoundManager.play(context, RideSoundEvent.NEW_MESSAGE)
        }
    }

    // Back press on secondary tabs navigates back to Live Radar
    BackHandler(enabled = selectedTab != TaxiTab.RADAR) {
        viewModel.selectTab(TaxiTab.RADAR)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        val currentLang = LocalAppLanguage.current
                        visibleTabs.forEach { tab ->
                            val selected = selectedTab == tab
                            val tabLabel = tab.localizedLabel(currentLang)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tabLabel
                                    )
                                },
                                label = { Text(tabLabel) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .windowInsetsPadding(WindowInsets.statusBars)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        val currentLang = LocalAppLanguage.current
                        visibleTabs.forEach { tab ->
                            val selected = selectedTab == tab
                            val tabLabel = tab.localizedLabel(currentLang)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tabLabel
                                    )
                                },
                                label = { Text(tabLabel) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp)
                    ) {
                        if (activeRole == UserRole.DRIVER && isDriverApproved) {
                            SosAlertBanner(
                                myActiveSosAlert = myActiveSosAlert,
                                colleagueSosAlerts = colleagueSosAlerts,
                                isAlarmPlaying = isSosAlarmPlaying,
                                userLocation = userLocation,
                                onFocusAlertOnMap = { alert ->
                                    val alertId = alert.id.ifBlank { alert.driverId }
                                    viewModel.focusSosAlertOnMap(alertId)
                                    viewModel.selectTab(TaxiTab.RADAR)
                                },
                                onResolveMySos = viewModel::resolveMySos,
                                onSilenceAlarm = viewModel::silenceSosAlarm
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                        when (selectedTab) {
                            TaxiTab.RADAR -> if (needsDriverVerification) {
                                DriverVerificationScreen(
                                    profile = profile,
                                    application = myDriverApp,
                                    phoneFallback = privateInfo?.phone.orEmpty(),
                                    isTaxiTypeLocked = isDriverTaxiTypeLocked,
                                    isBusy = isBusy,
                                    onSubmitApplication = viewModel::submitDriverVerification,
                                    onSwitchToPassenger = { viewModel.switchRole(UserRole.PASSENGER) },
                                    onShowMessage = viewModel::showMessage
                                )
                            } else {
                                RadarScreen(
                                    profile = profile,
                                    onlineDriversState = onlineDriversState,
                                    openRidesState = openRidesState,
                                    driverBidsState = driverBidsState,
                                    passengerRidesState = passengerRidesState,
                                    passengerBids = passengerBids,
                                    taxiFilter = taxiFilter,
                                    selectedRideIdOnMap = selectedRideIdOnMap,
                                    isBusy = isBusy,
                                    currentUserId = currentUserId,
                                    userLocation = userLocation,
                                    isDriverApproved = isDriverApproved,
                                    lockedDriverTaxiType = lockedDriverTaxiType,
                                    sosAlerts = activeSosAlerts,
                                    myActiveSosAlert = myActiveSosAlert,
                                    focusedSosAlertId = focusedSosAlertId,
                                    onTriggerSos = viewModel::triggerDriverSos,
                                    onResolveSos = viewModel::resolveMySos,
                                    driverRatingStats = driverRatingStats,
                                    onAutoCancelExpiredRide = viewModel::autoCancelExpiredRide,
                                    onOpenLostFound = { viewModel.selectTab(TaxiTab.LOST_FOUND) },
                                    onOpenProfile = { viewModel.selectTab(TaxiTab.PROFILE) },
                                    onLocationDetected = viewModel::updateUserLocation,
                                    onLocationMessage = viewModel::showMessage,
                                    onSelectFilter = viewModel::selectFilter,
                                    onSelectRideOnMap = viewModel::selectRideOnMap,
                                    onToggleOnline = viewModel::toggleOnline,
                                    onSwitchRole = viewModel::switchRole,
                                    onAcceptRideAtOffer = viewModel::acceptRideAtOffer,
                                    onSubmitBid = viewModel::submitBid,
                                    onWithdrawBid = viewModel::withdrawBid,
                                    onCreateRide = viewModel::createPassengerRide,
                                    onPassengerAcceptBid = viewModel::passengerAcceptBid,
                                    onPassengerRejectBid = viewModel::passengerRejectBid,
                                    onCancelRide = { id, reason ->
                                        viewModel.updateRideStatus(
                                            rideId = id,
                                            nextStatus = com.example.data.RideStatus.CANCELLED,
                                            cancellationReason = reason
                                        )
                                    },
                                    onUpdateOpenRideOffer = viewModel::updateOpenRideOffer,
                                    onOpenActiveRide = { viewModel.selectTab(TaxiTab.ACTIVE) }
                                )
                            }

                            TaxiTab.ACTIVE -> if (needsDriverVerification) {
                                DriverVerificationScreen(
                                    profile = profile,
                                    application = myDriverApp,
                                    phoneFallback = privateInfo?.phone.orEmpty(),
                                    isTaxiTypeLocked = isDriverTaxiTypeLocked,
                                    isBusy = isBusy,
                                    onSubmitApplication = viewModel::submitDriverVerification,
                                    onSwitchToPassenger = { viewModel.switchRole(UserRole.PASSENGER) },
                                    onShowMessage = viewModel::showMessage
                                )
                            } else {
                                ActiveRideScreen(
                                    profile = profile,
                                    driverRidesState = driverRidesState,
                                    passengerRidesState = passengerRidesState,
                                    driverBidsState = driverBidsState,
                                    isBusy = isBusy,
                                    onlineDriversState = onlineDriversState,
                                    currentUserId = currentUserId,
                                    chatMessages = activeRideMessages,
                                    isSendingMessage = isSendingMessage,
                                    activeRideContact = activeRideContact,
                                    driverRatingStats = driverRatingStats,
                                    ratedRideIds = ratedRideIds,
                                    onRequestRateRide = viewModel::requestRateRide,
                                    onSendChatMessage = viewModel::sendChatMessage,
                                    userLocation = userLocation,
                                    sosAlerts = activeSosAlerts,
                                    myActiveSosAlert = myActiveSosAlert,
                                    focusedSosAlertId = focusedSosAlertId,
                                    onTriggerSos = viewModel::triggerDriverSos,
                                    onResolveSos = viewModel::resolveMySos,
                                    onLocationDetected = viewModel::updateUserLocation,
                                    onLocationMessage = viewModel::showMessage,
                                    onUpdateRideStatus = viewModel::updateRideStatus,
                                    onWithdrawBid = viewModel::withdrawBid,
                                    onGoToRadar = { viewModel.selectTab(TaxiTab.RADAR) }
                                )
                            }

                            TaxiTab.LOST_FOUND -> LostFoundScreen(
                                itemsState = lostItemsState,
                                currentUserId = currentUserId,
                                isAdmin = isAdmin,
                                isBusy = isBusy,
                                onCreateReport = viewModel::createLostItem,
                                onUpdateStatus = viewModel::updateLostItemStatus,
                                onDeleteItem = viewModel::deleteLostItem,
                                selectedChatItem = selectedLostChatItem,
                                selectedChatParticipantId = selectedLostChatParticipantId,
                                chatThreads = lostItemThreads,
                                chatMessages = lostItemMessages,
                                isSendingChatMessage = isSendingLostMessage,
                                onOpenChat = viewModel::openLostItemChat,
                                onSelectChatThread = viewModel::selectLostChatThread,
                                onBackToChatThreads = viewModel::backToLostChatThreads,
                                onSendChatMessage = viewModel::sendLostItemChatMessage,
                                onCloseChat = viewModel::closeLostItemChat
                            )

                            TaxiTab.EARNINGS -> if (activeRole == UserRole.DRIVER) {
                                EarningsScreen(
                                    entries = earningsEntries,
                                    onAddManualTrip = viewModel::addManualTrip,
                                    onDeleteManualTrip = viewModel::deleteManualTrip
                                )
                            }

                            TaxiTab.ADMIN -> if (isAdmin) {
                                AdminApprovalScreen(
                                    applicationsState = allDriverAppsState,
                                    onlineDriversState = onlineDriversState,
                                    adminPassengersState = adminPassengersState,
                                    adminAllRidesState = adminAllRidesState,
                                    appRelease = appRelease,
                                    adminBroadcast = adminBroadcast,
                                    isBusy = isBusy,
                                    selectedDocs = selectedDriverDocs,
                                    isLoadingDocs = isLoadingDocs,
                                    onLoadDriverDocs = viewModel::loadDriverDocs,
                                    onClearDriverDocs = viewModel::clearDriverDocs,
                                    onReviewDriver = viewModel::reviewDriverApplication,
                                    onPublishBroadcast = viewModel::publishAdminBroadcast,
                                    onClearBroadcast = viewModel::deactivateAdminBroadcast,
                                    onPublishRelease = viewModel::publishAppRelease,
                                    onClearRelease = viewModel::clearAppRelease,
                                    onShowMessage = viewModel::showMessage
                                )
                            }

                            TaxiTab.PROFILE -> ProfileScreen(
                                profile = profile,
                                privateInfo = privateInfo,
                                emailFallback = email,
                                isEmailVerified = isEmailVerified,
                                driverApprovalStatus = when {
                                    isAdmin -> DriverApprovalStatus.APPROVED
                                    myDriverApp != null -> DriverApprovalStatus.safeValueOf(myDriverApp.status)
                                    else -> null
                                },
                                isTaxiTypeLocked = isDriverTaxiTypeLocked,
                                appRelease = appRelease,
                                hasActiveBroadcast = activeBroadcastForRole != null,
                                themeMode = themeMode,
                                driverRating = driverRatingStats[currentUserId],
                                historyRides = if (activeRole == UserRole.DRIVER) {
                                    (driverRidesState as? UiState.Success)?.data.orEmpty()
                                } else {
                                    (passengerRidesState as? UiState.Success)?.data.orEmpty()
                                },
                                ratedRideIds = ratedRideIds,
                                userLocation = userLocation,
                                onSelectThemeMode = { mode -> AppThemeManager.setThemeMode(context, mode) },
                                onCheckUpdate = {
                                    if (isNewerReleaseAvailable(appRelease)) {
                                        forceShowReleaseDialog = true
                                    } else {
                                        viewModel.showMessage(
                                            AppLanguageManager.language.value.tr(
                                                "لديك أحدث إصدار متوفر حالياً ✓",
                                                "Vous avez déjà la dernière version ✓",
                                                "You already have the latest version ✓"
                                            )
                                        )
                                    }
                                },
                                onOpenBroadcast = { forceShowBroadcastDialog = true },
                                onOpenRadar = { viewModel.selectTab(TaxiTab.RADAR) },
                                onOpenLostFound = { viewModel.selectTab(TaxiTab.LOST_FOUND) },
                                onSwitchRole = viewModel::switchRole,
                                onRequestRateRide = viewModel::requestRateRide,
                                onSaveAvatar = viewModel::saveAvatarPhoto,
                                onConfirmPhone = viewModel::confirmCustomerPhone,
                                onShowMessage = viewModel::showMessage,
                                isBusy = isBusy,
                                onSaveProfile = viewModel::saveDriverProfile,
                                onSignOut = {
                                    com.example.service.DriverOnlineService.stop(context)
                                    onClearPendingPhone()
                                    signOut(credentialManager, scope)
                                }
                            )
                        }
                        }
                    }
                }
            }
        }
    }

    // Global real-time app update & admin broadcast dialogs
    val releaseToShow = appRelease?.takeIf { rel ->
        isNewerReleaseAvailable(rel) && (
            rel.forceUpdate ||
                forceShowReleaseDialog ||
                rel.latestVersionCode > dismissedReleaseCode
            )
    }
    if (releaseToShow != null) {
        AppReleaseUpdateDialog(
            release = releaseToShow,
            onUpdateClick = { url ->
                openSafeHttpsUrl(context, url, viewModel::showMessage)
            },
            onDismiss = {
                forceShowReleaseDialog = false
                dismissedReleaseCode = releaseToShow.latestVersionCode
                AppUpdatePrefs.setDismissedVersionCode(context, releaseToShow.latestVersionCode)
            }
        )
    } else if (activeBroadcastForRole != null && (forceShowBroadcastDialog || activeBroadcastForRole.broadcastId != dismissedBroadcastId)) {
        AdminBroadcastDialog(
            broadcast = activeBroadcastForRole,
            onActionClick = { url ->
                openSafeHttpsUrl(context, url, viewModel::showMessage)
                forceShowBroadcastDialog = false
                dismissedBroadcastId = activeBroadcastForRole.broadcastId
                AppUpdatePrefs.setDismissedBroadcastId(context, activeBroadcastForRole.broadcastId)
            },
            onDismiss = {
                forceShowBroadcastDialog = false
                dismissedBroadcastId = activeBroadcastForRole.broadcastId
                AppUpdatePrefs.setDismissedBroadcastId(context, activeBroadcastForRole.broadcastId)
            }
        )
    }

    pendingRateRide?.let { rideToRate ->
        RideRatingDialog(
            ride = rideToRate,
            isBusy = isBusy,
            onSubmit = { stars, comment ->
                viewModel.submitRideRating(rideToRate, stars, comment)
            },
            onDismiss = viewModel::dismissRateDialog
        )
    }
}

private fun tabIcon(tab: TaxiTab, selected: Boolean) = when (tab) {
    TaxiTab.RADAR -> if (selected) Icons.Rounded.LocalTaxi else Icons.Outlined.LocalTaxi
    TaxiTab.ACTIVE -> if (selected) Icons.Rounded.Navigation else Icons.Outlined.Navigation
    TaxiTab.LOST_FOUND -> if (selected) Icons.Rounded.Inventory2 else Icons.Outlined.Inventory2
    TaxiTab.EARNINGS -> if (selected) Icons.Rounded.Payments else Icons.Outlined.Payments
    TaxiTab.ADMIN -> if (selected) Icons.Rounded.AdminPanelSettings else Icons.Outlined.AdminPanelSettings
    TaxiTab.PROFILE -> if (selected) Icons.Rounded.AccountCircle else Icons.Outlined.AccountCircle
}
