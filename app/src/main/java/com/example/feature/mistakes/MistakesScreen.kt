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
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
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
    val allRevision by container.progressRepository.observeWrongQuestions(uid, module)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Wrong, 1 = Skipped, 2 = All
    var selectedSubject by remember(module) { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var noteTarget by remember { mutableStateOf<WrongQuestionRecord?>(null) }

    val wrongList = remember(allRevision) { allRevision.filter { !it.wasSkipped } }
    val skippedList = remember(allRevision) { allRevision.filter { it.wasSkipped } }

    val tabBase = when (selectedTab) {
        0 -> wrongList
        1 -> skippedList
        else -> allRevision
    }
    val subjects = remember(tabBase) { tabBase.map { it.subject }.distinct().sorted() }
    val filtered = remember(tabBase, selectedSubject, searchQuery) {
        val q = searchQuery.trim().lowercase()
        tabBase.filter { item ->
            (selectedSubject == null || item.subject == selectedSubject) &&
                (q.isBlank() || item.questionText.lowercase().contains(q) || item.subject.lowercase().contains(q))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Revision Notebook") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Wrong (${wrongList.size})") },
                    modifier = Modifier.testTag("tab_wrong_questions")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Skipped (${skippedList.size})") },
                    modifier = Modifier.testTag("tab_skipped_questions")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("All (${allRevision.size})") },
                    modifier = Modifier.testTag("tab_all_revision")
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        placeholder = { Text("Search wrong or skipped questions...") },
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
                                    label = { Text("All Subjects") }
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("revise_mistakes_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                when (selectedTab) {
                                    0 -> "Practice ${filtered.size} Wrong Questions"
                                    1 -> "Practice ${filtered.size} Skipped Questions"
                                    else -> "Practice ${filtered.size} Revision Questions"
                                }
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        CeeEmptyState(
                            title = when (selectedTab) {
                                0 -> "No Wrong Questions"
                                1 -> "No Skipped Questions"
                                else -> "Revision Notebook Clear"
                            },
                            message = "Incorrect and skipped questions from ${module.shortName} practice and mock exams will automatically sync here.",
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
                                if (item.lastSelectedIndex != null && item.lastSelectedIndex in item.options.indices && !item.wasSkipped) {
                                    Text(
                                        text = "Your Answer: ${labels.getOrElse(item.lastSelectedIndex) { "" }}. ${item.options[item.lastSelectedIndex]}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CeeColors.Error
                                    )
                                }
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
