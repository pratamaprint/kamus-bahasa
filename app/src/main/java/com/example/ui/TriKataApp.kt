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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.SpeechHelper
import com.example.data.TriKataAiService
import com.example.data.TriKataRepository
import com.example.ui.dictionary.DictionaryScreen
import com.example.ui.history.HistoryScreen
import com.example.ui.tutor.TutorScreen
import com.example.viewmodel.AppTab
import com.example.viewmodel.TriKataViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
fun TriKataApp(
    currentUserId: String,
    userDisplayName: String?,
    userEmail: String?,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val speechHelper = remember(context) { SpeechHelper(context) }
    DisposableEffect(speechHelper) {
        onDispose { speechHelper.shutdown() }
    }

    val viewModel: TriKataViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                TriKataViewModel(
                    repository = TriKataRepository(db),
                    aiService = TriKataAiService(),
                    currentUserId = currentUserId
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
    val slowMode by viewModel.slowMode.collectAsStateWithLifecycle()
    val activeSpeakingKey by speechHelper.activeSpeakingKey.collectAsStateWithLifecycle()

    val ttsUnavailableText = stringResource(R.string.tts_unavailable)
    val copiedText = stringResource(R.string.copied_toast)

    var showProfileMenu by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.toastEvent.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Return to Kamus tab on system Back from secondary tabs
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

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text(stringResource(R.string.sign_out_title)) },
            text = { Text(stringResource(R.string.sign_out_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutDialog = false
                        speechHelper.stop()
                        scope.launch {
                            withContext(NonCancellable) {
                                try {
                                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                                } catch (_: Exception) {
                                } finally {
                                    Firebase.auth.signOut()
                                    onSignedOut()
                                }
                            }
                        }
                    },
                    modifier = Modifier.testTag("confirm_sign_out_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_sign_out),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text(stringResource(R.string.tutor_clear_cancel))
                }
            }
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
                    actions = {
                        Box {
                            IconButton(
                                onClick = { showProfileMenu = true },
                                modifier = Modifier.testTag("profile_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = stringResource(R.string.cd_profile_menu),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            DropdownMenu(
                                expanded = showProfileMenu,
                                onDismissRequest = { showProfileMenu = false }
                            ) {
                                if (!userDisplayName.isNullOrBlank() || !userEmail.isNullOrBlank()) {
                                    DropdownMenuItem(
                                        text = {
                                            androidx.compose.foundation.layout.Column {
                                                if (!userDisplayName.isNullOrBlank()) {
                                                    Text(
                                                        text = userDisplayName,
                                                        style = MaterialTheme.typography.titleSmall
                                                    )
                                                }
                                                if (!userEmail.isNullOrBlank()) {
                                                    Text(
                                                        text = userEmail,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        },
                                        onClick = {},
                                        enabled = false
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_sign_out)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showProfileMenu = false
                                        showSignOutDialog = true
                                    },
                                    modifier = Modifier.testTag("menu_sign_out_item")
                                )
                            }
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
                                activeSpeakingKey = activeSpeakingKey,
                                slowMode = slowMode,
                                onQueryChange = viewModel::updateSearchQuery,
                                onSearch = { query ->
                                    speechHelper.stop()
                                    viewModel.searchWord(query)
                                },
                                onToggleSlowMode = viewModel::toggleSlowMode,
                                onSpeak = onSpeak,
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
                                onInputChange = viewModel::updateTutorInput,
                                onSendMessage = { msg, topic ->
                                    viewModel.sendTutorMessage(msg, topic)
                                },
                                onClearChat = {
                                    speechHelper.stop()
                                    viewModel.clearTutorChat()
                                },
                                onDismissError = viewModel::dismissTutorError,
                                onSpeak = onSpeak
                            )
                        }

                        AppTab.HISTORY -> {
                            HistoryScreen(
                                historyState = historyState,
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
