package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.SpeechHelper
import com.example.core.SpeechSegment
import com.example.data.TriKataAiService
import com.example.data.TriKataRepository
import com.example.data.local.TriKataDatabase
import com.example.ui.dictionary.DictionaryScreen
import com.example.ui.history.HistoryScreen
import com.example.ui.tutor.TutorScreen
import com.example.viewmodel.AppTab
import com.example.viewmodel.TriKataViewModel

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val Destinations = listOf(
    NavDestination(
        tab = AppTab.DICTIONARY,
        labelRes = R.string.nav_dictionary,
        selectedIcon = Icons.Rounded.MenuBook,
        unselectedIcon = Icons.Outlined.MenuBook,
        testTag = "nav_tab_dictionary"
    ),
    NavDestination(
        tab = AppTab.TUTOR,
        labelRes = R.string.nav_tutor,
        selectedIcon = Icons.Rounded.Forum,
        unselectedIcon = Icons.Outlined.Forum,
        testTag = "nav_tab_tutor"
    ),
    NavDestination(
        tab = AppTab.HISTORY,
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Rounded.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_tab_history"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TriKataApp() {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val speechHelper = remember(context) { SpeechHelper(context) }
    DisposableEffect(speechHelper) {
        onDispose { speechHelper.shutdown() }
    }

    val viewModel: TriKataViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = TriKataDatabase.getInstance(app)
                TriKataViewModel(
                    repository = TriKataRepository(db.triKataDao()),
                    aiService = TriKataAiService()
                )
            }
        }
    )

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val dictionaryState by viewModel.dictionaryState.collectAsStateWithLifecycle()
    val historyState by viewModel.historyState.collectAsStateWithLifecycle()
    val chatState by viewModel.chatState.collectAsStateWithLifecycle()
    val tutorInput by viewModel.tutorInput.collectAsStateWithLifecycle()
    val isTutorResponding by viewModel.isTutorResponding.collectAsStateWithLifecycle()
    val streamingTutorText by viewModel.streamingTutorText.collectAsStateWithLifecycle()
    val tutorError by viewModel.tutorError.collectAsStateWithLifecycle()
    val scriptMode by viewModel.scriptMode.collectAsStateWithLifecycle()
    val autoVoiceEnabled by viewModel.autoVoiceEnabled.collectAsStateWithLifecycle()
    val slowMode by viewModel.slowMode.collectAsStateWithLifecycle()
    val activeSpeakingKey by speechHelper.activeSpeakingKey.collectAsStateWithLifecycle()

    val ttsUnavailableText = stringResource(R.string.tts_unavailable)
    val copiedText = stringResource(R.string.copied_toast)

    LaunchedEffect(viewModel) {
        viewModel.toastEvent.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(viewModel, slowMode) {
        viewModel.autoSpeakEvent.collect { payload ->
            speechHelper.speakSequence(
                segments = payload.segments,
                key = payload.key,
                slowMode = slowMode,
                toggleIfActive = false,
                onUnavailable = { /* Silently ignore auto-voice if TTS pack missing */ }
            )
        }
    }

    BackHandler(enabled = selectedTab != AppTab.DICTIONARY) {
        speechHelper.stop()
        viewModel.selectTab(AppTab.DICTIONARY)
    }

    val onSpeak: (String, String, String, Boolean) -> Unit = { text, langCode, key, slow ->
        speechHelper.speak(
            text = text,
            languageCode = langCode,
            key = key,
            slowMode = slow,
            onUnavailable = { viewModel.emitToast(ttsUnavailableText) }
        )
    }

    val onSpeakSequence: (List<SpeechSegment>, String, Boolean) -> Unit = { segments, key, slow ->
        speechHelper.speakSequence(
            segments = segments,
            key = key,
            slowMode = slow,
            onUnavailable = { viewModel.emitToast(ttsUnavailableText) }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "三",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        Destinations.forEach { dest ->
                            val isSelected = selectedTab == dest.tab
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = {
                                    speechHelper.stop()
                                    viewModel.selectTab(dest.tab)
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Destinations.forEach { dest ->
                            val isSelected = selectedTab == dest.tab
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = {
                                    speechHelper.stop()
                                    viewModel.selectTab(dest.tab)
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        AppTab.DICTIONARY -> {
                            DictionaryScreen(
                                searchQuery = searchQuery,
                                dictionaryState = dictionaryState,
                                scriptMode = scriptMode,
                                autoVoiceEnabled = autoVoiceEnabled,
                                activeSpeakingKey = activeSpeakingKey,
                                slowMode = slowMode,
                                isApiKeyConfigured = viewModel.isApiKeyConfigured,
                                onQueryChange = viewModel::updateSearchQuery,
                                onSearch = { query ->
                                    speechHelper.stop()
                                    viewModel.searchWord(query)
                                },
                                onScriptModeChange = viewModel::setScriptMode,
                                onToggleSlowMode = viewModel::toggleSlowMode,
                                onToggleAutoVoice = viewModel::toggleAutoVoice,
                                onSpeak = onSpeak,
                                onSpeakSequence = onSpeakSequence,
                                onToggleBookmark = viewModel::toggleBookmark,
                                onPracticeInChat = { result ->
                                    speechHelper.stop()
                                    viewModel.practiceWordInTutor(result)
                                },
                                onCopied = { viewModel.emitToast(copiedText) }
                            )
                        }

                        AppTab.TUTOR -> {
                            TutorScreen(
                                chatState = chatState,
                                tutorInput = tutorInput,
                                isResponding = isTutorResponding,
                                streamingText = streamingTutorText,
                                tutorError = tutorError,
                                activeSpeakingKey = activeSpeakingKey,
                                slowMode = slowMode,
                                autoVoiceEnabled = autoVoiceEnabled,
                                scriptMode = scriptMode,
                                isApiKeyConfigured = viewModel.isApiKeyConfigured,
                                onInputChange = viewModel::updateTutorInput,
                                onSendMessage = { msg, topic ->
                                    viewModel.sendTutorMessage(msg, topic)
                                },
                                onClearChat = {
                                    speechHelper.stop()
                                    viewModel.clearTutorChat()
                                },
                                onDismissError = viewModel::dismissTutorError,
                                onToggleAutoVoice = viewModel::toggleAutoVoice,
                                onScriptModeChange = viewModel::setScriptMode,
                                onToast = viewModel::emitToast,
                                onSpeak = onSpeak
                            )
                        }

                        AppTab.HISTORY -> {
                            HistoryScreen(
                                historyState = historyState,
                                scriptMode = scriptMode,
                                activeSpeakingKey = activeSpeakingKey,
                                slowMode = slowMode,
                                onOpenEntry = { entry ->
                                    speechHelper.stop()
                                    viewModel.openHistoryEntry(entry)
                                },
                                onToggleBookmark = viewModel::toggleBookmark,
                                onDeleteEntry = viewModel::deleteHistoryEntry,
                                onClearUnbookmarked = viewModel::clearUnbookmarkedHistory,
                                onSpeak = onSpeak
                            )
                        }
                    }
                }
            }
        }
    }
}
