package com.agcompanies.bookverse

import com.agcompanies.bookverse.features.catalogue.data.MockCatalogueRepository
import com.agcompanies.bookverse.features.catalogue.domain.Book
import com.agcompanies.bookverse.features.catalogue.domain.BookFormat
import com.agcompanies.bookverse.features.catalogue.domain.BookLanguage
import com.agcompanies.bookverse.features.catalogue.domain.CatalogueFilters
import com.agcompanies.bookverse.features.library.data.BookFileValidator
import com.agcompanies.bookverse.features.library.data.FileValidationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BookAndValidationTest {

    private val validator = BookFileValidator()

    @Test
    fun `book JSON round-trip preserves legal metadata and rejects blank required fields`() {
        val original = MockCatalogueRepository.mockBooks.first()
        val decoded = Book.fromJsonString(original.toJsonString())
        assertEquals(original, decoded)

        val brokenJson = original.toJsonString().replace(original.license, "   ")
        var thrown = false
        try {
            Book.fromJsonString(brokenJson)
        } catch (_: IllegalArgumentException) {
            thrown = true
        }
        assertTrue("Blank license must be rejected", thrown)
    }

    @Test
    fun `mock catalogue home and search filter by language, format, and pagination`() = runTest {
        val repo = MockCatalogueRepository()
        val urHome = repo.getHome(BookLanguage.UR)
        assertTrue(urHome.recentlyAdded.all { it.language == BookLanguage.UR })
        assertTrue(urHome.urduClassics.isNotEmpty())
        assertTrue(urHome.freeEnglishNovels.isEmpty())

        val comicsPage = repo.search(
            query = "",
            filters = CatalogueFilters(format = BookFormat.CBZ),
            page = 1,
            pageSize = 4,
        )
        assertEquals(1, comicsPage.totalCount)
        assertEquals(BookFormat.CBZ, comicsPage.books.single().format)
    }

    @Test
    fun `validator accepts valid PDF and rejects HTTP source, wrong checksum, and path traversal`() {
        val pdfBytes = "%PDF-1.7\n1 0 obj<<>>endobj\n%%EOF".toByteArray(Charsets.UTF_8)
        val validBook = makeBook(
            format = BookFormat.PDF,
            url = "https://example.org/books/sample.pdf",
            bytes = pdfBytes,
        )
        assertEquals(validBook.checksum, validator.validateBytes(pdfBytes, validBook))

        assertValidationFails(
            bytes = pdfBytes,
            book = validBook.copy(fileUrl = "http://example.org/books/sample.pdf"),
        )
        assertValidationFails(
            bytes = pdfBytes,
            book = validBook.copy(checksum = "0".repeat(64)),
        )
        assertValidationFails(
            bytes = "not a pdf".toByteArray(),
            book = makeBook(
                format = BookFormat.PDF,
                url = "https://example.org/books/sample.pdf",
                bytes = "not a pdf".toByteArray(),
            ),
        )

        val unsafeZip = buildZipBytes(
            listOf(
                ZipInputEntry("mimetype", "application/epub+zip".toByteArray(), stored = true),
                ZipInputEntry("../evil.txt", "bad".toByteArray(), stored = false),
            ),
        )
        val epubBook = makeBook(
            format = BookFormat.EPUB,
            url = "https://example.org/books/evil.epub",
            bytes = unsafeZip,
        )
        assertValidationFails(unsafeZip, epubBook)
    }

    @Test
    fun `validator rejects zip bomb exceeding compression ratio limit`() {
        val zeros = ByteArray(256 * 1024) { 0 }
        val bombZip = buildZipBytes(
            listOf(
                ZipInputEntry("mimetype", "application/epub+zip".toByteArray(), stored = true),
                ZipInputEntry("bomb.xhtml", zeros, stored = false),
            ),
        )
        val book = makeBook(
            format = BookFormat.EPUB,
            url = "https://example.org/books/bomb.epub",
            bytes = bombZip,
        )
        assertValidationFails(bombZip, book)
    }

    private fun assertValidationFails(bytes: ByteArray, book: Book) {
        var failed = false
        try {
            validator.validateBytes(bytes, book)
        } catch (_: FileValidationException) {
            failed = true
        }
        assertTrue("Expected FileValidationException for ${book.fileUrl}", failed)
    }

    companion object {
        data class ZipInputEntry(val name: String, val data: ByteArray, val stored: Boolean)

        fun makeBook(format: BookFormat, url: String, bytes: ByteArray): Book {
            return Book(
                id = "test-${format.extension}",
                title = "Test Book",
                authors = listOf("Test Author"),
                language = BookLanguage.EN,
                category = "Stories",
                description = "Test book description",
                coverUrl = null,
                format = format,
                fileUrl = url,
                fileSizeBytes = bytes.size.toLong(),
                checksum = BookFileValidator.sha256Hex(bytes),
                source = "Test Suite",
                license = "Public Domain",
                attribution = "Test Attribution",
                permissionStatus = "Public Domain",
                addedAtIso = "2026-01-01T00:00:00Z",
            )
        }

        fun buildZipBytes(entries: List<ZipInputEntry>): ByteArray {
            val out = ByteArrayOutputStream()
            ZipOutputStream(out).use { zos ->
                entries.forEach { item ->
                    val entry = ZipEntry(item.name)
                    if (item.stored) {
                        entry.method = ZipEntry.STORED
                        entry.size = item.data.size.toLong()
                        entry.compressedSize = item.data.size.toLong()
                        val crc = CRC32().apply { update(item.data) }.value
                        entry.crc = crc
                    } else {
                        entry.method = ZipEntry.DEFLATED
                    }
                    zos.putNextEntry(entry)
                    zos.write(item.data)
                    zos.closeEntry()
                }
            }
            return out.toByteArray()
        }

        fun deflateRaw(bytes: ByteArray): ByteArray {
            val deflater = Deflater(Deflater.BEST_COMPRESSION, true)
            deflater.setInput(bytes)
            deflater.finish()
            val out = ByteArrayOutputStream()
            val buf = ByteArray(1024)
            while (!deflater.finished()) {
                val count = deflater.deflate(buf)
                if (count > 0) out.write(buf, 0, count)
            }
            deflater.end()
            return out.toByteArray()
        }

        fun uint16Le(v: Int): ByteArray = ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(v.toShort()).array()
    }
}
