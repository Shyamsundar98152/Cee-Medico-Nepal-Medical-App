package com.example.feature.cards

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.design.CeeCard
import com.example.core.design.CeeColors
import com.example.core.design.CeeEmptyState
import com.example.core.design.MedicalAsyncImage
import com.example.core.design.StatusPill
import com.example.core.design.ZoomableImageDialog
import com.example.domain.model.StudyImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyCardReaderScreen(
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
    var zoomImage by remember { mutableStateOf<StudyImage?>(null) }

    val current = card
    if (current == null) {
        CeeEmptyState(
            title = "No Study Card Selected",
            message = "Choose a topic from Study Cards.",
            actionLabel = "Back",
            onAction = onBack
        )
        return
    }

    val bodyFontSize = (15f * fontScale).sp
    val bodyLineHeight = (23f * fontScale).sp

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
                    IconButton(onClick = onBack) {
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
                    IconButton(onClick = { viewModel.toggleBookmark(current) }) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "Bookmark card"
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
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(current.title, style = MaterialTheme.typography.headlineMedium)
                    if (current.subheading.isNotBlank()) {
                        Text(
                            current.subheading,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (current.images.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Clinical Images & Diagrams (Tap to zoom)", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(current.images) { img ->
                                CeeCard(
                                    onClick = { zoomImage = img },
                                    modifier = Modifier.width(260.dp)
                                ) {
                                    Column {
                                        MedicalAsyncImage(
                                            url = img.url,
                                            contentDescription = img.caption.ifBlank { current.title },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(4f / 3f),
                                            contentScale = ContentScale.Crop
                                        )
                                        if (img.caption.isNotBlank() || img.category.isNotBlank()) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                if (img.category.isNotBlank()) {
                                                    Text(img.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                                }
                                                if (img.caption.isNotBlank()) {
                                                    Text(img.caption, style = MaterialTheme.typography.bodySmall, maxLines = 2)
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

            val sections = listOf(
                "Definitions" to current.definitions,
                "Important Points" to current.importantPoints,
                "Classification" to current.classification,
                "Drug Examples" to current.drugExamples,
                "Clinical Correlations" to current.clinicalCorrelations,
                "Investigations" to current.investigations,
                "Management" to current.management,
                "Exam Pearls" to current.examPearls,
                "Mnemonics" to current.mnemonics
            ).filter { it.second.isNotEmpty() }

            items(sections, key = { it.first }) { (heading, bullets) ->
                CeeCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(heading, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        bullets.forEach { line ->
                            Text(
                                text = "• $line",
                                fontSize = bodyFontSize,
                                lineHeight = bodyLineHeight
                            )
                        }
                    }
                }
            }

            if (current.pathogenesis.isNotBlank()) {
                item {
                    NarrativeSection("Pathogenesis", current.pathogenesis, bodyFontSize, bodyLineHeight)
                }
            }
            if (current.diagnosis.isNotBlank()) {
                item {
                    NarrativeSection("Diagnosis", current.diagnosis, bodyFontSize, bodyLineHeight)
                }
            }

            if (current.flashcards.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Flashcards (Tap to flip)", style = MaterialTheme.typography.titleMedium)
                        current.flashcards.forEach { fc ->
                            var flipped by remember(fc) { mutableStateOf(false) }
                            CeeCard(
                                onClick = { flipped = !flipped },
                                modifier = Modifier.fillMaxWidth(),
                                containerColor = if (flipped) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = if (flipped) "Answer" else "Question",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = if (flipped) fc.back else fc.front,
                                        fontSize = bodyFontSize,
                                        lineHeight = bodyLineHeight,
                                        fontWeight = if (flipped) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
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
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isCompleted) "Completed" else "Mark Complete")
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

    if (zoomImage != null) {
        ZoomableImageDialog(image = zoomImage!!, onDismiss = { zoomImage = null })
    }
}

@Composable
private fun NarrativeSection(
    title: String,
    body: String,
    fontSize: androidx.compose.ui.unit.TextUnit,
    lineHeight: androidx.compose.ui.unit.TextUnit
) {
    CeeCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Text(body, fontSize = fontSize, lineHeight = lineHeight)
        }
    }
}
