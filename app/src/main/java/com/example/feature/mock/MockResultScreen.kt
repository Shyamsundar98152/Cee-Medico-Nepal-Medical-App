package com.example.feature.mock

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.NepalTime
import com.example.core.design.CeeCard
import com.example.core.design.CeeColors
import com.example.core.design.CeeLoadingState
import com.example.core.design.StatusPill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MockResultScreen(
    attemptId: String,
    viewModel: MockExamViewModel,
    onBack: () -> Unit
) {
    val result by viewModel.lastSubmittedResult.collectAsStateWithLifecycle()
    val reviewQuestions by viewModel.reviewQuestions.collectAsStateWithLifecycle()

    LaunchedEffect(attemptId) {
        if (result?.attemptId != attemptId) {
            viewModel.loadResultForReview(attemptId)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Exam Result & Review") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        val r = result
        if (r == null) {
            CeeLoadingState("Loading exam result...", Modifier.padding(padding))
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                CeeCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(r.title, style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "${r.totalScore} / ${r.maxScore} (${r.percentage}%)",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            StatusPill("Correct: ${r.correctCount}", CeeColors.SuccessContainer, CeeColors.Success)
                            StatusPill("Wrong: ${r.incorrectCount}", CeeColors.ErrorContainer, CeeColors.Error)
                            StatusPill("Skipped: ${r.unansweredCount}", CeeColors.WarningContainer, CeeColors.Warning)
                        }
                        Text(
                            text = "Accuracy: ${r.accuracyPercentage}% • Time: ${NepalTime.formatDurationSeconds(r.timeTakenSeconds)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (r.subjectBreakdown.isNotEmpty()) {
                item {
                    CeeCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Subject-Wise Breakdown", style = MaterialTheme.typography.titleMedium)
                            r.subjectBreakdown.forEach { sb ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(sb.subject, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${sb.correctCount}/${sb.totalQuestions} (${sb.accuracyPercentage.toInt()}%)",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { (sb.accuracyPercentage / 100.0).toFloat().coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (reviewQuestions.isNotEmpty()) {
                item {
                    Text("Detailed Question Review", style = MaterialTheme.typography.titleMedium)
                }
                val labels = listOf("A", "B", "C", "D", "E")
                itemsIndexed(reviewQuestions, key = { idx, q -> "${q.id}_$idx" }) { index, q ->
                    val chosen = r.selectedAnswers[q.id]
                    val isCorrect = chosen != null && chosen == q.correctIndex
                    CeeCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Q${index + 1} • ${q.subject}", style = MaterialTheme.typography.labelLarge)
                                StatusPill(
                                    text = when {
                                        chosen == null -> "Unanswered"
                                        isCorrect -> "Correct"
                                        else -> "Incorrect"
                                    },
                                    containerColor = when {
                                        chosen == null -> CeeColors.WarningContainer
                                        isCorrect -> CeeColors.SuccessContainer
                                        else -> CeeColors.ErrorContainer
                                    },
                                    contentColor = when {
                                        chosen == null -> CeeColors.Warning
                                        isCorrect -> CeeColors.Success
                                        else -> CeeColors.Error
                                    }
                                )
                            }
                            Text(q.question, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = "Correct: ${labels.getOrElse(q.correctIndex) { "" }}. ${q.options.getOrElse(q.correctIndex) { "" }}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CeeColors.Success,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (chosen != null && !isCorrect) {
                                Text(
                                    text = "Your Answer: ${labels.getOrElse(chosen) { "" }}. ${q.options.getOrElse(chosen) { "" }}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CeeColors.Error
                                )
                            }
                            if (q.explanation.isNotBlank()) {
                                Row(verticalAlignment = Alignment.Top) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(6.dp))
                                    Text(q.explanation, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
