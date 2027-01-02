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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.StrikethroughS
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.NepalTime
import com.example.core.common.StudyUrlUtils
import com.example.core.design.CeeCard
import com.example.core.design.CeeColors
import com.example.core.design.CeeEmptyState
import com.example.core.design.LocalIsOnline
import com.example.core.design.MedicalAsyncImage
import com.example.core.design.StatusPill
import com.example.core.design.ZoomableImageDialog
import com.example.core.design.preloadImageUrls
import com.example.domain.model.McqQuestion
import com.example.domain.model.QuestionPaletteState
import com.example.domain.model.StudyImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MockExamScreen(
    viewModel: MockExamViewModel,
    onSubmitted: (String) -> Unit,
    onExitWithoutSubmit: () -> Unit
) {
    val exam by viewModel.activeExam.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val flagMessage by viewModel.flagMessage.collectAsStateWithLifecycle()
    val state = exam

    var showPalette by remember { mutableStateOf(false) }
    var showSubmitConfirm by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var zoomImageUrl by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(flagMessage) {
        val msg = flagMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearFlagMessage()
    }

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

    val safeIndex = state.currentIndex.coerceIn(0, state.questions.lastIndex)
    val pagerState = rememberPagerState(
        initialPage = safeIndex,
        pageCount = { state.questions.size }
    )

    // Sync ViewModel index (Prev/Next/Palette) -> HorizontalPager smoothly
    LaunchedEffect(safeIndex, state.questions.size) {
        if (pagerState.currentPage != safeIndex) {
            pagerState.animateScrollToPage(safeIndex)
        }
    }

    val context = LocalContext.current
    val isOnline = LocalIsOnline.current
    LaunchedEffect(safeIndex, state.questions.size, isOnline) {
        if (isOnline) {
            val upcomingUrls = (safeIndex..(safeIndex + 2).coerceAtMost(state.questions.lastIndex))
                .mapNotNull { state.questions[it].imageUrl.takeIf { url -> url.isNotBlank() } }
            preloadImageUrls(context, upcomingUrls)
        }
    }

    // Sync HorizontalPager user swipe -> ViewModel index
    LaunchedEffect(pagerState.settledPage) {
        if (pagerState.settledPage != state.currentIndex) {
            viewModel.jumpToQuestion(pagerState.settledPage)
        }
    }

    Scaffold(
        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Q ${safeIndex + 1} / ${state.questions.size}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = state.config.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("mock_question_pager"),
                beyondViewportPageCount = 1
            ) { pageIndex ->
                val q = state.questions[pageIndex]
                MockQuestionPage(
                    question = q,
                    selectedOpt = state.selectedAnswers[q.id],
                    isMarked = state.markedForReview.contains(q.id),
                    isFlagged = state.flaggedQuestionIds.contains(q.id),
                    eliminated = state.eliminatedOptions[q.id].orEmpty(),
                    onSelectOption = { idx ->
                        if (state.currentIndex != pageIndex) viewModel.jumpToQuestion(pageIndex)
                        viewModel.selectAnswer(idx)
                    },
                    onToggleStrike = { idx -> viewModel.toggleStrikeOption(q.id, idx) },
                    onToggleMark = {
                        if (state.currentIndex != pageIndex) viewModel.jumpToQuestion(pageIndex)
                        viewModel.toggleMarkForReview()
                    },
                    onToggleFlag = { viewModel.toggleFlag(q) },
                    onClearAnswer = {
                        if (state.currentIndex != pageIndex) viewModel.jumpToQuestion(pageIndex)
                        viewModel.clearAnswer()
                    },
                    onZoomImage = { clickedUrl ->
                        zoomImageUrl = StudyUrlUtils.normalizeImageUrl(clickedUrl).ifBlank { clickedUrl }
                    }
                )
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
                        enabled = safeIndex > 0,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Prev")
                    }
                    OutlinedButton(
                        onClick = { viewModel.nextQuestion() },
                        enabled = safeIndex < state.questions.lastIndex,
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
                            border = if (index == safeIndex) {
                                BorderStroke(2.dp, MaterialTheme.colorScheme.onBackground)
                            } else {
                                null
                            }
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

    if (zoomImageUrl != null) {
        ZoomableImageDialog(
            image = StudyImage(url = zoomImageUrl!!, caption = state.config.title),
            onDismiss = { zoomImageUrl = null }
        )
    }
}

@Composable
private fun MockQuestionPage(
    question: McqQuestion,
    selectedOpt: Int?,
    isMarked: Boolean,
    isFlagged: Boolean,
    eliminated: Set<Int>,
    onSelectOption: (Int) -> Unit,
    onToggleStrike: (Int) -> Unit,
    onToggleMark: () -> Unit,
    onToggleFlag: () -> Unit,
    onClearAnswer: () -> Unit,
    onZoomImage: (String) -> Unit
) {
    val labels = listOf("A", "B", "C", "D", "E")

    Column(
        modifier = Modifier
            .fillMaxSize()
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleFlag) {
                    Icon(
                        imageVector = if (isFlagged) Icons.Rounded.Flag else Icons.Outlined.Flag,
                        contentDescription = "Flag question",
                        tint = if (isFlagged) CeeColors.Error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onToggleMark) {
                    Icon(
                        imageVector = if (isMarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = "Mark for review",
                        tint = if (isMarked) CeeColors.Warning else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (selectedOpt != null) {
                    IconButton(onClick = onClearAnswer) {
                        Icon(Icons.Rounded.Clear, contentDescription = "Clear answer")
                    }
                }
            }
        }

        val stemMedia = remember(question.id, question.question) {
            StudyUrlUtils.extractLinkedImagesFromText(question.question)
        }
        Text(
            text = stemMedia.displayText.ifBlank { question.question },
            style = MaterialTheme.typography.titleMedium
        )

        val primaryImageUrl = remember(question.imageUrl) {
            question.imageUrl.trim()
        }
        val allStemImages = remember(primaryImageUrl, stemMedia.linkedImages) {
            buildList {
                if (primaryImageUrl.isNotBlank()) add(primaryImageUrl)
                stemMedia.linkedImages.forEach { if (it.url !in this) add(it.url) }
            }
        }
        allStemImages.forEach { imgUrl ->
            CeeCard(
                onClick = { onZoomImage(imgUrl) },
                modifier = Modifier.fillMaxWidth()
            ) {
                MedicalAsyncImage(
                    url = imgUrl,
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
            val isStruck = idx in eliminated
            val textColor = if (chosen) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            }
            Surface(
                onClick = { onSelectOption(idx) },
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
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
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
                    IconButton(onClick = { onToggleStrike(idx) }) {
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
