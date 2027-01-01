package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.RideRequest
import com.example.data.RideStatus
import com.example.data.TaxiType
import com.example.i18n.tr
import com.example.ui.theme.TaxiNadorThemeExtras
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun AdminRidesSummaryCard(
    totalRides: Int,
    completedCount: Int,
    cancelledCount: Int,
    incompleteCount: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                    Icon(
                        imageVector = Icons.Rounded.Route,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = tr(
                            "سجل الرحلات المكتملة وغير المكتملة",
                            "Historique des courses (terminées et annulées)",
                            "Completed & incomplete rides log"
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Text(
                    text = tr("$totalRides رحلة", "$totalRides courses", "$totalRides rides"),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RideMetricTile(
                    label = tr("مكتملة", "Terminées", "Completed"),
                    value = completedCount.toString(),
                    modifier = Modifier.weight(1f)
                )
                RideMetricTile(
                    label = tr("ملغاة", "Annulées", "Cancelled"),
                    value = cancelledCount.toString(),
                    isErrorTint = true,
                    modifier = Modifier.weight(1f)
                )
                RideMetricTile(
                    label = tr("مفتوحة/جارية", "En cours", "Open/Active"),
                    value = incompleteCount.toString(),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun RideMetricTile(
    label: String,
    value: String,
    isErrorTint: Boolean = false,
    modifier: Modifier = Modifier
) {
    val brand = TaxiNadorThemeExtras.brandColors
    val valueColor = when {
        isErrorTint -> MaterialTheme.colorScheme.error
        label.contains("مكتمل") || label.contains("Termin") || label == "Completed" -> brand.emeraldOnline
        else -> MaterialTheme.colorScheme.primary
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = valueColor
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
fun AdminRideRecordCard(
    ride: RideRequest,
    passengerPhone: String? = null,
    modifier: Modifier = Modifier
) {
    val brand = TaxiNadorThemeExtras.brandColors
    val status = RideStatus.safeValueOf(ride.status)
    val taxiType = TaxiType.safeValueOf(ride.taxiType)
    val statusColor = when (status) {
        RideStatus.COMPLETED -> brand.emeraldOnline
        RideStatus.CANCELLED -> MaterialTheme.colorScheme.error
        RideStatus.OPEN -> brand.amberWarm
        else -> MaterialTheme.colorScheme.primary
    }
    val fareDh = if (ride.agreedFareDh > 0L) ride.agreedFareDh else ride.offeredFareDh
    val timestampLabel = remember(ride.updatedAt, ride.createdAt) {
        val date = ride.updatedAt?.toDate() ?: ride.createdAt?.toDate()
        if (date != null) {
            SimpleDateFormat("dd/MM • HH:mm", Locale.getDefault()).format(date)
        } else ""
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_ride_card_${ride.id}")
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
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (status == RideStatus.COMPLETED || status == RideStatus.CANCELLED) {
                            Icon(
                                imageVector = if (status == RideStatus.COMPLETED) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = status.labelAr,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = statusColor
                        )
                    }
                }
                TaxiTypeBadge(taxiType)
            }

            Text(
                text = "${ride.pickupArea} ⟵ ${ride.dropoffArea}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = tr("$fareDh د.م.", "$fareDh DH", "$fareDh DH"),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = String.format(Locale.US, "%.1f كلم", ride.distanceKm),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = tr("${ride.passengersCount} ركاب", "${ride.passengersCount} pass.", "${ride.passengersCount} pax"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (timestampLabel.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = timestampLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Passenger & Assigned Driver info
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    val phoneSuffix = passengerPhone?.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
                    Text(
                        text = tr(
                            "الراكب: ${ride.passengerName}$phoneSuffix",
                            "Passager : ${ride.passengerName}$phoneSuffix",
                            "Passenger: ${ride.passengerName}$phoneSuffix"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (ride.assignedDriverName.isNotBlank() || ride.assignedDriverId.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DirectionsCar,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        val permitSuffix = ride.assignedTaxiNumber.takeIf { it.isNotBlank() }?.let { " (مأذونية $it)" }.orEmpty()
                        Text(
                            text = tr(
                                "السائق: ${ride.assignedDriverName.ifBlank { ride.assignedDriverId }}$permitSuffix",
                                "Chauffeur : ${ride.assignedDriverName.ifBlank { ride.assignedDriverId }}$permitSuffix",
                                "Driver: ${ride.assignedDriverName.ifBlank { ride.assignedDriverId }}$permitSuffix"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else if (status != RideStatus.COMPLETED) {
                    Text(
                        text = tr(
                            "لم يتم قبول الطلب من طرف أي سائق بعد",
                            "Aucun chauffeur assigné",
                            "No driver assigned yet"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (status == RideStatus.CANCELLED) {
                val cancelledByLabel = when (ride.cancelledByRole.uppercase(Locale.US)) {
                    "PASSENGER" -> {
                        val name = ride.cancelledByName.ifBlank { ride.passengerName }
                        tr("ألغاها الراكب: $name", "Annulée par le passager : $name", "Cancelled by passenger: $name")
                    }
                    "DRIVER" -> {
                        val name = ride.cancelledByName.ifBlank { ride.assignedDriverName }
                        tr("ألغاها السائق: $name", "Annulée par le chauffeur : $name", "Cancelled by driver: $name")
                    }
                    "SYSTEM" -> tr(
                        "إلغاء تلقائي من النظام (انتهاء المهلة)",
                        "Annulation automatique (délai expiré)",
                        "Auto-cancelled by system (timeout)"
                    )
                    else -> tr(
                        "الطرف الملغي: غير مسجل",
                        "Annulée par : non spécifié",
                        "Cancelled by: not recorded"
                    )
                }
                val reasonLabel = ride.cancellationReason.ifBlank {
                    tr("لم يُسجّل سبب للإلغاء", "Aucun motif enregistré", "No reason recorded")
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = cancelledByLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = tr("السبب: $reasonLabel", "Motif : $reasonLabel", "Reason: $reasonLabel"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }
    }
}
