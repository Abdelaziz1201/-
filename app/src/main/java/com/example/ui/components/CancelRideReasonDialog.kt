package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.UserRole
import com.example.i18n.tr

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CancelRideReasonDialog(
    role: UserRole,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmCancel: (reason: String) -> Unit
) {
    val presets = remember(role) {
        if (role == UserRole.DRIVER) {
            listOf(
                "الراكب لم يرد / لم يظهر",
                "الازدحام أو تعذر الوصول للموقع",
                "عطل طارئ بالسيارة",
                "طلب الراكب الإلغاء",
                "بعد المسافة عن نقطة الانطلاق"
            )
        } else {
            listOf(
                "تأخر السائق",
                "غيرت وجهتي / لم أعد بحاجة لرحلة",
                "السعر غير مناسب",
                "انتظار طويل دون عروض",
                "وجدت وسيلة نقل أخرى"
            )
        }
    }

    var selectedPreset by remember(role) { mutableStateOf("") }
    var customReason by remember(role) { mutableStateOf("") }

    val effectiveReason = remember(selectedPreset, customReason) {
        val custom = customReason.trim()
        when {
            custom.isNotEmpty() && selectedPreset.isNotEmpty() -> "$selectedPreset — $custom"
            custom.isNotEmpty() -> custom
            else -> selectedPreset
        }.take(250)
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = {
            Text(
                text = tr("سبب إلغاء الرحلة", "Motif d'annulation", "Cancellation reason"),
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = tr(
                        "يرجى اختيار أو كتابة سبب الإلغاء لتسجيله بوضوح:",
                        "Veuillez choisir ou saisir le motif de l'annulation :",
                        "Please select or enter the reason for cancellation:"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    presets.forEach { preset ->
                        val isSelected = selectedPreset == preset
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedPreset = if (isSelected) "" else preset
                            },
                            label = {
                                Text(preset, style = MaterialTheme.typography.labelSmall)
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = customReason,
                    onValueChange = { if (it.length <= 180) customReason = it },
                    label = {
                        Text(tr("سبب آخر أو تفاصيل إضافية", "Autre motif / détails", "Other reason / details"))
                    },
                    placeholder = {
                        Text(tr("اكتب سبب الإلغاء هنا...", "Écrivez le motif...", "Write reason here..."))
                    },
                    shape = RoundedCornerShape(12.dp),
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cancel_ride_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmCancel(effectiveReason) },
                enabled = !isBusy && effectiveReason.trim().length >= 3,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_cancel_ride_reason_button")
            ) {
                Text(
                    text = tr("تأكيد الإلغاء", "Confirmer l'annulation", "Confirm cancellation"),
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(tr("تراجع", "Retour", "Back"))
            }
        }
    )
}
