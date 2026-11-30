package com.agcompanies.bookverse.features.reader.data

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File

class PdfPageRenderer(file: File) : Closeable {
    private val pfd: ParcelFileDescriptor =
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer: PdfRenderer = PdfRenderer(pfd)
    private val mutex = Mutex()
    private val cache = object : LinkedHashMap<Int, Bitmap>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, Bitmap>?): Boolean {
            return size > 3
        }
    }

    val pageCount: Int get() = renderer.pageCount

    suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): Bitmap = withContext(Dispatchers.IO) {
        mutex.withLock {
            cache[pageIndex]?.let { if (!it.isRecycled) return@withLock it }
            val safeIndex = pageIndex.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
            renderer.openPage(safeIndex).use { page ->
                val clampedWidth = targetWidthPx.coerceIn(320, 2048)
                val aspect = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                val height = (clampedWidth * aspect).toInt().coerceAtLeast(1)
                val bitmap = Bitmap.createBitmap(clampedWidth, height, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                cache[safeIndex] = bitmap
                bitmap
            }
        }
    }

    override fun close() {
        cache.values.forEach { if (!it.isRecycled) it.recycle() }
        cache.clear()
        runCatching { renderer.close() }
        runCatching { pfd.close() }
    }
}
