package ir.payamguard.sms.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.SystemClock
import ir.payamguard.sms.data.AppSettings
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * 100% Offline, zero-dependency synthesized UI & Platen mechanical typewriter sound effects engine.
 * Generates crisp tactile PCM tones on a background executor so the UI never stutters.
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
    STAR_POP,
    PLATEN_KEY_CLICK,
    PLATEN_KEY_CLICK_ALT,
    PLATEN_SPACE_CLACK,
    PLATEN_BACKSPACE,
    PLATEN_LAMP_SWITCH,
    PLATEN_BELL_DING,
    MASCOT_POKE,
    MASCOT_CHOMP,
    MASCOT_HAPPY_JUMP,
    WHEEL_TICK
}

object SoundEffectsManager {
    private const val SAMPLE_RATE = 22050
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "AmessagesSoundThread").apply { isDaemon = true }
    }
    private val tickExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "AmessagesTickThread").apply { isDaemon = true }
    }
    private val tickSeq = AtomicLong(0L)
    private val lastTickRequestMs = AtomicLong(0L)
    private var reusableTickTrack: AudioTrack? = null

    @Volatile private var enabled: Boolean = true
    @Volatile private var volume: Float = 0.7f
    @Volatile private var sendReceiveEnabled: Boolean = true
    @Volatile private var uiClicksEnabled: Boolean = true
    @Volatile private var respectSilentMode: Boolean = true
    @Volatile private var platenSoundsEnabled: Boolean = true

    private val pcmCache = mutableMapOf<AmessagesSound, ShortArray>()

    fun updateConfig(settings: AppSettings) {
        enabled = settings.soundEffectsEnabled
        volume = settings.soundEffectsVolume.coerceIn(0.05f, 1.0f)
        sendReceiveEnabled = settings.soundSendReceiveEnabled
        uiClicksEnabled = settings.soundUiClicksEnabled
        respectSilentMode = settings.soundRespectSilentMode
        platenSoundsEnabled = settings.platenSoundsEnabled
    }

    fun play(context: Context, sound: AmessagesSound, forcePreview: Boolean = false) {
        val isPlatenSound = sound == AmessagesSound.PLATEN_KEY_CLICK ||
            sound == AmessagesSound.PLATEN_KEY_CLICK_ALT ||
            sound == AmessagesSound.PLATEN_SPACE_CLACK ||
            sound == AmessagesSound.PLATEN_BACKSPACE ||
            sound == AmessagesSound.PLATEN_LAMP_SWITCH ||
            sound == AmessagesSound.PLATEN_BELL_DING

        if (!forcePreview) {
            if (isPlatenSound) {
                if (!platenSoundsEnabled) return
            } else {
                if (!enabled) return
                val isMsgSound = sound == AmessagesSound.MESSAGE_SENT || sound == AmessagesSound.MESSAGE_RECEIVED
                if (isMsgSound && !sendReceiveEnabled) return
                if (!isMsgSound && !uiClicksEnabled) return
            }
            if (respectSilentMode) {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                val mode = am?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
                if (mode != AudioManager.RINGER_MODE_NORMAL) return
            }
        }

        val gain = volume.coerceIn(0.08f, 1.0f)

        if (sound == AmessagesSound.WHEEL_TICK) {
            val nowMs = SystemClock.elapsedRealtime()
            val prevMs = lastTickRequestMs.get()
            if (nowMs - prevMs < 32L) return
            if (!lastTickRequestMs.compareAndSet(prevMs, nowMs)) return
            val mySeq = tickSeq.incrementAndGet()
            tickExecutor.execute {
                if (tickSeq.get() != mySeq) return@execute
                if (SystemClock.elapsedRealtime() - nowMs > 55L) return@execute
                try {
                    playReusableTick(gain)
                } catch (_: Throwable) {
                    releaseTickTrack()
                }
            }
            return
        }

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

    fun cancelPendingTicks() {
        val mySeq = tickSeq.incrementAndGet()
        tickExecutor.execute {
            if (tickSeq.get() != mySeq) return@execute
            try {
                val t = reusableTickTrack
                if (t != null && t.state == AudioTrack.STATE_INITIALIZED && t.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    t.stop()
                }
            } catch (_: Throwable) {
                releaseTickTrack()
            }
        }
    }

    private fun releaseTickTrack() {
        try {
            reusableTickTrack?.release()
        } catch (_: Throwable) {}
        reusableTickTrack = null
    }

    private fun playReusableTick(gain: Float) {
        var track = reusableTickTrack
        if (track == null || track.state != AudioTrack.STATE_INITIALIZED) {
            releaseTickTrack()
            val samples = synchronized(pcmCache) {
                pcmCache.getOrPut(AmessagesSound.WHEEL_TICK) { synthesize(AmessagesSound.WHEEL_TICK) }
            }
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
            track = AudioTrack(
                attrs,
                format,
                minBuf,
                AudioTrack.MODE_STATIC,
                AudioManager.AUDIO_SESSION_ID_GENERATE
            )
            track.write(samples, 0, samples.size)
            reusableTickTrack = track
        }
        if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
            track.stop()
        }
        track.reloadStaticData()
        track.setVolume(gain)
        track.play()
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
            val durationMs = ((samples.size.toDouble() / SAMPLE_RATE) * 1000.0).toLong() + 25L
            Thread.sleep(durationMs)
            track.stop()
        } finally {
            track.release()
        }
    }

    // Deterministic fast pseudo-noise for crisp mechanical click transients
    private fun mechNoise(idx: Int, seed: Int): Double {
        var x = (idx * 374761393 + seed * 668265263) xor (idx shl 13)
        x = (x xor (x ushr 15)) * 1274126177
        val u = ((x xor (x ushr 16)) and 0xFFFF).toDouble() / 32768.0 - 1.0
        return u
    }

    private fun synthesize(sound: AmessagesSound): ShortArray {
        return when (sound) {
            AmessagesSound.TAP_SOFT -> genTone(
                durationMs = 24,
                amp = 0.28,
                fn = { t, dur, _ ->
                    val env = exp(-t * 145.0) * (1.0 - t / dur)
                    val f = 760.0 - 240.0 * (t / dur)
                    sin(2.0 * PI * f * t) * env
                }
            )
            AmessagesSound.KEYPAD_TAP -> genTone(
                durationMs = 30,
                amp = 0.30,
                fn = { t, dur, _ ->
                    val env = exp(-t * 115.0)
                    val s1 = sin(2.0 * PI * 920.0 * t)
                    val s2 = 0.35 * sin(2.0 * PI * 1380.0 * t)
                    (s1 + s2) * env * (1.0 - t / dur)
                }
            )
            AmessagesSound.TOGGLE_ON -> genTone(
                durationMs = 48,
                amp = 0.32,
                fn = { t, dur, _ ->
                    val p = t / dur
                    val freq = 520.0 + 360.0 * p
                    val env = sin(PI * p) * exp(-t * 32.0)
                    sin(2.0 * PI * freq * t) * env
                }
            )
            AmessagesSound.TOGGLE_OFF -> genTone(
                durationMs = 48,
                amp = 0.28,
                fn = { t, dur, _ ->
                    val p = t / dur
                    val freq = 720.0 - 300.0 * p
                    val env = sin(PI * p) * exp(-t * 36.0)
                    sin(2.0 * PI * freq * t) * env
                }
            )
            AmessagesSound.MESSAGE_SENT -> genTone(
                durationMs = 125,
                amp = 0.42,
                fn = { t, dur, _ ->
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
                fn = { t, dur, _ ->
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
                fn = { t, dur, _ ->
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
                fn = { t, dur, _ ->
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
                fn = { t, _, _ ->
                    val hit1 = if (t < 0.075) sin(2.0 * PI * 195.0 * t) * exp(-t * 42.0) else 0.0
                    val hit2 = if (t >= 0.085) {
                        val lt = t - 0.085
                        sin(2.0 * PI * 165.0 * lt) * exp(-lt * 38.0)
                    } else 0.0
                    hit1 + hit2
                }
            )
            // Authentic Platen mechanical typewriter key strike (hammer hit + body clack)
            AmessagesSound.PLATEN_KEY_CLICK -> genTone(
                durationMs = 28,
                amp = 0.56,
                fn = { t, _, idx ->
                    val strike = mechNoise(idx, 11) * exp(-t * 360.0) * 0.85
                    val body = sin(2.0 * PI * (1650.0 - 900.0 * (t / 0.028)) * t) * exp(-t * 190.0) * 0.48
                    val snap = if (t > 0.005) mechNoise(idx, 37) * exp(-(t - 0.005) * 260.0) * 0.35 else 0.0
                    (strike + body + snap).coerceIn(-1.0, 1.0)
                }
            )
            // Subtle alternate pitch so rapid typing sounds naturally organic
            AmessagesSound.PLATEN_KEY_CLICK_ALT -> genTone(
                durationMs = 26,
                amp = 0.54,
                fn = { t, _, idx ->
                    val strike = mechNoise(idx, 73) * exp(-t * 390.0) * 0.82
                    val body = sin(2.0 * PI * (1920.0 - 1050.0 * (t / 0.026)) * t) * exp(-t * 210.0) * 0.46
                    val snap = if (t > 0.004) mechNoise(idx, 97) * exp(-(t - 0.004) * 280.0) * 0.34 else 0.0
                    (strike + body + snap).coerceIn(-1.0, 1.0)
                }
            )
            // Deeper hollow spacebar clack
            AmessagesSound.PLATEN_SPACE_CLACK -> genTone(
                durationMs = 36,
                amp = 0.55,
                fn = { t, _, idx ->
                    val thump = sin(2.0 * PI * (420.0 - 180.0 * (t / 0.036)) * t) * exp(-t * 115.0) * 0.65
                    val rattle = mechNoise(idx, 131) * exp(-t * 230.0) * 0.55
                    (thump + rattle).coerceIn(-1.0, 1.0)
                }
            )
            // Mechanical backspace ratchet step-back
            AmessagesSound.PLATEN_BACKSPACE -> genTone(
                durationMs = 30,
                amp = 0.48,
                fn = { t, _, idx ->
                    val ratchet = sin(2.0 * PI * 680.0 * t) * exp(-t * 175.0) * 0.52
                    val click = mechNoise(idx, 193) * exp(-t * 310.0) * 0.55
                    (ratchet + click).coerceIn(-1.0, 1.0)
                }
            )
            // Crisp physical desk-lamp metal switch toggle snap
            AmessagesSound.PLATEN_LAMP_SWITCH -> genTone(
                durationMs = 26,
                amp = 0.52,
                fn = { t, _, idx ->
                    val snap1 = mechNoise(idx, 211) * exp(-t * 480.0) * 0.85
                    val clickTone = sin(2.0 * PI * 2450.0 * t) * exp(-t * 290.0) * 0.50
                    val latch = if (t > 0.009) sin(2.0 * PI * 1400.0 * (t - 0.009)) * exp(-(t - 0.009) * 340.0) * 0.42 else 0.0
                    (snap1 + clickTone + latch).coerceIn(-1.0, 1.0)
                }
            )
            // Classic brass typewriter carriage-return bell DING!
            AmessagesSound.PLATEN_BELL_DING -> genTone(
                durationMs = 380,
                amp = 0.46,
                fn = { t, dur, _ ->
                    val attack = (t / 0.003).coerceIn(0.0, 1.0)
                    val env1 = exp(-t * 8.5)
                    val env2 = exp(-t * 14.0)
                    val env3 = exp(-t * 24.0)
                    val h1 = sin(2.0 * PI * 2637.0 * t) * env1
                    val h2 = 0.42 * sin(2.0 * PI * 5274.0 * t) * env2
                    val h3 = 0.22 * sin(2.0 * PI * 7120.0 * t) * env3
                    val tail = (1.0 - (t / dur) * 0.15)
                    (h1 + h2 + h3) * attack * tail * 0.72
                }
            )
            // Playful tiny boop when poking the notch mascot
            AmessagesSound.MASCOT_POKE -> genTone(
                durationMs = 68,
                amp = 0.36,
                fn = { t, dur, _ ->
                    val p = t / dur
                    val f = 480.0 + 420.0 * sin(PI * p)
                    val env = sin(PI * p) * exp(-t * 22.0)
                    sin(2.0 * PI * f * t) * env
                }
            )
            // Crisp playful double-chomp when the mascot eats a deleted SMS
            AmessagesSound.MASCOT_CHOMP -> genTone(
                durationMs = 240,
                amp = 0.48,
                fn = { t, _, idx ->
                    val bite1 = if (t < 0.085) {
                        val env = exp(-t * 48.0)
                        (mechNoise(idx, 51) * 0.65 + sin(2.0 * PI * (340.0 - 150.0 * (t / 0.085)) * t) * 0.55) * env
                    } else 0.0
                    val bite2 = if (t >= 0.115 && t < 0.21) {
                        val lt = t - 0.115
                        val env = exp(-lt * 46.0)
                        (mechNoise(idx, 89) * 0.65 + sin(2.0 * PI * (390.0 - 170.0 * (lt / 0.095)) * lt) * 0.55) * env
                    } else 0.0
                    (bite1 + bite2).coerceIn(-1.0, 1.0)
                }
            )
            // Bubbly upbeat two-note chirp when mascot does a happy celebration jump
            AmessagesSound.MASCOT_HAPPY_JUMP -> genTone(
                durationMs = 195,
                amp = 0.40,
                fn = { t, dur, _ ->
                    val n1 = if (t < 0.09) {
                        val p = t / 0.09
                        sin(2.0 * PI * (587.33 + 140.0 * p) * t) * sin(PI * p) * exp(-t * 16.0)
                    } else 0.0
                    val n2 = if (t >= 0.075) {
                        val lt = t - 0.075
                        val p = (lt / (dur - 0.075)).coerceIn(0.0, 1.0)
                        (sin(2.0 * PI * 987.77 * lt) + 0.30 * sin(2.0 * PI * 1479.98 * lt)) * sin(PI * p) * exp(-lt * 14.0)
                    } else 0.0
                    (n1 + n2).coerceIn(-1.0, 1.0)
                }
            )
            // Ultra-short dry mechanical watch-detent click (10ms, zero ring/tail)
            AmessagesSound.WHEEL_TICK -> genTone(
                durationMs = 10,
                amp = 0.30,
                fn = { t, _, idx ->
                    val env = exp(-t * 460.0)
                    val tone = sin(2.0 * PI * 2100.0 * t) * 0.52 + sin(2.0 * PI * 3900.0 * t) * 0.20
                    val click = mechNoise(idx, 137) * 0.34 * exp(-t * 620.0)
                    (tone * env + click).coerceIn(-1.0, 1.0)
                }
            )
        }
    }

    private fun genTone(
        durationMs: Int,
        amp: Double,
        fn: (tSec: Double, durSec: Double, sampleIdx: Int) -> Double
    ): ShortArray {
        val count = ((SAMPLE_RATE * durationMs) / 1000).coerceAtLeast(1)
        val durSec = durationMs / 1000.0
        return ShortArray(count) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val v = (fn(t, durSec, i) * amp).coerceIn(-1.0, 1.0)
            (v * Short.MAX_VALUE).toInt().toShort()
        }
    }
}
