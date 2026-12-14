package com.example.engine.epub

import android.content.Context
import android.net.Uri
import com.example.core.model.BookSearchHit
import com.example.core.model.TocEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

enum class ReaderBlockType {
    HEADING_1,
    HEADING_2,
    PARAGRAPH,
    QUOTE,
    CODE,
    DIVIDER
}

data class ReaderBlock(
    val type: ReaderBlockType,
    val text: String,
    val startCharOffset: Int
)

data class EpubChapter(
    val index: Int,
    val href: String,
    val title: String,
    val blocks: List<ReaderBlock>,
    val plainText: String
)

data class EpubMetadata(
    val title: String = "",
    val subtitle: String = "",
    val author: String = "",
    val publisher: String = "",
    val publishedDate: String = "",
    val language: String = "",
    val isbn: String = "",
    val description: String = "",
    val subjects: String = "",
    val coverHref: String = "",
    val chapterCount: Int = 0
)

data class EpubPublication(
    val metadata: EpubMetadata,
    val toc: List<TocEntry>,
    val chapters: List<EpubChapter>,
    val totalCharacters: Int
)

/**
 * Security-hardened EPUB 2 & EPUB 3 parser and reading engine.
 * Protects against ZIP path traversal, ZIP bombs, XXE, and embedded scripts.
 */
object EpubReadingEngine {
    private const val MAX_ENTRY_BYTES = 12L * 1024L * 1024L // 12 MB per entry
    private const val MAX_TOTAL_BYTES = 96L * 1024L * 1024L // 96 MB total uncompressed
    private const val MAX_ENTRIES = 2000

    /**
     * Validates a ZIP entry name against path traversal attacks.
     */
    fun isSafeZipEntryPath(entryName: String): Boolean {
        if (entryName.isBlank()) return false
        val normalized = entryName.replace('\\', '/')
        if (normalized.startsWith("/")) return false
        if (normalized.contains('\u0000')) return false
        val parts = normalized.split('/')
        var depth = 0
        for (part in parts) {
            when (part) {
                "", "." -> Unit
                ".." -> {
                    depth--
                    if (depth < 0) return false
                }
                else -> depth++
            }
        }
        return true
    }

    fun resolveRelativePath(baseDir: String, relativeHref: String): String {
        val cleanHref = relativeHref.substringBefore('#').substringBefore('?')
        val combined = if (baseDir.isBlank()) cleanHref else "$baseDir/$cleanHref"
        val segments = mutableListOf<String>()
        for (part in combined.replace('\\', '/').split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> if (segments.isNotEmpty()) segments.removeAt(segments.lastIndex)
                else -> segments.add(part)
            }
        }
        return segments.joinToString("/")
    }

    private fun readZipEntriesSafely(inputStream: InputStream): Map<String, ByteArray> {
        val entries = LinkedHashMap<String, ByteArray>()
        var totalBytes = 0L
        var count = 0
        ZipInputStream(inputStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                count++
                if (count > MAX_ENTRIES) {
                    throw SecurityException("EPUB archive exceeds safe entry limit ($MAX_ENTRIES).")
                }
                val name = entry.name
                if (!isSafeZipEntryPath(name)) {
                    throw SecurityException("Unsafe path detected in EPUB archive: $name")
                }
                if (!entry.isDirectory) {
                    val baos = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    var entryTotal = 0L
                    var read = zis.read(buffer)
                    while (read != -1) {
                        entryTotal += read
                        totalBytes += read
                        if (entryTotal > MAX_ENTRY_BYTES || totalBytes > MAX_TOTAL_BYTES) {
                            throw SecurityException("EPUB archive exceeds safe decompression size.")
                        }
                        baos.write(buffer, 0, read)
                        read = zis.read(buffer)
                    }
                    entries[name.replace('\\', '/')] = baos.toByteArray()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return entries
    }

    suspend fun extractMetadataAndCover(
        context: Context,
        filePath: String,
        isLocalCopy: Boolean,
        coverDestFile: File?
    ): Pair<EpubMetadata, String> = withContext(Dispatchers.IO) {
        val stream = openStream(context, filePath, isLocalCopy)
            ?: return@withContext (EpubMetadata() to "")
        val entries = stream.use { readZipEntriesSafely(it) }
        val opfPath = parseContainerOpfPath(entries["META-INF/container.xml"])
            ?: entries.keys.firstOrNull { it.endsWith(".opf", ignoreCase = true) }
            ?: return@withContext (EpubMetadata() to "")
        val opfDir = opfPath.substringBeforeLast('/', "")
        val parsedOpf = parseOpf(entries[opfPath] ?: return@withContext (EpubMetadata() to ""), opfDir)

        var savedCoverPath = ""
        if (coverDestFile != null && parsedOpf.metadata.coverHref.isNotBlank()) {
            val coverBytes = findEntryCaseInsensitive(entries, parsedOpf.metadata.coverHref)
            if (coverBytes != null && coverBytes.isNotEmpty()) {
                coverDestFile.parentFile?.mkdirs()
                FileOutputStream(coverDestFile).use { it.write(coverBytes) }
                savedCoverPath = coverDestFile.absolutePath
            }
        }

        parsedOpf.metadata.copy(chapterCount = parsedOpf.spineHrefs.size) to savedCoverPath
    }

    suspend fun loadPublication(
        context: Context,
        filePath: String,
        isLocalCopy: Boolean
    ): EpubPublication = withContext(Dispatchers.IO) {
        val stream = openStream(context, filePath, isLocalCopy)
            ?: throw IllegalStateException("Unable to open EPUB publication.")
        val entries = stream.use { readZipEntriesSafely(it) }
        parsePublicationFromEntries(entries)
    }

    fun parsePublicationFromBytes(epubBytes: ByteArray): EpubPublication {
        val entries = readZipEntriesSafely(ByteArrayInputStream(epubBytes))
        return parsePublicationFromEntries(entries)
    }

    private fun parsePublicationFromEntries(entries: Map<String, ByteArray>): EpubPublication {
        val opfPath = parseContainerOpfPath(entries["META-INF/container.xml"])
            ?: entries.keys.firstOrNull { it.endsWith(".opf", ignoreCase = true) }
            ?: throw IllegalArgumentException("Invalid EPUB: missing OPF package file.")

        val opfDir = opfPath.substringBeforeLast('/', "")
        val opfBytes = findEntryCaseInsensitive(entries, opfPath)
            ?: throw IllegalArgumentException("Invalid EPUB: unreadable OPF package.")
        val opf = parseOpf(opfBytes, opfDir)

        // Parse Table of Contents from EPUB 3 Nav or EPUB 2 NCX
        val tocTitleByHref = LinkedHashMap<String, String>()
        val rawToc = mutableListOf<TocEntry>()

        if (opf.navHref.isNotBlank()) {
            val navBytes = findEntryCaseInsensitive(entries, opf.navHref)
            if (navBytes != null) {
                val navDir = opf.navHref.substringBeforeLast('/', "")
                val navItems = parseEpub3Nav(navBytes, navDir)
                rawToc.addAll(navItems)
                navItems.forEach { tocTitleByHref[it.href] = it.title }
            }
        }
        if (rawToc.isEmpty() && opf.ncxHref.isNotBlank()) {
            val ncxBytes = findEntryCaseInsensitive(entries, opf.ncxHref)
            if (ncxBytes != null) {
                val ncxDir = opf.ncxHref.substringBeforeLast('/', "")
                val ncxItems = parseEpub2Ncx(ncxBytes, ncxDir)
                rawToc.addAll(ncxItems)
                ncxItems.forEach { tocTitleByHref[it.href] = it.title }
            }
        }

        val chapters = mutableListOf<EpubChapter>()
        var totalChars = 0

        opf.spineHrefs.forEachIndexed { idx, href ->
            val htmlBytes = findEntryCaseInsensitive(entries, href)
            if (htmlBytes != null) {
                val html = htmlBytes.toString(Charsets.UTF_8)
                val blocks = parseXhtmlToBlocks(html)
                if (blocks.isNotEmpty()) {
                    val plain = blocks.joinToString("\n\n") { it.text }
                    val headingTitle = blocks.firstOrNull {
                        it.type == ReaderBlockType.HEADING_1 || it.type == ReaderBlockType.HEADING_2
                    }?.text
                    val resolvedTitle = tocTitleByHref[href]
                        ?: headingTitle?.take(72)
                        ?: "Section ${idx + 1}"
                    chapters.add(
                        EpubChapter(
                            index = chapters.size,
                            href = href,
                            title = resolvedTitle,
                            blocks = blocks,
                            plainText = plain
                        )
                    )
                    totalChars += plain.length
                }
            }
        }

        // Map TOC entries to chapter indices
        val finalToc = if (rawToc.isNotEmpty()) {
            rawToc.mapIndexed { i, entry ->
                val chIdx = chapters.indexOfFirst { it.href.equals(entry.href, ignoreCase = true) }
                    .takeIf { it >= 0 } ?: i.coerceAtMost((chapters.size - 1).coerceAtLeast(0))
                entry.copy(index = chIdx, pageIndex = chIdx)
            }
        } else {
            chapters.map { ch ->
                TocEntry(index = ch.index, title = ch.title, href = ch.href, level = 0, pageIndex = ch.index)
            }
        }

        return EpubPublication(
            metadata = opf.metadata.copy(chapterCount = chapters.size),
            toc = finalToc,
            chapters = chapters,
            totalCharacters = totalChars
        )
    }

    fun searchPublication(
        publication: EpubPublication,
        query: String,
        caseSensitive: Boolean = false
    ): List<BookSearchHit> {
        val needle = query.trim()
        if (needle.length < 2) return emptyList()
        val hits = mutableListOf<BookSearchHit>()
        for (chapter in publication.chapters) {
            val haystack = chapter.plainText
            var startIdx = 0
            while (startIdx < haystack.length && hits.size < 150) {
                val found = haystack.indexOf(needle, startIdx, ignoreCase = !caseSensitive)
                if (found < 0) break
                val excerptStart = (found - 48).coerceAtLeast(0)
                val excerptEnd = (found + needle.length + 72).coerceAtMost(haystack.length)
                val prefix = if (excerptStart > 0) "…" else ""
                val suffix = if (excerptEnd < haystack.length) "…" else ""
                val excerpt = prefix + haystack.substring(excerptStart, excerptEnd).replace('\n', ' ') + suffix
                hits.add(
                    BookSearchHit(
                        chapterIndex = chapter.index,
                        chapterTitle = chapter.title,
                        pageIndex = 0,
                        charOffset = found,
                        excerpt = excerpt,
                        matchLength = needle.length
                    )
                )
                startIdx = found + needle.length
            }
        }
        return hits
    }

    private fun openStream(context: Context, filePath: String, isLocalCopy: Boolean): InputStream? {
        return if (isLocalCopy && !filePath.startsWith("content://")) {
            val file = File(filePath)
            if (file.exists()) FileInputStream(file) else null
        } else {
            context.contentResolver.openInputStream(Uri.parse(filePath))
        }
    }

    private fun findEntryCaseInsensitive(entries: Map<String, ByteArray>, path: String): ByteArray? {
        entries[path]?.let { return it }
        val decoded = runCatching { java.net.URLDecoder.decode(path, "UTF-8") }.getOrDefault(path)
        entries[decoded]?.let { return it }
        return entries.entries.firstOrNull { it.key.equals(decoded, ignoreCase = true) }?.value
    }

    private fun parseXmlSafely(bytes: ByteArray): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            isExpandEntityReferences = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        }
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    }

    private fun parseContainerOpfPath(bytes: ByteArray?): String? {
        if (bytes == null) return null
        return runCatching {
            val doc = parseXmlSafely(bytes)
            val nodes = doc.getElementsByTagName("*")
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as? Element ?: continue
                val local = el.localName ?: el.nodeName.substringAfter(':')
                if (local.equals("rootfile", ignoreCase = true)) {
                    val fullPath = el.getAttribute("full-path")
                    if (!fullPath.isNullOrBlank()) return fullPath.replace('\\', '/')
                }
            }
            null
        }.getOrNull()
    }

    private data class ParsedOpf(
        val metadata: EpubMetadata,
        val spineHrefs: List<String>,
        val navHref: String,
        val ncxHref: String
    )

    private fun parseOpf(bytes: ByteArray, opfDir: String): ParsedOpf {
        var title = ""
        val authors = mutableListOf<String>()
        var publisher = ""
        var date = ""
        var language = ""
        var isbn = ""
        var description = ""
        val subjects = mutableListOf<String>()
        var metaCoverId = ""

        val manifestById = LinkedHashMap<String, String>()
        var navHref = ""
        var ncxHref = ""
        var coverHref = ""
        val spineIdRefs = mutableListOf<String>()

        runCatching {
            val doc = parseXmlSafely(bytes)
            val nodes = doc.getElementsByTagName("*")
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as? Element ?: continue
                val localName = (el.localName ?: el.nodeName.substringAfter(':')).lowercase()
                when (localName) {
                    "title" -> if (title.isBlank()) title = el.textContent.orEmpty().trim()
                    "creator" -> el.textContent.orEmpty().trim().takeIf { it.isNotBlank() }?.let { authors.add(it) }
                    "publisher" -> if (publisher.isBlank()) publisher = el.textContent.orEmpty().trim()
                    "date" -> if (date.isBlank()) date = el.textContent.orEmpty().trim()
                    "language" -> if (language.isBlank()) language = el.textContent.orEmpty().trim()
                    "description" -> if (description.isBlank()) description = stripHtmlTags(el.textContent.orEmpty()).trim()
                    "subject" -> el.textContent.orEmpty().trim().takeIf { it.isNotBlank() }?.let { subjects.add(it) }
                    "identifier" -> {
                        val idText = el.textContent.orEmpty().trim()
                        if (isbn.isBlank() && (idText.contains("isbn", true) || idText.replace("-", "").length in listOf(10, 13))) {
                            isbn = idText.removePrefix("urn:isbn:").trim()
                        }
                    }
                    "meta" -> {
                        val metaName = el.getAttribute("name")
                        val metaContent = el.getAttribute("content")
                        if (metaName.equals("cover", ignoreCase = true) && !metaContent.isNullOrBlank()) {
                            metaCoverId = metaContent
                        }
                    }
                    "item" -> {
                        val id = el.getAttribute("id").orEmpty()
                        val href = el.getAttribute("href").orEmpty()
                        val mediaType = el.getAttribute("media-type").orEmpty()
                        val properties = el.getAttribute("properties").orEmpty()
                        if (id.isNotBlank() && href.isNotBlank()) {
                            val resolved = resolveRelativePath(opfDir, href)
                            manifestById[id] = resolved
                            if (properties.contains("nav", ignoreCase = true)) navHref = resolved
                            if (mediaType.equals("application/x-dtbncx+xml", ignoreCase = true)) ncxHref = resolved
                            if (properties.contains("cover-image", ignoreCase = true)) coverHref = resolved
                        }
                    }
                    "itemref" -> {
                        val idref = el.getAttribute("idref")
                        val linear = el.getAttribute("linear")
                        if (!idref.isNullOrBlank() && linear != "no") {
                            spineIdRefs.add(idref)
                        }
                    }
                }
            }
        }

        if (coverHref.isBlank() && metaCoverId.isNotBlank()) {
            coverHref = manifestById[metaCoverId].orEmpty()
        }
        if (coverHref.isBlank()) {
            coverHref = manifestById.entries.firstOrNull { (k, v) ->
                (k.contains("cover", true) || v.contains("cover", true)) &&
                    (v.endsWith(".jpg", true) || v.endsWith(".jpeg", true) || v.endsWith(".png", true) || v.endsWith(".webp", true))
            }?.value.orEmpty()
        }

        val spineHrefs = spineIdRefs.mapNotNull { manifestById[it] }
        return ParsedOpf(
            metadata = EpubMetadata(
                title = title,
                author = authors.joinToString(", "),
                publisher = publisher,
                publishedDate = date,
                language = language,
                isbn = isbn,
                description = description,
                subjects = subjects.joinToString(", "),
                coverHref = coverHref,
                chapterCount = spineHrefs.size
            ),
            spineHrefs = spineHrefs,
            navHref = navHref,
            ncxHref = ncxHref
        )
    }

    private fun parseEpub3Nav(bytes: ByteArray, navDir: String): List<TocEntry> {
        val result = mutableListOf<TocEntry>()
        val html = bytes.toString(Charsets.UTF_8)
        val anchorRegex = Regex("""<a\s+[^>]*href=["']([^"']+)["'][^>]*>(.*?)</a>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        anchorRegex.findAll(html).forEachIndexed { idx, match ->
            val href = resolveRelativePath(navDir, match.groupValues[1])
            val label = decodeHtmlEntities(stripHtmlTags(match.groupValues[2])).trim()
            if (label.isNotBlank() && href.isNotBlank()) {
                result.add(TocEntry(index = idx, title = label, href = href, level = 0, pageIndex = idx))
            }
        }
        return result
    }

    private fun parseEpub2Ncx(bytes: ByteArray, ncxDir: String): List<TocEntry> {
        val result = mutableListOf<TocEntry>()
        runCatching {
            val doc = parseXmlSafely(bytes)
            val navPoints = doc.getElementsByTagName("*")
            for (i in 0 until navPoints.length) {
                val el = navPoints.item(i) as? Element ?: continue
                val local = (el.localName ?: el.nodeName.substringAfter(':')).lowercase()
                if (local == "navpoint") {
                    var label = ""
                    var src = ""
                    val children = el.childNodes
                    for (j in 0 until children.length) {
                        val child = children.item(j) as? Element ?: continue
                        val cLocal = (child.localName ?: child.nodeName.substringAfter(':')).lowercase()
                        if (cLocal == "navlabel") label = child.textContent.orEmpty().trim()
                        if (cLocal == "content") src = child.getAttribute("src").orEmpty()
                    }
                    if (label.isNotBlank() && src.isNotBlank()) {
                        result.add(
                            TocEntry(
                                index = result.size,
                                title = label,
                                href = resolveRelativePath(ncxDir, src),
                                level = 0,
                                pageIndex = result.size
                            )
                        )
                    }
                }
            }
        }
        return result
    }

    /**
     * Converts sanitized XHTML chapter markup into structured ReaderBlocks.
     * Strips scripts, styles, iframes, and unsafe inline elements.
     */
    fun parseXhtmlToBlocks(rawHtml: String): List<ReaderBlock> {
        // 1. Extract body if present
        val bodyMatch = Regex("""<body[^>]*>(.*?)</body>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(rawHtml)
        var cleaned = bodyMatch?.groupValues?.get(1) ?: rawHtml

        // 2. Strip executable scripts, styles, and embedded objects
        cleaned = cleaned.replace(Regex("""<script[^>]*>.*?</script>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")
        cleaned = cleaned.replace(Regex("""<style[^>]*>.*?</style>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")
        cleaned = cleaned.replace(Regex("""<iframe[^>]*>.*?</iframe>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")
        cleaned = cleaned.replace(Regex("""<!--.*?-->""", RegexOption.DOT_MATCHES_ALL), "")

        // 3. Match block-level tags in reading order
        val blockRegex = Regex(
            """<(h1|h2|h3|h4|p|blockquote|pre|li|div|hr)\b[^>]*>(.*?)</\1>|<hr\b[^>]*/?>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )

        val blocks = mutableListOf<ReaderBlock>()
        var charCursor = 0

        for (match in blockRegex.findAll(cleaned)) {
            val tag = match.groupValues[1].lowercase()
            if (tag.isEmpty() || tag == "hr") {
                blocks.add(ReaderBlock(ReaderBlockType.DIVIDER, "—", charCursor))
                charCursor += 3
                continue
            }
            val inner = match.groupValues[2]
            // Skip container divs that wrap inner block elements to prevent duplication
            if (tag == "div" && Regex("""<(p|h1|h2|h3|blockquote|pre|div)\b""", RegexOption.IGNORE_CASE).containsMatchIn(inner)) {
                continue
            }
            val type = when (tag) {
                "h1" -> ReaderBlockType.HEADING_1
                "h2", "h3", "h4" -> ReaderBlockType.HEADING_2
                "blockquote" -> ReaderBlockType.QUOTE
                "pre" -> ReaderBlockType.CODE
                else -> ReaderBlockType.PARAGRAPH
            }
            val text = if (type == ReaderBlockType.CODE) {
                decodeHtmlEntities(stripHtmlTags(inner)).trimEnd()
            } else {
                val withBreaks = inner.replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
                val stripped = decodeHtmlEntities(stripHtmlTags(withBreaks))
                    .replace(Regex("""[ \t\r]+"""), " ")
                    .replace(Regex("""\n\s+"""), "\n")
                    .trim()
                if (tag == "li" && stripped.isNotBlank()) "• $stripped" else stripped
            }
            if (text.isNotBlank()) {
                blocks.add(ReaderBlock(type = type, text = text, startCharOffset = charCursor))
                charCursor += text.length + 2
            }
        }

        // Fallback if XHTML had bare text without standard block tags
        if (blocks.isEmpty()) {
            val plain = decodeHtmlEntities(stripHtmlTags(cleaned))
                .replace(Regex("""[ \t\r]+"""), " ")
                .trim()
            plain.split(Regex("""\n{2,}""")).forEach { para ->
                val p = para.trim()
                if (p.isNotBlank()) {
                    blocks.add(ReaderBlock(ReaderBlockType.PARAGRAPH, p, charCursor))
                    charCursor += p.length + 2
                }
            }
        }
        return blocks
    }

    private fun stripHtmlTags(html: String): String =
        html.replace(Regex("""<[^>]+>"""), "")

    private fun decodeHtmlEntities(text: String): String {
        return text
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&lsquo;", "‘")
            .replace("&rsquo;", "’")
            .replace("&ldquo;", "“")
            .replace("&rdquo;", "”")
            .replace("&hellip;", "…")
    }
}
