package com.example.ui.reader

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.common.AppContainer
import com.example.core.database.BookEntity
import com.example.core.database.BookNoteEntity
import com.example.core.database.BookmarkEntity
import com.example.core.database.HighlightEntity
import com.example.core.database.ReadingPositionEntity
import com.example.core.database.ReadingSessionEntity
import com.example.core.database.VocabularyWordEntity
import com.example.core.model.BookSearchHit
import com.example.core.model.ReaderSettings
import com.example.core.model.TocEntry
import com.example.engine.epub.EpubPublication
import com.example.engine.epub.EpubReadingEngine
import com.example.engine.pagination.ReaderPaginationEngine
import com.example.engine.pagination.ReflowPage
import com.example.engine.pdf.PdfReadingEngine
import com.example.engine.text.TextReadingEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ReaderUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val book: BookEntity? = null,
    val isPdf: Boolean = false,
    val currentPageIndex: Int = 0,
    val totalPages: Int = 1,
    val currentChapterIndex: Int = 0,
    val currentChapterTitle: String = "",
    val currentCharOffset: Int = 0,
    val toc: List<TocEntry> = emptyList(),
    val reflowPages: List<ReflowPage> = emptyList(),
    val searchResults: List<BookSearchHit> = emptyList(),
    val previousJumpPage: Int? = null,
    val estimatedMinutesRemaining: Int = 0
)

class ReaderViewModel(
    private val appContext: Context,
    private val container: AppContainer,
    private val bookId: Long
) : ViewModel() {

    private val repo = container.repository
    val ttsEngine = container.ttsEngine

    val settings: StateFlow<ReaderSettings> = container.preferencesStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReaderSettings())

    val bookmarks: StateFlow<List<BookmarkEntity>> = repo.observeBookmarksForBook(bookId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val highlights: StateFlow<List<HighlightEntity>> = repo.observeHighlightsForBook(bookId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notes: StateFlow<List<BookNoteEntity>> = repo.observeNotesForBook(bookId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(ReaderUiState())
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    private var pdfEngine: PdfReadingEngine? = null
    private var epubPublication: EpubPublication? = null
    private var lastLayoutKey: String = ""

    // Real reading session tracking (excludes backgrounded intervals)
    private var sessionStartedAt: Long = 0L
    private var sessionStartProgression: Float = 0f
    private var sessionPagesAdvanced: Int = 0
    private var lastInteractionAt: Long = System.currentTimeMillis()

    init {
        loadBook()
    }

    private fun loadBook() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val book = repo.getBookById(bookId)
            if (book == null) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Publication could not be found.") }
                return@launch
            }

            val savedPos = repo.getPosition(bookId)
            val isPdf = book.format.equals("PDF", ignoreCase = true)

            if (isPdf) {
                val engine = PdfReadingEngine(appContext, book.filePath, book.isLocalCopy)
                val openResult = engine.open()
                if (openResult.isFailure) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            book = book,
                            isPdf = true,
                            errorMessage = openResult.exceptionOrNull()?.message ?: "Failed to open PDF."
                        )
                    }
                    return@launch
                }
                pdfEngine = engine
                val total = engine.pageCount.coerceAtLeast(1)
                val restoredPage = (savedPos?.pageIndex ?: 0).coerceIn(0, total - 1)
                val pdfToc = (0 until total).map { idx ->
                    TocEntry(index = idx, title = "Page ${idx + 1}", href = "page_$idx", pageIndex = idx)
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        book = book,
                        isPdf = true,
                        currentPageIndex = restoredPage,
                        totalPages = total,
                        currentChapterTitle = "Page ${restoredPage + 1} of $total",
                        toc = pdfToc,
                        estimatedMinutesRemaining = ((total - restoredPage) * 1.4f).toInt().coerceAtLeast(1)
                    )
                }
                startSession(savedPos?.publicationProgression ?: 0f)
            } else {
                val pubResult = runCatching {
                    if (book.format.equals("EPUB", ignoreCase = true)) {
                        EpubReadingEngine.loadPublication(appContext, book.filePath, book.isLocalCopy)
                    } else {
                        TextReadingEngine.loadTextPublication(appContext, book.filePath, book.isLocalCopy, book.title)
                    }
                }
                if (pubResult.isFailure) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            book = book,
                            isPdf = false,
                            errorMessage = pubResult.exceptionOrNull()?.message ?: "Unable to parse publication."
                        )
                    }
                    return@launch
                }
                val pub = pubResult.getOrThrow()
                epubPublication = pub
                val pages = ReaderPaginationEngine.paginate(pub, 380f, 700f, settings.value)
                val restoredPageIdx = if (savedPos != null) {
                    ReaderPaginationEngine.findPageForSemanticLocation(pages, savedPos.chapterIndex, savedPos.charOffset)
                } else 0
                val page = pages.getOrNull(restoredPageIdx)
                val remPages = (pages.size - 1 - restoredPageIdx).coerceAtLeast(0)

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        book = book,
                        isPdf = false,
                        currentPageIndex = restoredPageIdx,
                        totalPages = pages.size.coerceAtLeast(1),
                        currentChapterIndex = page?.chapterIndex ?: 0,
                        currentChapterTitle = page?.chapterTitle ?: book.title,
                        currentCharOffset = page?.startCharOffset ?: 0,
                        toc = pub.toc,
                        reflowPages = pages,
                        estimatedMinutesRemaining = ((remPages * 1.2f).toInt()).coerceAtLeast(if (remPages > 0) 1 else 0)
                    )
                }
                startSession(savedPos?.publicationProgression ?: 0f)
            }
        }
    }

    /**
     * Re-paginates reflowable EPUB/Text whenever screen dimensions, font size, margins,
     * or spacing change — strictly retaining the user's semantic chapter & charOffset!
     */
    fun updateViewportAndReflow(widthDp: Float, heightDp: Float, currentSettings: ReaderSettings) {
        val pub = epubPublication ?: return
        val key = "${widthDp.toInt()}_${heightDp.toInt()}_${currentSettings.fontSizeSp}_${currentSettings.lineHeightMultiplier}_${currentSettings.marginHorizontalDp}_${currentSettings.paragraphSpacingDp}_${currentSettings.letterSpacingEm}"
        if (key == lastLayoutKey) return
        lastLayoutKey = key

        val st = _uiState.value
        val anchorChapter = st.currentChapterIndex
        val anchorChar = st.currentCharOffset

        viewModelScope.launch(Dispatchers.Default) {
            val newPages = ReaderPaginationEngine.paginate(pub, widthDp, heightDp, currentSettings)
            val newIdx = ReaderPaginationEngine.findPageForSemanticLocation(newPages, anchorChapter, anchorChar)
            val page = newPages.getOrNull(newIdx)
            val remPages = (newPages.size - 1 - newIdx).coerceAtLeast(0)
            _uiState.update {
                it.copy(
                    reflowPages = newPages,
                    totalPages = newPages.size.coerceAtLeast(1),
                    currentPageIndex = newIdx,
                    currentChapterIndex = page?.chapterIndex ?: anchorChapter,
                    currentChapterTitle = page?.chapterTitle ?: it.currentChapterTitle,
                    currentCharOffset = page?.startCharOffset ?: anchorChar,
                    estimatedMinutesRemaining = ((remPages * 1.2f).toInt()).coerceAtLeast(if (remPages > 0) 1 else 0)
                )
            }
        }
    }

    suspend fun renderPdfPage(pageIndex: Int, widthPx: Int): Bitmap? {
        val engine = pdfEngine ?: return null
        val bmp = engine.renderPage(pageIndex, widthPx)
        viewModelScope.launch(Dispatchers.IO) {
            engine.prefetchAdjacent(pageIndex, widthPx)
        }
        return bmp
    }

    fun navigateToPage(targetPage: Int, recordJumpHistory: Boolean = false) {
        val st = _uiState.value
        val clamped = targetPage.coerceIn(0, (st.totalPages - 1).coerceAtLeast(0))
        if (clamped == st.currentPageIndex) return

        lastInteractionAt = System.currentTimeMillis()
        if (clamped > st.currentPageIndex) sessionPagesAdvanced++

        val prevJump = if (recordJumpHistory) st.currentPageIndex else st.previousJumpPage

        if (st.isPdf) {
            _uiState.update {
                it.copy(
                    currentPageIndex = clamped,
                    currentChapterTitle = "Page ${clamped + 1} of ${st.totalPages}",
                    previousJumpPage = prevJump,
                    estimatedMinutesRemaining = ((st.totalPages - 1 - clamped) * 1.4f).toInt().coerceAtLeast(0)
                )
            }
        } else {
            val page = st.reflowPages.getOrNull(clamped)
            val remPages = (st.totalPages - 1 - clamped).coerceAtLeast(0)
            _uiState.update {
                it.copy(
                    currentPageIndex = clamped,
                    currentChapterIndex = page?.chapterIndex ?: it.currentChapterIndex,
                    currentChapterTitle = page?.chapterTitle ?: it.currentChapterTitle,
                    currentCharOffset = page?.startCharOffset ?: 0,
                    previousJumpPage = prevJump,
                    estimatedMinutesRemaining = ((remPages * 1.2f).toInt()).coerceAtLeast(if (remPages > 0) 1 else 0)
                )
            }
        }
        persistCurrentPosition()
    }

    fun jumpToTocEntry(entry: TocEntry) {
        val st = _uiState.value
        if (st.isPdf) {
            navigateToPage(entry.pageIndex, recordJumpHistory = true)
        } else {
            val targetIdx = st.reflowPages.indexOfFirst { it.chapterIndex == entry.index }.coerceAtLeast(0)
            navigateToPage(targetIdx, recordJumpHistory = true)
        }
    }

    fun jumpToSemanticLocation(chapterIndex: Int, pageIndex: Int, charOffset: Int) {
        val st = _uiState.value
        if (st.isPdf) {
            navigateToPage(pageIndex, recordJumpHistory = true)
        } else {
            val target = ReaderPaginationEngine.findPageForSemanticLocation(st.reflowPages, chapterIndex, charOffset)
            navigateToPage(target, recordJumpHistory = true)
        }
    }

    fun returnToPreviousLocation() {
        val prev = _uiState.value.previousJumpPage ?: return
        _uiState.update { it.copy(previousJumpPage = null) }
        navigateToPage(prev, recordJumpHistory = false)
    }

    fun toggleBookmarkOnCurrentPage() {
        val st = _uiState.value
        val book = st.book ?: return
        val existing = bookmarks.value.firstOrNull {
            if (st.isPdf) it.pageIndex == st.currentPageIndex
            else it.chapterIndex == st.currentChapterIndex && kotlin.math.abs(it.pageIndex - st.currentPageIndex) <= 0
        }
        viewModelScope.launch {
            if (existing != null) {
                repo.deleteBookmark(existing)
            } else {
                val excerpt = if (st.isPdf) {
                    "Page ${st.currentPageIndex + 1}"
                } else {
                    st.reflowPages.getOrNull(st.currentPageIndex)?.blocks?.firstOrNull()?.text?.take(120).orEmpty()
                }
                val prog = currentProgression()
                repo.addBookmark(
                    BookmarkEntity(
                        bookId = book.id,
                        bookTitle = book.title,
                        chapterIndex = st.currentChapterIndex,
                        pageIndex = st.currentPageIndex,
                        charOffset = st.currentCharOffset,
                        progression = prog,
                        title = st.currentChapterTitle.ifBlank { "Page ${st.currentPageIndex + 1}" },
                        excerpt = excerpt
                    )
                )
            }
        }
    }

    fun addHighlight(selectedText: String, charOffset: Int, colorId: String, styleId: String, note: String = "") {
        val st = _uiState.value
        val book = st.book ?: return
        viewModelScope.launch {
            repo.addHighlight(
                HighlightEntity(
                    bookId = book.id,
                    bookTitle = book.title,
                    chapterIndex = st.currentChapterIndex,
                    chapterTitle = st.currentChapterTitle,
                    pageIndex = st.currentPageIndex,
                    startCharOffset = charOffset,
                    endCharOffset = charOffset + selectedText.length,
                    progression = currentProgression(),
                    selectedText = selectedText.trim(),
                    note = note.trim(),
                    colorId = colorId,
                    styleId = styleId
                )
            )
        }
    }

    fun deleteHighlight(highlight: HighlightEntity) {
        viewModelScope.launch { repo.deleteHighlight(highlight) }
    }

    fun deleteBookmark(bookmark: BookmarkEntity) {
        viewModelScope.launch { repo.deleteBookmark(bookmark) }
    }

    fun addNote(title: String, content: String, tags: String = "") {
        val st = _uiState.value
        val book = st.book ?: return
        if (content.isBlank()) return
        viewModelScope.launch {
            repo.addNote(
                BookNoteEntity(
                    bookId = book.id,
                    bookTitle = book.title,
                    chapterIndex = st.currentChapterIndex,
                    pageIndex = st.currentPageIndex,
                    title = title.trim().ifBlank { st.currentChapterTitle.ifBlank { "Page ${st.currentPageIndex + 1}" } },
                    content = content.trim(),
                    tags = tags.trim()
                )
            )
        }
    }

    fun saveVocabularyWord(word: String, meaning: String, exampleSentence: String) {
        val st = _uiState.value
        val book = st.book ?: return
        if (word.isBlank()) return
        viewModelScope.launch {
            repo.addVocabulary(
                VocabularyWordEntity(
                    word = word.trim(),
                    meaning = meaning.trim().ifBlank { "Saved from reading — add personal definition." },
                    exampleSentence = exampleSentence.trim().take(200),
                    bookId = book.id,
                    bookTitle = book.title,
                    sourceLocation = st.currentChapterTitle.ifBlank { "Page ${st.currentPageIndex + 1}" }
                )
            )
        }
    }

    fun searchInBook(query: String, caseSensitive: Boolean = false) {
        val pub = epubPublication
        if (pub == null) {
            _uiState.update { it.copy(searchResults = emptyList()) }
            return
        }
        viewModelScope.launch(Dispatchers.Default) {
            val hits = EpubReadingEngine.searchPublication(pub, query, caseSensitive)
            _uiState.update { it.copy(searchResults = hits) }
        }
    }

    fun startReadAloudFromCurrentPage() {
        val st = _uiState.value
        val book = st.book ?: return
        if (st.isPdf) {
            ttsEngine.startReading(
                bookTitle = book.title,
                chapterTitle = "PDF Notice",
                chapterParagraphs = listOf("Text-to-Speech is available for reflowable EPUB, TXT, and Markdown books. Image-based PDFs require text extraction first.")
            )
            return
        }
        val page = st.reflowPages.getOrNull(st.currentPageIndex)
        val chapter = epubPublication?.chapters?.getOrNull(st.currentChapterIndex)
        val paragraphs = chapter?.blocks?.map { it.text }?.filter { it.isNotBlank() }
            ?: page?.blocks?.map { it.text }?.filter { it.isNotBlank() }
            ?: emptyList()
        val startParagraphIdx = if (chapter != null && page != null) {
            chapter.blocks.indexOfFirst { it.startCharOffset >= page.startCharOffset }.coerceAtLeast(0)
        } else 0

        ttsEngine.startReading(
            bookTitle = book.title,
            chapterTitle = st.currentChapterTitle,
            chapterParagraphs = paragraphs,
            startIndex = startParagraphIdx,
            rate = settings.value.ttsSpeed,
            pitch = settings.value.ttsPitch,
            onChapterFinished = {
                val nextCh = st.currentChapterIndex + 1
                val pub = epubPublication
                if (pub != null && nextCh < pub.chapters.size) {
                    val nextPageIdx = _uiState.value.reflowPages.indexOfFirst { it.chapterIndex == nextCh }
                    if (nextPageIdx >= 0) {
                        navigateToPage(nextPageIdx)
                        startReadAloudFromCurrentPage()
                    }
                }
            }
        )
    }

    fun updateSettings(transform: (ReaderSettings) -> ReaderSettings) {
        viewModelScope.launch { container.preferencesStore.updateSettings(transform) }
    }

    fun onPauseReading() {
        persistCurrentPosition()
        flushSession()
    }

    fun onResumeReading() {
        if (sessionStartedAt == 0L && !_uiState.value.isLoading) {
            startSession(currentProgression())
        }
    }

    private fun startSession(startProg: Float) {
        sessionStartedAt = System.currentTimeMillis()
        sessionStartProgression = startProg
        sessionPagesAdvanced = 0
        lastInteractionAt = sessionStartedAt
    }

    private fun flushSession() {
        if (sessionStartedAt == 0L) return
        val now = System.currentTimeMillis()
        // Cap idle sessions to prevent counting abandoned overnight sessions
        val effectiveEnd = minOf(now, lastInteractionAt + 5 * 60_000L)
        val activeSeconds = ((effectiveEnd - sessionStartedAt) / 1000L).coerceAtLeast(0L)
        val start = sessionStartedAt
        val startProg = sessionStartProgression
        val endProg = currentProgression()
        val pagesAdv = sessionPagesAdvanced
        sessionStartedAt = 0L

        if (activeSeconds >= 5L) {
            viewModelScope.launch {
                repo.recordSession(
                    ReadingSessionEntity(
                        bookId = bookId,
                        startedAt = start,
                        endedAt = effectiveEnd,
                        activeDurationSeconds = activeSeconds,
                        pagesAdvanced = pagesAdv,
                        startProgression = startProg,
                        endProgression = endProg
                    )
                )
            }
        }
    }

    private fun currentProgression(): Float {
        val st = _uiState.value
        if (st.totalPages <= 1) return 1f
        return (st.currentPageIndex.toFloat() / (st.totalPages - 1).toFloat()).coerceIn(0f, 1f)
    }

    private fun persistCurrentPosition() {
        val st = _uiState.value
        val book = st.book ?: return
        val prog = currentProgression()
        val href = epubPublication?.chapters?.getOrNull(st.currentChapterIndex)?.href.orEmpty()
        viewModelScope.launch {
            repo.savePosition(
                ReadingPositionEntity(
                    bookId = book.id,
                    format = book.format,
                    resourceHref = href,
                    chapterIndex = st.currentChapterIndex,
                    pageIndex = st.currentPageIndex,
                    charOffset = st.currentCharOffset,
                    publicationProgression = prog,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    override fun onCleared() {
        persistCurrentPosition()
        flushSession()
        pdfEngine?.close()
        super.onCleared()
    }

    class Factory(
        private val context: Context,
        private val container: AppContainer,
        private val bookId: Long
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ReaderViewModel(context.applicationContext, container, bookId) as T
        }
    }
}
