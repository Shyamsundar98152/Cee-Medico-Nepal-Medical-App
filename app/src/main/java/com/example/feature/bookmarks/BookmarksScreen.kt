package com.example.feature.bookmarks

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
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.design.CeeCard
import com.example.core.design.CeeEmptyState
import com.example.core.design.StatusPill
import com.example.data.di.AppContainer
import com.example.domain.model.BookmarkRecord
import com.example.domain.model.ExamModule
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(
    uid: String,
    module: ExamModule,
    container: AppContainer,
    onBack: () -> Unit
) {
    val bookmarks by container.progressRepository.observeBookmarks(uid, module)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()

    var typeFilter by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }
    var editingBookmark by remember { mutableStateOf<BookmarkRecord?>(null) }

    val filtered = remember(bookmarks, typeFilter, search) {
        bookmarks.filter { b ->
            (typeFilter == null || b.targetType == typeFilter) &&
                (search.isBlank() ||
                    b.title.contains(search, ignoreCase = true) ||
                    b.subject.contains(search, ignoreCase = true) ||
                    b.personalNote.contains(search, ignoreCase = true))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Bookmarks & Personal Notes") },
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
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    placeholder = { Text("Search bookmarks or notes...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = typeFilter == null,
                        onClick = { typeFilter = null },
                        label = { Text("All (${bookmarks.size})") }
                    )
                    FilterChip(
                        selected = typeFilter == "mcq",
                        onClick = { typeFilter = "mcq" },
                        label = { Text("MCQs") }
                    )
                    FilterChip(
                        selected = typeFilter == "study_card",
                        onClick = { typeFilter = "study_card" },
                        label = { Text("Study Cards") }
                    )
                }
            }

            if (filtered.isEmpty()) {
                item {
                    CeeEmptyState(
                        title = "No Saved Bookmarks",
                        message = "Tap the bookmark icon on any MCQ or Study Card in ${module.shortName} to save it here with your notes.",
                        icon = Icons.Rounded.BookmarkBorder
                    )
                }
            } else {
                items(filtered, key = { it.id }) { bm ->
                    CeeCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    text = "${if (bm.targetType == "study_card") "Study Card" else "MCQ"} • ${bm.subject}",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Row {
                                    IconButton(onClick = { editingBookmark = bm }) {
                                        Icon(Icons.Rounded.EditNote, contentDescription = "Edit note")
                                    }
                                    IconButton(onClick = {
                                        scope.launch {
                                            container.progressRepository.removeBookmark(uid, module, bm.id)
                                        }
                                    }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove bookmark")
                                    }
                                }
                            }
                            Text(bm.title, style = MaterialTheme.typography.titleSmall)
                            if (bm.chapter.isNotBlank()) {
                                Text(bm.chapter, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (bm.personalNote.isNotBlank()) {
                                Text(
                                    text = "Note: ${bm.personalNote}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingBookmark?.let { target ->
        var draft by remember(target.id) { mutableStateOf(target.personalNote) }
        AlertDialog(
            onDismissRequest = { editingBookmark = null },
            title = { Text("Edit Personal Note") },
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
                    scope.launch {
                        container.progressRepository.updateBookmarkNote(uid, target.id, draft)
                        editingBookmark = null
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingBookmark = null }) { Text("Cancel") }
            }
        )
    }
}
