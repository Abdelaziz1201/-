package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.LocalPolice
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.ShareLocation
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.AppReleaseConfig
import com.example.data.DriverApprovalStatus
import com.example.data.MoroccanPhoneHelper
import com.example.data.NadorLocations
import com.example.data.PrivateUserInfo
import com.example.data.RideRequest
import com.example.data.RideStatus
import com.example.data.TaxiType
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.i18n.LocalAppLanguage
import com.example.i18n.localizedLabel
import com.example.i18n.tr
import com.example.location.GeoPoint
import com.example.media.DriverDocImageHelper
import com.example.ui.components.AppUpdateStatusCard
import com.example.ui.components.LanguageSettingsCard
import com.example.ui.components.RouteTimeline
import com.example.ui.components.SoundSettingsCard
import com.example.ui.components.TaxiTypeBadge
import com.example.ui.components.ThemeSelectorCard
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.TaxiNadorThemeExtras
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
internal fun ProfileSubPageHeader(
    title: String,
    onBack: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("profile_subpage_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = tr("رجوع", "Retour", "Back"),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
internal fun ProfileEditSubScreen(
    profile: UserProfile?,
    privateInfo: PrivateUserInfo?,
    emailFallback: String,
    isEmailVerified: Boolean,
    driverApprovalStatus: DriverApprovalStatus?,
    isTaxiTypeLocked: Boolean = true,
    isBusy: Boolean,
    onSaveAvatar: (String) -> Unit,
    onConfirmPhone: (String) -> Unit,
    onShowMessage: (String) -> Unit,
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
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val brand = TaxiNadorThemeExtras.brandColors
    val lang = LocalAppLanguage.current

    val avatarBitmap = remember(profile?.avatarBase64) {
        DriverDocImageHelper.decodeBase64ToImageBitmap(profile?.avatarBase64)
    }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val compressed = DriverDocImageHelper.compressAvatarToBase64(context, uri)
                if (compressed != null) {
                    onSaveAvatar(compressed)
                } else {
                    onShowMessage(
                        lang.tr(
                            "تعذر ضغط الصورة، يرجى اختيار صورة أخرى",
                            "Impossible de compresser la photo",
                            "Could not compress image, please try another"
                        )
                    )
                }
            }
        }
    }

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ProfileSubPageHeader(
            title = tr("معلومات الحساب والملف", "Mon profil", "Edit Profile"),
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Avatar edit row
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clickable {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .testTag("pick_avatar_button")
                        ) {
                            if (avatarBitmap != null) {
                                Image(
                                    bitmap = avatarBitmap,
                                    contentDescription = stringResource(R.string.cd_driver_avatar),
                                    modifier = Modifier
                                        .size(90.dp)
                                        .clip(CircleShape)
                                        .border(2.5.dp, MaterialTheme.colorScheme.primary, CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.img_driver_avatar),
                                    contentDescription = stringResource(R.string.cd_driver_avatar),
                                    modifier = Modifier
                                        .size(90.dp)
                                        .clip(CircleShape)
                                        .border(2.5.dp, MaterialTheme.colorScheme.primary, CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(30.dp)
                                    .align(Alignment.BottomEnd)
                                    .border(2.dp, MaterialTheme.colorScheme.surfaceContainerLow, CircleShape)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.CameraAlt,
                                        contentDescription = tr("تغيير الصورة", "Changer", "Change"),
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        if (avatarBitmap != null) {
                            TextButton(
                                onClick = { onSaveAvatar("") },
                                modifier = Modifier.testTag("remove_avatar_button")
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    tr("إزالة الصورة", "Retirer la photo", "Remove photo"),
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        if (emailFallback.isNotBlank()) {
                            Text(
                                text = emailFallback,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                    DriverApprovalStatus.APPROVED -> brand.emeraldOnline
                                    DriverApprovalStatus.PENDING -> brand.amberWarm
                                    DriverApprovalStatus.REJECTED -> MaterialTheme.colorScheme.error
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Form Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { if (it.length <= 60) displayName = it },
                            label = { Text(tr("الاسم الكامل", "Nom complet", "Full name")) },
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )

                        val isPhoneValid = MoroccanPhoneHelper.isValid(phone)
                        val isPhoneConfirmedNow = privateInfo?.phoneConfirmed == true &&
                            MoroccanPhoneHelper.normalize(privateInfo.phone) == MoroccanPhoneHelper.normalize(phone) &&
                            phone.isNotBlank()

                        OutlinedTextField(
                            value = phone,
                            onValueChange = { if (it.length <= 24) phone = it },
                            label = {
                                Text(
                                    tr(
                                        "رقم الهاتف المغربي (06/07 أو +212)",
                                        "Téléphone marocain (06/07 ou +212)",
                                        "Moroccan phone (06/07 or +212)"
                                    )
                                )
                            },
                            leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                            trailingIcon = if (isPhoneConfirmedNow) {
                                {
                                    Icon(
                                        Icons.Rounded.Verified,
                                        contentDescription = null,
                                        tint = brand.emeraldOnline
                                    )
                                }
                            } else null,
                            isError = phone.isNotBlank() && !isPhoneValid,
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_phone_input"),
                            shape = RoundedCornerShape(14.dp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    isPhoneConfirmedNow -> tr(
                                        "✓ رقم مؤكد ويُشارك مع السائق عند قبول الرحلة فقط",
                                        "✓ Numéro confirmé — partagé uniquement pendant la course",
                                        "✓ Confirmed — shared only with your assigned driver"
                                    )
                                    phone.isNotBlank() && !isPhoneValid -> tr(
                                        "أدخل رقماً مغربياً صحيحاً (مثال: 0612345678)",
                                        "Format invalide (ex: 0612345678)",
                                        "Invalid format (e.g., 0612345678)"
                                    )
                                    else -> tr(
                                        "أكّد رقمك لتسهيل التواصل المباشر عند قبول الرحلة",
                                        "Confirmez votre numéro pour faciliter la prise en charge",
                                        "Confirm your number to enable direct driver calls"
                                    )
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    isPhoneConfirmedNow -> brand.emeraldOnline
                                    phone.isNotBlank() && !isPhoneValid -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.weight(1f)
                            )
                            if (isPhoneValid && !isPhoneConfirmedNow) {
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = { onConfirmPhone(phone) },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("confirm_phone_button")
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(tr("تأكيد", "Confirmer", "Confirm"), fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (role == UserRole.DRIVER) {
                            if (isTaxiTypeLocked) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("profile_locked_taxi_type")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = taxiType.localizedLabel(lang),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                            Text(
                                                text = tr(
                                                    "صنف سيارة الأجرة مثبّت ولا يمكن تغييره بعد التسجيل.",
                                                    "Catégorie verrouillée après inscription.",
                                                    "Taxi class is locked after registration."
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            } else {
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
                                                Text(type.localizedLabel(lang), style = MaterialTheme.typography.labelLarge)
                                            }
                                        }
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = taxiNumber,
                                    onValueChange = { if (it.length <= 20) taxiNumber = it },
                                    label = { Text(tr("رقم الطاكسي", "N° Taxi", "Taxi #")) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                OutlinedTextField(
                                    value = licenseNumber,
                                    onValueChange = { if (it.length <= 30) licenseNumber = it },
                                    label = { Text(tr("رقم المأذونية", "Agrément", "License")) },
                                    leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.3f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                            }

                            OutlinedTextField(
                                value = vehicleModel,
                                onValueChange = { if (it.length <= 50) vehicleModel = it },
                                label = { Text(tr("نوع وطراز السيارة", "Modèle du véhicule", "Vehicle model")) },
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
                                            text = tr("منطقة العمل المفضلة", "Zone préférée", "Preferred zone"),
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
        }
    }
}

@Composable
internal fun SettingsSubScreen(
    themeMode: AppThemeMode,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ProfileSubPageHeader(
            title = tr("الإعدادات", "Paramètres", "Settings"),
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ThemeSelectorCard(
                    currentMode = themeMode,
                    onSelectMode = onSelectThemeMode
                )
            }
            item {
                LanguageSettingsCard()
            }
            item {
                SoundSettingsCard()
            }
        }
    }
}

@Composable
internal fun NotificationsSubScreen(
    appRelease: AppReleaseConfig?,
    hasActiveBroadcast: Boolean,
    onCheckUpdate: () -> Unit,
    onOpenBroadcast: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ProfileSubPageHeader(
            title = tr("الإشعارات والتحديثات", "Notifications", "Notifications"),
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                AppUpdateStatusCard(
                    appRelease = appRelease,
                    hasActiveBroadcast = hasActiveBroadcast,
                    onCheckUpdate = onCheckUpdate,
                    onOpenBroadcast = onOpenBroadcast
                )
            }
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = tr("إشعارات الطلبات الجديدة", "Alertes nouvelles demandes", "New ride alerts"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = tr(
                                "يتلقى السائقون المعتمدون والمتصلون تنبيهاً فورياً عند تقديم طلب رحلة جديد ما دام التطبيق مفتوحاً في الخلفية.",
                                "Les chauffeurs approuvés et en ligne reçoivent une alerte immédiate pour toute nouvelle course lorsque l'application reste en arrière-plan.",
                                "Approved online drivers receive instant alerts for new rides while the app remains open in the background."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun RideHistorySubScreen(
    role: UserRole,
    rides: List<RideRequest>,
    ratedRideIds: Set<String>,
    onRateRide: (RideRequest) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val lang = LocalAppLanguage.current
    val history = remember(rides) {
        rides.filter { RideStatus.safeValueOf(it.status).isTerminal }
            .sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
    }
    val dateFmt = remember { SimpleDateFormat("dd/MM/yyyy • HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ProfileSubPageHeader(
            title = tr("سجل الرحلات", "Historique des courses", "Ride History"),
            onBack = onBack
        )

        if (history.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = tr("لا توجد رحلات سابقة بعد", "Aucune course terminée", "No past rides yet"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(history, key = { it.id }) { ride ->
                    val status = RideStatus.safeValueOf(ride.status)
                    val fare = if (ride.agreedFareDh > 0L) ride.agreedFareDh else ride.offeredFareDh
                    val ts = ride.updatedAt?.toDate() ?: ride.createdAt?.toDate()
                    val canRate = role == UserRole.PASSENGER &&
                        status == RideStatus.COMPLETED &&
                        ride.assignedDriverId.isNotBlank() &&
                        !ratedRideIds.contains(ride.id)

                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TaxiTypeBadge(TaxiType.safeValueOf(ride.taxiType))
                                Text(
                                    text = "$fare د.م.",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            RouteTimeline(pickup = ride.pickupArea, dropoff = ride.dropoffArea)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = status.localizedLabel(lang),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (status == RideStatus.COMPLETED) Color(0xFF16A34A)
                                    else MaterialTheme.colorScheme.error
                                )
                                if (ts != null) {
                                    Text(
                                        text = dateFmt.format(ts),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (canRate) {
                                OutlinedButton(
                                    onClick = { onRateRide(ride) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = Color(0xFFF59E0B),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(tr("تقييم السائق", "Noter le chauffeur", "Rate driver"), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SafetySubScreen(
    displayName: String,
    currentLocation: GeoPoint?,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lang = LocalAppLanguage.current

    fun dial(number: String) {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))
        runCatching { context.startActivity(intent) }
    }

    fun shareLocation() {
        val mapsLink = currentLocation?.let {
            "https://maps.google.com/?q=${it.latitude},${it.longitude}"
        } ?: "https://maps.google.com/?q=35.1681,-2.9335"
        val message = lang.tr(
            "موقعي الحالي عبر طاكسي الناظور ($displayName): $mapsLink",
            "Ma position actuelle via Taxi Nador ($displayName) : $mapsLink",
            "My live location via Taxi Nador ($displayName): $mapsLink"
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        val title = lang.tr("مشاركة الموقع", "Partager ma position", "Share location")
        runCatching { context.startActivity(Intent.createChooser(intent, title)) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ProfileSubPageHeader(
            title = tr("الأمان والطوارئ", "Sécurité", "Safety"),
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                EmergencyTile(
                    title = tr("الشرطة الوطنية", "Police Nationale", "National Police"),
                    number = "19",
                    icon = Icons.Rounded.LocalPolice,
                    onClick = { dial("19") }
                )
            }
            item {
                EmergencyTile(
                    title = tr("الوقاية المدنية / الإسعاف", "Protection Civile", "Ambulance / Civil Defense"),
                    number = "15",
                    icon = Icons.Rounded.LocalHospital,
                    onClick = { dial("15") }
                )
            }
            item {
                EmergencyTile(
                    title = tr("الدرك الملكي", "Gendarmerie Royale", "Royal Gendarmerie"),
                    number = "177",
                    icon = Icons.Rounded.Shield,
                    onClick = { dial("177") }
                )
            }
            item {
                Button(
                    onClick = { shareLocation() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Icon(Icons.Rounded.ShareLocation, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        tr("مشاركة موقعي المباشر", "Partager ma position", "Share Live Location"),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun EmergencyTile(
    title: String,
    number: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth().height(60.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(number, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Rounded.Phone, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
internal fun SupportSubScreen(
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val items = listOf(
        tr("الحد الأدنى للتعرفة", "Tarif minimum", "Minimum fare") to tr(
            "الحد الأدنى لطاكسي صغير هو 9 دراهم، ولطاكسي كبير 5 دراهم.",
            "Le tarif minimum est de 9 DH pour Petit Taxi et 5 DH pour Grand Taxi.",
            "Minimum fare is 9 DH for Petit Taxi and 5 DH for Grand Taxi."
        ),
        tr("مدة نشاط الطلب (5 دقائق)", "Durée d'une demande (5 min)", "Request timeout (5 min)") to tr(
            "يبقى طلب الرحلة نشطاً لمدة أقصاها 5 دقائق لتجنب الطلبات القديمة.",
            "Chaque demande reste active 5 minutes maximum pour éviter les demandes expirées.",
            "Each ride request stays active for up to 5 minutes to prevent stale requests."
        ),
        tr("خصوصية رقم الهاتف", "Confidentialité du numéro", "Phone privacy") to tr(
            "رقم هاتفك محفوظ بسرية ولا يظهر إلا للسائق الذي تم قبول رحلتك معه.",
            "Votre numéro reste privé et n'est partagé qu'avec le chauffeur assigné pendant la course.",
            "Your phone stays private and is shared only with your assigned driver during the ride."
        )
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ProfileSubPageHeader(
            title = tr("المساعدة والدعم", "Assistance", "Help & Support"),
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items) { (q, a) ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(q, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(a, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                Text(
                    text = tr(
                        "إصدار التطبيق: ${BuildConfig.VERSION_NAME}",
                        "Version de l'application : ${BuildConfig.VERSION_NAME}",
                        "App version: ${BuildConfig.VERSION_NAME}"
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}
