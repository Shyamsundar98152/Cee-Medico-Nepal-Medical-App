package com.example.feature.practice

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.domain.model.ChapterSummary
import com.example.domain.model.ExamModule
import com.example.domain.model.PracticeMode
import com.example.domain.model.PracticeOrder
import com.example.domain.model.PracticeSessionConfig
import com.example.domain.model.SubjectSummary
import kotlinx.coroutines.launch

enum class PracticeTocSort(val label: String) {
    BANK_ORDER("Bank Order"),
    ALPHABETICAL("A–Z"),
    HIGHEST_PROGRESS("Highest Progress"),
    MOST_MCQS("Most MCQs")
}

@OptIn(ExperimentalLayoutApi::class)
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
    var searchQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(PracticeTocSort.BANK_ORDER) }
    var expandedSubjects by remember(module) { mutableStateOf<Set<String>>(emptySet()) }
    var hasAutoExpanded by remember(module) { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(module) {
        viewModel.setModule(module)
    }

    val displayedSubjects = remember(subjects, searchQuery, sortMode) {
        val q = searchQuery.trim().lowercase()
        val filtered = if (q.isBlank()) {
            subjects
        } else {
            subjects.mapNotNull { subj ->
                val subjMatch = subj.name.lowercase().contains(q)
                val matchingChapters = subj.chapters.filter { chap ->
                    subjMatch ||
                        chap.name.lowercase().contains(q) ||
                        chap.topics.any { it.name.lowercase().contains(q) }
                }
                if (subjMatch || matchingChapters.isNotEmpty()) {
                    subj.copy(chapters = if (subjMatch) subj.chapters else matchingChapters)
                } else {
                    null
                }
            }
        }
        when (sortMode) {
            PracticeTocSort.BANK_ORDER -> filtered
            PracticeTocSort.ALPHABETICAL -> filtered.sortedBy { it.name.lowercase() }
            PracticeTocSort.HIGHEST_PROGRESS -> filtered.sortedByDescending {
                if (it.questionCount > 0) it.completedCount.toFloat() / it.questionCount else 0f
            }
            PracticeTocSort.MOST_MCQS -> filtered.sortedByDescending { it.questionCount }
        }
    }

    LaunchedEffect(module, displayedSubjects) {
        if (!hasAutoExpanded && displayedSubjects.isNotEmpty()) {
            expandedSubjects = setOf(displayedSubjects.first().name)
            hasAutoExpanded = true
        }
    }

    val totalChaptersCount = remember(displayedSubjects) {
        displayedSubjects.sumOf { it.chapters.size }
    }
    val totalMcqsCount = remember(displayedSubjects) {
        displayedSubjects.sumOf { it.questionCount }
    }
    val allExpanded = displayedSubjects.isNotEmpty() && displayedSubjects.all { it.name in expandedSubjects }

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
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PracticeOrder.entries.forEach { ord ->
                                FilterChip(
                                    selected = selectedOrder == ord,
                                    onClick = { selectedOrder = ord },
                                    label = { Text(ord.label) }
                                )
                            }
                            listOf(25, 50, 100, 0).forEach { count ->
                                FilterChip(
                                    selected = selectedCount == count,
                                    onClick = { selectedCount = count },
                                    label = { Text(if (count == 0) "All" else "$count") }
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
                            Text(
                                if (selectedCount == 0) {
                                    "Quick Random Practice (All MCQs)"
                                } else {
                                    "Quick Random Practice ($selectedCount MCQs)"
                                }
                            )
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
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Subject & Chapter-wise TOC",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "${displayedSubjects.size} Subjects • $totalChaptersCount Chapters • $totalMcqsCount MCQs",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = {
                                    expandedSubjects = if (allExpanded) {
                                        emptySet()
                                    } else {
                                        displayedSubjects.map { it.name }.toSet()
                                    }
                                },
                                modifier = Modifier.testTag("toggle_expand_all_toc")
                            ) {
                                Icon(
                                    imageVector = if (allExpanded) Icons.Rounded.UnfoldLess else Icons.Rounded.UnfoldMore,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (allExpanded) "Collapse All" else "Expand All")
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                                    }
                                }
                            },
                            placeholder = { Text("Search subjects or chapters...") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("practice_toc_search")
                        )

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PracticeTocSort.entries.forEach { sort ->
                                FilterChip(
                                    selected = sortMode == sort,
                                    onClick = { sortMode = sort },
                                    label = { Text(sort.label) }
                                )
                            }
                        }
                    }
                }

                if (displayedSubjects.isEmpty()) {
                    item {
                        CeeEmptyState(
                            title = "No Matching Subjects or Chapters",
                            message = "Try a different keyword or clear the search filter.",
                            icon = Icons.Rounded.Search,
                            actionLabel = "Clear Filter",
                            onAction = { searchQuery = "" }
                        )
                    }
                } else {
                    items(displayedSubjects, key = { it.name }) { subject ->
                        val isExpanded = subject.name in expandedSubjects || searchQuery.isNotBlank()
                        SubjectHierarchyCard(
                            subject = subject,
                            isExpanded = isExpanded,
                            onToggleExpand = {
                                expandedSubjects = if (subject.name in expandedSubjects) {
                                    expandedSubjects - subject.name
                                } else {
                                    expandedSubjects + subject.name
                                }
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
    val remaining = (subject.questionCount - subject.completedCount).coerceAtLeast(0)

    CeeCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand),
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
                    text = "${(completion * 100).toInt()}% done • $remaining left",
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(onClick = onPracticeSubject) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Practice All")
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    HorizontalDivider()
                    subject.chapters.forEachIndexed { index, chapter ->
                        ChapterProgressRow(
                            index = index + 1,
                            chapter = chapter,
                            onPracticeChapter = { onPracticeChapter(chapter.name) }
                        )
                        if (index < subject.chapters.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChapterProgressRow(
    index: Int,
    chapter: ChapterSummary,
    onPracticeChapter: () -> Unit
) {
    val chapProgress = if (chapter.questionCount > 0) {
        chapter.completedCount.toFloat() / chapter.questionCount.toFloat()
    } else {
        0f
    }
    val chapLeft = (chapter.questionCount - chapter.completedCount).coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPracticeChapter)
            .padding(vertical = 10.dp, horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$index. ${chapter.name}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${chapter.questionCount} MCQs • ${chapter.completedCount} done • $chapLeft left • ${chapter.accuracyPercentage.toInt()}% acc",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onPracticeChapter) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(2.dp))
                Text("Practice")
            }
        }
        LinearProgressIndicator(
            progress = { chapProgress.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
