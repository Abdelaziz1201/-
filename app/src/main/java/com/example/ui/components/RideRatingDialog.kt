package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.RideRequest
import com.example.i18n.tr

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RideRatingDialog(
    ride: RideRequest,
    isBusy: Boolean,
    onSubmit: (stars: Int, comment: String) -> Unit,
    onDismiss: () -> Unit
) {
    var stars by remember(ride.id) { mutableIntStateOf(5) }
    var comment by remember(ride.id) { mutableStateOf("") }
    var selectedTag by remember(ride.id) { mutableStateOf<String?>(null) }

    val quickTags = listOf(
        tr("سائق محترم", "Chauffeur respectueux", "Respectful driver"),
        tr("قيادة آمنة", "Conduite sûre", "Safe driving"),
        tr("سيارة نظيفة", "Voiture propre", "Clean taxi"),
        tr("وصول سريع", "Arrivée rapide", "Fast pickup")
    )

    val starColor = Color(0xFFF59E0B)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                text = tr("قيّم رحلتك", "Évaluez votre course", "Rate Your Ride"),
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = tr(
                        "السائق: ${ride.assignedDriverName.ifBlank { "طاكسي الناظور" }}",
                        "Chauffeur : ${ride.assignedDriverName.ifBlank { "Taxi Nador" }}",
                        "Driver: ${ride.assignedDriverName.ifBlank { "Taxi Nador" }}"
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${ride.pickupArea} → ${ride.dropoffArea}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    (1..5).forEach { idx ->
                        IconButton(
                            onClick = { stars = idx },
                            modifier = Modifier.testTag("rating_star_$idx")
                        ) {
                            Icon(
                                imageVector = if (idx <= stars) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = "$idx",
                                tint = if (idx <= stars) starColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    quickTags.forEach { tag ->
                        FilterChip(
                            selected = selectedTag == tag,
                            onClick = {
                                val nextTag = if (selectedTag == tag) null else tag
                                selectedTag = nextTag
                                if (comment.isBlank() && nextTag != null) {
                                    comment = nextTag
                                }
                            },
                            label = {
                                Text(tag, style = MaterialTheme.typography.labelMedium)
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it.take(300) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rating_comment_input"),
                    label = {
                        Text(tr("ملاحظة اختيارية", "Commentaire optionnel", "Optional comment"))
                    },
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalComment = comment.trim().ifBlank { selectedTag.orEmpty() }
                    onSubmit(stars, finalComment)
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("submit_rating_button")
            ) {
                Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(tr("إرسال التقييم", "Envoyer", "Submit Rating"), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("dismiss_rating_button")
            ) {
                Text(tr("لاحقاً", "Plus tard", "Later"))
            }
        }
    )
}
