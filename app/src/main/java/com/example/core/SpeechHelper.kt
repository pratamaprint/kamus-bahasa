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

class SpeechHelper(context: Context) {
    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private val appContext = context.applicationContext

    private val _activeSpeakingKey = MutableStateFlow<String?>(null)
    val activeSpeakingKey: StateFlow<String?> = _activeSpeakingKey.asStateFlow()

    init {
        try {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    isInitialized = true
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}
                        override fun onDone(utteranceId: String?) {
                            _activeSpeakingKey.value = null
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _activeSpeakingKey.value = null
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            _activeSpeakingKey.value = null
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

        val engine = tts
        if (!isInitialized || engine == null) {
            onUnavailable()
            return
        }

        val locale = when (languageCode.lowercase()) {
            "zh", "zh-cn", "mandarin" -> Locale.SIMPLIFIED_CHINESE
            "id", "in", "indonesia" -> Locale.forLanguageTag("id-ID")
            "en", "en-us", "english" -> Locale.US
            else -> Locale.forLanguageTag("id-ID")
        }

        val langResult = engine.setLanguage(locale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            // Try broader fallback locale for Chinese/Indonesian
            val fallback = when (languageCode.lowercase()) {
                "zh", "zh-cn", "mandarin" -> Locale.CHINESE
                "id", "in", "indonesia" -> Locale.forLanguageTag("in-ID")
                else -> Locale.ENGLISH
            }
            val fallbackResult = engine.setLanguage(fallback)
            if (fallbackResult == TextToSpeech.LANG_MISSING_DATA || fallbackResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                onUnavailable()
                return
            }
        }

        val speechRate = if (slowMode) 0.72f else if (languageCode.startsWith("zh")) 0.90f else 0.96f
        engine.setSpeechRate(speechRate)
        engine.setPitch(1.0f)

        _activeSpeakingKey.value = key
        val utteranceId = UUID.randomUUID().toString()
        val result = engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (result == TextToSpeech.ERROR) {
            _activeSpeakingKey.value = null
            onUnavailable()
        }
    }

    fun stop() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        _activeSpeakingKey.value = null
    }

    fun shutdown() {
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
