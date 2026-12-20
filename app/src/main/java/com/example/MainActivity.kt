package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.outlined.LocalTaxi
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.rounded.AccountCircle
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.data.TaxiRepository
import com.example.data.UiState
import com.example.ui.TaxiTab
import com.example.ui.TaxiViewModel
import com.example.ui.screens.ActiveRideScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.EarningsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RadarScreen
import com.example.ui.theme.TaxiNadorTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TaxiNadorTheme {
                TaxiNadorAppRoot()
            }
        }
    }
}

@Composable
private fun TaxiNadorAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedTaxiApp(
                currentUserId = user.uid,
                displayName = user.displayName.orEmpty(),
                email = user.email.orEmpty()
            )
        }
    }
}

@Composable
private fun AuthenticatedTaxiApp(
    currentUserId: String,
    displayName: String,
    email: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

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
                    initialEmail = email
                )
            }
        }
    )

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val taxiFilter by viewModel.taxiFilter.collectAsStateWithLifecycle()
    val selectedRideIdOnMap by viewModel.selectedRideIdOnMap.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val privateInfoState by viewModel.privateInfo.collectAsStateWithLifecycle()
    val openRidesState by viewModel.openRides.collectAsStateWithLifecycle()
    val driverRidesState by viewModel.driverRides.collectAsStateWithLifecycle()
    val passengerRidesState by viewModel.passengerRides.collectAsStateWithLifecycle()
    val driverBidsState by viewModel.driverBids.collectAsStateWithLifecycle()
    val passengerBids by viewModel.passengerBidsForCurrentRide.collectAsStateWithLifecycle()
    val earningsEntries by viewModel.earningsEntries.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val privateInfo = (privateInfoState as? UiState.Success)?.data

    LaunchedEffect(Unit) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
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
                        TaxiTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.labelAr
                                    )
                                },
                                label = { Text(tab.labelAr) },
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
                        TaxiTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.labelAr
                                    )
                                },
                                label = { Text(tab.labelAr) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp)
                    ) {
                        when (selectedTab) {
                            TaxiTab.RADAR -> RadarScreen(
                                profile = profile,
                                openRidesState = openRidesState,
                                driverBidsState = driverBidsState,
                                passengerRidesState = passengerRidesState,
                                passengerBids = passengerBids,
                                taxiFilter = taxiFilter,
                                selectedRideIdOnMap = selectedRideIdOnMap,
                                isBusy = isBusy,
                                currentUserId = currentUserId,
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
                                onCancelRide = { id ->
                                    viewModel.updateRideStatus(id, com.example.data.RideStatus.CANCELLED)
                                },
                                onUpdateOpenRideOffer = viewModel::updateOpenRideOffer
                            )

                            TaxiTab.ACTIVE -> ActiveRideScreen(
                                profile = profile,
                                driverRidesState = driverRidesState,
                                passengerRidesState = passengerRidesState,
                                driverBidsState = driverBidsState,
                                isBusy = isBusy,
                                onUpdateRideStatus = viewModel::updateRideStatus,
                                onWithdrawBid = viewModel::withdrawBid,
                                onGoToRadar = { viewModel.selectTab(TaxiTab.RADAR) }
                            )

                            TaxiTab.EARNINGS -> EarningsScreen(
                                entries = earningsEntries,
                                onAddManualTrip = viewModel::addManualTrip,
                                onDeleteManualTrip = viewModel::deleteManualTrip
                            )

                            TaxiTab.PROFILE -> ProfileScreen(
                                profile = profile,
                                privateInfo = privateInfo,
                                emailFallback = email,
                                isBusy = isBusy,
                                onSaveProfile = viewModel::saveDriverProfile,
                                onSignOut = {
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

private fun tabIcon(tab: TaxiTab, selected: Boolean) = when (tab) {
    TaxiTab.RADAR -> if (selected) Icons.Rounded.LocalTaxi else Icons.Outlined.LocalTaxi
    TaxiTab.ACTIVE -> if (selected) Icons.Rounded.Navigation else Icons.Outlined.Navigation
    TaxiTab.EARNINGS -> if (selected) Icons.Rounded.Payments else Icons.Outlined.Payments
    TaxiTab.PROFILE -> if (selected) Icons.Rounded.AccountCircle else Icons.Outlined.AccountCircle
}
