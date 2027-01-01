package com.example.feature.schedule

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.core.common.NepalTime
import com.example.core.common.NotificationsHelper
import com.example.core.common.UiState
import com.example.core.design.CeeCard
import com.example.core.design.CeeColors
import com.example.core.design.CeeEmptyState
import com.example.core.design.CeeErrorState
import com.example.core.design.CeeLoadingState
import com.example.core.design.StatusPill
import com.example.data.di.AppContainer
import com.example.domain.model.ExamModule
import com.example.domain.model.ExamScheduleItem
import com.example.domain.model.MockExamConfig
import com.example.feature.mock.MockExamViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    module: ExamModule,
    container: AppContainer,
    mockExamViewModel: MockExamViewModel,
    onStartScheduledExam: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var uiState by remember { mutableStateOf<UiState<List<ExamScheduleItem>>>(UiState.Loading) }
    var showCompleted by remember { mutableStateOf(false) }

    fun load() {
        scope.launch {
            uiState = UiState.Loading
            val res = container.scheduleRepository.fetchSchedules(module)
            uiState = res.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Unable to fetch exam schedules") }
            )
        }
    }

    LaunchedEffect(module) { load() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Exam Schedule (NST)") },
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
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !showCompleted,
                    onClick = { showCompleted = false },
                    label = { Text("Upcoming & Live") }
                )
                FilterChip(
                    selected = showCompleted,
                    onClick = { showCompleted = true },
                    label = { Text("Completed") }
                )
            }

            when (val st = uiState) {
                UiState.Loading -> CeeLoadingState("Loading examSchedules from Firebase...")
                is UiState.Error -> CeeErrorState(message = st.message, onRetry = { load() })
                is UiState.Success -> {
                    val now = System.currentTimeMillis()
                    val filtered = st.data.filter { item ->
                        val isOver = item.endTimeMillis > 0L && item.endTimeMillis < now
                        if (showCompleted) isOver else !isOver
                    }
                    if (filtered.isEmpty()) {
                        CeeEmptyState(
                            title = "No Configured Exams",
                            message = "There are no ${if (showCompleted) "completed" else "upcoming"} exams configured under Firebase path 'examSchedules' for ${module.shortName}.",
                            icon = Icons.Rounded.CalendarMonth
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(filtered, key = { it.id }) { item ->
                                val isLive = item.startTimeMillis in 1..now && (item.endTimeMillis == 0L || item.endTimeMillis >= now)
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
                                                text = if (isLive) "LIVE NOW" else item.dateDisplay,
                                                containerColor = if (isLive) CeeColors.SuccessContainer else MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = if (isLive) CeeColors.Success else MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            Text(
                                                "${item.durationMinutes} min • ${item.questionCount} Qs",
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                        Text(item.title, style = MaterialTheme.typography.titleMedium)
                                        if (item.startTimeMillis > 0L) {
                                            Text(
                                                text = "Starts: ${NepalTime.formatDateTime(item.startTimeMillis)}",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                        Text(
                                            text = item.instructions,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (!showCompleted) {
                                                OutlinedButton(
                                                    onClick = {
                                                        NotificationsHelper.showLocalNotification(
                                                            context = context,
                                                            channelId = NotificationsHelper.CHANNEL_EXAMS,
                                                            notificationId = item.id.hashCode(),
                                                            title = "Exam Reminder: ${item.title}",
                                                            body = "Scheduled for ${NepalTime.formatDateTime(item.startTimeMillis)} (${item.durationMinutes} min).",
                                                            deepLinkRoute = "schedule"
                                                        )
                                                        scope.launch {
                                                            snackbar.showSnackbar("Exam reminder notification posted.")
                                                        }
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null)
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Remind Me")
                                                }
                                            }
                                            if (isLive) {
                                                Button(
                                                    onClick = {
                                                        mockExamViewModel.startMockExam(
                                                            config = MockExamConfig(
                                                                examId = item.id,
                                                                title = item.title,
                                                                moduleId = item.module.id,
                                                                questionCount = item.questionCount,
                                                                durationMinutes = item.durationMinutes,
                                                                markingScheme = item.markingScheme,
                                                                scheduleId = item.id
                                                            ),
                                                            onStarted = onStartScheduledExam,
                                                            onEmpty = { msg -> scope.launch { snackbar.showSnackbar(msg) } }
                                                        )
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Enter Exam")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
