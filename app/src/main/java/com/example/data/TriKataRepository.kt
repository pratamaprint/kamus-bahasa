package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

class TriKataRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Silakan masuk dengan Google terlebih dahulu.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Akun pengguna telah berubah." }
        }
        return uid
    }

    fun observeHistory(userId: String): Flow<List<HistoryEntryDoc>> = flow {
        val path = "users/$userId/history"
        emitAll(
            db.collection("users").document(userId).collection("history")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        HistoryEntryDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeChatMessages(userId: String): Flow<List<ChatMessageDoc>> = flow {
        val path = "users/$userId/chat_messages"
        emitAll(
            db.collection("users").document(userId).collection("chat_messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessageDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveLookupHistory(
        userId: String,
        result: DictionaryResult
    ): Result<String> {
        val entryId = deterministicEntryId(result.query)
        val path = "users/$userId/history/$entryId"
        return try {
            requireUserId(userId)
            val docRef = db.collection("users").document(userId)
                .collection("history").document(entryId)
            val existing = docRef.get().await()

            val examplesPayload = result.examples.take(5).map { it.toFirestoreMap() }
            val synonymsPayload = result.synonyms.take(10).map { it.take(80) }

            if (existing.exists()) {
                val prevCount = existing.getLong("searchCount") ?: 1L
                val nextCount = (prevCount + 1L).coerceIn(1L, 100000L)
                docRef.update(
                    mapOf(
                        "query" to result.query.trim().ifBlank { "kata" }.take(120),
                        "detectedLanguage" to normalizeLang(result.detectedLanguage),
                        "indonesianWord" to result.indonesianWord.ifBlank { result.query }.take(120),
                        "indonesianMeaning" to result.indonesianMeaning.take(600),
                        "mandarinHanzi" to result.mandarinHanzi.ifBlank { result.query }.take(120),
                        "mandarinPinyin" to result.mandarinPinyin.take(200),
                        "mandarinMeaning" to result.mandarinMeaning.take(600),
                        "englishWord" to result.englishWord.ifBlank { result.query }.take(120),
                        "englishIpa" to result.englishIpa.take(120),
                        "englishMeaning" to result.englishMeaning.take(600),
                        "partOfSpeech" to result.partOfSpeech.take(60),
                        "nuanceNote" to result.nuanceNote.take(1000),
                        "synonyms" to synonymsPayload,
                        "examples" to examplesPayload,
                        "searchCount" to nextCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "query" to result.query.trim().ifBlank { "kata" }.take(120),
                        "detectedLanguage" to normalizeLang(result.detectedLanguage),
                        "indonesianWord" to result.indonesianWord.ifBlank { result.query }.take(120),
                        "indonesianMeaning" to result.indonesianMeaning.take(600),
                        "mandarinHanzi" to result.mandarinHanzi.ifBlank { result.query }.take(120),
                        "mandarinPinyin" to result.mandarinPinyin.take(200),
                        "mandarinMeaning" to result.mandarinMeaning.take(600),
                        "englishWord" to result.englishWord.ifBlank { result.query }.take(120),
                        "englishIpa" to result.englishIpa.take(120),
                        "englishMeaning" to result.englishMeaning.take(600),
                        "partOfSpeech" to result.partOfSpeech.take(60),
                        "nuanceNote" to result.nuanceNote.take(1000),
                        "synonyms" to synonymsPayload,
                        "examples" to examplesPayload,
                        "bookmarked" to result.bookmarked,
                        "searchCount" to 1L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(entryId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleBookmark(
        userId: String,
        entryId: String,
        bookmarked: Boolean
    ): Result<Unit> {
        val path = "users/$userId/history/$entryId"
        return try {
            requireUserId(userId)
            require(entryId.isNotBlank()) { "Entry ID cannot be blank" }
            db.collection("users").document(userId)
                .collection("history").document(entryId)
                .update(
                    mapOf(
                        "bookmarked" to bookmarked,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteHistoryEntry(userId: String, entryId: String): Result<Unit> {
        val path = "users/$userId/history/$entryId"
        return try {
            requireUserId(userId)
            require(entryId.isNotBlank()) { "Entry ID cannot be blank" }
            db.collection("users").document(userId)
                .collection("history").document(entryId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearUnbookmarkedHistory(
        userId: String,
        entries: List<HistoryEntryDoc>
    ): Result<Unit> {
        val path = "users/$userId/history"
        return try {
            requireUserId(userId)
            val targets = entries.filter { !it.bookmarked && it.id.isNotBlank() }
            if (targets.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            targets.take(400).forEach { entry ->
                val ref = db.collection("users").document(userId)
                    .collection("history").document(entry.id)
                batch.delete(ref)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addChatMessage(
        userId: String,
        role: String,
        text: String,
        topic: String = ""
    ): Result<Unit> {
        val path = "users/$userId/chat_messages"
        return try {
            requireUserId(userId)
            val safeRole = if (role == "model") "model" else "user"
            val safeText = text.trim().take(4000)
            require(safeText.isNotEmpty()) { "Pesan tidak boleh kosong." }
            val docRef = db.collection("users").document(userId)
                .collection("chat_messages").document()
            docRef.set(
                mapOf(
                    "role" to safeRole,
                    "text" to safeText,
                    "topic" to topic.take(80),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearChatMessages(
        userId: String,
        messages: List<ChatMessageDoc>
    ): Result<Unit> {
        val path = "users/$userId/chat_messages"
        return try {
            requireUserId(userId)
            val valid = messages.filter { it.id.isNotBlank() }
            if (valid.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            valid.take(400).forEach { msg ->
                val ref = db.collection("users").document(userId)
                    .collection("chat_messages").document(msg.id)
                batch.delete(ref)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun normalizeLang(raw: String): String =
        if (raw in setOf("id", "zh", "en")) raw else "id"

    companion object {
        fun deterministicEntryId(rawQuery: String): String {
            val normalized = rawQuery.trim().lowercase()
            val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
            val hex = digest.take(12).joinToString("") { "%02x".format(it) }
            return "w_$hex"
        }
    }
}
