package com.agcompanies.bookverse.features.library.data

import com.agcompanies.bookverse.features.catalogue.domain.Book
import com.agcompanies.bookverse.features.reader.domain.ReaderBookmark
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LibraryRepository(private val dao: LibraryDao) {

    suspend fun cacheBook(book: Book) {
        dao.upsertBook(
            BookEntity(
                id = book.id,
                title = book.title,
                authors = book.authorLabel,
                language = book.language.code,
                category = book.category,
                metadataJson = book.toJsonString(),
            ),
        )
    }

    suspend fun getBook(bookId: String): Book? {
        return dao.getBook(bookId)?.let { Book.fromJsonString(it.metadataJson) }
    }

    suspend fun replaceCatalogue(
        books: List<Book>,
        url: String,
        etag: String?,
        generatedAt: String?,
        syncedAtMs: Long = System.currentTimeMillis(),
    ) {
        val entities = books.mapIndexed { index, book ->
            CatalogueBookEntity(
                id = book.id,
                title = book.title,
                authors = book.authorLabel,
                language = book.language.code,
                category = book.category,
                metadataJson = book.toJsonString(),
                positionOrder = index,
            )
        }
        dao.replaceCatalogueBooks(entities)
        dao.upsertCatalogueSync(
            CatalogueSyncEntity(
                id = 1,
                url = url,
                etag = etag,
                generatedAt = generatedAt,
                totalCount = books.size,
                lastSyncedAtMs = syncedAtMs,
            ),
        )
    }

    suspend fun getCachedCatalogueBooks(): List<Book> {
        return dao.getAllCatalogueBooks().mapNotNull { entity ->
            runCatching { Book.fromJsonString(entity.metadataJson) }.getOrNull()
        }
    }

    suspend fun getCachedCatalogueBook(bookId: String): Book? {
        val entity = dao.getCatalogueBook(bookId) ?: return null
        return runCatching { Book.fromJsonString(entity.metadataJson) }.getOrNull()
    }

    suspend fun getCatalogueSync(): CatalogueSyncEntity? = dao.getCatalogueSync()

    suspend fun touchCatalogueSyncTimestamp(url: String, syncedAtMs: Long = System.currentTimeMillis()) {
        val existing = dao.getCatalogueSync() ?: return
        dao.upsertCatalogueSync(
            existing.copy(
                url = url,
                lastSyncedAtMs = syncedAtMs,
            ),
        )
    }

    suspend fun saveCopyrightReport(
        bookId: String,
        bookTitle: String,
        source: String,
        reason: String,
    ): Long {
        return dao.insertCopyrightReport(
            CopyrightReportEntity(
                bookId = bookId.trim().ifEmpty { "unspecified" },
                bookTitle = bookTitle.trim().ifEmpty { "Unspecified" },
                source = source.trim().ifEmpty { "Unknown source" },
                reason = reason.trim(),
                createdAtMs = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun getCopyrightReports(): List<CopyrightReportEntity> = dao.getCopyrightReports()

    fun observeWriterDrafts(): Flow<List<WriterDraftEntity>> = dao.observeWriterDrafts()

    suspend fun getWriterDrafts(): List<WriterDraftEntity> = dao.getWriterDrafts()

    suspend fun getWriterDraft(id: Long): WriterDraftEntity? = dao.getWriterDraft(id)

    suspend fun saveWriterDraft(draft: WriterDraftEntity): Long {
        val now = System.currentTimeMillis()
        val existing = if (draft.id > 0L) dao.getWriterDraft(draft.id) else null
        val prepared = draft.copy(
            createdAtMs = existing?.createdAtMs ?: draft.createdAtMs.takeIf { it > 0L } ?: now,
            updatedAtMs = now,
        )
        return dao.insertWriterDraft(prepared)
    }

    suspend fun markWriterDraftHandedOff(id: Long) {
        val now = System.currentTimeMillis()
        dao.updateWriterDraftStatus(
            id = id,
            status = "HANDED_OFF",
            submittedAtMs = now,
            updatedAtMs = now,
        )
    }

    suspend fun deleteWriterDraft(id: Long) {
        val existing = dao.getWriterDraft(id)
        existing?.attachedFilePath?.let { path ->
            runCatching { java.io.File(path).delete() }
        }
        dao.deleteWriterDraft(id)
    }

    suspend fun searchBooks(query: String): List<Book> {
        val trimmed = query.trim()
        val entities = if (trimmed.isEmpty()) {
            dao.getAllBooks()
        } else {
            val matchQuery = trimmed.split(Regex("\\s+"))
                .filter { it.isNotBlank() }
                .joinToString(" AND ") { part ->
                    "\"${part.replace("\"", "\"\"")}\""
                }
            if (matchQuery.isEmpty()) dao.getAllBooks() else dao.searchBooksFts(matchQuery)
        }
        return entities.map { Book.fromJsonString(it.metadataJson) }
    }

    fun observeBookmarked(bookId: String): Flow<Boolean> = dao.observeBookmarked(bookId)

    suspend fun toggleBookmark(bookId: String) {
        if (dao.isBookmarked(bookId)) {
            dao.deleteBookmarksForBook(bookId)
        } else {
            dao.insertBookmark(
                BookmarkEntity(
                    bookId = bookId,
                    location = "book",
                    createdAtMs = System.currentTimeMillis(),
                ),
            )
        }
    }

    suspend fun toggleBookmarkAt(bookId: String, location: String) {
        if (dao.isLocationBookmarked(bookId, location)) {
            dao.deleteBookmarkAt(bookId, location)
        } else {
            dao.insertBookmark(
                BookmarkEntity(
                    bookId = bookId,
                    location = location,
                    createdAtMs = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun observeReaderBookmarks(): Flow<List<ReaderBookmark>> =
        dao.observeReaderBookmarks().map { rows ->
            rows.map {
                ReaderBookmark(
                    bookId = it.bookId,
                    bookTitle = it.bookTitle,
                    location = it.location,
                    createdAtMs = it.createdAtMs,
                )
            }
        }

    suspend fun getReaderBookmarks(): List<ReaderBookmark> =
        dao.getReaderBookmarks().map {
            ReaderBookmark(
                bookId = it.bookId,
                bookTitle = it.bookTitle,
                location = it.location,
                createdAtMs = it.createdAtMs,
            )
        }

    fun observeBookmarkedBooks(): Flow<List<Book>> =
        dao.observeBookmarkedBooks().map { rows -> rows.map { Book.fromJsonString(it.metadataJson) } }

    suspend fun recordHistory(bookId: String) {
        dao.insertHistory(
            ReadingHistoryEntity(
                bookId = bookId,
                openedAtMs = System.currentTimeMillis(),
            ),
        )
    }

    fun observeHistoryBooks(): Flow<List<Book>> =
        dao.observeHistoryBooks().map { rows -> rows.map { Book.fromJsonString(it.metadataJson) } }

    suspend fun saveProgress(bookId: String, location: String, percentage: Float) {
        dao.upsertProgress(
            ReadingProgressEntity(
                bookId = bookId,
                location = location,
                percentage = percentage.coerceIn(0f, 1f),
                updatedAtMs = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun getProgress(bookId: String): Pair<String, Float>? {
        val entity = dao.getProgress(bookId) ?: return null
        return entity.location to entity.percentage
    }

    fun observeContinueReading(): Flow<Book?> =
        dao.observeContinueReading().map { entity -> entity?.let { Book.fromJsonString(it.metadataJson) } }

    suspend fun saveDownload(
        bookId: String,
        status: String,
        path: String? = null,
        sizeBytes: Long = 0L,
        checksum: String? = null,
        progress: Float = 0f,
        error: String? = null,
    ) {
        dao.upsertDownload(
            DownloadEntity(
                bookId = bookId,
                status = status,
                path = path,
                sizeBytes = sizeBytes,
                checksum = checksum,
                progress = progress.coerceIn(0f, 1f),
                error = error,
                updatedAtMs = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun getDownload(bookId: String): DownloadEntity? = dao.getDownload(bookId)

    fun observeDownload(bookId: String): Flow<DownloadEntity?> = dao.observeDownload(bookId)

    fun observeDownloadedBooks(): Flow<List<Book>> =
        dao.observeDownloadedBooks().map { rows -> rows.map { Book.fromJsonString(it.metadataJson) } }

    fun observeDownloadedSize(): Flow<Long> = dao.observeDownloadedSize()

    suspend fun clearDownloads() = dao.clearDownloads()

    suspend fun createReadingList(name: String): Long {
        val now = System.currentTimeMillis()
        return dao.insertReadingList(
            ReadingListEntity(
                name = name.trim(),
                createdAtMs = now,
                updatedAtMs = now,
            ),
        )
    }

    suspend fun renameReadingList(id: Long, name: String) {
        dao.renameReadingList(id = id, name = name.trim(), updatedAtMs = System.currentTimeMillis())
    }

    suspend fun deleteReadingList(id: Long) {
        dao.deleteItemsInList(id)
        dao.deleteReadingList(id)
    }

    fun observeReadingLists(): Flow<List<ReadingListEntity>> = dao.observeReadingLists()

    suspend fun getReadingLists(): List<ReadingListEntity> = dao.getReadingLists()

    suspend fun addBookToList(listId: Long, bookId: String) {
        if (!dao.isBookInList(listId, bookId)) {
            dao.insertListItem(
                ListItemEntity(
                    listId = listId,
                    bookId = bookId,
                    addedAtMs = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun observeListBooks(listId: Long): Flow<List<Book>> =
        dao.observeListBooks(listId).map { rows -> rows.map { Book.fromJsonString(it.metadataJson) } }
}
