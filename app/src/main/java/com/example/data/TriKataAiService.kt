package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

class TriKataAiService {

    private val dictionarySchema = Schema.obj(
        properties = mapOf(
            "query" to Schema.string(description = "Original search query cleaned up"),
            "detectedLanguage" to Schema.enumeration(
                values = listOf("id", "zh", "en"),
                description = "Detected input language code: id (Indonesian), zh (Mandarin/Pinyin), or en (English)"
            ),
            "indonesianWord" to Schema.string(description = "Most natural Indonesian word or phrase"),
            "indonesianMeaning" to Schema.string(description = "Concise Indonesian definition and usage explanation"),
            "mandarinHanzi" to Schema.string(description = "Simplified Chinese characters (Hanzi)"),
            "mandarinPinyin" to Schema.string(description = "Accurate Hanyu Pinyin with tone marks"),
            "mandarinMeaning" to Schema.string(description = "Concise explanation of the Mandarin term in Indonesian"),
            "englishWord" to Schema.string(description = "Most natural English word or phrase"),
            "englishIpa" to Schema.string(description = "IPA phonetic transcription in slashes, e.g. /ˈθæŋk juː/"),
            "englishMeaning" to Schema.string(description = "Concise explanation of the English term in Indonesian"),
            "partOfSpeech" to Schema.string(description = "Compact trilingual word class label, e.g. Kata benda · 名词 · Noun"),
            "nuanceNote" to Schema.string(description = "Helpful cultural, formality, or tone tip written in natural Indonesian"),
            "synonyms" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 concise related expressions across ID, Mandarin (with pinyin), or English"
            ),
            "examples" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "indonesian" to Schema.string(description = "Natural Indonesian example sentence"),
                        "mandarinHanzi" to Schema.string(description = "Natural Simplified Chinese sentence"),
                        "mandarinPinyin" to Schema.string(description = "Accurate Pinyin with tone marks for the sentence"),
                        "english" to Schema.string(description = "Natural English sentence"),
                        "context" to Schema.string(description = "Short context label in Indonesian, e.g. Sehari-hari, Formal, Percakapan")
                    )
                ),
                description = "Exactly 3 practical trilingual example sentences"
            )
        )
    )

    private val dictionarySystemInstruction = content {
        text(
            "Anda adalah TriKata, kamus trilingual profesional Bahasa Indonesia, Mandarin (Simplified Hanzi + Pinyin bernada akurat), " +
                "dan Bahasa Inggris (dengan transkripsi IPA). Selalu berikan terjemahan paling alami, ringkas, akurat, " +
                "serta 3 contoh kalimat kontekstual yang dipakai dalam kehidupan nyata. Semua penjelasan makna dan catatan nuansa ditulis dalam Bahasa Indonesia yang ramah dan jelas."
        )
    }

    private val tutorSystemInstruction = content {
        text(
            "Anda adalah Tutor TriKata, teman belajar bahasa yang hangat, sabar, dan interaktif untuk penutur Bahasa Indonesia " +
                "yang sedang mempelajari Bahasa Mandarin dan Bahasa Inggris.\n" +
                "Pedoman gaya berbicara:\n" +
                "- Tulis dengan bahasa yang alami, ringkas, hangat, dan mudah dibaca di layar ponsel.\n" +
                "- Setiap kali memperkenalkan atau mencontohkan frasa Mandarin, selalu sertakan Hanzi + Pinyin bernada + arti Bahasa Indonesia.\n" +
                "- Jika pengguna membuat kesalahan grammar/pilihan kata, koreksi dengan lembut dan beri versi yang lebih natural.\n" +
                "- Akhiri jawaban dengan satu pertanyaan atau tantangan latihan ringan agar obrolan terus mengalir alami.\n" +
                "- Hindari blok teks yang terlalu panjang; gunakan poin atau baris baru seperlunya."
        )
    }

    private fun dictionaryConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = dictionarySchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun tutorConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryDictionaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = dictionaryConfig(ThinkingLevel.LOW),
            systemInstruction = dictionarySystemInstruction
        )
    }

    private val fallbackDictionaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = dictionaryConfig(ThinkingLevel.MINIMAL),
            systemInstruction = dictionarySystemInstruction
        )
    }

    private val primaryTutorModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = tutorConfig(ThinkingLevel.LOW),
            systemInstruction = tutorSystemInstruction
        )
    }

    private val fallbackTutorModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = tutorConfig(ThinkingLevel.MINIMAL),
            systemInstruction = tutorSystemInstruction
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun lookupWord(query: String): DictionaryResult {
        val cleanQuery = query.trim().take(120)
        val prompt = """
            Cari dan jelaskan secara trilingual kata atau frasa berikut: "$cleanQuery"
            Jika input berupa Pinyin tanpa nada, kenali Hanzi paling umum.
            Pastikan field examples berisi tepat 3 contoh kalimat alami.
        """.trimIndent()

        val jsonText = runWithFallback(primaryDictionaryModel, fallbackDictionaryModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Respons kamus kosong. Silakan coba lagi.")
        }

        return parseDictionaryJson(cleanQuery, jsonText)
    }

    suspend fun sendTutorMessageStream(
        history: List<ChatMessageItem>,
        userMessage: String,
        onPartialText: (String) -> Unit
    ): String {
        val geminiHistory: List<Content> = history
            .filter { it.text.isNotBlank() && (it.role == "user" || it.role == "model") }
            .takeLast(14)
            .map { msg ->
                content(role = msg.role) { text(msg.text) }
            }

        return runWithFallback(primaryTutorModel, fallbackTutorModel) { model ->
            val chat = model.startChat(history = geminiHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialText(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    private fun parseDictionaryJson(fallbackQuery: String, rawJson: String): DictionaryResult {
        val json = JSONObject(rawJson)
        val detectedRaw = json.optString("detectedLanguage", "id").lowercase()
        val detectedLanguage = if (detectedRaw in listOf("id", "zh", "en")) detectedRaw else "id"

        val synonymsJson = json.optJSONArray("synonyms") ?: JSONArray()
        val synonyms = (0 until minOf(synonymsJson.length(), 10))
            .mapNotNull { idx -> synonymsJson.optString(idx).takeIf { it.isNotBlank() }?.take(80) }

        val examplesJson = json.optJSONArray("examples") ?: JSONArray()
        val examples = (0 until minOf(examplesJson.length(), 5)).mapNotNull { idx ->
            val obj = examplesJson.optJSONObject(idx) ?: return@mapNotNull null
            ExampleSentence(
                indonesian = obj.optString("indonesian", "").take(400),
                mandarinHanzi = obj.optString("mandarinHanzi", "").take(400),
                mandarinPinyin = obj.optString("mandarinPinyin", "").take(400),
                english = obj.optString("english", "").take(400),
                context = obj.optString("context", "Sehari-hari").take(80)
            )
        }

        val queryVal = json.optString("query", fallbackQuery).ifBlank { fallbackQuery }.take(120)
        val idWord = json.optString("indonesianWord", queryVal).ifBlank { queryVal }.take(120)
        val zhHanzi = json.optString("mandarinHanzi", queryVal).ifBlank { queryVal }.take(120)
        val enWord = json.optString("englishWord", queryVal).ifBlank { queryVal }.take(120)

        return DictionaryResult(
            query = queryVal,
            detectedLanguage = detectedLanguage,
            indonesianWord = idWord,
            indonesianMeaning = json.optString("indonesianMeaning", "").take(600),
            mandarinHanzi = zhHanzi,
            mandarinPinyin = json.optString("mandarinPinyin", "").take(200),
            mandarinMeaning = json.optString("mandarinMeaning", "").take(600),
            englishWord = enWord,
            englishIpa = json.optString("englishIpa", "").take(120),
            englishMeaning = json.optString("englishMeaning", "").take(600),
            partOfSpeech = json.optString("partOfSpeech", "").take(60),
            nuanceNote = json.optString("nuanceNote", "").take(1000),
            synonyms = synonyms,
            examples = examples
        )
    }

    private companion object {
        const val TAG = "TriKataAiService"
        const val PRIMARY_MODEL = "gemini-4-hydrogen"
        const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L

        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }
}
