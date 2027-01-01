package com.example.feature.pyq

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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import com.example.core.common.NepalTime
import com.example.core.common.UiState
import com.example.core.design.CeeCard
import com.example.core.design.CeeColors
import com.example.core.design.CeeEmptyState
import com.example.core.design.CeeErrorState
import com.example.core.design.CeeLoadingState
import com.example.core.design.StatusPill
import com.example.data.di.AppContainer
import com.example.domain.model.DailyPyqQuiz
import com.example.domain.model.ExamModule
import com.example.domain.model.McqQuestion
import com.example.domain.model.MockExamConfig
import com.example.domain.model.PracticeMode
import com.example.domain.model.PracticeOrder
import com.example.domain.model.PracticeSessionConfig
import com.example.feature.dashboard.DashboardViewModel
import com.example.feature.mock.MockExamViewModel
import com.example.feature.practice.PracticeViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PyqBankScreen(
    module: ExamModule,
    container: AppContainer,
    practiceViewModel: PracticeViewModel,
    onStartPractice: () -> Unit,
    onBack: () -> Unit
) {
    val allQuestions by container.mcqRepository.observeQuestions(module).collectAsStateWithLifecycle(initialValue = emptyList())
    val bookmarkedIds by practiceViewModel.bookmarkedMcqIds.collectAsStateWithLifecycle()

    var query by remember { mutableStateOf("") }
    var selectedYear by remember(module) { mutableStateOf<String?>(null) }
    var selectedSubject by remember(module) { mutableStateOf<String?>(null) }

    LaunchedEffect(module) {
        practiceViewModel.setModule(module)
    }

    val pyqList = remember(allQuestions) {
        allQuestions.filter { it.isPyq || it.year.isNotBlank() || it.source.contains("PYQ", ignoreCase = true) }
    }
    var selectedSource by remember(module) { mutableStateOf<String?>(null) }
    val years = remember(pyqList) { pyqList.mapNotNull { it.year.takeIf { y -> y.isNotBlank() } }.distinct().sortedDescending() }
    val subjects = remember(pyqList) { pyqList.map { it.subject }.distinct().sorted() }
    val sources = remember(pyqList) { pyqList.mapNotNull { it.source.takeIf { s -> s.isNotBlank() } }.distinct().sorted() }

    val filtered = remember(pyqList, query, selectedYear, selectedSubject, selectedSource) {
        pyqList.filter { q ->
            (selectedYear == null || q.year == selectedYear) &&
                (selectedSubject == null || q.subject == selectedSubject) &&
                (selectedSource == null || q.source == selectedSource) &&
                (query.isBlank() || q.question.contains(query, ignoreCase = true) || q.subject.contains(query, ignoreCase = true))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Previous Year Questions") },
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
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    placeholder = { Text("Search PYQ stems or subjects...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (years.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedYear == null,
                                onClick = { selectedYear = null },
                                label = { Text("All Years") }
                            )
                        }
                        items(years) { year ->
                            FilterChip(
                                selected = selectedYear == year,
                                onClick = { selectedYear = if (selectedYear == year) null else year },
                                label = { Text(year) }
                            )
                        }
                    }
                }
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

            if (sources.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedSource == null,
                                onClick = { selectedSource = null },
                                label = { Text("All Sets & Sources") }
                            )
                        }
                        items(sources) { src ->
                            FilterChip(
                                selected = selectedSource == src,
                                onClick = { selectedSource = if (selectedSource == src) null else src },
                                label = { Text(src) }
                            )
                        }
                    }
                }
            }

            if (filtered.isNotEmpty()) {
                item {
                    Button(
                        onClick = {
                            practiceViewModel.startSessionWithQuestions(
                                config = PracticeSessionConfig(
                                    module = module,
                                    subject = selectedSubject,
                                    questionCount = filtered.size,
                                    order = PracticeOrder.SEQUENTIAL,
                                    mode = PracticeMode.INSTANT_FEEDBACK,
                                    pyqOnly = true,
                                    yearFilter = selectedYear
                                ),
                                questions = filtered,
                                onReady = onStartPractice
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Practice ${filtered.size} Filtered PYQs")
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    CeeEmptyState(
                        title = "No PYQs Matching Filter",
                        message = "Sync ${module.shortName} questions or adjust your year/subject filters.",
                        icon = Icons.Rounded.HistoryEdu
                    )
                }
            } else {
                items(filtered, key = { it.id }) { q ->
                    val bookmarked = q.id in bookmarkedIds
                    CeeCard(
                        onClick = {
                            practiceViewModel.startSessionWithQuestions(
                                config = PracticeSessionConfig(
                                    module = module,
                                    questionCount = 1,
                                    pyqOnly = true
                                ),
                                questions = listOf(q),
                                onReady = onStartPractice
                            )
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
                                    text = listOf(q.subject, q.year, q.source).filter { it.isNotBlank() }.joinToString(" • "),
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                IconButton(onClick = { practiceViewModel.toggleBookmark(q) }) {
                                    Icon(
                                        imageVector = if (bookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                        contentDescription = "Bookmark PYQ"
                                    )
                                }
                            }
                            Text(q.question, style = MaterialTheme.typography.bodyLarge, maxLines = 3)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyPyqScreen(
    module: ExamModule,
    dashboardViewModel: DashboardViewModel,
    mockExamViewModel: MockExamViewModel,
    onStartQuiz: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    onOpenResult: (String) -> Unit,
    onBack: () -> Unit
) {
    val dailyState by dashboardViewModel.dailyPyqState.collectAsStateWithLifecycle()
    val countdown by dashboardViewModel.countdownText.collectAsStateWithLifecycle()

    LaunchedEffect(module) {
        dashboardViewModel.onModuleChanged(module)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Daily PYQ Challenge") },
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (val st = dailyState) {
                UiState.Loading -> CeeLoadingState("Loading today's NST Daily PYQ...")
                is UiState.Error -> CeeErrorState(
                    message = st.message,
                    onRetry = { dashboardViewModel.loadDailyPyq(module) }
                )
                is UiState.Success -> {
                    val quiz: DailyPyqQuiz = st.data
                    if (!quiz.isConfigured) {
                        CeeEmptyState(
                            title = "Today's Challenge Not Scheduled",
                            message = "No Daily PYQ is published for ${quiz.dateKey} (${module.shortName}) in Nepal Standard Time. Window resets in $countdown.",
                            icon = Icons.Rounded.AutoAwesome,
                            actionLabel = "Refresh",
                            onAction = { dashboardViewModel.loadDailyPyq(module) }
                        )
                    } else {
                        CeeCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StatusPill(
                                    text = "${module.displayName} • ${quiz.dateKey} NST",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(quiz.title, style = MaterialTheme.typography.headlineSmall)
                                Text(quiz.description, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "Questions: ${quiz.questions.size} • Duration: ${quiz.durationMinutes} min • +${quiz.markingScheme.correctMarks} / -${quiz.markingScheme.negativeMarks}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Closes in $countdown (Nepal Standard Time)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                if (quiz.isAttemptedByUser) {
                                    StatusPill(
                                        text = "You have already attempted today's challenge",
                                        containerColor = CeeColors.SuccessContainer,
                                        contentColor = CeeColors.Success
                                    )
                                    quiz.userResult?.let { res ->
                                        Button(
                                            onClick = { onOpenResult(res.attemptId) },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Review Your Attempt (${res.totalScore}/${res.maxScore})")
                                        }
                                    }
                                }

                                if (!quiz.isAttemptedByUser || !quiz.singleAttemptOnly) {
                                    Button(
                                        onClick = {
                                            mockExamViewModel.startDirectQuiz(
                                                config = MockExamConfig(
                                                    examId = "daily_${module.id}_${quiz.dateKey}",
                                                    title = quiz.title,
                                                    moduleId = module.id,
                                                    questionCount = quiz.questions.size,
                                                    durationMinutes = quiz.durationMinutes,
                                                    randomized = false,
                                                    markingScheme = quiz.markingScheme,
                                                    isDailyPyq = true,
                                                    dailyDateKey = quiz.dateKey,
                                                    enforceSingleAttempt = quiz.singleAttemptOnly
                                                ),
                                                questions = quiz.questions,
                                                onStarted = onStartQuiz
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Start Today's Daily PYQ")
                                    }
                                }

                                OutlinedButton(
                                    onClick = onOpenLeaderboard,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.Leaderboard, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("View Today's Leaderboard")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
