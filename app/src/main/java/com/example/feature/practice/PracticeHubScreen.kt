package com.example.feature.practice

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.core.design.CeeEmptyState
import com.example.core.design.CeeErrorState
import com.example.core.design.CeeLoadingState
import com.example.core.design.StatusPill
import com.example.domain.model.ExamModule
import com.example.domain.model.PracticeMode
import com.example.domain.model.PracticeOrder
import com.example.domain.model.PracticeSessionConfig
import com.example.domain.model.SubjectSummary
import kotlinx.coroutines.launch

@Composable
fun PracticeHubScreen(
    module: ExamModule,
    viewModel: PracticeViewModel,
    onLaunchSession: () -> Unit
) {
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val refreshError by viewModel.refreshError.collectAsStateWithLifecycle()
    val activeSession by viewModel.activeSession.collectAsStateWithLifecycle()

    var selectedMode by remember { mutableStateOf(PracticeMode.INSTANT_FEEDBACK) }
    var selectedOrder by remember { mutableStateOf(PracticeOrder.SEQUENTIAL) }
    var selectedCount by remember { mutableIntStateOf(25) }
    var expandedSubject by remember { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(module) {
        viewModel.setModule(module)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SnackbarHost(hostState = snackbarHostState)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Practice MCQs", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "${module.displayName} • ${module.rtdbPath}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { viewModel.refresh(module, force = true) }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Sync questions")
                    }
                }
            }

            if (activeSession != null && !activeSession!!.isCompleted) {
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
                                Text("Resume Practice Session", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Question ${activeSession!!.currentIndex + 1} of ${activeSession!!.questions.size}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Button(onClick = onLaunchSession) {
                                Text("Resume")
                            }
                        }
                    }
                }
            }

            item {
                CeeCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Practice Settings", style = MaterialTheme.typography.titleMedium)
                        Text("Feedback Mode", style = MaterialTheme.typography.labelMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PracticeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = selectedMode == mode,
                                    onClick = { selectedMode = mode },
                                    label = {
                                        Text(
                                            text = when (mode) {
                                                PracticeMode.INSTANT_FEEDBACK -> "Instant"
                                                PracticeMode.QUIET_PRACTICE -> "Silent"
                                                PracticeMode.EXAM_SIMULATION -> "Exam Sim"
                                            }
                                        )
                                    }
                                )
                            }
                        }

                        Text("Order & Question Count", style = MaterialTheme.typography.labelMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PracticeOrder.entries.forEach { ord ->
                                FilterChip(
                                    selected = selectedOrder == ord,
                                    onClick = { selectedOrder = ord },
                                    label = { Text(ord.label) }
                                )
                            }
                            listOf(25, 50, 100).forEach { count ->
                                FilterChip(
                                    selected = selectedCount == count,
                                    onClick = { selectedCount = count },
                                    label = { Text("$count") }
                                )
                            }
                        }

                        Button(
                            onClick = {
                                viewModel.startPracticeSession(
                                    config = PracticeSessionConfig(
                                        module = module,
                                        questionCount = selectedCount,
                                        order = PracticeOrder.RANDOM,
                                        mode = selectedMode
                                    ),
                                    onReady = onLaunchSession,
                                    onEmpty = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("random_practice_button")
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Quick Random Practice ($selectedCount MCQs)")
                        }
                    }
                }
            }

            if (isRefreshing && subjects.isEmpty()) {
                item { CeeLoadingState("Syncing ${module.shortName} MCQs from Firebase...") }
            } else if (refreshError != null && subjects.isEmpty()) {
                item {
                    CeeErrorState(
                        message = refreshError.orEmpty(),
                        onRetry = { viewModel.refresh(module, force = true) }
                    )
                }
            } else if (subjects.isEmpty()) {
                item {
                    CeeEmptyState(
                        title = "No MCQs Cached for ${module.shortName}",
                        message = "Tap Sync to download questions from Firebase path '${module.rtdbPath}'.",
                        icon = Icons.Rounded.Quiz,
                        actionLabel = "Sync Questions",
                        onAction = { viewModel.refresh(module, force = true) }
                    )
                }
            } else {
                item {
                    Text(
                        text = "Subjects & Chapters (${subjects.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(subjects, key = { it.name }) { subject ->
                    SubjectHierarchyCard(
                        subject = subject,
                        isExpanded = expandedSubject == subject.name,
                        onToggleExpand = {
                            expandedSubject = if (expandedSubject == subject.name) null else subject.name
                        },
                        onPracticeSubject = {
                            viewModel.startPracticeSession(
                                config = PracticeSessionConfig(
                                    module = module,
                                    subject = subject.name,
                                    questionCount = selectedCount,
                                    order = selectedOrder,
                                    mode = selectedMode
                                ),
                                onReady = onLaunchSession,
                                onEmpty = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        },
                        onPracticeChapter = { chapterName ->
                            viewModel.startPracticeSession(
                                config = PracticeSessionConfig(
                                    module = module,
                                    subject = subject.name,
                                    chapter = chapterName,
                                    questionCount = selectedCount,
                                    order = selectedOrder,
                                    mode = selectedMode
                                ),
                                onReady = onLaunchSession,
                                onEmpty = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SubjectHierarchyCard(
    subject: SubjectSummary,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onPracticeSubject: () -> Unit,
    onPracticeChapter: (String) -> Unit
) {
    val completion = if (subject.questionCount > 0) {
        subject.completedCount.toFloat() / subject.questionCount.toFloat()
    } else {
        0f
    }

    CeeCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(subject.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${subject.questionCount} MCQs • ${subject.chapters.size} chapters • ${subject.accuracyPercentage.toInt()}% accuracy",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onToggleExpand) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = "Expand chapters"
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { completion.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = "${(completion * 100).toInt()}% done",
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(onClick = onPracticeSubject) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Practice Subject")
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    HorizontalDivider()
                    subject.chapters.forEach { chapter ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = chapter.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${chapter.questionCount} Qs • ${chapter.completedCount} done • ${chapter.accuracyPercentage.toInt()}% acc",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { onPracticeChapter(chapter.name) }) {
                                Text("Practice")
                            }
                        }
                    }
                }
            }
        }
    }
}
