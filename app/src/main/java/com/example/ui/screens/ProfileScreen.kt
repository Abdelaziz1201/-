package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.R
import com.example.data.AppReleaseConfig
import com.example.data.DriverApprovalStatus
import com.example.data.PrivateUserInfo
import com.example.data.RideRequest
import com.example.data.TaxiType
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.i18n.tr
import com.example.location.GeoPoint
import com.example.media.DriverDocImageHelper
import com.example.ui.components.openPrivacyPolicy
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.TaxiNadorThemeExtras

private enum class ProfileDestination {
    MENU,
    EDIT_PROFILE,
    RIDE_HISTORY,
    NOTIFICATIONS,
    SAFETY,
    SETTINGS,
    SUPPORT
}

@Composable
fun ProfileScreen(
    profile: UserProfile?,
    privateInfo: PrivateUserInfo?,
    emailFallback: String,
    isEmailVerified: Boolean = false,
    driverApprovalStatus: DriverApprovalStatus? = null,
    isTaxiTypeLocked: Boolean = true,
    appRelease: AppReleaseConfig? = null,
    hasActiveBroadcast: Boolean = false,
    themeMode: AppThemeMode = AppThemeMode.DARK,
    driverRating: Pair<Double, Int>? = null,
    historyRides: List<RideRequest> = emptyList(),
    ratedRideIds: Set<String> = emptySet(),
    userLocation: GeoPoint? = null,
    onSelectThemeMode: (AppThemeMode) -> Unit = {},
    onCheckUpdate: () -> Unit = {},
    onOpenBroadcast: () -> Unit = {},
    onOpenRadar: () -> Unit = {},
    onOpenLostFound: () -> Unit = {},
    onSwitchRole: (UserRole) -> Unit = {},
    onRequestRateRide: (RideRequest) -> Unit = {},
    onSaveAvatar: (String) -> Unit = {},
    onConfirmPhone: (String) -> Unit = {},
    onShowMessage: (String) -> Unit = {},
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
    val context = LocalContext.current
    var destination by remember { mutableStateOf(ProfileDestination.MENU) }
    val activeRole = UserRole.safeValueOf(profile?.role)
    val brand = TaxiNadorThemeExtras.brandColors

    when (destination) {
        ProfileDestination.EDIT_PROFILE -> {
            ProfileEditSubScreen(
                profile = profile,
                privateInfo = privateInfo,
                emailFallback = emailFallback,
                isEmailVerified = isEmailVerified,
                driverApprovalStatus = driverApprovalStatus,
                isTaxiTypeLocked = isTaxiTypeLocked,
                isBusy = isBusy,
                onSaveAvatar = onSaveAvatar,
                onConfirmPhone = onConfirmPhone,
                onShowMessage = onShowMessage,
                onSaveProfile = onSaveProfile,
                onBack = { destination = ProfileDestination.MENU }
            )
            return
        }
        ProfileDestination.RIDE_HISTORY -> {
            RideHistorySubScreen(
                role = activeRole,
                rides = historyRides,
                ratedRideIds = ratedRideIds,
                onRateRide = onRequestRateRide,
                onBack = { destination = ProfileDestination.MENU }
            )
            return
        }
        ProfileDestination.NOTIFICATIONS -> {
            NotificationsSubScreen(
                appRelease = appRelease,
                hasActiveBroadcast = hasActiveBroadcast,
                onCheckUpdate = onCheckUpdate,
                onOpenBroadcast = onOpenBroadcast,
                onBack = { destination = ProfileDestination.MENU }
            )
            return
        }
        ProfileDestination.SAFETY -> {
            SafetySubScreen(
                displayName = profile?.displayName.orEmpty().ifBlank { "Taxi Nador" },
                currentLocation = userLocation,
                onBack = { destination = ProfileDestination.MENU }
            )
            return
        }
        ProfileDestination.SETTINGS -> {
            SettingsSubScreen(
                themeMode = themeMode,
                onSelectThemeMode = onSelectThemeMode,
                onBack = { destination = ProfileDestination.MENU }
            )
            return
        }
        ProfileDestination.SUPPORT -> {
            SupportSubScreen(
                onBack = { destination = ProfileDestination.MENU }
            )
            return
        }
        ProfileDestination.MENU -> Unit
    }

    val avatarBitmap = remember(profile?.avatarBase64) {
        DriverDocImageHelper.decodeBase64ToImageBitmap(profile?.avatarBase64)
    }
    val ratingAvg = driverRating?.first ?: 5.0
    val ratingCount = driverRating?.second ?: 0
    val starColor = Color(0xFFF59E0B)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("profile_menu_screen")
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 12.dp)
        ) {
            // Top Profile Header (Avatar + Name + Star Rating + Chevron)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { destination = ProfileDestination.EDIT_PROFILE }
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                        .testTag("open_edit_profile_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (avatarBitmap != null) {
                        Image(
                            bitmap = avatarBitmap,
                            contentDescription = stringResource(R.string.cd_driver_avatar),
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.img_driver_avatar),
                            contentDescription = stringResource(R.string.cd_driver_avatar),
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile?.displayName?.ifBlank {
                                tr("مستخدم طاكسي الناظور", "Utilisateur Taxi Nador", "Taxi Nador User")
                            } ?: tr("مستخدم طاكسي الناظور", "Utilisateur Taxi Nador", "Taxi Nador User"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            repeat(5) { idx ->
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = if (idx < ratingAvg.toInt()) starColor
                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${"%.2f".format(ratingAvg)} ($ratingCount)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = tr("تعديل الملف", "Modifier le profil", "Edit profile"),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            item {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                    thickness = 1.dp
                )
            }

            item { Spacer(modifier = Modifier.height(6.dp)) }

            item {
                ProfileMenuRow(
                    icon = Icons.Outlined.DirectionsCar,
                    label = tr("المدينة (الطلبات)", "Ville", "City Rides"),
                    testTag = "menu_item_city",
                    onClick = onOpenRadar
                )
            }
            item {
                ProfileMenuRow(
                    icon = Icons.Outlined.History,
                    label = tr("سجل الرحلات", "Historique des courses", "Ride history"),
                    testTag = "menu_item_history",
                    onClick = { destination = ProfileDestination.RIDE_HISTORY }
                )
            }
            item {
                ProfileMenuRow(
                    icon = Icons.Outlined.Inventory2,
                    label = tr("الضائعات", "Objets perdus", "Lost & Found"),
                    testTag = "menu_item_lost_found",
                    onClick = onOpenLostFound
                )
            }
            item {
                ProfileMenuRow(
                    icon = Icons.Outlined.Notifications,
                    label = tr("الإشعارات", "Notifications", "Notifications"),
                    showBadgeDot = hasActiveBroadcast,
                    testTag = "menu_item_notifications",
                    onClick = { destination = ProfileDestination.NOTIFICATIONS }
                )
            }
            item {
                ProfileMenuRow(
                    icon = Icons.Outlined.Shield,
                    label = tr("الأمان", "Sécurité", "Safety"),
                    testTag = "menu_item_safety",
                    onClick = { destination = ProfileDestination.SAFETY }
                )
            }
            item {
                ProfileMenuRow(
                    icon = Icons.Outlined.Settings,
                    label = tr("الإعدادات", "Paramètres", "Settings"),
                    highlighted = true,
                    testTag = "menu_item_settings",
                    onClick = { destination = ProfileDestination.SETTINGS }
                )
            }
            item {
                ProfileMenuRow(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    label = tr("المساعدة والدعم", "Assistance", "Support"),
                    testTag = "menu_item_support",
                    onClick = { destination = ProfileDestination.SUPPORT }
                )
            }
            item {
                ProfileMenuRow(
                    icon = Icons.Outlined.Policy,
                    label = tr("سياسة الخصوصية", "Politique de confidentialité", "Privacy Policy"),
                    testTag = "menu_item_privacy_policy",
                    onClick = { openPrivacyPolicy(context) }
                )
            }
            item {
                ProfileMenuRow(
                    icon = Icons.AutoMirrored.Rounded.Logout,
                    label = tr("تسجيل الخروج", "Se déconnecter", "Sign out"),
                    tint = MaterialTheme.colorScheme.error,
                    testTag = "sign_out_button",
                    onClick = onSignOut
                )
            }
        }

        // Bottom prominent Role Switcher CTA
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
            thickness = 1.dp
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val nextRole = if (activeRole == UserRole.PASSENGER) UserRole.DRIVER else UserRole.PASSENGER
            Text(
                text = if (activeRole == UserRole.DRIVER) {
                    tr("الوضع الحالي: حساب سائق", "Mode actuel : Chauffeur", "Current mode: Driver")
                } else {
                    tr("الوضع الحالي: حساب راكب", "Mode actuel : Passager", "Current mode: Passenger")
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            Button(
                onClick = { onSwitchRole(nextRole) },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = brand.limeVolt,
                    contentColor = brand.onLimeVolt
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("switch_role_cta_button")
            ) {
                Text(
                    text = if (activeRole == UserRole.PASSENGER) {
                        tr("التبديل إلى وضع السائق", "Passer en mode chauffeur", "Switch to Driver mode")
                    } else {
                        tr("التبديل إلى وضع الراكب", "Passer en mode passager", "Switch to Passenger mode")
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    showBadgeDot: Boolean = false,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    testTag: String,
    onClick: () -> Unit
) {
    val bgColor = if (highlighted) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        Color.Transparent
    }
    val iconColor = if (tint == MaterialTheme.colorScheme.error) {
        tint
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(20.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            color = tint,
            modifier = Modifier.weight(1f)
        )
        if (showBadgeDot) {
            Badge(
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(10.dp)
            ) {}
        }
    }
}
