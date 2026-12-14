package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewHeadline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.BookCollectionEntity
import com.example.core.database.BookEntity
import com.example.core.database.CollectionBookCrossRef
import com.example.core.model.BookshelfStyle
import com.example.core.model.ImportMode
import com.example.core.model.LibraryFilter
import com.example.core.model.LibrarySort
import com.example.core.model.LibraryViewMode
import com.example.core.model.ReaderSettings
import com.example.ui.components.BookCoverView
import com.example.ui.components.formatFileSize

@Composable
fun LibraryScreen(
    allBooks: List<BookEntity>,
    collections: List<BookCollectionEntity>,
    crossRefs: List<CollectionBookCrossRef>,
    settings: ReaderSettings,
    privateUnlocked: Boolean,
    onOpenReader: (Long) -> Unit,
    onOpenDetails: (Long) -> Unit,
    onImportBook: (ImportMode) -> Unit,
    onScanFolder: (ImportMode) -> Unit,
    onAddGuideBook: () -> Unit,
    onCreateCollection: (String) -> Unit,
    onUpdateBookshelfStyle: (BookshelfStyle) -> Unit,
    onUpdateImportMode: (ImportMode) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var viewMode by remember { mutableStateOf(LibraryViewMode.BOOKSHELF) }
    var activeFilter by remember { mutableStateOf(LibraryFilter.ALL) }
    var activeSort by remember { mutableStateOf(LibrarySort.LAST_READ) }
    var selectedCollectionId by remember { mutableStateOf<Long?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showImportSheet by remember { mutableStateOf(false) }
    var showNewCollectionDialog by remember { mutableStateOf(false) }
    var showShelfStyleMenu by remember { mutableStateOf(false) }

    val bookshelfStyle = BookshelfStyle.fromId(settings.bookshelfStyleId)

    val filteredBooks = remember(allBooks, searchQuery, activeFilter, activeSort, selectedCollectionId, crossRefs, privateUnlocked) {
        val base = allBooks.filter { book ->
            val privacyOk = !book.isPrivate || privateUnlocked
            val archiveOk = if (activeFilter == LibraryFilter.ARCHIVED) book.isArchived else !book.isArchived
            privacyOk && archiveOk
        }

        val byCollection = if (selectedCollectionId != null) {
            val ids = crossRefs.filter { it.collectionId == selectedCollectionId }.map { it.bookId }.toSet()
            base.filter { it.id in ids }
        } else base

        val byFilter = when (activeFilter) {
            LibraryFilter.ALL, LibraryFilter.ARCHIVED -> byCollection
            LibraryFilter.CURRENTLY_READING -> byCollection.filter { it.progress in 0.01f..0.989f }
            LibraryFilter.UNREAD -> byCollection.filter { it.progress < 0.01f }
            LibraryFilter.COMPLETED -> byCollection.filter { it.progress >= 0.99f }
            LibraryFilter.FAVORITES -> byCollection.filter { it.isFavorite }
            LibraryFilter.PDF -> byCollection.filter { it.format == "PDF" }
            LibraryFilter.EPUB -> byCollection.filter { it.format == "EPUB" }
            LibraryFilter.TXT -> byCollection.filter { it.format == "TXT" || it.format == "MARKDOWN" }
        }

        val byQuery = if (searchQuery.isBlank()) byFilter else {
            val q = searchQuery.trim()
            byFilter.filter {
                it.title.contains(q, true) || it.author.contains(q, true) || it.subjects.contains(q, true)
            }
        }

        when (activeSort) {
            LibrarySort.LAST_READ -> byQuery.sortedWith(compareByDescending<BookEntity> { it.lastOpenedAt }.thenByDescending { it.dateAdded })
            LibrarySort.DATE_ADDED -> byQuery.sortedByDescending { it.dateAdded }
            LibrarySort.TITLE -> byQuery.sortedBy { it.title.lowercase() }
            LibrarySort.AUTHOR -> byQuery.sortedBy { it.author.ifBlank { "zzz" }.lowercase() }
            LibrarySort.PROGRESS -> byQuery.sortedByDescending { it.progress }
            LibrarySort.FILE_SIZE -> byQuery.sortedByDescending { it.fileSizeBytes }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showImportSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("library_import_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Import Books")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Library", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        "${filteredBooks.size} publication${if (filteredBooks.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (viewMode == LibraryViewMode.BOOKSHELF) {
                        Box {
                            TextButton(onClick = { showShelfStyleMenu = true }) {
                                Text(bookshelfStyle.displayName.substringBefore(" "), style = MaterialTheme.typography.labelMedium)
                            }
                            DropdownMenu(expanded = showShelfStyleMenu, onDismissRequest = { showShelfStyleMenu = false }) {
                                BookshelfStyle.entries.forEach { st ->
                                    DropdownMenuItem(
                                        text = { Text(st.displayName) },
                                        onClick = {
                                            onUpdateBookshelfStyle(st)
                                            showShelfStyleMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            val modes = LibraryViewMode.entries
                            viewMode = modes[(modes.indexOf(viewMode) + 1) % modes.size]
                        },
                        modifier = Modifier.testTag("library_view_mode_button")
                    ) {
                        Icon(
                            imageVector = when (viewMode) {
                                LibraryViewMode.BOOKSHELF -> Icons.Filled.LibraryBooks
                                LibraryViewMode.GRID -> Icons.Filled.GridView
                                LibraryViewMode.LIST -> Icons.Filled.ViewAgenda
                                LibraryViewMode.COMPACT -> Icons.Filled.ViewHeadline
                            },
                            contentDescription = "Switch library layout (${viewMode.displayName})"
                        )
                    }

                    Box {
                        IconButton(onClick = { showSortMenu = true }, modifier = Modifier.testTag("library_sort_button")) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort books")
                        }
                        DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            LibrarySort.entries.forEach { sort ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            sort.label,
                                            color = if (sort == activeSort) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = {
                                        activeSort = sort
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search title, author, or subject…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("library_search_input")
            )

            Spacer(Modifier.height(10.dp))

            // Format & Status Filter Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(LibraryFilter.entries) { filter ->
                    FilterChip(
                        selected = activeFilter == filter && selectedCollectionId == null,
                        onClick = {
                            activeFilter = filter
                            selectedCollectionId = null
                        },
                        label = { Text(filter.label) }
                    )
                }
            }

            // Collections Ribbon
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = false,
                        onClick = { showNewCollectionDialog = true },
                        label = { Text("+ Collection") }
                    )
                }
                items(collections, key = { it.id }) { col ->
                    FilterChip(
                        selected = selectedCollectionId == col.id,
                        onClick = {
                            selectedCollectionId = if (selectedCollectionId == col.id) null else col.id
                        },
                        label = { Text(col.name) }
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // Library Content Area
            if (filteredBooks.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.FormatListBulleted,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp)
                        )
                        Text("No books match this view", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Import your PDF, EPUB, or TXT books—or add the built-in Guide Book.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { showImportSheet = true }) { Text("Import") }
                            OutlinedButton(onClick = onAddGuideBook) { Text("Guide EPUB") }
                        }
                    }
                }
            } else {
                when (viewMode) {
                    LibraryViewMode.BOOKSHELF -> RealisticBookshelfView(
                        books = filteredBooks,
                        style = bookshelfStyle,
                        onBookClick = { onOpenReader(it.id) },
                        onBookDetails = { onOpenDetails(it.id) }
                    )

                    LibraryViewMode.GRID -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredBooks, key = { it.id }) { book ->
                            Column(modifier = Modifier.clickable { onOpenDetails(book.id) }) {
                                BookCoverView(book = book, modifier = Modifier.fillMaxWidth())
                                Spacer(Modifier.height(6.dp))
                                Text(book.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (book.author.isNotBlank()) {
                                    Text(book.author, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    LibraryViewMode.LIST -> LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredBooks, key = { it.id }) { book ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenDetails(book.id) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BookCoverView(book = book, modifier = Modifier.width(64.dp), showFormatBadge = false)
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(book.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        if (book.author.isNotBlank()) {
                                            Text(book.author, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            "${book.format} · ${formatFileSize(book.fileSizeBytes)} · ${(book.progress * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        LinearProgressIndicator(
                                            progress = { book.progress.coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(4.dp))
                                        )
                                    }
                                    TextButton(onClick = { onOpenReader(book.id) }) { Text("Read") }
                                }
                            }
                        }
                    }

                    LibraryViewMode.COMPACT -> LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredBooks, key = { it.id }) { book ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenReader(book.id) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(book.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${book.author.ifBlank { "Unknown Author" }} · ${book.format}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        "${(book.progress * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Book Import Manager Dialog
    if (showImportSheet) {
        AlertDialog(
            onDismissRequest = { showImportSheet = false },
            title = { Text("Import Books") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Choose how Apex Reader stores imported publications:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ImportMode.entries.forEach { mode ->
                        val active = settings.defaultImportMode == mode
                        Surface(
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { onUpdateImportMode(mode) }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(mode.displayName, style = MaterialTheme.typography.titleSmall)
                                Spacer(Modifier.height(2.dp))
                                Text(mode.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    Button(
                        onClick = {
                            showImportSheet = false
                            onImportBook(settings.defaultImportMode)
                        },
                        modifier = Modifier.fillMaxWidth().testTag("dialog_pick_files_button")
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Select PDF / EPUB / TXT Files")
                    }

                    OutlinedButton(
                        onClick = {
                            showImportSheet = false
                            onScanFolder(settings.defaultImportMode)
                        },
                        modifier = Modifier.fillMaxWidth().testTag("dialog_scan_folder_button")
                    ) {
                        Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Authorize & Scan Folder")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showImportSheet = false }) { Text("Close") }
            }
        )
    }

    // Create Collection Dialog
    if (showNewCollectionDialog) {
        var newName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewCollectionDialog = false },
            title = { Text("New Collection") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Collection Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newName.isNotBlank()) onCreateCollection(newName)
                        showNewCollectionDialog = false
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewCollectionDialog = false }) { Text("Cancel") }
            }
        )
    }
}

/**
 * Visually rich physical wooden/walnut/minimal bookshelf rendering books in horizontal rows
 * resting on shaded wooden planks with realistic shelf lip and drop shadow.
 */
@Composable
private fun RealisticBookshelfView(
    books: List<BookEntity>,
    style: BookshelfStyle,
    onBookClick: (BookEntity) -> Unit,
    onBookDetails: (BookEntity) -> Unit
) {
    val rows = remember(books) { books.chunked(3) }
    val backdropColor = Color(style.backdrop)
    val plankTop = Color(style.plankTop)
    val plankBottom = Color(style.plankBottom)
    val edgeColor = Color(style.edgeColor)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(backdropColor),
        contentPadding = PaddingValues(top = 12.dp, bottom = 84.dp)
    ) {
        items(rows) { shelfBooks ->
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    shelfBooks.forEach { book ->
                        Box(modifier = Modifier.weight(1f)) {
                            BookCoverView(
                                book = book,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { onBookDetails(book) }
                            )
                        }
                    }
                    repeat(3 - shelfBooks.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }

                // Wooden/Walnut Shelf Plank with wood grain & under-shelf cast shadow
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                ) {
                    val plankHeight = 14.dp.toPx()
                    // Shelf top bevel
                    drawRect(
                        brush = Brush.verticalGradient(listOf(plankTop, plankBottom)),
                        size = androidx.compose.ui.geometry.Size(size.width, plankHeight)
                    )
                    // Subtle wood grain horizontal lines
                    for (i in 1..3) {
                        val y = plankHeight * (i / 4f)
                        drawLine(
                            color = Color.White.copy(alpha = 0.05f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.5f
                        )
                    }
                    // Shelf front lip
                    drawRect(
                        color = edgeColor,
                        topLeft = Offset(0f, plankHeight),
                        size = androidx.compose.ui.geometry.Size(size.width, 4.dp.toPx())
                    )
                    // Soft cast shadow beneath plank
                    drawRect(
                        brush = Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent),
                            startY = plankHeight + 4.dp.toPx(),
                            endY = size.height
                        ),
                        topLeft = Offset(0f, plankHeight + 4.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(size.width, size.height - plankHeight - 4.dp.toPx())
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}
