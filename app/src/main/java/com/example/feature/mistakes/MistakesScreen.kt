package com.example.feature.mistakes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.design.CeeCard
import com.example.core.design.CeeColors
import com.example.core.design.CeeEmptyState
import com.example.core.design.StatusPill
import com.example.data.di.AppContainer
import com.example.domain.model.ExamModule
import com.example.domain.model.McqQuestion
import com.example.domain.model.PracticeMode
import com.example.domain.model.PracticeOrder
import com.example.domain.model.PracticeSessionConfig
import com.example.domain.model.WrongQuestionRecord
import com.example.feature.practice.PracticeViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MistakesScreen(
    uid: String,
    module: ExamModule,
    container: AppContainer,
    practiceViewModel: PracticeViewModel,
    onStartRevision: () -> Unit,
    onBack: () -> Unit
) {
    val wrongs by container.progressRepository.observeWrongQuestions(uid, module)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()

    var selectedSubject by remember(module) { mutableStateOf<String?>(null) }
    var filterSkippedOnly by remember { mutableStateOf(false) }
    var noteTarget by remember { mutableStateOf<WrongQuestionRecord?>(null) }

    val subjects = remember(wrongs) { wrongs.map { it.subject }.distinct().sorted() }
    val filtered = remember(wrongs, selectedSubject, filterSkippedOnly) {
        wrongs.filter { w ->
            (selectedSubject == null || w.subject == selectedSubject) &&
                (!filterSkippedOnly || w.wasSkipped)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Wrong Answer Notebook") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = !filterSkippedOnly && selectedSubject == null,
                            onClick = {
                                filterSkippedOnly = false
                                selectedSubject = null
                            },
                            label = { Text("All (${wrongs.size})") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = filterSkippedOnly,
                            onClick = { filterSkippedOnly = !filterSkippedOnly },
                            label = { Text("Skipped Only") }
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

            if (filtered.isNotEmpty()) {
                item {
                    Button(
                        onClick = {
                            val revisionQuestions = filtered.map { w ->
                                McqQuestion(
                                    id = w.questionId,
                                    moduleId = w.moduleId,
                                    subject = w.subject,
                                    chapter = w.chapter,
                                    topic = w.topic,
                                    question = w.questionText,
                                    options = w.options,
                                    correctIndex = w.correctIndex,
                                    explanation = w.explanation
                                )
                            }
                            practiceViewModel.startSessionWithQuestions(
                                config = PracticeSessionConfig(
                                    module = module,
                                    subject = selectedSubject,
                                    questionCount = revisionQuestions.size,
                                    order = PracticeOrder.SEQUENTIAL,
                                    mode = PracticeMode.INSTANT_FEEDBACK,
                                    mistakeRevisionOnly = true
                                ),
                                questions = revisionQuestions,
                                onReady = onStartRevision
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Revise ${filtered.size} Questions")
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    CeeEmptyState(
                        title = "Notebook Clear",
                        message = "Incorrect or skipped questions from ${module.shortName} practice sessions will automatically appear here for focused revision.",
                        icon = Icons.Rounded.ErrorOutline
                    )
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    val labels = listOf("A", "B", "C", "D", "E")
                    CeeCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    text = if (item.wasSkipped) "Skipped • ${item.subject}" else "Wrong x${item.attemptCount} • ${item.subject}",
                                    containerColor = if (item.wasSkipped) CeeColors.WarningContainer else CeeColors.ErrorContainer,
                                    contentColor = if (item.wasSkipped) CeeColors.Warning else CeeColors.Error
                                )
                                Row {
                                    IconButton(onClick = { noteTarget = item }) {
                                        Icon(Icons.Rounded.EditNote, contentDescription = "Edit note")
                                    }
                                    IconButton(onClick = {
                                        scope.launch {
                                            container.progressRepository.markWrongQuestionResolved(uid, module, item.id)
                                        }
                                    }) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Mark mastered", tint = CeeColors.Success)
                                    }
                                }
                            }
                            Text(item.questionText, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Correct: ${labels.getOrElse(item.correctIndex) { "" }}. ${item.options.getOrElse(item.correctIndex) { "" }}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CeeColors.Success,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (item.explanation.isNotBlank()) {
                                Text(
                                    text = item.explanation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (item.personalNote.isNotBlank()) {
                                Text(
                                    text = "Note: ${item.personalNote}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    noteTarget?.let { target ->
        var draft by remember(target.id) { mutableStateOf(target.personalNote) }
        AlertDialog(
            onDismissRequest = { noteTarget = null },
            title = { Text("Revision Note") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        container.progressRepository.updateWrongQuestionNote(uid, target.id, draft)
                        noteTarget = null
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { noteTarget = null }) { Text("Cancel") }
            }
        )
    }
}
