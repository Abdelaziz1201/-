package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.data.AdminBroadcast
import com.example.data.AppReleaseConfig
import com.example.data.BroadcastAudience
import com.example.data.BroadcastType
import com.example.data.UserRole
import com.example.i18n.LocalAppLanguage
import com.example.i18n.localizedLabel
import com.example.i18n.tr
import com.example.ui.theme.TaxiNadorThemeExtras

object AppUpdatePrefs {
    private const val PREFS_NAME = "taxi_nador_update_prefs"
    private const val KEY_DISMISSED_BROADCAST_ID = "dismissed_broadcast_id"
    private const val KEY_DISMISSED_VERSION_CODE = "dismissed_version_code"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getDismissedBroadcastId(context: Context): String =
        prefs(context).getString(KEY_DISMISSED_BROADCAST_ID, "").orEmpty()

    fun setDismissedBroadcastId(context: Context, broadcastId: String) {
        prefs(context).edit().putString(KEY_DISMISSED_BROADCAST_ID, broadcastId).apply()
    }

    fun getDismissedVersionCode(context: Context): Long =
        prefs(context).getLong(KEY_DISMISSED_VERSION_CODE, 0L)

    fun setDismissedVersionCode(context: Context, versionCode: Long) {
        prefs(context).edit().putLong(KEY_DISMISSED_VERSION_CODE, versionCode).apply()
    }
}

fun AdminBroadcast.appliesToRole(role: UserRole): Boolean {
    if (!active || broadcastId.isBlank()) return false
    return when (BroadcastAudience.safeValueOf(targetAudience)) {
        BroadcastAudience.ALL -> true
        BroadcastAudience.DRIVERS -> role == UserRole.DRIVER
        BroadcastAudience.PASSENGERS -> role == UserRole.PASSENGER
    }
}

fun isNewerReleaseAvailable(release: AppReleaseConfig?): Boolean =
    release != null && release.latestVersionCode > BuildConfig.VERSION_CODE.toLong()

fun openSafeHttpsUrl(
    context: Context,
    rawUrl: String,
    onError: (String) -> Unit
) {
    val clean = rawUrl.trim()
    val uri = runCatching { Uri.parse(clean) }.getOrNull()
    if (uri == null || !uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank()) {
        onError("الرابط غير صالح أو غير آمن")
        return
    }
    try {
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        onError("تعذر فتح الرابط على هذا الجهاز")
    }
}

@Composable
fun AppReleaseUpdateDialog(
    release: AppReleaseConfig,
    onUpdateClick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {
            if (!release.forceUpdate) onDismiss()
        },
        properties = DialogProperties(
            dismissOnBackPress = !release.forceUpdate,
            dismissOnClickOutside = !release.forceUpdate
        ),
        icon = {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFFB71C1C), Color(0xFF1A1A20))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
        },
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = release.title.ifBlank { "تحديث جديد متوفر" },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = tr(
                            "الإصدار ${BuildConfig.VERSION_NAME} ← ${release.latestVersionName}",
                            "Version ${BuildConfig.VERSION_NAME} → ${release.latestVersionName}",
                            "Version ${BuildConfig.VERSION_NAME} → ${release.latestVersionName}"
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (release.forceUpdate) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = tr(
                                    "هذا التحديث ضروري لمواصلة استخدام التطبيق بأفضل شكل.",
                                    "Cette mise à jour est requise pour continuer à utiliser l'application.",
                                    "This update is required to continue using the app."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Text(
                    text = tr("الجديد في هذا التحديث:", "Nouveautés :", "What's new:"),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = release.releaseNotes,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        },
        confirmButton = {
            if (release.updateUrl.isNotBlank()) {
                Button(
                    onClick = { onUpdateClick(release.updateUrl) },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("update_now_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(tr("تحديث الآن", "Mettre à jour", "Update now"), fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = onDismiss,
                    enabled = !release.forceUpdate,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(tr("حسناً", "OK", "OK"), fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            if (!release.forceUpdate) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("update_later_button")
                ) {
                    Text(tr("لاحقاً", "Plus tard", "Later"))
                }
            }
        }
    )
}

@Composable
fun AdminBroadcastDialog(
    broadcast: AdminBroadcast,
    onActionClick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val brand = TaxiNadorThemeExtras.brandColors
    val type = BroadcastType.safeValueOf(broadcast.broadcastType)
    val accent = when (type) {
        BroadcastType.UPDATE -> brand.emeraldOnline
        BroadcastType.INFO -> MaterialTheme.colorScheme.primary
        BroadcastType.URGENT -> brand.amberWarm
    }
    val icon = when (type) {
        BroadcastType.UPDATE -> Icons.Rounded.Campaign
        BroadcastType.INFO -> Icons.Rounded.Info
        BroadcastType.URGENT -> Icons.Rounded.Warning
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(28.dp)
                )
            }
        },
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accent.copy(alpha = 0.14f)
                ) {
                    val lang = LocalAppLanguage.current
                    Text(
                        text = lang.tr(
                            "${type.labelAr} • من إدارة طاكسي الناظور",
                            "${type.localizedLabel(lang)} • Administration Taxi Nador",
                            "${type.localizedLabel(lang)} • Taxi Nador Admin"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = broadcast.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = broadcast.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        confirmButton = {
            if (broadcast.actionUrl.isNotBlank()) {
                Button(
                    onClick = { onActionClick(broadcast.actionUrl) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("broadcast_action_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = broadcast.actionLabel.ifBlank { tr("فتح الرابط", "Ouvrir le lien", "Open link") },
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("broadcast_ok_button")
                ) {
                    Text(tr("حسناً", "OK", "OK"), fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            if (broadcast.actionUrl.isNotBlank()) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("broadcast_dismiss_button")
                ) {
                    Text(tr("إغلاق", "Fermer", "Close"))
                }
            }
        }
    )
}

@Composable
fun AppUpdateStatusCard(
    appRelease: AppReleaseConfig?,
    hasActiveBroadcast: Boolean,
    onCheckUpdate: () -> Unit,
    onOpenBroadcast: () -> Unit,
    modifier: Modifier = Modifier
) {
    val brand = TaxiNadorThemeExtras.brandColors
    val hasUpdate = isNewerReleaseAvailable(appRelease)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = if (hasUpdate) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (hasUpdate) MaterialTheme.colorScheme.primaryContainer
                            else brand.emeraldOnline.copy(alpha = 0.14f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (hasUpdate) Icons.Rounded.SystemUpdate else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (hasUpdate) MaterialTheme.colorScheme.primary else brand.emeraldOnline,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("إصدار التطبيق والتحديثات", "Version et mises à jour", "App version & updates"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (hasUpdate && appRelease != null) {
                            tr(
                                "يتوفر إصدار جديد ${appRelease.latestVersionName} (الحالي: ${BuildConfig.VERSION_NAME})",
                                "Nouvelle version ${appRelease.latestVersionName} disponible (actuelle : ${BuildConfig.VERSION_NAME})",
                                "New version ${appRelease.latestVersionName} available (current: ${BuildConfig.VERSION_NAME})"
                            )
                        } else {
                            tr(
                                "الإصدار الحالي: ${BuildConfig.VERSION_NAME} • محدّث ✓",
                                "Version actuelle : ${BuildConfig.VERSION_NAME} • À jour ✓",
                                "Current version: ${BuildConfig.VERSION_NAME} • Up to date ✓"
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasUpdate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onCheckUpdate,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("check_updates_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (hasUpdate) {
                            tr("عرض التحديث", "Voir la mise à jour", "View update")
                        } else {
                            tr("فحص التحديثات", "Vérifier", "Check updates")
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
                if (hasActiveBroadcast) {
                    OutlinedButton(
                        onClick = onOpenBroadcast,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("view_admin_notice_button")
                    ) {
                        Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("إشعار الإدارة", "Annonce admin", "Admin notice"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
