package com.example.feature.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.design.CeeCard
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
    var selectedSubject by remember(module) { mutableStateOf<String?>(null) }

    LaunchedEffect(module, studyCardsPathOverride) {
        viewModel.setModule(module, studyCardsPathOverride)
    }

    val subjects = remember(cards) { cards.map { it.subject }.distinct().sorted() }
    val filtered = remember(cards, searchQuery, selectedSubject) {
        cards.filter { card ->
            (selectedSubject == null || card.subject == selectedSubject) &&
                (searchQuery.isBlank() ||
                    card.title.contains(searchQuery, ignoreCase = true) ||
                    card.chapter.contains(searchQuery, ignoreCase = true) ||
                    card.topic.contains(searchQuery, ignoreCase = true))
        }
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
                Column {
                    Text("Study Cards & Notes", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "${module.displayName} • High-yield visual notes",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { viewModel.refresh(module, studyCardsPathOverride) }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Sync study cards")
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
                            Text("Resume Last Read", style = MaterialTheme.typography.labelLarge)
                            Text(lastRead!!.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${lastRead!!.subject} • ${lastRead!!.chapter}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Button(onClick = {
                            viewModel.openCard(lastRead!!)
                            onOpenCard(lastRead!!)
                        }) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Read")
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
                placeholder = { Text("Search topic, chapter, or clinical note...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (subjects.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedSubject == null,
                            onClick = { selectedSubject = null },
                            label = { Text("All (${cards.size})") }
                        )
                    }
                    items(subjects) { subj ->
                        FilterChip(
                            selected = selectedSubject == subj,
                            onClick = { selectedSubject = if (selectedSubject == subj) null else subj },
                            label = { Text(subj) }
                        )
                    }
                }
            }
        }

        if (isRefreshing && cards.isEmpty()) {
            item { CeeLoadingState("Loading study cards...") }
        } else if (filtered.isEmpty()) {
            item {
                CeeEmptyState(
                    title = "No Study Cards Found",
                    message = refreshMessage
                        ?: "No study cards are published under the configured Firebase path for ${module.shortName} yet. You can customize the study cards path in Settings if needed.",
                    icon = Icons.Rounded.MenuBook,
                    actionLabel = "Refresh Cards",
                    onAction = { viewModel.refresh(module, studyCardsPathOverride) }
                )
            }
        } else {
            items(filtered, key = { "${it.moduleId}_${it.id}" }) { card ->
                CeeCard(
                    onClick = {
                        viewModel.openCard(card)
                        onOpenCard(card)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = "${card.subject} • ${card.chapter}",
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (card.images.isNotEmpty()) {
                                StatusPill(
                                    text = "${card.images.size} img",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    icon = Icons.Rounded.Image
                                )
                            }
                        }
                        Text(card.title, style = MaterialTheme.typography.titleMedium)
                        if (card.subheading.isNotBlank()) {
                            Text(
                                card.subheading,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val pearlCount = card.examPearls.size + card.importantPoints.size
                        if (pearlCount > 0 || card.flashcards.isNotEmpty()) {
                            Text(
                                text = "$pearlCount high-yield points • ${card.flashcards.size} flashcards",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}
