package com.example.feature.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.design.CeeCard
import com.example.core.design.CeeColors
import com.example.core.design.CeeEmptyState
import com.example.data.di.AppContainer
import com.example.domain.model.AnalyticsReport
import com.example.domain.model.DailyActivitySummary
import com.example.domain.model.ExamModule

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    uid: String,
    module: ExamModule,
    container: AppContainer,
    onBack: () -> Unit
) {
    val report by container.analyticsRepository.observeAnalyticsReport(uid, module)
        .collectAsStateWithLifecycle(initialValue = AnalyticsReport())
    var showMonthly by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Performance Analytics") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        val s = report.stats
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AnalyticsKpiCard("MCQs Attempted", "${s.totalMcqsAttempted}", Modifier.weight(1f))
                    AnalyticsKpiCard("Accuracy", "${s.overallAccuracy.toInt()}%", Modifier.weight(1f))
                    AnalyticsKpiCard("Avg Exam", "${s.averageExamScorePercentage.toInt()}%", Modifier.weight(1f))
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AnalyticsKpiCard("Streak", "${s.currentStreakDays}d", Modifier.weight(1f))
                    AnalyticsKpiCard("Study Time", "${s.totalStudyMinutes}m", Modifier.weight(1f))
                    AnalyticsKpiCard(
                        "Avg Speed",
                        if (s.avgSecondsPerQuestion > 0.0) "${s.avgSecondsPerQuestion.toInt()}s/Q" else "—",
                        Modifier.weight(1f)
                    )
                }
            }

            item {
                CeeCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Activity Trend", style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = !showMonthly,
                                    onClick = { showMonthly = false },
                                    label = { Text("7 Days") }
                                )
                                FilterChip(
                                    selected = showMonthly,
                                    onClick = { showMonthly = true },
                                    label = { Text("30 Days") }
                                )
                            }
                        }
                        val series = if (showMonthly) report.monthlyActivity else report.weeklyActivity
                        ActivityBarChart(series = series)
                    }
                }
            }

            if (report.recentExamScores.isNotEmpty()) {
                item {
                    CeeCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Last ${report.recentExamScores.size} Exam Scores", style = MaterialTheme.typography.titleMedium)
                            report.recentExamScores.forEach { res ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = res.title.ifBlank { "Mock Test" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${res.totalScore}/${res.maxScore} (${res.percentage.toInt()}%)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (report.recommendations.isNotEmpty()) {
                item {
                    CeeCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = CeeColors.Warning)
                                Text("Data-Driven Recommendations", style = MaterialTheme.typography.titleMedium)
                            }
                            report.recommendations.forEach { rec ->
                                Text("• $rec", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }

            if (report.strongestSubjects.isNotEmpty() || report.weakestSubjects.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CeeCard(modifier = Modifier.weight(1f)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Strongest", style = MaterialTheme.typography.titleSmall, color = CeeColors.Success)
                                report.strongestSubjects.forEach {
                                    Text("${it.subject}: ${it.accuracyPercentage.toInt()}%", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        CeeCard(modifier = Modifier.weight(1f)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Needs Focus", style = MaterialTheme.typography.titleSmall, color = CeeColors.Error)
                                report.weakestSubjects.forEach {
                                    Text("${it.subject}: ${it.accuracyPercentage.toInt()}%", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }

            if (report.subjectAccuracy.isEmpty()) {
                item {
                    CeeEmptyState(
                        title = "No Attempt Analytics Yet",
                        message = "Complete practice MCQs or mock exams in ${module.shortName} to populate real performance charts.",
                        icon = Icons.Rounded.AutoGraph
                    )
                }
            } else {
                item {
                    Text("Subject-Wise Accuracy", style = MaterialTheme.typography.titleMedium)
                }
                items(report.subjectAccuracy, key = { it.subject }) { sb ->
                    CeeCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(sb.subject, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${sb.accuracyPercentage.toInt()}% (${sb.correctCount}/${sb.totalQuestions})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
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
}

@Composable
private fun AnalyticsKpiCard(label: String, value: String, modifier: Modifier = Modifier) {
    CeeCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ActivityBarChart(series: List<DailyActivitySummary>) {
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val maxVal = (series.maxOfOrNull { it.mcqsAttempted } ?: 1).coerceAtLeast(1)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            if (series.isEmpty()) return@Canvas
            val barSlot = size.width / series.size.toFloat()
            val barWidth = (barSlot * 0.58f).coerceAtLeast(4f)
            series.forEachIndexed { idx, item ->
                val x = idx * barSlot + (barSlot - barWidth) / 2f
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                val ratio = (item.mcqsAttempted.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                val barHeight = size.height * ratio
                if (barHeight > 0f) {
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(x, size.height - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
            }
        }
        if (series.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(series.first().dateKey.takeLast(5), style = MaterialTheme.typography.labelSmall)
                Text("Peak: $maxVal MCQs", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Text(series.last().dateKey.takeLast(5), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
