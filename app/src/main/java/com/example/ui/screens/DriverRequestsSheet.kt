package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.NadorLocations
import com.example.data.PresetTaxiRoute
import com.example.data.RideBid
import com.example.data.RideRequest
import com.example.data.TaxiType
import com.example.data.UiState
import com.example.i18n.tr
import com.example.ui.theme.TaxiNadorThemeExtras

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DriverRequestsSheet(
    driverName: String,
    isOnline: Boolean,
    effectiveDriverTaxiType: TaxiType,
    openRidesState: UiState<List<RideRequest>>,
    filteredRides: List<RideRequest>,
    pendingDriverBids: List<RideBid>,
    myBidsByRideId: Map<String, RideBid>,
    ridesById: Map<String, RideRequest>,
    filteredPresetRoutes: List<PresetTaxiRoute>,
    favoriteIds: Set<String>,
    selectedRideIdOnMap: String?,
    selectedSubTab: Int,
    onSelectSubTab: (Int) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedZone: RadarZoneOption,
    zoneOptions: List<RadarZoneOption>,
    onSelectZone: (RadarZoneOption) -> Unit,
    currentUserId: String,
    isBusy: Boolean,
    onSelectRideOnMap: (String?) -> Unit,
    onAcceptRideAtOffer: (RideRequest) -> Unit,
    onOpenBidSheet: (RideRequest) -> Unit,
    onSubmitQuickBid: (RideRequest, Long, Long) -> Unit,
    onWithdrawBid: (RideBid) -> Unit,
    onSelectPresetRoute: (PresetTaxiRoute?) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val brand = TaxiNadorThemeExtras.brandColors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var zoneMenuExpanded by remember { mutableStateOf(false) }

    val sheetTabs = listOf(
        tr("الطلبات", "Demandes", "Requests"),
        tr("عروضي", "Mes offres", "My Bids"),
        tr("المسارات", "Trajets", "Routes")
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("driver_requests_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 380.dp, max = 660.dp)
        ) {
            // Header row with title, zone filter, and open requests count
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (driverName.isNotBlank()) {
                            tr("طلبات الناظور • $driverName", "Demandes • $driverName", "Requests • $driverName")
                        } else {
                            tr("طلبات الناظور", "Demandes Nador", "Nador Requests")
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        Surface(
                            onClick = { zoneMenuExpanded = true },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("radar_zone_selector")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = tr(selectedZone.labelAr, selectedZone.labelFr, selectedZone.labelEn),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = tr("اختيار المنطقة", "Choisir la zone", "Select zone"),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = zoneMenuExpanded,
                            onDismissRequest = { zoneMenuExpanded = false }
                        ) {
                            zoneOptions.forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = tr(option.labelAr, option.labelFr, option.labelEn),
                                            fontWeight = if (option.key == selectedZone.key) FontWeight.Bold else FontWeight.Normal,
                                            color = if (option.key == selectedZone.key) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = {
                                        onSelectZone(option)
                                        zoneMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.testTag("driver_requests_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Group,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "${filteredRides.size}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 3-Tab Switcher
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            sheetTabs.forEachIndexed { index, title ->
                                val selected = selectedSubTab == index
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clickable { onSelectSubTab(index) }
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

                // Search Bar
                item {
                    TextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = {
                            Text(
                                text = tr("ابحث عن مسار أو راكب...", "Rechercher un trajet...", "Search a route or passenger..."),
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
                                IconButton(onClick = { onSearchQueryChange("") }) {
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

                if (!isOnline) {
                    item {
                        Surface(
                            color = brand.amberWarmContainer,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, brand.amberWarm.copy(alpha = 0.35f)),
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
                                        .padding(vertical = 28.dp),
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
                                                "ستظهر طلبات الركاب من أحياء الناظور هنا فور نشرها.",
                                                "Les demandes des passagers apparaîtront ici en direct.",
                                                "Passenger requests from Nador will appear here live."
                                            ),
                                            actionLabel = tr("نشر طلب تجريبي", "Publier un test", "Post test ride"),
                                            onAction = {
                                                onDismiss()
                                                onSelectPresetRoute(null)
                                            }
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
                                            onOpenBidSheet = { onOpenBidSheet(ride) },
                                            onQuickBid = { addAmount ->
                                                val eta = NadorLocations.estimateEtaMinutes(ride.distanceKm).coerceAtMost(12)
                                                onSubmitQuickBid(ride, ride.offeredFareDh + addAmount, eta.toLong())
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
                                onSelect = {
                                    onDismiss()
                                    onSelectPresetRoute(route)
                                },
                                onToggleFavorite = { onToggleFavorite(route.id) }
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                modifier = Modifier.padding(start = 52.dp)
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }
}
