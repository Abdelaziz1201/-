package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DriverDocType
import com.example.data.NadorLocations
import com.example.data.TaxiType
import com.example.data.UserRole
import com.example.ui.components.DriverDocCaptureCard
import com.example.ui.theme.TaxiNadorThemeExtras

@Composable
fun OnboardingScreen(
    initialDisplayName: String,
    email: String,
    isEmailVerified: Boolean,
    isAdminAccount: Boolean = false,
    isBusy: Boolean,
    errorMessage: String?,
    onConfirm: (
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
    ) -> Unit,
    onSignOut: () -> Unit
) {
    val brand = TaxiNadorThemeExtras.brandColors

    var displayName by remember(initialDisplayName) { mutableStateOf(initialDisplayName) }
    var phone by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(UserRole.PASSENGER) }
    var taxiType by remember { mutableStateOf(TaxiType.PETIT) }
    var taxiNumber by remember { mutableStateOf("") }
    var vehicleModel by remember { mutableStateOf("Dacia Logan") }
    var preferredZone by remember { mutableStateOf(NadorLocations.operatingZones.first()) }
    var zoneMenuExpanded by remember { mutableStateOf(false) }

    var cinBase64 by remember { mutableStateOf<String?>(null) }
    var proCardBase64 by remember { mutableStateOf<String?>(null) }
    var trustLicenseBase64 by remember { mutableStateOf<String?>(null) }
    var localDocError by remember { mutableStateOf<String?>(null) }

    val driverDocsComplete = role != UserRole.DRIVER || isAdminAccount || (
        taxiNumber.trim().isNotEmpty() &&
            !cinBase64.isNullOrBlank() &&
            !proCardBase64.isNullOrBlank() &&
            !trustLicenseBase64.isNullOrBlank()
        )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF4A0A12), MaterialTheme.colorScheme.background),
                    endY = 760f
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .verticalScroll(rememberScrollState())
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Verified Google identity banner
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, brand.limeVolt.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isEmailVerified) "تم التحقق من حساب Google بنجاح" else "تم تسجيل الدخول بحساب Google",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (email.isNotBlank()) {
                            Text(
                                text = email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = brand.emeraldOnline,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "أكمل تأكيد حسابك للدخول",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "اختر دورك الآن حتى يظهر حسابك مباشرة للسائقين أو الركاب في الناظور.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Role Choice Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RoleSelectionCard(
                    title = "راكب",
                    subtitle = "أطلب طاكسي",
                    icon = Icons.Rounded.Person,
                    selected = role == UserRole.PASSENGER,
                    onClick = { role = UserRole.PASSENGER },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("onboarding_role_passenger")
                )
                RoleSelectionCard(
                    title = "سائق طاكسي",
                    subtitle = "أستقبل الطلبات",
                    icon = Icons.Rounded.LocalTaxi,
                    selected = role == UserRole.DRIVER,
                    onClick = { role = UserRole.DRIVER },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("onboarding_role_driver")
                )
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { if (it.length <= 60) displayName = it },
                        label = { Text("الاسم الظاهر في الرحلات") },
                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_name_input")
                    )

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { if (it.length <= 24) phone = it },
                        label = { Text("رقم الهاتف (خاص ومحمي - اختياري)") },
                        leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    AnimatedVisibility(visible = role == UserRole.DRIVER) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = taxiNumber,
                                    onValueChange = { if (it.length <= 20) taxiNumber = it },
                                    label = { Text("رقم الطاكسي *") },
                                    placeholder = { Text("50 / 124") },
                                    isError = role == UserRole.DRIVER && !isAdminAccount && taxiNumber.trim().isEmpty(),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("onboarding_taxi_number_input")
                                )
                                OutlinedTextField(
                                    value = vehicleModel,
                                    onValueChange = { if (it.length <= 50) vehicleModel = it },
                                    label = { Text("السيارة") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1.2f)
                                )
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
                                            text = "منطقة تواجدك بالناظور",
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
                            if (!isAdminAccount) {
                                Text(
                                    text = "وثائق السائق المطلوبة لموافقة الإدارة",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "لن يتم تفعيل حساب السائق تلقائياً. يرجى تصوير البطاقة الوطنية وبطاقة السائق المهني ورخصة الثقة مع ذكر رقم سيارة الأجرة.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                DriverDocCaptureCard(
                                    docType = DriverDocType.CIN,
                                    imageBase64 = cinBase64,
                                    onImageCaptured = {
                                        cinBase64 = it
                                        localDocError = null
                                    },
                                    onError = { localDocError = it }
                                )
                                DriverDocCaptureCard(
                                    docType = DriverDocType.PRO_CARD,
                                    imageBase64 = proCardBase64,
                                    onImageCaptured = {
                                        proCardBase64 = it
                                        localDocError = null
                                    },
                                    onError = { localDocError = it }
                                )
                                DriverDocCaptureCard(
                                    docType = DriverDocType.TRUST_LICENSE,
                                    imageBase64 = trustLicenseBase64,
                                    onImageCaptured = {
                                        trustLicenseBase64 = it
                                        localDocError = null
                                    },
                                    onError = { localDocError = it }
                                )
                            }
                        }
                    }
                }
            }

            val shownError = localDocError ?: errorMessage
            if (shownError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = shownError,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            Button(
                onClick = {
                    onConfirm(
                        displayName,
                        phone,
                        role,
                        taxiType,
                        taxiNumber,
                        vehicleModel,
                        preferredZone,
                        cinBase64,
                        proCardBase64,
                        trustLicenseBase64
                    )
                },
                enabled = !isBusy && driverDocsComplete,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = brand.limeVolt,
                    contentColor = brand.onLimeVolt
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("confirm_onboarding_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = brand.onLimeVolt
                    )
                } else {
                    Text(
                        text = when {
                            role == UserRole.PASSENGER -> "تأكيد والدخول كراكب"
                            isAdminAccount -> "تأكيد والدخول (حساب الإدارة)"
                            else -> "إرسال طلب السائق لمراجعة الإدارة"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            OutlinedButton(
                onClick = onSignOut,
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("تغيير حساب Google", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun RoleSelectionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val brand = TaxiNadorThemeExtras.brandColors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) brand.limeVolt else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) brand.limeVolt else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
