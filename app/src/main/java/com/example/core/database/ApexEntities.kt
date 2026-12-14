package com.example.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "books",
    indices = [
        Index(value = ["sha256Hash"]),
        Index(value = ["lastOpenedAt"]),
        Index(value = ["dateAdded"])
    ]
)
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val subtitle: String = "",
    val author: String = "",
    val publisher: String = "",
    val publishedDate: String = "",
    val language: String = "",
    val isbn: String = "",
    val description: String = "",
    val subjects: String = "",
    val format: String, // PDF, EPUB, TXT, MARKDOWN
    val filePath: String, // Local file path when copied, or SAF content URI string when referenced
    val originalUri: String = "",
    val isLocalCopy: Boolean = true,
    val fileSizeBytes: Long = 0L,
    val sha256Hash: String = "",
    val pageCount: Int = 0,
    val chapterCount: Int = 0,
    val coverPath: String = "",
    val coverStyleId: String = "classic",
    val isFavorite: Boolean = false,
    val isArchived: Boolean = false,
    val isPrivate: Boolean = false,
    val rating: Float = 0f,
    val progress: Float = 0f, // 0f..1f cached for fast sorting/filtering
    val totalReadingSeconds: Long = 0L,
    val dateAdded: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long = 0L,
    val completedAt: Long = 0L
)

@Entity(
    tableName = "reading_positions",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ReadingPositionEntity(
    @PrimaryKey val bookId: Long,
    val format: String,
    val resourceHref: String = "",
    val chapterIndex: Int = 0,
    val pageIndex: Int = 0,
    val charOffset: Int = 0,
    val publicationProgression: Float = 0f,
    val resourceProgression: Float = 0f,
    val textAnchor: String = "",
    val epubCfi: String = "",
    val zoom: Float = 1f,
    val scrollOffset: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "collections")
data class BookCollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val iconName: String = "folder",
    val sortOrder: Int = 0,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "collection_books",
    primaryKeys = ["collectionId", "bookId"],
    foreignKeys = [
        ForeignKey(
            entity = BookCollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collectionId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["bookId"])]
)
data class CollectionBookCrossRef(
    val collectionId: Long,
    val bookId: Long,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["bookId"])]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bookId: Long,
    val bookTitle: String,
    val chapterIndex: Int = 0,
    val pageIndex: Int = 0,
    val charOffset: Int = 0,
    val progression: Float = 0f,
    val title: String,
    val excerpt: String = "",
    val note: String = "",
    val colorId: String = "yellow",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "highlights",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["bookId"])]
)
data class HighlightEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bookId: Long,
    val bookTitle: String,
    val chapterIndex: Int = 0,
    val chapterTitle: String = "",
    val pageIndex: Int = 0,
    val startCharOffset: Int = 0,
    val endCharOffset: Int = 0,
    val progression: Float = 0f,
    val selectedText: String,
    val note: String = "",
    val colorId: String = "yellow",
    val styleId: String = "background",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "book_notes",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["bookId"])]
)
data class BookNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bookId: Long,
    val bookTitle: String,
    val chapterIndex: Int = 0,
    val pageIndex: Int = 0,
    val title: String,
    val content: String,
    val tags: String = "",
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "vocabulary_words",
    indices = [Index(value = ["word"])]
)
data class VocabularyWordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val word: String,
    val meaning: String,
    val exampleSentence: String = "",
    val bookId: Long = 0L,
    val bookTitle: String = "",
    val sourceLocation: String = "",
    val learned: Boolean = false,
    val reviewCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "reading_sessions",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["bookId"]), Index(value = ["startedAt"])]
)
data class ReadingSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bookId: Long,
    val startedAt: Long,
    val endedAt: Long,
    val activeDurationSeconds: Long,
    val pagesAdvanced: Int = 0,
    val startProgression: Float = 0f,
    val endProgression: Float = 0f
)

@Entity(tableName = "reading_goals")
data class ReadingGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: String, // DAILY_MINUTES, WEEKLY_MINUTES, MONTHLY_BOOKS, ANNUAL_BOOKS
    val title: String,
    val targetValue: Int,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "reading_journal",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ReadingJournalEntity(
    @PrimaryKey val bookId: Long,
    val bookTitle: String,
    val rating: Float = 0f,
    val review: String = "",
    val keyTakeaways: String = "",
    val favoriteQuote: String = "",
    val actionItems: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "authorized_folders")
data class AuthorizedFolderEntity(
    @PrimaryKey val treeUri: String,
    val displayName: String,
    val lastScannedAt: Long = 0L,
    val bookCount: Int = 0
)
