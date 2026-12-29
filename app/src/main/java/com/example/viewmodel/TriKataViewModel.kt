package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.SpeechSegment
import com.example.data.ChatListUiState
import com.example.data.ChatMessageItem
import com.example.data.DictionaryResult
import com.example.data.DictionaryUiState
import com.example.data.HistoryEntryItem
import com.example.data.HistoryUiState
import com.example.data.MandarinScriptMode
import com.example.data.TriKataAiService
import com.example.data.TriKataRepository
import com.example.data.toDictionaryResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab { DICTIONARY, TUTOR, HISTORY }

data class AutoSpeakPayload(
    val key: String,
    val segments: List<SpeechSegment>
)

class TriKataViewModel(
    private val repository: TriKataRepository,
    private val aiService: TriKataAiService
) : ViewModel() {

    val isApiKeyConfigured: Boolean = aiService.isApiKeyConfigured()

    private val _selectedTab = MutableStateFlow(AppTab.DICTIONARY)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _dictionaryState = MutableStateFlow<DictionaryUiState>(DictionaryUiState.Idle)
    val dictionaryState: StateFlow<DictionaryUiState> = _dictionaryState.asStateFlow()

    private val _scriptMode = MutableStateFlow(MandarinScriptMode.BOTH)
    val scriptMode: StateFlow<MandarinScriptMode> = _scriptMode.asStateFlow()

    private val _slowMode = MutableStateFlow(false)
    val slowMode: StateFlow<Boolean> = _slowMode.asStateFlow()

    private val _autoVoiceEnabled = MutableStateFlow(true)
    val autoVoiceEnabled: StateFlow<Boolean> = _autoVoiceEnabled.asStateFlow()

    private val _tutorInput = MutableStateFlow("")
    val tutorInput: StateFlow<String> = _tutorInput.asStateFlow()

    private val _isTutorResponding = MutableStateFlow(false)
    val isTutorResponding: StateFlow<Boolean> = _isTutorResponding.asStateFlow()

    private val _streamingTutorText = MutableStateFlow<String?>(null)
    val streamingTutorText: StateFlow<String?> = _streamingTutorText.asStateFlow()

    private val _tutorError = MutableStateFlow<String?>(null)
    val tutorError: StateFlow<String?> = _tutorError.asStateFlow()

    private val _toastEvent = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvent = _toastEvent.asSharedFlow()

    private val _autoSpeakEvent = MutableSharedFlow<AutoSpeakPayload>(extraBufferCapacity = 2)
    val autoSpeakEvent = _autoSpeakEvent.asSharedFlow()

    val historyState: StateFlow<HistoryUiState> = repository.observeHistory()
        .map<List<HistoryEntryItem>, HistoryUiState> { HistoryUiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing history", error)
            emit(HistoryUiState.Error(error.message ?: "Gagal memuat riwayat pencarian."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = HistoryUiState.Loading
        )

    val chatState: StateFlow<ChatListUiState> = repository.observeChatMessages()
        .map<List<ChatMessageItem>, ChatListUiState> { ChatListUiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing chat messages", error)
            emit(ChatListUiState.Error(error.message ?: "Gagal memuat obrolan."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ChatListUiState.Loading
        )

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun updateSearchQuery(value: String) {
        _searchQuery.value = value
    }

    fun setScriptMode(mode: MandarinScriptMode) {
        _scriptMode.value = mode
    }

    fun toggleSlowMode() {
        _slowMode.value = !_slowMode.value
    }

    fun toggleAutoVoice() {
        val next = !_autoVoiceEnabled.value
        _autoVoiceEnabled.value = next
        _toastEvent.tryEmit(
            if (next) "Suara otomatis aktif" else "Suara otomatis dimatikan"
        )
    }

    fun updateTutorInput(value: String) {
        _tutorInput.value = value
    }

    fun searchWord(rawQuery: String = _searchQuery.value) {
        val cleanQuery = rawQuery.trim()
        if (cleanQuery.isEmpty()) {
            _toastEvent.tryEmit("Masukkan kata atau frasa yang ingin dicari.")
            return
        }
        _searchQuery.value = cleanQuery
        _selectedTab.value = AppTab.DICTIONARY
        _dictionaryState.value = DictionaryUiState.Loading(cleanQuery)

        viewModelScope.launch {
            try {
                val result = aiService.lookupWord(cleanQuery)
                val existingBookmark = (historyState.value as? HistoryUiState.Success)
                    ?.items
                    ?.firstOrNull { it.id == TriKataRepository.deterministicEntryId(result.query) }
                    ?.bookmarked ?: false

                val saveResult = repository.saveLookupHistory(
                    result = result.copy(bookmarked = existingBookmark)
                )
                val savedId = saveResult.getOrDefault(
                    TriKataRepository.deterministicEntryId(result.query)
                )
                if (saveResult.isFailure) {
                    _toastEvent.tryEmit("Hasil berhasil dimuat, namun riwayat belum tersimpan.")
                }

                val finalResult = result.copy(id = savedId, bookmarked = existingBookmark)
                _dictionaryState.value = DictionaryUiState.Success(finalResult)

                if (_autoVoiceEnabled.value) {
                    val primaryLang = if (_scriptMode.value == MandarinScriptMode.SIMPLIFIED) "zh-cn" else "zh-tw"
                    val primaryText = if (_scriptMode.value == MandarinScriptMode.SIMPLIFIED) {
                        finalResult.mandarinHanzi
                    } else {
                        finalResult.traditionalHanzi.ifBlank { finalResult.mandarinHanzi }
                    }
                    val firstExample = finalResult.examples.firstOrNull()
                    val segments = buildList {
                        add(SpeechSegment(primaryText, primaryLang))
                        if (firstExample != null) {
                            val exText = if (_scriptMode.value == MandarinScriptMode.SIMPLIFIED) {
                                firstExample.mandarinHanzi
                            } else {
                                firstExample.traditionalHanzi.ifBlank { firstExample.mandarinHanzi }
                            }
                            if (exText.isNotBlank()) {
                                add(SpeechSegment(exText, primaryLang))
                            }
                        }
                    }
                    _autoSpeakEvent.tryEmit(
                        AutoSpeakPayload(key = "auto_dict_$savedId", segments = segments)
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Dictionary lookup timed out", e)
                _dictionaryState.value = DictionaryUiState.Error(
                    message = "Waktu koneksi habis. Periksa jaringan lalu coba lagi.",
                    query = cleanQuery
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Dictionary lookup failed", e)
                _dictionaryState.value = DictionaryUiState.Error(
                    message = e.localizedMessage ?: "Gagal mencari kata. Silakan coba lagi.",
                    query = cleanQuery
                )
            }
        }
    }

    fun openHistoryEntry(entry: HistoryEntryItem) {
        _searchQuery.value = entry.query
        _dictionaryState.value = DictionaryUiState.Success(entry.toDictionaryResult())
        _selectedTab.value = AppTab.DICTIONARY
    }

    fun toggleBookmark(entryId: String, currentBookmarked: Boolean) {
        if (entryId.isBlank()) return
        val next = !currentBookmarked
        viewModelScope.launch {
            val res = repository.toggleBookmark(entryId, next)
            if (res.isSuccess) {
                val current = _dictionaryState.value
                if (current is DictionaryUiState.Success && current.result.id == entryId) {
                    _dictionaryState.value = DictionaryUiState.Success(
                        current.result.copy(bookmarked = next)
                    )
                }
                _toastEvent.tryEmit(
                    if (next) "Disimpan ke daftar kosakata" else "Dihapus dari tersimpan"
                )
            } else {
                _toastEvent.tryEmit("Gagal memperbarui penanda simpan.")
            }
        }
    }

    fun deleteHistoryEntry(entryId: String) {
        viewModelScope.launch {
            val res = repository.deleteHistoryEntry(entryId)
            if (res.isFailure) {
                _toastEvent.tryEmit("Gagal menghapus riwayat.")
            }
        }
    }

    fun clearUnbookmarkedHistory() {
        viewModelScope.launch {
            val res = repository.clearUnbookmarkedHistory()
            if (res.isSuccess) {
                _toastEvent.tryEmit("Riwayat pencarian dibersihkan.")
            } else {
                _toastEvent.tryEmit("Gagal membersihkan riwayat.")
            }
        }
    }

    fun practiceWordInTutor(result: DictionaryResult) {
        val trad = result.traditionalHanzi.ifBlank { result.mandarinHanzi }
        val zhuyinPart = if (result.zhuyin.isNotBlank()) " / 注音: ${result.zhuyin}" else ""
        val prompt =
            "Ayo berlatih memakai kata \"${result.indonesianWord}\" (Taiwan 繁體: $trad$zhuyinPart, Umum 简体: ${result.mandarinHanzi} / ${result.mandarinPinyin}, Inggris: ${result.englishWord}) dalam percakapan sehari-hari yang alami!"
        _selectedTab.value = AppTab.TUTOR
        sendTutorMessage(prompt, topic = result.indonesianWord.take(40))
    }

    fun sendTutorMessage(rawMessage: String = _tutorInput.value, topic: String = "") {
        val message = rawMessage.trim()
        if (message.isEmpty() || _isTutorResponding.value) return

        val existingHistory = (chatState.value as? ChatListUiState.Success)?.messages.orEmpty()
        _tutorInput.value = ""
        _tutorError.value = null
        _isTutorResponding.value = true
        _streamingTutorText.value = ""

        viewModelScope.launch {
            try {
                repository.addChatMessage(
                    role = "user",
                    text = message,
                    topic = topic
                )

                val fullReply = aiService.sendTutorMessageStream(
                    history = existingHistory,
                    userMessage = message,
                    scriptMode = _scriptMode.value,
                    onPartialText = { partial ->
                        _streamingTutorText.value = partial
                    }
                )

                _streamingTutorText.value = null
                _isTutorResponding.value = false

                if (fullReply.isNotBlank()) {
                    repository.addChatMessage(
                        role = "model",
                        text = fullReply,
                        topic = topic
                    )
                    if (_autoVoiceEnabled.value) {
                        val cjkPhrases = CJK_EXTRACT_REGEX.findAll(fullReply)
                            .map { it.value }
                            .distinct()
                            .take(3)
                            .joinToString("，")
                        val preferredZh = if (_scriptMode.value == MandarinScriptMode.SIMPLIFIED) "zh-cn" else "zh-tw"
                        val segments = if (cjkPhrases.isNotBlank()) {
                            listOf(SpeechSegment(cjkPhrases, preferredZh))
                        } else {
                            listOf(SpeechSegment(fullReply.replace("*", "").take(220), "id"))
                        }
                        _autoSpeakEvent.tryEmit(
                            AutoSpeakPayload(
                                key = "auto_tutor_${System.currentTimeMillis()}",
                                segments = segments
                            )
                        )
                    }
                } else {
                    _tutorError.value = "Tutor tidak mengembalikan jawaban. Silakan coba lagi."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Tutor response timed out", e)
                _streamingTutorText.value = null
                _isTutorResponding.value = false
                _tutorError.value = "Waktu koneksi habis. Silakan kirim ulang pesan Anda."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Tutor chat failed", e)
                _streamingTutorText.value = null
                _isTutorResponding.value = false
                _tutorError.value = e.localizedMessage ?: "Gagal terhubung ke Gemini AI."
            }
        }
    }

    fun clearTutorChat() {
        _tutorError.value = null
        _streamingTutorText.value = null
        viewModelScope.launch {
            val res = repository.clearChatMessages()
            if (res.isSuccess) {
                _toastEvent.tryEmit("Obrolan baru siap dimulai.")
            } else {
                _toastEvent.tryEmit("Gagal menghapus riwayat obrolan.")
            }
        }
    }

    fun emitToast(message: String) {
        _toastEvent.tryEmit(message)
    }

    fun dismissTutorError() {
        _tutorError.value = null
    }

    private companion object {
        const val TAG = "TriKataVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
        val CJK_EXTRACT_REGEX = Regex("[\\u4E00-\\u9FFF]+")
    }
}
