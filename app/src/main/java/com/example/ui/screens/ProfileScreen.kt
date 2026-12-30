package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppReleaseConfig
import com.example.data.NadorLocations
import com.example.data.PrivateUserInfo
import com.example.data.TaxiType
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.i18n.LocalAppLanguage
import com.example.i18n.localizedLabel
import com.example.i18n.tr
import com.example.ui.components.AppUpdateStatusCard
import com.example.ui.components.LanguageSettingsCard
import com.example.ui.components.SoundSettingsCard
import com.example.ui.theme.TaxiNadorThemeExtras

@Composable
fun ProfileScreen(
    profile: UserProfile?,
    privateInfo: PrivateUserInfo?,
    emailFallback: String,
    isEmailVerified: Boolean = false,
    driverApprovalStatus: com.example.data.DriverApprovalStatus? = null,
    appRelease: AppReleaseConfig? = null,
    hasActiveBroadcast: Boolean = false,
    onCheckUpdate: () -> Unit = {},
    onOpenBroadcast: () -> Unit = {},
    isBusy: Boolean,
    onSaveProfile: (
        displayName: String,
        role: UserRole,
        taxiType: TaxiType,
        taxiNumber: String,
        licenseNumber: String,
        vehicleModel: String,
        preferredZone: String,
        phone: String,
        online: Boolean
    ) -> Unit,
    onSignOut: () -> Unit
) {
    val brand = TaxiNadorThemeExtras.brandColors

    var displayName by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(UserRole.DRIVER) }
    var taxiType by remember { mutableStateOf(TaxiType.PETIT) }
    var taxiNumber by remember { mutableStateOf("") }
    var licenseNumber by remember { mutableStateOf("") }
    var vehicleModel by remember { mutableStateOf("") }
    var preferredZone by remember { mutableStateOf(NadorLocations.operatingZones.first()) }
    var phone by remember { mutableStateOf("") }
    var zoneMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(profile) {
        if (profile != null) {
            displayName = profile.displayName
            role = UserRole.safeValueOf(profile.role)
            taxiType = TaxiType.safeValueOf(profile.taxiType)
            taxiNumber = profile.taxiNumber
            licenseNumber = profile.licenseNumber
            vehicleModel = profile.vehicleModel
            preferredZone = profile.preferredZone.ifBlank { NadorLocations.operatingZones.first() }
        }
    }
    LaunchedEffect(privateInfo) {
        if (privateInfo != null) {
            phone = privateInfo.phone
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Banner Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF8C111E), Color(0xFF141418))
                        )
                    )
                    .padding(20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_driver_avatar),
                        contentDescription = stringResource(R.string.cd_driver_avatar),
                        modifier = Modifier
                            .size(70.dp)
                            .clip(CircleShape)
                            .border(2.5.dp, Color.White, CircleShape),
                        contentScale = ContentScale.Crop
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        val lang = LocalAppLanguage.current
                        Text(
                            text = displayName.ifBlank { tr("سائق طاكسي الناظور", "Chauffeur Taxi Nador", "Taxi Nador Driver") },
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${role.localizedLabel(lang)} • ${taxiType.localizedLabel(lang)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFFFFD1D6)
                        )
                        if (emailFallback.isNotBlank()) {
                            Text(
                                text = emailFallback,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFDADAE0)
                            )
                        }
                        Text(
                            text = if (isEmailVerified) {
                                tr("✓ حساب Google موثّق", "✓ Compte Google vérifié", "✓ Verified Google account")
                            } else {
                                tr("مسجّل بحساب Google", "Connecté avec Google", "Signed in with Google")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = brand.emeraldOnline,
                            fontWeight = FontWeight.Bold
                        )
                        if (role == UserRole.DRIVER && driverApprovalStatus != null) {
                            Text(
                                text = tr(
                                    "حالة اعتماد السائق: ${driverApprovalStatus.localizedLabel(lang)}",
                                    "Statut chauffeur : ${driverApprovalStatus.localizedLabel(lang)}",
                                    "Driver status: ${driverApprovalStatus.localizedLabel(lang)}"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = when (driverApprovalStatus) {
                                    com.example.data.DriverApprovalStatus.APPROVED -> brand.emeraldOnline
                                    com.example.data.DriverApprovalStatus.PENDING -> brand.amberWarm
                                    com.example.data.DriverApprovalStatus.REJECTED -> Color(0xFFFFB4AB)
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Language Switcher Card (Arabic / French / English)
        item {
            LanguageSettingsCard()
        }

        // Role Switcher
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        tr("نوع الحساب النشط", "Type de compte actif", "Active account mode"),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        UserRole.entries.forEach { option ->
                            val selected = role == option
                            Surface(
                                onClick = { role = option },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) brand.limeVolt else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (option == UserRole.DRIVER) Icons.Rounded.LocalTaxi else Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = if (selected) brand.onLimeVolt else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (option == UserRole.DRIVER) {
                                            tr("وضع السائق", "Mode Chauffeur", "Driver mode")
                                        } else {
                                            tr("وضع الراكب", "Mode Passager", "Passenger mode")
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) brand.onLimeVolt else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sound Alerts & Customization (Available for both Drivers & Passengers)
        item {
            SoundSettingsCard()
        }

        // App Version & Live Updates Status
        item {
            AppUpdateStatusCard(
                appRelease = appRelease,
                hasActiveBroadcast = hasActiveBroadcast,
                onCheckUpdate = onCheckUpdate,
                onOpenBroadcast = onOpenBroadcast
            )
        }

        // Driver & Vehicle Info Form
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        tr("معلومات السائق والمركبة", "Informations chauffeur et véhicule", "Driver & vehicle info"),
                        style = MaterialTheme.typography.titleMedium
                    )

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { if (it.length <= 60) displayName = it },
                        label = { Text(tr("الاسم الكامل", "Nom complet", "Full name")) },
                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { if (it.length <= 24) phone = it },
                        label = {
                            Text(
                                tr(
                                    "رقم الهاتف (محفوظ بسرية تامة)",
                                    "Téléphone (strictement privé)",
                                    "Phone number (strictly private)"
                                )
                            )
                        },
                        leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        TaxiType.entries.forEach { type ->
                            val selected = taxiType == type
                            Surface(
                                onClick = { taxiType = type },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) {
                                    if (type == TaxiType.PETIT) brand.petitRedContainer else brand.grandTealContainer
                                } else MaterialTheme.colorScheme.surfaceVariant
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

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = taxiNumber,
                            onValueChange = { if (it.length <= 20) taxiNumber = it },
                            label = { Text("رقم الطاكسي") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        OutlinedTextField(
                            value = licenseNumber,
                            onValueChange = { if (it.length <= 30) licenseNumber = it },
                            label = { Text("رقم المأذونية") },
                            leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.weight(1.3f),
                            shape = RoundedCornerShape(14.dp)
                        )
                    }

                    OutlinedTextField(
                        value = vehicleModel,
                        onValueChange = { if (it.length <= 50) vehicleModel = it },
                        label = { Text("نوع وطراز السيارة") },
                        placeholder = { Text("مثال: Dacia Logan / Mercedes 240") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )

                    Box(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            onClick = { zoneMenuExpanded = true },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "منطقة العمل المفضلة بالناظور",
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

                    Button(
                        onClick = {
                            onSaveProfile(
                                displayName,
                                role,
                                taxiType,
                                taxiNumber,
                                licenseNumber,
                                vehicleModel,
                                preferredZone,
                                phone,
                                profile?.online ?: true
                            )
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_profile_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr("حفظ التغييرات", "Enregistrer", "Save changes"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Sign Out Button
        item {
            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = tr("تسجيل الخروج", "Se déconnecter", "Sign out"),
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
