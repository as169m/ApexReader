package com.example.ui.reader

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.database.HighlightEntity
import com.example.core.model.HighlightColorOption
import com.example.core.model.HighlightStyle
import com.example.core.model.ReaderSettings
import com.example.core.model.ReaderTextAlignment
import com.example.core.model.ReaderThemePreset
import com.example.engine.epub.ReaderBlock
import com.example.engine.epub.ReaderBlockType
import com.example.engine.pagination.ReflowPage
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ReaderFontOption
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Physical book page surface supporting paper grain, inner binding gutter shadow,
 * stacked-page edge illusion, silk bookmark ribbon, and reflowable EPUB/Text content.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReflowableBookPageSurface(
    page: ReflowPage,
    totalPages: Int,
    bookTitle: String,
    theme: ReaderThemePreset,
    settings: ReaderSettings,
    isBookmarked: Boolean,
    pageHighlights: List<HighlightEntity>,
    estimatedMinutesRemaining: Int,
    onBlockLongPress: (ReaderBlock) -> Unit,
    modifier: Modifier = Modifier
) {
    val fontOption = ReaderFontOption.fromId(settings.fontId)
    val textAlign = when (ReaderTextAlignment.fromId(settings.textAlignmentId)) {
        ReaderTextAlignment.START -> TextAlign.Start
        ReaderTextAlignment.JUSTIFY -> TextAlign.Justify
        ReaderTextAlignment.CENTER -> TextAlign.Center
    }
    val clipboard = LocalClipboardManager.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(theme.paperColor)
    ) {
        // Subtle tactile paper texture + binding spine shadow + stacked right edges
        PhysicalPaperChrome(
            theme = theme,
            paperTextureEnabled = settings.paperTextureEnabled && theme.hasPaperGrain,
            bindingShadowEnabled = settings.bindingShadowEnabled,
            stackedEdgesEnabled = settings.stackedEdgesEnabled
        )

        // Silk Ribbon Bookmark indicator in upper-right corner
        if (isBookmarked) {
            SilkBookmarkRibbon(
                color = Color(0xFFC83E3B),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 24.dp)
            )
        }

        // Main editorial page column
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(
                    start = settings.marginHorizontalDp.dp,
                    end = (settings.marginHorizontalDp + if (settings.stackedEdgesEnabled) 6 else 0).dp,
                    top = 14.dp,
                    bottom = 14.dp
                )
        ) {
            // Quiet running header
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = page.chapterTitle.ifBlank { bookTitle },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = fontOption.family,
                        letterSpacing = 0.4.sp
                    ),
                    color = theme.secondaryTextColor.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (settings.showClockAndBattery) {
                    val clockText = remember(page.globalPageIndex) {
                        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = clockText,
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.secondaryTextColor.copy(alpha = 0.7f)
                    )
                }
            }

            // Reflowed chapter blocks
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(settings.paragraphSpacingDp.dp)
            ) {
                page.blocks.forEach { block ->
                    val matchingHighlight = pageHighlights.firstOrNull { hl ->
                        hl.chapterIndex == page.chapterIndex &&
                            (block.text.contains(hl.selectedText.take(28), ignoreCase = true) ||
                                hl.startCharOffset in block.startCharOffset..(block.startCharOffset + block.text.length))
                    }
                    val hlColor = matchingHighlight?.let { Color(HighlightColorOption.fromId(it.colorId).colorLong) }
                    val hlStyle = matchingHighlight?.let { HighlightStyle.fromId(it.styleId) }

                    when (block.type) {
                        ReaderBlockType.HEADING_1 -> {
                            Text(
                                text = block.text,
                                fontFamily = fontOption.family,
                                fontSize = (settings.fontSizeSp * 1.42f).sp,
                                lineHeight = (settings.fontSizeSp * 1.42f * 1.25f).sp,
                                fontWeight = FontWeight.Bold,
                                color = theme.textColor,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 4.dp)
                                    .combinedClickable(onClick = {}, onLongClick = { onBlockLongPress(block) })
                            )
                        }

                        ReaderBlockType.HEADING_2 -> {
                            Text(
                                text = block.text,
                                fontFamily = fontOption.family,
                                fontSize = (settings.fontSizeSp * 1.18f).sp,
                                lineHeight = (settings.fontSizeSp * 1.18f * 1.3f).sp,
                                fontWeight = FontWeight.SemiBold,
                                color = theme.textColor.copy(alpha = 0.94f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                                    .combinedClickable(onClick = {}, onLongClick = { onBlockLongPress(block) })
                            )
                        }

                        ReaderBlockType.QUOTE -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(onClick = {}, onLongClick = { onBlockLongPress(block) })
                                    .padding(vertical = 2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(theme.linkColor.copy(alpha = 0.7f))
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = block.text,
                                    fontFamily = fontOption.family,
                                    fontSize = (settings.fontSizeSp * 0.96f).sp,
                                    lineHeight = (settings.fontSizeSp * settings.lineHeightMultiplier).sp,
                                    fontStyle = FontStyle.Italic,
                                    color = theme.textColor.copy(alpha = 0.88f)
                                )
                            }
                        }

                        ReaderBlockType.CODE -> {
                            Surface(
                                color = if (theme.isDark) Color(0xFF14161B) else Color(0xFFEBE5D8),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(0.75.dp, theme.secondaryTextColor.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                            ) {
                                Box(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = block.text,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = (settings.fontSizeSp * 0.76f).coerceIn(11f, 16f).sp,
                                        lineHeight = (settings.fontSizeSp * 1.12f).sp,
                                        color = theme.textColor,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(end = 28.dp)
                                    )
                                    IconButton(
                                        onClick = { clipboard.setText(AnnotatedString(block.text)) },
                                        modifier = Modifier.align(Alignment.TopEnd).size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.ContentCopy,
                                            contentDescription = "Copy code",
                                            tint = theme.secondaryTextColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        ReaderBlockType.DIVIDER -> {
                            HorizontalDivider(
                                color = theme.secondaryTextColor.copy(alpha = 0.3f),
                                modifier = Modifier.padding(horizontal = 48.dp, vertical = 6.dp)
                            )
                        }

                        ReaderBlockType.PARAGRAPH -> {
                            val bgTint = if (hlColor != null && hlStyle == HighlightStyle.BACKGROUND) {
                                hlColor.copy(alpha = if (theme.isDark) 0.30f else 0.45f)
                            } else Color.Transparent

                            val decoration = when (hlStyle) {
                                HighlightStyle.UNDERLINE, HighlightStyle.COLORED_UNDERLINE -> TextDecoration.Underline
                                HighlightStyle.STRIKETHROUGH -> TextDecoration.LineThrough
                                else -> TextDecoration.None
                            }

                            Text(
                                text = block.text,
                                fontFamily = fontOption.family,
                                fontSize = settings.fontSizeSp.sp,
                                lineHeight = (settings.fontSizeSp * settings.lineHeightMultiplier).sp,
                                letterSpacing = settings.letterSpacingEm.sp,
                                textAlign = textAlign,
                                textDecoration = decoration,
                                color = theme.textColor,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(bgTint)
                                    .combinedClickable(
                                        onClick = {},
                                        onLongClick = { onBlockLongPress(block) }
                                    )
                                    .padding(horizontal = if (bgTint != Color.Transparent) 4.dp else 0.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            // Quiet Reading Footer
            if (settings.showReadingFooter) {
                val pct = if (totalPages <= 1) 100 else ((page.globalPageIndex.toFloat() / (totalPages - 1).toFloat()) * 100).toInt()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Screen ${page.globalPageIndex + 1} of $totalPages",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.secondaryTextColor.copy(alpha = 0.8f)
                    )
                    Text(
                        text = if (estimatedMinutesRemaining > 0) "Est. ${estimatedMinutesRemaining}m left · $pct%" else "$pct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.secondaryTextColor.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}

/**
 * Native PDF Page Surface with lazy rendering, pinch-to-zoom, double-tap zoom, pan while zoomed,
 * and non-destructive visual paper/night render filter.
 */
@Composable
fun PdfBookPageSurface(
    pageIndex: Int,
    totalPages: Int,
    theme: ReaderThemePreset,
    settings: ReaderSettings,
    isBookmarked: Boolean,
    renderPage: suspend (Int, Int) -> Bitmap?,
    onZoomStateChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var bitmap by remember(pageIndex) { mutableStateOf<Bitmap?>(null) }
    var scale by remember(pageIndex) { mutableFloatStateOf(1f) }
    var panOffset by remember(pageIndex) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(scale) {
        onZoomStateChanged(scale > 1.05f)
    }

    LaunchedEffect(pageIndex) {
        val targetWidth = with(density) { 420.dp.toPx().toInt() }.coerceIn(720, 1440)
        bitmap = renderPage(pageIndex, targetWidth)
    }

    val pdfColorFilter = remember(theme) {
        when {
            theme.pdfInvert -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        -0.88f, 0f, 0f, 0f, 235f,
                        0f, -0.88f, 0f, 0f, 230f,
                        0f, 0f, -0.88f, 0f, 220f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
            theme.id == "kindle_cream" || theme.id == "warm_sepia" || theme.id == "vintage_paper" -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        0.97f, 0f, 0f, 0f, 0f,
                        0f, 0.93f, 0f, 0f, 0f,
                        0f, 0f, 0.85f, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
            else -> null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(theme.paperColor)
            .pointerInput(pageIndex) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.05f) {
                            scale = 1f
                            panOffset = Offset.Zero
                        } else {
                            scale = 2.1f
                        }
                    }
                )
            }
            .pointerInput(pageIndex) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 3.5f)
                    scale = newScale
                    if (newScale > 1.05f) {
                        val maxPanX = size.width * (newScale - 1f) * 0.5f
                        val maxPanY = size.height * (newScale - 1f) * 0.5f
                        panOffset = Offset(
                            x = (panOffset.x + pan.x).coerceIn(-maxPanX, maxPanX),
                            y = (panOffset.y + pan.y).coerceIn(-maxPanY, maxPanY)
                        )
                    } else {
                        panOffset = Offset.Zero
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (isBookmarked) {
            SilkBookmarkRibbon(
                color = Color(0xFFC83E3B),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 24.dp)
            )
        }

        val currentBmp = bitmap
        if (currentBmp != null && !currentBmp.isRecycled) {
            Image(
                bitmap = currentBmp.asImageBitmap(),
                contentDescription = "PDF Page ${pageIndex + 1}",
                contentScale = ContentScale.Fit,
                colorFilter = pdfColorFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 28.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = panOffset.x
                        translationY = panOffset.y
                    }
            )
        } else {
            CircularProgressIndicator(color = theme.linkColor)
        }

        if (settings.showReadingFooter) {
            Text(
                text = "Page ${pageIndex + 1} of $totalPages" + if (scale > 1.05f) " · ${(scale * 100).toInt()}% (Double-tap to reset)" else "",
                style = MaterialTheme.typography.labelSmall,
                color = theme.secondaryTextColor,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
            )
        }
    }
}

@Composable
private fun PhysicalPaperChrome(
    theme: ReaderThemePreset,
    paperTextureEnabled: Boolean,
    bindingShadowEnabled: Boolean,
    stackedEdgesEnabled: Boolean
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        // Subtle deterministic warm paper grain flecks
        if (paperTextureEnabled) {
            val dotColor = if (theme.isDark) Color.White.copy(alpha = 0.02f) else Color(0xFF6B5335).copy(alpha = 0.035f)
            var seed = 42L
            for (i in 0 until 260) {
                seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
                val x = (seed % 1000) / 1000f * size.width
                seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
                val y = (seed % 1000) / 1000f * size.height
                drawCircle(color = dotColor, radius = 1.4f, center = Offset(x, y))
            }
        }

        // Left inner book-binding gutter shadow
        if (bindingShadowEnabled) {
            val gutterW = 20.dp.toPx()
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = if (theme.isDark) 0.45f else 0.13f),
                        Color.Black.copy(alpha = if (theme.isDark) 0.14f else 0.04f),
                        Color.Transparent
                    ),
                    startX = 0f,
                    endX = gutterW
                ),
                size = androidx.compose.ui.geometry.Size(gutterW, size.height)
            )
        }

        // Right stacked-page edges illusion
        if (stackedEdgesEnabled) {
            val edgeInk = if (theme.isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.09f)
            for (i in 1..4) {
                val x = size.width - (i * 2.2f).dp.toPx()
                drawLine(
                    color = edgeInk,
                    start = Offset(x, 12.dp.toPx()),
                    end = Offset(x, size.height - 12.dp.toPx()),
                    strokeWidth = 1f
                )
            }
        }
    }
}

@Composable
private fun SilkBookmarkRibbon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.width(24.dp).height(46.dp)) {
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width, size.height)
            lineTo(size.width * 0.5f, size.height - 10.dp.toPx())
            lineTo(0f, size.height)
            close()
        }
        drawPath(path = path, color = color)
    }
}
