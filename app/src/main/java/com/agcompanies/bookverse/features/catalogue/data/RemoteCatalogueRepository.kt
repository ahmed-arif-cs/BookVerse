package com.agcompanies.bookverse.features.catalogue.data

import com.agcompanies.bookverse.BuildConfig
import com.agcompanies.bookverse.features.catalogue.domain.Book
import com.agcompanies.bookverse.features.catalogue.domain.BookLanguage
import com.agcompanies.bookverse.features.catalogue.domain.CatalogueFilters
import com.agcompanies.bookverse.features.catalogue.domain.CatalogueHome
import com.agcompanies.bookverse.features.catalogue.domain.CataloguePage
import com.agcompanies.bookverse.features.catalogue.domain.CatalogueRepository
import com.agcompanies.bookverse.features.catalogue.domain.CatalogueSyncStatus
import com.agcompanies.bookverse.features.library.data.BookFileValidator
import com.agcompanies.bookverse.features.library.data.LibraryRepository
import com.agcompanies.bookverse.features.library.data.MAXIMUM_BOOK_FILE_BYTES
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit

class RemoteCatalogueRepository(
    private val libraryRepository: LibraryRepository,
    private val catalogueUrl: String = CatalogueConfig.CATALOGUE_BASE_URL,
    private val client: OkHttpClient = defaultClient(),
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : CatalogueRepository {

    private val syncMutex = Mutex()
    private val _syncStatus = MutableStateFlow(CatalogueSyncStatus())
    override val syncStatus: StateFlow<CatalogueSyncStatus> = _syncStatus.asStateFlow()

    @Volatile
    private var syncedInSession = false

    @Volatile
    private var inMemoryBooks: List<Book> = emptyList()

    override suspend fun refresh(force: Boolean) {
        ensureCatalogueLoaded(force = force)
    }

    override suspend fun getHome(language: BookLanguage?): CatalogueHome {
        val books = ensureCatalogueLoaded(force = false)
        val recentlyAdded = books
            .asSequence()
            .filter { language == null || it.language == language }
            .sortedByDescending { it.addedAtIso }
            .take(HOME_SHELF_LIMIT)
            .toList()

        val urduClassics = books
            .asSequence()
            .filter {
                it.language == BookLanguage.UR &&
                    (language == null || language == BookLanguage.UR)
            }
            .sortedByDescending { it.downloadCount ?: 0 }
            .take(HOME_SHELF_LIMIT)
            .toList()

        val freeEnglishNovels = books
            .asSequence()
            .filter {
                it.language == BookLanguage.EN &&
                    it.category.equals("Novels", ignoreCase = true) &&
                    it.isFree &&
                    (language == null || language == BookLanguage.EN)
            }
            .sortedByDescending { it.downloadCount ?: 0 }
            .take(HOME_SHELF_LIMIT)
            .toList()

        return CatalogueHome(
            recentlyAdded = recentlyAdded,
            urduClassics = urduClassics,
            freeEnglishNovels = freeEnglishNovels,
        )
    }

    override suspend fun search(
        query: String,
        filters: CatalogueFilters,
        page: Int,
        pageSize: Int,
    ): CataloguePage {
        require(page >= 1 && pageSize >= 1) { "page and pageSize must be positive." }
        val books = ensureCatalogueLoaded(force = false)
        val normalized = query.trim().lowercase()
        val matches = books.filter { book ->
            val textMatches = normalized.isEmpty() ||
                book.title.lowercase().contains(normalized) ||
                book.authorLabel.lowercase().contains(normalized) ||
                book.description.lowercase().contains(normalized) ||
                book.category.lowercase().contains(normalized) ||
                book.source.lowercase().contains(normalized)
            textMatches && filters.matches(book)
        }
        val start = (page - 1) * pageSize
        val slice = if (start >= matches.size) emptyList() else matches.drop(start).take(pageSize)
        return CataloguePage(
            books = slice,
            totalCount = matches.size,
            page = page,
            pageSize = pageSize,
        )
    }

    override suspend fun getBook(id: String): Book? {
        libraryRepository.getCachedCatalogueBook(id)?.let { return it }
        inMemoryBooks.firstOrNull { it.id == id }?.let { return it }
        val books = ensureCatalogueLoaded(force = false)
        return books.firstOrNull { it.id == id }
    }

    private suspend fun ensureCatalogueLoaded(force: Boolean): List<Book> = syncMutex.withLock {
        val validUrl = requireHttpsUrl(catalogueUrl)

        if (!force && syncedInSession && inMemoryBooks.isNotEmpty() && _syncStatus.value.lastError == null) {
            return@withLock inMemoryBooks
        }

        val cachedBooks = withContext(dispatcher) { libraryRepository.getCachedCatalogueBooks() }
        val syncMeta = withContext(dispatcher) { libraryRepository.getCatalogueSync() }
        if (cachedBooks.isNotEmpty() && inMemoryBooks.isEmpty()) {
            inMemoryBooks = cachedBooks
        }

        val fetchOutcome = withContext(dispatcher) {
            fetchRemote(
                url = validUrl,
                etag = if (cachedBooks.isNotEmpty()) syncMeta?.etag else null,
            )
        }

        when (fetchOutcome) {
            is FetchOutcome.Updated -> {
                withContext(dispatcher) {
                    libraryRepository.replaceCatalogue(
                        books = fetchOutcome.books,
                        url = validUrl,
                        etag = fetchOutcome.etag,
                        generatedAt = fetchOutcome.generatedAt,
                    )
                }
                inMemoryBooks = fetchOutcome.books
                syncedInSession = true
                _syncStatus.value = CatalogueSyncStatus(
                    isOfflineFallback = false,
                    lastSyncedAtMs = System.currentTimeMillis(),
                    cachedCount = fetchOutcome.books.size,
                    skippedInvalidCount = fetchOutcome.skippedInvalidCount,
                    lastError = null,
                )
                fetchOutcome.books
            }

            is FetchOutcome.NotModified -> {
                if (cachedBooks.isEmpty()) {
                    throw IOException("Server returned 304 Not Modified with an empty local cache.")
                }
                val now = System.currentTimeMillis()
                withContext(dispatcher) {
                    libraryRepository.touchCatalogueSyncTimestamp(validUrl, now)
                }
                inMemoryBooks = cachedBooks
                syncedInSession = true
                _syncStatus.value = CatalogueSyncStatus(
                    isOfflineFallback = false,
                    lastSyncedAtMs = now,
                    cachedCount = cachedBooks.size,
                    skippedInvalidCount = 0,
                    lastError = null,
                )
                cachedBooks
            }

            is FetchOutcome.Failed -> {
                syncedInSession = cachedBooks.isNotEmpty()
                if (cachedBooks.isNotEmpty()) {
                    inMemoryBooks = cachedBooks
                    _syncStatus.value = CatalogueSyncStatus(
                        isOfflineFallback = true,
                        lastSyncedAtMs = syncMeta?.lastSyncedAtMs,
                        cachedCount = cachedBooks.size,
                        skippedInvalidCount = 0,
                        lastError = fetchOutcome.reason,
                    )
                    cachedBooks
                } else {
                    _syncStatus.value = CatalogueSyncStatus(
                        isOfflineFallback = false,
                        lastSyncedAtMs = null,
                        cachedCount = 0,
                        skippedInvalidCount = 0,
                        lastError = fetchOutcome.reason,
                    )
                    throw IOException(fetchOutcome.reason, fetchOutcome.cause)
                }
            }
        }
    }

    private fun fetchRemote(url: String, etag: String?): FetchOutcome {
        return try {
            val requestBuilder = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "BookVerse-Android/${BuildConfig.VERSION_NAME}")
            if (!etag.isNullOrBlank()) {
                requestBuilder.header("If-None-Match", etag)
            }
            client.newCall(requestBuilder.build()).execute().use { response ->
                val finalScheme = response.request.url.scheme
                if (!finalScheme.equals("https", ignoreCase = true) && !allowRedirectSchemeForTest(response)) {
                    return FetchOutcome.Failed("Only HTTPS catalogue URLs are allowed.")
                }
                if (response.code == 304) {
                    return FetchOutcome.NotModified
                }
                if (!response.isSuccessful) {
                    return FetchOutcome.Failed("Catalogue request failed with HTTP ${response.code}.")
                }
                val body = response.body?.string()
                    ?: return FetchOutcome.Failed("Catalogue response was empty.")
                val parsed = parseAndValidateCatalogue(body)
                FetchOutcome.Updated(
                    books = parsed.books,
                    generatedAt = parsed.generatedAt,
                    etag = response.header("ETag"),
                    skippedInvalidCount = parsed.skippedInvalidCount,
                )
            }
        } catch (err: Exception) {
            FetchOutcome.Failed(err.message ?: "Unable to sync catalogue.", err)
        }
    }

    private fun allowRedirectSchemeForTest(response: okhttp3.Response): Boolean {
        val host = response.request.url.host
        return host == "localhost" || host == "127.0.0.1"
    }

    private fun parseAndValidateCatalogue(rawJson: String): ParsedCatalogue {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val versionPrimitive = root["version"] as? JsonPrimitive
        val version = versionPrimitive?.intOrNull ?: 0
        if (version < 1) {
            throw IllegalArgumentException("Invalid catalogue version.")
        }
        val generatedAt = (root["generatedAt"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        val rawBooks = root["books"] as? JsonArray
            ?: throw IllegalArgumentException("Catalogue 'books' array is missing.")

        val validBooks = ArrayList<Book>(rawBooks.size)
        var skipped = 0
        for (element in rawBooks) {
            val obj = element as? JsonObject
            if (obj == null) {
                skipped++
                continue
            }
            val candidate = runCatching { Book.fromJsonObject(obj) }.getOrNull()
            if (candidate == null || !isSafeCatalogueBook(candidate)) {
                skipped++
                continue
            }
            validBooks.add(candidate)
        }

        if (rawBooks.isNotEmpty() && validBooks.isEmpty()) {
            throw IllegalArgumentException("All catalogue entries failed legal or security validation.")
        }

        return ParsedCatalogue(
            generatedAt = generatedAt,
            books = validBooks,
            skippedInvalidCount = skipped,
        )
    }

    private fun isSafeCatalogueBook(book: Book): Boolean {
        if (!isValidHttpsUrl(book.fileUrl)) return false
        val cover = book.coverUrl
        if (!cover.isNullOrBlank() && !isValidHttpsUrl(cover)) return false
        if (book.fileSizeBytes < 0L || book.fileSizeBytes > MAXIMUM_BOOK_FILE_BYTES) return false
        val validChecksum = book.checksum.equals(BookFileValidator.UNAVAILABLE_CHECKSUM, ignoreCase = true) ||
            SHA256_REGEX.matches(book.checksum)
        if (!validChecksum) return false
        return book.source.isNotBlank() &&
            book.license.isNotBlank() &&
            book.attribution.isNotBlank() &&
            book.permissionStatus.isNotBlank()
    }

    private sealed interface FetchOutcome {
        data class Updated(
            val books: List<Book>,
            val generatedAt: String?,
            val etag: String?,
            val skippedInvalidCount: Int,
        ) : FetchOutcome

        data object NotModified : FetchOutcome
        data class Failed(val reason: String, val cause: Throwable? = null) : FetchOutcome
    }

    private data class ParsedCatalogue(
        val generatedAt: String?,
        val books: List<Book>,
        val skippedInvalidCount: Int,
    )

    companion object {
        private const val HOME_SHELF_LIMIT = 10
        private val SHA256_REGEX = Regex("^[a-fA-F0-9]{64}$")
        private val json = Json {
            ignoreUnknownKeys = true
            isLenient = false
        }

        fun requireHttpsUrl(rawUrl: String): String {
            val trimmed = rawUrl.trim()
            if (!isValidHttpsUrl(trimmed)) {
                throw IllegalArgumentException("Only HTTPS catalogue URLs are allowed.")
            }
            return trimmed
        }

        fun isValidHttpsUrl(rawUrl: String): Boolean {
            val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return false
            return uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
        }

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
