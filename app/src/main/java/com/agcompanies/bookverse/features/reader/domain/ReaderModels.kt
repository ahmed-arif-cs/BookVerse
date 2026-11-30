package com.agcompanies.bookverse.features.reader.domain

import com.agcompanies.bookverse.features.catalogue.domain.Book
import com.agcompanies.bookverse.features.catalogue.domain.BookFormat
import java.util.Locale

data class ReaderChapter(
    val title: String,
    val text: String,
)

data class ReaderDocument(
    val book: Book,
    val filePath: String,
    val location: String,
    val percentage: Float,
    val chapters: List<ReaderChapter> = emptyList(),
    val comicDocument: ComicDocument? = null,
) {
    val isEpub: Boolean get() = book.format == BookFormat.EPUB
    val isComic: Boolean get() = book.format == BookFormat.CBZ
    val isPdf: Boolean get() = book.format == BookFormat.PDF
}

data class ReaderBookmark(
    val bookId: String,
    val bookTitle: String,
    val location: String,
    val createdAtMs: Long,
)

object ReaderPosition {
    fun epub(chapter: Int, offset: Float): String =
        String.format(Locale.US, "epub:%d:%.2f", chapter.coerceAtLeast(0), offset.coerceAtLeast(0f))

    fun pdf(page: Int): String = "pdf:${page.coerceAtLeast(1)}"

    fun comic(pageIndex: Int): String = "comic:${pageIndex.coerceAtLeast(0)}"

    fun comicPage(location: String?): Int {
        if (location == null || !location.startsWith("comic:")) return 0
        return location.removePrefix("comic:").toIntOrNull()?.coerceAtLeast(0) ?: 0
    }

    fun epubChapter(location: String?): Int {
        if (location == null || !location.startsWith("epub:")) return 0
        val parts = location.split(':')
        if (parts.size == 2) return 0
        return parts.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
    }

    fun epubOffset(location: String?): Float {
        if (location == null || !location.startsWith("epub:")) return 0f
        val parts = location.split(':')
        val raw = if (parts.size == 2) parts[1] else parts.lastOrNull()
        return raw?.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f
    }

    fun pdfPage(location: String?): Int {
        if (location == null || !location.startsWith("pdf:")) return 1
        return location.removePrefix("pdf:").toIntOrNull()?.coerceAtLeast(1) ?: 1
    }
}

enum class ComicReadingDirection {
    LEFT_TO_RIGHT,
    RIGHT_TO_LEFT;

    val reversesPages: Boolean get() = this == RIGHT_TO_LEFT

    fun toggled(): ComicReadingDirection =
        if (this == LEFT_TO_RIGHT) RIGHT_TO_LEFT else LEFT_TO_RIGHT
}

enum class ComicReadingMode { PAGED, VERTICAL }

enum class ComicFitMode { FIT_SCREEN, FIT_WIDTH }

class ComicDocument(
    val pageNames: List<String>,
    val loadPage: suspend (Int) -> ByteArray,
) {
    val pageCount: Int get() = pageNames.size
}

class ComicPageWindowCache(
    private val loader: suspend (Int) -> ByteArray,
    private val capacity: Int = 3,
) {
    init {
        require(capacity >= 1) { "capacity must be positive." }
    }

    private val pages = object : LinkedHashMap<Int, ByteArray>(capacity + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, ByteArray>?): Boolean {
            return size > capacity
        }
    }

    val cachedPageCount: Int
        @Synchronized get() = pages.size

    suspend fun load(index: Int): ByteArray {
        synchronized(this) {
            pages[index]?.let { return it }
        }
        val bytes = loader(index)
        synchronized(this) {
            pages[index] = bytes
        }
        return bytes
    }

    suspend fun warmAround(index: Int, pageCount: Int) {
        if (pageCount <= 0) return
        val start = (index - 1).coerceIn(0, pageCount - 1)
        val end = (index + 1).coerceIn(0, pageCount - 1)
        for (page in start..end) {
            load(page)
        }
    }

    @Synchronized
    fun clear() {
        pages.clear()
    }
}
