package com.example.feature.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.NepalTime
import com.example.core.design.CeeCard
import com.example.core.design.CeeEmptyState
import com.example.core.design.StatusPill
import com.example.data.di.AppContainer
import com.example.domain.model.ExamModule

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    uid: String,
    module: ExamModule,
    container: AppContainer,
    onOpenResult: (String) -> Unit,
    onBack: () -> Unit
) {
    val results by container.mockExamRepository.observeExamHistory(uid, module)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    var filterDailyOnly by remember { mutableStateOf<Boolean?>(null) }

    val filtered = remember(results, filterDailyOnly) {
        results.filter { r ->
            filterDailyOnly == null || r.isDailyPyq == filterDailyOnly
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Exam History (${module.shortName})") },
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = filterDailyOnly == null,
                        onClick = { filterDailyOnly = null },
                        label = { Text("All (${results.size})") }
                    )
                    FilterChip(
                        selected = filterDailyOnly == false,
                        onClick = { filterDailyOnly = false },
                        label = { Text("Mock Exams") }
                    )
                    FilterChip(
                        selected = filterDailyOnly == true,
                        onClick = { filterDailyOnly = true },
                        label = { Text("Daily PYQ") }
                    )
                }
            }

            if (filtered.isEmpty()) {
                item {
                    CeeEmptyState(
                        title = "No Completed Attempts Yet",
                        message = "Submitted mock tests and Daily PYQ challenges in ${module.shortName} will appear here for full review.",
                        icon = Icons.Rounded.History
                    )
                }
            } else {
                items(filtered, key = { it.attemptId }) { res ->
                    CeeCard(
                        onClick = { onOpenResult(res.attemptId) },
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
                                Text(res.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                StatusPill(
                                    text = "${res.percentage}%",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Text(
                                text = "${NepalTime.formatDateTime(res.completedAtMillis)} • Time: ${NepalTime.formatDurationSeconds(res.timeTakenSeconds)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Score: ${res.totalScore}/${res.maxScore} • Correct: ${res.correctCount} • Wrong: ${res.incorrectCount} • Skipped: ${res.unansweredCount}",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }
}
