package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.common.AppContainer
import com.example.core.database.AuthorizedFolderEntity
import com.example.core.database.BookCollectionEntity
import com.example.core.database.BookEntity
import com.example.core.database.BookNoteEntity
import com.example.core.database.BookmarkEntity
import com.example.core.database.CollectionBookCrossRef
import com.example.core.database.HighlightEntity
import com.example.core.database.ReadingGoalEntity
import com.example.core.database.ReadingJournalEntity
import com.example.core.database.VocabularyWordEntity
import com.example.core.model.ImportMode
import com.example.core.model.ReaderSettings
import com.example.engine.backup.BackupEngine
import com.example.engine.library.ImportResult
import com.example.engine.statistics.ReadingStatisticsEngine
import com.example.engine.statistics.ReadingStatsSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

class ApexAppViewModel(
    private val appContext: Context,
    private val container: AppContainer
) : ViewModel() {

    private val repo = container.repository
    private val prefs = container.preferencesStore
    private val importEngine = container.importEngine

    val settings: StateFlow<ReaderSettings> = prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReaderSettings())

    val activeBooks: StateFlow<List<BookEntity>> = repo.activeBooks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allBooks: StateFlow<List<BookEntity>> = repo.allBooks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val archivedBooks: StateFlow<List<BookEntity>> = repo.archivedBooks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val collections: StateFlow<List<BookCollectionEntity>> = repo.collections
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val collectionCrossRefs: StateFlow<List<CollectionBookCrossRef>> = repo.collectionCrossRefs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allBookmarks: StateFlow<List<BookmarkEntity>> = repo.allBookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allHighlights: StateFlow<List<HighlightEntity>> = repo.allHighlights
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allNotes: StateFlow<List<BookNoteEntity>> = repo.allNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allVocabulary: StateFlow<List<VocabularyWordEntity>> = repo.allVocabulary
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allJournals: StateFlow<List<ReadingJournalEntity>> = repo.allJournals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeGoals: StateFlow<List<ReadingGoalEntity>> = repo.activeGoals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val authorizedFolders: StateFlow<List<AuthorizedFolderEntity>> = repo.authorizedFolders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val stats: StateFlow<ReadingStatsSummary> = combine(
        repo.allBooks,
        repo.allSessions,
        repo.allVocabulary
    ) { books, sessions, vocab ->
        ReadingStatisticsEngine.compute(books, sessions, vocab.size)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReadingStatsSummary())

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _privateUnlocked = MutableStateFlow(false)
    val privateUnlocked: StateFlow<Boolean> = _privateUnlocked.asStateFlow()

    init {
        viewModelScope.launch {
            repo.ensureDefaultCollectionsAndGoals()
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun showBanner(msg: String) {
        _statusBanner.value = msg
    }

    fun updateSettings(transform: (ReaderSettings) -> ReaderSettings) {
        viewModelScope.launch { prefs.updateSettings(transform) }
    }

    fun completeOnboarding(importGuideBook: Boolean) {
        viewModelScope.launch {
            prefs.updateSettings { it.copy(onboardingCompleted = true) }
            if (importGuideBook) {
                addBuiltInGuideBook()
            }
        }
    }

    fun addBuiltInGuideBook() {
        viewModelScope.launch {
            _isImporting.value = true
            when (val res = importEngine.createAndImportWelcomeGuideEpub()) {
                is ImportResult.Success -> _statusBanner.value = "Added \"${res.book.title}\" (EPUB 3) to your library."
                is ImportResult.Duplicate -> _statusBanner.value = "\"${res.existing.title}\" is already in your library."
                is ImportResult.Failure -> _statusBanner.value = res.reason
            }
            _isImporting.value = false
        }
    }

    fun importBooks(uris: List<Uri>, mode: ImportMode = settings.value.defaultImportMode) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isImporting.value = true
            val summary = importEngine.importMultipleUris(uris, mode)
            _statusBanner.value = buildString {
                if (summary.importedCount > 0) append("Imported ${summary.importedCount} book(s). ")
                if (summary.duplicateCount > 0) append("${summary.duplicateCount} duplicate(s) skipped. ")
                if (summary.failedCount > 0) append("${summary.failedCount} file(s) could not be imported.")
            }.trim().ifBlank { "No supported books found." }
            _isImporting.value = false
        }
    }

    fun scanFolder(treeUri: Uri, mode: ImportMode = settings.value.defaultImportMode) {
        viewModelScope.launch {
            _isImporting.value = true
            val summary = importEngine.scanAuthorizedFolder(treeUri, mode)
            _statusBanner.value = "Folder scan complete: ${summary.importedCount} imported, ${summary.duplicateCount} already in library."
            _isImporting.value = false
        }
    }

    fun removeAuthorizedFolder(treeUri: String) {
        viewModelScope.launch { repo.removeAuthorizedFolder(treeUri) }
    }

    fun toggleFavorite(book: BookEntity) {
        viewModelScope.launch { repo.setFavorite(book.id, !book.isFavorite) }
    }

    fun toggleArchived(book: BookEntity) {
        viewModelScope.launch {
            repo.setArchived(book.id, !book.isArchived)
            _statusBanner.value = if (!book.isArchived) "Archived \"${book.title}\"" else "Restored \"${book.title}\" to library"
        }
    }

    fun togglePrivate(book: BookEntity) {
        viewModelScope.launch { repo.setPrivate(book.id, !book.isPrivate) }
    }

    fun updateBookMetadata(book: BookEntity) {
        viewModelScope.launch {
            repo.updateBook(book)
            _statusBanner.value = "Saved metadata for \"${book.title}\""
        }
    }

    fun setCustomCoverFromUri(book: BookEntity, imageUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val coversDir = File(appContext.filesDir, "covers").apply { mkdirs() }
                val dest = File(coversDir, "custom_${book.id}_${UUID.randomUUID()}.jpg")
                appContext.contentResolver.openInputStream(imageUri)?.use { input ->
                    FileOutputStream(dest).use { output -> input.copyTo(output) }
                }
                repo.updateBook(book.copy(coverPath = dest.absolutePath))
                _statusBanner.value = "Updated cover image."
            }.onFailure {
                _statusBanner.value = "Could not load selected cover image."
            }
        }
    }

    fun deleteBook(book: BookEntity, deleteLocalCopy: Boolean) {
        viewModelScope.launch {
            repo.deleteBook(book, deleteLocalCopy)
            _statusBanner.value = "Removed \"${book.title}\" from library."
        }
    }

    fun createCollection(name: String, description: String = "") {
        if (name.isBlank()) return
        viewModelScope.launch { repo.createCollection(name, description) }
    }

    fun deleteCollection(collectionId: Long) {
        viewModelScope.launch { repo.deleteCollection(collectionId) }
    }

    fun toggleBookInCollection(bookId: Long, collectionId: Long, inCollection: Boolean) {
        viewModelScope.launch { repo.toggleBookInCollection(bookId, collectionId, inCollection) }
    }

    fun deleteBookmark(bookmark: BookmarkEntity) {
        viewModelScope.launch { repo.deleteBookmark(bookmark) }
    }

    fun deleteHighlight(highlight: HighlightEntity) {
        viewModelScope.launch { repo.deleteHighlight(highlight) }
    }

    fun saveNote(note: BookNoteEntity) {
        viewModelScope.launch {
            if (note.id == 0L) repo.addNote(note) else repo.updateNote(note.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    fun deleteNote(note: BookNoteEntity) {
        viewModelScope.launch { repo.deleteNote(note) }
    }

    fun saveVocabulary(word: VocabularyWordEntity) {
        viewModelScope.launch {
            if (word.id == 0L) repo.addVocabulary(word) else repo.updateVocabulary(word)
        }
    }

    fun deleteVocabulary(word: VocabularyWordEntity) {
        viewModelScope.launch { repo.deleteVocabulary(word) }
    }

    fun saveJournal(journal: ReadingJournalEntity) {
        viewModelScope.launch {
            repo.saveJournal(journal.copy(updatedAt = System.currentTimeMillis()))
            _statusBanner.value = "Reading journal saved."
        }
    }

    fun addOrUpdateGoal(goal: ReadingGoalEntity) {
        viewModelScope.launch { repo.saveGoal(goal) }
    }

    fun deleteGoal(goal: ReadingGoalEntity) {
        viewModelScope.launch { repo.deleteGoal(goal) }
    }

    fun clearReadingHistory() {
        viewModelScope.launch {
            repo.clearReadingHistory()
            _statusBanner.value = "Reading history cleared."
        }
    }

    fun setPrivatePin(pin: String) {
        val hash = if (pin.isBlank()) "" else sha256(pin)
        updateSettings { it.copy(privatePinHash = hash) }
        _privateUnlocked.value = pin.isBlank()
        _statusBanner.value = if (pin.isBlank()) "Private library PIN removed." else "Private library PIN enabled."
    }

    fun verifyPrivatePin(pin: String): Boolean {
        val stored = settings.value.privatePinHash
        val ok = stored.isEmpty() || stored == sha256(pin)
        if (ok) _privateUnlocked.value = true
        return ok
    }

    fun lockPrivateLibrary() {
        _privateUnlocked.value = false
    }

    fun exportEncryptedBackup(destUri: Uri, passphrase: String) {
        viewModelScope.launch {
            runCatching {
                val payload = repo.getFullBackupSnapshot()
                val encrypted = withContext(Dispatchers.Default) {
                    BackupEngine.encryptBackup(payload, passphrase)
                }
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(destUri)?.use { it.write(encrypted) }
                        ?: throw IllegalStateException("Cannot open backup destination.")
                }
                _statusBanner.value = "AES-256 encrypted backup saved (${payload.books.size} books, ${payload.highlights.size} highlights)."
            }.onFailure { err ->
                _statusBanner.value = "Backup failed: ${err.message}"
            }
        }
    }

    fun restoreEncryptedBackup(sourceUri: Uri, passphrase: String) {
        viewModelScope.launch {
            runCatching {
                val bytes = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Cannot read backup file.")
                }
                val payload = withContext(Dispatchers.Default) {
                    BackupEngine.decryptBackup(bytes, passphrase)
                }
                repo.restoreFromBackup(payload)
                _statusBanner.value = "Restored ${payload.books.size} books, ${payload.bookmarks.size} bookmarks & ${payload.notes.size} notes."
            }.onFailure {
                _statusBanner.value = "Restore failed: verify your backup file and passphrase."
            }
        }
    }

    fun exportNotebookMarkdown(destUri: Uri) {
        viewModelScope.launch {
            runCatching {
                val md = BackupEngine.exportNotebookMarkdown(
                    bookmarks = allBookmarks.value,
                    highlights = allHighlights.value,
                    notes = allNotes.value,
                    vocabulary = allVocabulary.value
                )
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(destUri)?.use {
                        it.write(md.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("Cannot open export destination.")
                }
                _statusBanner.value = "Reading notebook exported as Markdown."
            }.onFailure { err ->
                _statusBanner.value = "Export failed: ${err.message}"
            }
        }
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    class Factory(
        private val context: Context,
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ApexAppViewModel(context.applicationContext, container) as T
        }
    }
}
