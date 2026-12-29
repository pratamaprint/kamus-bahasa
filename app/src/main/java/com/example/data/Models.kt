package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
data class ExampleSentence(
    val indonesian: String = "",
    val mandarinHanzi: String = "",
    val mandarinPinyin: String = "",
    val english: String = "",
    val context: String = ""
) {
    fun toFirestoreMap(): Map<String, String> = mapOf(
        "indonesian" to indonesian.take(400),
        "mandarinHanzi" to mandarinHanzi.take(400),
        "mandarinPinyin" to mandarinPinyin.take(400),
        "english" to english.take(400),
        "context" to context.take(80)
    )

    companion object {
        fun fromMap(raw: Map<*, *>): ExampleSentence = ExampleSentence(
            indonesian = raw["indonesian"] as? String ?: "",
            mandarinHanzi = raw["mandarinHanzi"] as? String ?: "",
            mandarinPinyin = raw["mandarinPinyin"] as? String ?: "",
            english = raw["english"] as? String ?: "",
            context = raw["context"] as? String ?: ""
        )
    }
}

@Keep
@IgnoreExtraProperties
data class HistoryEntryDoc(
    @DocumentId val id: String = "",
    val query: String = "",
    val detectedLanguage: String = "id",
    val indonesianWord: String = "",
    val indonesianMeaning: String = "",
    val mandarinHanzi: String = "",
    val mandarinPinyin: String = "",
    val mandarinMeaning: String = "",
    val englishWord: String = "",
    val englishIpa: String = "",
    val englishMeaning: String = "",
    val partOfSpeech: String = "",
    val nuanceNote: String = "",
    val synonyms: List<String> = emptyList(),
    val examples: List<Map<String, Any>> = emptyList(),
    val bookmarked: Boolean = false,
    val searchCount: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun exampleList(): List<ExampleSentence> =
        examples.map { ExampleSentence.fromMap(it) }
}

@Keep
@IgnoreExtraProperties
data class ChatMessageDoc(
    @DocumentId val id: String = "",
    val role: String = "user",
    val text: String = "",
    val topic: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class DictionaryResult(
    val id: String = "",
    val query: String,
    val detectedLanguage: String,
    val indonesianWord: String,
    val indonesianMeaning: String,
    val mandarinHanzi: String,
    val mandarinPinyin: String,
    val mandarinMeaning: String,
    val englishWord: String,
    val englishIpa: String,
    val englishMeaning: String,
    val partOfSpeech: String,
    val nuanceNote: String,
    val synonyms: List<String>,
    val examples: List<ExampleSentence>,
    val bookmarked: Boolean = false
)

fun HistoryEntryDoc.toDictionaryResult(): DictionaryResult = DictionaryResult(
    id = id,
    query = query,
    detectedLanguage = detectedLanguage,
    indonesianWord = indonesianWord,
    indonesianMeaning = indonesianMeaning,
    mandarinHanzi = mandarinHanzi,
    mandarinPinyin = mandarinPinyin,
    mandarinMeaning = mandarinMeaning,
    englishWord = englishWord,
    englishIpa = englishIpa,
    englishMeaning = englishMeaning,
    partOfSpeech = partOfSpeech,
    nuanceNote = nuanceNote,
    synonyms = synonyms,
    examples = exampleList(),
    bookmarked = bookmarked
)

sealed interface DictionaryUiState {
    data object Idle : DictionaryUiState
    data class Loading(val query: String) : DictionaryUiState
    data class Success(val result: DictionaryResult) : DictionaryUiState
    data class Error(val message: String, val query: String) : DictionaryUiState
}

sealed interface HistoryUiState {
    data object Loading : HistoryUiState
    data class Success(val items: List<HistoryEntryDoc>) : HistoryUiState
    data class Error(val message: String) : HistoryUiState
}

sealed interface ChatListUiState {
    data object Loading : ChatListUiState
    data class Success(val messages: List<ChatMessageDoc>) : ChatListUiState
    data class Error(val message: String) : ChatListUiState
}

data class TutorScenario(
    val id: String,
    val label: String,
    val prompt: String
)

object SamplePrompts {
    val quickSearches = listOf(
        "terima kasih",
        "selamat pagi",
        "学习",
        "serendipity",
        "makan bersama",
        "加油"
    )

    val tutorScenarios = listOf(
        TutorScenario(
            id = "cafe",
            label = "Pesan kopi",
            prompt = "Ayo latihan roleplay memesan kopi di kafe dalam Bahasa Mandarin dan Inggris. Mulai sebagai barista!"
        ),
        TutorScenario(
            id = "office",
            label = "Percakapan kantor",
            prompt = "Bantu saya berlatih memperkenalkan diri di rapat kantor dalam Bahasa Mandarin (lengkap dengan pinyin) dan Inggris."
        ),
        TutorScenario(
            id = "travel",
            label = "Tanya arah",
            prompt = "Mari simulasi bertanya arah ke stasiun kereta dalam Bahasa Mandarin dan Inggris, dengan penjelasan santai Bahasa Indonesia."
        ),
        TutorScenario(
            id = "grammar",
            label = "Beda nuansa",
            prompt = "Jelaskan secara singkat perbedaan pemakaian 了 (le) dalam Bahasa Mandarin dengan contoh yang mudah dipahami."
        )
    )
}
