package com.example.engine.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream

/**
 * Lazy, memory-bounded native Android PdfRenderer engine with LRU bitmap caching
 * and adjacent-page prefetch support.
 */
class PdfReadingEngine(
    private val context: Context,
    private val filePath: String,
    private val isLocalCopy: Boolean
) : Closeable {

    private val renderMutex = Mutex()
    private var fileDescriptor: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null

    // Bounded LRU cache (up to 28 MB of rendered pages)
    private val pageCache = object : LruCache<String, Bitmap>(28 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    var pageCount: Int = 0
        private set

    var isOpen: Boolean = false
        private set

    suspend fun open(): Result<Int> = withContext(Dispatchers.IO) {
        renderMutex.withLock {
            runCatching {
                closeLocked()
                val pfd = if (isLocalCopy && !filePath.startsWith("content://")) {
                    val f = File(filePath)
                    if (!f.exists()) throw IllegalStateException("PDF file is no longer accessible.")
                    ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
                } else {
                    context.contentResolver.openFileDescriptor(Uri.parse(filePath), "r")
                        ?: throw IllegalStateException("Cannot access referenced PDF. Storage permission may have been revoked.")
                }
                val pdfRenderer = PdfRenderer(pfd)
                fileDescriptor = pfd
                renderer = pdfRenderer
                pageCount = pdfRenderer.pageCount
                isOpen = true
                pageCount
            }.recoverCatching { err ->
                when (err) {
                    is SecurityException -> throw IllegalStateException("This PDF is password-protected or encrypted and cannot be opened directly.")
                    else -> throw IllegalStateException(err.message ?: "Unable to open PDF document.")
                }
            }
        }
    }

    suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        val safeWidth = targetWidthPx.coerceIn(320, 2200)
        val cacheKey = "${pageIndex}_$safeWidth"
        pageCache.get(cacheKey)?.let { if (!it.isRecycled) return@withContext it }

        renderMutex.withLock {
            val activeRenderer = renderer ?: return@withContext null
            if (pageIndex !in 0 until activeRenderer.pageCount) return@withContext null
            pageCache.get(cacheKey)?.let { if (!it.isRecycled) return@withContext it }

            activeRenderer.openPage(pageIndex).use { page ->
                val aspect = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                val width = safeWidth
                val height = (width * aspect).toInt().coerceIn(320, 3400)
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                canvas.drawColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                pageCache.put(cacheKey, bitmap)
                bitmap
            }
        }
    }

    suspend fun renderThumbnail(pageIndex: Int, widthPx: Int = 240): Bitmap? =
        renderPage(pageIndex, widthPx.coerceIn(120, 360))

    suspend fun prefetchAdjacent(currentPage: Int, targetWidthPx: Int) {
        if (currentPage + 1 < pageCount) {
            runCatching { renderPage(currentPage + 1, targetWidthPx) }
        }
        if (currentPage - 1 >= 0) {
            runCatching { renderPage(currentPage - 1, targetWidthPx) }
        }
    }

    private fun closeLocked() {
        pageCache.evictAll()
        runCatching { renderer?.close() }
        runCatching { fileDescriptor?.close() }
        renderer = null
        fileDescriptor = null
        isOpen = false
    }

    override fun close() {
        pageCache.evictAll()
        runCatching { renderer?.close() }
        runCatching { fileDescriptor?.close() }
        renderer = null
        fileDescriptor = null
        isOpen = false
    }

    companion object {
        suspend fun inspectAndExtractCover(
            context: Context,
            filePath: String,
            isLocalCopy: Boolean,
            coverDestFile: File?,
            coverPageIndex: Int = 0
        ): Pair<Int, String> = withContext(Dispatchers.IO) {
            val engine = PdfReadingEngine(context, filePath, isLocalCopy)
            try {
                val count = engine.open().getOrDefault(0)
                var coverPath = ""
                if (count > 0 && coverDestFile != null) {
                    val safeIdx = coverPageIndex.coerceIn(0, count - 1)
                    val bmp = engine.renderPage(safeIdx, 540)
                    if (bmp != null) {
                        coverDestFile.parentFile?.mkdirs()
                        FileOutputStream(coverDestFile).use { out ->
                            bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
                        }
                        coverPath = coverDestFile.absolutePath
                    }
                }
                count to coverPath
            } finally {
                engine.close()
            }
        }
    }
}
