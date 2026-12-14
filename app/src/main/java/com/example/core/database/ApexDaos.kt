package com.example.core.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books WHERE isArchived = 0 ORDER BY lastOpenedAt DESC, dateAdded DESC")
    fun observeActiveBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books ORDER BY dateAdded DESC")
    fun observeAllBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE isArchived = 1 ORDER BY dateAdded DESC")
    fun observeArchivedBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :bookId")
    fun observeBook(bookId: Long): Flow<BookEntity?>

    @Query("SELECT * FROM books WHERE id = :bookId")
    suspend fun getBookById(bookId: Long): BookEntity?

    @Query("SELECT * FROM books WHERE sha256Hash = :hash AND sha256Hash != '' LIMIT 1")
    suspend fun findBySha256(hash: String): BookEntity?

    @Query("SELECT * FROM books WHERE originalUri = :uri AND originalUri != '' LIMIT 1")
    suspend fun findByOriginalUri(uri: String): BookEntity?

    @Query("SELECT * FROM books")
    suspend fun getAllBooksSnapshot(): List<BookEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: BookEntity): Long

    @Update
    suspend fun updateBook(book: BookEntity)

    @Query("UPDATE books SET progress = :progress, lastOpenedAt = :lastOpenedAt, completedAt = CASE WHEN :progress >= 0.99 AND completedAt = 0 THEN :lastOpenedAt ELSE completedAt END WHERE id = :bookId")
    suspend fun updateReadingProgress(bookId: Long, progress: Float, lastOpenedAt: Long)

    @Query("UPDATE books SET totalReadingSeconds = totalReadingSeconds + :deltaSeconds WHERE id = :bookId")
    suspend fun addReadingTime(bookId: Long, deltaSeconds: Long)

    @Query("UPDATE books SET isFavorite = :favorite WHERE id = :bookId")
    suspend fun setFavorite(bookId: Long, favorite: Boolean)

    @Query("UPDATE books SET isArchived = :archived WHERE id = :bookId")
    suspend fun setArchived(bookId: Long, archived: Boolean)

    @Query("UPDATE books SET isPrivate = :isPrivate WHERE id = :bookId")
    suspend fun setPrivate(bookId: Long, isPrivate: Boolean)

    @Query("DELETE FROM books WHERE id = :bookId")
    suspend fun deleteBookById(bookId: Long)
}

@Dao
interface ReadingPositionDao {
    @Query("SELECT * FROM reading_positions WHERE bookId = :bookId")
    fun observePosition(bookId: Long): Flow<ReadingPositionEntity?>

    @Query("SELECT * FROM reading_positions WHERE bookId = :bookId")
    suspend fun getPosition(bookId: Long): ReadingPositionEntity?

    @Query("SELECT * FROM reading_positions")
    suspend fun getAllPositionsSnapshot(): List<ReadingPositionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPosition(position: ReadingPositionEntity)
}

@Dao
interface CollectionDao {
    @Query("SELECT * FROM collections ORDER BY sortOrder ASC, name ASC")
    fun observeCollections(): Flow<List<BookCollectionEntity>>

    @Query("SELECT * FROM collection_books")
    fun observeAllCrossRefs(): Flow<List<CollectionBookCrossRef>>

    @Query("SELECT bookId FROM collection_books WHERE collectionId = :collectionId")
    fun observeBookIdsInCollection(collectionId: Long): Flow<List<Long>>

    @Query("SELECT collectionId FROM collection_books WHERE bookId = :bookId")
    fun observeCollectionIdsForBook(bookId: Long): Flow<List<Long>>

    @Query("SELECT COUNT(*) FROM collections")
    suspend fun countCollections(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCollection(collection: BookCollectionEntity): Long

    @Update
    suspend fun updateCollection(collection: BookCollectionEntity)

    @Query("DELETE FROM collections WHERE id = :collectionId")
    suspend fun deleteCollection(collectionId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addBookToCollection(ref: CollectionBookCrossRef)

    @Query("DELETE FROM collection_books WHERE collectionId = :collectionId AND bookId = :bookId")
    suspend fun removeBookFromCollection(collectionId: Long, bookId: Long)
}

@Dao
interface AnnotationDao {
    // Bookmarks
    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeAllBookmarks(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE bookId = :bookId ORDER BY progression ASC, createdAt DESC")
    fun observeBookmarksForBook(bookId: Long): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks")
    suspend fun getAllBookmarksSnapshot(): List<BookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity): Long

    @Update
    suspend fun updateBookmark(bookmark: BookmarkEntity)

    @Delete
    suspend fun deleteBookmark(bookmark: BookmarkEntity)

    // Highlights
    @Query("SELECT * FROM highlights ORDER BY createdAt DESC")
    fun observeAllHighlights(): Flow<List<HighlightEntity>>

    @Query("SELECT * FROM highlights WHERE bookId = :bookId ORDER BY chapterIndex ASC, startCharOffset ASC")
    fun observeHighlightsForBook(bookId: Long): Flow<List<HighlightEntity>>

    @Query("SELECT * FROM highlights")
    suspend fun getAllHighlightsSnapshot(): List<HighlightEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHighlight(highlight: HighlightEntity): Long

    @Update
    suspend fun updateHighlight(highlight: HighlightEntity)

    @Delete
    suspend fun deleteHighlight(highlight: HighlightEntity)

    // Notes
    @Query("SELECT * FROM book_notes ORDER BY updatedAt DESC")
    fun observeAllNotes(): Flow<List<BookNoteEntity>>

    @Query("SELECT * FROM book_notes WHERE bookId = :bookId ORDER BY updatedAt DESC")
    fun observeNotesForBook(bookId: Long): Flow<List<BookNoteEntity>>

    @Query("SELECT * FROM book_notes")
    suspend fun getAllNotesSnapshot(): List<BookNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: BookNoteEntity): Long

    @Update
    suspend fun updateNote(note: BookNoteEntity)

    @Delete
    suspend fun deleteNote(note: BookNoteEntity)

    // Vocabulary
    @Query("SELECT * FROM vocabulary_words ORDER BY createdAt DESC")
    fun observeAllVocabulary(): Flow<List<VocabularyWordEntity>>

    @Query("SELECT * FROM vocabulary_words")
    suspend fun getAllVocabularySnapshot(): List<VocabularyWordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVocabulary(word: VocabularyWordEntity): Long

    @Update
    suspend fun updateVocabulary(word: VocabularyWordEntity)

    @Delete
    suspend fun deleteVocabulary(word: VocabularyWordEntity)

    // Reading Journal
    @Query("SELECT * FROM reading_journal ORDER BY updatedAt DESC")
    fun observeAllJournals(): Flow<List<ReadingJournalEntity>>

    @Query("SELECT * FROM reading_journal WHERE bookId = :bookId")
    fun observeJournalForBook(bookId: Long): Flow<ReadingJournalEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertJournal(journal: ReadingJournalEntity)
}

@Dao
interface StatisticsDao {
    @Query("SELECT * FROM reading_sessions ORDER BY startedAt DESC")
    fun observeAllSessions(): Flow<List<ReadingSessionEntity>>

    @Query("SELECT * FROM reading_sessions WHERE startedAt >= :sinceMillis ORDER BY startedAt ASC")
    fun observeSessionsSince(sinceMillis: Long): Flow<List<ReadingSessionEntity>>

    @Query("SELECT * FROM reading_sessions")
    suspend fun getAllSessionsSnapshot(): List<ReadingSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ReadingSessionEntity): Long

    @Query("DELETE FROM reading_sessions")
    suspend fun clearAllSessions()

    @Query("SELECT * FROM reading_goals WHERE isActive = 1 ORDER BY createdAt ASC")
    fun observeActiveGoals(): Flow<List<ReadingGoalEntity>>

    @Query("SELECT COUNT(*) FROM reading_goals")
    suspend fun countGoals(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoal(goal: ReadingGoalEntity): Long

    @Update
    suspend fun updateGoal(goal: ReadingGoalEntity)

    @Delete
    suspend fun deleteGoal(goal: ReadingGoalEntity)

    @Query("SELECT * FROM authorized_folders ORDER BY displayName ASC")
    fun observeAuthorizedFolders(): Flow<List<AuthorizedFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: AuthorizedFolderEntity)

    @Query("DELETE FROM authorized_folders WHERE treeUri = :treeUri")
    suspend fun deleteFolder(treeUri: String)
}
