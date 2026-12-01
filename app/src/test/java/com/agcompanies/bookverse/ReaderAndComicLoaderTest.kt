package com.agcompanies.bookverse

import com.agcompanies.bookverse.BookAndValidationTest.Companion.ZipInputEntry
import com.agcompanies.bookverse.BookAndValidationTest.Companion.buildZipBytes
import com.agcompanies.bookverse.BookAndValidationTest.Companion.makeBook
import com.agcompanies.bookverse.features.catalogue.domain.BookFormat
import com.agcompanies.bookverse.features.catalogue.domain.BookLanguage
import com.agcompanies.bookverse.features.library.data.FileValidationException
import com.agcompanies.bookverse.features.reader.data.ComicDocumentLoader
import com.agcompanies.bookverse.features.reader.data.EpubDocumentLoader
import com.agcompanies.bookverse.features.reader.domain.ComicPageWindowCache
import com.agcompanies.bookverse.features.reader.domain.ComicReadingDirection
import com.agcompanies.bookverse.features.reader.domain.ReaderPosition
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ReaderAndComicLoaderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val epubLoader = EpubDocumentLoader()
    private val comicLoader = ComicDocumentLoader()

    @Test
    fun `epub loader parses bundled english and urdu fixtures and strips script tags`() = runTest {
        val enBytes = loadFixture("fixtures/reader_english.epub")
        val enFile = File(tempFolder.root, "reader_english.epub").apply { writeBytes(enBytes) }
        val enBook = makeBook(
            format = BookFormat.EPUB,
            url = "https://example.org/reader_english.epub",
            bytes = enBytes,
        )
        val enChapters = epubLoader.loadEpub(enFile, enBook)
        assertTrue(enChapters.isNotEmpty())
        val combinedEn = enChapters.joinToString("\n") { "${it.title}\n${it.text}" }
        assertFalse("Remote/inline script must be stripped", combinedEn.contains("fetch("))

        val urBytes = loadFixture("fixtures/reader_urdu.epub")
        val urFile = File(tempFolder.root, "reader_urdu.epub").apply { writeBytes(urBytes) }
        val urBook = makeBook(
            format = BookFormat.EPUB,
            url = "https://example.org/reader_urdu.epub",
            bytes = urBytes,
        ).copy(language = BookLanguage.UR)
        val urChapters = epubLoader.loadEpub(urFile, urBook)
        assertTrue(urChapters.isNotEmpty())
        val combinedUr = urChapters.joinToString("\n") { it.text }
        assertTrue("Expected Urdu text in fixture", combinedUr.contains("BookVerse"))
        assertFalse("Script content must be stripped", combinedUr.contains("<script"))
    }

    @Test
    fun `natural comic sorting handles numeric page order accurately`() {
        val sorted = listOf("page10.png", "page2.png", "page1.png", "cover.jpg")
            .sortedWith(ComicDocumentLoader::compareNaturalComicPageNames)
        assertEquals(listOf("cover.jpg", "page1.png", "page2.png", "page10.png"), sorted)
    }

    @Test
    fun `comic loader validates cbz pages, rejects mismatched image signature, and caps cache at 3`() = runTest {
        val validPng = byteArrayOf(
            0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a,
            0x00, 0x00, 0x00, 0x0d, 0x49, 0x48, 0x44, 0x52,
        )
        val validJpg = byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte(), 0xe0.toByte(), 0x00, 0x10)
        val cbzBytes = buildZipBytes(
            listOf(
                ZipInputEntry("page10.png", validPng, stored = true),
                ZipInputEntry("page2.jpg", validJpg, stored = true),
                ZipInputEntry("page1.jpg", validJpg, stored = true),
            ),
        )
        val cbzFile = File(tempFolder.root, "comic.cbz").apply { writeBytes(cbzBytes) }
        val book = makeBook(
            format = BookFormat.CBZ,
            url = "https://example.org/comic.cbz",
            bytes = cbzBytes,
        )

        val doc = comicLoader.load(cbzFile.absolutePath, book)
        assertEquals(listOf("page1.jpg", "page2.jpg", "page10.png"), doc.pageNames)

        val cache = ComicPageWindowCache(doc.loadPage, capacity = 3)
        cache.warmAround(0, doc.pageCount)
        assertEquals(2, cache.cachedPageCount)
        assertTrue(ComicDocumentLoader.hasExpectedImageSignature("page10.png", cache.load(2)))
        assertTrue(cache.cachedPageCount <= 3)

        val forgedCbz = buildZipBytes(
            listOf(ZipInputEntry("page1.png", "not-actually-a-png".toByteArray(), stored = true)),
        )
        val forgedFile = File(tempFolder.root, "forged.cbz").apply { writeBytes(forgedCbz) }
        val forgedBook = makeBook(
            format = BookFormat.CBZ,
            url = "https://example.org/forged.cbz",
            bytes = forgedCbz,
        )
        val forgedDoc = comicLoader.load(forgedFile.absolutePath, forgedBook)
        var failed = false
        try {
            forgedDoc.loadPage(0)
        } catch (_: FileValidationException) {
            failed = true
        }
        assertTrue("Forged image signature must fail when loading page", failed)
    }

    @Test
    fun `reader positions and comic direction toggle work consistently`() {
        val epubPos = ReaderPosition.epub(3, 0.45f)
        assertEquals(3, ReaderPosition.epubChapter(epubPos))
        assertEquals(0.45f, ReaderPosition.epubOffset(epubPos), 0.001f)

        val pdfPos = ReaderPosition.pdf(7)
        assertEquals(7, ReaderPosition.pdfPage(pdfPos))

        val comicPos = ReaderPosition.comic(12)
        assertEquals(12, ReaderPosition.comicPage(comicPos))

        assertEquals(ComicReadingDirection.RIGHT_TO_LEFT, ComicReadingDirection.LEFT_TO_RIGHT.toggled())
        assertTrue(ComicReadingDirection.RIGHT_TO_LEFT.reversesPages)
    }

    private fun loadFixture(resourcePath: String): ByteArray {
        val stream = javaClass.classLoader?.getResourceAsStream(resourcePath)
            ?: error("Missing test fixture: $resourcePath")
        return stream.use { it.readBytes() }
    }
}
