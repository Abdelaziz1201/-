package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

enum class RideSoundEvent(
    val key: String,
    val labelAr: String,
    val descriptionAr: String,
    val defaultPreset: SoundPreset
) {
    ACCEPTED(
        key = "accepted",
        labelAr = "صوت قبول الطلب",
        descriptionAr = "يُشغَّل عند قبول السائق لطلب الرحلة أو قبول عرضك",
        defaultPreset = SoundPreset.CLASSIC
    ),
    ARRIVED(
        key = "arrived",
        labelAr = "صوت الوصول",
        descriptionAr = "يُشغَّل عند وصول سيارة الأجرة إلى نقطة الانطلاق",
        defaultPreset = SoundPreset.URGENT
    ),
    DEPARTURE(
        key = "departure",
        labelAr = "صوت الإنطلاق",
        descriptionAr = "يُشغَّل عند بدء الرحلة والإنطلاق نحو الوجهة",
        defaultPreset = SoundPreset.BRIGHT
    )
}

enum class SoundPreset(val id: String, val labelAr: String) {
    CLASSIC("classic", "كلاسيكي لطيف"),
    BRIGHT("bright", "مشرق واضح"),
    URGENT("urgent", "تنبيه قوي للشارع"),
    MELODY("melody", "نغمة هادئة"),
    SYSTEM_NOTIFICATION("system", "إشعار الهاتف الافتراضي"),
    MUTE("mute", "صامت (بدون صوت)"),
    CUSTOM("custom", "نغمة مخصصة من الهاتف");

    companion object {
        val selectableBuiltIns: List<SoundPreset> = listOf(
            CLASSIC,
            BRIGHT,
            URGENT,
            MELODY,
            SYSTEM_NOTIFICATION,
            MUTE
        )

        fun fromId(raw: String?, fallback: SoundPreset): SoundPreset =
            entries.firstOrNull { it.id == raw } ?: fallback
    }
}

data class EventSoundConfig(
    val preset: SoundPreset,
    val customUri: String? = null,
    val customLabel: String? = null
) {
    val displayLabel: String
        get() = if (preset == SoundPreset.CUSTOM && !customLabel.isNullOrBlank()) {
            customLabel
        } else {
            preset.labelAr
        }
}

data class RideSoundSettings(
    val masterEnabled: Boolean = true,
    val configs: Map<RideSoundEvent, EventSoundConfig> = RideSoundEvent.entries.associateWith {
        EventSoundConfig(preset = it.defaultPreset)
    }
) {
    fun configFor(event: RideSoundEvent): EventSoundConfig =
        configs[event] ?: EventSoundConfig(preset = event.defaultPreset)
}

object RideSoundManager {
    private const val TAG = "RideSoundManager"
    private const val PREFS_NAME = "taxi_nador_sound_prefs"
    private const val KEY_MASTER_ENABLED = "sounds_enabled"
    private const val SAMPLE_RATE = 24000

    private val _settings = MutableStateFlow(RideSoundSettings())
    val settings: StateFlow<RideSoundSettings> = _settings.asStateFlow()

    @Volatile
    private var loaded = false

    @Volatile
    private var activeMediaPlayer: MediaPlayer? = null

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun ensureLoaded(context: Context): RideSoundSettings {
        if (loaded) return _settings.value
        val sp = prefs(context)
        val master = sp.getBoolean(KEY_MASTER_ENABLED, true)
        val configs = RideSoundEvent.entries.associateWith { event ->
            val preset = SoundPreset.fromId(
                sp.getString("preset_${event.key}", event.defaultPreset.id),
                event.defaultPreset
            )
            val uri = sp.getString("custom_uri_${event.key}", null)
            val label = sp.getString("custom_label_${event.key}", null)
            EventSoundConfig(
                preset = if (preset == SoundPreset.CUSTOM && uri.isNullOrBlank()) event.defaultPreset else preset,
                customUri = uri,
                customLabel = label
            )
        }
        val next = RideSoundSettings(masterEnabled = master, configs = configs)
        _settings.value = next
        loaded = true
        return next
    }

    fun setMasterEnabled(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        prefs(context).edit().putBoolean(KEY_MASTER_ENABLED, enabled).apply()
        _settings.value = _settings.value.copy(masterEnabled = enabled)
    }

    fun setPreset(context: Context, event: RideSoundEvent, preset: SoundPreset) {
        ensureLoaded(context)
        prefs(context).edit()
            .putString("preset_${event.key}", preset.id)
            .apply()
        val updated = _settings.value.configs.toMutableMap()
        val existing = updated[event] ?: EventSoundConfig(event.defaultPreset)
        updated[event] = existing.copy(preset = preset)
        _settings.value = _settings.value.copy(configs = updated)
    }

    fun setCustomSound(context: Context, event: RideSoundEvent, uri: Uri, label: String) {
        ensureLoaded(context)
        val cleanLabel = label.trim().ifBlank { "نغمة مخصصة" }.take(40)
        prefs(context).edit()
            .putString("preset_${event.key}", SoundPreset.CUSTOM.id)
            .putString("custom_uri_${event.key}", uri.toString())
            .putString("custom_label_${event.key}", cleanLabel)
            .apply()
        val updated = _settings.value.configs.toMutableMap()
        updated[event] = EventSoundConfig(
            preset = SoundPreset.CUSTOM,
            customUri = uri.toString(),
            customLabel = cleanLabel
        )
        _settings.value = _settings.value.copy(configs = updated)
    }

    fun play(context: Context, event: RideSoundEvent) {
        val current = ensureLoaded(context)
        if (!current.masterEnabled) return
        val cfg = current.configFor(event)
        if (cfg.preset == SoundPreset.MUTE) return
        playConfig(context.applicationContext, cfg, event.defaultPreset)
    }

    fun preview(context: Context, event: RideSoundEvent) {
        val current = ensureLoaded(context)
        val cfg = current.configFor(event)
        if (cfg.preset == SoundPreset.MUTE) return
        playConfig(context.applicationContext, cfg, event.defaultPreset)
    }

    fun previewPreset(
        context: Context,
        preset: SoundPreset,
        customUri: String? = null,
        fallback: SoundPreset = SoundPreset.CLASSIC
    ) {
        if (preset == SoundPreset.MUTE) return
        playConfig(
            context.applicationContext,
            EventSoundConfig(preset = preset, customUri = customUri),
            fallback
        )
    }

    private fun playConfig(appContext: Context, cfg: EventSoundConfig, fallback: SoundPreset) {
        Thread {
            try {
                when (cfg.preset) {
                    SoundPreset.MUTE -> Unit
                    SoundPreset.SYSTEM_NOTIFICATION -> {
                        val played = playSystemNotification(appContext)
                        if (!played) playSynthesized(SoundPreset.CLASSIC)
                    }
                    SoundPreset.CUSTOM -> {
                        val uri = cfg.customUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
                        val played = uri != null && playCustomUri(appContext, uri)
                        if (!played) playSynthesized(fallback.takeIf { it != SoundPreset.CUSTOM && it != SoundPreset.MUTE } ?: SoundPreset.CLASSIC)
                    }
                    SoundPreset.CLASSIC, SoundPreset.BRIGHT, SoundPreset.URGENT, SoundPreset.MELODY -> {
                        playSynthesized(cfg.preset)
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Sound playback failed", t)
                playFallbackTone()
            }
        }.start()
    }

    private fun playSystemNotification(context: Context): Boolean = try {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return false
        val ringtone = RingtoneManager.getRingtone(context, uri) ?: return false
        ringtone.audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        ringtone.play()
        true
    } catch (t: Throwable) {
        Log.w(TAG, "System notification tone failed", t)
        false
    }

    private fun playCustomUri(context: Context, uri: Uri): Boolean {
        return try {
            stopActiveMediaPlayer()
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(context, uri)
                setOnCompletionListener { mp ->
                    runCatching { mp.release() }
                    if (activeMediaPlayer === mp) activeMediaPlayer = null
                }
                setOnErrorListener { mp, _, _ ->
                    runCatching { mp.release() }
                    if (activeMediaPlayer === mp) activeMediaPlayer = null
                    true
                }
                prepare()
                start()
            }
            activeMediaPlayer = player
            true
        } catch (t: Throwable) {
            Log.w(TAG, "MediaPlayer failed for custom URI, trying RingtoneManager", t)
            try {
                val ringtone = RingtoneManager.getRingtone(context, uri) ?: return false
                ringtone.audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                ringtone.play()
                true
            } catch (inner: Throwable) {
                Log.w(TAG, "RingtoneManager failed for custom URI", inner)
                false
            }
        }
    }

    private fun stopActiveMediaPlayer() {
        val old = activeMediaPlayer
        activeMediaPlayer = null
        if (old != null) {
            runCatching {
                if (old.isPlaying) old.stop()
                old.release()
            }
        }
    }

    private fun playSynthesized(preset: SoundPreset) {
        val notes: List<ToneNote> = when (preset) {
            SoundPreset.CLASSIC -> listOf(
                ToneNote(587.33, 140, 0, 0.72),   // D5
                ToneNote(880.00, 260, 120, 0.80)  // A5
            )
            SoundPreset.BRIGHT -> listOf(
                ToneNote(523.25, 110, 0, 0.65),   // C5
                ToneNote(659.25, 110, 95, 0.72),  // E5
                ToneNote(783.99, 130, 190, 0.78), // G5
                ToneNote(1046.50, 260, 290, 0.82) // C6
            )
            SoundPreset.URGENT -> listOf(
                ToneNote(987.77, 130, 0, 0.88),   // B5
                ToneNote(1318.51, 150, 120, 0.90),// E6
                ToneNote(987.77, 130, 310, 0.88), // B5
                ToneNote(1318.51, 220, 430, 0.92) // E6
            )
            SoundPreset.MELODY -> listOf(
                ToneNote(440.00, 220, 0, 0.58),   // A4
                ToneNote(554.37, 220, 170, 0.62), // C#5
                ToneNote(659.25, 320, 340, 0.66)  // E5
            )
            else -> listOf(
                ToneNote(587.33, 150, 0, 0.72),
                ToneNote(880.00, 240, 130, 0.78)
            )
        }

        val totalMs = notes.maxOf { it.startMs + it.durationMs } + 40
        val totalSamples = (SAMPLE_RATE * totalMs) / 1000
        val mix = DoubleArray(totalSamples)

        for (note in notes) {
            val startIdx = (SAMPLE_RATE * note.startMs) / 1000
            val count = (SAMPLE_RATE * note.durationMs) / 1000
            val fadeInSamples = min(count / 8, (SAMPLE_RATE * 12) / 1000).coerceAtLeast(1)
            val fadeOutSamples = min(count / 2, (SAMPLE_RATE * 110) / 1000).coerceAtLeast(1)
            for (i in 0 until count) {
                val idx = startIdx + i
                if (idx >= totalSamples) break
                val t = i.toDouble() / SAMPLE_RATE
                val attack = if (i < fadeInSamples) i.toDouble() / fadeInSamples else 1.0
                val release = if (i >= count - fadeOutSamples) {
                    (count - i).toDouble() / fadeOutSamples
                } else 1.0
                val env = attack * release
                // Warm fundamental + gentle 2nd harmonic
                val wave = 0.80 * sin(2.0 * PI * note.freqHz * t) +
                    0.20 * sin(2.0 * PI * note.freqHz * 2.0 * t)
                mix[idx] += wave * env * note.gain
            }
        }

        val pcm = ShortArray(totalSamples) { i ->
            (mix[i].coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }

        val bufferSizeBytes = pcm.size * 2
        val audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(bufferSizeBytes)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        try {
            audioTrack.write(pcm, 0, pcm.size)
            audioTrack.play()
            Thread.sleep(totalMs.toLong() + 120L)
        } finally {
            runCatching {
                audioTrack.stop()
                audioTrack.release()
            }
        }
    }

    private fun playFallbackTone() {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
            tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 220)
            Thread.sleep(280L)
            tg.release()
        }
    }

    private data class ToneNote(
        val freqHz: Double,
        val durationMs: Int,
        val startMs: Int,
        val gain: Double
    )
}
