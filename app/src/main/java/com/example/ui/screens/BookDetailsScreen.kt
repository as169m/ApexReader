package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.database.BookCollectionEntity
import com.example.core.database.BookEntity
import com.example.core.database.ReadingJournalEntity
import com.example.core.model.CoverStyle
import com.example.ui.components.BookCoverView
import com.example.ui.components.formatDuration
import com.example.ui.components.formatFileSize
import com.example.ui.theme.ChampagneGold

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BookDetailsScreen(
    book: BookEntity?,
    collections: List<BookCollectionEntity>,
    assignedCollectionIds: Set<Long>,
    bookmarkCount: Int,
    highlightCount: Int,
    noteCount: Int,
    journal: ReadingJournalEntity?,
    onBack: () -> Unit,
    onReadBook: (Long) -> Unit,
    onToggleFavorite: (BookEntity) -> Unit,
    onToggleArchive: (BookEntity) -> Unit,
    onTogglePrivate: (BookEntity) -> Unit,
    onUpdateMetadata: (BookEntity) -> Unit,
    onSetCustomCover: (BookEntity, Uri) -> Unit,
    onToggleCollection: (Long, Boolean) -> Unit,
    onSaveJournal: (ReadingJournalEntity) -> Unit,
    onDeleteBook: (BookEntity, Boolean) -> Unit
) {
    if (book == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Book not found")
        }
        return
    }

    var showEditMetadata by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var deleteLocalCopy by remember { mutableStateOf(false) }

    var journalRating by remember(journal, book.rating) { mutableFloatStateOf(journal?.rating ?: book.rating) }
    var journalReview by remember(journal) { mutableStateOf(journal?.review.orEmpty()) }
    var journalTakeaways by remember(journal) { mutableStateOf(journal?.keyTakeaways.orEmpty()) }
    var journalQuote by remember(journal) { mutableStateOf(journal?.favoriteQuote.orEmpty()) }

    // Zero-permission Android Photo Picker for custom cover image
    val coverPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onSetCustomCover(book, uri)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Book Details", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("book_details_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { onToggleFavorite(book) }) {
                        Icon(
                            imageVector = if (book.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = "Favorite",
                            tint = if (book.isFavorite) ChampagneGold else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = { showEditMetadata = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit Metadata")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header Cover + Metadata
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    BookCoverView(book = book, modifier = Modifier.width(124.dp))
                    Spacer(Modifier.width(18.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(book.title, style = MaterialTheme.typography.headlineMedium)
                        if (book.subtitle.isNotBlank()) {
                            Text(book.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            book.author.ifBlank { "Author Unknown" },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "${book.format} · ${formatFileSize(book.fileSizeBytes)}" +
                                (if (book.pageCount > 0) " · ${book.pageCount} pages" else if (book.chapterCount > 0) " · ${book.chapterCount} chapters" else ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { book.progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp))
                        )
                        Text(
                            "${(book.progress * 100).toInt()}% completed · ${formatDuration(book.totalReadingSeconds)} read",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Primary CTA + Quick Action Buttons
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onReadBook(book.id) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("book_details_read_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (book.progress > 0.01f) "Continue Reading" else "Read Book")
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                coverPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Cover")
                        }
                        OutlinedButton(
                            onClick = { onTogglePrivate(book) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                if (book.isPrivate) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (book.isPrivate) "Private" else "Public")
                        }
                        OutlinedButton(
                            onClick = { onToggleArchive(book) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (book.isArchived) "Restore" else "Archive")
                        }
                    }
                }
            }

            // Annotation Stats Strip
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    DetailMetricCard("Bookmarks", "$bookmarkCount", Modifier.weight(1f))
                    DetailMetricCard("Highlights", "$highlightCount", Modifier.weight(1f))
                    DetailMetricCard("Notes", "$noteCount", Modifier.weight(1f))
                }
            }

            // Description
            if (book.description.isNotBlank()) {
                item {
                    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("About This Book", style = MaterialTheme.typography.titleMedium)
                            Text(book.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // Generated Cover Style Picker
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Cover Style", style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CoverStyle.entries) { st ->
                            FilterChip(
                                selected = book.coverStyleId == st.id,
                                onClick = { onUpdateMetadata(book.copy(coverStyleId = st.id, coverPath = "")) },
                                label = { Text(st.displayName) }
                            )
                        }
                    }
                }
            }

            // Collections Assignment
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Collections", style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        collections.forEach { col ->
                            val selected = col.id in assignedCollectionIds
                            FilterChip(
                                selected = selected,
                                onClick = { onToggleCollection(col.id, !selected) },
                                label = { Text(col.name) }
                            )
                        }
                    }
                }
            }

            // Reading Journal & Personal Review
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Reading Journal", style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Rating:", style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.width(8.dp))
                            (1..5).forEach { star ->
                                IconButton(
                                    onClick = { journalRating = star.toFloat() },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = if (star <= journalRating) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                        contentDescription = "Rate $star stars",
                                        tint = ChampagneGold
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = journalReview,
                            onValueChange = { journalReview = it },
                            label = { Text("Personal Review & Reflections") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = journalTakeaways,
                            onValueChange = { journalTakeaways = it },
                            label = { Text("Key Takeaways") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = journalQuote,
                            onValueChange = { journalQuote = it },
                            label = { Text("Favorite Quotation") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                onSaveJournal(
                                    ReadingJournalEntity(
                                        bookId = book.id,
                                        bookTitle = book.title,
                                        rating = journalRating,
                                        review = journalReview.trim(),
                                        keyTakeaways = journalTakeaways.trim(),
                                        favoriteQuote = journalQuote.trim()
                                    )
                                )
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Save Journal Entry")
                        }
                    }
                }
            }

            // Remove from library
            item {
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Remove From Library")
                }
            }
        }
    }

    // Metadata Editor Dialog
    if (showEditMetadata) {
        var editTitle by remember(book) { mutableStateOf(book.title) }
        var editAuthor by remember(book) { mutableStateOf(book.author) }
        var editPublisher by remember(book) { mutableStateOf(book.publisher) }
        var editDescription by remember(book) { mutableStateOf(book.description) }
        var editSubjects by remember(book) { mutableStateOf(book.subjects) }

        AlertDialog(
            onDismissRequest = { showEditMetadata = false },
            title = { Text("Edit Book Metadata") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = editTitle, onValueChange = { editTitle = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = editAuthor, onValueChange = { editAuthor = it }, label = { Text("Author") }, singleLine = true)
                    OutlinedTextField(value = editPublisher, onValueChange = { editPublisher = it }, label = { Text("Publisher") }, singleLine = true)
                    OutlinedTextField(value = editSubjects, onValueChange = { editSubjects = it }, label = { Text("Subjects / Tags") }, singleLine = true)
                    OutlinedTextField(value = editDescription, onValueChange = { editDescription = it }, label = { Text("Description") }, maxLines = 4)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateMetadata(
                        book.copy(
                            title = editTitle.trim().ifBlank { book.title },
                            author = editAuthor.trim(),
                            publisher = editPublisher.trim(),
                            subjects = editSubjects.trim(),
                            description = editDescription.trim()
                        )
                    )
                    showEditMetadata = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditMetadata = false }) { Text("Cancel") }
            }
        )
    }

    // Separate confirmation for deleting local file copy
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Remove \"${book.title}\"?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("This removes the book entry from your Apex Reader library.")
                    if (book.isLocalCopy) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { deleteLocalCopy = !deleteLocalCopy }
                        ) {
                            Checkbox(checked = deleteLocalCopy, onCheckedChange = { deleteLocalCopy = it })
                            Spacer(Modifier.width(6.dp))
                            Text("Also permanently delete the app's imported file copy")
                        }
                    } else {
                        Text(
                            "This book is stored as an external reference. Your original file on device storage will remain untouched.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteBook(book, deleteLocalCopy)
                        onBack()
                    }
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DetailMetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
