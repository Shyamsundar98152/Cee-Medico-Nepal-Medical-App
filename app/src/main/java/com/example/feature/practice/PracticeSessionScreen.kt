package com.example.feature.practice

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.StrikethroughS
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.design.CeeCard
import com.example.core.design.CeeColors
import com.example.core.design.CeeEmptyState
import com.example.core.design.MedicalAsyncImage
import com.example.core.design.StatusPill
import com.example.core.design.ZoomableImageDialog
import com.example.domain.model.PracticeMode
import com.example.domain.model.StudyImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeSessionScreen(
    viewModel: PracticeViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val session by viewModel.activeSession.collectAsStateWithLifecycle()
    val state = session
    var noteDialogOpen by remember { mutableStateOf(false) }
    var zoomImageUrl by remember { mutableStateOf<String?>(null) }

    if (state == null || state.questions.isEmpty()) {
        CeeEmptyState(
            title = "No Active Practice Session",
            message = "Select a subject, chapter, or random drill to begin practicing.",
            actionLabel = "Back to Practice",
            onAction = onBack
        )
        return
    }

    val question = state.questions[state.currentIndex]
    val selectedOption = state.selectedAnswers[question.id]
    val isRevealed = state.revealedQuestionIds.contains(question.id)
    val eliminated = state.eliminatedOptions[question.id].orEmpty()
    val isBookmarked = state.bookmarkedIds.contains(question.id)
    val currentNote = state.notesByQuestion[question.id].orEmpty()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Q ${state.currentIndex + 1} / ${state.questions.size}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${question.subject} • ${question.chapter}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { noteDialogOpen = true }) {
                        Icon(Icons.Rounded.EditNote, contentDescription = "Personal note")
                    }
                    IconButton(onClick = { viewModel.toggleBookmark(question) }) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "Bookmark question",
                            tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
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
                progress = { (state.currentIndex + 1).toFloat() / state.questions.size.toFloat() },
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        text = state.config.mode.label,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    if (question.source.isNotBlank() || question.year.isNotBlank()) {
                        StatusPill(
                            text = listOf(question.source, question.year).filter { it.isNotBlank() }.joinToString(" • "),
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = question.question,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                if (question.imageUrl.isNotBlank()) {
                    CeeCard(
                        onClick = { zoomImageUrl = question.imageUrl },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        MedicalAsyncImage(
                            url = question.imageUrl,
                            contentDescription = "Question diagram",
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f),
                            contentScale = ContentScale.Fit
                        )
                    }
                }

                val labels = listOf("A", "B", "C", "D", "E")
                question.options.forEachIndexed { idx, optText ->
                    val isSelected = selectedOption == idx
                    val isCorrect = idx == question.correctIndex
                    val isStruck = idx in eliminated

                    val (bgColor, borderColor, textColor) = when {
                        isRevealed && isCorrect -> Triple(
                            CeeColors.SuccessContainer,
                            CeeColors.Success,
                            CeeColors.MainText
                        )
                        isRevealed && isSelected && !isCorrect -> Triple(
                            CeeColors.ErrorContainer,
                            CeeColors.Error,
                            CeeColors.MainText
                        )
                        isSelected -> Triple(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        else -> Triple(
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                            MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Surface(
                        onClick = { viewModel.selectAnswer(question, idx) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("practice_option_$idx"),
                        shape = RoundedCornerShape(14.dp),
                        color = bgColor,
                        border = BorderStroke(if (isSelected || (isRevealed && isCorrect)) 1.5.dp else 1.dp, borderColor)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "${labels.getOrElse(idx) { "${idx + 1}" }}.",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                            Text(
                                text = optText,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isStruck) textColor.copy(alpha = 0.45f) else textColor,
                                textDecoration = if (isStruck) TextDecoration.LineThrough else TextDecoration.None,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.toggleStrikeOption(question.id, idx) }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.StrikethroughS,
                                    contentDescription = "Strike out option",
                                    tint = if (isStruck) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                if (!isRevealed && state.config.mode != PracticeMode.EXAM_SIMULATION) {
                    OutlinedButton(
                        onClick = { viewModel.revealAnswer(question.id) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Reveal Answer & Explanation")
                    }
                }

                if (isRevealed) {
                    CeeCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = CeeColors.Success,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Correct Answer: ${labels.getOrElse(question.correctIndex) { "" }}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CeeColors.Success
                                )
                            }
                            Text(
                                text = question.explanation.ifBlank { "No detailed explanation attached in database for this item." },
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                if (currentNote.isNotBlank()) {
                    CeeCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Personal Note", style = MaterialTheme.typography.labelLarge)
                            Text(currentNote, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            Surface(tonalElevation = 3.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.previousQuestion() },
                        enabled = state.currentIndex > 0,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Previous")
                    }
                    Button(
                        onClick = { viewModel.nextQuestion() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (state.currentIndex == state.questions.lastIndex) "Finish" else "Next")
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                    }
                }
            }
        }
    }

    if (noteDialogOpen) {
        var draft by remember(question.id) { mutableStateOf(currentNote) }
        AlertDialog(
            onDismissRequest = { noteDialogOpen = false },
            title = { Text("Personal Note") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("Add high-yield takeaway") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.savePersonalNote(question, draft)
                    noteDialogOpen = false
                }) {
                    Text("Save Note")
                }
            },
            dismissButton = {
                TextButton(onClick = { noteDialogOpen = false }) { Text("Cancel") }
            }
        )
    }

    if (zoomImageUrl != null) {
        ZoomableImageDialog(
            image = StudyImage(url = zoomImageUrl!!, caption = question.subject),
            onDismiss = { zoomImageUrl = null }
        )
    }
}
