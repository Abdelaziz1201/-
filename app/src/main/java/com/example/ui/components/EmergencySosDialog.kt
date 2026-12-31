package com.example.ui.components

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.LocalPolice
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.ShareLocation
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.i18n.LocalAppLanguage
import com.example.i18n.tr
import com.example.location.GeoPoint

@Composable
fun EmergencySosDialog(
    driverName: String,
    taxiNumber: String,
    pickupArea: String,
    dropoffArea: String,
    currentLocation: GeoPoint?,
    onDismiss: () -> Unit
) {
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
        val taxiInfo = if (taxiNumber.isNotBlank()) " (#$taxiNumber)" else ""
        val message = lang.tr(
            "طوارئ - سائق طاكسي الناظور: $driverName$taxiInfo\nالمسار: $pickupArea ← $dropoffArea\nموقعي الحالي: $mapsLink",
            "URGENCE - Chauffeur Taxi Nador: $driverName$taxiInfo\nTrajet: $pickupArea → $dropoffArea\nMa position: $mapsLink",
            "EMERGENCY - Taxi Nador Driver: $driverName$taxiInfo\nRoute: $pickupArea → $dropoffArea\nMy location: $mapsLink"
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        val chooserTitle = lang.tr(
            "مشاركة موقع الطوارئ",
            "Partager la position d'urgence",
            "Share emergency location"
        )
        runCatching {
            context.startActivity(Intent.createChooser(sendIntent, chooserTitle))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(22.dp),
        icon = {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(34.dp)
            )
        },
        title = {
            Text(
                text = tr("طوارئ السائق (SOS)", "Urgence Chauffeur (SOS)", "Driver Emergency (SOS)"),
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.error
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = tr(
                        "اختر رقم الطوارئ في المغرب للاتصال الفوري أو شارك موقعك المباشر:",
                        "Choisissez un numéro d'urgence au Maroc ou partagez votre position :",
                        "Choose a Morocco emergency number or share your live location:"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                SosNumberRow(
                    label = tr("الشرطة الوطنية", "Police Nationale", "National Police"),
                    number = "19",
                    icon = Icons.Rounded.LocalPolice,
                    testTag = "sos_dial_police",
                    onClick = { dial("19") }
                )
                SosNumberRow(
                    label = tr("الوقاية المدنية / الإسعاف", "Protection Civile", "Ambulance / Civil Defense"),
                    number = "15",
                    icon = Icons.Rounded.LocalHospital,
                    testTag = "sos_dial_ambulance",
                    onClick = { dial("15") }
                )
                SosNumberRow(
                    label = tr("الدرك الملكي", "Gendarmerie Royale", "Royal Gendarmerie"),
                    number = "177",
                    icon = Icons.Rounded.Shield,
                    testTag = "sos_dial_gendarmerie",
                    onClick = { dial("177") }
                )

                Spacer(modifier = Modifier.height(2.dp))

                Button(
                    onClick = { shareLocation() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sos_share_location_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ShareLocation,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = tr("مشاركة موقعي المباشر", "Partager ma position", "Share Live Location"),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("sos_close_button")
            ) {
                Text(tr("إغلاق", "Fermer", "Close"), fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun SosNumberRow(
    label: String,
    number: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = number,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Rounded.Phone,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
