package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyRowItems
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AdminBroadcast
import com.example.data.AppReleaseConfig
import com.example.data.BroadcastAudience
import com.example.data.BroadcastType
import com.example.data.DriverApplication
import com.example.data.DriverApprovalStatus
import com.example.data.DriverDocType
import com.example.data.OnlineDriver
import com.example.data.RegisteredPassengerItem
import com.example.data.RideRequest
import com.example.data.RideStatus
import com.example.data.TaxiType
import com.example.data.UiState
import com.example.i18n.tr
import com.example.media.DriverDocImageHelper
import com.example.media.DriverDossierExporter
import com.example.ui.components.AdminActiveDriverCard
import com.example.ui.components.AdminActiveDriversSummaryCard
import com.example.ui.components.AdminPassengerCard
import com.example.ui.components.AdminPassengersSummaryCard
import com.example.ui.components.AdminRideRecordCard
import com.example.ui.components.AdminRidesSummaryCard
import com.example.ui.components.AdminUpdateCenter
import com.example.ui.components.TaxiTypeBadge
import com.example.ui.theme.TaxiNadorThemeExtras
import kotlinx.coroutines.launch

private enum class AdminSection(val labelAr: String) {
    DRIVERS("اعتماد السائقين"),
    ACTIVE_DRIVERS("السائقون العاملون"),
    PASSENGERS("الراكبون"),
    RIDES("الرحلات"),
    UPDATES("إرسال التحديثات")
}

private enum class AdminFilter(val labelAr: String) {
    PENDING("بانتظار الموافقة"),
    APPROVED("مقبولون"),
    REJECTED("مرفوضون"),
    ALL("الكل")
}

private enum class AdminRideFilter(val labelAr: String) {
    ALL("الكل"),
    COMPLETED("مكتملة"),
    CANCELLED("ملغاة"),
    INCOMPLETE("غير مكتملة (مفتوحة/ملغاة/جارية)")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminApprovalScreen(
    applicationsState: UiState<List<DriverApplication>>,
    onlineDriversState: UiState<List<OnlineDriver>> = UiState.Success(emptyList()),
    adminPassengersState: UiState<List<RegisteredPassengerItem>> = UiState.Success(emptyList()),
    adminAllRidesState: UiState<List<RideRequest>> = UiState.Success(emptyList()),
    appRelease: AppReleaseConfig?,
    adminBroadcast: AdminBroadcast?,
    isBusy: Boolean,
    selectedDocs: Map<DriverDocType, String>?,
    isLoadingDocs: Boolean,
    onLoadDriverDocs: (String) -> Unit,
    onClearDriverDocs: () -> Unit,
    onReviewDriver: (driverId: String, decision: DriverApprovalStatus, note: String) -> Unit,
    onPublishBroadcast: (
        title: String,
        message: String,
        audience: BroadcastAudience,
        type: BroadcastType,
        actionUrl: String,
        actionLabel: String
    ) -> Unit,
    onClearBroadcast: () -> Unit,
    onPublishRelease: (
        latestVersionCode: Long,
        latestVersionName: String,
        title: String,
        releaseNotes: String,
        updateUrl: String,
        forceUpdate: Boolean
    ) -> Unit,
    onClearRelease: () -> Unit,
    onShowMessage: (String) -> Unit = {}
) {
    val brand = TaxiNadorThemeExtras.brandColors
    var section by remember { mutableStateOf(AdminSection.DRIVERS) }
    var filter by remember { mutableStateOf(AdminFilter.PENDING) }
    var rideFilter by remember { mutableStateOf(AdminRideFilter.ALL) }
    var taxiClassFilter by remember { mutableStateOf<TaxiType?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var reviewingApp by remember { mutableStateOf<DriverApplication?>(null) }

    val allApps = (applicationsState as? UiState.Success)?.data.orEmpty()
    val appsByDriverId = remember(allApps) {
        allApps.associateBy { it.driverId }
    }
    val onlineDrivers = (onlineDriversState as? UiState.Success)?.data.orEmpty()
    val onlineCount = onlineDrivers.size
    val onlinePetitCount = remember(onlineDrivers) {
        onlineDrivers.count { TaxiType.safeValueOf(it.taxiType) == TaxiType.PETIT }
    }
    val onlineGrandCount = remember(onlineDrivers) {
        onlineDrivers.count { TaxiType.safeValueOf(it.taxiType) == TaxiType.GRAND }
    }
    val onlineGpsCount = remember(onlineDrivers) {
        onlineDrivers.count { it.lat != null && it.lng != null }
    }

    val allPassengers = (adminPassengersState as? UiState.Success)?.data.orEmpty()
    val passengersCount = allPassengers.size
    val passengersWithPhoneCount = remember(allPassengers) {
        allPassengers.count { !it.privateInfo?.phone.isNullOrBlank() }
    }
    val passengersConfirmedPhoneCount = remember(allPassengers) {
        allPassengers.count { it.privateInfo?.phoneConfirmed == true && !it.privateInfo?.phone.isNullOrBlank() }
    }
    val passengerPhoneById = remember(allPassengers) {
        allPassengers.mapNotNull { item ->
            val phone = item.privateInfo?.phone?.trim().orEmpty()
            if (phone.isBlank()) null else item.userId to phone
        }.toMap()
    }

    val allRides = (adminAllRidesState as? UiState.Success)?.data.orEmpty()
    val totalRidesCount = allRides.size
    val completedRidesCount = remember(allRides) {
        allRides.count { RideStatus.safeValueOf(it.status) == RideStatus.COMPLETED }
    }
    val cancelledRidesCount = remember(allRides) {
        allRides.count { RideStatus.safeValueOf(it.status) == RideStatus.CANCELLED }
    }
    val openOrActiveRidesCount = remember(allRides) {
        allRides.count {
            val st = RideStatus.safeValueOf(it.status)
            st != RideStatus.COMPLETED && st != RideStatus.CANCELLED
        }
    }

    val pendingCount = remember(allApps) {
        allApps.count { DriverApprovalStatus.safeValueOf(it.status) == DriverApprovalStatus.PENDING }
    }
    val approvedCount = remember(allApps) {
        allApps.count { DriverApprovalStatus.safeValueOf(it.status) == DriverApprovalStatus.APPROVED }
    }
    val filteredApps = remember(allApps, filter, taxiClassFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        allApps
            .filter { app ->
                when (filter) {
                    AdminFilter.PENDING -> DriverApprovalStatus.safeValueOf(app.status) == DriverApprovalStatus.PENDING
                    AdminFilter.APPROVED -> DriverApprovalStatus.safeValueOf(app.status) == DriverApprovalStatus.APPROVED
                    AdminFilter.REJECTED -> DriverApprovalStatus.safeValueOf(app.status) == DriverApprovalStatus.REJECTED
                    AdminFilter.ALL -> true
                }
            }
            .filter { app ->
                taxiClassFilter == null || TaxiType.safeValueOf(app.taxiType) == taxiClassFilter
            }
            .filter { app ->
                if (q.isEmpty()) true
                else {
                    app.displayName.lowercase().contains(q) ||
                        app.taxiNumber.lowercase().contains(q) ||
                        app.phone.lowercase().contains(q) ||
                        app.email.lowercase().contains(q) ||
                        app.agrementNumber.lowercase().contains(q) ||
                        app.vehicleModel.lowercase().contains(q) ||
                        app.preferredZone.lowercase().contains(q)
                }
            }
    }
    val filteredOnlineDrivers = remember(onlineDrivers, appsByDriverId, taxiClassFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        onlineDrivers
            .filter { driver ->
                taxiClassFilter == null || TaxiType.safeValueOf(driver.taxiType) == taxiClassFilter
            }
            .filter { driver ->
                if (q.isEmpty()) true
                else {
                    val matchedApp = appsByDriverId[driver.driverId]
                    driver.displayName.lowercase().contains(q) ||
                        driver.taxiNumber.lowercase().contains(q) ||
                        driver.vehicleModel.lowercase().contains(q) ||
                        driver.preferredZone.lowercase().contains(q) ||
                        (matchedApp?.phone?.lowercase()?.contains(q) == true) ||
                        (matchedApp?.email?.lowercase()?.contains(q) == true) ||
                        (matchedApp?.taxiNumber?.lowercase()?.contains(q) == true)
                }
            }
    }
    val filteredPassengers = remember(allPassengers, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) allPassengers
        else {
            allPassengers.filter { item ->
                item.profile.displayName.lowercase().contains(q) ||
                    item.profile.preferredZone.lowercase().contains(q) ||
                    (item.privateInfo?.phone?.lowercase()?.contains(q) == true) ||
                    (item.privateInfo?.email?.lowercase()?.contains(q) == true)
            }
        }
    }
    val filteredRides = remember(allRides, rideFilter, taxiClassFilter, searchQuery, passengerPhoneById) {
        val q = searchQuery.trim().lowercase()
        allRides
            .filter { ride ->
                val st = RideStatus.safeValueOf(ride.status)
                when (rideFilter) {
                    AdminRideFilter.ALL -> true
                    AdminRideFilter.COMPLETED -> st == RideStatus.COMPLETED
                    AdminRideFilter.CANCELLED -> st == RideStatus.CANCELLED
                    AdminRideFilter.INCOMPLETE -> st != RideStatus.COMPLETED
                }
            }
            .filter { ride ->
                taxiClassFilter == null || TaxiType.safeValueOf(ride.taxiType) == taxiClassFilter
            }
            .filter { ride ->
                if (q.isEmpty()) true
                else {
                    val pPhone = passengerPhoneById[ride.passengerId].orEmpty().lowercase()
                    ride.passengerName.lowercase().contains(q) ||
                        ride.assignedDriverName.lowercase().contains(q) ||
                        ride.assignedTaxiNumber.lowercase().contains(q) ||
                        ride.pickupArea.lowercase().contains(q) ||
                        ride.dropoffArea.lowercase().contains(q) ||
                        ride.cancellationReason.lowercase().contains(q) ||
                        ride.cancelledByName.lowercase().contains(q) ||
                        pPhone.contains(q)
                }
            }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AdminPanelSettings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                    Column {
                        Text(
                            text = tr("لوحة الإدارة والأرشيف — طاكسي الناظور", "Panneau Admin & Archive — Taxi Nador", "Admin & Archive — Taxi Nador"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = tr(
                                "السائقون: ${allApps.size} • عاملون الآن: $onlineCount • الراكبون: $passengersCount • الرحلات: $totalRidesCount",
                                "Chauffeurs : ${allApps.size} • Actifs : $onlineCount • Passagers : $passengersCount • Courses : $totalRidesCount",
                                "Drivers: ${allApps.size} • Live: $onlineCount • Passengers: $passengersCount • Rides: $totalRidesCount"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Section switcher: Approval, Active Working Drivers, Registered Passengers, Rides Log, Updates
        item {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                lazyRowItems(AdminSection.entries) { option ->
                    val selected = section == option
                    val tabTag = when (option) {
                        AdminSection.DRIVERS -> "admin_tab_drivers"
                        AdminSection.ACTIVE_DRIVERS -> "admin_tab_active_drivers"
                        AdminSection.PASSENGERS -> "admin_tab_passengers"
                        AdminSection.RIDES -> "admin_tab_rides"
                        AdminSection.UPDATES -> "admin_tab_updates"
                    }
                    val tabIcon = when (option) {
                        AdminSection.DRIVERS -> Icons.Rounded.People
                        AdminSection.ACTIVE_DRIVERS -> Icons.Rounded.LocalTaxi
                        AdminSection.PASSENGERS -> Icons.Rounded.PersonSearch
                        AdminSection.RIDES -> Icons.Rounded.Route
                        AdminSection.UPDATES -> Icons.Rounded.Campaign
                    }
                    val tabLabel = when (option) {
                        AdminSection.DRIVERS -> tr("الاعتماد ($pendingCount)", "Validation ($pendingCount)", "Approval ($pendingCount)")
                        AdminSection.ACTIVE_DRIVERS -> tr("العاملون ($onlineCount)", "Actifs ($onlineCount)", "Active ($onlineCount)")
                        AdminSection.PASSENGERS -> tr("الراكبون ($passengersCount)", "Passagers ($passengersCount)", "Passengers ($passengersCount)")
                        AdminSection.RIDES -> tr("الرحلات ($totalRidesCount)", "Courses ($totalRidesCount)", "Rides ($totalRidesCount)")
                        AdminSection.UPDATES -> tr("التحديثات", "Mises à jour", "Updates")
                    }
                    val selectedBg = if (option == AdminSection.ACTIVE_DRIVERS) {
                        brand.emeraldOnline
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                    Surface(
                        onClick = { section = option },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) selectedBg else MaterialTheme.colorScheme.surface,
                        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag(tabTag)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Icon(
                                imageVector = tabIcon,
                                contentDescription = null,
                                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = tabLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        when (section) {
            AdminSection.UPDATES -> {
                item {
                    AdminUpdateCenter(
                        currentRelease = appRelease,
                        currentBroadcast = adminBroadcast,
                        isBusy = isBusy,
                        onPublishBroadcast = onPublishBroadcast,
                        onClearBroadcast = onClearBroadcast,
                        onPublishRelease = onPublishRelease,
                        onClearRelease = onClearRelease
                    )
                }
            }

            AdminSection.ACTIVE_DRIVERS -> {
                item {
                    AdminActiveDriversSummaryCard(
                        totalOnline = onlineCount,
                        petitCount = onlinePetitCount,
                        grandCount = onlineGrandCount,
                        gpsEnabledCount = onlineGpsCount
                    )
                }

                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { if (it.length <= 60) searchQuery = it },
                        label = {
                            Text(
                                tr(
                                    "بحث في السائقين العاملين (الاسم، المأذونية، المنطقة...)",
                                    "Rechercher un chauffeur en service...",
                                    "Search active drivers..."
                                )
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = tr("مسح البحث", "Effacer", "Clear")
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_active_driver_search_input")
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val classOptions: List<Pair<TaxiType?, String>> = listOf(
                            null to tr("كل الأصناف", "Toutes catégories", "All classes"),
                            TaxiType.PETIT to tr("طاكسي صغير", "Petit Taxi", "Petit Taxi"),
                            TaxiType.GRAND to tr("طاكسي كبير", "Grand Taxi", "Grand Taxi")
                        )
                        classOptions.forEach { (typeOpt, label) ->
                            FilterChip(
                                selected = taxiClassFilter == typeOpt,
                                onClick = { taxiClassFilter = typeOpt },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = brand.amberWarmContainer,
                                    selectedLabelColor = brand.amberWarm
                                )
                            )
                        }
                    }
                }

                when (onlineDriversState) {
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
                                text = onlineDriversState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }

                    is UiState.Success -> {
                        if (filteredOnlineDrivers.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (onlineDrivers.isEmpty()) {
                                            tr(
                                                "لا يوجد سائقون متصلون وعاملون في التطبيق حالياً.",
                                                "Aucun chauffeur n'est actuellement en service.",
                                                "No drivers are currently online and working."
                                            )
                                        } else {
                                            tr(
                                                "لا توجد نتائج مطابقة لبحثك ضمن السائقين العاملين.",
                                                "Aucun chauffeur actif ne correspond à votre recherche.",
                                                "No active drivers match your filter."
                                            )
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(20.dp)
                                    )
                                }
                            }
                        } else {
                            items(
                                items = filteredOnlineDrivers,
                                key = { it.driverId.ifBlank { it.id } }
                            ) { driver ->
                                val matchedApp = appsByDriverId[driver.driverId]
                                AdminActiveDriverCard(
                                    driver = driver,
                                    matchedApp = matchedApp,
                                    onInspectProfile = { app ->
                                        reviewingApp = app
                                        onLoadDriverDocs(app.driverId)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            AdminSection.PASSENGERS -> {
                item {
                    AdminPassengersSummaryCard(
                        totalPassengers = passengersCount,
                        withPhoneCount = passengersWithPhoneCount,
                        confirmedPhonesCount = passengersConfirmedPhoneCount
                    )
                }

                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { if (it.length <= 60) searchQuery = it },
                        label = {
                            Text(
                                tr(
                                    "بحث في الراكبين (الاسم، الهاتف، البريد أو المنطقة...)",
                                    "Rechercher un passager (nom, téléphone, email...)",
                                    "Search passengers (name, phone, email, zone...)"
                                )
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = tr("مسح البحث", "Effacer", "Clear")
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_passenger_search_input")
                    )
                }

                when (adminPassengersState) {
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
                                text = adminPassengersState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }

                    is UiState.Success -> {
                        if (filteredPassengers.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (allPassengers.isEmpty()) {
                                            tr(
                                                "لا يوجد مستخدمون مسجلون كراكبين حالياً.",
                                                "Aucun compte passager inscrit.",
                                                "No registered passenger accounts yet."
                                            )
                                        } else {
                                            tr(
                                                "لا توجد نتائج مطابقة لبحثك في قائمة الراكبين.",
                                                "Aucun passager ne correspond à votre recherche.",
                                                "No passengers match your search."
                                            )
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(20.dp)
                                    )
                                }
                            }
                        } else {
                            items(
                                items = filteredPassengers,
                                key = { it.userId }
                            ) { passengerItem ->
                                AdminPassengerCard(item = passengerItem)
                            }
                        }
                    }
                }
            }

            AdminSection.RIDES -> {
                item {
                    AdminRidesSummaryCard(
                        totalRides = totalRidesCount,
                        completedCount = completedRidesCount,
                        cancelledCount = cancelledRidesCount,
                        incompleteCount = openOrActiveRidesCount
                    )
                }

                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { if (it.length <= 60) searchQuery = it },
                        label = {
                            Text(
                                tr(
                                    "بحث في الرحلات (الراكب، السائق، الوجهة أو سبب الإلغاء...)",
                                    "Rechercher une course (passager, chauffeur, motif...)",
                                    "Search rides (passenger, driver, route, reason...)"
                                )
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = tr("مسح البحث", "Effacer", "Clear")
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_rides_search_input")
                    )
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AdminRideFilter.entries.forEach { option ->
                                val badge = when (option) {
                                    AdminRideFilter.ALL -> totalRidesCount
                                    AdminRideFilter.COMPLETED -> completedRidesCount
                                    AdminRideFilter.CANCELLED -> cancelledRidesCount
                                    AdminRideFilter.INCOMPLETE -> cancelledRidesCount + openOrActiveRidesCount
                                }
                                FilterChip(
                                    selected = rideFilter == option,
                                    onClick = { rideFilter = option },
                                    label = {
                                        Text("${option.labelAr} ($badge)", style = MaterialTheme.typography.labelSmall)
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val classOptions: List<Pair<TaxiType?, String>> = listOf(
                                null to tr("كل الأصناف", "Toutes catégories", "All classes"),
                                TaxiType.PETIT to tr("طاكسي صغير", "Petit Taxi", "Petit Taxi"),
                                TaxiType.GRAND to tr("طاكسي كبير", "Grand Taxi", "Grand Taxi")
                            )
                            classOptions.forEach { (typeOpt, label) ->
                                FilterChip(
                                    selected = taxiClassFilter == typeOpt,
                                    onClick = { taxiClassFilter = typeOpt },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = brand.amberWarmContainer,
                                        selectedLabelColor = brand.amberWarm
                                    )
                                )
                            }
                        }
                    }
                }

                when (adminAllRidesState) {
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
                                text = adminAllRidesState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }

                    is UiState.Success -> {
                        if (filteredRides.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (allRides.isEmpty()) {
                                            tr(
                                                "لا توجد رحلات مسجلة في التطبيق حتى الآن.",
                                                "Aucune course enregistrée pour le moment.",
                                                "No rides recorded yet."
                                            )
                                        } else {
                                            tr(
                                                "لا توجد رحلات مطابقة للتصفية الحالية.",
                                                "Aucune course ne correspond aux filtres sélectionnés.",
                                                "No rides match the selected filters."
                                            )
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(20.dp)
                                    )
                                }
                            }
                        } else {
                            items(
                                items = filteredRides,
                                key = { it.id }
                            ) { ride ->
                                AdminRideRecordCard(
                                    ride = ride,
                                    passengerPhone = passengerPhoneById[ride.passengerId]
                                )
                            }
                        }
                    }
                }
            }

            AdminSection.DRIVERS -> {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { if (it.length <= 60) searchQuery = it },
                        label = {
                            Text(
                                tr(
                                    "بحث بالاسم، رقم المأذونية، الهاتف أو المنطقة...",
                                    "Rechercher par nom, n° d'agrément, téléphone ou zone...",
                                    "Search by name, permit #, phone or zone..."
                                )
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = tr("مسح البحث", "Effacer", "Clear")
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_driver_search_input")
                    )
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AdminFilter.entries.forEach { option ->
                                FilterChip(
                                    selected = filter == option,
                                    onClick = { filter = option },
                                    label = {
                                        val text = if (option == AdminFilter.PENDING && pendingCount > 0) {
                                            "${option.labelAr} ($pendingCount)"
                                        } else option.labelAr
                                        Text(text, style = MaterialTheme.typography.labelSmall)
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val classOptions: List<Pair<TaxiType?, String>> = listOf(
                                null to tr("كل الأصناف", "Toutes catégories", "All classes"),
                                TaxiType.PETIT to tr("طاكسي صغير", "Petit Taxi", "Petit Taxi"),
                                TaxiType.GRAND to tr("طاكسي كبير", "Grand Taxi", "Grand Taxi")
                            )
                            classOptions.forEach { (typeOpt, label) ->
                                FilterChip(
                                    selected = taxiClassFilter == typeOpt,
                                    onClick = { taxiClassFilter = typeOpt },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = brand.amberWarmContainer,
                                        selectedLabelColor = brand.amberWarm
                                    )
                                )
                            }
                        }
                    }
                }

                when (applicationsState) {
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
                                text = applicationsState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }

                    is UiState.Success -> {
                        if (filteredApps.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "لا توجد طلبات سائقين في هذا التصنيف حالياً.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(20.dp)
                                    )
                                }
                            }
                        } else {
                            items(filteredApps, key = { it.id.ifBlank { it.driverId } }) { app ->
                                AdminApplicationCard(
                                    app = app,
                                    onInspect = {
                                        reviewingApp = app
                                        onLoadDriverDocs(app.driverId)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    reviewingApp?.let { app ->
        AdminReviewBottomSheet(
            app = app,
            docs = selectedDocs,
            isLoadingDocs = isLoadingDocs,
            isBusy = isBusy,
            onShowMessage = onShowMessage,
            onDismiss = {
                reviewingApp = null
                onClearDriverDocs()
            },
            onApprove = { note ->
                onReviewDriver(app.driverId, DriverApprovalStatus.APPROVED, note)
                reviewingApp = null
                onClearDriverDocs()
            },
            onReject = { note ->
                onReviewDriver(app.driverId, DriverApprovalStatus.REJECTED, note)
                reviewingApp = null
                onClearDriverDocs()
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminApplicationCard(
    app: DriverApplication,
    onInspect: () -> Unit
) {
    val brand = TaxiNadorThemeExtras.brandColors
    val status = DriverApprovalStatus.safeValueOf(app.status)
    val statusColor = when (status) {
        DriverApprovalStatus.APPROVED -> brand.emeraldOnline
        DriverApprovalStatus.REJECTED -> MaterialTheme.colorScheme.error
        DriverApprovalStatus.PENDING -> brand.amberWarm
    }

    Surface(
        onClick = onInspect,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_app_card_${app.driverId}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.displayName.ifBlank { "سائق طاكسي" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    val permitNo = app.taxiNumber.ifBlank { app.agrementNumber }
                    Text(
                        text = "رقم المأذونية: $permitNo • ${app.vehicleModel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                TaxiTypeBadge(TaxiType.safeValueOf(app.taxiType))
            }

            if (app.phone.isNotBlank() || app.email.isNotBlank() || (app.agrementNumber.isNotBlank() && app.agrementNumber != app.taxiNumber)) {
                Text(
                    text = listOfNotNull(
                        app.phone.takeIf { it.isNotBlank() },
                        app.email.takeIf { it.isNotBlank() },
                        app.agrementNumber.takeIf { it.isNotBlank() && it != app.taxiNumber }?.let { "مرجع: $it" }
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (app.trustLicenseExpiry.isNotBlank() || app.insuranceExpiry.isNotBlank()) {
                Text(
                    text = listOfNotNull(
                        app.trustLicenseExpiry.takeIf { it.isNotBlank() }?.let { "رخصة الثقة: $it" },
                        app.insuranceExpiry.takeIf { it.isNotBlank() }?.let { "التأمين: $it" }
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DocChip(tr("صورة الطاكسي (المأذونية)", "Photo taxi (agrément)", "Taxi photo (permit)"), app.hasTaxiPhoto)
                if (app.hasCinFront) DocChip(tr("تعريف (أمام)", "CIN (recto)", "ID (front)"), true)
                if (app.hasCinBack) DocChip(tr("تعريف (خلف)", "CIN (verso)", "ID (back)"), true)
                if (app.hasTrustLicense) DocChip(tr("رخصة الثقة (أمام)", "Confiance (recto)", "Trust (front)"), true)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = statusColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = status.labelAr,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "مراجعة الوثائق والقرار",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun DocChip(label: String, present: Boolean) {
    val brand = TaxiNadorThemeExtras.brandColors
    val fg = if (present) brand.emeraldOnline else MaterialTheme.colorScheme.error
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = fg.copy(alpha = 0.14f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = if (present) Icons.Rounded.CheckCircle else Icons.Rounded.Close,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(12.dp)
            )
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminReviewBottomSheet(
    app: DriverApplication,
    docs: Map<DriverDocType, String>?,
    isLoadingDocs: Boolean,
    isBusy: Boolean,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
    onApprove: (String) -> Unit,
    onReject: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val brand = TaxiNadorThemeExtras.brandColors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var adminNote by remember(app.driverId) { mutableStateOf(app.adminNote) }
    var isExporting by remember(app.driverId) { mutableStateOf(false) }

    LaunchedEffect(app.driverId) {
        adminNote = app.adminNote
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "ملف السائق: ${app.displayName}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold
            )
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val permitNo = app.taxiNumber.ifBlank { app.agrementNumber }
                    Text(
                        text = "رقم المأذونية: $permitNo",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${TaxiType.safeValueOf(app.taxiType).labelAr} • ${app.vehicleModel} • ${app.preferredZone}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (app.phone.isNotBlank()) Text("الهاتف: ${app.phone}", style = MaterialTheme.typography.bodySmall)
                    if (app.email.isNotBlank()) Text("البريد: ${app.email}", style = MaterialTheme.typography.bodySmall)
                    if (app.agrementNumber.isNotBlank() && app.agrementNumber != app.taxiNumber) {
                        Text("مرجع إضافي: ${app.agrementNumber}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (app.trustLicenseExpiry.isNotBlank()) Text("انتهاء رخصة الثقة: ${app.trustLicenseExpiry}", style = MaterialTheme.typography.bodySmall)
                    if (app.insuranceExpiry.isNotBlank()) Text("انتهاء التأمين: ${app.insuranceExpiry}", style = MaterialTheme.typography.bodySmall)
                }
            }

            val savedPdfPrefix = tr(
                "تم حفظ ملف السائق في التنزيلات:",
                "Dossier enregistré dans Téléchargements :",
                "Driver dossier saved to Downloads:"
            )
            val pdfSaveErrorText = tr("تعذر حفظ ملف PDF", "Impossible d'enregistrer le PDF", "Could not save PDF")
            val shareChooserTitle = tr("مشاركة ملف السائق", "Partager le dossier", "Share driver dossier")
            val pdfShareErrorText = tr("تعذر مشاركة ملف PDF", "Impossible de partager le PDF", "Could not share PDF")
            val savedImagePrefix = tr(
                "تم حفظ الصورة في التنزيلات:",
                "Image enregistrée :",
                "Image saved to Downloads:"
            )
            val imageSaveErrorText = tr("تعذر حفظ الصورة", "Impossible d'enregistrer l'image", "Could not save image")

            // Export / Save / Share entire driver dossier as PDF
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        scope.launch {
                            isExporting = true
                            DriverDossierExporter.saveDossierPdfToDownloads(context, app, docs)
                                .onSuccess { fileName ->
                                    onShowMessage("$savedPdfPrefix $fileName")
                                }
                                .onFailure { err ->
                                    onShowMessage(err.localizedMessage ?: pdfSaveErrorText)
                                }
                            isExporting = false
                        }
                    },
                    enabled = !isLoadingDocs && !isExporting,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_export_pdf_button")
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = tr("حفظ ملف PDF", "Enregistrer PDF", "Save PDF"),
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            isExporting = true
                            DriverDossierExporter.shareDossierPdf(context, app, docs)
                                .onSuccess { uri ->
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/pdf"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        putExtra(
                                            Intent.EXTRA_SUBJECT,
                                            "ملف السائق ${app.displayName} - ${app.taxiNumber}"
                                        )
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(shareIntent, shareChooserTitle)
                                    )
                                }
                                .onFailure { err ->
                                    onShowMessage(err.localizedMessage ?: pdfShareErrorText)
                                }
                            isExporting = false
                        }
                    },
                    enabled = !isLoadingDocs && !isExporting,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_share_pdf_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = tr("مشاركة PDF", "Partager PDF", "Share PDF"),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (isLoadingDocs) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else {
                val orderedDocTypes = listOf(
                    DriverDocType.TAXI_PHOTO,
                    DriverDocType.CIN_FRONT,
                    DriverDocType.CIN_BACK,
                    DriverDocType.TRUST_LICENSE
                )
                orderedDocTypes.forEach { docType ->
                    val base64 = docs?.get(docType)
                    val bitmap = remember(base64) { DriverDocImageHelper.decodeBase64ToImageBitmap(base64) }
                    if (docType != DriverDocType.TAXI_PHOTO && bitmap == null) {
                        return@forEach
                    }
                    val docLabel = tr(docType.labelAr, docType.labelFr, docType.labelEn)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = docLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            if (bitmap != null && !base64.isNullOrBlank()) {
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            DriverDossierExporter.saveDocImageToDownloads(
                                                context = context,
                                                app = app,
                                                docType = docType,
                                                base64 = base64
                                            ).onSuccess { fileName ->
                                                onShowMessage("$savedImagePrefix $fileName")
                                            }.onFailure { err ->
                                                onShowMessage(err.localizedMessage ?: imageSaveErrorText)
                                            }
                                        }
                                    },
                                    enabled = !isExporting,
                                    modifier = Modifier.testTag("admin_save_doc_${docType.key}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = tr("حفظ $docLabel", "Enregistrer $docLabel", "Save $docLabel"),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = docLabel,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.Black)
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "لم تُرفق صورة سيارة الأجرة.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = adminNote,
                onValueChange = { if (it.length <= 250) adminNote = it },
                label = { Text("ملاحظة للسائق (اختياري / سبب الرفض)") },
                placeholder = { Text("مثال: يرجى إعادة تصوير سيارة الأجرة لإظهار رقم المأذونية بوضوح") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
                maxLines = 3
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onApprove(adminNote) },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = brand.emeraldOnline,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(52.dp)
                        .testTag("admin_approve_button")
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("موافقة وتفعيل", fontWeight = FontWeight.ExtraBold)
                }
                OutlinedButton(
                    onClick = { onReject(adminNote) },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("admin_reject_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("رفض", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
