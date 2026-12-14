package com.example.core.database

import kotlinx.coroutines.flow.Flow
import java.io.File

class ApexRepository(private val db: ApexReaderDatabase) {
    private val bookDao = db.bookDao()
    private val positionDao = db.readingPositionDao()
    private val collectionDao = db.collectionDao()
    private val annotationDao = db.annotationDao()
    private val statsDao = db.statisticsDao()

    val activeBooks: Flow<List<BookEntity>> = bookDao.observeActiveBooks()
    val allBooks: Flow<List<BookEntity>> = bookDao.observeAllBooks()
    val archivedBooks: Flow<List<BookEntity>> = bookDao.observeArchivedBooks()
    val collections: Flow<List<BookCollectionEntity>> = collectionDao.observeCollections()
    val collectionCrossRefs: Flow<List<CollectionBookCrossRef>> = collectionDao.observeAllCrossRefs()
    val allBookmarks: Flow<List<BookmarkEntity>> = annotationDao.observeAllBookmarks()
    val allHighlights: Flow<List<HighlightEntity>> = annotationDao.observeAllHighlights()
    val allNotes: Flow<List<BookNoteEntity>> = annotationDao.observeAllNotes()
    val allVocabulary: Flow<List<VocabularyWordEntity>> = annotationDao.observeAllVocabulary()
    val allJournals: Flow<List<ReadingJournalEntity>> = annotationDao.observeAllJournals()
    val allSessions: Flow<List<ReadingSessionEntity>> = statsDao.observeAllSessions()
    val activeGoals: Flow<List<ReadingGoalEntity>> = statsDao.observeActiveGoals()
    val authorizedFolders: Flow<List<AuthorizedFolderEntity>> = statsDao.observeAuthorizedFolders()

    fun observeBook(bookId: Long): Flow<BookEntity?> = bookDao.observeBook(bookId)
    fun observePosition(bookId: Long): Flow<ReadingPositionEntity?> = positionDao.observePosition(bookId)
    fun observeBookmarksForBook(bookId: Long): Flow<List<BookmarkEntity>> = annotationDao.observeBookmarksForBook(bookId)
    fun observeHighlightsForBook(bookId: Long): Flow<List<HighlightEntity>> = annotationDao.observeHighlightsForBook(bookId)
    fun observeNotesForBook(bookId: Long): Flow<List<BookNoteEntity>> = annotationDao.observeNotesForBook(bookId)
    fun observeJournalForBook(bookId: Long): Flow<ReadingJournalEntity?> = annotationDao.observeJournalForBook(bookId)
    fun observeCollectionIdsForBook(bookId: Long): Flow<List<Long>> = collectionDao.observeCollectionIdsForBook(bookId)

    suspend fun ensureDefaultCollectionsAndGoals() {
        if (collectionDao.countCollections() == 0) {
            val defaults = listOf(
                "Read Later" to "bookmark",
                "Fiction" to "auto_stories",
                "Nonfiction" to "menu_book",
                "Technology & Code" to "code",
                "Business & Finance" to "trending_up",
                "Personal Growth" to "psychology",
                "Study & Reference" to "school"
            )
            defaults.forEachIndexed { idx, (name, icon) ->
                collectionDao.insertCollection(
                    BookCollectionEntity(name = name, iconName = icon, sortOrder = idx, isDefault = true)
                )
            }
        }
        if (statsDao.countGoals() == 0) {
            statsDao.insertGoal(
                ReadingGoalEntity(
                    type = "DAILY_MINUTES",
                    title = "Daily Reading Habit",
                    targetValue = 20
                )
            )
            statsDao.insertGoal(
                ReadingGoalEntity(
                    type = "ANNUAL_BOOKS",
                    title = "Annual Books Goal",
                    targetValue = 12
                )
            )
        }
    }

    suspend fun getBookById(bookId: Long): BookEntity? = bookDao.getBookById(bookId)
    suspend fun findDuplicateByHash(sha256: String): BookEntity? = bookDao.findBySha256(sha256)
    suspend fun findByOriginalUri(uri: String): BookEntity? = bookDao.findByOriginalUri(uri)
    suspend fun insertBook(book: BookEntity): Long = bookDao.insertBook(book)
    suspend fun updateBook(book: BookEntity) = bookDao.updateBook(book)
    suspend fun setFavorite(bookId: Long, favorite: Boolean) = bookDao.setFavorite(bookId, favorite)
    suspend fun setArchived(bookId: Long, archived: Boolean) = bookDao.setArchived(bookId, archived)
    suspend fun setPrivate(bookId: Long, isPrivate: Boolean) = bookDao.setPrivate(bookId, isPrivate)

    suspend fun deleteBook(book: BookEntity, deleteLocalFileCopy: Boolean) {
        bookDao.deleteBookById(book.id)
        if (deleteLocalFileCopy && book.isLocalCopy && book.filePath.isNotBlank()) {
            runCatching { File(book.filePath).delete() }
        }
        if (book.coverPath.isNotBlank()) {
            runCatching { File(book.coverPath).delete() }
        }
    }

    suspend fun getPosition(bookId: Long): ReadingPositionEntity? = positionDao.getPosition(bookId)

    suspend fun savePosition(position: ReadingPositionEntity) {
        positionDao.upsertPosition(position)
        bookDao.updateReadingProgress(
            bookId = position.bookId,
            progress = position.publicationProgression.coerceIn(0f, 1f),
            lastOpenedAt = position.updatedAt
        )
    }

    suspend fun recordSession(session: ReadingSessionEntity) {
        if (session.activeDurationSeconds < 3L) return
        statsDao.insertSession(session)
        bookDao.addReadingTime(session.bookId, session.activeDurationSeconds)
    }

    suspend fun clearReadingHistory() = statsDao.clearAllSessions()

    suspend fun createCollection(name: String, description: String = ""): Long =
        collectionDao.insertCollection(BookCollectionEntity(name = name.trim(), description = description.trim()))

    suspend fun deleteCollection(collectionId: Long) = collectionDao.deleteCollection(collectionId)

    suspend fun toggleBookInCollection(bookId: Long, collectionId: Long, inCollection: Boolean) {
        if (inCollection) {
            collectionDao.addBookToCollection(CollectionBookCrossRef(collectionId, bookId))
        } else {
            collectionDao.removeBookFromCollection(collectionId, bookId)
        }
    }

    suspend fun addBookmark(bookmark: BookmarkEntity): Long = annotationDao.insertBookmark(bookmark)
    suspend fun updateBookmark(bookmark: BookmarkEntity) = annotationDao.updateBookmark(bookmark)
    suspend fun deleteBookmark(bookmark: BookmarkEntity) = annotationDao.deleteBookmark(bookmark)

    suspend fun addHighlight(highlight: HighlightEntity): Long = annotationDao.insertHighlight(highlight)
    suspend fun updateHighlight(highlight: HighlightEntity) = annotationDao.updateHighlight(highlight)
    suspend fun deleteHighlight(highlight: HighlightEntity) = annotationDao.deleteHighlight(highlight)

    suspend fun addNote(note: BookNoteEntity): Long = annotationDao.insertNote(note)
    suspend fun updateNote(note: BookNoteEntity) = annotationDao.updateNote(note)
    suspend fun deleteNote(note: BookNoteEntity) = annotationDao.deleteNote(note)

    suspend fun addVocabulary(word: VocabularyWordEntity): Long = annotationDao.insertVocabulary(word)
    suspend fun updateVocabulary(word: VocabularyWordEntity) = annotationDao.updateVocabulary(word)
    suspend fun deleteVocabulary(word: VocabularyWordEntity) = annotationDao.deleteVocabulary(word)

    suspend fun saveJournal(journal: ReadingJournalEntity) {
        annotationDao.upsertJournal(journal)
        val book = bookDao.getBookById(journal.bookId)
        if (book != null && journal.rating != book.rating) {
            bookDao.updateBook(book.copy(rating = journal.rating))
        }
    }

    suspend fun saveGoal(goal: ReadingGoalEntity): Long = statsDao.insertGoal(goal)
    suspend fun deleteGoal(goal: ReadingGoalEntity) = statsDao.deleteGoal(goal)

    suspend fun saveAuthorizedFolder(folder: AuthorizedFolderEntity) = statsDao.upsertFolder(folder)
    suspend fun removeAuthorizedFolder(treeUri: String) = statsDao.deleteFolder(treeUri)

    suspend fun getFullBackupSnapshot(): BackupPayload {
        return BackupPayload(
            books = bookDao.getAllBooksSnapshot(),
            positions = positionDao.getAllPositionsSnapshot(),
            bookmarks = annotationDao.getAllBookmarksSnapshot(),
            highlights = annotationDao.getAllHighlightsSnapshot(),
            notes = annotationDao.getAllNotesSnapshot(),
            vocabulary = annotationDao.getAllVocabularySnapshot(),
            sessions = statsDao.getAllSessionsSnapshot()
        )
    }

    suspend fun restoreFromBackup(payload: BackupPayload) {
        val idMap = mutableMapOf<Long, Long>()
        payload.books.forEach { b ->
            val existing = if (b.sha256Hash.isNotBlank()) bookDao.findBySha256(b.sha256Hash) else null
            val newId = existing?.id ?: bookDao.insertBook(b.copy(id = 0L))
            idMap[b.id] = newId
        }
        payload.positions.forEach { p ->
            idMap[p.bookId]?.let { mapped -> positionDao.upsertPosition(p.copy(bookId = mapped)) }
        }
        payload.bookmarks.forEach { bm ->
            idMap[bm.bookId]?.let { mapped -> annotationDao.insertBookmark(bm.copy(id = 0L, bookId = mapped)) }
        }
        payload.highlights.forEach { hl ->
            idMap[hl.bookId]?.let { mapped -> annotationDao.insertHighlight(hl.copy(id = 0L, bookId = mapped)) }
        }
        payload.notes.forEach { n ->
            idMap[n.bookId]?.let { mapped -> annotationDao.insertNote(n.copy(id = 0L, bookId = mapped)) }
        }
        payload.vocabulary.forEach { v ->
            val mapped = idMap[v.bookId] ?: 0L
            annotationDao.insertVocabulary(v.copy(id = 0L, bookId = mapped))
        }
        payload.sessions.forEach { s ->
            idMap[s.bookId]?.let { mapped -> statsDao.insertSession(s.copy(id = 0L, bookId = mapped)) }
        }
    }
}

data class BackupPayload(
    val books: List<BookEntity>,
    val positions: List<ReadingPositionEntity>,
    val bookmarks: List<BookmarkEntity>,
    val highlights: List<HighlightEntity>,
    val notes: List<BookNoteEntity>,
    val vocabulary: List<VocabularyWordEntity>,
    val sessions: List<ReadingSessionEntity>
)
