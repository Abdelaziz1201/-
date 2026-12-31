package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SosAlert
import com.example.data.TaxiType
import com.example.i18n.LocalAppLanguage
import com.example.i18n.localizedLabel
import com.example.i18n.tr
import com.example.location.GeoPoint
import com.example.location.LocationHelper

@Composable
fun SosAlertBanner(
    myActiveSosAlert: SosAlert?,
    colleagueSosAlerts: List<SosAlert>,
    isAlarmPlaying: Boolean,
    userLocation: GeoPoint?,
    onFocusAlertOnMap: (SosAlert) -> Unit,
    onResolveMySos: () -> Unit,
    onSilenceAlarm: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (myActiveSosAlert == null && colleagueSosAlerts.isEmpty()) return

    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val pulseTransition = rememberInfiniteTransition(label = "sos_banner_pulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sos_banner_alpha"
    )

    val emergencyRed = Color(0xFFDC2626)
    val safeGreen = Color(0xFF059669)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (myActiveSosAlert != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = emergencyRed.copy(alpha = 0.88f + pulse * 0.12f),
                border = BorderStroke(2.dp, Color.White.copy(alpha = 0.4f + pulse * 0.6f)),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("my_active_sos_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr(
                                "نداء الطوارئ SOS نشط الآن!",
                                "Alerte SOS active !",
                                "SOS distress alert active!"
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = tr(
                                "يُرسل موقعك المباشر لزملائك من نفس الصنف مع صوت إنذار.",
                                "Votre position GPS est envoyée aux chauffeurs de votre classe.",
                                "Your live GPS is alerting same-class drivers with an alarm."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = onResolveMySos,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = safeGreen,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("sos_banner_resolve_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = tr("أنا بأمان", "Je suis sûr", "I'm safe"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }

        colleagueSosAlerts.take(3).forEach { alert ->
            val distanceKm = userLocation?.let {
                LocationHelper.distanceKm(it.latitude, it.longitude, alert.lat, alert.lng)
            }
            val taxiLabel = if (alert.taxiNumber.isNotBlank()) " #${alert.taxiNumber}" else ""
            val classLabel = TaxiType.safeValueOf(alert.taxiType).localizedLabel(lang)
            val coordsText = "${"%.5f".format(alert.lat)}, ${"%.5f".format(alert.lng)}"
            val whereText = buildString {
                if (alert.area.isNotBlank()) {
                    append(alert.area)
                    append(" • ")
                }
                append(coordsText)
                if (distanceKm != null) {
                    append(" • ")
                    append("${"%.1f".format(distanceKm)} km")
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF7F1D1D).copy(alpha = 0.90f + pulse * 0.10f),
                border = BorderStroke(2.dp, emergencyRed.copy(alpha = 0.55f + pulse * 0.45f)),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("colleague_sos_banner_${alert.driverId}")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = if (pulse > 0.5f) Color(0xFFFDE047) else Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr(
                                    "🚨 زميلك ${alert.driverName}$taxiLabel في خطر!",
                                    "🚨 Collègue ${alert.driverName}$taxiLabel en danger !",
                                    "🚨 Colleague ${alert.driverName}$taxiLabel needs help!"
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$classLabel • $whereText",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.92f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (alert.note.isNotBlank()) {
                                Text(
                                    text = tr(
                                        "السبب: ${alert.note}",
                                        "Motif : ${alert.note}",
                                        "Reason: ${alert.note}"
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFDE047),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onFocusAlertOnMap(alert) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = emergencyRed
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("sos_focus_map_button_${alert.driverId}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = tr("على الخريطة", "Sur carte", "Show map"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                val label = Uri.encode("SOS ${alert.driverName}$taxiLabel")
                                val uri = Uri.parse("geo:${alert.lat},${alert.lng}?q=${alert.lat},${alert.lng}($label)")
                                val intent = Intent(Intent.ACTION_VIEW, uri)
                                runCatching { context.startActivity(intent) }
                            },
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("sos_directions_button_${alert.driverId}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Directions,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = tr("الاتجاهات", "Itinéraire", "Directions"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }

                        if (isAlarmPlaying) {
                            OutlinedButton(
                                onClick = onSilenceAlarm,
                                border = BorderStroke(1.dp, Color(0xFFFDE047)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("sos_silence_alarm_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsOff,
                                    contentDescription = tr("كتم صوت الإنذار", "Couper l'alarme", "Mute alarm"),
                                    tint = Color(0xFFFDE047),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
