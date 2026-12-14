package com.example.engine.library

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.example.core.database.ApexRepository
import com.example.core.database.AuthorizedFolderEntity
import com.example.core.database.BookEntity
import com.example.core.model.BookFormat
import com.example.core.model.ImportMode
import com.example.engine.epub.EpubReadingEngine
import com.example.engine.pdf.PdfReadingEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

sealed class ImportResult {
    data class Success(val book: BookEntity) : ImportResult()
    data class Duplicate(val existing: BookEntity) : ImportResult()
    data class Failure(val reason: String) : ImportResult()
}

data class BatchImportSummary(
    val importedCount: Int,
    val duplicateCount: Int,
    val failedCount: Int,
    val importedBooks: List<BookEntity>
)

/**
 * Handles SAF single/multiple file import, recursive SAF folder discovery,
 * SHA-256 duplicate detection, copy vs reference storage, cover extraction,
 * and built-in EPUB 3 welcome guide generation.
 */
class BookImportEngine(
    private val context: Context,
    private val repository: ApexRepository
) {
    private val booksDir: File get() = File(context.filesDir, "books").apply { mkdirs() }
    private val coversDir: File get() = File(context.filesDir, "covers").apply { mkdirs() }

    suspend fun importUri(uri: Uri, mode: ImportMode): ImportResult = withContext(Dispatchers.IO) {
        runCatching {
            if (mode == ImportMode.REFERENCE) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }

            val (displayName, fileSize) = queryDisplayNameAndSize(uri)
            val mime = context.contentResolver.getType(uri)
            val format = BookFormat.fromExtensionOrMime(displayName, mime)
                ?: return@withContext ImportResult.Failure("Unsupported format: $displayName. Supported: PDF, EPUB, TXT, MD.")

            val hash = computeSha256FromUri(uri)
            if (hash.isNotBlank()) {
                repository.findDuplicateByHash(hash)?.let { existing ->
                    return@withContext ImportResult.Duplicate(existing)
                }
            }

            val finalFilePath: String
            val actualSize: Long
            val isLocalCopy = (mode == ImportMode.COPY)

            if (isLocalCopy) {
                val ext = format.extensions.first()
                val destFile = File(booksDir, "${UUID.randomUUID()}.$ext")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output)
                    }
                } ?: return@withContext ImportResult.Failure("Unable to read source file.")
                finalFilePath = destFile.absolutePath
                actualSize = destFile.length()
            } else {
                finalFilePath = uri.toString()
                actualSize = fileSize
            }

            val fallbackTitle = displayName.substringBeforeLast('.').replace('_', ' ').trim()
                .ifBlank { "Untitled ${format.label}" }
            val coverFile = File(coversDir, "cover_${UUID.randomUUID()}.jpg")

            val bookEntity = when (format) {
                BookFormat.EPUB -> {
                    val (meta, coverPath) = EpubReadingEngine.extractMetadataAndCover(
                        context = context,
                        filePath = finalFilePath,
                        isLocalCopy = isLocalCopy,
                        coverDestFile = coverFile
                    )
                    BookEntity(
                        title = meta.title.ifBlank { fallbackTitle },
                        subtitle = meta.subtitle,
                        author = meta.author,
                        publisher = meta.publisher,
                        publishedDate = meta.publishedDate,
                        language = meta.language,
                        isbn = meta.isbn,
                        description = meta.description,
                        subjects = meta.subjects,
                        format = format.name,
                        filePath = finalFilePath,
                        originalUri = uri.toString(),
                        isLocalCopy = isLocalCopy,
                        fileSizeBytes = actualSize,
                        sha256Hash = hash,
                        chapterCount = meta.chapterCount,
                        coverPath = coverPath
                    )
                }
                BookFormat.PDF -> {
                    val (pageCount, coverPath) = PdfReadingEngine.inspectAndExtractCover(
                        context = context,
                        filePath = finalFilePath,
                        isLocalCopy = isLocalCopy,
                        coverDestFile = coverFile
                    )
                    BookEntity(
                        title = fallbackTitle,
                        format = format.name,
                        filePath = finalFilePath,
                        originalUri = uri.toString(),
                        isLocalCopy = isLocalCopy,
                        fileSizeBytes = actualSize,
                        sha256Hash = hash,
                        pageCount = pageCount,
                        coverPath = coverPath
                    )
                }
                BookFormat.TXT, BookFormat.MARKDOWN -> {
                    BookEntity(
                        title = fallbackTitle,
                        format = format.name,
                        filePath = finalFilePath,
                        originalUri = uri.toString(),
                        isLocalCopy = isLocalCopy,
                        fileSizeBytes = actualSize,
                        sha256Hash = hash
                    )
                }
            }

            val id = repository.insertBook(bookEntity)
            ImportResult.Success(bookEntity.copy(id = id))
        }.getOrElse { err ->
            ImportResult.Failure(err.message ?: "Import failed")
        }
    }

    suspend fun importMultipleUris(uris: List<Uri>, mode: ImportMode): BatchImportSummary = withContext(Dispatchers.IO) {
        var imported = 0
        var dupes = 0
        var failed = 0
        val books = mutableListOf<BookEntity>()
        for (uri in uris) {
            when (val res = importUri(uri, mode)) {
                is ImportResult.Success -> {
                    imported++
                    books.add(res.book)
                }
                is ImportResult.Duplicate -> dupes++
                is ImportResult.Failure -> failed++
            }
        }
        BatchImportSummary(imported, dupes, failed, books)
    }

    /**
     * Authorizes a SAF directory tree and recursively discovers supported books.
     */
    suspend fun scanAuthorizedFolder(treeUri: Uri, mode: ImportMode): BatchImportSummary = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val discoveredUris = mutableListOf<Uri>()
        collectDocumentsRecursively(treeUri, rootDocId, discoveredUris, maxDepth = 4)

        val summary = importMultipleUris(discoveredUris, mode)
        val folderName = rootDocId.substringAfterLast(':').substringAfterLast('/').ifBlank { "Authorized Folder" }
        repository.saveAuthorizedFolder(
            AuthorizedFolderEntity(
                treeUri = treeUri.toString(),
                displayName = folderName,
                lastScannedAt = System.currentTimeMillis(),
                bookCount = discoveredUris.size
            )
        )
        summary
    }

    private fun collectDocumentsRecursively(
        treeUri: Uri,
        parentDocId: String,
        results: MutableList<Uri>,
        maxDepth: Int
    ) {
        if (maxDepth < 0 || results.size >= 200) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val docId = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: ""
                    val mime = cursor.getString(2) ?: ""
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        collectDocumentsRecursively(treeUri, docId, results, maxDepth - 1)
                    } else if (BookFormat.fromExtensionOrMime(name, mime) != null) {
                        results.add(DocumentsContract.buildDocumentUriUsingTree(treeUri, docId))
                    }
                }
            }
        }
    }

    /**
     * Generates a genuine, standards-compliant EPUB 3 publication on disk and imports it
     * via the real EPUB engine so users can immediately experience every reading feature.
     */
    suspend fun createAndImportWelcomeGuideEpub(): ImportResult = withContext(Dispatchers.IO) {
        val destFile = File(booksDir, "apex_reader_welcome_guide.epub")
        writeWelcomeGuideEpubFile(destFile)
        val hash = computeSha256FromFile(destFile)
        repository.findDuplicateByHash(hash)?.let { return@withContext ImportResult.Duplicate(it) }

        val (meta, _) = EpubReadingEngine.extractMetadataAndCover(
            context = context,
            filePath = destFile.absolutePath,
            isLocalCopy = true,
            coverDestFile = null
        )
        val entity = BookEntity(
            title = meta.title.ifBlank { "The Craft of Reading" },
            subtitle = "Apex Reader Edition & Typography Guide",
            author = meta.author.ifBlank { "Apex Reader Press" },
            publisher = meta.publisher.ifBlank { "Apex Reader" },
            publishedDate = "2026",
            language = "en",
            description = meta.description,
            subjects = "Reading, Typography, User Guide, Literature",
            format = BookFormat.EPUB.name,
            filePath = destFile.absolutePath,
            isLocalCopy = true,
            fileSizeBytes = destFile.length(),
            sha256Hash = hash,
            chapterCount = meta.chapterCount,
            coverStyleId = "classic"
        )
        val id = repository.insertBook(entity)
        ImportResult.Success(entity.copy(id = id))
    }

    private fun queryDisplayNameAndSize(uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "book"
        var size = 0L
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { c ->
                    if (c.moveToFirst()) {
                        c.getString(0)?.let { if (it.isNotBlank()) name = it }
                        size = c.getLong(1)
                    }
                }
        }
        return name to size
    }

    private fun computeSha256FromUri(uri: Uri): String = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        context.contentResolver.openInputStream(uri)?.use { input ->
            val buf = ByteArray(16384)
            var read = input.read(buf)
            while (read != -1) {
                digest.update(buf, 0, read)
                read = input.read(buf)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrDefault("")

    private fun computeSha256FromFile(file: File): String = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16384)
            var read = input.read(buf)
            while (read != -1) {
                digest.update(buf, 0, read)
                read = input.read(buf)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrDefault("")

    companion object {
        /**
         * Writes a real, standards-compliant EPUB 3 archive (mimetype + container.xml + OPF + NAV + 4 chapters).
         */
        fun writeWelcomeGuideEpubFile(targetFile: File) {
            targetFile.parentFile?.mkdirs()
            ZipOutputStream(FileOutputStream(targetFile)).use { zos ->
                // EPUB spec requires uncompressed mimetype as first entry
                val mimeBytes = "application/epub+zip".toByteArray(Charsets.UTF_8)
                val mimeEntry = ZipEntry("mimetype").apply {
                    method = ZipEntry.STORED
                    size = mimeBytes.size.toLong()
                    compressedSize = mimeBytes.size.toLong()
                    crc = CRC32().apply { update(mimeBytes) }.value
                }
                zos.putNextEntry(mimeEntry)
                zos.write(mimeBytes)
                zos.closeEntry()

                fun addEntry(path: String, content: String) {
                    zos.putNextEntry(ZipEntry(path))
                    zos.write(content.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }

                addEntry(
                    "META-INF/container.xml",
                    """<?xml version="1.0" encoding="UTF-8"?>
<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
  <rootfiles>
    <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
  </rootfiles>
</container>"""
                )

                addEntry(
                    "OEBPS/content.opf",
                    """<?xml version="1.0" encoding="UTF-8"?>
<package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="uid">
  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
    <dc:identifier id="uid">urn:uuid:apex-reader-craft-of-reading-v1</dc:identifier>
    <dc:title>The Craft of Deep Reading</dc:title>
    <dc:creator>Apex Reader Press</dc:creator>
    <dc:publisher>Apex Reader</dc:publisher>
    <dc:date>2026-01-15</dc:date>
    <dc:language>en</dc:language>
    <dc:description>An interactive EPUB 3 guide to physical-book page turning, fine editorial typography, annotation workflows, and serene offline reading in Apex Reader.</dc:description>
    <dc:subject>Literature</dc:subject>
    <dc:subject>Typography</dc:subject>
  </metadata>
  <manifest>
    <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>
    <item id="ch1" href="chapter1.xhtml" media-type="application/xhtml+xml"/>
    <item id="ch2" href="chapter2.xhtml" media-type="application/xhtml+xml"/>
    <item id="ch3" href="chapter3.xhtml" media-type="application/xhtml+xml"/>
    <item id="ch4" href="chapter4.xhtml" media-type="application/xhtml+xml"/>
  </manifest>
  <spine>
    <itemref idref="ch1"/>
    <itemref idref="ch2"/>
    <itemref idref="ch3"/>
    <itemref idref="ch4"/>
  </spine>
</package>"""
                )

                addEntry(
                    "OEBPS/nav.xhtml",
                    """<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">
<head><title>Table of Contents</title></head>
<body>
  <nav epub:type="toc">
    <ol>
      <li><a href="chapter1.xhtml">Chapter I: The Quiet Page</a></li>
      <li><a href="chapter2.xhtml">Chapter II: Typography &amp; Light</a></li>
      <li><a href="chapter3.xhtml">Chapter III: Notes, Marginalia &amp; Memory</a></li>
      <li><a href="chapter4.xhtml">Chapter IV: Technical Prose &amp; Listening</a></li>
    </ol>
  </nav>
</body>
</html>"""
                )

                addEntry(
                    "OEBPS/chapter1.xhtml",
                    """<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml"><head><title>Chapter I</title></head><body>
<h1>Chapter I: The Quiet Page</h1>
<p>A great book asks for nothing more than unhurried attention. Before notifications, feeds, and endless scrolling, the physical codex gave readers a serene frame: warm paper, balanced margins, crisp ink, and the tactile cadence of turning from one page to the next.</p>
<p>Try dragging gently from the lower-right corner of this page toward the left. Watch the paper lift and curl under your finger, revealing the reverse side of the sheet and the shadow cast onto the next page beneath. Release past the midpoint to complete the turn, or ease back to let the page settle smoothly into place.</p>
<blockquote>“A room without books is like a body without a soul.” — Marcus Tullius Cicero</blockquote>
<p>Every gesture in Apex Reader is crafted to respect your focus. Tap the center of the page whenever you wish to summon the reading toolbars, or tap the upper-right corner to drop a silk bookmark ribbon without interrupting your rhythm.</p>
<p>Because this book is a genuine EPUB 3 archive parsed from its XML package spine, changing your font size, line height, or margins dynamically reflows every paragraph while anchoring your exact character position so you never lose your place.</p>
</body></html>"""
                )

                addEntry(
                    "OEBPS/chapter2.xhtml",
                    """<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml"><head><title>Chapter II</title></head><body>
<h1>Chapter II: Typography &amp; Light</h1>
<p>Typography is the voice of the written word. A literary novel breathes effortlessly in Literata or Lora, long-form journalism shines in Merriweather, and late-night technical study benefits from crisp geometric forms or Atkinson Hyperlegible for effortless character distinction.</p>
<h2>Fifteen Curated Reading Surfaces</h2>
<p>Open the Theme &amp; Paper drawer from the bottom toolbar to explore fifteen carefully balanced reading themes—from Kindle Cream and Warm Sepia to Midnight AMOLED and Eye Comfort Amber. Adjust the subtle paper grain, inner binding shadow, and warm evening tint with instant live preview.</p>
<p>Prefer zero motion or conserving battery? Switch effortlessly between Realistic 3D Page Curl, Classic Book Flip, Horizontal Slide, Soft Crossfade, Continuous Scroll, or Instant Page Change.</p>
<blockquote>“Good typography is invisible; great typography makes you forget you are looking at a screen.”</blockquote>
<p>On tablets and landscape displays, open-book spread mode presents facing pages separated by a gentle center gutter shadow, echoing a classic hardcover resting on a library desk.</p>
</body></html>"""
                )

                addEntry(
                    "OEBPS/chapter3.xhtml",
                    """<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml"><head><title>Chapter III</title></head><body>
<h1>Chapter III: Notes, Marginalia &amp; Memory</h1>
<p>Active reading transforms passing impressions into lasting understanding. Long-press any paragraph on this page to highlight it in six editorial inks—Amber, Sage, Sky, Rose, Apricot, or Iris—or attach a personal reflection note.</p>
<h2>Building Your Vocabulary</h2>
<p>Encounter an unfamiliar word such as perspicacious, ephemeral, or palimpsest? Tap any paragraph's action menu to save vocabulary entries directly into your personal Flashcard deck for spaced review in the Notebook tab.</p>
<p>Every bookmark, highlight, reflection note, and reading journal entry is stored locally in your private Room SQLite database—never uploaded without your consent—and can be exported to Markdown, JSON, or an AES-256 encrypted backup archive at any time.</p>
</body></html>"""
                )

                addEntry(
                    "OEBPS/chapter4.xhtml",
                    """<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml"><head><title>Chapter IV</title></head><body>
<h1>Chapter IV: Technical Prose &amp; Listening</h1>
<p>Apex Reader preserves monospace formatting for programming books and reference manuals so indentation remains crystal clear:</p>
<pre>fun paginateChapter(blocks: List&lt;ReaderBlock&gt;, maxChars: Int): List&lt;Page&gt; {
    // Preserves semantic character offset across font-size changes
    return layoutEngine.reflow(blocks, maxChars)
}</pre>
<h2>Audiobook-Style Read Aloud</h2>
<p>Tap the Headphones icon in the bottom toolbar to listen using Android's offline Text-to-Speech voices. Adjust narration speed and pitch, step paragraph by paragraph, or set a gentle Sleep Timer for bedtime listening.</p>
<p>When you are ready to build your personal collection, tap Import Book on the Home or Library screen to bring in your own DRM-free PDF, EPUB, TXT, or Markdown books.</p>
</body></html>"""
                )
            }
        }
    }
}
