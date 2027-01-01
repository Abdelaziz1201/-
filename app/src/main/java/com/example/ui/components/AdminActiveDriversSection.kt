package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DriverApplication
import com.example.data.MoroccanPhoneHelper
import com.example.data.OnlineDriver
import com.example.data.TaxiType
import com.example.i18n.tr
import com.example.ui.theme.TaxiNadorThemeExtras
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminActiveDriversSummaryCard(
    totalOnline: Int,
    petitCount: Int,
    grandCount: Int,
    gpsEnabledCount: Int,
    modifier: Modifier = Modifier
) {
    val brand = TaxiNadorThemeExtras.brandColors
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = brand.emeraldOnline.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, brand.emeraldOnline.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(brand.emeraldOnline)
                    )
                    Text(
                        text = tr(
                            "السائقون العاملون حالياً في التطبيق",
                            "Chauffeurs actuellement en service",
                            "Drivers currently working live"
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = brand.emeraldOnline.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = tr("$totalOnline متصل", "$totalOnline en ligne", "$totalOnline live"),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = brand.emeraldOnline,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActiveMetricPill(
                    label = tr("طاكسي صغير", "Petit Taxi", "Petit"),
                    value = petitCount.toString(),
                    modifier = Modifier.weight(1f)
                )
                ActiveMetricPill(
                    label = tr("طاكسي كبير", "Grand Taxi", "Grand"),
                    value = grandCount.toString(),
                    modifier = Modifier.weight(1f)
                )
                ActiveMetricPill(
                    label = tr("بموقع GPS", "Avec GPS", "GPS active"),
                    value = gpsEnabledCount.toString(),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ActiveMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminActiveDriverCard(
    driver: OnlineDriver,
    matchedApp: DriverApplication?,
    onInspectProfile: ((DriverApplication) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val brand = TaxiNadorThemeExtras.brandColors
    val context = LocalContext.current
    val taxiType = TaxiType.safeValueOf(driver.taxiType)
    val permitNo = driver.taxiNumber.ifBlank {
        matchedApp?.taxiNumber?.ifBlank { matchedApp.agrementNumber }.orEmpty()
    }
    val phone = matchedApp?.phone?.trim().orEmpty()
    val hasGps = driver.lat != null && driver.lng != null

    val lastSeenLabel = remember(driver.updatedAt) {
        formatLastSeenRelative(driver.updatedAt?.toDate())
    }
    val onlineNowLabel = tr("متصل ويعمل الآن", "En ligne et actif", "Online & working")
    val gpsActiveLabel = tr("GPS مباشر", "GPS actif", "Live GPS")
    val gpsMissingLabel = tr("بدون GPS", "Sans GPS", "No GPS")

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, brand.emeraldOnline.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_active_driver_card_${driver.driverId}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(brand.emeraldOnline)
                        )
                        Text(
                            text = driver.displayName.ifBlank { tr("سائق طاكسي", "Chauffeur taxi", "Taxi driver") },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val vehicleText = buildString {
                        if (permitNo.isNotBlank()) {
                            append(tr("مأذونية: $permitNo", "Agrément : $permitNo", "Permit: $permitNo"))
                        }
                        if (driver.vehicleModel.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(driver.vehicleModel)
                        }
                    }
                    if (vehicleText.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DirectionsCar,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = vehicleText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                TaxiTypeBadge(taxiType)
            }

            if (driver.preferredZone.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Place,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = tr(
                            "المنطقة: ${driver.preferredZone}",
                            "Zone : ${driver.preferredZone}",
                            "Zone: ${driver.preferredZone}"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = brand.emeraldOnline.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = onlineNowLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = brand.emeraldOnline,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (hasGps) {
                        brand.emeraldOnline.copy(alpha = 0.12f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (hasGps) Icons.Rounded.MyLocation else Icons.Rounded.LocationOff,
                            contentDescription = null,
                            tint = if (hasGps) brand.emeraldOnline else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (hasGps) {
                                "$gpsActiveLabel (${String.format(Locale.US, "%.3f, %.3f", driver.lat, driver.lng)})"
                            } else {
                                gpsMissingLabel
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasGps) brand.emeraldOnline else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (lastSeenLabel.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = lastSeenLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (phone.isNotBlank() || (matchedApp != null && onInspectProfile != null)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (phone.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Intent.ACTION_DIAL,
                                            Uri.parse(MoroccanPhoneHelper.toDialUri(phone))
                                        )
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("admin_active_call_${driver.driverId}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = tr("اتصال بالسائق", "Appeler le chauffeur", "Call driver"),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = phone,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (matchedApp != null && onInspectProfile != null) {
                        FilledTonalButton(
                            onClick = { onInspectProfile(matchedApp) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("admin_active_inspect_${driver.driverId}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Visibility,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = tr("ملف السائق", "Dossier", "Dossier"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatLastSeenRelative(date: Date?): String {
    if (date == null) return ""
    val diffMs = (System.currentTimeMillis() - date.time).coerceAtLeast(0L)
    val diffMin = diffMs / 60_000L
    return when {
        diffMin < 1L -> "آخر تحديث: الآن"
        diffMin < 60L -> "منذ $diffMin د"
        else -> {
            val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
            "التحديث ${sdf.format(date)}"
        }
    }
}
