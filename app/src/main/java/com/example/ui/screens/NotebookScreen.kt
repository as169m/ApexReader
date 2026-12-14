package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.BookNoteEntity
import com.example.core.database.BookmarkEntity
import com.example.core.database.HighlightEntity
import com.example.core.database.ReadingJournalEntity
import com.example.core.database.VocabularyWordEntity
import com.example.core.model.HighlightColorOption
import com.example.ui.theme.ChampagneGold

@Composable
fun NotebookScreen(
    bookmarks: List<BookmarkEntity>,
    highlights: List<HighlightEntity>,
    notes: List<BookNoteEntity>,
    vocabulary: List<VocabularyWordEntity>,
    journals: List<ReadingJournalEntity>,
    onOpenBook: (Long) -> Unit,
    onDeleteBookmark: (BookmarkEntity) -> Unit,
    onDeleteHighlight: (HighlightEntity) -> Unit,
    onSaveNote: (BookNoteEntity) -> Unit,
    onDeleteNote: (BookNoteEntity) -> Unit,
    onSaveVocabulary: (VocabularyWordEntity) -> Unit,
    onDeleteVocabulary: (VocabularyWordEntity) -> Unit,
    onSpeakWord: (String) -> Unit,
    onExportMarkdown: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showAddVocabDialog by remember { mutableStateOf(false) }
    var showFlashcardsDialog by remember { mutableStateOf(false) }

    val tabs = listOf(
        "Bookmarks (${bookmarks.size})",
        "Highlights (${highlights.size})",
        "Notes (${notes.size})",
        "Vocabulary (${vocabulary.size})",
        "Journal (${journals.size})"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Reading Notebook", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "Your bookmarks, marginalia, lexicon & reflections",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onExportMarkdown,
                modifier = Modifier.testTag("notebook_export_button")
            ) {
                Icon(Icons.Filled.Download, contentDescription = "Export Notebook as Markdown", tint = MaterialTheme.colorScheme.primary)
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Filter notebook entries…") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        )

        Spacer(Modifier.height(10.dp))

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 16.dp,
            containerColor = MaterialTheme.colorScheme.background
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label) }
                )
            }
        }

        val q = searchQuery.trim()

        when (selectedTab) {
            0 -> {
                val filtered = bookmarks.filter {
                    q.isBlank() || it.title.contains(q, true) || it.bookTitle.contains(q, true) || it.excerpt.contains(q, true)
                }
                if (filtered.isEmpty()) {
                    NotebookEmptyState("No bookmarks yet", "Tap the upper-right page corner while reading to place a silk ribbon bookmark.")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { bm ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().clickable { onOpenBook(bm.bookId) }
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(bm.bookTitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                        Text(bm.title, style = MaterialTheme.typography.titleSmall)
                                        if (bm.excerpt.isNotBlank()) {
                                            Text(bm.excerpt, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    IconButton(onClick = { onDeleteBookmark(bm) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete bookmark")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                val filtered = highlights.filter {
                    q.isBlank() || it.selectedText.contains(q, true) || it.bookTitle.contains(q, true) || it.note.contains(q, true)
                }
                if (filtered.isEmpty()) {
                    NotebookEmptyState("No highlights yet", "Long-press any paragraph in an EPUB or text book to highlight passages in 6 colors.")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { hl ->
                            val swatch = Color(HighlightColorOption.fromId(hl.colorId).colorLong)
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().clickable { onOpenBook(hl.bookId) }
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                                    Box(Modifier.padding(top = 4.dp).width(4.dp).height(44.dp).clip(CircleShape).background(swatch))
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("${hl.bookTitle} · ${hl.chapterTitle}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        Text("“${hl.selectedText}”", style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
                                        if (hl.note.isNotBlank()) {
                                            Text("Note: ${hl.note}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    IconButton(onClick = { onDeleteHighlight(hl) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete highlight")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                val filtered = notes.filter {
                    q.isBlank() || it.title.contains(q, true) || it.content.contains(q, true) || it.bookTitle.contains(q, true)
                }
                if (filtered.isEmpty()) {
                    NotebookEmptyState("No study notes yet", "Open the Contents & Notes drawer inside any book to jot down reflections or study notes.")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { note ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().clickable { onOpenBook(note.bookId) }
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(note.bookTitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        Text(note.title, style = MaterialTheme.typography.titleSmall)
                                        Text(note.content, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { onDeleteNote(note) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete note")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { showFlashcardsDialog = true },
                            enabled = vocabulary.isNotEmpty(),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.School, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Study Flashcards")
                        }
                        OutlinedButton(
                            onClick = { showAddVocabDialog = true },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Word")
                        }
                    }

                    val filtered = vocabulary.filter {
                        q.isBlank() || it.word.contains(q, true) || it.meaning.contains(q, true)
                    }
                    if (filtered.isEmpty()) {
                        NotebookEmptyState("Your Lexicon is Empty", "Save unfamiliar words while reading to build your personal vocabulary flashcards.")
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }) { word ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { onSaveVocabulary(word.copy(learned = !word.learned)) }) {
                                            Icon(
                                                imageVector = if (word.learned) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                                contentDescription = "Mark learned",
                                                tint = if (word.learned) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(word.word, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text(word.meaning, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            if (word.bookTitle.isNotBlank()) {
                                                Text(word.bookTitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        IconButton(onClick = { onSpeakWord(word.word) }) {
                                            Icon(Icons.Filled.Headphones, contentDescription = "Pronounce word")
                                        }
                                        IconButton(onClick = { onDeleteVocabulary(word) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete word")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            4 -> {
                if (journals.isEmpty()) {
                    NotebookEmptyState("No Reading Journal Entries", "Open any book's Details page to record your rating, takeaways, and favorite quote.")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(journals, key = { it.bookId }) { entry ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().clickable { onOpenBook(entry.bookId) }
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        Text(entry.bookTitle, style = MaterialTheme.typography.titleMedium)
                                        if (entry.rating > 0f) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Filled.Star, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(16.dp))
                                                Text(" ${entry.rating.toInt()}/5", style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                    if (entry.review.isNotBlank()) Text(entry.review, style = MaterialTheme.typography.bodyMedium)
                                    if (entry.keyTakeaways.isNotBlank()) {
                                        Text("Takeaways: ${entry.keyTakeaways}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (entry.favoriteQuote.isNotBlank()) {
                                        Text("“${entry.favoriteQuote}”", style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Add Vocabulary Word Dialog
    if (showAddVocabDialog) {
        var word by remember { mutableStateOf("") }
        var meaning by remember { mutableStateOf("") }
        var example by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddVocabDialog = false },
            title = { Text("Add Vocabulary Word") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = word, onValueChange = { word = it }, label = { Text("Word") }, singleLine = true)
                    OutlinedTextField(value = meaning, onValueChange = { meaning = it }, label = { Text("Meaning") }, minLines = 2)
                    OutlinedTextField(value = example, onValueChange = { example = it }, label = { Text("Example sentence (optional)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (word.isNotBlank()) {
                        onSaveVocabulary(
                            VocabularyWordEntity(
                                word = word.trim(),
                                meaning = meaning.trim().ifBlank { "Personal vocabulary entry" },
                                exampleSentence = example.trim()
                            )
                        )
                    }
                    showAddVocabDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddVocabDialog = false }) { Text("Cancel") } }
        )
    }

    // Interactive Flashcard Review Dialog
    if (showFlashcardsDialog && vocabulary.isNotEmpty()) {
        var cardIdx by remember { mutableIntStateOf(0) }
        var revealed by remember { mutableStateOf(false) }
        val safeIdx = cardIdx.coerceIn(0, vocabulary.lastIndex)
        val current = vocabulary[safeIdx]

        AlertDialog(
            onDismissRequest = { showFlashcardsDialog = false },
            title = { Text("Flashcard ${safeIdx + 1} of ${vocabulary.size}") },
            text = {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                        .clickable { revealed = !revealed }
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(current.word, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                        if (revealed) {
                            Text(current.meaning, style = MaterialTheme.typography.bodyLarge)
                            if (current.exampleSentence.isNotBlank()) {
                                Text("“${current.exampleSentence}”", style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            Text("Tap card to reveal definition", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        onSaveVocabulary(current.copy(learned = true, reviewCount = current.reviewCount + 1))
                        revealed = false
                        cardIdx = (safeIdx + 1) % vocabulary.size
                    }) { Text("Learned") }
                    Button(onClick = {
                        revealed = false
                        cardIdx = (safeIdx + 1) % vocabulary.size
                    }) { Text("Next") }
                }
            },
            dismissButton = { TextButton(onClick = { showFlashcardsDialog = false }) { Text("Done") } }
        )
    }
}

@Composable
private fun NotebookEmptyState(title: String, subtitle: String) {
    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
