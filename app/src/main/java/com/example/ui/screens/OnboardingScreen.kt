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
import androidx.compose.material.icons.rounded.Lock
import com.example.R
import com.example.data.DriverDocType
import com.example.data.MoroccanPhoneHelper
import com.example.data.NadorLocations
import com.example.data.TaxiType
import com.example.data.UserRole
import com.example.i18n.tr
import com.example.ui.components.DriverDocCaptureCard
import com.example.ui.components.PrivacyPolicyTextButton
import com.example.ui.theme.TaxiNadorThemeExtras

@Composable
fun OnboardingScreen(
    initialDisplayName: String,
    email: String,
    isEmailVerified: Boolean,
    initialPhoneNumber: String = "",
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
        cinFrontBase64: String?,
        cinBackBase64: String?,
        trustLicenseBase64: String?,
        taxiPhotoBase64: String?,
        agrementNumber: String,
        trustLicenseExpiry: String,
        insuranceExpiry: String
    ) -> Unit,
    onSignOut: () -> Unit
) {
    val brand = TaxiNadorThemeExtras.brandColors

    var displayName by remember(initialDisplayName) { mutableStateOf(initialDisplayName) }
    var phone by remember(initialPhoneNumber) { mutableStateOf(initialPhoneNumber) }
    var role by remember { mutableStateOf(UserRole.PASSENGER) }
    var selectedTaxiType by remember { mutableStateOf<TaxiType?>(null) }
    var taxiNumber by remember { mutableStateOf("") }
    var vehicleModel by remember { mutableStateOf("Dacia Logan") }
    var preferredZone by remember { mutableStateOf(NadorLocations.operatingZones.first()) }
    var zoneMenuExpanded by remember { mutableStateOf(false) }

    var cinFrontBase64 by remember { mutableStateOf<String?>(null) }
    var cinBackBase64 by remember { mutableStateOf<String?>(null) }
    var trustLicenseBase64 by remember { mutableStateOf<String?>(null) }
    var taxiPhotoBase64 by remember { mutableStateOf<String?>(null) }
    var trustLicenseExpiry by remember { mutableStateOf("") }
    var localDocError by remember { mutableStateOf<String?>(null) }

    val driverDocsComplete = role != UserRole.DRIVER || (
        selectedTaxiType != null && (
            isAdminAccount || (
                taxiNumber.trim().isNotEmpty() &&
                    !cinFrontBase64.isNullOrBlank() &&
                    !cinBackBase64.isNullOrBlank() &&
                    !trustLicenseBase64.isNullOrBlank() &&
                    !taxiPhotoBase64.isNullOrBlank()
                )
            )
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
                            text = if (isEmailVerified) tr(
                                "تم التحقق من بريدك الإلكتروني بنجاح",
                                "Adresse e-mail vérifiée avec succès",
                                "Email address verified successfully"
                            ) else tr(
                                "تم تسجيل الدخول بنجاح",
                                "Connexion réussie",
                                "Signed in successfully"
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        val identitySubtitle = email
                        if (identitySubtitle.isNotBlank()) {
                            Text(
                                text = identitySubtitle,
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
                        label = {
                            Text(
                                tr(
                                    "رقم الهاتف المغربي (06/07 - اختياري)",
                                    "Téléphone marocain (06/07 - optionnel)",
                                    "Moroccan phone (06/07 - optional)"
                                )
                            )
                        },
                        isError = phone.isNotBlank() && !MoroccanPhoneHelper.isValid(phone),
                        leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_phone_input")
                    )

                    AnimatedVisibility(visible = role == UserRole.DRIVER) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = tr(
                                    "اختر صنف سيارة الأجرة (إلزامي) *",
                                    "Choisissez la catégorie de taxi (obligatoire) *",
                                    "Choose your taxi class (required) *"
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TaxiCategoryCard(
                                    label = tr("طاكسي صغير", "Petit Taxi", "Petit Taxi"),
                                    imageRes = R.drawable.img_petit_taxi_side_1798732350291,
                                    selected = selectedTaxiType == TaxiType.PETIT,
                                    onClick = { selectedTaxiType = TaxiType.PETIT },
                                    testTag = "onboarding_taxi_petit",
                                    modifier = Modifier.weight(1f)
                                )
                                TaxiCategoryCard(
                                    label = tr("طاكسي كبير", "Grand Taxi", "Grand Taxi"),
                                    imageRes = R.drawable.img_grand_taxi_side_1798732355264,
                                    selected = selectedTaxiType == TaxiType.GRAND,
                                    onClick = { selectedTaxiType = TaxiType.GRAND },
                                    testTag = "onboarding_taxi_grand",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = brand.amberWarmContainer,
                                border = BorderStroke(1.dp, brand.amberWarm.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = brand.amberWarm,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = tr(
                                            "مهم: لا يمكن تغيير صنف سيارة الأجرة بعد التسجيل، وستظهر لك فقط رحلات الصنف الذي تختاره.",
                                            "Important : impossible de changer de catégorie après l'inscription. Vous ne verrez que les courses de votre catégorie.",
                                            "Important: your taxi class cannot be changed after registration, and you will only see rides for your class."
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = brand.amberWarm
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = taxiNumber,
                                    onValueChange = { if (it.length <= 20) taxiNumber = it },
                                    label = { Text(tr("رقم المأذونية *", "N° d'agrément *", "Permit No. *")) },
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
                                    text = tr(
                                        "الوثائق المطلوبة لتوثيق السائق *",
                                        "Documents obligatoires pour validation *",
                                        "Required driver verification documents *"
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = tr(
                                        "لن يتم تفعيل حساب السائق تلقائياً. يرجى إرفاق البطاقة الوطنية (الأمام والخلف)، رخصة الثقة، وصورة سيارة الأجرة التي تُظهر رقم المأذونية لتراجعها الإدارة.",
                                        "Le compte chauffeur est vérifié par l'admin. Ajoutez la CIN (recto/verso), le permis de confiance et une photo claire du taxi montrant l'agrément.",
                                        "Driver accounts are verified by admin. Attach National ID (front & back), Trust License, and a clear photo of your taxi showing the permit number."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                DriverDocCaptureCard(
                                    docType = DriverDocType.CIN_FRONT,
                                    imageBase64 = cinFrontBase64,
                                    onImageCaptured = {
                                        cinFrontBase64 = it
                                        localDocError = null
                                    },
                                    onError = { localDocError = it }
                                )
                                DriverDocCaptureCard(
                                    docType = DriverDocType.CIN_BACK,
                                    imageBase64 = cinBackBase64,
                                    onImageCaptured = {
                                        cinBackBase64 = it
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
                                OutlinedTextField(
                                    value = trustLicenseExpiry,
                                    onValueChange = { if (it.length <= 20) trustLicenseExpiry = it },
                                    label = { Text(tr("تاريخ انتهاء رخصة الثقة (اختياري)", "Expiration permis de confiance", "Trust license expiry (optional)")) },
                                    placeholder = { Text("مثال: 2028/12/31") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                DriverDocCaptureCard(
                                    docType = DriverDocType.TAXI_PHOTO,
                                    imageBase64 = taxiPhotoBase64,
                                    onImageCaptured = {
                                        taxiPhotoBase64 = it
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
                        selectedTaxiType ?: TaxiType.PETIT,
                        taxiNumber,
                        vehicleModel,
                        preferredZone,
                        cinFrontBase64,
                        cinBackBase64,
                        trustLicenseBase64,
                        taxiPhotoBase64,
                        taxiNumber,
                        trustLicenseExpiry,
                        ""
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
                Text(
                    text = tr("تسجيل الخروج / تغيير الحساب", "Se déconnecter / changer de compte", "Sign out / switch account"),
                    color = MaterialTheme.colorScheme.error
                )
            }

            PrivacyPolicyTextButton(
                testTag = "onboarding_privacy_policy_button",
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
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
