package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BidStatus
import com.example.data.NadorLocations
import com.example.data.OnlineDriver
import com.example.data.RideBid
import com.example.data.RideRequest
import com.example.data.RideStatus
import com.example.data.TaxiType
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.ui.TaxiFilter
import com.example.location.GeoPoint
import com.example.ui.components.CreateRideBottomSheet
import com.example.ui.components.CustomBidBottomSheet
import com.example.ui.components.FocusedRoutePoints
import com.example.ui.components.NadorGoogleMap
import com.example.ui.components.OnlineTogglePill
import com.example.ui.components.RouteTimeline
import com.example.ui.components.TaxiTypeBadge
import com.example.ui.theme.TaxiNadorThemeExtras

import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Star
import androidx.compose.ui.graphics.Color
import com.example.i18n.tr
import com.example.ui.components.RideCountdownBadge
import com.example.ui.components.isRideExpired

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
    driverRatingStats: Map<String, Pair<Double, Int>> = emptyMap(),
    onAutoCancelExpiredRide: (RideRequest) -> Unit = {},
    onOpenLostFound: () -> Unit = {},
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
    onCancelRide: (String) -> Unit,
    onUpdateOpenRideOffer: (String, Long, String) -> Unit,
    onOpenActiveRide: () -> Unit
) {
    val role = UserRole.safeValueOf(profile?.role)
    val isOnline = profile?.online ?: true
    val brand = TaxiNadorThemeExtras.brandColors

    var bidTargetRide by remember { mutableStateOf<RideRequest?>(null) }
    var showCreateRideSheet by remember { mutableStateOf(false) }

    val onlineDrivers = (onlineDriversState as? UiState.Success)?.data.orEmpty()
    val filteredDrivers = remember(onlineDrivers, taxiFilter) {
        when (taxiFilter) {
            TaxiFilter.ALL -> onlineDrivers
            TaxiFilter.PETIT -> onlineDrivers.filter { TaxiType.safeValueOf(it.taxiType) == TaxiType.PETIT }
            TaxiFilter.GRAND -> onlineDrivers.filter { TaxiType.safeValueOf(it.taxiType) == TaxiType.GRAND }
        }
    }
    val openRides = (openRidesState as? UiState.Success)?.data.orEmpty()
        .filter { !isRideExpired(it) }
    val filteredRides = remember(openRides, taxiFilter) {
        when (taxiFilter) {
            TaxiFilter.ALL -> openRides
            TaxiFilter.PETIT -> openRides.filter { TaxiType.safeValueOf(it.taxiType) == TaxiType.PETIT }
            TaxiFilter.GRAND -> openRides.filter { TaxiType.safeValueOf(it.taxiType) == TaxiType.GRAND }
        }
    }
    val myBidsByRideId = remember(driverBidsState) {
        (driverBidsState as? UiState.Success)?.data.orEmpty()
            .filter { BidStatus.safeValueOf(it.status) == BidStatus.PENDING }
            .associateBy { it.rideId }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Bar with Role Switcher & Online Toggle
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (role == UserRole.DRIVER) "رادار طلبات الناظور" else "اطلب طاكسي في الناظور",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (role == UserRole.DRIVER) "اقبل السعر أو أرسل عرضك المقابل"
                        else "حدد سعرك واستقبل عروض السائقين",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (role == UserRole.DRIVER) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onOpenLostFound,
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.testTag("radar_lost_found_shortcut")
                        ) {
                            Icon(
                                Icons.Rounded.Inventory2,
                                contentDescription = tr("الضائعات", "Objets perdus", "Lost & Found"),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(10.dp).size(20.dp)
                            )
                        }
                        OnlineTogglePill(isOnline = isOnline, onToggle = onToggleOnline)
                    }
                } else {
                    Surface(
                        onClick = { onSwitchRole(UserRole.DRIVER) },
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("وضع السائق", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Quick Role Switch & Publish CTA
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { showCreateRideSheet = true },
                    shape = RoundedCornerShape(14.dp),
                    color = if (role == UserRole.PASSENGER) brand.limeVolt else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_create_ride_sheet")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = if (role == UserRole.PASSENGER) brand.onLimeVolt else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (role == UserRole.PASSENGER) "طلب رحلة جديدة" else "نشر طلب تجريبي",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (role == UserRole.PASSENGER) brand.onLimeVolt else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                if (role == UserRole.DRIVER) {
                    Surface(
                        onClick = { onSwitchRole(UserRole.PASSENGER) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.testTag("switch_to_passenger_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("وضع الراكب", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Interactive Nador Google Map (with GPS & fallback canvas when MAPS_API_KEY is unset)
        item {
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
                (onlineDriversState as? UiState.Success)?.data
                    ?.firstOrNull { it.driverId == passengerActiveRide.assignedDriverId }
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
                passengerActiveRide.assignedDriverName.ifBlank { "طاكسي" }
            }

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
                onLocationDetected = onLocationDetected,
                onLocationError = onLocationMessage,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(275.dp)
            )
        }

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

            val passengerRidesList = (passengerRidesState as? UiState.Success)?.data.orEmpty()
            val passengerActiveRide = passengerRidesList.firstOrNull { RideStatus.safeValueOf(it.status).isActive }
            val passengerOpenRide = passengerRidesList.firstOrNull { RideStatus.safeValueOf(it.status) == RideStatus.OPEN }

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
                                text = "لديك رحلة مؤكدة مع السائق ${passengerActiveRide.assignedDriverName.ifBlank { "طاكسي" }}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${RideStatus.safeValueOf(passengerActiveRide.status).labelAr} • ${if (passengerActiveRide.agreedFareDh > 0L) passengerActiveRide.agreedFareDh else passengerActiveRide.offeredFareDh} د.م.",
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
                                Text("متابعة تفاصيل الرحلة", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }

            if (passengerOpenRide == null && passengerActiveRide == null) {
                item {
                    EmptyRidesCard(
                        title = "لا يوجد طلب نشط حالياً",
                        subtitle = "اضغط على «طلب رحلة جديدة» واختر حي الانطلاق والوجهة وسعرك المقترح ليظهر فوراً للسائقين المتصلين.",
                        actionLabel = "طلب طاكسي الآن",
                        onAction = { showCreateRideSheet = true }
                    )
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
                        onCancel = { onCancelRide(passengerOpenRide.id) }
                    )
                }
                item {
                    Text(
                        text = "عروض السائقين (${passengerBids.count { BidStatus.safeValueOf(it.status) == BidStatus.PENDING }})",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                val pendingBids = passengerBids.filter { BidStatus.safeValueOf(it.status) == BidStatus.PENDING }
                if (pendingBids.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                Text(
                                    text = "جاري انتظار عروض سائقي الناظور القريبين...",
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

            // Live Online Drivers List for Passengers
            item {
                Text(
                    text = "السائقون المتصلون الآن (${filteredDrivers.size})",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 6.dp)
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
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "لا يوجد سائقون متصلون في هذه الفئة حالياً. يمكنك نشر طلبك وسيظهر لكل سائق فور اتصاله.",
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
        } else {
            // DRIVER MODE: Filter chips + Live Open Requests
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TaxiFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = taxiFilter == filter,
                            onClick = { onSelectFilter(filter) },
                            label = { Text(filter.labelAr) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            if (!isOnline) {
                item {
                    Surface(
                        color = brand.amberWarmContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "أنت حالياً في وضع «غير متصل». فعّل الزر أعلاه لتأكيد استعدادك لاستقبال طلبات الناظور.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = brand.amberWarm,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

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
                                title = "لا توجد طلبات مفتوحة حالياً",
                                subtitle = "ستظهر طلبات الركاب من أحياء الناظور هنا فور نشرها. يمكنك أيضاً نشر طلب تجريبي لاختبار نظام التفاوض.",
                                actionLabel = "نشر طلب تجريبي",
                                onAction = { showCreateRideSheet = true }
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
            onLocationDetected = onLocationDetected,
            onDismiss = { showCreateRideSheet = false },
            onCreateRide = { pArea, pKey, pLat, pLng, dArea, dKey, dLat, dLng, dist, type, passengers, fare, note ->
                onCreateRide(pArea, pKey, pLat, pLng, dArea, dKey, dLat, dLng, dist, type, passengers, fare, note)
                showCreateRideSheet = false
            }
        )
    }
}

@Composable
private fun RideRequestCard(
    ride: RideRequest,
    isSelected: Boolean,
    existingBid: RideBid?,
    isOwnRequest: Boolean,
    isBusy: Boolean,
    onSelect: () -> Unit,
    onInstantAccept: () -> Unit,
    onOpenBidSheet: () -> Unit,
    onQuickBid: (Long) -> Unit,
    onWithdrawBid: () -> Unit
) {
    val brand = TaxiNadorThemeExtras.brandColors
    val taxiType = TaxiType.safeValueOf(ride.taxiType)

    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = if (isSelected) 3.dp else 1.dp,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ride_request_card_${ride.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top row: Taxi Type + Offered Fare in DH
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TaxiTypeBadge(taxiType = taxiType)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Group,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${ride.passengersCount}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Route,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${ride.distanceKm} كلم",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RideCountdownBadge(ride = ride)
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "${ride.offeredFareDh} د.م.",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            RouteTimeline(pickup = ride.pickupArea, dropoff = ride.dropoffArea)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Rounded.Person,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (isOwnRequest) "${ride.passengerName} (طلبك)" else ride.passengerName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (ride.note.isNotBlank()) {
                    Text(
                        text = "• ${ride.note}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            AnimatedVisibility(visible = existingBid != null) {
                existingBid?.let { bid ->
                    Surface(
                        color = brand.amberWarmContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "عرضك المرسل: ${bid.bidFareDh} د.م. (وصول خلال ${bid.etaMinutes} د)",
                                style = MaterialTheme.typography.labelLarge,
                                color = brand.amberWarm
                            )
                            TextButton(onClick = onWithdrawBid) {
                                Text("سحب", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            // Bidding Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onInstantAccept,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = brand.limeVolt,
                        contentColor = brand.onLimeVolt
                    ),
                    modifier = Modifier
                        .weight(1.35f)
                        .height(48.dp)
                        .testTag("accept_offer_button")
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "قبول ${ride.offeredFareDh} د.م.",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                OutlinedButton(
                    onClick = onOpenBidSheet,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("counter_offer_button")
                ) {
                    Icon(Icons.Rounded.Gavel, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (existingBid != null) "تعديل" else "عرض سعر", style = MaterialTheme.typography.labelLarge)
                }
            }

            // Quick Counter-Offer Chips (+5 / +10 DH)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(5L, 10L, 15L).forEach { add ->
                    Surface(
                        onClick = { onQuickBid(add) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${ride.offeredFareDh + add} د.م. (+$add)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PassengerOpenRideCard(
    ride: RideRequest,
    onExpired: () -> Unit = {},
    onIncreaseFare: () -> Unit,
    onCancel: () -> Unit
) {
    val brand = TaxiNadorThemeExtras.brandColors
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TaxiTypeBadge(TaxiType.safeValueOf(ride.taxiType))
                    RideCountdownBadge(ride = ride, onExpired = onExpired)
                }
                Text(
                    text = "${ride.offeredFareDh} د.م.",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            RouteTimeline(pickup = ride.pickupArea, dropoff = ride.dropoffArea)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onIncreaseFare,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = brand.limeVolt,
                        contentColor = brand.onLimeVolt
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("رفع السعر +5 د.م.", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onCancel,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("إلغاء")
                }
            }
        }
    }
}

@Composable
private fun IncomingBidCard(
    bid: RideBid,
    driverRating: Pair<Double, Int>? = null,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    val brand = TaxiNadorThemeExtras.brandColors
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(bid.driverName, style = MaterialTheme.typography.titleMedium)
                        driverRating?.let { (avg, cnt) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = Color(0xFFF59E0B),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${"%.1f".format(avg)} ($cnt)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                    Text(
                        text = buildString {
                            append(TaxiType.safeValueOf(bid.taxiType).labelAr)
                            if (bid.taxiNumber.isNotBlank()) append(" • رقم ${bid.taxiNumber}")
                            if (bid.vehicleModel.isNotBlank()) append(" • ${bid.vehicleModel}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${bid.bidFareDh} د.م.",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "وصول خلال ${bid.etaMinutes} د",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onAccept,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = brand.limeVolt,
                        contentColor = brand.onLimeVolt
                    ),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                ) {
                    Text("قبول العرض", fontWeight = FontWeight.ExtraBold)
                }
                OutlinedButton(
                    onClick = onReject,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("رفض")
                }
            }
        }
    }
}

@Composable
fun EmptyRidesCard(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val brand = TaxiNadorThemeExtras.brandColors
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_rides),
                contentDescription = stringResource(R.string.cd_empty_rides),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(155.dp)
                    .clip(RoundedCornerShape(18.dp)),
                contentScale = ContentScale.Crop
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = brand.limeVolt,
                    contentColor = brand.onLimeVolt
                ),
                modifier = Modifier.height(48.dp)
            ) {
                Text(actionLabel, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun OnlineDriverCard(driver: OnlineDriver) {
    val brand = TaxiNadorThemeExtras.brandColors
    val taxiType = TaxiType.safeValueOf(driver.taxiType)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("online_driver_card_${driver.driverId}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(brand.emeraldOnline)
                )
                Column {
                    Text(
                        text = driver.displayName.ifBlank { "سائق طاكسي" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = buildString {
                            append(driver.preferredZone.ifBlank { "وسط المدينة" })
                            if (driver.taxiNumber.isNotBlank()) append(" • رقم ${driver.taxiNumber}")
                            if (driver.vehicleModel.isNotBlank()) append(" • ${driver.vehicleModel}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            TaxiTypeBadge(taxiType = taxiType)
        }
    }
}
