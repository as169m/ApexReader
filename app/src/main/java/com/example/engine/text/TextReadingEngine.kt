package com.example.engine.text

import android.content.Context
import android.net.Uri
import com.example.core.model.TocEntry
import com.example.engine.epub.EpubChapter
import com.example.engine.epub.EpubMetadata
import com.example.engine.epub.EpubPublication
import com.example.engine.epub.ReaderBlock
import com.example.engine.epub.ReaderBlockType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Plain-text and Markdown reading engine that detects headings/chapters
 * and structures content into the same reflowable block model used by EPUB.
 */
object TextReadingEngine {
    private const val MAX_TEXT_BYTES = 10 * 1024 * 1024 // 10 MB

    suspend fun loadTextPublication(
        context: Context,
        filePath: String,
        isLocalCopy: Boolean,
        fallbackTitle: String
    ): EpubPublication = withContext(Dispatchers.IO) {
        val raw = readText(context, filePath, isLocalCopy)
        parseTextContent(raw, fallbackTitle)
    }

    fun parseTextContent(raw: String, fallbackTitle: String): EpubPublication {
        val lines = raw.replace("\r\n", "\n").split('\n')
        val chapters = mutableListOf<EpubChapter>()
        var currentTitle = fallbackTitle
        val currentBlocks = mutableListOf<ReaderBlock>()
        var charCursor = 0
        val paragraphBuf = StringBuilder()
        var inCodeFence = false
        val codeBuf = StringBuilder()

        fun flushParagraph() {
            val text = paragraphBuf.toString().trim()
            if (text.isNotBlank()) {
                currentBlocks.add(ReaderBlock(ReaderBlockType.PARAGRAPH, text, charCursor))
                charCursor += text.length + 2
            }
            paragraphBuf.clear()
        }

        fun flushChapter() {
            flushParagraph()
            if (currentBlocks.isNotEmpty()) {
                val plain = currentBlocks.joinToString("\n\n") { it.text }
                chapters.add(
                    EpubChapter(
                        index = chapters.size,
                        href = "chapter_${chapters.size}",
                        title = currentTitle,
                        blocks = currentBlocks.toList(),
                        plainText = plain
                    )
                )
                currentBlocks.clear()
                charCursor = 0
            }
        }

        val chapterRegex = Regex("""^(chapter\s+\w+.*|part\s+\w+.*|#{1,2}\s+.+)$""", RegexOption.IGNORE_CASE)

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("```")) {
                flushParagraph()
                if (inCodeFence) {
                    val code = codeBuf.toString().trimEnd()
                    if (code.isNotBlank()) {
                        currentBlocks.add(ReaderBlock(ReaderBlockType.CODE, code, charCursor))
                        charCursor += code.length + 2
                    }
                    codeBuf.clear()
                    inCodeFence = false
                } else {
                    inCodeFence = true
                }
                continue
            }
            if (inCodeFence) {
                codeBuf.appendLine(line)
                continue
            }

            if (chapterRegex.matches(trimmed) && currentBlocks.size >= 2) {
                flushChapter()
                currentTitle = trimmed.removePrefix("##").removePrefix("#").trim()
                currentBlocks.add(ReaderBlock(ReaderBlockType.HEADING_1, currentTitle, charCursor))
                charCursor += currentTitle.length + 2
            } else if (trimmed.startsWith("# ")) {
                flushParagraph()
                val heading = trimmed.removePrefix("# ").trim()
                if (currentBlocks.isEmpty()) currentTitle = heading
                currentBlocks.add(ReaderBlock(ReaderBlockType.HEADING_1, heading, charCursor))
                charCursor += heading.length + 2
            } else if (trimmed.startsWith("## ") || trimmed.startsWith("### ")) {
                flushParagraph()
                val heading = trimmed.trimStart('#').trim()
                currentBlocks.add(ReaderBlock(ReaderBlockType.HEADING_2, heading, charCursor))
                charCursor += heading.length + 2
            } else if (trimmed.startsWith("> ")) {
                flushParagraph()
                val quote = trimmed.removePrefix("> ").trim()
                currentBlocks.add(ReaderBlock(ReaderBlockType.QUOTE, quote, charCursor))
                charCursor += quote.length + 2
            } else if (trimmed == "---" || trimmed == "***") {
                flushParagraph()
                currentBlocks.add(ReaderBlock(ReaderBlockType.DIVIDER, "—", charCursor))
                charCursor += 3
            } else if (trimmed.isEmpty()) {
                flushParagraph()
            } else {
                if (paragraphBuf.isNotEmpty()) paragraphBuf.append(' ')
                paragraphBuf.append(trimmed)
            }
        }
        flushChapter()

        if (chapters.isEmpty()) {
            chapters.add(
                EpubChapter(
                    index = 0,
                    href = "chapter_0",
                    title = fallbackTitle,
                    blocks = listOf(ReaderBlock(ReaderBlockType.PARAGRAPH, "(Empty document)", 0)),
                    plainText = "(Empty document)"
                )
            )
        }

        val toc = chapters.map {
            TocEntry(index = it.index, title = it.title, href = it.href, level = 0, pageIndex = it.index)
        }
        return EpubPublication(
            metadata = EpubMetadata(title = fallbackTitle, chapterCount = chapters.size),
            toc = toc,
            chapters = chapters,
            totalCharacters = chapters.sumOf { it.plainText.length }
        )
    }

    private fun readText(context: Context, filePath: String, isLocalCopy: Boolean): String {
        val stream = if (isLocalCopy && !filePath.startsWith("content://")) {
            File(filePath).inputStream()
        } else {
            context.contentResolver.openInputStream(Uri.parse(filePath))
                ?: throw IllegalStateException("Cannot open text document.")
        }
        return stream.use { input ->
            val bytes = input.readBytes()
            if (bytes.size > MAX_TEXT_BYTES) {
                String(bytes, 0, MAX_TEXT_BYTES, Charsets.UTF_8)
            } else {
                String(bytes, Charsets.UTF_8)
            }
        }
    }
}
