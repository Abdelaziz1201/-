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
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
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
        defaultPreset = SoundPreset.DOUBLE_BELL
    ),
    DEPARTURE(
        key = "departure",
        labelAr = "صوت الإنطلاق",
        descriptionAr = "يُشغَّل عند بدء الرحلة والإنطلاق نحو الوجهة",
        defaultPreset = SoundPreset.BRIGHT
    ),
    NEW_MESSAGE(
        key = "new_message",
        labelAr = "صوت رسائل المحادثة",
        descriptionAr = "يُشغَّل عند وصول رسالة جديدة في المحادثة المباشرة",
        defaultPreset = SoundPreset.SOFT_POP
    )
}

enum class SoundPreset(
    val id: String,
    val labelAr: String,
    val descriptionAr: String,
    val isNew: Boolean = false
) {
    CLASSIC("classic", "كلاسيكي لطيف", "نغمتان ناعمتان واضحتان"),
    BRIGHT("bright", "مشرق واضح", "سلم صاعد حيوي"),
    URGENT("urgent", "تنبيه قوي للشارع", "رنين مزدوج عالي الوضوح"),
    MELODY("melody", "نغمة هادئة", "وتر دافئ ومريح للأذن"),
    TAXI_HORN("taxi_horn", "بوق طاكسي خفيف", "نفختان خفيفتان ومميزتان للطاكسي", isNew = true),
    DOUBLE_BELL("double_bell", "جرس الاستقبال", "رنة جرس معدنية مزدوجة لامعة", isNew = true),
    ORIENTAL_CHIME("oriental", "نغمة شرقية دافئة", "لحن مميز بمقام شرقي هادئ", isNew = true),
    MARIMBA("marimba", "ماريمبا إيقاعية", "نقرات خشبية حيوية متتابعة", isNew = true),
    CRYSTAL("crystal", "قطرات الكريستال", "رنين زجاجي نقي ومتلألئ", isNew = true),
    RADAR_PING("radar_ping", "نبضة رادار", "إشارة تنبيه عصرية وسريعة", isNew = true),
    SOFT_POP("soft_pop", "إشعار ناعم قصير", "نقرتان هادئتان وسريعتان", isNew = true),
    ROYAL_FANFARE("fanfare", "نغمة ترحيب مميزة", "تتابع احتفالي عند القبول", isNew = true),
    SYSTEM_NOTIFICATION("system", "إشعار الهاتف الافتراضي", "استخدام نغمة النظام"),
    MUTE("mute", "صامت (بدون صوت)", "إيقاف صوت هذا التنبيه"),
    CUSTOM("custom", "نغمة مخصصة من الهاتف", "ملف صوتي أو نغمة خارجية");

    companion object {
        val selectableBuiltIns: List<SoundPreset> = listOf(
            CLASSIC,
            BRIGHT,
            URGENT,
            MELODY,
            TAXI_HORN,
            DOUBLE_BELL,
            ORIENTAL_CHIME,
            MARIMBA,
            CRYSTAL,
            RADAR_PING,
            SOFT_POP,
            ROYAL_FANFARE,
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

    @Volatile
    private var activeAudioTrack: AudioTrack? = null

    private val playbackCounter = AtomicInteger(0)

    private val _isSosAlarmPlaying = MutableStateFlow(false)
    val isSosAlarmPlaying: StateFlow<Boolean> = _isSosAlarmPlaying.asStateFlow()

    @Volatile
    private var sosAudioTrack: AudioTrack? = null

    private val sosAlarmCounter = AtomicInteger(0)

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
        val token = playbackCounter.incrementAndGet()
        Thread {
            try {
                stopActivePlayers()
                if (playbackCounter.get() != token) return@Thread
                when (cfg.preset) {
                    SoundPreset.MUTE -> Unit
                    SoundPreset.SYSTEM_NOTIFICATION -> {
                        val played = playSystemNotification(appContext)
                        if (!played && playbackCounter.get() == token) {
                            playSynthesized(SoundPreset.CLASSIC, token)
                        }
                    }
                    SoundPreset.CUSTOM -> {
                        val uri = cfg.customUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
                        val played = uri != null && playCustomUri(appContext, uri)
                        if (!played && playbackCounter.get() == token) {
                            val safeFallback = fallback
                                .takeIf { it != SoundPreset.CUSTOM && it != SoundPreset.MUTE }
                                ?: SoundPreset.CLASSIC
                            playSynthesized(safeFallback, token)
                        }
                    }
                    else -> playSynthesized(cfg.preset, token)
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

    private fun stopActivePlayers() {
        stopActiveMediaPlayer()
        val oldTrack = activeAudioTrack
        activeAudioTrack = null
        if (oldTrack != null) {
            runCatching {
                if (oldTrack.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    oldTrack.stop()
                }
                oldTrack.release()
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

    private fun playSynthesized(preset: SoundPreset, token: Int) {
        val notes: List<ToneNote> = when (preset) {
            SoundPreset.CLASSIC -> listOf(
                ToneNote(587.33, 150, 0, 0.72, voice = ToneVoice.WARM),
                ToneNote(880.00, 270, 125, 0.80, voice = ToneVoice.WARM)
            )
            SoundPreset.BRIGHT -> listOf(
                ToneNote(523.25, 115, 0, 0.65, voice = ToneVoice.WARM),
                ToneNote(659.25, 115, 95, 0.72, voice = ToneVoice.WARM),
                ToneNote(783.99, 130, 190, 0.78, voice = ToneVoice.WARM),
                ToneNote(1046.50, 270, 290, 0.82, voice = ToneVoice.WARM)
            )
            SoundPreset.URGENT -> listOf(
                ToneNote(987.77, 130, 0, 0.88, voice = ToneVoice.WARM),
                ToneNote(1318.51, 150, 120, 0.90, voice = ToneVoice.WARM),
                ToneNote(987.77, 130, 310, 0.88, voice = ToneVoice.WARM),
                ToneNote(1318.51, 220, 430, 0.92, voice = ToneVoice.WARM)
            )
            SoundPreset.MELODY -> listOf(
                ToneNote(440.00, 230, 0, 0.58, voice = ToneVoice.WARM),
                ToneNote(554.37, 230, 170, 0.62, voice = ToneVoice.WARM),
                ToneNote(659.25, 340, 340, 0.66, voice = ToneVoice.WARM)
            )
            SoundPreset.TAXI_HORN -> listOf(
                // Friendly double-toot dual-tone horn (F4 + A4)
                ToneNote(349.23, 120, 0, 0.44, voice = ToneVoice.HORN),
                ToneNote(440.00, 120, 0, 0.36, voice = ToneVoice.HORN),
                ToneNote(349.23, 155, 165, 0.46, voice = ToneVoice.HORN),
                ToneNote(440.00, 155, 165, 0.38, voice = ToneVoice.HORN)
            )
            SoundPreset.DOUBLE_BELL -> listOf(
                // Bright reception bell ding-ding
                ToneNote(1174.66, 360, 0, 0.62, voice = ToneVoice.BELL),
                ToneNote(1567.98, 460, 190, 0.64, voice = ToneVoice.BELL)
            )
            SoundPreset.ORIENTAL_CHIME -> listOf(
                // Hijaz-flavored motif: D5 - Eb5 - F#5 - G5 - A5
                ToneNote(587.33, 180, 0, 0.66, voice = ToneVoice.PLUCK),
                ToneNote(622.25, 160, 125, 0.64, voice = ToneVoice.PLUCK),
                ToneNote(739.99, 210, 235, 0.72, voice = ToneVoice.PLUCK),
                ToneNote(783.99, 170, 385, 0.68, voice = ToneVoice.PLUCK),
                ToneNote(880.00, 380, 505, 0.74, voice = ToneVoice.PLUCK)
            )
            SoundPreset.MARIMBA -> listOf(
                ToneNote(523.25, 150, 0, 0.74, voice = ToneVoice.MARIMBA),
                ToneNote(659.25, 150, 85, 0.74, voice = ToneVoice.MARIMBA),
                ToneNote(783.99, 150, 170, 0.78, voice = ToneVoice.MARIMBA),
                ToneNote(659.25, 150, 255, 0.70, voice = ToneVoice.MARIMBA),
                ToneNote(1046.50, 240, 340, 0.80, voice = ToneVoice.MARIMBA)
            )
            SoundPreset.CRYSTAL -> listOf(
                ToneNote(1318.51, 320, 0, 0.50, voice = ToneVoice.CRYSTAL),
                ToneNote(987.77, 300, 95, 0.44, voice = ToneVoice.CRYSTAL),
                ToneNote(1661.22, 360, 190, 0.52, voice = ToneVoice.CRYSTAL),
                ToneNote(1318.51, 440, 300, 0.48, voice = ToneVoice.CRYSTAL)
            )
            SoundPreset.RADAR_PING -> listOf(
                ToneNote(680.00, 190, 0, 0.74, endFreqHz = 1180.0, voice = ToneVoice.SWEEP),
                ToneNote(680.00, 210, 220, 0.40, endFreqHz = 1180.0, voice = ToneVoice.SWEEP)
            )
            SoundPreset.SOFT_POP -> listOf(
                ToneNote(420.00, 75, 0, 0.68, endFreqHz = 780.0, voice = ToneVoice.POP),
                ToneNote(560.00, 95, 95, 0.74, endFreqHz = 980.0, voice = ToneVoice.POP)
            )
            SoundPreset.ROYAL_FANFARE -> listOf(
                ToneNote(392.00, 140, 0, 0.55, voice = ToneVoice.HORN),
                ToneNote(523.25, 140, 125, 0.60, voice = ToneVoice.HORN),
                ToneNote(659.25, 140, 250, 0.62, voice = ToneVoice.HORN),
                ToneNote(783.99, 430, 375, 0.54, voice = ToneVoice.WARM),
                ToneNote(523.25, 430, 375, 0.34, voice = ToneVoice.WARM),
                ToneNote(659.25, 430, 375, 0.34, voice = ToneVoice.WARM)
            )
            else -> listOf(
                ToneNote(587.33, 150, 0, 0.72, voice = ToneVoice.WARM),
                ToneNote(880.00, 240, 130, 0.78, voice = ToneVoice.WARM)
            )
        }

        val totalMs = notes.maxOf { it.startMs + it.durationMs } + 50
        val totalSamples = (SAMPLE_RATE * totalMs) / 1000
        val mix = DoubleArray(totalSamples)

        for (note in notes) {
            val startIdx = (SAMPLE_RATE * note.startMs) / 1000
            val count = (SAMPLE_RATE * note.durationMs) / 1000
            val attackMs = when (note.voice) {
                ToneVoice.BELL, ToneVoice.CRYSTAL, ToneVoice.MARIMBA, ToneVoice.PLUCK -> 4
                ToneVoice.POP, ToneVoice.SWEEP -> 6
                ToneVoice.HORN -> 14
                ToneVoice.WARM -> 12
            }
            val fadeInSamples = min(count / 6, (SAMPLE_RATE * attackMs) / 1000).coerceAtLeast(1)
            val fadeOutSamples = min(count / 2, (SAMPLE_RATE * 110) / 1000).coerceAtLeast(1)

            var phase = 0.0
            for (i in 0 until count) {
                val idx = startIdx + i
                if (idx >= totalSamples) break
                val progress = i.toDouble() / count
                val freq = if (note.endFreqHz != null) {
                    note.freqHz + (note.endFreqHz - note.freqHz) * progress
                } else {
                    note.freqHz
                }
                phase += 2.0 * PI * freq / SAMPLE_RATE

                val attack = if (i < fadeInSamples) i.toDouble() / fadeInSamples else 1.0
                val release = if (i >= count - fadeOutSamples) {
                    (count - i).toDouble() / fadeOutSamples
                } else 1.0
                val decay = when (note.voice) {
                    ToneVoice.BELL -> exp(-3.4 * progress)
                    ToneVoice.CRYSTAL -> exp(-4.0 * progress)
                    ToneVoice.MARIMBA -> exp(-5.6 * progress)
                    ToneVoice.PLUCK -> exp(-3.1 * progress)
                    ToneVoice.POP -> exp(-4.5 * progress)
                    ToneVoice.SWEEP -> exp(-2.2 * progress)
                    ToneVoice.HORN -> 0.88 + 0.12 * sin(PI * progress)
                    ToneVoice.WARM -> 1.0 - 0.18 * progress
                }
                val env = attack * release * decay

                val wave = when (note.voice) {
                    ToneVoice.WARM ->
                        0.80 * sin(phase) +
                            0.20 * sin(phase * 2.0)
                    ToneVoice.BELL ->
                        0.58 * sin(phase) +
                            0.26 * sin(phase * 2.76) * exp(-2.0 * progress) +
                            0.16 * sin(phase * 4.07) * exp(-4.0 * progress)
                    ToneVoice.CRYSTAL ->
                        0.66 * sin(phase) +
                            0.24 * sin(phase * 2.0) * exp(-1.5 * progress) +
                            0.10 * sin(phase * 3.01) * exp(-3.5 * progress)
                    ToneVoice.MARIMBA ->
                        0.84 * sin(phase) +
                            0.16 * sin(phase * 3.98) * exp(-6.0 * progress)
                    ToneVoice.PLUCK ->
                        0.56 * sin(phase) +
                            0.26 * sin(phase * 2.0) * exp(-1.8 * progress) +
                            0.13 * sin(phase * 3.0) * exp(-3.2 * progress) +
                            0.05 * sin(phase * 4.0) * exp(-5.0 * progress)
                    ToneVoice.HORN ->
                        0.50 * sin(phase) +
                            0.30 * sin(phase * 2.0) +
                            0.14 * sin(phase * 3.0) +
                            0.06 * sin(phase * 4.0)
                    ToneVoice.SWEEP, ToneVoice.POP ->
                        0.92 * sin(phase) +
                            0.08 * sin(phase * 2.0)
                }
                mix[idx] += wave * env * note.gain
            }
        }

        val maxPeak = mix.maxOfOrNull { abs(it) } ?: 1.0
        val scale = if (maxPeak > 0.92) 0.92 / maxPeak else 1.0
        val pcm = ShortArray(totalSamples) { i ->
            ((mix[i] * scale).coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }

        if (playbackCounter.get() != token) return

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

        activeAudioTrack = audioTrack
        try {
            audioTrack.write(pcm, 0, pcm.size)
            audioTrack.play()
            val endTime = System.currentTimeMillis() + totalMs.toLong() + 120L
            while (System.currentTimeMillis() < endTime && playbackCounter.get() == token) {
                Thread.sleep(30L)
            }
        } finally {
            if (activeAudioTrack === audioTrack) activeAudioTrack = null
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

    /**
     * Plays a loud, unmistakable two-tone emergency SOS siren on the ALARM audio channel
     * so colleagues hear it immediately even if the app is in the background or normal
     * notification chimes are muted. Automatically stops after [maxDurationMs].
     */
    fun startSosAlarm(context: Context, maxDurationMs: Long = 22_000L) {
        val token = sosAlarmCounter.incrementAndGet()
        _isSosAlarmPlaying.value = true
        Thread {
            try {
                stopSosAudioTrackOnly()
                if (sosAlarmCounter.get() != token) return@Thread

                // Build a 1.6-second repeating hi-lo emergency siren buffer (660 Hz <-> 990 Hz)
                val loopMs = 1600
                val totalSamples = (SAMPLE_RATE * loopMs) / 1000
                val pcm = ShortArray(totalSamples)
                var phase = 0.0
                for (i in 0 until totalSamples) {
                    val ms = (i * 1000L) / SAMPLE_RATE
                    val freq = if ((ms % 800L) < 400L) 990.0 else 660.0
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    // Sharp siren harmonic for strong audibility on phone speakers
                    val wave = 0.72 * sin(phase) + 0.22 * sin(phase * 2.0) + 0.06 * sin(phase * 3.0)
                    pcm[i] = (wave.coerceIn(-1.0, 1.0) * 0.94 * Short.MAX_VALUE).toInt().toShort()
                }

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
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
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                sosAudioTrack = track
                track.write(pcm, 0, pcm.size)
                track.setLoopPoints(0, pcm.size, -1)
                track.play()

                val deadline = System.currentTimeMillis() + maxDurationMs
                while (System.currentTimeMillis() < deadline && sosAlarmCounter.get() == token) {
                    Thread.sleep(100L)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "SOS AudioTrack failed, falling back to alarm ringtone", t)
                runCatching {
                    val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    val ringtone = RingtoneManager.getRingtone(context.applicationContext, uri)
                    ringtone?.audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    ringtone?.play()
                    val deadline = System.currentTimeMillis() + maxDurationMs.coerceAtMost(12_000L)
                    while (System.currentTimeMillis() < deadline && sosAlarmCounter.get() == token) {
                        Thread.sleep(150L)
                    }
                    ringtone?.stop()
                }
            } finally {
                if (sosAlarmCounter.get() == token) {
                    stopSosAudioTrackOnly()
                    _isSosAlarmPlaying.value = false
                }
            }
        }.start()
    }

    fun stopSosAlarm() {
        sosAlarmCounter.incrementAndGet()
        stopSosAudioTrackOnly()
        _isSosAlarmPlaying.value = false
    }

    private fun stopSosAudioTrackOnly() {
        val old = sosAudioTrack
        sosAudioTrack = null
        if (old != null) {
            runCatching {
                if (old.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    old.stop()
                }
                old.release()
            }
        }
    }

    private enum class ToneVoice {
        WARM,
        BELL,
        CRYSTAL,
        MARIMBA,
        PLUCK,
        HORN,
        SWEEP,
        POP
    }

    private data class ToneNote(
        val freqHz: Double,
        val durationMs: Int,
        val startMs: Int,
        val gain: Double,
        val endFreqHz: Double? = null,
        val voice: ToneVoice = ToneVoice.WARM
    )
}
