package com.example.feature.leaderboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.common.NepalTime
import com.example.core.common.UiState
import com.example.core.design.CeeCard
import com.example.core.design.CeeColors
import com.example.core.design.CeeEmptyState
import com.example.core.design.CeeErrorState
import com.example.core.design.CeeLoadingState
import com.example.core.design.StatusPill
import com.example.data.di.AppContainer
import com.example.domain.model.DailyLeaderboardSummary
import com.example.domain.model.ExamModule
import com.example.domain.model.LeaderboardBoard
import com.example.domain.model.LeaderboardPeriod
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LeaderboardScreen(
    uid: String,
    module: ExamModule,
    container: AppContainer,
    onBack: () -> Unit
) {
    var period by remember { mutableStateOf(LeaderboardPeriod.WEEKLY) }
    var courseFilter by remember(module) { mutableStateOf<ExamModule?>(module) }
    var uiState by remember { mutableStateOf<UiState<LeaderboardBoard>>(UiState.Loading) }
    val scope = rememberCoroutineScope()

    fun load(forceRefresh: Boolean = false) {
        scope.launch {
            uiState = UiState.Loading
            val res = container.leaderboardRepository.fetchLeaderboardBoard(
                module = courseFilter,
                period = period,
                currentUserId = uid,
                dateKey = NepalTime.todayDateKey(),
                forceRefresh = forceRefresh
            )
            uiState = res.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Failed to load leaderboard") }
            )
        }
    }

    LaunchedEffect(courseFilter, period) { load(forceRefresh = false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Daily & National Rankings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { load(forceRefresh = true) },
                        modifier = Modifier.testTag("refresh_leaderboard_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh leaderboard")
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = courseFilter == null,
                        onClick = { courseFilter = null },
                        label = { Text("All Courses") }
                    )
                    ExamModule.entries.forEach { mod ->
                        FilterChip(
                            selected = courseFilter == mod,
                            onClick = { courseFilter = mod },
                            label = { Text(mod.shortName) }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LeaderboardPeriod.entries.forEach { p ->
                        FilterChip(
                            selected = period == p,
                            onClick = { period = p },
                            label = { Text(p.label) }
                        )
                    }
                }
            }

            when (val st = uiState) {
                UiState.Loading -> CeeLoadingState("Fetching NST daily & national rankings...")
                is UiState.Error -> CeeErrorState(message = st.message, onRetry = { load(forceRefresh = true) })
                is UiState.Success -> {
                    val board = st.data
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            DailyRankingCard(
                                summary = board.dailySummary,
                                courseLabel = courseFilter?.shortName ?: "All Courses"
                            )
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "National Leaderboard (${period.label})",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                StatusPill(
                                    text = "Public Names Only",
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    icon = Icons.Rounded.Lock
                                )
                            }
                        }

                        if (board.periodEntries.isEmpty()) {
                            item {
                                CeeEmptyState(
                                    title = "No Rankings Yet",
                                    message = "Be the first to submit a ${period.label.lowercase()} attempt in ${courseFilter?.shortName ?: "any course"}.",
                                    icon = Icons.Rounded.Leaderboard
                                )
                            }
                        } else {
                            items(
                                items = board.periodEntries,
                                key = { "${it.rank}_${it.userId}_${it.moduleId}" }
                            ) { entry ->
                                CeeCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    containerColor = if (entry.isCurrentUser) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = "#${entry.rank}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = if (entry.isCurrentUser) "${entry.displayName} (You)" else entry.displayName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                StatusPill(
                                                    text = ExamModule.fromId(entry.moduleId).shortName,
                                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = "${entry.attemptsCount} attempt(s) • ${entry.percentile}th percentile",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusPill(
                                            text = "${entry.score}",
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        )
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

@Composable
private fun DailyRankingCard(
    summary: DailyLeaderboardSummary,
    courseLabel: String
) {
    CeeCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = CeeColors.Warning
                    )
                    Text(
                        text = "Daily Ranking Today ($courseLabel)",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                StatusPill(
                    text = "NST ${summary.dateKey}",
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DailyKpiBox(
                    label = "My Rank",
                    value = summary.myRank?.let { "#$it/${summary.totalParticipants}" } ?: "—",
                    modifier = Modifier.weight(1f)
                )
                DailyKpiBox(
                    label = "My Marks",
                    value = if (summary.myRank != null) "${summary.myMarks}" else "—",
                    modifier = Modifier.weight(1f)
                )
                DailyKpiBox(
                    label = "Accuracy",
                    value = if (summary.myRank != null) "${summary.myAccuracyPercent}%" else "—",
                    modifier = Modifier.weight(1f)
                )
                DailyKpiBox(
                    label = "Top / Avg",
                    value = "${summary.topMarks} / ${(summary.averageMarks * 10).roundToInt() / 10.0}",
                    modifier = Modifier.weight(1f)
                )
            }

            if (summary.myRank != null) {
                val gapToTop = max(0.0, ((summary.topMarks - summary.myMarks) * 100.0).roundToInt() / 100.0)
                val percentileTxt = summary.myPercentile?.let { " • ${it}th percentile" } ?: ""
                Text(
                    text = if (summary.myRank == 1) {
                        "You are leading today's board across ${summary.totalParticipants} students$percentileTxt!"
                    } else {
                        "Gap to #1: $gapToTop marks across ${summary.totalParticipants} students today$percentileTxt."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            } else {
                Text(
                    text = "Submit an exam or Daily PYQ today to claim your rank (${summary.totalParticipants} students ranked today).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (summary.dailyEntries.isNotEmpty()) {
                HorizontalDivider()
                Text("Top ${summary.dailyEntries.size} Today", style = MaterialTheme.typography.labelLarge)
                summary.dailyEntries.forEach { d ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "#${d.rank} ${if (d.isCurrentUser) "${d.displayName} (You)" else d.displayName}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (d.isCurrentUser) FontWeight.Bold else FontWeight.Normal,
                            color = if (d.isCurrentUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${d.score}/${d.maxScore} marks",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyKpiBox(label: String, value: String, modifier: Modifier = Modifier) {
    CeeCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
