package com.example.feature.mock

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.NepalTime
import com.example.core.design.CeeCard
import com.example.core.design.CeeColors
import com.example.core.design.CeeEmptyState
import com.example.core.design.MedicalAsyncImage
import com.example.core.design.StatusPill
import com.example.domain.model.QuestionPaletteState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MockExamScreen(
    viewModel: MockExamViewModel,
    onSubmitted: (String) -> Unit,
    onExitWithoutSubmit: () -> Unit
) {
    val exam by viewModel.activeExam.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val state = exam

    var showPalette by remember { mutableStateOf(false) }
    var showSubmitConfirm by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }

    BackHandler { showExitConfirm = true }

    if (state == null || state.questions.isEmpty()) {
        CeeEmptyState(
            title = "No Active Mock Exam",
            message = "Start a mock exam from the Mock tab.",
            actionLabel = "Go Back",
            onAction = onExitWithoutSubmit
        )
        return
    }

    val question = state.questions[state.currentIndex]
    val selectedOpt = state.selectedAnswers[question.id]
    val isMarked = state.markedForReview.contains(question.id)
    val labels = listOf("A", "B", "C", "D", "E")

    Scaffold(
        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Q ${state.currentIndex + 1} / ${state.questions.size}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = state.config.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { showExitConfirm = true }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Exit exam")
                    }
                },
                actions = {
                    StatusPill(
                        text = NepalTime.formatDurationSeconds(state.remainingSeconds),
                        containerColor = if (state.remainingSeconds < 300L) {
                            CeeColors.ErrorContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        contentColor = if (state.remainingSeconds < 300L) {
                            CeeColors.Error
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        icon = Icons.Rounded.Timer
                    )
                    IconButton(onClick = { showPalette = true }) {
                        Icon(Icons.Rounded.GridView, contentDescription = "Question palette")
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
            LinearProgressIndicator(
                progress = { state.selectedAnswers.size.toFloat() / state.questions.size.toFloat() },
                modifier = Modifier.fillMaxWidth()
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        text = question.subject.ifBlank { "General" },
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row {
                        IconButton(onClick = { viewModel.toggleMarkForReview() }) {
                            Icon(
                                imageVector = if (isMarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = "Mark for review",
                                tint = if (isMarked) CeeColors.Warning else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (selectedOpt != null) {
                            IconButton(onClick = { viewModel.clearAnswer() }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Clear answer")
                            }
                        }
                    }
                }

                Text(
                    text = question.question,
                    style = MaterialTheme.typography.titleMedium
                )

                if (question.imageUrl.isNotBlank()) {
                    CeeCard(modifier = Modifier.fillMaxWidth()) {
                        MedicalAsyncImage(
                            url = question.imageUrl,
                            contentDescription = "Question image",
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f),
                            contentScale = ContentScale.Fit
                        )
                    }
                }

                question.options.forEachIndexed { idx, optText ->
                    val chosen = selectedOpt == idx
                    Surface(
                        onClick = { viewModel.selectAnswer(idx) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mock_option_$idx"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (chosen) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = if (chosen) 2.dp else 1.dp,
                            color = if (chosen) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "${labels.getOrElse(idx) { "${idx + 1}" }}.",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = optText,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Surface(tonalElevation = 4.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.previousQuestion() },
                        enabled = state.currentIndex > 0,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Prev")
                    }
                    OutlinedButton(
                        onClick = { viewModel.nextQuestion() },
                        enabled = state.currentIndex < state.questions.lastIndex,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Next")
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Button(
                        onClick = { showSubmitConfirm = true },
                        enabled = !isSubmitting,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("submit_mock_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = CeeColors.Success)
                    ) {
                        Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Submit")
                    }
                }
            }
        }
    }

    if (showPalette) {
        ModalBottomSheet(onDismissRequest = { showPalette = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Question Palette", style = MaterialTheme.typography.titleLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PaletteLegendItem("Answered", CeeColors.Success)
                    PaletteLegendItem("Marked", CeeColors.Warning)
                    PaletteLegendItem("Skipped", CeeColors.Error)
                    PaletteLegendItem("Unseen", MaterialTheme.colorScheme.outline)
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 48.dp),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(300.dp)
                ) {
                    items(state.questions.size) { index ->
                        val pState = viewModel.paletteStateFor(index)
                        val (bg, fg) = when (pState) {
                            QuestionPaletteState.ANSWERED -> CeeColors.Success to Color.White
                            QuestionPaletteState.MARKED_FOR_REVIEW -> CeeColors.Warning to Color.White
                            QuestionPaletteState.ANSWERED_AND_MARKED -> CeeColors.PrimaryBlue to Color.White
                            QuestionPaletteState.VISITED_UNANSWERED -> CeeColors.ErrorContainer to CeeColors.Error
                            QuestionPaletteState.NOT_VISITED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Surface(
                            onClick = {
                                viewModel.jumpToQuestion(index)
                                showPalette = false
                            },
                            modifier = Modifier.size(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = bg,
                            border = if (index == state.currentIndex) {
                                BorderStroke(2.dp, MaterialTheme.colorScheme.onBackground)
                            } else null
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${index + 1}",
                                    color = fg,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSubmitConfirm) {
        val answered = state.selectedAnswers.size
        val unanswered = state.questions.size - answered
        AlertDialog(
            onDismissRequest = { showSubmitConfirm = false },
            title = { Text("Submit Examination?") },
            text = {
                Text(
                    "Answered: $answered\nUnanswered: $unanswered\nMarked for Review: ${state.markedForReview.size}\n\nAre you sure you want to finish and submit?"
                )
            },
            confirmButton = {
                Button(onClick = {
                    showSubmitConfirm = false
                    viewModel.submitExam(onSubmitted)
                }) {
                    Text("Submit Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitConfirm = false }) { Text("Continue Exam") }
            }
        )
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("Pause or Discard Exam?") },
            text = {
                Text("Your progress and remaining timer (${NepalTime.formatDurationSeconds(state.remainingSeconds)}) are auto-saved. You can pause and resume later, or discard this attempt.")
            },
            confirmButton = {
                Button(onClick = {
                    showExitConfirm = false
                    onExitWithoutSubmit()
                }) {
                    Text("Save & Pause")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showExitConfirm = false
                    viewModel.discardActiveExam(onExitWithoutSubmit)
                }) {
                    Text("Discard Exam", color = CeeColors.Error)
                }
            }
        )
    }
}

@Composable
private fun PaletteLegendItem(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}
