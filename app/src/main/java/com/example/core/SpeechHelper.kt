package com.example.core

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

data class SpeechSegment(
    val text: String,
    val languageCode: String
)

class SpeechHelper(context: Context) {
    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private val appContext = context.applicationContext

    private val _activeSpeakingKey = MutableStateFlow<String?>(null)
    val activeSpeakingKey: StateFlow<String?> = _activeSpeakingKey.asStateFlow()

    @Volatile
    private var lastUtteranceId: String? = null

    init {
        try {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    isInitialized = true
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}
                        override fun onDone(utteranceId: String?) {
                            if (utteranceId == null || utteranceId == lastUtteranceId) {
                                _activeSpeakingKey.value = null
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            if (utteranceId == null || utteranceId == lastUtteranceId) {
                                _activeSpeakingKey.value = null
                            }
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            if (utteranceId == null || utteranceId == lastUtteranceId) {
                                _activeSpeakingKey.value = null
                            }
                        }
                    })
                } else {
                    Log.w(TAG, "TextToSpeech init failed with status=$status")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to construct TextToSpeech", e)
        }
    }

    fun speak(
        text: String,
        languageCode: String,
        key: String,
        slowMode: Boolean = false,
        onUnavailable: () -> Unit = {}
    ) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return

        if (_activeSpeakingKey.value == key) {
            stop()
            return
        }

        speakSequence(
            segments = listOf(SpeechSegment(text = cleanText, languageCode = languageCode)),
            key = key,
            slowMode = slowMode,
            toggleIfActive = false,
            onUnavailable = onUnavailable
        )
    }

    fun speakSequence(
        segments: List<SpeechSegment>,
        key: String,
        slowMode: Boolean = false,
        toggleIfActive: Boolean = true,
        onUnavailable: () -> Unit = {}
    ) {
        if (toggleIfActive && _activeSpeakingKey.value == key) {
            stop()
            return
        }

        val validSegments = segments
            .map { it.copy(text = it.text.trim()) }
            .filter { it.text.isNotEmpty() }
        if (validSegments.isEmpty()) return

        val engine = tts
        if (!isInitialized || engine == null) {
            onUnavailable()
            return
        }

        stop()
        _activeSpeakingKey.value = key
        var enqueuedAny = false

        validSegments.forEachIndexed { index, segment ->
            val resolved = resolveLocale(engine, segment.languageCode)
            if (resolved == null) {
                if (!enqueuedAny && validSegments.size == 1) {
                    _activeSpeakingKey.value = null
                    onUnavailable()
                    return
                }
                return@forEachIndexed
            }

            engine.setLanguage(resolved)
            val speechRate = when {
                slowMode && segment.languageCode.lowercase().startsWith("zh") -> 0.70f
                slowMode -> 0.78f
                segment.languageCode.lowercase().startsWith("zh") -> 0.90f
                else -> 0.96f
            }
            engine.setSpeechRate(speechRate)
            engine.setPitch(1.0f)

            val utteranceId = UUID.randomUUID().toString()
            if (index == validSegments.lastIndex || !enqueuedAny) {
                lastUtteranceId = utteranceId
            } else {
                lastUtteranceId = utteranceId
            }

            val queueMode = if (enqueuedAny) TextToSpeech.QUEUE_ADD else TextToSpeech.QUEUE_FLUSH
            val res = engine.speak(segment.text, queueMode, null, utteranceId)
            if (res != TextToSpeech.ERROR) {
                enqueuedAny = true
            }
        }

        if (!enqueuedAny) {
            _activeSpeakingKey.value = null
            onUnavailable()
        }
    }

    private fun resolveLocale(engine: TextToSpeech, languageCode: String): Locale? {
        val candidates: List<Locale> = when (languageCode.lowercase()) {
            "zh-tw", "taiwan", "tw" -> listOf(
                Locale.TAIWAN,
                Locale.TRADITIONAL_CHINESE,
                Locale.forLanguageTag("zh-Hant-TW"),
                Locale.SIMPLIFIED_CHINESE,
                Locale.CHINESE
            )
            "zh", "zh-cn", "mandarin", "cn" -> listOf(
                Locale.SIMPLIFIED_CHINESE,
                Locale.forLanguageTag("zh-Hans-CN"),
                Locale.TAIWAN,
                Locale.CHINESE
            )
            "id", "in", "indonesia" -> listOf(
                Locale.forLanguageTag("id-ID"),
                Locale.forLanguageTag("in-ID")
            )
            "en", "en-us", "english" -> listOf(
                Locale.US,
                Locale.ENGLISH
            )
            else -> listOf(Locale.forLanguageTag("id-ID"), Locale.US)
        }

        for (candidate in candidates) {
            val status = engine.isLanguageAvailable(candidate)
            if (status >= TextToSpeech.LANG_AVAILABLE) {
                return candidate
            }
        }
        return null
    }

    fun stop() {
        lastUtteranceId = null
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        _activeSpeakingKey.value = null
    }

    fun shutdown() {
        lastUtteranceId = null
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        isInitialized = false
        _activeSpeakingKey.value = null
    }

    private companion object {
        const val TAG = "SpeechHelper"
    }
}
