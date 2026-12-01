package ir.payamguard.sms.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat

/**
 * Robust Android Voice Typing helper implementing continuous transcription behavior:
 * - Ref-based isListening flag so auto-restart on silence is never blocked by stale closures
 * - Separate interim (onPartial) vs committed final (onFinal) callbacks
 * - Per-session defensive dedupe (skips duplicate final segments, cleared on each restart)
 * - Ignores benign silence/no-match errors and auto-restarts while active
 * - 600ms flush delay on Stop so final results arrive before teardown
 * - Automatic fallback to System RecognizerIntent when offline app has no INTERNET permission
 */
class VoiceTypingHelper(
    private val context: Context,
    private val onPartial: (String) -> Unit,
    private val onFinal: (String) -> Unit,
    private val onRms: (Float) -> Unit,
    private val onError: (String) -> Unit,
    private val onFallbackToDialog: (String) -> Unit,
    private val onStateChanged: (Boolean) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null

    @Volatile
    private var isListeningRef: Boolean = false
    private var activeLanguage: String = "fa-IR"
    private var lastCommittedFinal: String = ""
    private var stopFlushRunnable: Runnable? = null

    fun isSupported(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(languageTag: String) {
        mainHandler.post {
            stopFlushRunnable?.let { mainHandler.removeCallbacks(it) }
            stopFlushRunnable = null

            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasMic) {
                onError("لطفاً مجوز میکروفون را فعال کنید")
                isListeningRef = false
                onStateChanged(false)
                return@post
            }

            if (!isSupported()) {
                isListeningRef = false
                onStateChanged(false)
                onFallbackToDialog(languageTag)
                return@post
            }

            activeLanguage = languageTag
            isListeningRef = true
            lastCommittedFinal = ""
            onStateChanged(true)
            startSessionInternal()
        }
    }

    private fun startSessionInternal() {
        if (!isListeningRef) return
        destroyRecognizerInternal()
        lastCommittedFinal = ""

        try {
            val sr = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    val norm = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    onRms(norm)
                }

                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    // Benign errors: silence or no-speech -> auto-restart if still listening
                    if (error == SpeechRecognizer.ERROR_NO_MATCH ||
                        error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                    ) {
                        onPartial("")
                        if (isListeningRef) {
                            mainHandler.postDelayed({ startSessionInternal() }, 180L)
                        }
                        return
                    }

                    // Network / client / busy errors (common in 100% offline apps without INTERNET permission):
                    // Seamlessly hand off to System RecognizerIntent dialog!
                    val shouldFallback = error == SpeechRecognizer.ERROR_NETWORK ||
                        error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ||
                        error == SpeechRecognizer.ERROR_CLIENT ||
                        error == SpeechRecognizer.ERROR_SERVER ||
                        error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                        error == 12 || error == 13

                    if (shouldFallback) {
                        isListeningRef = false
                        destroyRecognizerInternal()
                        onPartial("")
                        onRms(0f)
                        onStateChanged(false)
                        onFallbackToDialog(activeLanguage)
                        return
                    }

                    val msg = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "خطای میکروفون"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "مجوز میکروفون داده نشده است"
                        else -> "خطا در تایپ صوتی ($error)"
                    }
                    isListeningRef = false
                    destroyRecognizerInternal()
                    onPartial("")
                    onRms(0f)
                    onStateChanged(false)
                    onError(msg)
                }

                override fun onResults(results: Bundle?) {
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    onPartial("")
                    if (!text.isNullOrBlank() && text != lastCommittedFinal) {
                        lastCommittedFinal = text
                        onFinal(text)
                    }
                    if (isListeningRef) {
                        mainHandler.postDelayed({ startSessionInternal() }, 150L)
                    } else {
                        destroyRecognizerInternal()
                        onRms(0f)
                        onStateChanged(false)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    if (!text.isNullOrBlank()) {
                        onPartial(text)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, activeLanguage)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, activeLanguage)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            }
            sr.startListening(intent)
        } catch (_: Exception) {
            isListeningRef = false
            destroyRecognizerInternal()
            onStateChanged(false)
            onFallbackToDialog(activeLanguage)
        }
    }

    /**
     * Graceful stop with 600ms flush delay so final results can arrive before teardown.
     */
    fun stopListening() {
        mainHandler.post {
            if (!isListeningRef && recognizer == null) return@post
            isListeningRef = false
            try {
                recognizer?.stopListening()
            } catch (_: Exception) {}

            stopFlushRunnable?.let { mainHandler.removeCallbacks(it) }
            val r = Runnable {
                destroyRecognizerInternal()
                onPartial("")
                onRms(0f)
                onStateChanged(false)
            }
            stopFlushRunnable = r
            mainHandler.postDelayed(r, 600L)
        }
    }

    fun release() {
        mainHandler.post {
            isListeningRef = false
            stopFlushRunnable?.let { mainHandler.removeCallbacks(it) }
            stopFlushRunnable = null
            destroyRecognizerInternal()
        }
    }

    private fun destroyRecognizerInternal() {
        try {
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (_: Exception) {}
        recognizer = null
    }
}
