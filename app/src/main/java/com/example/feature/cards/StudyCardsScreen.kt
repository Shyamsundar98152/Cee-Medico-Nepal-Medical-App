package com.example.feature.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.design.CeeCard
import com.example.core.design.CeeColors
import com.example.core.design.CeeEmptyState
import com.example.core.design.CeeLoadingState
import com.example.core.design.StatusPill
import com.example.domain.model.ExamModule
import com.example.domain.model.StudyCard

@Composable
fun StudyCardsScreen(
    module: ExamModule,
    studyCardsPathOverride: String,
    viewModel: StudyCardsViewModel,
    onOpenCard: (StudyCard) -> Unit
) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val refreshMessage by viewModel.refreshMessage.collectAsStateWithLifecycle()
    val lastRead by viewModel.lastReadCard.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf<String?>(null) }
    var selectedChapter by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(studyCardsPathOverride) {
        viewModel.ensureLoaded(studyCardsPathOverride)
    }

    val subjects = remember(cards) {
        cards.map { it.subject }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val chapters = remember(cards, selectedSubject) {
        cards.filter { selectedSubject == null || it.subject == selectedSubject }
            .map { it.chapter }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }

    LaunchedEffect(selectedSubject) {
        if (selectedChapter != null && selectedChapter !in chapters) {
            selectedChapter = null
        }
    }

    val filtered = remember(cards, searchQuery, selectedSubject, selectedChapter) {
        val q = searchQuery.trim()
        cards.filter { card ->
            (selectedSubject == null || card.subject == selectedSubject) &&
                (selectedChapter == null || card.chapter == selectedChapter) &&
                (q.isBlank() ||
                    card.title.contains(q, ignoreCase = true) ||
                    card.subject.contains(q, ignoreCase = true) ||
                    card.chapter.contains(q, ignoreCase = true) ||
                    card.topic.contains(q, ignoreCase = true) ||
                    card.summary.contains(q, ignoreCase = true) ||
                    card.tags.any { it.contains(q, ignoreCase = true) } ||
                    card.quickRevision.any { it.contains(q, ignoreCase = true) } ||
                    card.clinicalPearls.any { it.contains(q, ignoreCase = true) })
        }
    }

    val accentPalette = remember {
        listOf(
            CeeColors.AccentBlue,
            CeeColors.StudyMnemonicAccent,
            CeeColors.StudyQuickAccent,
            CeeColors.StudyPearlAccent,
            CeeColors.StudySelfTestAccent
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Study Notes & Flashcards", style = MaterialTheme.typography.headlineSmall)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Public,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Shared Global Library (NMCLE, PGCEE & Nursing)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = { viewModel.refresh(force = true, pathOverride = studyCardsPathOverride) },
                    modifier = Modifier.testTag("study_cards_refresh_btn")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh study cards")
                }
            }
        }

        if (lastRead != null) {
            item {
                CeeCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Continue Studying", style = MaterialTheme.typography.labelLarge)
                            Text(lastRead!!.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${lastRead!!.subject} • ${lastRead!!.chapter}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Button(onClick = {
                            viewModel.openCard(lastRead!!, module)
                            onOpenCard(lastRead!!)
                        }) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Open")
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Search topic, subject, chapter, pearl or tag...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("study_cards_search_input")
            )
        }

        if (subjects.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Subjects (${cards.size} topics)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedSubject == null,
                                onClick = {
                                    selectedSubject = null
                                    selectedChapter = null
                                },
                                label = { Text("All Subjects (${cards.size})") }
                            )
                        }
                        items(subjects) { subj ->
                            FilterChip(
                                selected = selectedSubject == subj,
                                onClick = {
                                    selectedSubject = if (selectedSubject == subj) null else subj
                                    selectedChapter = null
                                },
                                label = { Text(subj) }
                            )
                        }
                    }
                }
            }
        }

        if (chapters.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedChapter == null,
                            onClick = { selectedChapter = null },
                            label = { Text("All Chapters") }
                        )
                    }
                    items(chapters) { chap ->
                        FilterChip(
                            selected = selectedChapter == chap,
                            onClick = { selectedChapter = if (selectedChapter == chap) null else chap },
                            label = { Text(chap) }
                        )
                    }
                }
            }
        }

        if (isRefreshing && cards.isEmpty()) {
            item { CeeLoadingState("Loading study notes & flashcards...") }
        } else if (filtered.isEmpty()) {
            item {
                CeeEmptyState(
                    title = "No Study Topics Found",
                    message = refreshMessage
                        ?: "No matching study topics found in the shared study_notes library.",
                    icon = Icons.Rounded.MenuBook,
                    actionLabel = "Refresh Library",
                    onAction = { viewModel.refresh(force = true, pathOverride = studyCardsPathOverride) }
                )
            }
        } else {
            itemsIndexed(filtered, key = { _, it -> it.id }) { idx, card ->
                val accent = accentPalette[idx % accentPalette.size]
                CeeCard(
                    onClick = {
                        viewModel.openCard(card, module)
                        onOpenCard(card)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("study_topic_card_${card.id}")
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .width(5.dp)
                                .height(104.dp)
                                .background(accent)
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    text = card.subject,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                StatusPill(
                                    text = card.chapter,
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = card.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (card.flashcards.isNotEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Style,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = CeeColors.StudyMnemonicAccent
                                        )
                                        Text(
                                            "${card.flashcards.size} flashcards",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CeeColors.StudyMnemonicAccent
                                        )
                                    }
                                }
                                if (card.images.isNotEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Image,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = CeeColors.StudyQuickAccent
                                        )
                                        Text(
                                            "${card.images.size} media",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CeeColors.StudyQuickAccent
                                        )
                                    }
                                }
                                if (card.selfTest.isNotEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = CeeColors.StudySelfTestAccent
                                        )
                                        Text(
                                            "${card.selfTest.size} self-test",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CeeColors.StudySelfTestAccent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
