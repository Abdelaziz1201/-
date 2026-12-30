package com.example.ui.components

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.AdminBroadcast
import com.example.data.AppReleaseConfig
import com.example.data.BroadcastAudience
import com.example.data.BroadcastType
import com.example.ui.theme.TaxiNadorThemeExtras

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminUpdateCenter(
    currentRelease: AppReleaseConfig?,
    currentBroadcast: AdminBroadcast?,
    isBusy: Boolean,
    onPublishBroadcast: (
        title: String,
        message: String,
        audience: BroadcastAudience,
        type: BroadcastType,
        actionUrl: String,
        actionLabel: String
    ) -> Unit,
    onClearBroadcast: () -> Unit,
    onPublishRelease: (
        latestVersionCode: Long,
        latestVersionName: String,
        title: String,
        releaseNotes: String,
        updateUrl: String,
        forceUpdate: Boolean
    ) -> Unit,
    onClearRelease: () -> Unit
) {
    val brand = TaxiNadorThemeExtras.brandColors

    // Broadcast form state
    var bcTitle by remember { mutableStateOf("") }
    var bcMessage by remember { mutableStateOf("") }
    var bcAudience by remember { mutableStateOf(BroadcastAudience.ALL) }
    var bcType by remember { mutableStateOf(BroadcastType.UPDATE) }
    var bcUrl by remember { mutableStateOf("") }
    var bcLabel by remember { mutableStateOf("") }

    // Release form state
    var relCodeText by remember { mutableStateOf((BuildConfig.VERSION_CODE + 1).toString()) }
    var relName by remember { mutableStateOf("") }
    var relTitle by remember { mutableStateOf("تحديث جديد متوفر لطاكسي الناظور") }
    var relNotes by remember { mutableStateOf("") }
    var relUrl by remember { mutableStateOf("") }
    var relForce by remember { mutableStateOf(false) }

    LaunchedEffect(currentRelease) {
        if (currentRelease != null) {
            relCodeText = currentRelease.latestVersionCode.toString()
            relName = currentRelease.latestVersionName
            relTitle = currentRelease.title
            relNotes = currentRelease.releaseNotes
            relUrl = currentRelease.updateUrl
            relForce = currentRelease.forceUpdate
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Card 1: Instant Broadcast Notification / Live Update Announcement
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(brand.emeraldOnline.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Campaign,
                            contentDescription = null,
                            tint = brand.emeraldOnline,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "إرسال إشعار مباشر للمستخدمين",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "يظهر فوراً داخل تطبيقات السائقين والركاب مع صوت تنبيه",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (currentBroadcast != null && currentBroadcast.active) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = brand.emeraldOnline.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, brand.emeraldOnline.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "نشط حالياً (${BroadcastAudience.safeValueOf(currentBroadcast.targetAudience).labelAr})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = brand.emeraldOnline,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = currentBroadcast.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedButton(
                                onClick = onClearBroadcast,
                                enabled = !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("admin_clear_broadcast_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("إيقاف", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                Text("الفئة المستهدفة:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BroadcastAudience.entries.forEach { option ->
                        FilterChip(
                            selected = bcAudience == option,
                            onClick = { bcAudience = option },
                            label = { Text(option.labelAr) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }

                Text("نوع الرسالة:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BroadcastType.entries.forEach { option ->
                        FilterChip(
                            selected = bcType == option,
                            onClick = { bcType = option },
                            label = { Text(option.labelAr) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = bcTitle,
                    onValueChange = { if (it.length <= 80) bcTitle = it },
                    label = { Text("عنوان الإشعار") },
                    placeholder = { Text("مثال: تم تحديث الخريطة وإضافة أصوات جديدة") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_broadcast_title_input")
                )

                OutlinedTextField(
                    value = bcMessage,
                    onValueChange = { if (it.length <= 600) bcMessage = it },
                    label = { Text("نص التحديث أو الرسالة") },
                    placeholder = { Text("اكتب تفاصيل التحديث الذي سيصل للمستخدمين...") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_broadcast_message_input")
                )

                OutlinedTextField(
                    value = bcUrl,
                    onValueChange = { if (it.length <= 300) bcUrl = it },
                    label = { Text("رابط اختياري (يجب أن يبدأ بـ https://)") },
                    leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (bcUrl.isNotBlank()) {
                    OutlinedTextField(
                        value = bcLabel,
                        onValueChange = { if (it.length <= 40) bcLabel = it },
                        label = { Text("نص زر الرابط (مثال: تحميل التحديث)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                val canSendBroadcast = !isBusy && bcTitle.trim().isNotEmpty() && bcMessage.trim().isNotEmpty()
                Button(
                    onClick = {
                        onPublishBroadcast(bcTitle, bcMessage, bcAudience, bcType, bcUrl, bcLabel)
                        bcTitle = ""
                        bcMessage = ""
                        bcUrl = ""
                        bcLabel = ""
                    },
                    enabled = canSendBroadcast,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = brand.emeraldOnline,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("admin_send_broadcast_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("إرسال فوري لجميع المستهدفين", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Card 2: Publish New App Version Update Prompt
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "نشر إصدار جديد للتطبيق",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "النسخة المثبتة الآن: ${BuildConfig.VERSION_NAME} (كود ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = relCodeText,
                        onValueChange = { relCodeText = it.filter(Char::isDigit).take(5) },
                        label = { Text("كود الإصدار") },
                        placeholder = { Text("6") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = relName,
                        onValueChange = { if (it.length <= 24) relName = it },
                        label = { Text("رقم النسخة") },
                        placeholder = { Text("5.1") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = relTitle,
                    onValueChange = { if (it.length <= 80) relTitle = it },
                    label = { Text("عنوان التحديث") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = relNotes,
                    onValueChange = { if (it.length <= 600) relNotes = it },
                    label = { Text("الجديد في هذا الإصدار") },
                    placeholder = { Text("• تحسين سرعة الخريطة\n• إصلاحات عامة") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_release_notes_input")
                )

                OutlinedTextField(
                    value = relUrl,
                    onValueChange = { if (it.length <= 300) relUrl = it },
                    label = { Text("رابط التحديث (https:// GitHub أو الموقع)") },
                    leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "تحديث إجباري",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "يمنع إغلاق نافذة التحديث على الإصدارات الأقدم",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = relForce,
                        onCheckedChange = { relForce = it },
                        modifier = Modifier.testTag("admin_force_update_switch")
                    )
                }

                val parsedCode = relCodeText.toLongOrNull() ?: 0L
                val canPublishRelease = !isBusy &&
                    parsedCode >= 1L &&
                    relName.trim().isNotEmpty() &&
                    relTitle.trim().isNotEmpty() &&
                    relNotes.trim().isNotEmpty()

                Button(
                    onClick = {
                        onPublishRelease(parsedCode, relName, relTitle, relNotes, relUrl, relForce)
                    },
                    enabled = canPublishRelease,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("admin_publish_release_button")
                ) {
                    Icon(Icons.Rounded.RocketLaunch, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("نشر إشعار الإصدار الآن", fontWeight = FontWeight.Bold)
                }

                if (currentRelease != null) {
                    OutlinedButton(
                        onClick = onClearRelease,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_clear_release_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "إلغاء إشعار الإصدار المنشور (${currentRelease.latestVersionName})",
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
