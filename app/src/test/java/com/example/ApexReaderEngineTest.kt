package com.example

import com.example.core.database.BookEntity
import com.example.core.database.BookmarkEntity
import com.example.core.database.HighlightEntity
import com.example.core.database.ReadingSessionEntity
import com.example.core.model.ReaderSettings
import com.example.engine.backup.BackupEngine
import com.example.engine.epub.EpubReadingEngine
import com.example.engine.library.BookImportEngine
import com.example.engine.pagination.ReaderPaginationEngine
import com.example.engine.statistics.ReadingStatisticsEngine
import com.example.engine.text.TextReadingEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.TimeUnit

class ApexReaderEngineTest {

    @Test
    fun `epub zip path traversal protection rejects malicious entries`() {
        assertTrue(EpubReadingEngine.isSafeZipEntryPath("OEBPS/chapter1.xhtml"))
        assertTrue(EpubReadingEngine.isSafeZipEntryPath("META-INF/container.xml"))
        assertFalse(EpubReadingEngine.isSafeZipEntryPath("../etc/passwd"))
        assertFalse(EpubReadingEngine.isSafeZipEntryPath("OEBPS/../../secret.txt"))
        assertFalse(EpubReadingEngine.isSafeZipEntryPath("/absolute/path.xhtml"))
        assertFalse(EpubReadingEngine.isSafeZipEntryPath("bad\u0000entry.xml"))
    }

    @Test
    fun `epub 3 welcome guide parses metadata, spine order, toc, and strips scripts`() {
        val tempFile = File.createTempFile("apex_test_guide", ".epub")
        try {
            BookImportEngine.writeWelcomeGuideEpubFile(tempFile)
            val pub = EpubReadingEngine.parsePublicationFromBytes(tempFile.readBytes())

            assertEquals("The Craft of Deep Reading", pub.metadata.title)
            assertEquals("Apex Reader Press", pub.metadata.author)
            assertEquals(4, pub.chapters.size)
            assertEquals(4, pub.toc.size)
            assertTrue(pub.chapters[0].title.contains("Chapter I"))
            assertTrue(pub.chapters[3].title.contains("Chapter IV"))

            val hits = EpubReadingEngine.searchPublication(pub, "perspicacious")
            assertEquals(1, hits.size)
            assertEquals(2, hits[0].chapterIndex)

            val stripped = EpubReadingEngine.parseXhtmlToBlocks(
                "<html><body><script>alert('xss')</script><p>Safe prose</p></body></html>"
            )
            assertEquals(1, stripped.size)
            assertEquals("Safe prose", stripped[0].text)
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun `reflowable pagination preserves semantic position after font size change`() {
        val tempFile = File.createTempFile("apex_test_paginate", ".epub")
        try {
            BookImportEngine.writeWelcomeGuideEpubFile(tempFile)
            val pub = EpubReadingEngine.parsePublicationFromBytes(tempFile.readBytes())

            val smallPages = ReaderPaginationEngine.paginate(
                pub, 380f, 680f, ReaderSettings(fontSizeSp = 14f)
            )
            val largePages = ReaderPaginationEngine.paginate(
                pub, 380f, 680f, ReaderSettings(fontSizeSp = 24f)
            )
            assertTrue("Larger font should generate more or equal pages", largePages.size >= smallPages.size)

            val anchorPage = smallPages[smallPages.size / 2]
            val restoredIdx = ReaderPaginationEngine.findPageForSemanticLocation(
                largePages,
                anchorPage.chapterIndex,
                anchorPage.startCharOffset
            )
            assertEquals(anchorPage.chapterIndex, largePages[restoredIdx].chapterIndex)
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun `markdown text engine detects headings and code blocks`() {
        val pub = TextReadingEngine.parseTextContent(
            """
            # Prologue
            Opening narrative paragraph.

            ```kotlin
            val x = 42
            ```

            ## Chapter Two
            Second section content.
            """.trimIndent(),
            "Fallback"
        )
        assertTrue(pub.chapters.isNotEmpty())
        assertTrue(pub.chapters.flatMap { it.blocks }.any { it.text.contains("val x = 42") })
    }

    @Test
    fun `aes 256 gcm encryption round-trips and rejects wrong passphrase`() {
        val secretPayload = """{"book":"Dune","progression":0.42}""".toByteArray(Charsets.UTF_8)
        val encrypted = BackupEngine.encryptRawBytes(secretPayload, "StrongPass2026!")
        val decrypted = BackupEngine.decryptRawBytes(encrypted, "StrongPass2026!")
        assertEquals(String(secretPayload, Charsets.UTF_8), String(decrypted, Charsets.UTF_8))

        var failedWithWrongKey = false
        try {
            BackupEngine.decryptRawBytes(encrypted, "WrongPass!")
        } catch (_: Exception) {
            failedWithWrongKey = true
        }
        assertTrue("Decryption must fail with an invalid passphrase", failedWithWrongKey)
    }

    @Test
    fun `notebook markdown export includes highlights and bookmarks`() {
        val md = BackupEngine.exportNotebookMarkdown(
            bookmarks = listOf(BookmarkEntity(bookId = 1, bookTitle = "Meditations", title = "Book IV", progression = 0.25f)),
            highlights = listOf(HighlightEntity(bookId = 1, bookTitle = "Meditations", chapterTitle = "Book IV", selectedText = "The impediment to action advances action.")),
            notes = emptyList(),
            vocabulary = emptyList()
        )
        assertTrue(md.contains("Meditations"))
        assertTrue(md.contains("The impediment to action advances action."))
        assertTrue(md.contains("25%"))
    }

    @Test
    fun `reading statistics computes accurate streaks and minutes from real sessions`() {
        val now = System.currentTimeMillis()
        val dayMs = TimeUnit.DAYS.toMillis(1)
        val sessions = listOf(
            ReadingSessionEntity(bookId = 1, startedAt = now - 60_000L, endedAt = now, activeDurationSeconds = 1200L),
            ReadingSessionEntity(bookId = 1, startedAt = now - dayMs, endedAt = now - dayMs + 600_000L, activeDurationSeconds = 900L),
            ReadingSessionEntity(bookId = 1, startedAt = now - 2 * dayMs, endedAt = now - 2 * dayMs + 600_000L, activeDurationSeconds = 600L)
        )
        val books = listOf(
            BookEntity(id = 1, title = "Book A", format = "EPUB", filePath = "", progress = 1.0f, completedAt = now)
        )
        val summary = ReadingStatisticsEngine.compute(books, sessions, vocabularyCount = 5, nowMillis = now)

        assertEquals(20, summary.todayMinutes)
        assertEquals(45, summary.weekMinutes)
        assertEquals(3, summary.currentStreakDays)
        assertEquals(3, summary.longestStreakDays)
        assertEquals(1, summary.booksCompleted)
    }
}
