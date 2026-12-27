package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DriverApplication
import com.example.data.DriverApprovalStatus
import com.example.data.DriverDocType
import com.example.data.NadorLocations
import com.example.data.TaxiType
import com.example.data.UserProfile
import com.example.ui.components.DriverDocCaptureCard
import com.example.ui.theme.TaxiNadorThemeExtras

@Composable
fun DriverVerificationScreen(
    profile: UserProfile?,
    application: DriverApplication?,
    phoneFallback: String,
    isBusy: Boolean,
    onSubmitApplication: (
        displayName: String,
        phone: String,
        taxiType: TaxiType,
        taxiNumber: String,
        vehicleModel: String,
        preferredZone: String,
        cinBase64: String?,
        proCardBase64: String?,
        trustLicenseBase64: String?
    ) -> Unit,
    onSwitchToPassenger: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val brand = TaxiNadorThemeExtras.brandColors
    val status = application?.let { DriverApprovalStatus.safeValueOf(it.status) }

    var displayName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var taxiType by remember { mutableStateOf(TaxiType.PETIT) }
    var taxiNumber by remember { mutableStateOf("") }
    var vehicleModel by remember { mutableStateOf("Dacia Logan") }
    var preferredZone by remember { mutableStateOf(NadorLocations.operatingZones.first()) }
    var zoneMenuExpanded by remember { mutableStateOf(false) }

    var cinBase64 by remember { mutableStateOf<String?>(null) }
    var proCardBase64 by remember { mutableStateOf<String?>(null) }
    var trustLicenseBase64 by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(profile, application, phoneFallback) {
        displayName = application?.displayName?.ifBlank { profile?.displayName.orEmpty() }
            ?: profile?.displayName.orEmpty()
        phone = application?.phone?.ifBlank { phoneFallback } ?: phoneFallback
        taxiType = TaxiType.safeValueOf(application?.taxiType ?: profile?.taxiType)
        taxiNumber = application?.taxiNumber?.ifBlank { profile?.taxiNumber.orEmpty() }
            ?: profile?.taxiNumber.orEmpty()
        vehicleModel = application?.vehicleModel?.ifBlank { profile?.vehicleModel.orEmpty() }
            ?: profile?.vehicleModel.orEmpty().ifBlank { "Dacia Logan" }
        preferredZone = application?.preferredZone?.ifBlank { profile?.preferredZone.orEmpty() }
            ?: profile?.preferredZone.orEmpty().ifBlank { NadorLocations.operatingZones.first() }
    }

    val hasAllCin = !cinBase64.isNullOrBlank() || (application?.hasCin == true)
    val hasAllPro = !proCardBase64.isNullOrBlank() || (application?.hasProCard == true)
    val hasAllTrust = !trustLicenseBase64.isNullOrBlank() || (application?.hasTrustLicense == true)
    val canSubmit = !isBusy && taxiNumber.trim().isNotEmpty() && hasAllCin && hasAllPro && hasAllTrust

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            StatusHeaderBanner(
                status = status,
                adminNote = application?.adminNote.orEmpty(),
                taxiNumber = application?.taxiNumber.orEmpty()
            )
        }

        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "بيانات سيارة الأجرة والوثائق المطلوبة",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "لا يتم قبول السائقين تلقائياً. يرجى إدخال رقم سيارة الأجرة وإرفاق صور واضحة للوثائق الثلاث ليراجعها مسؤول التطبيق.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { if (it.length <= 60) displayName = it },
                        label = { Text("الاسم الكامل") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = taxiNumber,
                        onValueChange = { if (it.length <= 20) taxiNumber = it },
                        label = { Text("رقم سيارة الأجرة (إلزامي) *") },
                        placeholder = { Text("مثال: 50 / 124") },
                        singleLine = true,
                        isError = taxiNumber.trim().isEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verification_taxi_number_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = vehicleModel,
                            onValueChange = { if (it.length <= 50) vehicleModel = it },
                            label = { Text("نوع السيارة") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { if (it.length <= 24) phone = it },
                            label = { Text("رقم الهاتف") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TaxiType.entries.forEach { type ->
                            val selected = taxiType == type
                            Surface(
                                onClick = { taxiType = type },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) {
                                    if (type == TaxiType.PETIT) brand.petitRedContainer else brand.grandTealContainer
                                } else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (type == TaxiType.PETIT) Icons.Rounded.LocalTaxi else Icons.Rounded.DirectionsCar,
                                        contentDescription = null,
                                        tint = if (selected) {
                                            if (type == TaxiType.PETIT) brand.petitRed else brand.grandTeal
                                        } else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(type.labelAr, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }

                    Box(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            onClick = { zoneMenuExpanded = true },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "منطقة العمل بالناظور",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(preferredZone, style = MaterialTheme.typography.titleSmall)
                            }
                        }
                        DropdownMenu(
                            expanded = zoneMenuExpanded,
                            onDismissRequest = { zoneMenuExpanded = false }
                        ) {
                            NadorLocations.operatingZones.forEach { zone ->
                                DropdownMenuItem(
                                    text = { Text(zone) },
                                    onClick = {
                                        preferredZone = zone
                                        zoneMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    DriverDocCaptureCard(
                        docType = DriverDocType.CIN,
                        imageBase64 = cinBase64,
                        alreadyUploadedOnServer = application?.hasCin == true,
                        onImageCaptured = { cinBase64 = it },
                        onError = onShowMessage
                    )
                    DriverDocCaptureCard(
                        docType = DriverDocType.PRO_CARD,
                        imageBase64 = proCardBase64,
                        alreadyUploadedOnServer = application?.hasProCard == true,
                        onImageCaptured = { proCardBase64 = it },
                        onError = onShowMessage
                    )
                    DriverDocCaptureCard(
                        docType = DriverDocType.TRUST_LICENSE,
                        imageBase64 = trustLicenseBase64,
                        alreadyUploadedOnServer = application?.hasTrustLicense == true,
                        onImageCaptured = { trustLicenseBase64 = it },
                        onError = onShowMessage
                    )

                    if (!canSubmit && !isBusy) {
                        Text(
                            text = "لإرسال الطلب: أدخل رقم سيارة الأجرة وأرفق صور الوثائق الثلاث (البطاقة الوطنية، بطاقة السائق المهني، ورخصة الثقة).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Button(
                        onClick = {
                            onSubmitApplication(
                                displayName,
                                phone,
                                taxiType,
                                taxiNumber,
                                vehicleModel,
                                preferredZone,
                                cinBase64,
                                proCardBase64,
                                trustLicenseBase64
                            )
                        },
                        enabled = canSubmit,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = brand.limeVolt,
                            contentColor = brand.onLimeVolt
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("submit_driver_verification_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp,
                                color = brand.onLimeVolt
                            )
                        } else {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (application == null) "إرسال الطلب لمراجعة الإدارة" else "تحديث وإعادة الإرسال للمراجعة",
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onSwitchToPassenger,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("التبديل إلى وضع الراكب مؤقتاً")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusHeaderBanner(
    status: DriverApprovalStatus?,
    adminNote: String,
    taxiNumber: String
) {
    val brand = TaxiNadorThemeExtras.brandColors
    val (bg, fg, icon, title, subtitle) = when (status) {
        DriverApprovalStatus.APPROVED -> StatusStyle(
            bg = brand.emeraldOnline.copy(alpha = 0.16f),
            fg = brand.emeraldOnline,
            icon = Icons.Rounded.CheckCircle,
            title = "حسابك كسائق معتمد ونشط",
            subtitle = "تمت الموافقة على وثائقك ورقم الطاكسي ($taxiNumber)."
        )
        DriverApprovalStatus.REJECTED -> StatusStyle(
            bg = MaterialTheme.colorScheme.errorContainer,
            fg = MaterialTheme.colorScheme.error,
            icon = Icons.Rounded.Block,
            title = "تم رفض الطلب — يرجى تصحيح الوثائق",
            subtitle = if (adminNote.isNotBlank()) "ملاحظة الإدارة: $adminNote"
            else "يرجى التأكد من وضوح صور الوثائق وصحة رقم سيارة الأجرة ثم إعادة الإرسال."
        )
        DriverApprovalStatus.PENDING -> StatusStyle(
            bg = brand.amberWarmContainer,
            fg = brand.amberWarm,
            icon = Icons.Rounded.HourglassTop,
            title = "طلبك قيد مراجعة مسؤول التطبيق",
            subtitle = "سيتم تفعيل حسابك للظهور للركاب واستقبال الطلبات فور موافقة الإدارة. رقم الطاكسي المسجّل: $taxiNumber"
        )
        null -> StatusStyle(
            bg = MaterialTheme.colorScheme.primaryContainer,
            fg = MaterialTheme.colorScheme.primary,
            icon = Icons.Rounded.UploadFile,
            title = "توثيق حساب السائق مطلوب",
            subtitle = "ارفع صور البطاقة الوطنية وبطاقة السائق المهني ورخصة الثقة مع رقم سيارة الأجرة لإرسال طلب الموافقة."
        )
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(28.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = fg
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

private data class StatusStyle(
    val bg: Color,
    val fg: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val subtitle: String
)
