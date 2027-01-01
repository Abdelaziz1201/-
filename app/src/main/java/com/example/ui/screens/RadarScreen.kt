package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.BidStatus
import com.example.data.FavoriteRoutesManager
import com.example.data.NadorLandmark
import com.example.data.NadorLocations
import com.example.data.NadorPresetRoutes
import com.example.data.OnlineDriver
import com.example.data.PresetTaxiRoute
import com.example.data.RideBid
import com.example.data.RideRequest
import com.example.data.RideStatus
import com.example.data.SosAlert
import com.example.data.TaxiType
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.i18n.LocalAppLanguage
import com.example.i18n.localizedLabel
import com.example.i18n.tr
import com.example.location.GeoPoint
import com.example.ui.TaxiFilter
import com.example.ui.components.CancelRideReasonDialog
import com.example.ui.components.CreateRideBottomSheet
import com.example.ui.components.CustomBidBottomSheet
import com.example.ui.components.EmergencySosDialog
import com.example.ui.components.FocusedRoutePoints
import com.example.ui.components.NadorDailyInfoCard
import com.example.ui.components.NadorGoogleMap
import com.example.ui.components.OnlineTogglePill
import com.example.ui.components.isRideExpired
import com.example.ui.theme.TaxiNadorThemeExtras

internal data class RadarZoneOption(
    val key: String,
    val labelAr: String,
    val labelFr: String,
    val labelEn: String
)

internal val radarZoneOptions = listOf(
    RadarZoneOption("ALL", "الناظور (الكل)", "Nador (Tous)", "Nador (All)"),
    RadarZoneOption("CENTRE", "وسط المدينة", "Centre-ville", "City center"),
    RadarZoneOption("CORNICHE", "الكورنيش", "Corniche", "Corniche"),
    RadarZoneOption("BENI_ANSAR", "بني أنصار", "Beni Ansar", "Beni Ansar"),
    RadarZoneOption("SELOUANE", "سلوان", "Selouane", "Selouane"),
    RadarZoneOption("ZEGHANGHANE", "أزغنغان", "Zeghanghane", "Zeghanghane"),
    RadarZoneOption("ATAALAYOUN", "أطلايون", "Atalayoun", "Atalayoun"),
    RadarZoneOption("AAROUIT_AIRPORT", "مطار العروي", "Aéroport", "Airport")
)

@Composable
fun RadarScreen(
    profile: UserProfile?,
    onlineDriversState: UiState<List<OnlineDriver>>,
    openRidesState: UiState<List<RideRequest>>,
    driverBidsState: UiState<List<RideBid>>,
    passengerRidesState: UiState<List<RideRequest>>,
    passengerBids: List<RideBid>,
    taxiFilter: TaxiFilter,
    selectedRideIdOnMap: String?,
    isBusy: Boolean,
    currentUserId: String,
    userLocation: GeoPoint?,
    isDriverApproved: Boolean = false,
    lockedDriverTaxiType: TaxiType? = null,
    sosAlerts: List<SosAlert> = emptyList(),
    myActiveSosAlert: SosAlert? = null,
    focusedSosAlertId: String? = null,
    onTriggerSos: (rideId: String, area: String, note: String) -> Unit = { _, _, _ -> },
    onResolveSos: () -> Unit = {},
    driverRatingStats: Map<String, Pair<Double, Int>> = emptyMap(),
    onAutoCancelExpiredRide: (RideRequest) -> Unit = {},
    onOpenLostFound: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onLocationDetected: (GeoPoint) -> Unit,
    onLocationMessage: (String) -> Unit,
    onSelectFilter: (TaxiFilter) -> Unit,
    onSelectRideOnMap: (String?) -> Unit,
    onToggleOnline: (Boolean) -> Unit,
    onSwitchRole: (UserRole) -> Unit,
    onAcceptRideAtOffer: (RideRequest) -> Unit,
    onSubmitBid: (RideRequest, Long, Long) -> Unit,
    onWithdrawBid: (RideBid) -> Unit,
    onCreateRide: (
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
        passengers: Long,
        fareDh: Long,
        note: String
    ) -> Unit,
    onPassengerAcceptBid: (RideRequest, RideBid) -> Unit,
    onPassengerRejectBid: (RideBid) -> Unit,
    onCancelRide: (String, String) -> Unit,
    onUpdateOpenRideOffer: (String, Long, String) -> Unit,
    onOpenActiveRide: () -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val role = UserRole.safeValueOf(profile?.role)
    val isOnline = profile?.online ?: true
    val brand = TaxiNadorThemeExtras.brandColors

    LaunchedEffect(context) {
        FavoriteRoutesManager.ensureLoaded(context)
    }
    val favoriteIds by FavoriteRoutesManager.favoriteIds.collectAsStateWithLifecycle()

    var selectedSubTab by remember(role) { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedZone by remember { mutableStateOf(radarZoneOptions.first()) }
    var zoneMenuExpanded by remember { mutableStateOf(false) }
    var pendingCancelOpenRideId by remember { mutableStateOf<String?>(null) }

    var passengerTaxiType by remember { mutableStateOf(TaxiType.PETIT) }
    var passengersCount by remember { mutableIntStateOf(1) }
    var showPassengersDialog by remember { mutableStateOf(false) }

    var bidTargetRide by remember { mutableStateOf<RideRequest?>(null) }
    var showCreateRideSheet by remember { mutableStateOf(false) }
    var showDriverRequestsSheet by remember(role) { mutableStateOf(false) }
    var showSosDialog by remember { mutableStateOf(false) }
    var prefillPickup by remember { mutableStateOf<NadorLandmark?>(null) }
    var prefillDropoff by remember { mutableStateOf<NadorLandmark?>(null) }

    fun openRideSheetFor(route: PresetTaxiRoute?) {
        if (route != null) {
            prefillPickup = NadorLocations.find(route.fromKey)
            prefillDropoff = NadorLocations.find(route.toKey)
        } else {
            prefillPickup = null
            prefillDropoff = null
        }
        showCreateRideSheet = true
    }

    val onlineDrivers = (onlineDriversState as? UiState.Success)?.data.orEmpty()
    val filteredDrivers = remember(onlineDrivers, taxiFilter, role, passengerTaxiType) {
        if (role == UserRole.PASSENGER) {
            onlineDrivers
        } else {
            when (taxiFilter) {
                TaxiFilter.ALL -> onlineDrivers
                TaxiFilter.PETIT -> onlineDrivers.filter { TaxiType.safeValueOf(it.taxiType) == TaxiType.PETIT }
                TaxiFilter.GRAND -> onlineDrivers.filter { TaxiType.safeValueOf(it.taxiType) == TaxiType.GRAND }
            }
        }
    }

    val effectiveDriverTaxiType = lockedDriverTaxiType ?: TaxiType.safeValueOf(profile?.taxiType)
    val openRides = (openRidesState as? UiState.Success)?.data.orEmpty()
        .filter { !isRideExpired(it) }
    val filteredRides = remember(openRides, role, effectiveDriverTaxiType, selectedZone, searchQuery) {
        val q = searchQuery.trim().lowercase()
        openRides.filter { ride ->
            val matchesType = if (role == UserRole.DRIVER) {
                TaxiType.safeValueOf(ride.taxiType) == effectiveDriverTaxiType
            } else {
                true
            }
            val matchesZone = selectedZone.key == "ALL" ||
                ride.pickupKey == selectedZone.key ||
                ride.dropoffKey == selectedZone.key
            val matchesQuery = q.isEmpty() ||
                ride.pickupArea.lowercase().contains(q) ||
                ride.dropoffArea.lowercase().contains(q) ||
                ride.passengerName.lowercase().contains(q)
            matchesType && matchesZone && matchesQuery
        }
    }

    val pendingDriverBids = remember(driverBidsState) {
        (driverBidsState as? UiState.Success)?.data.orEmpty()
            .filter { BidStatus.safeValueOf(it.status) == BidStatus.PENDING }
    }
    val myBidsByRideId = remember(pendingDriverBids) {
        pendingDriverBids.associateBy { it.rideId }
    }
    val ridesById = remember(openRides) {
        openRides.associateBy { it.id }
    }

    val passengerRidesList = (passengerRidesState as? UiState.Success)?.data.orEmpty()
    val passengerOpenRide = passengerRidesList.firstOrNull { RideStatus.safeValueOf(it.status) == RideStatus.OPEN }
    val passengerActiveRide = passengerRidesList.firstOrNull { RideStatus.safeValueOf(it.status).isActive }

    val focusedRoute = if (role == UserRole.PASSENGER) {
        (passengerActiveRide ?: passengerOpenRide)?.let { ride ->
            FocusedRoutePoints(
                pickupKey = ride.pickupKey,
                dropoffKey = ride.dropoffKey,
                pickupLabel = ride.pickupArea,
                dropoffLabel = ride.dropoffArea,
                pickupLat = ride.pickupLat,
                pickupLng = ride.pickupLng,
                dropoffLat = ride.dropoffLat,
                dropoffLng = ride.dropoffLng
            )
        }
    } else null

    val trackedDriver = if (role == UserRole.PASSENGER && passengerActiveRide?.assignedDriverId?.isNotBlank() == true) {
        onlineDrivers.firstOrNull { it.driverId == passengerActiveRide.assignedDriverId }
    } else null
    val trackedDriverPoint = if (role == UserRole.PASSENGER && passengerActiveRide != null) {
        when {
            passengerActiveRide.driverLat != null && passengerActiveRide.driverLng != null ->
                GeoPoint(passengerActiveRide.driverLat, passengerActiveRide.driverLng)
            trackedDriver?.lat != null && trackedDriver.lng != null ->
                GeoPoint(trackedDriver.lat, trackedDriver.lng)
            else -> null
        }
    } else null
    val trackedDriverLabel = passengerActiveRide?.assignedTaxiNumber?.ifBlank {
        trackedDriver?.taxiNumber.orEmpty()
    }?.ifBlank {
        passengerActiveRide.assignedDriverName.ifBlank { tr("طاكسي", "Taxi", "Taxi") }
    }

    val filteredPresetRoutes = remember(searchQuery, selectedZone, favoriteIds, selectedSubTab, role, effectiveDriverTaxiType) {
        NadorPresetRoutes.all.filter { route ->
            val matchesQuery = route.matches(searchQuery)
            val matchesZone = selectedZone.key == "ALL" ||
                route.fromKey == selectedZone.key ||
                route.toKey == selectedZone.key
            val matchesFav = role != UserRole.PASSENGER || selectedSubTab != 2 || favoriteIds.contains(route.id)
            val matchesDriverClass = role != UserRole.DRIVER || route.defaultTaxiType == effectiveDriverTaxiType
            matchesQuery && matchesZone && matchesFav && matchesDriverClass
        }
    }

    val firstName = remember(profile?.displayName) {
        val raw = profile?.displayName.orEmpty().trim()
        if (raw.isEmpty()) "" else raw.substringBefore(" ")
    }

    val sheetTabs = if (role == UserRole.PASSENGER) {
        listOf(
            tr("مسارات جاهزة", "Prédéfinis", "Presets"),
            tr("طلب مخصص", "Sur mesure", "Custom"),
            tr("المفضلة", "Favoris", "Favorites")
        )
    } else {
        listOf(
            tr("الطلبات", "Demandes", "Requests"),
            tr("عروضي", "Mes offres", "My Bids"),
            tr("المسارات", "Trajets", "Routes")
        )
    }

    if (role == UserRole.DRIVER) {
        val lockedPetitMsg = tr(
            "حسابك مثبّت كسائق طاكسي صغير",
            "Compte verrouillé en Petit Taxi",
            "Locked to Petit Taxi"
        )
        val lockedGrandMsg = tr(
            "حسابك مثبّت كسائق طاكسي كبير",
            "Compte verrouillé en Grand Taxi",
            "Locked to Grand Taxi"
        )
        val isMySosActive = myActiveSosAlert != null

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // ── Full-bleed Map + Top Floating Bar + Daily Info Card ─────────────
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                NadorGoogleMap(
                    rides = filteredRides,
                    selectedRideId = selectedRideIdOnMap,
                    onRidePinClick = { ride ->
                        onSelectRideOnMap(ride.id)
                        showDriverRequestsSheet = true
                    },
                    onlineDrivers = filteredDrivers,
                    showDriversMode = false,
                    focusedRoute = null,
                    activeRideStatus = null,
                    userLocation = userLocation,
                    sosAlerts = sosAlerts,
                    focusedSosAlertId = focusedSosAlertId,
                    fullBleed = true,
                    hideLegend = true,
                    hideGpsChip = true,
                    bottomOverlayPadding = 16.dp,
                    onLocationDetected = onLocationDetected,
                    onLocationError = onLocationMessage,
                    modifier = Modifier.fillMaxSize()
                )

                // Top floating row: Menu button (Start) + Lost&Found & Online toggle (End)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onOpenProfile,
                        shape = CircleShape,
                        color = Color(0xFF1F2429),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("radar_menu_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Menu,
                                contentDescription = tr("القائمة والإعدادات", "Menu et paramètres", "Menu & Settings"),
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onOpenLostFound,
                            shape = CircleShape,
                            color = Color(0xFF1F2429),
                            shadowElevation = 5.dp,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("radar_lost_found_shortcut")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Inventory2,
                                    contentDescription = tr("الضائعات", "Objets perdus", "Lost & Found"),
                                    tint = Color(0xFFE11D48),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        OnlineTogglePill(isOnline = isOnline, onToggle = onToggleOnline)
                    }
                }

                // Teal-to-Navy Daily Info Banner directly below top bar
                NadorDailyInfoCard(
                    userLocation = userLocation,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 64.dp, start = 8.dp, end = 8.dp)
                )
            }

            // ── Bottom Dock: Offline/Live Requests Banner + [Taxi | SOS] Row ────
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 3.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("radar_bottom_selector_bar")
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    // Status Strip (Offline prompt or Online interactive live requests strip)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                    ) {
                        if (!isOnline) {
                            Surface(
                                onClick = { showDriverRequestsSheet = true },
                                color = brand.amberWarmContainer,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, brand.amberWarm.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("driver_offline_banner")
                            ) {
                                Text(
                                    text = tr(
                                        "أنت حالياً في وضع «غير متصل». فعّل الزر أعلى الخريطة لاستقبال طلبات الناظور.",
                                        "Vous êtes hors ligne. Activez le bouton en haut pour recevoir les demandes.",
                                        "You are currently offline. Toggle online above to receive Nador ride requests."
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = brand.amberWarm,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                )
                            }
                        } else {
                            Surface(
                                onClick = { showDriverRequestsSheet = true },
                                shape = RoundedCornerShape(16.dp),
                                color = brand.emeraldOnline.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, brand.emeraldOnline.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("driver_requests_dock_button")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(brand.emeraldOnline)
                                        )
                                        Text(
                                            text = if (pendingDriverBids.isNotEmpty()) {
                                                tr(
                                                    "الطلبات المفتوحة (${filteredRides.size}) • عروضي (${pendingDriverBids.size})",
                                                    "Demandes (${filteredRides.size}) • Offres (${pendingDriverBids.size})",
                                                    "Open requests (${filteredRides.size}) • Bids (${pendingDriverBids.size})"
                                                )
                                            } else {
                                                tr(
                                                    "متصل الآن • طلبات الناظور (${filteredRides.size})",
                                                    "En ligne • Demandes Nador (${filteredRides.size})",
                                                    "Online • Nador Requests (${filteredRides.size})"
                                                )
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = brand.emeraldOnline,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = brand.emeraldOnline
                                    ) {
                                        Text(
                                            text = tr("عرض الطلبات", "Voir", "View"),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bottom 2-Button Action Row: [Taxi Category Card] + [طوارئ SOS]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max)
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val isPetitDriver = effectiveDriverTaxiType == TaxiType.PETIT
                        TaxiCategoryCard(
                            label = if (isPetitDriver) {
                                tr("طاكسي صغير", "Petit Taxi", "Petit Taxi")
                            } else {
                                tr("طاكسي كبير", "Grand Taxi", "Grand Taxi")
                            },
                            imageRes = if (isPetitDriver) {
                                R.drawable.img_petit_taxi_side_1798732350291
                            } else {
                                R.drawable.img_grand_taxi_side_1798732355264
                            },
                            selected = true,
                            onClick = {
                                onLocationMessage(if (isPetitDriver) lockedPetitMsg else lockedGrandMsg)
                            },
                            testTag = if (isPetitDriver) "taxi_card_petit" else "taxi_card_grand",
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )

                        Surface(
                            onClick = { showSosDialog = true },
                            shape = RoundedCornerShape(16.dp),
                            color = if (isMySosActive) Color(0xFF059669) else Color(0xFFF3A4AC),
                            contentColor = Color.White,
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 66.dp)
                                .testTag("radar_driver_sos_button")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = tr("زر الطوارئ SOS", "Bouton d'urgence SOS", "Emergency SOS button"),
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                                Text(
                                    text = if (isMySosActive) {
                                        tr("SOS نشط • إيقاف", "SOS actif • Stop", "SOS Active • Stop")
                                    } else {
                                        tr("طوارئ SOS", "Urgence SOS", "SOS")
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showDriverRequestsSheet) {
            DriverRequestsSheet(
                driverName = firstName,
                isOnline = isOnline,
                effectiveDriverTaxiType = effectiveDriverTaxiType,
                openRidesState = openRidesState,
                filteredRides = filteredRides,
                pendingDriverBids = pendingDriverBids,
                myBidsByRideId = myBidsByRideId,
                ridesById = ridesById,
                filteredPresetRoutes = filteredPresetRoutes,
                favoriteIds = favoriteIds,
                selectedRideIdOnMap = selectedRideIdOnMap,
                selectedSubTab = selectedSubTab,
                onSelectSubTab = { selectedSubTab = it },
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                selectedZone = selectedZone,
                zoneOptions = radarZoneOptions,
                onSelectZone = { selectedZone = it },
                currentUserId = currentUserId,
                isBusy = isBusy,
                onSelectRideOnMap = onSelectRideOnMap,
                onAcceptRideAtOffer = onAcceptRideAtOffer,
                onOpenBidSheet = { bidTargetRide = it },
                onSubmitQuickBid = onSubmitBid,
                onWithdrawBid = onWithdrawBid,
                onSelectPresetRoute = { route -> openRideSheetFor(route) },
                onToggleFavorite = { routeId -> FavoriteRoutesManager.toggleFavorite(context, routeId) },
                onDismiss = { showDriverRequestsSheet = false }
            )
        }
    } else {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
        val overlap = 20.dp
        val mapHeight = (maxHeight * 0.49f).coerceIn(310.dp, 430.dp)

        // ── Top Full-Bleed Live Interactive Map ──────────────────────────────
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(mapHeight)
                .align(Alignment.TopCenter)
        ) {
            NadorGoogleMap(
                rides = filteredRides,
                selectedRideId = selectedRideIdOnMap,
                onRidePinClick = { ride -> onSelectRideOnMap(ride.id) },
                onlineDrivers = filteredDrivers,
                showDriversMode = role == UserRole.PASSENGER && passengerActiveRide == null,
                focusedRoute = focusedRoute,
                activeRideStatus = passengerActiveRide?.let { RideStatus.safeValueOf(it.status) },
                userLocation = userLocation,
                trackedDriverLocation = trackedDriverPoint,
                trackedDriverLabel = trackedDriverLabel,
                sosAlerts = if (role == UserRole.DRIVER) sosAlerts else emptyList(),
                focusedSosAlertId = focusedSosAlertId,
                fullBleed = true,
                hideLegend = true,
                hideGpsChip = role == UserRole.DRIVER,
                bottomOverlayPadding = overlap + 10.dp,
                onLocationDetected = onLocationDetected,
                onLocationError = onLocationMessage,
                modifier = Modifier.fillMaxSize()
            )

            // Floating circular menu button (top-start) -> opens Profile & Settings
            Surface(
                onClick = onOpenProfile,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .size(48.dp)
                    .testTag("radar_menu_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Menu,
                        contentDescription = tr("القائمة والإعدادات", "Menu et paramètres", "Menu & Settings"),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // Driver floating controls (top-end)
            if (role == UserRole.DRIVER) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onOpenLostFound,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        shadowElevation = 5.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("radar_lost_found_shortcut")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Inventory2,
                                contentDescription = tr("الضائعات", "Objets perdus", "Lost & Found"),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    OnlineTogglePill(isOnline = isOnline, onToggle = onToggleOnline)
                }
            }

            // Teal-to-Navy Daily Info Banner directly below Menu & GPS bar
            NadorDailyInfoCard(
                userLocation = userLocation,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp, start = 8.dp, end = 8.dp)
            )
        }

        // ── Overlapping Bottom Sheet Surface ─────────────────────────────────
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = mapHeight - overlap),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 10.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Fixed sheet handle + greeting header (never clipped under rounded corners)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = tr("مرحباً", "BIENVENUE", "WELCOME"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                            if (firstName.isNotBlank()) {
                                Text(
                                    text = firstName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (role == UserRole.PASSENGER) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = { onSwitchRole(UserRole.DRIVER) },
                                    shape = RoundedCornerShape(50),
                                    color = if (isDriverApproved) brand.emeraldOnline.copy(alpha = 0.14f) else MaterialTheme.colorScheme.secondaryContainer,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isDriverApproved) brand.emeraldOnline.copy(alpha = 0.45f)
                                        else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("quick_switch_to_driver_pill")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocalTaxi,
                                            contentDescription = tr("وضع السائق", "Mode chauffeur", "Driver mode"),
                                            tint = if (isDriverApproved) brand.emeraldOnline else MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = tr("وضع السائق", "Chauffeur", "Driver"),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isDriverApproved) brand.emeraldOnline else MaterialTheme.colorScheme.onSecondaryContainer,
                                            maxLines = 1
                                        )
                                    }
                                }

                                Surface(
                                    onClick = { showPassengersDialog = true },
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("passengers_count_pill")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Group,
                                            contentDescription = tr("عدد الركاب", "Passagers", "Passengers"),
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "$passengersCount",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.testTag("driver_requests_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Group,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${filteredRides.size}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {

                // 3) Preserved Active / Open Ride & Incoming Bids (always visible when present!)
                if (role == UserRole.PASSENGER) {
                    if (passengerRidesState is UiState.Error) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = passengerRidesState.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }

                    if (passengerActiveRide != null) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(1.5.dp, brand.limeVolt),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = tr(
                                            "لديك رحلة مؤكدة مع السائق ${passengerActiveRide.assignedDriverName.ifBlank { "طاكسي" }}",
                                            "Course confirmée avec ${passengerActiveRide.assignedDriverName.ifBlank { "Taxi" }}",
                                            "Confirmed ride with ${passengerActiveRide.assignedDriverName.ifBlank { "Taxi" }}"
                                        ),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "${RideStatus.safeValueOf(passengerActiveRide.status).labelAr} • ${if (passengerActiveRide.agreedFareDh > 0L) passengerActiveRide.agreedFareDh else passengerActiveRide.offeredFareDh} ${tr("د.م.", "DH", "DH")}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = onOpenActiveRide,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = brand.limeVolt,
                                            contentColor = brand.onLimeVolt
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                    ) {
                                        Text(
                                            tr("متابعة تفاصيل الرحلة", "Suivre la course", "Track ride"),
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                        }
                    } else if (passengerOpenRide != null) {
                        item {
                            PassengerOpenRideCard(
                                ride = passengerOpenRide,
                                onExpired = { onAutoCancelExpiredRide(passengerOpenRide) },
                                onIncreaseFare = {
                                    onUpdateOpenRideOffer(
                                        passengerOpenRide.id,
                                        passengerOpenRide.offeredFareDh + 5L,
                                        passengerOpenRide.note
                                    )
                                },
                                onCancel = { pendingCancelOpenRideId = passengerOpenRide.id }
                            )
                        }
                        val pendingBids = passengerBids.filter { BidStatus.safeValueOf(it.status) == BidStatus.PENDING }
                        item {
                            Text(
                                text = tr(
                                    "عروض السائقين (${pendingBids.size})",
                                    "Offres chauffeurs (${pendingBids.size})",
                                    "Driver bids (${pendingBids.size})"
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (pendingBids.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                                        Text(
                                            text = tr(
                                                "جاري انتظار عروض سائقي الناظور القريبين...",
                                                "En attente des offres des chauffeurs proches...",
                                                "Waiting for nearby Nador driver offers..."
                                            ),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(pendingBids, key = { it.id }) { bid ->
                                IncomingBidCard(
                                    bid = bid,
                                    driverRating = driverRatingStats[bid.driverId],
                                    onAccept = { onPassengerAcceptBid(passengerOpenRide, bid) },
                                    onReject = { onPassengerRejectBid(bid) }
                                )
                            }
                        }
                    }
                }

                // 4) 3-Tab Underline Switcher
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            sheetTabs.forEachIndexed { index, title ->
                                val selected = selectedSubTab == index
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clickable { selectedSubTab = index }
                                        .testTag("radar_subtab_$index"),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(45.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.75f)
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }

                // 5) Rounded Search Bar
                item {
                    TextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = tr("ابحث عن مسار...", "Rechercher un trajet...", "Search a route..."),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = tr("مسح", "Effacer", "Clear"),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("radar_search_input")
                    )
                }

                // 6) Sub-tab Body Content
                if (role == UserRole.PASSENGER) {
                    when (selectedSubTab) {
                        0, 2 -> { // Presets or Favorites
                            if (filteredPresetRoutes.isEmpty()) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.FavoriteBorder,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(32.dp)
                                            )
                                            Text(
                                                text = if (selectedSubTab == 2) {
                                                    tr(
                                                        "لا توجد مسارات مفضلة بعد. اضغط على القلب بجانب أي مسار لحفظه.",
                                                        "Aucun favori pour l'instant. Touchez le cœur pour enregistrer un trajet.",
                                                        "No favorite routes yet. Tap the heart on any route to save it."
                                                    )
                                                } else {
                                                    tr(
                                                        "لا توجد مسارات مطابقة لبحثك.",
                                                        "Aucun trajet ne correspond à votre recherche.",
                                                        "No routes match your search."
                                                    )
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(filteredPresetRoutes, key = { it.id }) { route ->
                                    PresetRouteRow(
                                        route = route,
                                        taxiType = passengerTaxiType,
                                        passengers = passengersCount,
                                        isFavorite = favoriteIds.contains(route.id),
                                        onSelect = { openRideSheetFor(route) },
                                        onToggleFavorite = {
                                            FavoriteRoutesManager.toggleFavorite(context, route.id)
                                        }
                                    )
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                        modifier = Modifier.padding(start = 52.dp)
                                    )
                                }
                            }

                            if (selectedSubTab == 0 && filteredDrivers.isNotEmpty()) {
                                item {
                                    Text(
                                        text = tr(
                                            "السائقون المتصلون الآن (${filteredDrivers.size})",
                                            "Chauffeurs en ligne (${filteredDrivers.size})",
                                            "Online drivers (${filteredDrivers.size})"
                                        ),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 8.dp)
                                    )
                                }
                                items(filteredDrivers.take(5), key = { it.id.ifBlank { it.driverId } }) { driver ->
                                    OnlineDriverCard(driver = driver)
                                }
                            }
                        }

                        1 -> { // Custom Request tab
                            item {
                                Button(
                                    onClick = { openRideSheetFor(null) },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = brand.limeVolt,
                                        contentColor = brand.onLimeVolt
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("open_create_ride_sheet")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = tr("طلب رحلة مخصصة الآن", "Demander un trajet sur mesure", "Request a custom ride"),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }

                            if (passengerOpenRide == null && passengerActiveRide == null) {
                                item {
                                    EmptyRidesCard(
                                        title = tr("لا يوجد طلب نشط حالياً", "Aucune demande active", "No active request"),
                                        subtitle = tr(
                                            "حدد نقطة الانطلاق عبر GPS واختر وجهتك وسعرك المقترح ليظهر فوراً لسائقي الناظور.",
                                            "Choisissez votre départ par GPS, votre destination et votre prix.",
                                            "Set your GPS pickup, destination, and offered fare to notify nearby drivers."
                                        ),
                                        actionLabel = tr("طلب طاكسي الآن", "Commander un taxi", "Request Taxi Now"),
                                        onAction = { openRideSheetFor(null) }
                                    )
                                }
                            }

                            item {
                                Text(
                                    text = tr(
                                        "السائقون المتصلون الآن (${filteredDrivers.size})",
                                        "Chauffeurs en ligne (${filteredDrivers.size})",
                                        "Online drivers (${filteredDrivers.size})"
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            when (onlineDriversState) {
                                is UiState.Loading -> item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                                    }
                                }
                                is UiState.Error -> item {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = onlineDriversState.message,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }
                                is UiState.Success -> {
                                    if (filteredDrivers.isEmpty()) {
                                        item {
                                            Surface(
                                                shape = RoundedCornerShape(16.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = tr(
                                                        "لا يوجد سائقون متصلون حالياً. يمكنك نشر طلبك وسيظهر فور اتصالهم.",
                                                        "Aucun chauffeur en ligne pour le moment. Publiez votre demande dès maintenant.",
                                                        "No drivers online right now. Post your ride and they will see it as soon as they connect."
                                                    ),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(16.dp)
                                                )
                                            }
                                        }
                                    } else {
                                        items(filteredDrivers, key = { it.id.ifBlank { it.driverId } }) { driver ->
                                            OnlineDriverCard(driver = driver)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // ── DRIVER MODE ──────────────────────────────────────────
                    if (!isOnline) {
                        item {
                            Surface(
                                color = brand.amberWarmContainer,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = tr(
                                        "أنت حالياً في وضع «غير متصل». فعّل الزر أعلى الخريطة لاستقبال طلبات الناظور.",
                                        "Vous êtes hors ligne. Activez le bouton en haut pour recevoir les demandes.",
                                        "You are currently offline. Toggle online above to receive Nador ride requests."
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = brand.amberWarm,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }

                    when (selectedSubTab) {
                        0 -> { // Live Requests
                            when (openRidesState) {
                                is UiState.Loading -> item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 32.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator()
                                    }
                                }
                                is UiState.Error -> item {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = openRidesState.message,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                }
                                is UiState.Success -> {
                                    if (filteredRides.isEmpty()) {
                                        item {
                                            EmptyRidesCard(
                                                title = tr("لا توجد طلبات مفتوحة حالياً", "Aucune demande ouverte", "No open requests right now"),
                                                subtitle = tr(
                                                    "ستظهر طلبات الركاب من أحياء الناظور هنا فور نشرها. يمكنك أيضاً نشر طلب تجريبي لاختبار نظام التفاوض.",
                                                    "Les demandes des passagers apparaîtront ici en direct.",
                                                    "Passenger requests from Nador will appear here live."
                                                ),
                                                actionLabel = tr("نشر طلب تجريبي", "Publier un test", "Post test ride"),
                                                onAction = { openRideSheetFor(null) }
                                            )
                                        }
                                    } else {
                                        items(filteredRides, key = { it.id }) { ride ->
                                            val isSelected = ride.id == selectedRideIdOnMap
                                            val existingBid = myBidsByRideId[ride.id]
                                            val isOwnRequest = ride.passengerId == currentUserId
                                            RideRequestCard(
                                                ride = ride,
                                                isSelected = isSelected,
                                                existingBid = existingBid,
                                                isOwnRequest = isOwnRequest,
                                                isBusy = isBusy,
                                                onSelect = { onSelectRideOnMap(ride.id) },
                                                onInstantAccept = { onAcceptRideAtOffer(ride) },
                                                onOpenBidSheet = { bidTargetRide = ride },
                                                onQuickBid = { addAmount ->
                                                    val eta = NadorLocations.estimateEtaMinutes(ride.distanceKm).coerceAtMost(12)
                                                    onSubmitBid(ride, ride.offeredFareDh + addAmount, eta.toLong())
                                                },
                                                onWithdrawBid = { existingBid?.let(onWithdrawBid) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        1 -> { // Driver My Bids
                            if (pendingDriverBids.isEmpty()) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = tr(
                                                "لم ترسل أي عروض معلّقة حالياً. تصفّح الطلبات وأرسل عرضك المقابل.",
                                                "Aucune offre en attente pour le moment.",
                                                "You have no pending bids right now."
                                            ),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(24.dp)
                                        )
                                    }
                                }
                            } else {
                                items(pendingDriverBids, key = { it.id }) { bid ->
                                    DriverPendingBidCard(
                                        bid = bid,
                                        ride = ridesById[bid.rideId],
                                        onWithdraw = { onWithdrawBid(bid) }
                                    )
                                }
                            }
                        }

                        2 -> { // Driver Routes Reference
                            items(filteredPresetRoutes, key = { it.id }) { route ->
                                PresetRouteRow(
                                    route = route,
                                    taxiType = effectiveDriverTaxiType,
                                    passengers = 1,
                                    isFavorite = favoriteIds.contains(route.id),
                                    onSelect = { openRideSheetFor(route) },
                                    onToggleFavorite = {
                                        FavoriteRoutesManager.toggleFavorite(context, route.id)
                                    }
                                )
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.padding(start = 52.dp)
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(6.dp)) }
            }

            val showPetitCard = role == UserRole.PASSENGER || effectiveDriverTaxiType == TaxiType.PETIT
            val showGrandCard = role == UserRole.PASSENGER || effectiveDriverTaxiType == TaxiType.GRAND

            val lockedPetitMsg = tr(
                "حسابك مثبّت كسائق طاكسي صغير",
                "Compte verrouillé en Petit Taxi",
                "Locked to Petit Taxi"
            )
            val lockedGrandMsg = tr(
                "حسابك مثبّت كسائق طاكسي كبير",
                "Compte verrouillé en Grand Taxi",
                "Locked to Grand Taxi"
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 3.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("radar_bottom_selector_bar")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showPetitCard) {
                            TaxiCategoryCard(
                                label = tr("طاكسي صغير", "Petit Taxi", "Petit Taxi"),
                                imageRes = R.drawable.img_petit_taxi_side_1798732350291,
                                selected = if (role == UserRole.PASSENGER) passengerTaxiType == TaxiType.PETIT else true,
                                onClick = {
                                    if (role == UserRole.PASSENGER) {
                                        passengerTaxiType = TaxiType.PETIT
                                    } else {
                                        onLocationMessage(lockedPetitMsg)
                                    }
                                },
                                testTag = "taxi_card_petit",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (showGrandCard) {
                            TaxiCategoryCard(
                                label = tr("طاكسي كبير", "Grand Taxi", "Grand Taxi"),
                                imageRes = R.drawable.img_grand_taxi_side_1798732355264,
                                selected = if (role == UserRole.PASSENGER) passengerTaxiType == TaxiType.GRAND else true,
                                onClick = {
                                    if (role == UserRole.PASSENGER) {
                                        passengerTaxiType = TaxiType.GRAND
                                    } else {
                                        onLocationMessage(lockedGrandMsg)
                                    }
                                },
                                testTag = "taxi_card_grand",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (role == UserRole.DRIVER) {
                            val isMySosActive = myActiveSosAlert != null
                            Surface(
                                onClick = { showSosDialog = true },
                                shape = RoundedCornerShape(16.dp),
                                color = if (isMySosActive) Color(0xFF059669) else MaterialTheme.colorScheme.error,
                                contentColor = Color.White,
                                shadowElevation = 3.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 66.dp)
                                    .testTag("radar_driver_sos_button")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Warning,
                                        contentDescription = tr("زر الطوارئ SOS", "Bouton d'urgence SOS", "Emergency SOS button"),
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Text(
                                        text = if (isMySosActive) {
                                            tr("SOS نشط • إيقاف", "SOS actif • Stop", "SOS Active • Stop")
                                        } else {
                                            tr("طوارئ SOS", "Urgence SOS", "SOS")
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        } else {
                            Box(modifier = Modifier.weight(1.05f)) {
                                Surface(
                                    onClick = { zoneMenuExpanded = true },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .testTag("radar_zone_selector")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = tr(selectedZone.labelAr, selectedZone.labelFr, selectedZone.labelEn),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = tr("اختيار المنطقة", "Choisir la zone", "Select zone"),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = zoneMenuExpanded,
                                    onDismissRequest = { zoneMenuExpanded = false }
                                ) {
                                    radarZoneOptions.forEach { option ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = tr(option.labelAr, option.labelFr, option.labelEn),
                                                    fontWeight = if (option.key == selectedZone.key) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (option.key == selectedZone.key) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                )
                                            },
                                            onClick = {
                                                selectedZone = option
                                                zoneMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
        }
        }
    }

    if (showPassengersDialog) {
        PassengersPickerDialog(
            initialCount = passengersCount,
            onConfirm = { newCount ->
                passengersCount = newCount
                if (newCount >= 4) passengerTaxiType = TaxiType.GRAND
                showPassengersDialog = false
            },
            onDismiss = { showPassengersDialog = false }
        )
    }

    bidTargetRide?.let { ride ->
        val existingBid = myBidsByRideId[ride.id]
        CustomBidBottomSheet(
            ride = ride,
            initialBidDh = existingBid?.bidFareDh ?: (ride.offeredFareDh + 5L),
            onDismiss = { bidTargetRide = null },
            onSubmitBid = { fare, eta ->
                onSubmitBid(ride, fare, eta)
                bidTargetRide = null
            }
        )
    }

    if (showCreateRideSheet) {
        CreateRideBottomSheet(
            initialUserLocation = userLocation,
            prefillPickup = prefillPickup,
            prefillDropoff = prefillDropoff,
            prefillTaxiType = if (role == UserRole.PASSENGER) passengerTaxiType else prefillPickup?.let { p ->
                prefillDropoff?.let { d -> NadorLocations.suggestedTaxiType(p.key, d.key) }
            },
            prefillPassengers = passengersCount,
            onLocationDetected = onLocationDetected,
            onDismiss = { showCreateRideSheet = false },
            onCreateRide = { pArea, pKey, pLat, pLng, dArea, dKey, dLat, dLng, dist, type, passengers, fare, note ->
                onCreateRide(pArea, pKey, pLat, pLng, dArea, dKey, dLat, dLng, dist, type, passengers, fare, note)
                showCreateRideSheet = false
            }
        )
    }

    if (showSosDialog && role == UserRole.DRIVER) {
        val taxiTypeLabel = effectiveDriverTaxiType.localizedLabel(lang)
        val fallbackArea = profile?.preferredZone.orEmpty().ifBlank { "الناظور" }
        EmergencySosDialog(
            driverName = profile?.displayName.orEmpty().ifBlank { "سائق" },
            taxiNumber = profile?.taxiNumber.orEmpty(),
            taxiTypeLabel = taxiTypeLabel,
            pickupArea = fallbackArea,
            dropoffArea = "",
            currentLocation = userLocation,
            isMySosActive = myActiveSosAlert != null,
            isBusy = isBusy,
            onTriggerSos = { note ->
                onTriggerSos("", fallbackArea, note)
            },
            onResolveSos = onResolveSos,
            onDismiss = { showSosDialog = false }
        )
    }

    pendingCancelOpenRideId?.let { rideIdToCancel ->
        CancelRideReasonDialog(
            role = UserRole.PASSENGER,
            isBusy = isBusy,
            onDismiss = { pendingCancelOpenRideId = null },
            onConfirmCancel = { reason ->
                onCancelRide(rideIdToCancel, reason)
                pendingCancelOpenRideId = null
            }
        )
    }
}
