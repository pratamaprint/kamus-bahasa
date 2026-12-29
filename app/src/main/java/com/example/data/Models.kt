package com.example.data

enum class MandarinScriptMode(val label: String) {
    BOTH("台灣 + 简体"),
    TAIWAN("台灣 繁體"),
    SIMPLIFIED("简体")
}

data class ExampleSentence(
    val indonesian: String = "",
    val mandarinHanzi: String = "",
    val traditionalHanzi: String = "",
    val mandarinPinyin: String = "",
    val zhuyin: String = "",
    val english: String = "",
    val context: String = ""
)

data class HistoryEntryItem(
    val id: String = "",
    val query: String = "",
    val detectedLanguage: String = "id",
    val indonesianWord: String = "",
    val indonesianMeaning: String = "",
    val mandarinHanzi: String = "",
    val traditionalHanzi: String = "",
    val mandarinPinyin: String = "",
    val zhuyin: String = "",
    val mandarinMeaning: String = "",
    val taiwanNote: String = "",
    val englishWord: String = "",
    val englishIpa: String = "",
    val englishMeaning: String = "",
    val partOfSpeech: String = "",
    val nuanceNote: String = "",
    val synonyms: List<String> = emptyList(),
    val examples: List<ExampleSentence> = emptyList(),
    val bookmarked: Boolean = false,
    val searchCount: Long = 1L,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

data class ChatMessageItem(
    val id: Long = 0L,
    val role: String = "user",
    val text: String = "",
    val topic: String = "",
    val createdAtMillis: Long = 0L
)

data class DictionaryResult(
    val id: String = "",
    val query: String,
    val detectedLanguage: String,
    val indonesianWord: String,
    val indonesianMeaning: String,
    val mandarinHanzi: String,
    val traditionalHanzi: String = "",
    val mandarinPinyin: String,
    val zhuyin: String = "",
    val mandarinMeaning: String,
    val taiwanNote: String = "",
    val englishWord: String,
    val englishIpa: String,
    val englishMeaning: String,
    val partOfSpeech: String,
    val nuanceNote: String,
    val synonyms: List<String>,
    val examples: List<ExampleSentence>,
    val bookmarked: Boolean = false
)

fun HistoryEntryItem.toDictionaryResult(): DictionaryResult = DictionaryResult(
    id = id,
    query = query,
    detectedLanguage = detectedLanguage,
    indonesianWord = indonesianWord,
    indonesianMeaning = indonesianMeaning,
    mandarinHanzi = mandarinHanzi,
    traditionalHanzi = traditionalHanzi,
    mandarinPinyin = mandarinPinyin,
    zhuyin = zhuyin,
    mandarinMeaning = mandarinMeaning,
    taiwanNote = taiwanNote,
    englishWord = englishWord,
    englishIpa = englishIpa,
    englishMeaning = englishMeaning,
    partOfSpeech = partOfSpeech,
    nuanceNote = nuanceNote,
    synonyms = synonyms,
    examples = examples,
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
    data class Success(val items: List<HistoryEntryItem>) : HistoryUiState
    data class Error(val message: String) : HistoryUiState
}

sealed interface ChatListUiState {
    data object Loading : ChatListUiState
    data class Success(val messages: List<ChatMessageItem>) : ChatListUiState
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
        "計程車",
        "不好意思",
        "珍珠奶茶",
        "serendipity"
    )

    val tutorScenarios = listOf(
        TutorScenario(
            id = "boba_tw",
            label = "Pesan bubble tea",
            prompt = "Ayo roleplay memesan bubble tea (珍珠奶茶) di Taiwan dengan pilihan gula dan es! Gunakan Bahasa Mandarin Taiwan (繁體中文 + 注音 + Pinyin) dan terjemahan Indonesia & Inggris."
        ),
        TutorScenario(
            id = "mrt_taipei",
            label = "Naik MRT Taipei",
            prompt = "Bantu saya berlatih bertanya arah ke stasiun MRT (捷運) di Taipei dalam Bahasa Mandarin Taiwan (繁體中文 + 注音 + Pinyin), Inggris, dan penjelasan Bahasa Indonesia."
        ),
        TutorScenario(
            id = "night_market",
            label = "Pasar malam",
            prompt = "Simulasi ngobrol santai saat membeli makanan di pasar malam Taiwan (夜市). Beri kalimat alami lengkap dengan 繁體中文, 注音, Pinyin, dan artinya."
        ),
        TutorScenario(
            id = "tw_vs_cn",
            label = "Beda Taiwan & China",
            prompt = "Jelaskan contoh kosakata sehari-hari yang berbeda antara Bahasa Mandarin Taiwan dan Tiongkok daratan (seperti 計程車 vs 出租車, 捷運 vs 地鐵) lengkap dengan 注音 dan Pinyin."
        )
    )
}
