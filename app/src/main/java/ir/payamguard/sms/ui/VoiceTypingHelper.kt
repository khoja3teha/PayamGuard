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
 * 100% Offline speech-to-text post-processor and spell/grammar cleaner for Persian & English.
 * Fixes common Android ASR artifacts (Arabic yeh/kaf, Persian half-space ZWNJ, duplicate words,
 * spoken punctuation, spacing around punctuation, and English sentence capitalization).
 */
object VoiceTextCorrector {
    private val zwnjPrefixes = listOf("می", "نمی")
    private val commonMiVerbs = setOf(
        "خوام", "خواهم", "خواهی", "خواهد", "خواهیم", "خواهید", "خواهند",
        "رم", "روم", "روی", "رود", "رویم", "روید", "روند",
        "ام", "آیم", "آیی", "آید", "آییم", "آیید", "آیند",
        "کنم", "کنی", "کند", "کنیم", "کنید", "کنند",
        "شم", "شوم", "شوی", "شود", "شویم", "شوید", "شوند", "شه",
        "دونم", "دانم", "دانی", "داند", "دانیم", "دانید", "دانند",
        "گم", "گویم", "گویی", "گوید", "گوییم", "گویید", "گویند", "گه",
        "تونم", "توانم", "توانی", "تواند", "توانیم", "توانید", "توانند", "تونه",
        "گیرم", "گیری", "گیرد", "گیریم", "گیرید", "گیرند",
        "دم", "دهم", "دهی", "دهد", "دهیم", "دهید", "دهند", "ده",
        "بینم", "بینی", "بیند", "بینیم", "بینید", "بینند",
        "فرستم", "فرستی", "فرستد", "فرستیم", "فرستید", "فرستند",
        "زنم", "زنی", "زند", "زنیم", "زنید", "زنند",
        "رسم", "رسی", "رسد", "رسیم", "رسید", "رسند",
        "مانم", "مانی", "ماند", "مانیم", "مانید", "مانند", "مونم", "مونه",
        "برم", "بری", "برد", "بریم", "برید", "برند",
        "یارم", "آرم", "آورم", "آورد", "خورم", "خوری", "خورد",
        "خوابم", "نویسم", "خوانم", "خونم", "خرم", "فروشم"
    )

    private val commonPersianFixes = listOf(
        "انشاالله" to "انشاءالله",
        "انشالله" to "انشاءالله",
        "خواهش میکنم" to "خواهش می‌کنم",
        "ممنون میشم" to "ممنون می‌شم",
        "متشکر میشم" to "متشکر می‌شم",
        "زنگ میزنم" to "زنگ می‌زنم",
        "پیام میدم" to "پیام می‌دم",
        "شماره کارتو" to "شماره کارت رو",
        "خسته نباشید" to "خسته نباشید",
        "هیچ وقت" to "هیچ‌وقت",
        "همین الان" to "همین الان",
        "البته که" to "البته که"
    )

    private val duplicateWordRegex = Regex("""\b(\S+)(\s+\1)+\b""", RegexOption.IGNORE_CASE)
    private val multiSpaceRegex = Regex("""[ \t]{2,}""")
    private val spaceBeforePunctRegex = Regex("""\s+([،,.؟?!؛:])""")
    private val pluralHaRegex = Regex("""([\u0600-\u06FF]{2,})\s+(ها|های|هایی|هایم|هایت|هایش)\b""")

    fun correct(raw: String, langTag: String): String {
        if (raw.isBlank()) return ""
        var text = raw.trim()

        // 1. Normalize Arabic chars to standard Persian
        text = text
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .replace('ة', 'ه')
            .replace('ۀ', 'ه')

        val isPersian = langTag.startsWith("fa", ignoreCase = true) ||
            text.any { it in '\u0600'..'\u06FF' }

        if (isPersian) {
            // 2. Spoken punctuation words
            text = text
                .replace(Regex("""\s+نقطه\s*$"""), ".")
                .replace(Regex("""\s+ویرگول\s+"""), "، ")
                .replace(Regex("""\s+علامت سوال\s*$"""), "؟")
                .replace(Regex("""\s+خط جدید\s*"""), "\n")

            // 3. Fix Persian half-space (ZWNJ) for می / نمی + common verbs
            val tokens = text.split(Regex("""\s+""")).toMutableList()
            val merged = mutableListOf<String>()
            var idx = 0
            while (idx < tokens.size) {
                val cur = tokens[idx]
                if (idx + 1 < tokens.size && cur in zwnjPrefixes && tokens[idx + 1] in commonMiVerbs) {
                    merged.add("$cur\u200C${tokens[idx + 1]}")
                    idx += 2
                } else {
                    merged.add(cur)
                    idx += 1
                }
            }
            text = merged.joinToString(" ")

            // 4. Fix detached plural suffixes ("کتاب ها" -> "کتاب‌ها")
            text = pluralHaRegex.replace(text) { m -> "${m.groupValues[1]}\u200C${m.groupValues[2]}" }

            // 5. Common Persian phrase fixes
            commonPersianFixes.forEach { (bad, good) ->
                if (text.contains(bad)) text = text.replace(bad, good)
            }
        } else {
            // English spoken punctuation & capitalization
            text = text
                .replace(Regex("""\s+period\s*$""", RegexOption.IGNORE_CASE), ".")
                .replace(Regex("""\s+comma\s+""", RegexOption.IGNORE_CASE), ", ")
                .replace(Regex("""\s+question mark\s*$""", RegexOption.IGNORE_CASE), "?")
                .replace(Regex("""\s+new line\s*""", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("""\bi\b"""), "I")
            if (text.isNotEmpty() && text[0].isLowerCase()) {
                text = text[0].uppercaseChar() + text.substring(1)
            }
        }

        // 6. Remove stuttered duplicate consecutive words ("سلام سلام" -> "سلام")
        text = duplicateWordRegex.replace(text, "$1")
        // 7. Clean extra spaces and spaces before punctuation
        text = multiSpaceRegex.replace(text, " ")
        text = spaceBeforePunctRegex.replace(text, "$1")
        return text.trim()
    }
}

/**
 * Hardened Android Voice Typing helper:
 * - Strict session ID gating so stale onError callbacks after onResults are ignored
 * - Single tracked restart runnable (never races or stacks duplicate startListening calls)
 * - Generous silence thresholds so natural breathing pauses don't abort mid-sentence
 * - Automatic single retry on ERROR_RECOGNIZER_BUSY / ERROR_CLIENT / ERROR_AUDIO before fallback
 * - Built-in offline VoiceTextCorrector for Persian & English auto-correction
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
    @Volatile
    var autoCorrectEnabled: Boolean = true

    private var activeLanguage: String = "fa-IR"
    private var lastCommittedFinal: String = ""
    private var currentSessionId: Int = 0
    private var consecutiveTransientErrors: Int = 0
    private var stopFlushRunnable: Runnable? = null
    private var pendingRestartRunnable: Runnable? = null

    fun isSupported(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(languageTag: String) {
        mainHandler.post {
            cancelPendingCallbacks()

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
            consecutiveTransientErrors = 0
            onStateChanged(true)
            startSessionInternal(recreate = true)
        }
    }

    private fun scheduleRestart(delayMs: Long, recreate: Boolean) {
        pendingRestartRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable {
            pendingRestartRunnable = null
            if (isListeningRef) {
                startSessionInternal(recreate = recreate)
            }
        }
        pendingRestartRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    private fun startSessionInternal(recreate: Boolean) {
        if (!isListeningRef) return
        val sessionId = ++currentSessionId
        lastCommittedFinal = ""

        try {
            if (recreate || recognizer == null) {
                destroyRecognizerInternal()
                recognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
            }
            val sr = recognizer ?: run {
                isListeningRef = false
                onStateChanged(false)
                onFallbackToDialog(activeLanguage)
                return
            }

            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (sessionId != currentSessionId) return
                    consecutiveTransientErrors = 0
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    if (sessionId != currentSessionId || !isListeningRef) return
                    val norm = ((rmsdB + 2f) / 11f).coerceIn(0f, 1f)
                    onRms(norm)
                }

                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    if (sessionId != currentSessionId) return
                    onRms(0f)

                    // Benign silence / no-speech -> keep listening smoothly
                    if (error == SpeechRecognizer.ERROR_NO_MATCH ||
                        error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                    ) {
                        onPartial("")
                        if (isListeningRef) {
                            scheduleRestart(delayMs = 360L, recreate = false)
                        }
                        return
                    }

                    // Transient busy / client / audio hiccups -> cleanly recreate & retry up to 2 times
                    val isTransient = error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                        error == SpeechRecognizer.ERROR_CLIENT ||
                        error == SpeechRecognizer.ERROR_AUDIO

                    if (isTransient && isListeningRef && consecutiveTransientErrors < 2) {
                        consecutiveTransientErrors++
                        onPartial("")
                        scheduleRestart(delayMs = 480L, recreate = true)
                        return
                    }

                    // Network / unsupported offline language / repeated client error -> seamless system dialog fallback
                    val shouldFallback = error == SpeechRecognizer.ERROR_NETWORK ||
                        error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ||
                        error == SpeechRecognizer.ERROR_SERVER ||
                        error == 12 || error == 13 ||
                        isTransient

                    if (shouldFallback) {
                        isListeningRef = false
                        cancelPendingCallbacks()
                        destroyRecognizerInternal()
                        onPartial("")
                        onRms(0f)
                        onStateChanged(false)
                        onFallbackToDialog(activeLanguage)
                        return
                    }

                    val msg = when (error) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "مجوز میکروفون داده نشده است"
                        else -> "خطا در تایپ صوتی، دوباره تلاش کنید"
                    }
                    isListeningRef = false
                    cancelPendingCallbacks()
                    destroyRecognizerInternal()
                    onPartial("")
                    onRms(0f)
                    onStateChanged(false)
                    onError(msg)
                }

                override fun onResults(results: Bundle?) {
                    if (sessionId != currentSessionId) return
                    // Invalidate this session so any trailing onError from Android is ignored
                    currentSessionId++
                    consecutiveTransientErrors = 0

                    val candidates = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.mapNotNull { it?.trim() }
                        ?.filter { it.isNotBlank() }
                        .orEmpty()
                    val bestRaw = candidates.firstOrNull()
                    onPartial("")
                    if (!bestRaw.isNullOrBlank()) {
                        val finalOut = if (autoCorrectEnabled) {
                            VoiceTextCorrector.correct(bestRaw, activeLanguage)
                        } else {
                            bestRaw
                        }
                        if (finalOut.isNotBlank() && finalOut != lastCommittedFinal) {
                            lastCommittedFinal = finalOut
                            onFinal(finalOut)
                        }
                    }
                    if (isListeningRef) {
                        scheduleRestart(delayMs = 340L, recreate = false)
                    } else {
                        destroyRecognizerInternal()
                        onRms(0f)
                        onStateChanged(false)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    if (sessionId != currentSessionId || !isListeningRef) return
                    val raw = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    if (!raw.isNullOrBlank()) {
                        val preview = if (autoCorrectEnabled) {
                            VoiceTextCorrector.correct(raw, activeLanguage)
                        } else {
                            raw
                        }
                        onPartial(preview)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, activeLanguage)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, activeLanguage)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2200L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1200L)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            }
            sr.startListening(intent)
        } catch (_: Exception) {
            isListeningRef = false
            cancelPendingCallbacks()
            destroyRecognizerInternal()
            onStateChanged(false)
            onFallbackToDialog(activeLanguage)
        }
    }

    /**
     * Graceful stop with 550ms flush delay so final results arrive before teardown.
     */
    fun stopListening() {
        mainHandler.post {
            pendingRestartRunnable?.let { mainHandler.removeCallbacks(it) }
            pendingRestartRunnable = null
            if (!isListeningRef && recognizer == null) {
                onStateChanged(false)
                return@post
            }
            isListeningRef = false
            try {
                recognizer?.stopListening()
            } catch (_: Exception) {}

            stopFlushRunnable?.let { mainHandler.removeCallbacks(it) }
            val r = Runnable {
                stopFlushRunnable = null
                currentSessionId++
                destroyRecognizerInternal()
                onPartial("")
                onRms(0f)
                onStateChanged(false)
            }
            stopFlushRunnable = r
            mainHandler.postDelayed(r, 550L)
        }
    }

    fun release() {
        mainHandler.post {
            isListeningRef = false
            currentSessionId++
            cancelPendingCallbacks()
            destroyRecognizerInternal()
        }
    }

    private fun cancelPendingCallbacks() {
        stopFlushRunnable?.let { mainHandler.removeCallbacks(it) }
        stopFlushRunnable = null
        pendingRestartRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingRestartRunnable = null
    }

    private fun destroyRecognizerInternal() {
        try {
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (_: Exception) {}
        recognizer = null
    }
}
