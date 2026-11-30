package com.agcompanies.bookverse.features.library.data

import com.agcompanies.bookverse.features.catalogue.domain.Book
import com.agcompanies.bookverse.features.catalogue.domain.BookFormat
import java.io.File
import java.net.URI
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

const val MAXIMUM_BOOK_FILE_BYTES = 100L * 1024L * 1024L
const val MAXIMUM_ARCHIVE_ENTRIES = 10_000
const val MAXIMUM_ARCHIVE_UNCOMPRESSED_BYTES = 500L * 1024L * 1024L
const val MAXIMUM_ARCHIVE_COMPRESSION_RATIO = 100L
const val MAXIMUM_COMIC_PAGE_BYTES = 25L * 1024L * 1024L

data class ValidatedCbzPage(
    val name: String,
    val compressionMethod: Int,
    val compressedSize: Long,
    val uncompressedSize: Long,
    val localHeaderOffset: Long,
)

class FileValidationException(val reason: String) : Exception(reason)

class BookFileValidator {

    fun validateFile(file: File, book: Book): String {
        if (!file.exists()) {
            throw FileValidationException("The downloaded file does not exist.")
        }
        val length = file.length()
        if (length > MAXIMUM_BOOK_FILE_BYTES) {
            throw FileValidationException("The book exceeds the 100 MiB limit.")
        }
        val bytes = file.readBytes()
        return validateBytes(bytes, book)
    }

    fun validateAndIndexCbz(file: File, book: Book): List<ValidatedCbzPage> {
        if (book.format != BookFormat.CBZ) {
            throw FileValidationException("This book is not a CBZ archive.")
        }
        if (!file.exists()) {
            throw FileValidationException("The comic archive could not be read.")
        }
        if (file.length() > MAXIMUM_BOOK_FILE_BYTES) {
            throw FileValidationException("The book exceeds the 100 MiB limit.")
        }
        val bytes = file.readBytes()
        validateBytes(bytes, book)
        val entries = inspectZip(bytes)
        val pages = entries
            .filter { isSupportedComicImage(it.name) }
            .map { entry ->
                if (entry.compressedSize > MAXIMUM_COMIC_PAGE_BYTES ||
                    entry.uncompressedSize > MAXIMUM_COMIC_PAGE_BYTES
                ) {
                    throw FileValidationException("A comic page exceeds the 25 MiB page limit.")
                }
                ValidatedCbzPage(
                    name = entry.name,
                    compressionMethod = entry.compressionMethod,
                    compressedSize = entry.compressedSize,
                    uncompressedSize = entry.uncompressedSize,
                    localHeaderOffset = entry.localHeaderOffset,
                )
            }
        if (pages.isEmpty()) {
            throw FileValidationException("The CBZ archive contains no supported images.")
        }
        return pages
    }

    fun validateBytes(bytes: ByteArray, book: Book): String {
        if (book.fileSizeBytes > MAXIMUM_BOOK_FILE_BYTES || bytes.size.toLong() > MAXIMUM_BOOK_FILE_BYTES) {
            throw FileValidationException("The book exceeds the 100 MiB limit.")
        }
        if (bytes.isEmpty()) {
            throw FileValidationException("The downloaded file is empty.")
        }
        val uri = runCatching { URI(book.fileUrl) }.getOrNull()
        if (uri == null || !uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank()) {
            throw FileValidationException("Only HTTPS book sources are allowed.")
        }
        val uriPath = uri.path ?: ""
        if (!matchesFormatExtension(uriPath, book.format)) {
            val expectedExtension = ".${book.format.extension}"
            throw FileValidationException("The source file extension must be $expectedExtension.")
        }
        val hasPinnedChecksum = !book.checksum.equals(UNAVAILABLE_CHECKSUM, ignoreCase = true)
        if (hasPinnedChecksum && !SHA256_REGEX.matches(book.checksum)) {
            throw FileValidationException("The catalogue SHA-256 checksum is invalid.")
        }

        when (book.format) {
            BookFormat.PDF -> {
                if (!startsWith(bytes, PDF_MAGIC)) {
                    throw FileValidationException("The file does not have a valid PDF header.")
                }
            }
            BookFormat.EPUB -> {
                val entries = inspectZip(bytes)
                val first = entries.firstOrNull()
                    ?: throw FileValidationException("The EPUB mimetype entry is missing or invalid.")
                if (first.name != "mimetype" ||
                    first.compressionMethod != 0 ||
                    first.uncompressedSize != 20L
                ) {
                    throw FileValidationException("The EPUB mimetype entry is missing or invalid.")
                }
                val mimeBytes = readStoredEntry(bytes, first)
                if (String(mimeBytes, Charsets.UTF_8) != "application/epub+zip") {
                    throw FileValidationException("The EPUB mimetype entry is missing or invalid.")
                }
            }
            BookFormat.CBZ -> {
                val entries = inspectZip(bytes)
                if (entries.none { isSupportedComicImage(it.name) }) {
                    throw FileValidationException("The CBZ archive contains no supported images.")
                }
            }
        }

        val digest = sha256Hex(bytes)
        if (hasPinnedChecksum && !digest.equals(book.checksum, ignoreCase = true)) {
            throw FileValidationException("The SHA-256 checksum does not match the catalogue.")
        }
        return digest
    }

    private fun matchesFormatExtension(uriPath: String, format: BookFormat): Boolean {
        val lower = uriPath.lowercase()
        return when (format) {
            BookFormat.EPUB -> lower.endsWith(".epub") ||
                lower.endsWith(".epub3.images") ||
                lower.endsWith(".epub.images") ||
                lower.endsWith(".epub.noimages")
            BookFormat.PDF -> lower.endsWith(".pdf")
            BookFormat.CBZ -> lower.endsWith(".cbz")
        }
    }

    private data class ZipEntryMeta(
        val name: String,
        val compressionMethod: Int,
        val compressedSize: Long,
        val uncompressedSize: Long,
        val localHeaderOffset: Long,
    )

    private fun inspectZip(bytes: ByteArray): List<ZipEntryMeta> {
        val data = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val minEndRecord = (bytes.size - 22 - 65_535).coerceAtLeast(0)
        var endRecord = -1
        for (offset in (bytes.size - 22) downTo minEndRecord) {
            if (offset >= 0 && data.getInt(offset) == 0x06054b50) {
                endRecord = offset
                break
            }
        }
        if (endRecord < 0) {
            throw FileValidationException("The archive directory is missing or malformed.")
        }
        val diskNumber = data.getShort(endRecord + 4).toInt() and 0xffff
        val directoryDisk = data.getShort(endRecord + 6).toInt() and 0xffff
        val entriesOnDisk = data.getShort(endRecord + 8).toInt() and 0xffff
        val entryCount = data.getShort(endRecord + 10).toInt() and 0xffff
        val directorySize = data.getInt(endRecord + 12).toLong() and 0xffffffffL
        val directoryOffset = data.getInt(endRecord + 16).toLong() and 0xffffffffL
        if (diskNumber != 0 ||
            directoryDisk != 0 ||
            entriesOnDisk != entryCount ||
            entryCount == 0xffff ||
            directorySize == 0xffffffffL ||
            directoryOffset == 0xffffffffL
        ) {
            throw FileValidationException("Multi-disk and ZIP64 archives are not accepted.")
        }
        if (entryCount > MAXIMUM_ARCHIVE_ENTRIES ||
            directoryOffset + directorySize > endRecord ||
            directoryOffset + directorySize > bytes.size
        ) {
            throw FileValidationException("The archive exceeds the entry limit or is malformed.")
        }

        val entries = ArrayList<ZipEntryMeta>(entryCount)
        val seenNames = HashSet<String>(entryCount)
        var cursor = directoryOffset.toInt()
        val directoryEnd = (directoryOffset + directorySize).toInt()
        var totalUncompressed = 0L

        for (i in 0 until entryCount) {
            if (cursor + 46 > directoryEnd || data.getInt(cursor) != 0x02014b50) {
                throw FileValidationException("The archive directory entry is malformed.")
            }
            val madeBy = data.getShort(cursor + 4).toInt() and 0xffff
            val flags = data.getShort(cursor + 8).toInt() and 0xffff
            val method = data.getShort(cursor + 10).toInt() and 0xffff
            val compressedSize = data.getInt(cursor + 20).toLong() and 0xffffffffL
            val uncompressedSize = data.getInt(cursor + 24).toLong() and 0xffffffffL
            val nameLength = data.getShort(cursor + 28).toInt() and 0xffff
            val extraLength = data.getShort(cursor + 30).toInt() and 0xffff
            val commentLength = data.getShort(cursor + 32).toInt() and 0xffff
            val diskStart = data.getShort(cursor + 34).toInt() and 0xffff
            val externalAttributes = data.getInt(cursor + 38).toLong() and 0xffffffffL
            val localOffset = data.getInt(cursor + 42).toLong() and 0xffffffffL

            val next = cursor + 46 + nameLength + extraLength + commentLength
            if (next > directoryEnd ||
                diskStart != 0 ||
                compressedSize == 0xffffffffL ||
                uncompressedSize == 0xffffffffL ||
                localOffset == 0xffffffffL
            ) {
                throw FileValidationException("ZIP64 or malformed archive entries are not accepted.")
            }
            if ((flags and 1) != 0) {
                throw FileValidationException("Encrypted archives are not accepted.")
            }
            if (method != 0 && method != 8) {
                throw FileValidationException("The archive uses an unsupported compression method.")
            }

            val nameStart = cursor + 46
            val charset = if ((flags and 0x800) != 0) Charsets.UTF_8 else Charsets.ISO_8859_1
            val name = String(bytes, nameStart, nameLength, charset)
            validateArchivePath(name)
            if (!seenNames.add(name)) {
                throw FileValidationException("The archive contains duplicate paths.")
            }

            val platform = madeBy shr 8
            val unixMode = (externalAttributes shr 16).toInt()
            if (platform == 3 && (unixMode and 0xf000) == 0xa000) {
                throw FileValidationException("Symbolic links are not accepted in archives.")
            }

            if (uncompressedSize > MAXIMUM_ARCHIVE_UNCOMPRESSED_BYTES) {
                throw FileValidationException("An archive entry exceeds the expansion limit.")
            }
            totalUncompressed += uncompressedSize
            if (totalUncompressed > MAXIMUM_ARCHIVE_UNCOMPRESSED_BYTES) {
                throw FileValidationException("The archive exceeds the total expansion limit.")
            }
            if (uncompressedSize > 0L &&
                (compressedSize == 0L || uncompressedSize > compressedSize * MAXIMUM_ARCHIVE_COMPRESSION_RATIO)
            ) {
                throw FileValidationException("The archive compression ratio exceeds the safety limit.")
            }
            if (localOffset + 30L > bytes.size || data.getInt(localOffset.toInt()) != 0x04034b50) {
                throw FileValidationException("The archive local file header is malformed.")
            }

            entries.add(
                ZipEntryMeta(
                    name = name,
                    compressionMethod = method,
                    compressedSize = compressedSize,
                    uncompressedSize = uncompressedSize,
                    localHeaderOffset = localOffset,
                ),
            )
            cursor = next
        }

        if (cursor > directoryEnd) {
            throw FileValidationException("The archive directory size is inconsistent.")
        }
        entries.sortBy { it.localHeaderOffset }
        return entries
    }

    private fun validateArchivePath(name: String) {
        val normalized = name.replace('\\', '/')
        if (normalized.startsWith("/") ||
            DRIVE_PREFIX_REGEX.containsMatchIn(normalized) ||
            normalized.split('/').any { it == ".." || it == "." }
        ) {
            throw FileValidationException("The archive contains an unsafe path.")
        }
    }

    private fun readStoredEntry(bytes: ByteArray, entry: ZipEntryMeta): ByteArray {
        val data = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val offset = entry.localHeaderOffset.toInt()
        val nameLength = data.getShort(offset + 26).toInt() and 0xffff
        val extraLength = data.getShort(offset + 28).toInt() and 0xffff
        val start = offset + 30 + nameLength + extraLength
        val end = start + entry.compressedSize.toInt()
        if (entry.compressionMethod != 0 ||
            start < 0 ||
            end > bytes.size ||
            entry.compressedSize != entry.uncompressedSize
        ) {
            throw FileValidationException("The EPUB mimetype data is malformed.")
        }
        return bytes.copyOfRange(start, end)
    }

    private fun startsWith(bytes: ByteArray, prefix: ByteArray): Boolean {
        if (bytes.size < prefix.size) return false
        for (i in prefix.indices) {
            if (bytes[i] != prefix[i]) return false
        }
        return true
    }

    companion object {
        const val UNAVAILABLE_CHECKSUM = "unavailable"
        private val SHA256_REGEX = Regex("^[a-fA-F0-9]{64}$")
        private val DRIVE_PREFIX_REGEX = Regex("^[a-zA-Z]:")
        private val PDF_MAGIC = byteArrayOf(0x25, 0x50, 0x44, 0x46, 0x2d)

        fun isSupportedComicImage(name: String): Boolean {
            val lower = name.lowercase()
            return lower.endsWith(".jpg") ||
                lower.endsWith(".jpeg") ||
                lower.endsWith(".png") ||
                lower.endsWith(".webp")
        }

        fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
