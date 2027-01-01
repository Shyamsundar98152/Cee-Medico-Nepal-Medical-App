package com.example.feature.cards

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.StudyUrlUtils
import com.example.core.design.CeeCard
import com.example.core.design.CeeColors
import com.example.core.design.CeeEmptyState
import com.example.core.design.LocalIsOnline
import com.example.core.design.MedicalAsyncImage
import com.example.core.design.StatusPill
import com.example.core.design.SwipeableImageGalleryDialog
import com.example.core.design.preloadImageUrls
import com.example.domain.model.ExamModule
import com.example.domain.model.StudyCard
import com.example.domain.model.StudyImage

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StudyCardReaderScreen(
    bookmarkModule: ExamModule = ExamModule.NMCLE,
    viewModel: StudyCardsViewModel,
    fontScale: Float,
    onFontScaleChange: (Float) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val card by viewModel.selectedCard.collectAsStateWithLifecycle()
    val isCompleted by viewModel.isCardCompleted.collectAsStateWithLifecycle()
    val note by viewModel.cardNote.collectAsStateWithLifecycle()
    val isBookmarked by viewModel.isBookmarked.collectAsStateWithLifecycle()

    var showFontDialog by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var galleryImages by remember { mutableStateOf<List<StudyImage>>(emptyList()) }
    var galleryInitialIndex by remember { mutableIntStateOf(0) }

    val current = card
    if (current == null) {
        CeeEmptyState(
            title = "No Study Topic Selected",
            message = "Choose a topic from Study Notes & Flashcards.",
            actionLabel = "Back",
            onAction = onBack
        )
        return
    }

    val openLightbox: (List<StudyImage>, Int) -> Unit = { imgs, index ->
        val visualImgs = imgs.filter { it.type != "video" }
        if (visualImgs.isNotEmpty()) {
            galleryImages = visualImgs
            galleryInitialIndex = index.coerceIn(0, visualImgs.lastIndex)
        }
    }

    val bodyFontSize = (15f * fontScale).sp
    val bodyLineHeight = (23f * fontScale).sp
    val (hasPrev, hasNext) = remember(current.id) { viewModel.adjacentState(current) }

    val context = LocalContext.current
    val isOnline = LocalIsOnline.current
    LaunchedEffect(current.id, isOnline) {
        if (isOnline) {
            val urls = buildList {
                current.images.forEach { m ->
                    if (m.type != "video") {
                        add(m.url)
                        if (m.fallbackUrl.isNotBlank()) add(m.fallbackUrl)
                    } else {
                        StudyUrlUtils.extractYouTubeId(m.url)?.let { ytId ->
                            add("https://img.youtube.com/vi/$ytId/hqdefault.jpg")
                        }
                    }
                }
                StudyUrlUtils.extractLinkedImagesFromText(current.notesText).linkedImages.forEach { add(it.url) }
            }
            preloadImageUrls(context, urls)
        }
    }

    val allMedia = current.images
    val topicMedia = remember(allMedia) {
        allMedia.filter { it.placement in setOf("topic", "general", "gallery", "overview", "") }
    }
    val introMedia = remember(allMedia) { mediaForPlacement(allMedia, "intro", null) }
    val quickMedia = remember(allMedia) { mediaForPlacement(allMedia, "quick", null) }
    val notesMedia = remember(allMedia) { mediaForPlacement(allMedia, "notes", null) }
    val pearlMedia = remember(allMedia) { mediaForPlacement(allMedia, "pearl", null) }
    val mnemonicMedia = remember(allMedia) { mediaForPlacement(allMedia, "mnemonic", null) }
    val flashMediaAll = remember(allMedia) { mediaForPlacement(allMedia, "flashcard", null) }
    val selfMediaAll = remember(allMedia) { mediaForPlacement(allMedia, "selftest", null) }

    Scaffold(
        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(current.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text(
                            "${current.subject} • ${current.chapter}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("reader_back_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showFontDialog = true }) {
                        Icon(Icons.Rounded.TextFields, contentDescription = "Text size")
                    }
                    IconButton(onClick = { showNoteDialog = true }) {
                        Icon(Icons.Rounded.EditNote, contentDescription = "Personal note")
                    }
                    IconButton(onClick = { viewModel.toggleBookmark(current, bookmarkModule) }) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "Bookmark topic"
                        )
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(
                            text = current.subject,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        StatusPill(
                            text = current.chapter,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (current.difficulty.isNotBlank()) {
                            StatusPill(
                                text = current.difficulty,
                                containerColor = CeeColors.WarningContainer,
                                contentColor = CeeColors.Warning
                            )
                        }
                    }
                    Text(current.title, style = MaterialTheme.typography.headlineMedium)
                    if (current.subheading.isNotBlank()) {
                        Text(
                            current.subheading,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (current.summary.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                RichLinkedTextBlock(
                                    text = current.summary,
                                    fontSize = bodyFontSize,
                                    lineHeight = bodyLineHeight,
                                    onImageClick = { img -> openLightbox(listOf(img), 0) }
                                )
                            }
                        }
                    }
                }
            }

            if (introMedia.isNotEmpty()) {
                item {
                    MediaGalleryBlock(
                        title = "Overview Visuals",
                        items = introMedia,
                        onOpenLightbox = openLightbox
                    )
                }
            }

            if (topicMedia.isNotEmpty()) {
                item {
                    MediaGalleryBlock(
                        title = "Visuals & Diagrams (Tap to zoom)",
                        items = topicMedia,
                        onOpenLightbox = openLightbox
                    )
                }
            }

            if (current.learningObjectives.isNotEmpty()) {
                item {
                    StudyAccentSectionCard(
                        title = "Learning Objectives",
                        accentColor = CeeColors.StudyObjAccent,
                        points = current.learningObjectives,
                        fontSize = bodyFontSize,
                        lineHeight = bodyLineHeight,
                        onImageClick = { img -> openLightbox(listOf(img), 0) }
                    )
                }
            }

            if (current.topicType.isNotBlank() || current.source.isNotBlank() || current.tags.isNotEmpty()) {
                item {
                    CeeCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Topic Information", style = MaterialTheme.typography.titleMedium)
                            if (current.topicType.isNotBlank()) {
                                Text(
                                    "Type: ${current.topicType.replace('_', ' ')}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (current.source.isNotBlank()) {
                                Text(
                                    "Content basis: ${current.source}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (current.tags.isNotEmpty()) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    current.tags.forEach { tag ->
                                        StatusPill(
                                            text = "#$tag",
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (current.quickRevision.isNotEmpty() || quickMedia.isNotEmpty()) {
                item {
                    StudyAccentSectionCard(
                        title = if (current.quickRevision.isNotEmpty()) "Quick Revision" else "Quick Revision Visuals",
                        accentColor = CeeColors.StudyQuickAccent,
                        points = current.quickRevision,
                        media = quickMedia,
                        fontSize = bodyFontSize,
                        lineHeight = bodyLineHeight,
                        onOpenLightbox = openLightbox,
                        onImageClick = { img -> openLightbox(listOf(img), 0) }
                    )
                }
            }

            if (current.noteSections.isNotEmpty()) {
                itemsIndexed(current.noteSections, key = { idx, sec -> "${idx}_${sec.heading}" }) { idx, sec ->
                    val secMedia = (mediaForSection(allMedia, sec.heading, idx) +
                        mediaForPlacement(allMedia, "section", idx)).distinctBy { it.url + it.placement }
                    StudyAccentSectionCard(
                        title = sec.heading,
                        accentColor = MaterialTheme.colorScheme.primary,
                        narrative = sec.content,
                        points = sec.points,
                        media = secMedia,
                        fontSize = bodyFontSize,
                        lineHeight = bodyLineHeight,
                        onOpenLightbox = openLightbox,
                        onImageClick = { img -> openLightbox(listOf(img), 0) }
                    )
                }
            } else if (current.notesText.isNotBlank() || notesMedia.isNotEmpty()) {
                item {
                    StudyAccentSectionCard(
                        title = if (current.notesText.isNotBlank()) "Structured Notes" else "Notes Visuals",
                        accentColor = MaterialTheme.colorScheme.primary,
                        narrative = current.notesText,
                        media = notesMedia,
                        fontSize = bodyFontSize,
                        lineHeight = bodyLineHeight,
                        onOpenLightbox = openLightbox,
                        onImageClick = { img -> openLightbox(listOf(img), 0) }
                    )
                }
            }

            val legacySections = listOf(
                "Definitions" to current.definitions,
                "Important Points" to current.importantPoints,
                "Classification" to current.classification,
                "Drug Examples" to current.drugExamples,
                "Clinical Correlations" to current.clinicalCorrelations,
                "Investigations" to current.investigations,
                "Management" to current.management
            ).filter { it.second.isNotEmpty() }

            itemsIndexed(legacySections, key = { _, pair -> "legacy_${pair.first}" }) { _, (heading, bullets) ->
                StudyAccentSectionCard(
                    title = heading,
                    accentColor = MaterialTheme.colorScheme.primary,
                    points = bullets,
                    fontSize = bodyFontSize,
                    lineHeight = bodyLineHeight,
                    onImageClick = { img -> openLightbox(listOf(img), 0) }
                )
            }

            if (current.pathogenesis.isNotBlank()) {
                item {
                    StudyAccentSectionCard(
                        title = "Pathogenesis",
                        accentColor = MaterialTheme.colorScheme.primary,
                        narrative = current.pathogenesis,
                        fontSize = bodyFontSize,
                        lineHeight = bodyLineHeight,
                        onImageClick = { img -> openLightbox(listOf(img), 0) }
                    )
                }
            }
            if (current.diagnosis.isNotBlank()) {
                item {
                    StudyAccentSectionCard(
                        title = "Diagnosis",
                        accentColor = MaterialTheme.colorScheme.primary,
                        narrative = current.diagnosis,
                        fontSize = bodyFontSize,
                        lineHeight = bodyLineHeight,
                        onImageClick = { img -> openLightbox(listOf(img), 0) }
                    )
                }
            }

            if (current.clinicalPearls.isNotEmpty() || pearlMedia.isNotEmpty()) {
                item {
                    StudyAccentSectionCard(
                        title = if (current.clinicalPearls.isNotEmpty()) "Clinical Pearls" else "Clinical Pearl Visuals",
                        accentColor = CeeColors.StudyPearlAccent,
                        points = current.clinicalPearls,
                        media = pearlMedia,
                        fontSize = bodyFontSize,
                        lineHeight = bodyLineHeight,
                        onOpenLightbox = openLightbox,
                        onImageClick = { img -> openLightbox(listOf(img), 0) }
                    )
                }
            }

            if (current.mnemonics.isNotEmpty() || mnemonicMedia.isNotEmpty()) {
                item {
                    StudyAccentSectionCard(
                        title = if (current.mnemonics.isNotEmpty()) "Mnemonics" else "Mnemonic Visuals",
                        accentColor = CeeColors.StudyMnemonicAccent,
                        points = current.mnemonics,
                        media = mnemonicMedia,
                        fontSize = bodyFontSize,
                        lineHeight = bodyLineHeight,
                        onOpenLightbox = openLightbox,
                        onImageClick = { img -> openLightbox(listOf(img), 0) }
                    )
                }
            }

            if (current.flashcards.isNotEmpty() || flashMediaAll.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Style, contentDescription = null, tint = CeeColors.StudyMnemonicAccent)
                            Text(
                                text = "Flashcards (${current.flashcards.size}) • Tap to flip",
                                style = MaterialTheme.typography.titleMedium,
                                color = CeeColors.StudyMnemonicAccent
                            )
                        }
                        current.flashcards.forEachIndexed { idx, fc ->
                            var flipped by remember(current.id, idx) { mutableStateOf(false) }
                            val perCardMedia = mediaForPlacement(allMedia, "flashcard", idx)
                            CeeCard(
                                onClick = { flipped = !flipped },
                                modifier = Modifier.fillMaxWidth(),
                                containerColor = if (flipped) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = if (flipped) "Answer" else "Question #${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CeeColors.StudyMnemonicAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                    RichLinkedTextBlock(
                                        text = if (flipped) fc.back else fc.front,
                                        fontSize = bodyFontSize,
                                        lineHeight = bodyLineHeight,
                                        onImageClick = { img -> openLightbox(listOf(img), 0) }
                                    )
                                    if (flipped && fc.hint.isNotBlank()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Lightbulb,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = CeeColors.StudyPearlAccent
                                            )
                                            Text(
                                                text = "Hint: ${fc.hint}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (flipped && perCardMedia.isNotEmpty()) {
                                        MediaGalleryBlock(
                                            title = null,
                                            items = perCardMedia,
                                            onOpenLightbox = openLightbox
                                        )
                                    }
                                }
                            }
                        }
                        if (flashMediaAll.isNotEmpty()) {
                            MediaGalleryBlock(
                                title = "Flashcard Visuals",
                                items = flashMediaAll,
                                onOpenLightbox = openLightbox
                            )
                        }
                    }
                }
            }

            if (current.selfTest.isNotEmpty() || selfMediaAll.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Quiz, contentDescription = null, tint = CeeColors.StudySelfTestAccent)
                            Text(
                                text = "Self-Test (${current.selfTest.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = CeeColors.StudySelfTestAccent
                            )
                        }
                        current.selfTest.forEachIndexed { idx, q ->
                            var expanded by remember(current.id, idx) { mutableStateOf(false) }
                            val perQMedia = mediaForPlacement(allMedia, "selftest", idx)
                            CeeCard(
                                onClick = { expanded = !expanded },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Q${idx + 1}. ${q.question}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = "Reveal answer"
                                        )
                                    }
                                    AnimatedVisibility(visible = expanded) {
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (q.answer.isNotBlank()) {
                                                RichLinkedTextBlock(
                                                    text = "Answer: ${q.answer}",
                                                    fontSize = bodyFontSize,
                                                    lineHeight = bodyLineHeight,
                                                    onImageClick = { img -> openLightbox(listOf(img), 0) }
                                                )
                                            }
                                            if (q.explanation.isNotBlank()) {
                                                RichLinkedTextBlock(
                                                    text = "Explanation: ${q.explanation}",
                                                    fontSize = bodyFontSize,
                                                    lineHeight = bodyLineHeight,
                                                    onImageClick = { img -> openLightbox(listOf(img), 0) }
                                                )
                                            }
                                            if (perQMedia.isNotEmpty()) {
                                                MediaGalleryBlock(
                                                    title = null,
                                                    items = perQMedia,
                                                    onOpenLightbox = openLightbox
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (selfMediaAll.isNotEmpty()) {
                            MediaGalleryBlock(
                                title = "Self-Test Visuals",
                                items = selfMediaAll,
                                onOpenLightbox = openLightbox
                            )
                        }
                    }
                }
            }

            if (current.references.isNotEmpty()) {
                item {
                    CeeCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("References", style = MaterialTheme.typography.titleSmall)
                            current.references.forEach { ref ->
                                Text(
                                    text = "• $ref",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (note.isNotBlank()) {
                item {
                    CeeCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Your Personal Note", style = MaterialTheme.typography.titleSmall)
                            Text(note, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showNoteDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Edit Note")
                        }
                        Button(
                            onClick = { viewModel.toggleCompleted(current) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("reader_mark_reviewed_btn")
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (isCompleted) "Reviewed" else "Mark Reviewed")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.openAdjacentCard(-1, bookmarkModule) },
                            enabled = hasPrev,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Previous Topic")
                        }
                        OutlinedButton(
                            onClick = { viewModel.openAdjacentCard(1, bookmarkModule) },
                            enabled = hasNext,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Next Topic")
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }

    if (showFontDialog) {
        AlertDialog(
            onDismissRequest = { showFontDialog = false },
            title = { Text("Reading Text Size") },
            text = {
                Column {
                    Text("Scale: ${(fontScale * 100).toInt()}%")
                    Slider(
                        value = fontScale,
                        onValueChange = onFontScaleChange,
                        valueRange = 0.85f..1.45f
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showFontDialog = false }) { Text("Done") }
            }
        )
    }

    if (showNoteDialog) {
        var draft by remember(current.id) { mutableStateOf(note) }
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text("Study Note") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveNote(current, draft)
                    showNoteDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showNoteDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (galleryImages.isNotEmpty()) {
        SwipeableImageGalleryDialog(
            images = galleryImages,
            initialIndex = galleryInitialIndex,
            onDismiss = { galleryImages = emptyList() }
        )
    }
}

@Composable
private fun StudyAccentSectionCard(
    title: String,
    accentColor: Color,
    narrative: String = "",
    points: List<String> = emptyList(),
    media: List<StudyImage> = emptyList(),
    fontSize: TextUnit,
    lineHeight: TextUnit,
    onOpenLightbox: (List<StudyImage>, Int) -> Unit = { _, _ -> },
    onImageClick: (StudyImage) -> Unit
) {
    CeeCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = accentColor.copy(alpha = 0.35f)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
            if (narrative.isNotBlank()) {
                RichLinkedTextBlock(
                    text = narrative,
                    fontSize = fontSize,
                    lineHeight = lineHeight,
                    onImageClick = onImageClick
                )
            }
            points.forEach { line ->
                RichLinkedTextBlock(
                    text = "• $line",
                    fontSize = fontSize,
                    lineHeight = lineHeight,
                    onImageClick = onImageClick
                )
            }
            if (media.isNotEmpty()) {
                MediaGalleryBlock(
                    title = null,
                    items = media,
                    onOpenLightbox = onOpenLightbox
                )
            }
        }
    }
}

@Composable
private fun RichLinkedTextBlock(
    text: String,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    onImageClick: (StudyImage) -> Unit
) {
    val extracted = remember(text) { StudyUrlUtils.extractLinkedImagesFromText(text) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (extracted.displayText.isNotBlank()) {
            Text(
                text = extracted.displayText,
                fontSize = fontSize,
                lineHeight = lineHeight
            )
        }
        extracted.linkedImages.forEach { linked ->
            val studyImg = StudyImage(url = linked.url, caption = linked.caption)
            CeeCard(
                onClick = { onImageClick(studyImg) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    MedicalAsyncImage(
                        url = studyImg.url,
                        contentDescription = studyImg.caption,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f),
                        contentScale = ContentScale.Crop
                    )
                    Text(
                        text = studyImg.caption,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaGalleryBlock(
    title: String?,
    items: List<StudyImage>,
    onOpenLightbox: (List<StudyImage>, Int) -> Unit
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!title.isNullOrBlank()) {
            Text(title, style = MaterialTheme.typography.titleSmall)
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(items) { _, media ->
                if (media.type == "video" || StudyUrlUtils.isYouTubeUrl(media.url)) {
                    val ytId = StudyUrlUtils.extractYouTubeId(media.url)
                    val thumbUrl = if (!ytId.isNullOrBlank()) "https://img.youtube.com/vi/$ytId/hqdefault.jpg" else media.url
                    CeeCard(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(media.url)))
                            }
                        },
                        modifier = Modifier.width(260.dp)
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f),
                                contentAlignment = Alignment.Center
                            ) {
                                MedicalAsyncImage(
                                    url = thumbUrl,
                                    contentDescription = media.caption.ifBlank { "Study video" },
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                Icon(
                                    Icons.Rounded.PlayCircle,
                                    contentDescription = "Open video",
                                    tint = Color.White,
                                    modifier = Modifier.size(48.dp)
                                )
                            }
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (media.caption.isNotBlank()) {
                                    Text(media.caption, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 2)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Open Video", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                } else {
                    CeeCard(
                        onClick = {
                            val visualList = items.filter { it.type != "video" && !StudyUrlUtils.isYouTubeUrl(it.url) }
                            val idx = visualList.indexOfFirst { it.url == media.url }.coerceAtLeast(0)
                            onOpenLightbox(visualList, idx)
                        },
                        modifier = Modifier.width(260.dp)
                    ) {
                        Column {
                            MedicalAsyncImage(
                                url = media.url,
                                fallbackUrl = media.fallbackUrl,
                                contentDescription = media.alt.ifBlank { media.caption.ifBlank { "Study diagram" } },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(4f / 3f),
                                contentScale = ContentScale.Crop
                            )
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (media.category.isNotBlank()) {
                                    Text(media.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                if (media.title.isNotBlank() && media.title != media.caption) {
                                    Text(media.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                }
                                if (media.caption.isNotBlank()) {
                                    Text(media.caption, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                }
                                if (media.attribution.isNotBlank()) {
                                    Text(
                                        text = "Source: ${media.attribution}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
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

private fun mediaForPlacement(allMedia: List<StudyImage>, placement: String, idx: Int?): List<StudyImage> {
    return allMedia.filter { m ->
        if (!m.placement.equals(placement, ignoreCase = true)) return@filter false
        if (idx == null) m.placementIndex == null else m.placementIndex == idx
    }
}

private fun mediaForSection(allMedia: List<StudyImage>, heading: String, idx: Int): List<StudyImage> {
    val target = heading.trim().lowercase()
    return allMedia.filter { m ->
        if (m.placement == "after-section") {
            m.afterSection.trim().lowercase() == target
        } else {
            m.placement == "section" &&
                (m.placementIndex == idx || (m.placementIndex == null && m.afterSection.trim().lowercase() == target))
        }
    }
}
