package com.example.ui.dictionary

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DictionaryResult
import com.example.data.DictionaryUiState
import com.example.data.ExampleSentence
import com.example.data.SamplePrompts
import com.example.ui.theme.LangEnglishAccent
import com.example.ui.theme.LangEnglishDarkAccent
import com.example.ui.theme.LangIndonesianAccent
import com.example.ui.theme.LangMandarinAccent
import com.example.ui.theme.LangMandarinDarkAccent

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DictionaryScreen(
    searchQuery: String,
    dictionaryState: DictionaryUiState,
    activeSpeakingKey: String?,
    slowMode: Boolean,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onToggleSlowMode: () -> Unit,
    onSpeak: (text: String, langCode: String, key: String, slow: Boolean) -> Unit,
    onToggleBookmark: (entryId: String, current: Boolean) -> Unit,
    onPracticeInChat: (DictionaryResult) -> Unit,
    onCopied: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val clipboard = LocalClipboardManager.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "search_bar") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onQueryChange,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.search_placeholder),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onQueryChange("") },
                                    modifier = Modifier.testTag("search_clear_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.search_clear)
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .padding(end = 6.dp)
                                    .clickable {
                                        focusManager.clearFocus()
                                        onSearch(searchQuery)
                                    }
                                    .testTag("search_submit_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.search_button),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        focusManager.clearFocus()
                        onSearch(searchQuery)
                    }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dictionary_search_input")
                )

                // Quick controls row: Language tags + Slow speech toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LanguageMiniTag("ID", LangIndonesianAccent)
                        LanguageMiniTag(
                            "中文",
                            if (isSystemInDarkTheme()) LangMandarinDarkAccent else LangMandarinAccent
                        )
                        LanguageMiniTag(
                            "EN",
                            if (isSystemInDarkTheme()) LangEnglishDarkAccent else LangEnglishAccent
                        )
                    }

                    FilterChip(
                        selected = slowMode,
                        onClick = onToggleSlowMode,
                        label = {
                            Text(
                                text = "0.7× Pelan",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.SlowMotionVideo,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onTertiaryContainer
                        ),
                        modifier = Modifier.testTag("slow_mode_chip")
                    )
                }
            }
        }

        item(key = "content_area") {
            AnimatedContent(
                targetState = dictionaryState,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                label = "dictionary_state_transition",
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
            ) { state ->
                when (state) {
                    is DictionaryUiState.Idle -> {
                        DictionaryIdleContent(
                            onSelectSuggestion = { word ->
                                focusManager.clearFocus()
                                onSearch(word)
                            }
                        )
                    }

                    is DictionaryUiState.Loading -> {
                        DictionaryLoadingCard(query = state.query)
                    }

                    is DictionaryUiState.Error -> {
                        DictionaryErrorCard(
                            message = state.message,
                            onRetry = { onSearch(state.query) }
                        )
                    }

                    is DictionaryUiState.Success -> {
                        val result = state.result
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            // Header action bar for result
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = result.partOfSpeech.ifBlank { "ID · 中文 · EN" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            val text = buildString {
                                                appendLine("${result.indonesianWord} — ${result.indonesianMeaning}")
                                                appendLine("${result.mandarinHanzi} (${result.mandarinPinyin})")
                                                appendLine("${result.englishWord} ${result.englishIpa}")
                                            }
                                            clipboard.setText(AnnotatedString(text))
                                            onCopied()
                                        },
                                        modifier = Modifier.testTag("copy_entry_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = stringResource(R.string.action_copy),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            onToggleBookmark(result.id, result.bookmarked)
                                        },
                                        modifier = Modifier.testTag("bookmark_entry_button")
                                    ) {
                                        Icon(
                                            imageVector = if (result.bookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                            contentDescription = stringResource(
                                                if (result.bookmarked) R.string.action_unbookmark else R.string.action_bookmark
                                            ),
                                            tint = if (result.bookmarked) {
                                                MaterialTheme.colorScheme.secondary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }
                            }

                            // Primary Tri-Language Cards
                            TrilingualLexiconCard(
                                label = stringResource(R.string.lang_mandarin),
                                badgeText = "中文",
                                accentColor = if (isSystemInDarkTheme()) LangMandarinDarkAccent else LangMandarinAccent,
                                headword = result.mandarinHanzi,
                                phonetic = result.mandarinPinyin,
                                meaning = result.mandarinMeaning,
                                isSpeaking = activeSpeakingKey == "main_zh",
                                isHighlighted = true,
                                onSpeak = {
                                    onSpeak(result.mandarinHanzi, "zh", "main_zh", slowMode)
                                },
                                testTag = "speak_mandarin_button"
                            )

                            TrilingualLexiconCard(
                                label = stringResource(R.string.lang_indonesian),
                                badgeText = "ID",
                                accentColor = LangIndonesianAccent,
                                headword = result.indonesianWord,
                                phonetic = null,
                                meaning = result.indonesianMeaning,
                                isSpeaking = activeSpeakingKey == "main_id",
                                isHighlighted = false,
                                onSpeak = {
                                    onSpeak(result.indonesianWord, "id", "main_id", slowMode)
                                },
                                testTag = "speak_indonesian_button"
                            )

                            TrilingualLexiconCard(
                                label = stringResource(R.string.lang_english),
                                badgeText = "EN",
                                accentColor = if (isSystemInDarkTheme()) LangEnglishDarkAccent else LangEnglishAccent,
                                headword = result.englishWord,
                                phonetic = result.englishIpa.ifBlank { null },
                                meaning = result.englishMeaning,
                                isSpeaking = activeSpeakingKey == "main_en",
                                isHighlighted = false,
                                onSpeak = {
                                    onSpeak(result.englishWord, "en", "main_en", slowMode)
                                },
                                testTag = "speak_english_button"
                            )

                            // Interactive Tutor CTA
                            Button(
                                onClick = { onPracticeInChat(result) },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("practice_in_chat_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Forum,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.action_practice_chat),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }

                            // Nuance & usage note
                            if (result.nuanceNote.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.TipsAndUpdates,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = stringResource(R.string.section_nuance),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer
                                            )
                                            Text(
                                                text = result.nuanceNote,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer
                                            )
                                        }
                                    }
                                }
                            }

                            // Example sentences
                            if (result.examples.isNotEmpty()) {
                                Text(
                                    text = stringResource(R.string.section_examples),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                result.examples.forEachIndexed { index, example ->
                                    ExampleSentenceCard(
                                        index = index,
                                        example = example,
                                        activeSpeakingKey = activeSpeakingKey,
                                        slowMode = slowMode,
                                        onSpeak = onSpeak
                                    )
                                }
                            }

                            // Related words / synonyms
                            if (result.synonyms.isNotEmpty()) {
                                Text(
                                    text = stringResource(R.string.section_synonyms),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    result.synonyms.forEach { synonym ->
                                        SuggestionChip(
                                            onClick = {
                                                // Strip parenthetical pinyin when searching
                                                val clean = synonym.substringBefore("(").trim()
                                                onSearch(clean)
                                            },
                                            label = {
                                                Text(
                                                    text = synonym,
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            }
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguageMiniTag(code: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.12f)
    ) {
        Text(
            text = code,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun TrilingualLexiconCard(
    label: String,
    badgeText: String,
    accentColor: Color,
    headword: String,
    phonetic: String?,
    meaning: String,
    isSpeaking: Boolean,
    isHighlighted: Boolean,
    onSpeak: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (isHighlighted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (isHighlighted) 1.5.dp else 1.dp,
            color = if (isHighlighted) accentColor.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accentColor
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onSpeak,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (isSpeaking) MaterialTheme.colorScheme.secondary
                            else accentColor.copy(alpha = 0.12f)
                        )
                        .testTag(testTag)
                ) {
                    Icon(
                        imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = stringResource(
                            if (isSpeaking) R.string.action_stop_speak else R.string.action_speak
                        ),
                        tint = if (isSpeaking) MaterialTheme.colorScheme.onSecondary else accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Text(
                text = headword,
                style = if (isHighlighted) {
                    MaterialTheme.typography.displayLarge
                } else {
                    MaterialTheme.typography.headlineMedium
                },
                color = MaterialTheme.colorScheme.onSurface
            )

            if (!phonetic.isNullOrBlank()) {
                Text(
                    text = phonetic,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontStyle = if (badgeText == "EN") FontStyle.Italic else FontStyle.Normal
                    ),
                    color = accentColor
                )
            }

            if (meaning.isNotBlank()) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    modifier = Modifier.padding(vertical = 2.dp)
                )
                Text(
                    text = meaning,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ExampleSentenceCard(
    index: Int,
    example: ExampleSentence,
    activeSpeakingKey: String?,
    slowMode: Boolean,
    onSpeak: (text: String, langCode: String, key: String, slow: Boolean) -> Unit
) {
    val zhAccent = if (isSystemInDarkTheme()) LangMandarinDarkAccent else LangMandarinAccent
    val enAccent = if (isSystemInDarkTheme()) LangEnglishDarkAccent else LangEnglishAccent

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (example.context.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = example.context,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Mandarin line
            ExampleLangRow(
                tag = "中文",
                accent = zhAccent,
                text = example.mandarinHanzi,
                subText = example.mandarinPinyin,
                isSpeaking = activeSpeakingKey == "ex_${index}_zh",
                onSpeak = {
                    onSpeak(example.mandarinHanzi, "zh", "ex_${index}_zh", slowMode)
                }
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Indonesian line
            ExampleLangRow(
                tag = "ID",
                accent = LangIndonesianAccent,
                text = example.indonesian,
                subText = null,
                isSpeaking = activeSpeakingKey == "ex_${index}_id",
                onSpeak = {
                    onSpeak(example.indonesian, "id", "ex_${index}_id", slowMode)
                }
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // English line
            ExampleLangRow(
                tag = "EN",
                accent = enAccent,
                text = example.english,
                subText = null,
                isSpeaking = activeSpeakingKey == "ex_${index}_en",
                onSpeak = {
                    onSpeak(example.english, "en", "ex_${index}_en", slowMode)
                }
            )
        }
    }
}

@Composable
private fun ExampleLangRow(
    tag: String,
    accent: Color,
    text: String,
    subText: String?,
    isSpeaking: Boolean,
    onSpeak: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = tag,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (tag == "中文") FontWeight.Medium else FontWeight.Normal
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subText.isNullOrBlank()) {
                Text(
                    text = subText,
                    style = MaterialTheme.typography.bodySmall,
                    color = accent
                )
            }
        }
        IconButton(onClick = onSpeak) {
            Icon(
                imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = stringResource(R.string.action_speak),
                tint = if (isSpeaking) MaterialTheme.colorScheme.secondary else accent,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DictionaryIdleContent(onSelectSuggestion: (String) -> Unit) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_dictionary)
    } else null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(0.78f)
        ) {
            AsyncImage(
                model = R.drawable.img_empty_dictionary,
                contentDescription = stringResource(R.string.cd_empty_illustration),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
            )
        }

        Text(
            text = stringResource(R.string.search_hint_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Text(
            text = stringResource(R.string.search_hint_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Text(
            text = stringResource(R.string.search_suggestions_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 4.dp)
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            SamplePrompts.quickSearches.forEach { sample ->
                SuggestionChip(
                    onClick = { onSelectSuggestion(sample) },
                    label = {
                        Text(
                            text = sample,
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    modifier = Modifier.testTag("suggestion_chip_$sample")
                )
            }
        }
    }
}

@Composable
private fun DictionaryLoadingCard(query: String) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 3.dp,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = stringResource(R.string.loading_dictionary),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "\"$query\"",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DictionaryErrorCard(message: String, onRetry: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(32.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            OutlinedButton(
                onClick = onRetry,
                modifier = Modifier.testTag("dictionary_retry_button")
            ) {
                Text(stringResource(R.string.retry))
            }
        }
    }
}
