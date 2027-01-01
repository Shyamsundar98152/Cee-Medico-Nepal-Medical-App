package com.example.feature.dashboard

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AssignmentTurnedIn
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.core.common.NepalTime
import com.example.core.common.UiState
import com.example.core.datastore.ThemeMode
import com.example.core.design.AccountStatusBadge
import com.example.core.design.CeeCard
import com.example.core.design.CeeColors
import com.example.core.design.ModuleSelectorChips
import com.example.core.design.OfflineBanner
import com.example.core.design.StatusPill
import com.example.domain.model.AccountStatus
import com.example.domain.model.ActiveMockExamState
import com.example.domain.model.DailyPyqQuiz
import com.example.domain.model.ExamModule
import com.example.feature.session.SessionState

@Composable
fun DashboardScreen(
    session: SessionState,
    viewModel: DashboardViewModel,
    lastSyncedLabel: String,
    onSelectModule: (ExamModule) -> Unit,
    onToggleTheme: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSubscription: () -> Unit,
    onStartMockExam: () -> Unit,
    onResumeActiveExam: () -> Unit,
    onOpenPractice: () -> Unit,
    onOpenStudyCards: () -> Unit,
    onOpenDailyPyq: () -> Unit,
    onOpenMistakes: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    onOpenResult: (String) -> Unit
) {
    val dailyState by viewModel.dailyPyqState.collectAsStateWithLifecycle()
    val activeExam by viewModel.activeExam.collectAsStateWithLifecycle()
    val countdown by viewModel.countdownText.collectAsStateWithLifecycle()

    LaunchedEffect(session.selectedModule) {
        viewModel.onModuleChanged(session.selectedModule)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            DashboardTopBar(
                session = session,
                onOpenProfile = onOpenProfile,
                onOpenNotifications = onOpenNotifications,
                onToggleTheme = onToggleTheme,
                onOpenSubscription = onOpenSubscription
            )
        }

        if (!session.isOnline) {
            item {
                OfflineBanner(
                    isOnline = session.isOnline,
                    lastSyncedLabel = lastSyncedLabel,
                    onSyncClick = onSyncNow
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Examination Track",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ModuleSelectorChips(
                    selectedModule = session.selectedModule,
                    onSelectModule = onSelectModule
                )
            }
        }

        if (session.access.status == AccountStatus.EXPIRED || session.access.status == AccountStatus.PENDING) {
            item {
                SubscriptionNoticeBanner(
                    status = session.access.status,
                    title = session.access.statusBannerTitle,
                    message = session.access.statusBannerMessage,
                    onAction = onOpenSubscription
                )
            }
        }

        if (activeExam != null) {
            item {
                ResumeExamCard(
                    exam = activeExam!!,
                    onResume = onResumeActiveExam
                )
            }
        }

        item {
            WelcomeHeroCard(session = session)
        }

        item {
            DailyPyqCard(
                dailyState = dailyState,
                countdown = countdown,
                onRefresh = { viewModel.loadDailyPyq(session.selectedModule) },
                onStartDailyPyq = onOpenDailyPyq,
                onViewLeaderboard = onOpenLeaderboard
            )
        }

        item {
            QuickActionsSection(
                onStartMockExam = onStartMockExam,
                onOpenPractice = onOpenPractice,
                onOpenStudyCards = onOpenStudyCards,
                onOpenDailyPyq = onOpenDailyPyq,
                onOpenMistakes = onOpenMistakes,
                onOpenLeaderboard = onOpenLeaderboard
            )
        }

        item {
            DashboardStatsGrid(session = session)
        }

        if (session.stats.recentResults.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Recent Performance",
                        style = MaterialTheme.typography.titleMedium
                    )
                    session.stats.recentResults.take(3).forEach { res ->
                        CeeCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onOpenResult(res.attemptId) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = res.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${NepalTime.formatDateOnly(res.completedAtMillis)} • ${res.correctCount}/${res.totalQuestions} correct",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    text = "${res.percentage.toInt()}%",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardTopBar(
    session: SessionState,
    onOpenProfile: () -> Unit,
    onOpenNotifications: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenSubscription: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp
            ) {
                Image(
                    painter = painterResource(R.drawable.img_cee_logo),
                    contentDescription = "CEE Medico Nepal Logo",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            }
            Column {
                Text(
                    text = "CEE Medico Nepal",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = onOpenSubscription,
                        shape = RoundedCornerShape(50),
                        color = Color.Transparent
                    ) {
                        AccountStatusBadge(status = session.access.status)
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onToggleTheme) {
                Icon(
                    imageVector = if (session.settings.themeMode == ThemeMode.DARK) {
                        Icons.Rounded.LightMode
                    } else {
                        Icons.Rounded.DarkMode
                    },
                    contentDescription = "Toggle theme"
                )
            }
            IconButton(onClick = onOpenNotifications) {
                Icon(
                    imageVector = Icons.Rounded.Notifications,
                    contentDescription = "Notifications"
                )
            }
            IconButton(onClick = onOpenProfile) {
                if (session.profile.photoUrl.isNotBlank()) {
                    AsyncImage(
                        model = session.profile.photoUrl,
                        contentDescription = "Profile",
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = "Profile"
                    )
                }
            }
        }
    }
}

@Composable
private fun WelcomeHeroCard(session: SessionState) {
    val firstName = session.profile.name.substringBefore(" ").ifBlank { "Doctor" }
    CeeCard(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            CeeColors.PrimaryDark,
                            CeeColors.PrimaryBlue,
                            CeeColors.AccentBlue
                        )
                    )
                )
        ) {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_hero_medical_1798823949397)
            } else {
                null
            }
            AsyncImage(
                model = R.drawable.img_hero_medical_1798823949397,
                contentDescription = null,
                placeholder = previewPainter,
                error = previewPainter,
                modifier = Modifier
                    .matchParentSize()
                    .aspectRatio(16f / 9f, matchHeightConstraintsFirst = true),
                contentScale = ContentScale.Crop,
                alpha = 0.22f
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        text = session.selectedModule.displayName,
                        containerColor = Color.White.copy(alpha = 0.2f),
                        contentColor = Color.White
                    )
                    StatusPill(
                        text = "${session.stats.currentStreakDays}d Streak",
                        containerColor = Color.White.copy(alpha = 0.2f),
                        contentColor = Color.White,
                        icon = Icons.Rounded.LocalFireDepartment
                    )
                }
                Text(
                    text = "Namaste, $firstName",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Text(
                    text = if (session.stats.totalMcqsAttempted > 0) {
                        "${session.stats.totalMcqsAttempted} MCQs practiced • ${session.stats.overallAccuracy.toInt()}% accuracy in ${session.selectedModule.shortName}."
                    } else {
                        "Begin your ${session.selectedModule.subtitle} preparation today."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.92f)
                )
            }
        }
    }
}

@Composable
private fun SubscriptionNoticeBanner(
    status: AccountStatus,
    title: String,
    message: String,
    onAction: () -> Unit
) {
    val bg = if (status == AccountStatus.PENDING) CeeColors.WarningContainer else CeeColors.ErrorContainer
    val fg = if (status == AccountStatus.PENDING) CeeColors.Warning else CeeColors.Error
    CeeCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = bg,
        borderColor = fg.copy(alpha = 0.35f)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.WorkspacePremium,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(26.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = fg)
                Text(message, style = MaterialTheme.typography.bodySmall, color = CeeColors.MainText)
            }
            TextButton(onClick = onAction) {
                Text(if (status == AccountStatus.PENDING) "Status" else "Renew")
            }
        }
    }
}

@Composable
private fun ResumeExamCard(
    exam: ActiveMockExamState,
    onResume: () -> Unit
) {
    CeeCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Timer,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(28.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Interrupted Exam Saved",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "${exam.config.title} • ${exam.selectedAnswers.size}/${exam.questions.size} answered • ${NepalTime.formatDurationSeconds(exam.remainingSeconds)} left",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Button(onClick = onResume) {
                Text("Resume")
            }
        }
    }
}

@Composable
private fun DailyPyqCard(
    dailyState: UiState<DailyPyqQuiz>,
    countdown: String,
    onRefresh: () -> Unit,
    onStartDailyPyq: () -> Unit,
    onViewLeaderboard: () -> Unit
) {
    val todayNst = NepalTime.todayDateKey()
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Daily PYQ Challenge",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                StatusPill(
                    text = "NST $todayNst",
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            when (dailyState) {
                UiState.Loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Checking today's scheduled challenge...", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                is UiState.Error -> {
                    Text(
                        text = dailyState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    OutlinedButton(onClick = onRefresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Retry")
                    }
                }

                is UiState.Success -> {
                    val quiz = dailyState.data
                    if (!quiz.isConfigured) {
                        Text(
                            text = "No Daily PYQ is published yet for $todayNst (${quiz.module.shortName}). Next challenge window resets in $countdown NST.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = onRefresh) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Check Again")
                        }
                    } else {
                        Text(
                            text = quiz.title,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "${quiz.questions.size} PYQs • ${quiz.durationMinutes} min • Closes in $countdown",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (quiz.isAttemptedByUser) {
                            val scoreText = quiz.userResult?.let {
                                "Completed • Score ${it.totalScore}/${it.maxScore} (${it.percentage.toInt()}%)"
                            } ?: "Completed today (1 attempt limit)"
                            StatusPill(
                                text = scoreText,
                                containerColor = CeeColors.SuccessContainer,
                                contentColor = CeeColors.Success,
                                icon = Icons.Rounded.AssignmentTurnedIn
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onStartDailyPyq,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("daily_pyq_action_button")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (quiz.isAttemptedByUser && quiz.singleAttemptOnly) "View Challenge" else "Start Challenge")
                            }
                            OutlinedButton(
                                onClick = onViewLeaderboard,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Leaderboard, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Leaderboard")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionsSection(
    onStartMockExam: () -> Unit,
    onOpenPractice: () -> Unit,
    onOpenStudyCards: () -> Unit,
    onOpenDailyPyq: () -> Unit,
    onOpenMistakes: () -> Unit,
    onOpenLeaderboard: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Quick Actions",
            style = MaterialTheme.typography.titleMedium
        )
        val actions = listOf(
            Triple("Start Mock Exam", Icons.Rounded.Timer, onStartMockExam),
            Triple("Practice MCQs", Icons.Rounded.Quiz, onOpenPractice),
            Triple("Study Cards", Icons.Rounded.MenuBook, onOpenStudyCards),
            Triple("Daily PYQ", Icons.Rounded.AutoAwesome, onOpenDailyPyq),
            Triple("Revise Mistakes", Icons.Rounded.ErrorOutline, onOpenMistakes),
            Triple("Leaderboard", Icons.Rounded.Leaderboard, onOpenLeaderboard)
        )
        actions.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { (label, icon, onClick) ->
                    CeeCard(
                        onClick = onClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_action_${label.lowercase().replace(" ", "_")}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardStatsGrid(session: SessionState) {
    val s = session.stats
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Your Progress (${session.selectedModule.shortName})",
            style = MaterialTheme.typography.titleMedium
        )
        val rows = listOf(
            listOf(
                StatItem("Exams Attempted", "${s.totalExamsAttempted}", MaterialTheme.colorScheme.primary),
                StatItem("MCQs Attempted", "${s.totalMcqsAttempted}", MaterialTheme.colorScheme.primary),
                StatItem("Accuracy", "${s.overallAccuracy.toInt()}%", CeeColors.Success)
            ),
            listOf(
                StatItem("Correct", "${s.correctAnswers}", CeeColors.Success),
                StatItem("Incorrect", "${s.incorrectAnswers}", CeeColors.Error),
                StatItem("Skipped", "${s.skippedQuestions}", CeeColors.Warning)
            ),
            listOf(
                StatItem("Bookmarks", "${s.bookmarkedCount}", MaterialTheme.colorScheme.primary),
                StatItem("Wrong Bank", "${s.wrongQuestionsCount}", CeeColors.Error),
                StatItem("Study Streak", "${s.currentStreakDays}d", CeeColors.Warning)
            )
        )
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { item ->
                    CeeCard(modifier = Modifier.weight(1f)) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = item.value,
                                style = MaterialTheme.typography.titleLarge,
                                color = item.accent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class StatItem(val label: String, val value: String, val accent: Color)
