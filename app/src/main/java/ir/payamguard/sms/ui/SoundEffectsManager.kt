package ir.payamguard.sms.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import ir.payamguard.sms.data.AppSettings
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * 100% Offline, zero-dependency synthesized UI sound effects engine for Amessages.
 * Generates soft, modern tactile PCM tones on a background executor so the UI never stutters.
 */
enum class AmessagesSound {
    MESSAGE_SENT,
    MESSAGE_RECEIVED,
    TAP_SOFT,
    TOGGLE_ON,
    TOGGLE_OFF,
    KEYPAD_TAP,
    UNLOCK_SUCCESS,
    ERROR_SHAKE,
    STAR_POP
}

object SoundEffectsManager {
    private const val SAMPLE_RATE = 22050
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "AmessagesSoundThread").apply { isDaemon = true }
    }

    @Volatile private var enabled: Boolean = true
    @Volatile private var volume: Float = 0.7f
    @Volatile private var sendReceiveEnabled: Boolean = true
    @Volatile private var uiClicksEnabled: Boolean = true
    @Volatile private var respectSilentMode: Boolean = true

    private val pcmCache = mutableMapOf<AmessagesSound, ShortArray>()

    fun updateConfig(settings: AppSettings) {
        enabled = settings.soundEffectsEnabled
        volume = settings.soundEffectsVolume.coerceIn(0.05f, 1.0f)
        sendReceiveEnabled = settings.soundSendReceiveEnabled
        uiClicksEnabled = settings.soundUiClicksEnabled
        respectSilentMode = settings.soundRespectSilentMode
    }

    fun play(context: Context, sound: AmessagesSound, forcePreview: Boolean = false) {
        if (!forcePreview) {
            if (!enabled) return
            val isMsgSound = sound == AmessagesSound.MESSAGE_SENT || sound == AmessagesSound.MESSAGE_RECEIVED
            if (isMsgSound && !sendReceiveEnabled) return
            if (!isMsgSound && !uiClicksEnabled) return
            if (respectSilentMode) {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                val mode = am?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
                if (mode != AudioManager.RINGER_MODE_NORMAL) return
            }
        }

        val gain = volume.coerceIn(0.08f, 1.0f)
        executor.execute {
            try {
                val samples = synchronized(pcmCache) {
                    pcmCache.getOrPut(sound) { synthesize(sound) }
                }
                playPcm(samples, gain)
            } catch (_: Throwable) {
                // Never crash on audio hardware quirks
            }
        }
    }

    private fun playPcm(samples: ShortArray, gain: Float) {
        val byteLen = samples.size * 2
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(byteLen)

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val track = AudioTrack(
            attrs,
            format,
            minBuf,
            AudioTrack.MODE_STATIC,
            AudioManager.AUDIO_SESSION_ID_GENERATE
        )
        try {
            val scaled = ShortArray(samples.size) { i ->
                (samples[i] * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            track.write(scaled, 0, scaled.size)
            track.play()
            val durationMs = ((samples.size.toDouble() / SAMPLE_RATE) * 1000.0).toLong() + 35L
            Thread.sleep(durationMs)
            track.stop()
        } finally {
            track.release()
        }
    }

    private fun synthesize(sound: AmessagesSound): ShortArray {
        return when (sound) {
            AmessagesSound.TAP_SOFT -> genTone(
                durationMs = 24,
                amp = 0.28,
                fn = { t, dur ->
                    val env = exp(-t * 145.0) * (1.0 - t / dur)
                    val f = 760.0 - 240.0 * (t / dur)
                    sin(2.0 * PI * f * t) * env
                }
            )
            AmessagesSound.KEYPAD_TAP -> genTone(
                durationMs = 30,
                amp = 0.30,
                fn = { t, dur ->
                    val env = exp(-t * 115.0)
                    val s1 = sin(2.0 * PI * 920.0 * t)
                    val s2 = 0.35 * sin(2.0 * PI * 1380.0 * t)
                    (s1 + s2) * env * (1.0 - t / dur)
                }
            )
            AmessagesSound.TOGGLE_ON -> genTone(
                durationMs = 48,
                amp = 0.32,
                fn = { t, dur ->
                    val p = t / dur
                    val freq = 520.0 + 360.0 * p
                    val env = sin(PI * p) * exp(-t * 32.0)
                    sin(2.0 * PI * freq * t) * env
                }
            )
            AmessagesSound.TOGGLE_OFF -> genTone(
                durationMs = 48,
                amp = 0.28,
                fn = { t, dur ->
                    val p = t / dur
                    val freq = 720.0 - 300.0 * p
                    val env = sin(PI * p) * exp(-t * 36.0)
                    sin(2.0 * PI * freq * t) * env
                }
            )
            AmessagesSound.MESSAGE_SENT -> genTone(
                durationMs = 125,
                amp = 0.42,
                fn = { t, dur ->
                    val p = t / dur
                    val freq = 520.0 + 620.0 * p * p
                    val env = sin(PI * p) * exp(-t * 14.0)
                    val fundamental = sin(2.0 * PI * freq * t)
                    val overtone = 0.28 * sin(2.0 * PI * (freq * 1.5) * t)
                    (fundamental + overtone) * env
                }
            )
            AmessagesSound.MESSAGE_RECEIVED -> genTone(
                durationMs = 190,
                amp = 0.42,
                fn = { t, dur ->
                    val n1 = if (t < 0.095) {
                        val env = exp(-t * 28.0) * sin(PI * (t / 0.095))
                        sin(2.0 * PI * 659.25 * t) * env
                    } else 0.0
                    val n2 = if (t >= 0.065) {
                        val lt = t - 0.065
                        val env = exp(-lt * 20.0) * sin(PI * (lt / (dur - 0.065)).coerceIn(0.0, 1.0))
                        (sin(2.0 * PI * 880.0 * lt) + 0.25 * sin(2.0 * PI * 1318.5 * lt)) * env
                    } else 0.0
                    (n1 + n2) * 0.85
                }
            )
            AmessagesSound.STAR_POP -> genTone(
                durationMs = 110,
                amp = 0.38,
                fn = { t, dur ->
                    val p = t / dur
                    val env = exp(-t * 24.0) * sin(PI * p)
                    val a = sin(2.0 * PI * 1046.5 * t)
                    val b = 0.45 * sin(2.0 * PI * 1567.98 * t)
                    (a + b) * env
                }
            )
            AmessagesSound.UNLOCK_SUCCESS -> genTone(
                durationMs = 230,
                amp = 0.42,
                fn = { t, dur ->
                    val c5 = if (t < 0.11) sin(2.0 * PI * 523.25 * t) * exp(-t * 26.0) else 0.0
                    val e5 = if (t >= 0.055 && t < 0.17) {
                        val lt = t - 0.055
                        sin(2.0 * PI * 659.25 * lt) * exp(-lt * 22.0)
                    } else 0.0
                    val g5 = if (t >= 0.11) {
                        val lt = t - 0.11
                        val env = exp(-lt * 16.0) * (1.0 - (lt / (dur - 0.11)).coerceIn(0.0, 1.0))
                        sin(2.0 * PI * 783.99 * lt) * env
                    } else 0.0
                    (c5 + e5 + g5) * 0.72
                }
            )
            AmessagesSound.ERROR_SHAKE -> genTone(
                durationMs = 170,
                amp = 0.40,
                fn = { t, _ ->
                    val hit1 = if (t < 0.075) sin(2.0 * PI * 195.0 * t) * exp(-t * 42.0) else 0.0
                    val hit2 = if (t >= 0.085) {
                        val lt = t - 0.085
                        sin(2.0 * PI * 165.0 * lt) * exp(-lt * 38.0)
                    } else 0.0
                    hit1 + hit2
                }
            )
        }
    }

    private fun genTone(
        durationMs: Int,
        amp: Double,
        fn: (tSec: Double, durSec: Double) -> Double
    ): ShortArray {
        val count = ((SAMPLE_RATE * durationMs) / 1000).coerceAtLeast(1)
        val durSec = durationMs / 1000.0
        return ShortArray(count) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val v = (fn(t, durSec) * amp).coerceIn(-1.0, 1.0)
            (v * Short.MAX_VALUE).toInt().toShort()
        }
    }
}
