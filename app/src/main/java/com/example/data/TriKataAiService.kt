package com.example.data

import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

private class TransientHttpException(val statusCode: Int, message: String) : IOException(message)

class TriKataAiService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun isApiKeyConfigured(): Boolean {
        val key = BuildConfig.GEMINI_API_KEY.trim()
        return key.isNotEmpty() && key != "MY_GEMINI_API_KEY"
    }

    private fun requireApiKey(): String {
        val key = BuildConfig.GEMINI_API_KEY.trim()
        if (key.isEmpty() || key == "MY_GEMINI_API_KEY") {
            throw IllegalStateException(
                "GEMINI_API_KEY belum diatur. Tambahkan kunci API Gemini melalui panel Secrets di AI Studio lalu bangun ulang aplikasi."
            )
        }
        return key
    }

    private fun dictionarySystemInstructionText(): String =
        "Anda adalah TriKata, kamus profesional Bahasa Indonesia, Mandarin Taiwan (繁體中文 Traditional Chinese + 注音符号 Bopomofo akurat), " +
            "Mandarin Tiongkok Daratan (简体中文 Simplified Chinese + Hanyu Pinyin bernada akurat), dan Bahasa Inggris (dengan transkripsi IPA).\n" +
            "- Jika pengguna memasukkan kata dalam Bahasa Indonesia, Inggris, Hanzi Sederhana, Hanzi Tradisional, Pinyin, maupun Zhuyin (注音), berikan padanan paling alami di semua bahasa.\n" +
            "- Untuk field traditionalHanzi, selalu isi aksara Tradisional standar Taiwan beserta istilah khas Taiwan bila berbeda (mis. 計程車, 捷運, 影片, 訊息).\n" +
            "- Untuk field zhuyin, isi notasi Bopomofo Taiwan yang akurat lengkap dengan tanda nada (ˊ ˇ ˋ ˙).\n" +
            "- Untuk field taiwanNote, jelaskan singkat dalam Bahasa Indonesia jika ada perbedaan istilah atau pengucapan antara Taiwan dan Tiongkok daratan (atau tips sopan santun khas Taiwan).\n" +
            "- Selalu beri 3 contoh kalimat alami kehidupan sehari-hari lengkap dengan traditionalHanzi, mandarinHanzi, zhuyin, mandarinPinyin, indonesian, dan english."

    private fun tutorSystemInstructionText(scriptMode: MandarinScriptMode): String {
        val scriptPreference = when (scriptMode) {
            MandarinScriptMode.TAIWAN ->
                "Prioritaskan Bahasa Mandarin Taiwan (繁體中文) lengkap dengan 注音 (Bopomofo) + Pinyin + arti Bahasa Indonesia & Inggris."
            MandarinScriptMode.SIMPLIFIED ->
                "Prioritaskan Bahasa Mandarin Umum (简体中文) lengkap dengan Pinyin bernada + arti Bahasa Indonesia & Inggris."
            MandarinScriptMode.BOTH ->
                "Tampilkan Bahasa Mandarin Taiwan (繁體中文 + 注音) sekaligus versi Umum (简体中文 bila berbeda + Pinyin bernada), lalu arti Bahasa Indonesia & Inggris."
        }
        return "Anda adalah Tutor TriKata, teman belajar bahasa yang hangat, sabar, dan interaktif untuk penutur Bahasa Indonesia " +
            "yang mempelajari Bahasa Mandarin Taiwan (國語), Mandarin Umum (普通話), dan Bahasa Inggris.\n" +
            "Pedoman percakapan:\n" +
            "- $scriptPreference\n" +
            "- Tulis singkat, alami, ramah, dan mudah dibaca di layar ponsel.\n" +
            "- Jika ada perbedaan kata atau nuansa sopan antara Taiwan dan Tiongkok daratan, sebutkan secara ringkas.\n" +
            "- Jika pengguna melakukan kesalahan tata bahasa atau pilihan kata, koreksi dengan lembut dan berikan versi alami.\n" +
            "- Akhiri balasan dengan satu pertanyaan atau latihan ringan agar percakapan terus hidup."
    }

    private fun buildDictionaryResponseSchema(): JSONObject = JSONObject().apply {
        put("type", "OBJECT")
        put(
            "properties",
            JSONObject().apply {
                put("query", JSONObject().put("type", "STRING"))
                put(
                    "detectedLanguage",
                    JSONObject()
                        .put("type", "STRING")
                        .put("enum", JSONArray(listOf("id", "zh", "en")))
                )
                put("indonesianWord", JSONObject().put("type", "STRING"))
                put("indonesianMeaning", JSONObject().put("type", "STRING"))
                put("traditionalHanzi", JSONObject().put("type", "STRING"))
                put("zhuyin", JSONObject().put("type", "STRING"))
                put("mandarinHanzi", JSONObject().put("type", "STRING"))
                put("mandarinPinyin", JSONObject().put("type", "STRING"))
                put("mandarinMeaning", JSONObject().put("type", "STRING"))
                put("taiwanNote", JSONObject().put("type", "STRING"))
                put("englishWord", JSONObject().put("type", "STRING"))
                put("englishIpa", JSONObject().put("type", "STRING"))
                put("englishMeaning", JSONObject().put("type", "STRING"))
                put("partOfSpeech", JSONObject().put("type", "STRING"))
                put("nuanceNote", JSONObject().put("type", "STRING"))
                put(
                    "synonyms",
                    JSONObject()
                        .put("type", "ARRAY")
                        .put("items", JSONObject().put("type", "STRING"))
                )
                put(
                    "examples",
                    JSONObject()
                        .put("type", "ARRAY")
                        .put(
                            "items",
                            JSONObject()
                                .put("type", "OBJECT")
                                .put(
                                    "properties",
                                    JSONObject().apply {
                                        put("indonesian", JSONObject().put("type", "STRING"))
                                        put("traditionalHanzi", JSONObject().put("type", "STRING"))
                                        put("mandarinHanzi", JSONObject().put("type", "STRING"))
                                        put("zhuyin", JSONObject().put("type", "STRING"))
                                        put("mandarinPinyin", JSONObject().put("type", "STRING"))
                                        put("english", JSONObject().put("type", "STRING"))
                                        put("context", JSONObject().put("type", "STRING"))
                                    }
                                )
                                .put(
                                    "required",
                                    JSONArray(
                                        listOf(
                                            "indonesian",
                                            "traditionalHanzi",
                                            "mandarinHanzi",
                                            "zhuyin",
                                            "mandarinPinyin",
                                            "english",
                                            "context"
                                        )
                                    )
                                )
                        )
                )
            }
        )
        put(
            "required",
            JSONArray(
                listOf(
                    "query", "detectedLanguage",
                    "indonesianWord", "indonesianMeaning",
                    "traditionalHanzi", "zhuyin",
                    "mandarinHanzi", "mandarinPinyin", "mandarinMeaning",
                    "taiwanNote",
                    "englishWord", "englishIpa", "englishMeaning",
                    "partOfSpeech", "nuanceNote", "synonyms", "examples"
                )
            )
        )
    }

    private suspend fun <T> runWithFallback(
        block: suspend (model: String, thinkingLevel: String) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                block(PRIMARY_MODEL, "LOW")
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: TransientHttpException) {
            Log.w(TAG, "Primary model returned HTTP ${e.statusCode}; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) {
            block(FALLBACK_MODEL, "MINIMAL")
        }
    }

    suspend fun lookupWord(query: String): DictionaryResult = withContext(Dispatchers.IO) {
        val apiKey = requireApiKey()
        val cleanQuery = query.trim().take(120)
        val prompt = """
            Cari dan jelaskan secara lengkap untuk kata atau frasa: "$cleanQuery"
            Sertakan Bahasa Indonesia, Mandarin Taiwan (繁體中文 + 注音符号), Mandarin Umum (简体中文 + Pinyin), dan Bahasa Inggris (IPA).
            Jika input berupa Pinyin atau Zhuyin tanpa/dengan nada, kenali kata paling umum.
            Pastikan field examples berisi tepat 3 contoh kalimat sehari-hari yang alami.
        """.trimIndent()

        val jsonText = runWithFallback { model, thinkingLevel ->
            val payload = JSONObject().apply {
                put(
                    "system_instruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", dictionarySystemInstructionText())))
                )
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                    )
                )
                put(
                    "generationConfig",
                    JSONObject().apply {
                        put("responseMimeType", "application/json")
                        put("responseSchema", buildDictionaryResponseSchema())
                        put("maxOutputTokens", 4096)
                        put("thinkingConfig", JSONObject().put("thinkingLevel", thinkingLevel))
                    }
                )
            }

            val url = "$BASE_URL/models/$model:generateContent"
            val request = Request.Builder()
                .url(url)
                .addHeader("x-goog-api-key", apiKey)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw buildApiException(response.code, body)
                }
                extractTextFromCandidate(body)
            }
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Respons kamus kosong. Silakan coba lagi.")
        }

        parseDictionaryJson(cleanQuery, jsonText)
    }

    suspend fun sendTutorMessageStream(
        history: List<ChatMessageItem>,
        userMessage: String,
        scriptMode: MandarinScriptMode,
        onPartialText: (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val apiKey = requireApiKey()

        // Normalize alternating user/model turns so Gemini REST API never rejects orphaned turns.
        val normalizedTurns = mutableListOf<Pair<String, String>>()
        history
            .filter { it.text.isNotBlank() && (it.role == "user" || it.role == "model") }
            .takeLast(14)
            .forEach { msg ->
                if (normalizedTurns.isEmpty() && msg.role != "user") {
                    return@forEach
                }
                val last = normalizedTurns.lastOrNull()
                if (last != null && last.first == msg.role) {
                    normalizedTurns[normalizedTurns.lastIndex] = last.first to (last.second + "\n" + msg.text)
                } else {
                    normalizedTurns.add(msg.role to msg.text)
                }
            }

        val lastTurn = normalizedTurns.lastOrNull()
        if (lastTurn != null && lastTurn.first == "user") {
            normalizedTurns[normalizedTurns.lastIndex] = "user" to (lastTurn.second + "\n" + userMessage)
        } else {
            normalizedTurns.add("user" to userMessage)
        }

        val contentsArray = JSONArray()
        normalizedTurns.forEach { (role, text) ->
            contentsArray.put(
                JSONObject()
                    .put("role", role)
                    .put("parts", JSONArray().put(JSONObject().put("text", text)))
            )
        }

        runWithFallback { model, thinkingLevel ->
            val payload = JSONObject().apply {
                put(
                    "system_instruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", tutorSystemInstructionText(scriptMode))))
                )
                put("contents", contentsArray)
                put(
                    "generationConfig",
                    JSONObject().apply {
                        put("maxOutputTokens", 2048)
                        put("thinkingConfig", JSONObject().put("thinkingLevel", thinkingLevel))
                    }
                )
            }

            val url = "$BASE_URL/models/$model:streamGenerateContent?alt=sse"
            val request = Request.Builder()
                .url(url)
                .addHeader("x-goog-api-key", apiKey)
                .addHeader("Accept", "text/event-stream")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errorBody = response.body?.string().orEmpty()
                    throw buildApiException(response.code, errorBody)
                }

                val buffer = StringBuilder()
                val source = response.body?.byteStream()?.bufferedReader(Charsets.UTF_8)
                    ?: throw IllegalStateException("Respons streaming kosong.")

                source.use { reader ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val line = reader.readLine() ?: break
                        if (!line.startsWith("data:")) continue
                        val data = line.removePrefix("data:").trim()
                        if (data.isEmpty() || data == "[DONE]") continue
                        val delta = extractTextFromCandidate(data)
                        if (delta.isNotEmpty()) {
                            buffer.append(delta)
                            val snapshot = buffer.toString()
                            withContext(Dispatchers.Main) {
                                onPartialText(snapshot)
                            }
                        }
                    }
                }
                buffer.toString()
            }
        }
    }

    private fun extractTextFromCandidate(rawJson: String): String {
        val root = JSONObject(rawJson)
        val candidates = root.optJSONArray("candidates") ?: return ""
        if (candidates.length() == 0) return ""
        val parts = candidates.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts") ?: return ""
        val textBuilder = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            if (part.optBoolean("thought", false)) continue
            textBuilder.append(part.optString("text", ""))
        }
        return textBuilder.toString()
    }

    private fun buildApiException(statusCode: Int, body: String): Exception {
        val parsedMessage = try {
            JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            ""
        }.ifBlank { "Kesalahan server Gemini (HTTP $statusCode)." }

        return if (statusCode == 429 || statusCode == 503 || statusCode == 504) {
            TransientHttpException(statusCode, parsedMessage)
        } else {
            IllegalStateException(parsedMessage)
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
            val simp = obj.optString("mandarinHanzi", "").take(400)
            val trad = obj.optString("traditionalHanzi", simp).ifBlank { simp }.take(400)
            ExampleSentence(
                indonesian = obj.optString("indonesian", "").take(400),
                mandarinHanzi = simp,
                traditionalHanzi = trad,
                mandarinPinyin = obj.optString("mandarinPinyin", "").take(400),
                zhuyin = obj.optString("zhuyin", "").take(400),
                english = obj.optString("english", "").take(400),
                context = obj.optString("context", "Sehari-hari").take(80)
            )
        }

        val queryVal = json.optString("query", fallbackQuery).ifBlank { fallbackQuery }.take(120)
        val idWord = json.optString("indonesianWord", queryVal).ifBlank { queryVal }.take(120)
        val zhHanzi = json.optString("mandarinHanzi", queryVal).ifBlank { queryVal }.take(120)
        val tradHanzi = json.optString("traditionalHanzi", zhHanzi).ifBlank { zhHanzi }.take(120)
        val enWord = json.optString("englishWord", queryVal).ifBlank { queryVal }.take(120)

        return DictionaryResult(
            query = queryVal,
            detectedLanguage = detectedLanguage,
            indonesianWord = idWord,
            indonesianMeaning = json.optString("indonesianMeaning", "").take(600),
            mandarinHanzi = zhHanzi,
            traditionalHanzi = tradHanzi,
            mandarinPinyin = json.optString("mandarinPinyin", "").take(200),
            zhuyin = json.optString("zhuyin", "").take(200),
            mandarinMeaning = json.optString("mandarinMeaning", "").take(600),
            taiwanNote = json.optString("taiwanNote", "").take(800),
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
        const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        const val PRIMARY_MODEL = "gemini-3.8-flash"
        const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
    }
}
