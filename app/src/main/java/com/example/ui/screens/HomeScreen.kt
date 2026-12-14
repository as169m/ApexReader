package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.database.BookCollectionEntity
import com.example.core.database.BookEntity
import com.example.core.database.ReadingGoalEntity
import com.example.engine.statistics.ReadingStatsSummary
import com.example.ui.components.BookCoverView
import com.example.ui.components.formatDuration

@Composable
fun HomeScreen(
    books: List<BookEntity>,
    collections: List<BookCollectionEntity>,
    goals: List<ReadingGoalEntity>,
    stats: ReadingStatsSummary,
    isImporting: Boolean,
    onOpenReader: (Long) -> Unit,
    onOpenBookDetails: (Long) -> Unit,
    onImportBook: () -> Unit,
    onImportFolder: () -> Unit,
    onAddGuideBook: () -> Unit,
    onNavigateLibrary: () -> Unit,
    onNavigateNotebook: () -> Unit,
    onNavigateStats: () -> Unit
) {
    val visibleBooks = books.filter { !it.isPrivate }
    val lastOpenedBook = visibleBooks.firstOrNull { it.lastOpenedAt > 0L } ?: visibleBooks.firstOrNull()
    val currentlyReading = visibleBooks.filter { it.progress in 0.01f..0.989f }
    val recentlyAdded = visibleBooks.sortedByDescending { it.dateAdded }.take(10)
    val favorites = visibleBooks.filter { it.isFavorite }
    val unread = visibleBooks.filter { it.progress < 0.01f }

    val dailyGoal = goals.firstOrNull { it.type == "DAILY_MINUTES" }?.targetValue ?: 20
    val dailyFraction = (stats.todayMinutes.toFloat() / dailyGoal.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Editorial Masthead
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "APEX READER",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Your Reading Room",
                        style = MaterialTheme.typography.headlineLarge
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onImportBook)
                        .testTag("home_import_icon_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isImporting) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Add, contentDescription = "Import Book", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        // Daily Reading Progress & Streak Ribbon
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                    .clickable(onClick = onNavigateStats)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(48.dp)) {
                            CircularProgressIndicator(
                                progress = { dailyFraction },
                                modifier = Modifier.fillMaxSize(),
                                strokeWidth = 4.dp,
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            Text(
                                "${(dailyFraction * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text("Today's Reading", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${stats.todayMinutes} / $dailyGoal min goal",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.LocalFireDepartment,
                                contentDescription = "Streak",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "${stats.currentStreakDays}d streak",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Continue Reading Hero OR Empty Sanctuary State
        item {
            if (lastOpenedBook != null) {
                ContinueReadingHeroCard(
                    book = lastOpenedBook,
                    onContinue = { onOpenReader(lastOpenedBook.id) },
                    onDetails = { onOpenBookDetails(lastOpenedBook.id) }
                )
            } else {
                EmptyLibraryHeroCard(
                    onImportBook = onImportBook,
                    onImportFolder = onImportFolder,
                    onAddGuideBook = onAddGuideBook
                )
            }
        }

        // Quick Actions Strip
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    QuickActionPill("Import Book", Icons.Filled.UploadFile, onImportBook, "quick_import_book")
                }
                item {
                    QuickActionPill("Scan Folder", Icons.Filled.CreateNewFolder, onImportFolder, "quick_scan_folder")
                }
                item {
                    QuickActionPill("Bookshelf", Icons.AutoMirrored.Filled.MenuBook, onNavigateLibrary, "quick_library")
                }
                item {
                    QuickActionPill("Notebook", Icons.Filled.Bookmarks, onNavigateNotebook, "quick_notebook")
                }
                item {
                    QuickActionPill("Statistics", Icons.Filled.QueryStats, onNavigateStats, "quick_stats")
                }
                if (visibleBooks.none { it.title == "The Craft of Deep Reading" }) {
                    item {
                        QuickActionPill("Guide EPUB", Icons.Filled.AutoStories, onAddGuideBook, "quick_guide_book")
                    }
                }
            }
        }

        // Currently Reading Shelf
        if (currentlyReading.isNotEmpty()) {
            item {
                HomeBookShelfSection(
                    title = "Currently Reading",
                    books = currentlyReading,
                    onSeeAll = onNavigateLibrary,
                    onBookClick = { onOpenReader(it.id) }
                )
            }
        }

        // Recently Added Shelf
        if (recentlyAdded.isNotEmpty()) {
            item {
                HomeBookShelfSection(
                    title = "Recently Added",
                    books = recentlyAdded,
                    onSeeAll = onNavigateLibrary,
                    onBookClick = { onOpenBookDetails(it.id) }
                )
            }
        }

        // Favorites Shelf
        if (favorites.isNotEmpty()) {
            item {
                HomeBookShelfSection(
                    title = "Favorites",
                    books = favorites,
                    onSeeAll = onNavigateLibrary,
                    onBookClick = { onOpenBookDetails(it.id) }
                )
            }
        }

        // Unread Shelf
        if (unread.isNotEmpty() && unread.size != recentlyAdded.size) {
            item {
                HomeBookShelfSection(
                    title = "Ready to Discover",
                    books = unread,
                    onSeeAll = onNavigateLibrary,
                    onBookClick = { onOpenBookDetails(it.id) }
                )
            }
        }

        // Personal Collections Overview
        if (collections.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Collections", style = MaterialTheme.typography.titleLarge)
                        TextButton(onClick = onNavigateLibrary) { Text("Browse") }
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(collections) { col ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                    .clickable(onClick = onNavigateLibrary)
                            ) {
                                Text(
                                    text = col.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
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
private fun ContinueReadingHeroCard(
    book: BookEntity,
    onContinue: () -> Unit,
    onDetails: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), RoundedCornerShape(22.dp))
            .clickable(onClick = onContinue)
            .testTag("continue_reading_card")
    ) {
        Box(
            modifier = Modifier.background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        MaterialTheme.colorScheme.surface
                    )
                )
            )
        ) {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BookCoverView(
                    book = book,
                    modifier = Modifier.width(104.dp),
                    showProgressStrip = false,
                    onClick = onDetails
                )
                Spacer(Modifier.width(18.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (book.progress > 0.01f) "CONTINUE READING" else "UP NEXT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (book.author.isNotBlank()) {
                        Text(
                            text = book.author,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { book.progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${(book.progress * 100).toInt()}% read",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (book.totalReadingSeconds > 0) {
                            Text(
                                text = formatDuration(book.totalReadingSeconds),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onContinue,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("continue_reading_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (book.progress > 0.01f) "Resume" else "Start Reading")
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryHeroCard(
    onImportBook: () -> Unit,
    onImportFolder: () -> Unit,
    onAddGuideBook: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_empty_shelf_1797286863871),
                    contentDescription = "Empty wooden bookshelf",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, MaterialTheme.colorScheme.surface)
                            )
                        )
                )
            }
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Your Library Awaits", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Import DRM-free PDF, EPUB, TXT, or Markdown books from your device, or load the built-in EPUB 3 Guide Book to explore page curl and typography right away.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onImportBook,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("empty_import_book_button")
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import Book")
                    }
                    OutlinedButton(
                        onClick = onAddGuideBook,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("empty_add_guide_button")
                    ) {
                        Icon(Icons.Filled.AutoStories, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Guide EPUB")
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun HomeBookShelfSection(
    title: String,
    books: List<BookEntity>,
    onSeeAll: () -> Unit,
    onBookClick: (BookEntity) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = onSeeAll) { Text("All (${books.size})") }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(books, key = { it.id }) { book ->
                Column(
                    modifier = Modifier
                        .width(108.dp)
                        .clickable { onBookClick(book) }
                ) {
                    BookCoverView(book = book, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(7.dp))
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (book.author.isNotBlank()) {
                        Text(
                            text = book.author,
                            style = MaterialTheme.typography.labelSmall,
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
