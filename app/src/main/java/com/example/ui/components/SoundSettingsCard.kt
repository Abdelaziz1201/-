package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.RideSoundEvent
import com.example.audio.RideSoundManager
import com.example.audio.SoundPreset
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppLanguage
import com.example.i18n.localizedLabel
import com.example.i18n.tr
import com.example.ui.theme.TaxiNadorThemeExtras

@Composable
fun SoundSettingsCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val brand = TaxiNadorThemeExtras.brandColors
    val settings by RideSoundManager.settings.collectAsStateWithLifecycle()

    LaunchedEffect(context) {
        RideSoundManager.ensureLoaded(context)
    }

    var editingEvent by remember { mutableStateOf<RideSoundEvent?>(null) }

    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val event = editingEvent ?: return@rememberLauncherForActivityResult
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val data = result.data ?: return@rememberLauncherForActivityResult
        val pickedUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        } ?: return@rememberLauncherForActivityResult
        val title = runCatching {
            RingtoneManager.getRingtone(context, pickedUri)?.getTitle(context)
        }.getOrNull().orEmpty().ifBlank { "نغمة من الهاتف" }
        RideSoundManager.setCustomSound(context, event, pickedUri, title)
        RideSoundManager.preview(context, event)
    }

    val audioFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val event = editingEvent ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val title = resolveAudioDisplayName(context, uri).ifBlank { "ملف صوتي مخصص" }
        RideSoundManager.setCustomSound(context, event, uri, title)
        RideSoundManager.preview(context, event)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + master toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                        imageVector = if (settings.masterEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                        contentDescription = null,
                        tint = if (settings.masterEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("الأصوات والتنبيهات", "Sons et alertes", "Sounds & alerts"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = tr(
                            "تخصيص أصوات القبول والوصول والإنطلاق والرسائل",
                            "Personnalisez les sons des courses et des messages",
                            "Customize ride status and chat alert sounds"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.masterEnabled,
                    onCheckedChange = { RideSoundManager.setMasterEnabled(context, it) },
                    modifier = Modifier.testTag("sound_master_switch")
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (settings.masterEnabled) 1f else 0.55f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RideSoundEvent.entries.forEachIndexed { index, event ->
                    val cfg = settings.configFor(event)
                    SoundEventRow(
                        event = event,
                        icon = eventIcon(event),
                        currentLabel = cfg.displayLabel,
                        isMuted = cfg.preset == SoundPreset.MUTE,
                        accentColor = when (event) {
                            RideSoundEvent.ACCEPTED -> brand.emeraldOnline
                            RideSoundEvent.ARRIVED -> brand.amberWarm
                            RideSoundEvent.DEPARTURE -> MaterialTheme.colorScheme.primary
                            RideSoundEvent.NEW_MESSAGE -> MaterialTheme.colorScheme.tertiary
                        },
                        onPreview = { RideSoundManager.preview(context, event) },
                        onChangeClick = { editingEvent = event }
                    )
                    if (index < RideSoundEvent.entries.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    }
                }
            }
        }
    }

    val activeEvent = editingEvent
    if (activeEvent != null) {
        val currentCfg = settings.configFor(activeEvent)
        AlertDialog(
            onDismissRequest = { editingEvent = null },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = eventIcon(activeEvent),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    val lang = LocalAppLanguage.current
                    Text(
                        text = lang.tr(
                            "تغيير ${activeEvent.labelAr}",
                            "Modifier : ${activeEvent.localizedLabel(lang)}",
                            "Change ${activeEvent.localizedLabel(lang)}"
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = activeEvent.descriptionAr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    SoundPreset.selectableBuiltIns.forEach { preset ->
                        val selected = currentCfg.preset == preset
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sound_preset_${preset.id}")
                                .clickable {
                                    RideSoundManager.setPreset(context, activeEvent, preset)
                                    RideSoundManager.previewPreset(context, preset, fallback = activeEvent.defaultPreset)
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = preset.labelAr,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                        )
                                        if (preset.isNew) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = tr("جديد", "Nouveau", "New"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = preset.descriptionAr,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (preset != SoundPreset.MUTE) {
                                    IconButton(
                                        onClick = {
                                            RideSoundManager.previewPreset(
                                                context,
                                                preset,
                                                fallback = activeEvent.defaultPreset
                                            )
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.VolumeUp,
                                            contentDescription = "تجربة ${preset.labelAr}",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (currentCfg.preset == SoundPreset.CUSTOM && !currentCfg.customLabel.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "مخصص: ${currentCfg.customLabel}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { RideSoundManager.preview(context, activeEvent) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VolumeUp,
                                        contentDescription = "تجربة النغمة المخصصة",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(2.dp))

                    Text(
                        text = tr(
                            "أو اختر صوتاً من هاتفك:",
                            "Ou choisissez un son sur votre téléphone :",
                            "Or pick a sound from your device:"
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedButton(
                        onClick = {
                            val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, activeEvent.labelAr)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                currentCfg.customUri?.let {
                                    runCatching { Uri.parse(it) }.getOrNull()?.let { uri ->
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, uri)
                                    }
                                }
                            }
                            runCatching { ringtonePickerLauncher.launch(intent) }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("من نغمات إشعارات الهاتف", "Sonneries du téléphone", "From device notifications"))
                    }

                    OutlinedButton(
                        onClick = {
                            runCatching { audioFilePickerLauncher.launch(arrayOf("audio/*")) }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("اختيار ملف صوتي (MP3 / WAV)", "Choisir un fichier audio (MP3 / WAV)", "Pick audio file (MP3 / WAV)"))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { editingEvent = null }) {
                    Text(tr("تم", "OK", "Done"), fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun SoundEventRow(
    event: RideSoundEvent,
    icon: ImageVector,
    currentLabel: String,
    isMuted: Boolean,
    accentColor: androidx.compose.ui.graphics.Color,
    onPreview: () -> Unit,
    onChangeClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accentColor.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            val lang = LocalAppLanguage.current
            Text(
                text = event.localizedLabel(lang),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = currentLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!isMuted) {
            IconButton(
                onClick = onPreview,
                modifier = Modifier.testTag("sound_preview_${event.key}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.VolumeUp,
                    contentDescription = tr("تجربة", "Tester", "Preview"),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        OutlinedButton(
            onClick = onChangeClick,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .height(48.dp)
                .testTag("sound_change_${event.key}")
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(tr("تغيير", "Changer", "Change"), style = MaterialTheme.typography.labelLarge)
        }
    }
}

private fun eventIcon(event: RideSoundEvent): ImageVector = when (event) {
    RideSoundEvent.ACCEPTED -> Icons.Rounded.CheckCircle
    RideSoundEvent.ARRIVED -> Icons.Rounded.DirectionsCar
    RideSoundEvent.DEPARTURE -> Icons.Rounded.Flag
    RideSoundEvent.NEW_MESSAGE -> Icons.Rounded.ChatBubble
}

private fun resolveAudioDisplayName(context: Context, uri: Uri): String = try {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx).orEmpty().substringBeforeLast('.') else ""
            } else ""
        }.orEmpty()
} catch (_: Exception) {
    ""
}
