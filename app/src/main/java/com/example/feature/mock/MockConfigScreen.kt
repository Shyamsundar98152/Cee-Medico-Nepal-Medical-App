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
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import com.example.core.design.ModuleSelectorChips
import com.example.domain.model.ExamModule
import com.example.domain.model.MarkingScheme
import com.example.domain.model.MockExamConfig
import com.example.feature.practice.PracticeViewModel
import kotlinx.coroutines.launch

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
    var questionCount by remember { mutableIntStateOf(100) }
    var durationMinutes by remember { mutableIntStateOf(120) }
    var randomized by remember { mutableStateOf(true) }
    var negativeMarking by remember { mutableDoubleStateOf(0.25) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(selectedModule) {
        practiceViewModel.setModule(selectedModule)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SnackbarHost(hostState = snackbarHostState)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text("Mock Examination", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Configure a distraction-free timed exam with auto-save & subject breakdown.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                        Text("Question Count & Duration", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(25 to 30, 50 to 60, 100 to 120, 200 to 180).forEach { (qCount, dur) ->
                                FilterChip(
                                    selected = questionCount == qCount,
                                    onClick = {
                                        questionCount = qCount
                                        durationMinutes = dur
                                    },
                                    label = { Text("$qCount Qs • ${dur}m") }
                                )
                            }
                        }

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
                            Text(
                                text = "Subjects Filter (${if (selectedSubjects.isEmpty()) "All Subjects" else "${selectedSubjects.size} selected"})",
                                style = MaterialTheme.typography.titleSmall
                            )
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
                                        },
                                        label = { Text("${subj.name} (${subj.questionCount})") }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        val title = if (questionCount == 200) {
                            "${selectedModule.shortName} Full 200-Q Mock Exam"
                        } else {
                            "${selectedModule.shortName} $questionCount-Q Mock Test"
                        }
                        mockExamViewModel.startMockExam(
                            config = MockExamConfig(
                                title = title,
                                moduleId = selectedModule.id,
                                subjects = selectedSubjects.toList(),
                                questionCount = questionCount,
                                durationMinutes = durationMinutes,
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
                    Text("Start Timed Mock Exam")
                }
            }
        }
    }
}
