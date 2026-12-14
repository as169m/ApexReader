package com.example.ui.reader

import android.app.Activity
import android.content.Intent
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.model.HighlightColorOption
import com.example.core.model.HighlightStyle
import com.example.core.model.PageTurnAnimationStyle
import com.example.core.model.ReaderThemes
import com.example.engine.epub.ReaderBlock
import com.example.engine.pagecurl.InteractivePageTurnHost
import kotlin.math.roundToInt

private enum class ActiveReaderSheet { NONE, TYPOGRAPHY, THEME, TOC, SEARCH, TTS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val highlights by viewModel.highlights.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsEngine.state.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var toolbarsVisible by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf(ActiveReaderSheet.NONE) }
    var pdfIsZoomed by remember { mutableStateOf(false) }
    var selectedBlockForAction by remember { mutableStateOf<ReaderBlock?>(null) }
    var rulerOffsetY by remember { mutableFloatStateOf(320f) }

    val theme = ReaderThemes.byId(settings.themeId, settings.customPaperHex, settings.customTextHex)
    val animStyle = PageTurnAnimationStyle.fromId(settings.animationStyleId)

    // Lifecycle observer for accurate reading session tracking
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> viewModel.onPauseReading()
                Lifecycle.Event.ON_RESUME -> viewModel.onResumeReading()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    // Immersive mode, keep-screen-awake, and in-reader brightness
    DisposableEffect(toolbarsVisible, settings.keepScreenAwake, settings.customBrightness) {
        val window = (context as? Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (toolbarsVisible) {
                controller.show(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            }
            if (settings.keepScreenAwake) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            val lp = window.attributes
            lp.screenBrightness = if (settings.customBrightness < 0f) {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            } else {
                settings.customBrightness.coerceIn(0.05f, 1f)
            }
            window.attributes = lp
        }
        onDispose {
            val w = (context as? Activity)?.window
            if (w != null) {
                WindowCompat.getInsetsController(w, w.decorView).show(WindowInsetsCompat.Type.systemBars())
                w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val lp = w.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                w.attributes = lp
            }
        }
    }

    val isCurrentBookmarked = remember(bookmarks, uiState.currentPageIndex, uiState.currentChapterIndex, uiState.isPdf) {
        bookmarks.any {
            if (uiState.isPdf) it.pageIndex == uiState.currentPageIndex
            else it.chapterIndex == uiState.currentChapterIndex && it.pageIndex == uiState.currentPageIndex
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.paperColor)
    ) {
        val vw = maxWidth.value
        val vh = maxHeight.value

        LaunchedEffect(vw, vh, settings, uiState.isLoading) {
            if (!uiState.isLoading && !uiState.isPdf) {
                viewModel.updateViewportAndReflow(vw, vh, settings)
            }
        }

        when {
            uiState.isLoading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(color = theme.linkColor)
                        Text("Opening publication…", color = theme.secondaryTextColor)
                    }
                }
            }

            uiState.errorMessage != null -> {
                Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Unable to Open Book", style = MaterialTheme.typography.headlineSmall, color = theme.textColor)
                        Text(uiState.errorMessage ?: "", style = MaterialTheme.typography.bodyMedium, color = theme.secondaryTextColor)
                        Button(onClick = onBack) { Text("Return to Library") }
                    }
                }
            }

            else -> {
                // Main Reader Canvas: Continuous Scroll OR Interactive 3D Page-Turn Engine
                if (animStyle == PageTurnAnimationStyle.CONTINUOUS_SCROLL && !uiState.isPdf) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { toolbarsVisible = !toolbarsVisible },
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        items(uiState.reflowPages, key = { it.globalPageIndex }) { page ->
                            Box(modifier = Modifier.fillMaxWidth().height(maxHeight)) {
                                ReflowableBookPageSurface(
                                    page = page,
                                    totalPages = uiState.totalPages,
                                    bookTitle = uiState.book?.title.orEmpty(),
                                    theme = theme,
                                    settings = settings,
                                    isBookmarked = bookmarks.any { it.pageIndex == page.globalPageIndex },
                                    pageHighlights = highlights.filter { it.chapterIndex == page.chapterIndex },
                                    estimatedMinutesRemaining = uiState.estimatedMinutesRemaining,
                                    onBlockLongPress = { selectedBlockForAction = it }
                                )
                            }
                        }
                    }
                } else {
                    InteractivePageTurnHost(
                        currentPageIndex = uiState.currentPageIndex,
                        totalPages = uiState.totalPages,
                        animationStyle = animStyle,
                        animationDurationMs = settings.animationDurationMs,
                        foldShadowIntensity = settings.foldShadowIntensity,
                        reducedMotion = settings.reducedMotion,
                        paperColor = theme.paperColor,
                        isDarkTheme = theme.isDark,
                        gesturesEnabled = !(uiState.isPdf && pdfIsZoomed),
                        onNavigateToPage = { idx -> viewModel.navigateToPage(idx) },
                        onCenterTap = { toolbarsVisible = !toolbarsVisible },
                        onTopRightCornerTap = { viewModel.toggleBookmarkOnCurrentPage() }
                    ) { pageIdx ->
                        if (uiState.isPdf) {
                            PdfBookPageSurface(
                                pageIndex = pageIdx,
                                totalPages = uiState.totalPages,
                                theme = theme,
                                settings = settings,
                                isBookmarked = bookmarks.any { it.pageIndex == pageIdx },
                                renderPage = { idx, widthPx -> viewModel.renderPdfPage(idx, widthPx) },
                                onZoomStateChanged = { zoomed -> pdfIsZoomed = zoomed }
                            )
                        } else {
                            val page = uiState.reflowPages.getOrNull(pageIdx)
                            if (page != null) {
                                ReflowableBookPageSurface(
                                    page = page,
                                    totalPages = uiState.totalPages,
                                    bookTitle = uiState.book?.title.orEmpty(),
                                    theme = theme,
                                    settings = settings,
                                    isBookmarked = bookmarks.any { it.chapterIndex == page.chapterIndex && it.pageIndex == page.globalPageIndex },
                                    pageHighlights = highlights.filter { it.chapterIndex == page.chapterIndex },
                                    estimatedMinutesRemaining = uiState.estimatedMinutesRemaining,
                                    onBlockLongPress = { selectedBlockForAction = it }
                                )
                            }
                        }
                    }
                }

                // Optional Draggable Reading Focus Ruler
                if (settings.readingRulerEnabled) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(0, rulerOffsetY.roundToInt()) }
                            .fillMaxWidth()
                            .height(48.dp)
                            .background(theme.linkColor.copy(alpha = 0.14f))
                            .border(1.dp, theme.linkColor.copy(alpha = 0.45f))
                            .pointerInput(Unit) {
                                detectVerticalDragGestures { change, dragAmount ->
                                    change.consume()
                                    rulerOffsetY = (rulerOffsetY + dragAmount).coerceIn(60f, 1400f)
                                }
                            }
                    )
                }

                // Optional Warm Amber Eye-Comfort Overlay
                if (settings.warmOverlayStrength > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFFFF9800).copy(alpha = settings.warmOverlayStrength * 0.45f))
                    )
                }

                // Return to previous location chip (after TOC / Search jump)
                if (uiState.previousJumpPage != null && toolbarsVisible) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 148.dp)
                            .clickable { viewModel.returnToPreviousLocation() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Return to previous page", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                // Top Reader Toolbar
                AnimatedVisibility(
                    visible = toolbarsVisible,
                    enter = slideInVertically { -it } + fadeIn(),
                    exit = slideOutVertically { -it } + fadeOut(),
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        shadowElevation = 8.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    viewModel.onPauseReading()
                                    onBack()
                                },
                                modifier = Modifier.testTag("reader_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to library")
                            }
                            Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                                Text(
                                    text = uiState.book?.title.orEmpty(),
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = uiState.currentChapterTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { activeSheet = ActiveReaderSheet.SEARCH },
                                modifier = Modifier.testTag("reader_search_button")
                            ) {
                                Icon(Icons.Filled.Search, contentDescription = "Search in book")
                            }
                            IconButton(
                                onClick = { viewModel.toggleBookmarkOnCurrentPage() },
                                modifier = Modifier.testTag("reader_bookmark_button")
                            ) {
                                Icon(
                                    imageVector = if (isCurrentBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                    contentDescription = "Toggle bookmark",
                                    tint = if (isCurrentBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Bottom Reader Toolbar
                AnimatedVisibility(
                    visible = toolbarsVisible,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        shadowElevation = 10.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            // Page scrub slider + prev/next buttons
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { viewModel.navigateToPage(uiState.currentPageIndex - 1) },
                                    enabled = uiState.currentPageIndex > 0,
                                    modifier = Modifier.testTag("reader_prev_page_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous page")
                                }
                                Slider(
                                    value = uiState.currentPageIndex.toFloat(),
                                    onValueChange = { viewModel.navigateToPage(it.roundToInt()) },
                                    valueRange = 0f..(uiState.totalPages - 1).coerceAtLeast(1).toFloat(),
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { viewModel.navigateToPage(uiState.currentPageIndex + 1) },
                                    enabled = uiState.currentPageIndex < uiState.totalPages - 1,
                                    modifier = Modifier.testTag("reader_next_page_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next page")
                                }
                            }

                            // Tool buttons row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                ReaderToolbarAction(
                                    label = "Contents",
                                    icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                                    onClick = { activeSheet = ActiveReaderSheet.TOC },
                                    tag = "reader_toc_button"
                                )
                                ReaderToolbarAction(
                                    label = "Type",
                                    icon = Icons.Filled.TextFields,
                                    onClick = { activeSheet = ActiveReaderSheet.TYPOGRAPHY },
                                    tag = "reader_type_button"
                                )
                                ReaderToolbarAction(
                                    label = "Themes",
                                    icon = Icons.Filled.Palette,
                                    onClick = { activeSheet = ActiveReaderSheet.THEME },
                                    tag = "reader_theme_button"
                                )
                                ReaderToolbarAction(
                                    label = if (ttsState.isPlaying) "Listening" else "Listen",
                                    icon = Icons.Filled.Headphones,
                                    highlighted = ttsState.isPlaying,
                                    onClick = { activeSheet = ActiveReaderSheet.TTS },
                                    tag = "reader_tts_button"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Active Modal Bottom Sheet
    if (activeSheet != ActiveReaderSheet.NONE) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeSheet = ActiveReaderSheet.NONE },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            when (activeSheet) {
                ActiveReaderSheet.TYPOGRAPHY -> TypographySettingsSheetContent(
                    settings = settings,
                    isPdf = uiState.isPdf,
                    onUpdateSettings = { viewModel.updateSettings(it) }
                )

                ActiveReaderSheet.THEME -> ThemeAndMotionSheetContent(
                    settings = settings,
                    onUpdateSettings = { viewModel.updateSettings(it) }
                )

                ActiveReaderSheet.TOC -> TocAndAnnotationsSheetContent(
                    toc = uiState.toc,
                    currentChapterIndex = uiState.currentChapterIndex,
                    bookmarks = bookmarks,
                    highlights = highlights,
                    notes = notes,
                    onSelectToc = {
                        viewModel.jumpToTocEntry(it)
                        activeSheet = ActiveReaderSheet.NONE
                    },
                    onJumpBookmark = {
                        viewModel.jumpToSemanticLocation(it.chapterIndex, it.pageIndex, it.charOffset)
                        activeSheet = ActiveReaderSheet.NONE
                    },
                    onDeleteBookmark = { viewModel.deleteBookmark(it) },
                    onJumpHighlight = {
                        viewModel.jumpToSemanticLocation(it.chapterIndex, it.pageIndex, it.startCharOffset)
                        activeSheet = ActiveReaderSheet.NONE
                    },
                    onDeleteHighlight = { viewModel.deleteHighlight(it) },
                    onAddNote = { t, body -> viewModel.addNote(t, body) }
                )

                ActiveReaderSheet.SEARCH -> InBookSearchSheetContent(
                    results = uiState.searchResults,
                    isPdf = uiState.isPdf,
                    onSearch = { q, cs -> viewModel.searchInBook(q, cs) },
                    onSelectHit = { hit ->
                        viewModel.jumpToSemanticLocation(hit.chapterIndex, hit.pageIndex, hit.charOffset)
                        activeSheet = ActiveReaderSheet.NONE
                    }
                )

                ActiveReaderSheet.TTS -> ReadAloudPlayerSheetContent(
                    ttsState = ttsState,
                    onPlayFromPage = { viewModel.startReadAloudFromCurrentPage() },
                    onPause = { viewModel.ttsEngine.pause() },
                    onResume = { viewModel.ttsEngine.resume() },
                    onStop = { viewModel.ttsEngine.stop() },
                    onPrevParagraph = { viewModel.ttsEngine.previousParagraph() },
                    onNextParagraph = { viewModel.ttsEngine.nextParagraph() },
                    onRateChange = { r ->
                        viewModel.ttsEngine.setSpeechRate(r)
                        viewModel.updateSettings { it.copy(ttsSpeed = r) }
                    },
                    onPitchChange = { p ->
                        viewModel.ttsEngine.setPitch(p)
                        viewModel.updateSettings { it.copy(ttsPitch = p) }
                    },
                    onSelectVoice = { viewModel.ttsEngine.selectVoice(it) },
                    onSleepTimerMinutes = { viewModel.ttsEngine.setSleepTimerMinutes(it) },
                    onStopEndOfChapter = { viewModel.ttsEngine.setStopAtEndOfChapter(it) }
                )

                ActiveReaderSheet.NONE -> Unit
            }
        }
    }

    // Paragraph Action Popup (Highlight, Note, Vocabulary Word, Dictionary Lookup, Read Aloud, Copy)
    val block = selectedBlockForAction
    if (block != null) {
        var selectedColor by remember(block) { mutableStateOf(HighlightColorOption.YELLOW) }
        var selectedStyle by remember(block) { mutableStateOf(HighlightStyle.BACKGROUND) }
        var attachNote by remember(block) { mutableStateOf("") }
        var vocabWord by remember(block) {
            mutableStateOf(
                block.text.split(Regex("\\s+"))
                    .map { it.trim(',', '.', ';', ':', '"', '“', '”', '(', ')', '?', '!') }
                    .firstOrNull { it.length >= 6 } ?: ""
            )
        }
        var vocabMeaning by remember(block) { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { selectedBlockForAction = null },
            title = { Text("Passage Actions") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = block.text.take(150) + if (block.text.length > 150) "…" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Highlight Color dots
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HighlightColorOption.entries.forEach { opt ->
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color(opt.colorLong))
                                    .border(
                                        width = if (selectedColor == opt) 2.5.dp else 0.dp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        shape = CircleShape
                                    )
                                    .clickable { selectedColor = opt }
                            )
                        }
                    }

                    // Highlight Style chips
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(HighlightStyle.BACKGROUND, HighlightStyle.UNDERLINE, HighlightStyle.STRIKETHROUGH).forEach { st ->
                            FilterChip(
                                selected = selectedStyle == st,
                                onClick = { selectedStyle = st },
                                label = { Text(st.displayName) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = attachNote,
                        onValueChange = { attachNote = it },
                        label = { Text("Attach personal note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                viewModel.addHighlight(block.text, block.startCharOffset, selectedColor.id, selectedStyle.id, attachNote)
                                selectedBlockForAction = null
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Highlight") }

                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(block.text))
                                selectedBlockForAction = null
                            }
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(16.dp))
                        }

                        OutlinedButton(
                            onClick = {
                                viewModel.ttsEngine.speakSingleWord(block.text)
                            }
                        ) {
                            Icon(Icons.Filled.Headphones, contentDescription = "Read passage aloud", modifier = Modifier.size(16.dp))
                        }
                    }

                    // Vocabulary & External Dictionary Lookup
                    OutlinedTextField(
                        value = vocabWord,
                        onValueChange = { vocabWord = it },
                        label = { Text("Save word to Vocabulary / Flashcards") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = vocabMeaning,
                        onValueChange = { vocabMeaning = it },
                        label = { Text("Personal meaning / definition") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (vocabWord.isNotBlank()) {
                                    viewModel.saveVocabularyWord(vocabWord, vocabMeaning, block.text)
                                    selectedBlockForAction = null
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Save Word") }

                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_PROCESS_TEXT).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_PROCESS_TEXT, vocabWord.ifBlank { block.text.take(40) })
                                    putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
                                }
                                runCatching { context.startActivity(Intent.createChooser(intent, "Look up / Translate")) }
                            }
                        ) {
                            Icon(Icons.Filled.Translate, contentDescription = "Dictionary / Translate", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedBlockForAction = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ReaderToolbarAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    tag: String
) {
    val tint = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(tag)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}
