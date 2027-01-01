package com.example.feature.mock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.design.CeeCard
import com.example.core.design.CeeColors
import com.example.core.design.ModuleSelectorChips
import com.example.core.design.StatusPill
import com.example.domain.model.ExamModule
import com.example.domain.model.MarkingScheme
import com.example.domain.model.MockExamConfig
import com.example.feature.practice.PracticeViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MockConfigScreen(
    selectedModule: ExamModule,
    practiceViewModel: PracticeViewModel,
    mockExamViewModel: MockExamViewModel,
    onSelectModule: (ExamModule) -> Unit,
    onStartExam: () -> Unit
) {
    val subjects by practiceViewModel.subjects.collectAsStateWithLifecycle()
    val activeExam by mockExamViewModel.activeExam.collectAsStateWithLifecycle()

    var selectedSubjects by remember(selectedModule) { mutableStateOf<Set<String>>(emptySet()) }
    var selectedChapters by remember(selectedModule) { mutableStateOf<Set<String>>(emptySet()) }
    var questionCount by remember { mutableIntStateOf(100) }
    var durationMinutes by remember { mutableIntStateOf(120) }
    var randomized by remember { mutableStateOf(true) }
    var negativeMarking by remember { mutableDoubleStateOf(0.25) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(selectedModule) {
        practiceViewModel.setModule(selectedModule)
    }

    val availableChapters = remember(subjects, selectedSubjects) {
        val baseSubjects = if (selectedSubjects.isEmpty()) subjects else subjects.filter { it.name in selectedSubjects }
        baseSubjects.flatMap { subj ->
            subj.chapters.map { chap -> subj.name to chap }
        }
    }

    val matchingPoolCount = remember(subjects, selectedSubjects, selectedChapters) {
        val subjFiltered = if (selectedSubjects.isEmpty()) subjects else subjects.filter { it.name in selectedSubjects }
        if (selectedChapters.isEmpty()) {
            subjFiltered.sumOf { it.questionCount }
        } else {
            subjFiltered.sumOf { subj ->
                subj.chapters.filter { it.name in selectedChapters }.sumOf { it.questionCount }
            }
        }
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mock Examination", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "Up to 500 MCQs & 180 minutes • swipeable questions & subject analytics.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        text = "$matchingPoolCount Qs available",
                        containerColor = if (matchingPoolCount > 0) CeeColors.SuccessContainer else CeeColors.WarningContainer,
                        contentColor = if (matchingPoolCount > 0) CeeColors.Success else CeeColors.Warning
                    )
                }
            }

            if (activeExam != null) {
                item {
                    CeeCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Exam in Progress", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${activeExam!!.config.title} (${activeExam!!.selectedAnswers.size}/${activeExam!!.questions.size})",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Button(onClick = onStartExam) {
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
                        Text("Module", style = MaterialTheme.typography.titleSmall)
                        ModuleSelectorChips(
                            selectedModule = selectedModule,
                            onSelectModule = onSelectModule
                        )
                    }
                }
            }

            item {
                CeeCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Presets (Questions & Time)", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                25 to 30,
                                50 to 60,
                                100 to 120,
                                200 to 180,
                                300 to 180,
                                500 to 180
                            ).forEach { (qCount, dur) ->
                                FilterChip(
                                    selected = questionCount == qCount && durationMinutes == dur,
                                    onClick = {
                                        questionCount = qCount
                                        durationMinutes = dur
                                    },
                                    label = { Text("$qCount Qs • ${dur}m") }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Questions: $questionCount (Max 500)", style = MaterialTheme.typography.labelLarge)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { questionCount = (questionCount - 10).coerceAtLeast(10) }
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease questions")
                                }
                                IconButton(
                                    onClick = { questionCount = (questionCount + 10).coerceAtMost(500) }
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Increase questions")
                                }
                            }
                        }
                        Slider(
                            value = questionCount.toFloat(),
                            onValueChange = { questionCount = (it / 5f).roundToInt() * 5.coerceAtLeast(10) },
                            valueRange = 10f..500f,
                            modifier = Modifier.testTag("mock_question_count_slider")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Duration: $durationMinutes min (Max 180)", style = MaterialTheme.typography.labelLarge)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { durationMinutes = (durationMinutes - 10).coerceAtLeast(10) }
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease duration")
                                }
                                IconButton(
                                    onClick = { durationMinutes = (durationMinutes + 10).coerceAtMost(180) }
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Increase duration")
                                }
                            }
                        }
                        Slider(
                            value = durationMinutes.toFloat(),
                            onValueChange = { durationMinutes = (it / 5f).roundToInt() * 5.coerceAtLeast(10) },
                            valueRange = 10f..180f,
                            modifier = Modifier.testTag("mock_duration_slider")
                        )

                        Text("Negative Marking", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0.0 to "No Negative", 0.25 to "-0.25", 0.33 to "-0.33", 0.5 to "-0.50").forEach { (neg, label) ->
                                FilterChip(
                                    selected = negativeMarking == neg,
                                    onClick = { negativeMarking = neg },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Randomize Question Order", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = randomized, onCheckedChange = { randomized = it })
                        }
                    }
                }
            }

            if (subjects.isNotEmpty()) {
                item {
                    CeeCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Subjects (${if (selectedSubjects.isEmpty()) "All" else "${selectedSubjects.size}"})",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Row {
                                    TextButton(onClick = {
                                        selectedSubjects = subjects.map { it.name }.toSet()
                                    }) { Text("All") }
                                    TextButton(onClick = {
                                        selectedSubjects = emptySet()
                                        selectedChapters = emptySet()
                                    }) { Text("Clear") }
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                subjects.forEach { subj ->
                                    val checked = subj.name in selectedSubjects
                                    FilterChip(
                                        selected = checked,
                                        onClick = {
                                            selectedSubjects = if (checked) {
                                                selectedSubjects - subj.name
                                            } else {
                                                selectedSubjects + subj.name
                                            }
                                            // Prune chapters no longer in selected subjects
                                            if (selectedSubjects.isNotEmpty()) {
                                                val valid = subjects.filter { it.name in selectedSubjects }
                                                    .flatMap { it.chapters }.map { it.name }.toSet()
                                                selectedChapters = selectedChapters.intersect(valid)
                                            }
                                        },
                                        label = { Text("${subj.name} (${subj.questionCount})") }
                                    )
                                }
                            }

                            if (availableChapters.isNotEmpty() && selectedSubjects.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Chapters (${if (selectedChapters.isEmpty()) "All Selected" else "${selectedChapters.size}"})",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Row {
                                        TextButton(onClick = {
                                            selectedChapters = availableChapters.map { it.second.name }.toSet()
                                        }) { Text("All") }
                                        TextButton(onClick = {
                                            selectedChapters = emptySet()
                                        }) { Text("Clear") }
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    availableChapters.forEach { (_, chap) ->
                                        val checked = chap.name in selectedChapters
                                        FilterChip(
                                            selected = checked,
                                            onClick = {
                                                selectedChapters = if (checked) {
                                                    selectedChapters - chap.name
                                                } else {
                                                    selectedChapters + chap.name
                                                }
                                            },
                                            label = { Text("${chap.name} (${chap.questionCount})") }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        val effectiveCount = questionCount.coerceIn(1, 500)
                        val title = when (effectiveCount) {
                            500 -> "${selectedModule.shortName} Mega 500-Q Mock Exam"
                            200 -> "${selectedModule.shortName} Full 200-Q Mock Exam"
                            else -> "${selectedModule.shortName} $effectiveCount-Q Mock Test"
                        }
                        mockExamViewModel.startMockExam(
                            config = MockExamConfig(
                                title = title,
                                moduleId = selectedModule.id,
                                subjects = selectedSubjects.toList(),
                                chapters = selectedChapters.toList(),
                                questionCount = effectiveCount,
                                durationMinutes = durationMinutes.coerceIn(1, 180),
                                randomized = randomized,
                                markingScheme = MarkingScheme(
                                    correctMarks = 1.0,
                                    negativeMarks = negativeMarking,
                                    unansweredMarks = 0.0
                                )
                            ),
                            onStarted = onStartExam,
                            onEmpty = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("start_mock_exam_button")
                ) {
                    Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Start Timed Mock Exam ($questionCount Qs • ${durationMinutes}m)")
                }
            }
        }
    }
}
