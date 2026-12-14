package com.example.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.database.BookNoteEntity
import com.example.core.database.BookmarkEntity
import com.example.core.database.HighlightEntity
import com.example.core.model.BookSearchHit
import com.example.core.model.HighlightColorOption
import com.example.core.model.PageTurnAnimationStyle
import com.example.core.model.ReaderSettings
import com.example.core.model.ReaderTextAlignment
import com.example.core.model.ReaderThemes
import com.example.core.model.TocEntry
import com.example.engine.speech.TtsUiState
import com.example.ui.theme.ReaderFontOption

@Composable
fun TypographySettingsSheetContent(
    settings: ReaderSettings,
    isPdf: Boolean,
    onUpdateSettings: ((ReaderSettings) -> ReaderSettings) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Typography & Layout", style = MaterialTheme.typography.headlineSmall)

        if (isPdf) {
            Text(
                "PDF publications preserve their original fixed layout. Use pinch-to-zoom or double-tap to magnify pages.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text("Font Family", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ReaderFontOption.entries) { font ->
                    val selected = settings.fontId == font.id
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .border(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { onUpdateSettings { it.copy(fontId = font.id) } }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Text(
                                font.displayName,
                                fontFamily = font.family,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(font.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            SettingSliderRow(
                label = "Font Size",
                valueLabel = "${settings.fontSizeSp.toInt()} sp",
                value = settings.fontSizeSp,
                range = 12f..30f,
                onChange = { v -> onUpdateSettings { it.copy(fontSizeSp = v) } }
            )

            SettingSliderRow(
                label = "Line Height",
                valueLabel = String.format("%.2fx", settings.lineHeightMultiplier),
                value = settings.lineHeightMultiplier,
                range = 1.15f..2.2f,
                onChange = { v -> onUpdateSettings { it.copy(lineHeightMultiplier = v) } }
            )

            SettingSliderRow(
                label = "Page Margins",
                valueLabel = "${settings.marginHorizontalDp} dp",
                value = settings.marginHorizontalDp.toFloat(),
                range = 10f..48f,
                onChange = { v -> onUpdateSettings { it.copy(marginHorizontalDp = v.toInt()) } }
            )

            SettingSliderRow(
                label = "Paragraph Spacing",
                valueLabel = "${settings.paragraphSpacingDp} dp",
                value = settings.paragraphSpacingDp.toFloat(),
                range = 4f..26f,
                onChange = { v -> onUpdateSettings { it.copy(paragraphSpacingDp = v.toInt()) } }
            )

            Text("Text Alignment", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReaderTextAlignment.entries.forEach { align ->
                    FilterChip(
                        selected = settings.textAlignmentId == align.id,
                        onClick = { onUpdateSettings { it.copy(textAlignmentId = align.id) } },
                        label = { Text(align.displayName) }
                    )
                }
            }
        }

        HorizontalDivider()

        SettingToggleRow(
            title = "Focus Reading Ruler",
            subtitle = "Highlights a horizontal reading guide band across the page",
            checked = settings.readingRulerEnabled,
            onCheckedChange = { c -> onUpdateSettings { it.copy(readingRulerEnabled = c) } }
        )

        SettingToggleRow(
            title = "Show Reading Footer",
            subtitle = "Page number, percentage, and estimated time remaining",
            checked = settings.showReadingFooter,
            onCheckedChange = { c -> onUpdateSettings { it.copy(showReadingFooter = c) } }
        )

        SettingToggleRow(
            title = "Volume Keys Turn Pages",
            subtitle = "Use hardware volume buttons while reader is open",
            checked = settings.volumeKeysTurnPage,
            onCheckedChange = { c -> onUpdateSettings { it.copy(volumeKeysTurnPage = c) } }
        )
        Spacer(Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeAndMotionSheetContent(
    settings: ReaderSettings,
    onUpdateSettings: ((ReaderSettings) -> ReaderSettings) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Themes, Paper & Page Turning", style = MaterialTheme.typography.headlineSmall)

        // All 15 curated Reading Themes
        Text("15 Reading Themes", style = MaterialTheme.typography.titleSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(ReaderThemes.all) { preset ->
                val selected = settings.themeId == preset.id
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(68.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onUpdateSettings { it.copy(themeId = preset.id) } }
                        .padding(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(preset.paperColor)
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = preset.textColor, modifier = Modifier.size(20.dp))
                        } else {
                            Text("Aa", fontSize = 13.sp, color = preset.textColor, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        preset.name,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Page-Turn Animation Picker
        Text("Page-Turn Animation", style = MaterialTheme.typography.titleSmall)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PageTurnAnimationStyle.entries.forEach { anim ->
                FilterChip(
                    selected = settings.animationStyleId == anim.id,
                    onClick = { onUpdateSettings { it.copy(animationStyleId = anim.id, reducedMotion = false) } },
                    label = { Text(anim.displayName) }
                )
            }
        }

        SettingSliderRow(
            label = "Warm Eye-Comfort Tint",
            valueLabel = "${(settings.warmOverlayStrength * 100).toInt()}%",
            value = settings.warmOverlayStrength,
            range = 0f..0.45f,
            onChange = { v -> onUpdateSettings { it.copy(warmOverlayStrength = v) } }
        )

        SettingSliderRow(
            label = "Fold Shadow Depth",
            valueLabel = "${(settings.foldShadowIntensity * 100).toInt()}%",
            value = settings.foldShadowIntensity,
            range = 0.1f..1.0f,
            onChange = { v -> onUpdateSettings { it.copy(foldShadowIntensity = v) } }
        )

        SettingSliderRow(
            label = "In-Reader Brightness",
            valueLabel = if (settings.customBrightness < 0f) "System" else "${(settings.customBrightness * 100).toInt()}%",
            value = if (settings.customBrightness < 0f) 0f else settings.customBrightness,
            range = 0f..1f,
            onChange = { v ->
                onUpdateSettings { it.copy(customBrightness = if (v < 0.04f) -1f else v) }
            }
        )

        SettingToggleRow(
            title = "Paper Texture & Grain",
            subtitle = "Subtle organic paper speckles on light & vintage surfaces",
            checked = settings.paperTextureEnabled,
            onCheckedChange = { c -> onUpdateSettings { it.copy(paperTextureEnabled = c) } }
        )
        SettingToggleRow(
            title = "Book Binding Shadow",
            subtitle = "Soft spine shading along the inner margin",
            checked = settings.bindingShadowEnabled,
            onCheckedChange = { c -> onUpdateSettings { it.copy(bindingShadowEnabled = c) } }
        )
        SettingToggleRow(
            title = "Stacked Page Edges",
            subtitle = "Fine outer edge lines simulating thick book pages",
            checked = settings.stackedEdgesEnabled,
            onCheckedChange = { c -> onUpdateSettings { it.copy(stackedEdgesEnabled = c) } }
        )
        SettingToggleRow(
            title = "Reduced Motion Mode",
            subtitle = "Disables animated turns for accessibility & low power",
            checked = settings.reducedMotion,
            onCheckedChange = { c -> onUpdateSettings { it.copy(reducedMotion = c) } }
        )
        SettingToggleRow(
            title = "Keep Screen Awake",
            subtitle = "Prevents screen timeout while actively reading",
            checked = settings.keepScreenAwake,
            onCheckedChange = { c -> onUpdateSettings { it.copy(keepScreenAwake = c) } }
        )

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun TocAndAnnotationsSheetContent(
    toc: List<TocEntry>,
    currentChapterIndex: Int,
    bookmarks: List<BookmarkEntity>,
    highlights: List<HighlightEntity>,
    notes: List<BookNoteEntity>,
    onSelectToc: (TocEntry) -> Unit,
    onJumpBookmark: (BookmarkEntity) -> Unit,
    onDeleteBookmark: (BookmarkEntity) -> Unit,
    onJumpHighlight: (HighlightEntity) -> Unit,
    onDeleteHighlight: (HighlightEntity) -> Unit,
    onAddNote: (String, String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var tocFilter by remember { mutableStateOf("") }
    var newNoteTitle by remember { mutableStateOf("") }
    var newNoteBody by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 380.dp, max = 560.dp)
            .padding(horizontal = 16.dp)
    ) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Contents") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Marks (${bookmarks.size})") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Highlights") })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Notes") })
        }

        Spacer(Modifier.height(10.dp))

        when (selectedTab) {
            0 -> {
                OutlinedTextField(
                    value = tocFilter,
                    onValueChange = { tocFilter = it },
                    placeholder = { Text("Filter chapters…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                val filtered = toc.filter { tocFilter.isBlank() || it.title.contains(tocFilter, true) }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(filtered) { entry ->
                        val isCurrent = entry.index == currentChapterIndex
                        Surface(
                            color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectToc(entry) }
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    start = (12 + entry.level * 14).dp,
                                    end = 12.dp,
                                    top = 12.dp,
                                    bottom = 12.dp
                                ),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isCurrent) {
                                    Text("Reading", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                if (bookmarks.isEmpty()) {
                    Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                        Text("Tap the upper-right page corner to add a silk ribbon bookmark.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(bookmarks, key = { it.id }) { bm ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().clickable { onJumpBookmark(bm) }
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(bm.title, style = MaterialTheme.typography.titleSmall)
                                        if (bm.excerpt.isNotBlank()) {
                                            Text(bm.excerpt, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Text("${(bm.progression * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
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

            2 -> {
                if (highlights.isEmpty()) {
                    Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                        Text("Long-press any paragraph while reading to highlight it.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(highlights, key = { it.id }) { hl ->
                            val dotColor = Color(HighlightColorOption.fromId(hl.colorId).colorLong)
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().clickable { onJumpHighlight(hl) }
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                                    Box(Modifier.padding(top = 4.dp).size(10.dp).clip(CircleShape).background(dotColor))
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(hl.selectedText, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                        if (hl.note.isNotBlank()) {
                                            Text("Note: ${hl.note}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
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

            3 -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newNoteTitle,
                        onValueChange = { newNoteTitle = it },
                        label = { Text("Note Heading (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newNoteBody,
                        onValueChange = { newNoteBody = it },
                        label = { Text("Write a reflection or study note…") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (newNoteBody.isNotBlank()) {
                                onAddNote(newNoteTitle, newNoteBody)
                                newNoteTitle = ""
                                newNoteBody = ""
                            }
                        }
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Page Note")
                    }
                    HorizontalDivider()
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(notes, key = { it.id }) { n ->
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(n.title, style = MaterialTheme.typography.titleSmall)
                                    Text(n.content, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
fun InBookSearchSheetContent(
    results: List<BookSearchHit>,
    isPdf: Boolean,
    onSearch: (String, Boolean) -> Unit,
    onSelectHit: (BookSearchHit) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var caseSensitive by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 320.dp, max = 520.dp)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Search Inside Book", style = MaterialTheme.typography.headlineSmall)
        if (isPdf) {
            Text(
                "Full-text search currently indexes EPUB, TXT, and Markdown chapters. Native PdfRenderer renders fixed-layout pages as bitmaps.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        onSearch(it, caseSensitive)
                    },
                    placeholder = { Text("Search word or phrase…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = caseSensitive,
                    onCheckedChange = {
                        caseSensitive = it
                        onSearch(query, it)
                    }
                )
                Text("Case-sensitive match", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.weight(1f))
                Text("${results.size} matches", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(results) { hit ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().clickable { onSelectHit(hit) }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(hit.chapterTitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(3.dp))
                            Text(hit.excerpt, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReadAloudPlayerSheetContent(
    ttsState: TtsUiState,
    onPlayFromPage: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onPrevParagraph: () -> Unit,
    onNextParagraph: () -> Unit,
    onRateChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onSelectVoice: (String) -> Unit,
    onSleepTimerMinutes: (Int) -> Unit,
    onStopEndOfChapter: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Read Aloud (Text-to-Speech)", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Synthesized speech via Android Text-to-Speech voices.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (ttsState.errorMessage != null) {
            Text(ttsState.errorMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }

        // Now speaking preview box
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    ttsState.currentChapterTitle.ifBlank { "Ready to Read Aloud" },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    ttsState.currentParagraphPreview.ifBlank { "Tap Play to begin reading aloud from your current page." },
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
                if (ttsState.totalParagraphs > 0) {
                    Text(
                        "Paragraph ${ttsState.currentParagraphIndex + 1} of ${ttsState.totalParagraphs}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Transport Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPrevParagraph) {
                Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous paragraph", modifier = Modifier.size(32.dp))
            }
            Spacer(Modifier.width(12.dp))
            Button(
                onClick = {
                    when {
                        ttsState.isPlaying -> onPause()
                        ttsState.isPaused -> onResume()
                        else -> onPlayFromPage()
                    }
                },
                shape = CircleShape,
                modifier = Modifier.size(60.dp)
            ) {
                Icon(
                    imageVector = if (ttsState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (ttsState.isPlaying) "Pause" else "Play"
                )
            }
            Spacer(Modifier.width(12.dp))
            IconButton(onClick = onNextParagraph) {
                Icon(Icons.Filled.SkipNext, contentDescription = "Next paragraph", modifier = Modifier.size(32.dp))
            }
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = onStop) {
                Icon(Icons.Filled.Stop, contentDescription = "Stop")
            }
        }

        SettingSliderRow(
            label = "Narration Speed",
            valueLabel = String.format("%.2fx", ttsState.speechRate),
            value = ttsState.speechRate,
            range = 0.5f..2.2f,
            onChange = onRateChange
        )

        SettingSliderRow(
            label = "Voice Pitch",
            valueLabel = String.format("%.2f", ttsState.pitch),
            value = ttsState.pitch,
            range = 0.6f..1.5f,
            onChange = onPitchChange
        )

        // Sleep Timer
        Text(
            text = if (ttsState.sleepTimerRemainingSeconds > 0) {
                "Sleep Timer (${ttsState.sleepTimerRemainingSeconds / 60}m ${ttsState.sleepTimerRemainingSeconds % 60}s remaining)"
            } else if (ttsState.stopAtEndOfChapter) {
                "Sleep Timer (Stop at End of Chapter)"
            } else {
                "Sleep Timer"
            },
            style = MaterialTheme.typography.titleSmall
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0 to "Off", 5 to "5m", 10 to "10m", 15 to "15m", 30 to "30m", 45 to "45m", 60 to "60m").forEach { (mins, lbl) ->
                FilterChip(
                    selected = (mins == 0 && ttsState.sleepTimerRemainingSeconds == 0 && !ttsState.stopAtEndOfChapter),
                    onClick = { onSleepTimerMinutes(mins) },
                    label = { Text(lbl) }
                )
            }
            FilterChip(
                selected = ttsState.stopAtEndOfChapter,
                onClick = { onStopEndOfChapter(!ttsState.stopAtEndOfChapter) },
                label = { Text("End of Chapter") }
            )
        }

        // Offline vs Network Voices
        if (ttsState.availableVoices.isNotEmpty()) {
            Text("Installed Voices", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ttsState.availableVoices.take(12)) { voice ->
                    FilterChip(
                        selected = voice.name == ttsState.selectedVoiceName,
                        onClick = { onSelectVoice(voice.name) },
                        label = {
                            Text("${voice.localeLabel.take(18)} (${if (voice.isOffline) "Offline" else "Net"})")
                        }
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SettingSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(valueLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
