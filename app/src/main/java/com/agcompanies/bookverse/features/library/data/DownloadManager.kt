package com.agcompanies.bookverse.features.library.data

import com.agcompanies.bookverse.features.catalogue.domain.Book
import com.agcompanies.bookverse.features.catalogue.domain.BookFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

enum class DownloadStatus(val wireName: String) {
    QUEUED("queued"),
    DOWNLOADING("downloading"),
    PAUSED("paused"),
    FAILED("failed"),
    COMPLETED("completed"),
    CANCELLED("cancelled"),
}

class DownloadManager(
    private val repository: LibraryRepository,
    private val storageDirectory: File,
    private val client: OkHttpClient = defaultClient(),
    private val validator: BookFileValidator = BookFileValidator(),
) {
    private val activeCalls = ConcurrentHashMap<String, Call>()
    private val pauseRequested = ConcurrentHashMap.newKeySet<String>()
    private val cancelRequested = ConcurrentHashMap.newKeySet<String>()

    suspend fun download(book: Book, onProgress: (Float) -> Unit = {}) = withContext(Dispatchers.IO) {
        repository.cacheBook(book)
        val existing = repository.getDownload(book.id)
        if (existing?.status == DownloadStatus.COMPLETED.wireName &&
            existing.path != null &&
            File(existing.path).exists()
        ) {
            return@withContext
        }
        if (activeCalls.containsKey(book.id)) return@withContext

        val uri = runCatching { URI(book.fileUrl) }.getOrNull()
        if (uri == null || !uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank()) {
            failDownload(book, "Only HTTPS book sources are allowed.")
            return@withContext
        }

        storageDirectory.mkdirs()
        val extension = ".${book.format.extension}"
        val safeId = BookFileValidator.sha256Hex(book.id.toByteArray(Charsets.UTF_8))
        val finalFile = File(storageDirectory, "$safeId$extension")
        val partialFile = File(storageDirectory, "$safeId$extension.part")

        try {
            val existingBytes = if (partialFile.exists()) partialFile.length() else 0L
            repository.saveDownload(
                bookId = book.id,
                status = DownloadStatus.QUEUED.wireName,
                sizeBytes = existingBytes,
            )

            val initialProgress = if (book.fileSizeBytes <= 0L) 0f else (existingBytes.toFloat() / book.fileSizeBytes).coerceIn(0f, 1f)
            repository.saveDownload(
                bookId = book.id,
                status = DownloadStatus.DOWNLOADING.wireName,
                sizeBytes = existingBytes,
                progress = initialProgress,
            )
            onProgress(initialProgress)

            executeWithFallback(book, existingBytes).use { response ->
                val code = response.code
                if (code != 200 && code != 206) {
                    throw FileValidationException("Download failed with HTTP $code.")
                }
                val append = existingBytes > 0L && code == 206
                if (code == 206 && !append) {
                    throw FileValidationException("The server returned an invalid partial response.")
                }
                if (append) {
                    val rangeHeader = response.header("Content-Range") ?: ""
                    if (!rangeHeader.startsWith("bytes $existingBytes-")) {
                        throw FileValidationException("The server returned an invalid resume range.")
                    }
                }
                validateContentType(response.header("Content-Type"), book.format)

                val body = response.body ?: throw FileValidationException("Empty server response.")
                val contentLength = body.contentLength()
                if (contentLength >= 0 && contentLength + (if (append) existingBytes else 0L) > MAXIMUM_BOOK_FILE_BYTES) {
                    throw FileValidationException("The book exceeds the 100 MiB limit.")
                }

                var receivedBytes = if (append) existingBytes else 0L
                val buffer = ByteArray(16 * 1024)
                body.byteStream().use { input ->
                    FileOutputStream(partialFile, append).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            receivedBytes += read
                            if (receivedBytes > MAXIMUM_BOOK_FILE_BYTES) {
                                throw FileValidationException("The book exceeds the 100 MiB limit.")
                            }
                            output.write(buffer, 0, read)
                            val progress = if (book.fileSizeBytes <= 0L) 0f
                            else (receivedBytes.toFloat() / book.fileSizeBytes).coerceIn(0f, 1f)
                            repository.saveDownload(
                                bookId = book.id,
                                status = DownloadStatus.DOWNLOADING.wireName,
                                sizeBytes = receivedBytes,
                                progress = progress,
                            )
                            onProgress(progress)
                        }
                        output.flush()
                    }
                }

                if (book.fileSizeBytes > 0L && receivedBytes != book.fileSizeBytes) {
                    throw FileValidationException("The downloaded size does not match the catalogue.")
                }
                val checksum = validator.validateFile(partialFile, book)
                if (finalFile.exists()) finalFile.delete()
                if (!partialFile.renameTo(finalFile)) {
                    partialFile.copyTo(finalFile, overwrite = true)
                    partialFile.delete()
                }
                repository.saveDownload(
                    bookId = book.id,
                    status = DownloadStatus.COMPLETED.wireName,
                    path = finalFile.absolutePath,
                    sizeBytes = receivedBytes,
                    checksum = checksum,
                    progress = 1f,
                )
                onProgress(1f)
            }
        } catch (ex: FileValidationException) {
            partialFile.delete()
            finalFile.delete()
            failDownload(book, ex.reason)
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Exception) {
            if (pauseRequested.remove(book.id)) {
                repository.saveDownload(
                    bookId = book.id,
                    status = DownloadStatus.PAUSED.wireName,
                    sizeBytes = if (partialFile.exists()) partialFile.length() else 0L,
                )
            } else if (cancelRequested.remove(book.id)) {
                partialFile.delete()
                repository.saveDownload(
                    bookId = book.id,
                    status = DownloadStatus.CANCELLED.wireName,
                )
            } else {
                failDownload(book, "Download failed. Check your connection and retry.")
            }
        } finally {
            activeCalls.remove(book.id)
            pauseRequested.remove(book.id)
            cancelRequested.remove(book.id)
        }
    }

    suspend fun pause(bookId: String) = withContext(Dispatchers.IO) {
        pauseRequested.add(bookId)
        activeCalls[bookId]?.cancel()
    }

    suspend fun cancel(bookId: String) = withContext(Dispatchers.IO) {
        cancelRequested.add(bookId)
        activeCalls[bookId]?.cancel()
        val record = repository.getDownload(bookId)
        record?.path?.let { File(it).delete() }
        val safeId = BookFileValidator.sha256Hex(bookId.toByteArray(Charsets.UTF_8))
        BookFormat.entries.forEach { format ->
            File(storageDirectory, "$safeId.${format.extension}.part").delete()
        }
        if (!activeCalls.containsKey(bookId)) {
            repository.saveDownload(bookId = bookId, status = DownloadStatus.CANCELLED.wireName)
        }
    }

    suspend fun delete(bookId: String) = withContext(Dispatchers.IO) {
        cancel(bookId)
        val record = repository.getDownload(bookId)
        record?.path?.let { File(it).delete() }
        repository.saveDownload(bookId = bookId, status = DownloadStatus.CANCELLED.wireName)
    }

    suspend fun getDownloadedSize(): Long = withContext(Dispatchers.IO) {
        if (!storageDirectory.exists()) return@withContext 0L
        storageDirectory.listFiles()
            ?.filter { it.isFile && !it.name.endsWith(".part") }
            ?.sumOf { it.length() }
            ?: 0L
    }

    suspend fun clearDownloads() = withContext(Dispatchers.IO) {
        activeCalls.keys.toList().forEach { id ->
            cancelRequested.add(id)
            activeCalls[id]?.cancel()
        }
        if (storageDirectory.exists()) {
            storageDirectory.listFiles()?.forEach { file ->
                if (file.isFile) file.delete()
            }
        }
        repository.clearDownloads()
    }

    private suspend fun failDownload(book: Book, reason: String) {
        repository.saveDownload(
            bookId = book.id,
            status = DownloadStatus.FAILED.wireName,
            sizeBytes = 0L,
            error = reason,
        )
    }

    private fun downloadUrlCandidates(book: Book): List<String> {
        val match = GUTENBERG_EBOOK_URL.matchEntire(book.fileUrl.trim()) ?: return listOf(book.fileUrl)
        val id = match.groupValues[1]
        return listOf(
            book.fileUrl,
            "https://www.gutenberg.org/cache/epub/$id/pg$id-images.epub",
            "https://www.gutenberg.org/cache/epub/$id/pg$id.epub",
        )
    }

    private fun executeWithFallback(book: Book, existingBytes: Long): okhttp3.Response {
        val urls = if (existingBytes > 0L) listOf(book.fileUrl) else downloadUrlCandidates(book)
        val attempts = if (urls.size > 1) 2 else 1
        var last: okhttp3.Response? = null
        for (url in urls) {
            for (attempt in 0 until attempts) {
                last?.close()
                val builder = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                if (existingBytes > 0L) {
                    builder.header("Range", "bytes=$existingBytes-")
                }
                val call = client.newCall(builder.build())
                activeCalls[book.id] = call
                val response = call.execute()
                if (response.code == 200 || response.code == 206) return response
                last = response
                if (response.code !in 500..599 && response.code != 429) break
                Thread.sleep(1500)
            }
        }
        return last!!
    }

    private fun validateContentType(rawHeader: String?, format: BookFormat) {
        val contentType = rawHeader?.split(';')?.firstOrNull()?.trim()?.lowercase() ?: return
        if (contentType == "application/octet-stream" || contentType == "binary/octet-stream") return
        val allowed = when (format) {
            BookFormat.EPUB -> setOf("application/epub+zip", "application/zip")
            BookFormat.PDF -> setOf("application/pdf")
            BookFormat.CBZ -> setOf(
                "application/vnd.comicbook+zip",
                "application/x-cbz",
                "application/zip",
            )
        }
        if (contentType !in allowed) {
            throw FileValidationException("The server returned an unexpected file type.")
        }
    }

    companion object {
        private const val USER_AGENT = "BookVerse-Android/1.0 (+https://github.com/ahmed-arif-cs/BookVerse)"
        private val GUTENBERG_EBOOK_URL =
            Regex("^https://www\\.gutenberg\\.org/ebooks/(\\d+)\\.epub.*$")

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .build()
    }
}
