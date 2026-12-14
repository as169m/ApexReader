package com.example.engine.pagination

import com.example.core.model.ReaderSettings
import com.example.engine.epub.EpubPublication
import com.example.engine.epub.ReaderBlock
import com.example.engine.epub.ReaderBlockType
import kotlin.math.ceil
import kotlin.math.max

data class ReflowPage(
    val globalPageIndex: Int,
    val chapterIndex: Int,
    val chapterTitle: String,
    val pageInChapter: Int,
    val totalPagesInChapter: Int,
    val startCharOffset: Int,
    val endCharOffset: Int,
    val blocks: List<ReaderBlock>
)

/**
 * Reflowable EPUB/Text pagination engine that recalculates pages dynamically when
 * viewport dimensions, font size, line height, or margins change, while preserving
 * the user's exact semantic reading position (chapterIndex + charOffset).
 */
object ReaderPaginationEngine {

    fun paginate(
        publication: EpubPublication,
        viewportWidthDp: Float,
        viewportHeightDp: Float,
        settings: ReaderSettings
    ): List<ReflowPage> {
        val usableWidth = (viewportWidthDp - settings.marginHorizontalDp * 2f).coerceAtLeast(180f)
        val usableHeight = (viewportHeightDp - 110f).coerceAtLeast(220f) // Reserve top/footer breathing room

        val avgCharWidthDp = settings.fontSizeSp * (0.50f + settings.letterSpacingEm * 0.6f)
        val charsPerLine = max(20, (usableWidth / avgCharWidthDp).toInt())
        val lineHeightDp = settings.fontSizeSp * settings.lineHeightMultiplier
        val maxLinesPerPage = max(6, (usableHeight / lineHeightDp).toInt())
        val paraGapLines = (settings.paragraphSpacingDp / lineHeightDp).coerceAtLeast(0.4f)

        val allPages = mutableListOf<ReflowPage>()

        for (chapter in publication.chapters) {
            val chapterPages = mutableListOf<MutableList<ReaderBlock>>()
            var currentBlocks = mutableListOf<ReaderBlock>()
            var usedLines = 0f

            fun flushPage() {
                if (currentBlocks.isNotEmpty()) {
                    chapterPages.add(currentBlocks)
                    currentBlocks = mutableListOf()
                    usedLines = 0f
                }
            }

            for (block in chapter.blocks) {
                val blockLineScale = when (block.type) {
                    ReaderBlockType.HEADING_1 -> 1.45f
                    ReaderBlockType.HEADING_2 -> 1.25f
                    ReaderBlockType.CODE -> 0.92f
                    ReaderBlockType.DIVIDER -> 1.0f
                    else -> 1.0f
                }
                val effectiveCharsPerLine = max(14, (charsPerLine / blockLineScale).toInt())

                if (block.type == ReaderBlockType.DIVIDER) {
                    if (usedLines + 1.5f > maxLinesPerPage) flushPage()
                    currentBlocks.add(block)
                    usedLines += 1.5f
                    continue
                }

                // Split oversized paragraphs cleanly on word boundaries across pages
                var remaining = block.text
                var offset = block.startCharOffset
                while (remaining.isNotEmpty()) {
                    val neededLines = estimateLines(remaining, effectiveCharsPerLine) * blockLineScale + paraGapLines
                    val availableLines = maxLinesPerPage - usedLines

                    if (neededLines <= availableLines || (currentBlocks.isEmpty() && neededLines <= maxLinesPerPage)) {
                        currentBlocks.add(ReaderBlock(block.type, remaining, offset))
                        usedLines += neededLines
                        remaining = ""
                    } else if (availableLines < 2.4f && currentBlocks.isNotEmpty()) {
                        flushPage()
                    } else {
                        val fitLines = max(2, ((availableLines - paraGapLines) / blockLineScale).toInt())
                        val maxChars = (fitLines * effectiveCharsPerLine).coerceAtLeast(40)
                        val splitAt = findWordBoundarySplit(remaining, maxChars)
                        val head = remaining.substring(0, splitAt).trimEnd()
                        val tail = remaining.substring(splitAt).trimStart()
                        if (head.isNotBlank()) {
                            currentBlocks.add(ReaderBlock(block.type, head, offset))
                        }
                        flushPage()
                        offset += splitAt
                        remaining = tail
                    }
                }
            }
            flushPage()

            if (chapterPages.isEmpty()) {
                chapterPages.add(mutableListOf(ReaderBlock(ReaderBlockType.PARAGRAPH, "", 0)))
            }

            val totalInChapter = chapterPages.size
            chapterPages.forEachIndexed { pageInCh, blocks ->
                val startOffset = blocks.firstOrNull()?.startCharOffset ?: 0
                val lastBlock = blocks.lastOrNull()
                val endOffset = if (lastBlock != null) lastBlock.startCharOffset + lastBlock.text.length else startOffset
                allPages.add(
                    ReflowPage(
                        globalPageIndex = allPages.size,
                        chapterIndex = chapter.index,
                        chapterTitle = chapter.title,
                        pageInChapter = pageInCh,
                        totalPagesInChapter = totalInChapter,
                        startCharOffset = startOffset,
                        endCharOffset = endOffset,
                        blocks = blocks
                    )
                )
            }
        }
        return allPages
    }

    /**
     * Resolves a semantic reading location (chapterIndex + charOffset) back to the matching
     * ReflowPage after font size, margin, or orientation changes.
     */
    fun findPageForSemanticLocation(
        pages: List<ReflowPage>,
        chapterIndex: Int,
        charOffset: Int
    ): Int {
        if (pages.isEmpty()) return 0
        val chapterPages = pages.filter { it.chapterIndex == chapterIndex }
        if (chapterPages.isEmpty()) {
            return pages.indexOfFirst { it.chapterIndex >= chapterIndex }.coerceAtLeast(0)
        }
        val exact = chapterPages.firstOrNull { charOffset in it.startCharOffset..it.endCharOffset }
            ?: chapterPages.lastOrNull { it.startCharOffset <= charOffset }
            ?: chapterPages.first()
        return exact.globalPageIndex
    }

    private fun estimateLines(text: String, charsPerLine: Int): Float {
        if (text.isEmpty()) return 1f
        var lines = 0
        for (segment in text.split('\n')) {
            lines += max(1, ceil(segment.length.toDouble() / charsPerLine.toDouble()).toInt())
        }
        return lines.toFloat()
    }

    private fun findWordBoundarySplit(text: String, maxChars: Int): Int {
        if (text.length <= maxChars) return text.length
        val window = text.substring(0, maxChars)
        val lastSpace = window.lastIndexOf(' ')
        val lastNewline = window.lastIndexOf('\n')
        val candidate = max(lastSpace, lastNewline)
        return if (candidate > maxChars / 2) candidate else maxChars
    }
}
