package com.example.data

import com.example.data.local.ChatMessageEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.TriKataDao
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

class TriKataRepository(
    private val dao: TriKataDao
) {
    fun observeHistory(): Flow<List<HistoryEntryItem>> =
        dao.observeHistory().map { list -> list.map { it.toDomain() } }

    fun observeChatMessages(): Flow<List<ChatMessageItem>> =
        dao.observeChatMessages().map { list -> list.map { it.toDomain() } }

    suspend fun saveLookupHistory(result: DictionaryResult): Result<String> {
        val entryId = deterministicEntryId(result.query)
        return try {
            val now = System.currentTimeMillis()
            val existing = dao.getHistoryById(entryId)
            val entity = HistoryEntity(
                id = entryId,
                query = result.query.trim().ifBlank { "kata" }.take(120),
                detectedLanguage = normalizeLang(result.detectedLanguage),
                indonesianWord = result.indonesianWord.ifBlank { result.query }.take(120),
                indonesianMeaning = result.indonesianMeaning.take(600),
                mandarinHanzi = result.mandarinHanzi.ifBlank { result.query }.take(120),
                mandarinPinyin = result.mandarinPinyin.take(200),
                mandarinMeaning = result.mandarinMeaning.take(600),
                traditionalHanzi = result.traditionalHanzi.ifBlank { result.mandarinHanzi }.take(120),
                zhuyin = result.zhuyin.take(200),
                taiwanNote = result.taiwanNote.take(800),
                englishWord = result.englishWord.ifBlank { result.query }.take(120),
                englishIpa = result.englishIpa.take(120),
                englishMeaning = result.englishMeaning.take(600),
                partOfSpeech = result.partOfSpeech.take(60),
                nuanceNote = result.nuanceNote.take(1000),
                synonymsJson = encodeSynonyms(result.synonyms),
                examplesJson = encodeExamples(result.examples),
                bookmarked = existing?.bookmarked ?: result.bookmarked,
                searchCount = (existing?.searchCount ?: 0L) + 1L,
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now
            )
            dao.upsertHistory(entity)
            Result.success(entryId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleBookmark(entryId: String, bookmarked: Boolean): Result<Unit> {
        return try {
            if (entryId.isNotBlank()) {
                dao.updateBookmark(entryId, bookmarked, System.currentTimeMillis())
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteHistoryEntry(entryId: String): Result<Unit> {
        return try {
            if (entryId.isNotBlank()) {
                dao.deleteHistoryById(entryId)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun clearUnbookmarkedHistory(): Result<Unit> {
        return try {
            dao.clearUnbookmarkedHistory()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addChatMessage(role: String, text: String, topic: String = ""): Result<Unit> {
        return try {
            val safeRole = if (role == "model") "model" else "user"
            val safeText = text.trim().take(4000)
            require(safeText.isNotEmpty()) { "Pesan tidak boleh kosong." }
            dao.insertChatMessage(
                ChatMessageEntity(
                    role = safeRole,
                    text = safeText,
                    topic = topic.take(80),
                    createdAtMillis = System.currentTimeMillis()
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun clearChatMessages(): Result<Unit> {
        return try {
            dao.clearChatMessages()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun normalizeLang(raw: String): String =
        if (raw in setOf("id", "zh", "en")) raw else "id"

    private fun HistoryEntity.toDomain(): HistoryEntryItem = HistoryEntryItem(
        id = id,
        query = query,
        detectedLanguage = detectedLanguage,
        indonesianWord = indonesianWord,
        indonesianMeaning = indonesianMeaning,
        mandarinHanzi = mandarinHanzi,
        traditionalHanzi = traditionalHanzi.ifBlank { mandarinHanzi },
        mandarinPinyin = mandarinPinyin,
        zhuyin = zhuyin,
        mandarinMeaning = mandarinMeaning,
        taiwanNote = taiwanNote,
        englishWord = englishWord,
        englishIpa = englishIpa,
        englishMeaning = englishMeaning,
        partOfSpeech = partOfSpeech,
        nuanceNote = nuanceNote,
        synonyms = decodeSynonyms(synonymsJson),
        examples = decodeExamples(examplesJson),
        bookmarked = bookmarked,
        searchCount = searchCount,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )

    private fun ChatMessageEntity.toDomain(): ChatMessageItem = ChatMessageItem(
        id = id,
        role = role,
        text = text,
        topic = topic,
        createdAtMillis = createdAtMillis
    )

    private fun encodeSynonyms(items: List<String>): String {
        val array = JSONArray()
        items.take(10).forEach { array.put(it.take(80)) }
        return array.toString()
    }

    private fun decodeSynonyms(raw: String): List<String> = try {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { idx -> array.optString(idx).takeIf { it.isNotBlank() } }
    } catch (_: Exception) {
        emptyList()
    }

    private fun encodeExamples(items: List<ExampleSentence>): String {
        val array = JSONArray()
        items.take(5).forEach { item ->
            array.put(
                JSONObject().apply {
                    put("indonesian", item.indonesian.take(400))
                    put("mandarinHanzi", item.mandarinHanzi.take(400))
                    put("traditionalHanzi", item.traditionalHanzi.take(400))
                    put("mandarinPinyin", item.mandarinPinyin.take(400))
                    put("zhuyin", item.zhuyin.take(400))
                    put("english", item.english.take(400))
                    put("context", item.context.take(80))
                }
            )
        }
        return array.toString()
    }

    private fun decodeExamples(raw: String): List<ExampleSentence> = try {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { idx ->
            val obj = array.optJSONObject(idx) ?: return@mapNotNull null
            val simp = obj.optString("mandarinHanzi", "")
            val trad = obj.optString("traditionalHanzi", simp).ifBlank { simp }
            ExampleSentence(
                indonesian = obj.optString("indonesian", ""),
                mandarinHanzi = simp,
                traditionalHanzi = trad,
                mandarinPinyin = obj.optString("mandarinPinyin", ""),
                zhuyin = obj.optString("zhuyin", ""),
                english = obj.optString("english", ""),
                context = obj.optString("context", "")
            )
        }
    } catch (_: Exception) {
        emptyList()
    }

    companion object {
        fun deterministicEntryId(rawQuery: String): String {
            val normalized = rawQuery.trim().lowercase()
            val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
            val hex = digest.take(12).joinToString("") { "%02x".format(it) }
            return "w_$hex"
        }
    }
}
