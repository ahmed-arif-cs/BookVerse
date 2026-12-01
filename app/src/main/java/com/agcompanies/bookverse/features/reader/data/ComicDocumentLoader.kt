package com.agcompanies.bookverse.features.reader.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import com.agcompanies.bookverse.features.catalogue.domain.Book
import com.agcompanies.bookverse.features.catalogue.domain.BookFormat
import com.agcompanies.bookverse.features.library.data.BookFileValidator
import com.agcompanies.bookverse.features.library.data.FileValidationException
import com.agcompanies.bookverse.features.library.data.MAXIMUM_ARCHIVE_ENTRIES
import com.agcompanies.bookverse.features.library.data.MAXIMUM_BOOK_FILE_BYTES
import com.agcompanies.bookverse.features.library.data.MAXIMUM_COMIC_PAGE_BYTES
import com.agcompanies.bookverse.features.library.data.ValidatedCbzPage
import com.agcompanies.bookverse.features.reader.domain.ComicDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.zip.Inflater

class ComicDocumentLoader(
    private val validator: BookFileValidator = BookFileValidator(),
) {
    suspend fun load(path: String, book: Book): ComicDocument = withContext(Dispatchers.IO) {
        if (book.format != BookFormat.CBZ) {
            throw FileValidationException("This book is not a comic.")
        }
        val target = File(path)
        if (!target.exists() || isSymbolicLinkCompat(target)) {
            throw FileValidationException("The comic file or image folder is unavailable or unsafe.")
        }
        if (target.isFile) {
            loadCbz(target, book)
        } else if (target.isDirectory) {
            loadFolder(target)
        } else {
            throw FileValidationException("The comic file or image folder is unavailable or unsafe.")
        }
    }

    private fun loadCbz(file: File, book: Book): ComicDocument {
        val pages = validator.validateAndIndexCbz(file, book)
            .sortedWith { left, right -> compareNaturalComicPageNames(left.name, right.name) }
        return ComicDocument(
            pageNames = pages.map { it.name },
            loadPage = { index -> readCbzPage(file, pages[index]) },
        )
    }

    private fun loadFolder(directory: File): ComicDocument {
        val pages = mutableListOf<Pair<String, File>>()
        var totalBytes = 0L
        var visited = 0

        fun walk(dir: File, relativePrefix: String) {
            val children = dir.listFiles() ?: return
            for (child in children) {
                visited++
                if (visited > MAXIMUM_ARCHIVE_ENTRIES) {
                    throw FileValidationException("The image folder exceeds the 10,000-entry limit.")
                }
                if (isSymbolicLinkCompat(child)) continue
                val rel = if (relativePrefix.isEmpty()) child.name else "$relativePrefix/${child.name}"
                if (child.isDirectory) {
                    walk(child, rel)
                } else if (child.isFile && BookFileValidator.isSupportedComicImage(rel)) {
                    val length = child.length()
                    if (length > MAXIMUM_COMIC_PAGE_BYTES) {
                        throw FileValidationException("A comic page exceeds the 25 MiB page limit.")
                    }
                    totalBytes += length
                    if (totalBytes > MAXIMUM_BOOK_FILE_BYTES) {
                        throw FileValidationException("The image folder exceeds the 100 MiB total limit.")
                    }
                    pages.add(rel to child)
                }
            }
        }

        walk(directory, "")
        if (pages.isEmpty()) {
            throw FileValidationException("The image folder contains no supported images.")
        }
        val sorted = pages.sortedWith { left, right -> compareNaturalComicPageNames(left.first, right.first) }
        return ComicDocument(
            pageNames = sorted.map { it.first },
            loadPage = { index -> readFolderPage(sorted[index].first, sorted[index].second) },
        )
    }

    private fun isSymbolicLinkCompat(file: File): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Files.isSymbolicLink(file.toPath())
        } else {
            runCatching { file.canonicalFile != file.absoluteFile }.getOrDefault(false)
        }
    }

    private suspend fun readCbzPage(file: File, page: ValidatedCbzPage): ByteArray = withContext(Dispatchers.IO) {
        if (page.compressedSize > MAXIMUM_COMIC_PAGE_BYTES || page.uncompressedSize > MAXIMUM_COMIC_PAGE_BYTES) {
            throw FileValidationException("A comic page exceeds the 25 MiB page limit.")
        }
        RandomAccessFile(file, "r").use { raf ->
            val archiveLength = raf.length()
            if (page.localHeaderOffset < 0 || page.localHeaderOffset + 30 > archiveLength) {
                throw FileValidationException("The comic page header is malformed.")
            }
            raf.seek(page.localHeaderOffset)
            val header = ByteArray(30)
            raf.readFully(header)
            val headerData = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            if (headerData.getInt(0) != 0x04034b50 || (headerData.getShort(8).toInt() and 0xffff) != page.compressionMethod) {
                throw FileValidationException("The comic page header is malformed.")
            }
            val nameLen = headerData.getShort(26).toInt() and 0xffff
            val extraLen = headerData.getShort(28).toInt() and 0xffff
            val dataOffset = page.localHeaderOffset + 30L + nameLen + extraLen
            if (dataOffset < 0 || dataOffset + page.compressedSize > archiveLength) {
                throw FileValidationException("The comic page data is truncated.")
            }
            raf.seek(dataOffset)
            val compressed = ByteArray(page.compressedSize.toInt())
            raf.readFully(compressed)

            val bytes = when (page.compressionMethod) {
                0 -> compressed
                8 -> inflateBounded(compressed, MAXIMUM_COMIC_PAGE_BYTES.toInt())
                else -> throw FileValidationException("The comic page compression method is unsupported.")
            }
            if (bytes.size.toLong() != page.uncompressedSize || !hasExpectedImageSignature(page.name, bytes)) {
                throw FileValidationException("The comic page is corrupt or its image type does not match its name.")
            }
            bytes
        }
    }

    private suspend fun readFolderPage(name: String, file: File): ByteArray = withContext(Dispatchers.IO) {
        val length = file.length()
        if (length <= 0L || length > MAXIMUM_COMIC_PAGE_BYTES) {
            throw FileValidationException("The image-folder page is empty or exceeds the 25 MiB limit.")
        }
        val bytes = file.readBytes()
        if (!hasExpectedImageSignature(name, bytes)) {
            throw FileValidationException("The image-folder page is corrupt or its type does not match its name.")
        }
        bytes
    }

    private fun inflateBounded(compressed: ByteArray, maxBytes: Int): ByteArray {
        val inflater = Inflater(true)
        try {
            inflater.setInput(compressed)
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0
            while (!inflater.finished()) {
                val count = inflater.inflate(buffer)
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                    continue
                }
                total += count
                if (total > maxBytes) {
                    throw FileValidationException("A comic page expands beyond the 25 MiB safety limit.")
                }
                output.write(buffer, 0, count)
            }
            return output.toByteArray()
        } finally {
            inflater.end()
        }
    }

    companion object {
        private val TOKEN_REGEX = Regex("\\d+|\\D+")
        private val DIGITS_REGEX = Regex("^\\d+$")
        private val PNG_SIG = byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a)

        fun compareNaturalComicPageNames(left: String, right: String): Int {
            val leftParts = TOKEN_REGEX.findAll(left).map { it.value }.toList()
            val rightParts = TOKEN_REGEX.findAll(right).map { it.value }.toList()
            val shared = minOf(leftParts.size, rightParts.size)
            for (i in 0 until shared) {
                val lp = leftParts[i]
                val rp = rightParts[i]
                val cmp = if (DIGITS_REGEX.matches(lp) && DIGITS_REGEX.matches(rp)) {
                    val normL = lp.trimStart('0').ifEmpty { "0" }
                    val normR = rp.trimStart('0').ifEmpty { "0" }
                    var c = normL.length.compareTo(normR.length)
                    if (c == 0) c = normL.compareTo(normR)
                    if (c == 0) c = lp.length.compareTo(rp.length)
                    c
                } else {
                    var c = lp.lowercase().compareTo(rp.lowercase())
                    if (c == 0) c = lp.compareTo(rp)
                    c
                }
                if (cmp != 0) return cmp
            }
            return leftParts.size.compareTo(rightParts.size)
        }

        fun hasExpectedImageSignature(name: String, bytes: ByteArray): Boolean {
            val lower = name.lowercase()
            return when {
                lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> {
                    bytes.size >= 3 &&
                        (bytes[0].toInt() and 0xff) == 0xff &&
                        (bytes[1].toInt() and 0xff) == 0xd8 &&
                        (bytes[2].toInt() and 0xff) == 0xff
                }
                lower.endsWith(".png") -> {
                    bytes.size >= PNG_SIG.size && PNG_SIG.indices.all { bytes[it] == PNG_SIG[it] }
                }
                lower.endsWith(".webp") -> {
                    bytes.size >= 12 &&
                        String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" &&
                        String(bytes, 8, 4, Charsets.US_ASCII) == "WEBP"
                }
                else -> false
            }
        }

        fun decodeSampledBitmap(bytes: ByteArray, maxWidthPx: Int = 2048): Bitmap? {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val width = bounds.outWidth
            var sampleSize = 1
            if (width > maxWidthPx && maxWidthPx > 0) {
                while ((width / (sampleSize * 2)) >= maxWidthPx) {
                    sampleSize *= 2
                }
            }
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)
        }
    }
}
