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
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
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
import androidx.compose.ui.unit.dp
import com.example.data.AdminBroadcast
import com.example.data.AppReleaseConfig
import com.example.data.BroadcastAudience
import com.example.data.BroadcastType
import com.example.data.DriverApplication
import com.example.data.DriverApprovalStatus
import com.example.data.DriverDocType
import com.example.data.TaxiType
import com.example.data.UiState
import com.example.i18n.tr
import com.example.media.DriverDocImageHelper
import com.example.media.DriverDossierExporter
import com.example.ui.components.AdminUpdateCenter
import com.example.ui.components.TaxiTypeBadge
import com.example.ui.theme.TaxiNadorThemeExtras
import kotlinx.coroutines.launch

private enum class AdminSection(val labelAr: String) {
    DRIVERS("اعتماد السائقين"),
    UPDATES("إرسال التحديثات")
}

private enum class AdminFilter(val labelAr: String) {
    PENDING("بانتظار الموافقة"),
    APPROVED("مقبولون"),
    REJECTED("مرفوضون"),
    ALL("الكل")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminApprovalScreen(
    applicationsState: UiState<List<DriverApplication>>,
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
    var taxiClassFilter by remember { mutableStateOf<TaxiType?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var reviewingApp by remember { mutableStateOf<DriverApplication?>(null) }

    val allApps = (applicationsState as? UiState.Success)?.data.orEmpty()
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
                                "الأرشيف: ${allApps.size} ملف ($approvedCount مقبول • $pendingCount بالانتظار)",
                                "Archives : ${allApps.size} dossiers ($approvedCount validés • $pendingCount en attente)",
                                "Archive: ${allApps.size} files ($approvedCount approved • $pendingCount pending)"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Section switcher: Drivers vs App Updates & Broadcasts
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminSection.entries.forEach { option ->
                    val selected = section == option
                    Surface(
                        onClick = { section = option },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag(
                                if (option == AdminSection.DRIVERS) "admin_tab_drivers" else "admin_tab_updates"
                            )
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        ) {
                            Icon(
                                imageVector = if (option == AdminSection.DRIVERS) Icons.Rounded.People else Icons.Rounded.Campaign,
                                contentDescription = null,
                                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (option == AdminSection.DRIVERS) {
                                    tr("اعتماد السائقين", "Chauffeurs", "Drivers")
                                } else {
                                    tr("إرسال التحديثات", "Mises à jour", "Send updates")
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        if (section == AdminSection.UPDATES) {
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
        } else {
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
