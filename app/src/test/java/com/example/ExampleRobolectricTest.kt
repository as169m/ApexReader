package com.example

import com.example.core.model.BookFormat
import com.example.core.model.PageTurnAnimationStyle
import com.example.core.model.ReaderThemes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleRobolectricTest {

    @Test
    fun `supported formats resolve accurately by extension and mime type`() {
        assertEquals(BookFormat.EPUB, BookFormat.fromExtensionOrMime("book.epub", null))
        assertEquals(BookFormat.PDF, BookFormat.fromExtensionOrMime("paper.PDF", "application/pdf"))
        assertEquals(BookFormat.TXT, BookFormat.fromExtensionOrMime("notes.txt", "text/plain"))
        assertEquals(BookFormat.MARKDOWN, BookFormat.fromExtensionOrMime("readme.md", null))
        assertNull(BookFormat.fromExtensionOrMime("archive.exe", "application/octet-stream"))
    }

    @Test
    fun `reader provides all 15 curated themes and animation styles`() {
        assertEquals(15, ReaderThemes.all.size)
        assertEquals("Kindle Cream", ReaderThemes.byId("kindle_cream").name)
        assertTrue(ReaderThemes.byId("midnight_amoled").isDark)
        assertTrue(PageTurnAnimationStyle.entries.size >= 8)
    }
}
