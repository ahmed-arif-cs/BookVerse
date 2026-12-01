package com.agcompanies.bookverse.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.agcompanies.bookverse.core.i18n.AppLanguageMode
import com.agcompanies.bookverse.features.catalogue.domain.Book
import com.agcompanies.bookverse.features.catalogue.domain.BookFormat
import com.agcompanies.bookverse.features.catalogue.domain.BookLanguage
import com.agcompanies.bookverse.features.catalogue.domain.CatalogueFilters
import com.agcompanies.bookverse.features.catalogue.domain.CatalogueHome
import com.agcompanies.bookverse.features.catalogue.domain.CataloguePage
import com.agcompanies.bookverse.features.catalogue.domain.CatalogueSyncStatus
import com.agcompanies.bookverse.features.library.data.DownloadEntity
import com.agcompanies.bookverse.features.library.data.DownloadStatus
import com.agcompanies.bookverse.features.library.data.FileValidationException
import com.agcompanies.bookverse.features.library.data.ReadingListEntity
import com.agcompanies.bookverse.features.library.data.WriterDraftEntity
import com.agcompanies.bookverse.features.reader.application.ReaderColorTheme
import com.agcompanies.bookverse.features.reader.application.ReaderFontFamily
import com.agcompanies.bookverse.features.reader.application.ReaderPreferences
import com.agcompanies.bookverse.features.reader.domain.ComicDocument
import com.agcompanies.bookverse.features.reader.domain.ReaderBookmark
import com.agcompanies.bookverse.features.reader.domain.ReaderChapter
import com.agcompanies.bookverse.features.reader.domain.ReaderDocument
import com.agcompanies.bookverse.features.reader.domain.ReaderPosition
import com.agcompanies.bookverse.features.writer.ValidatedWriterAttachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

enum class CatalogueDebugState { AUTOMATIC, LOADING, EMPTY, ERROR, OFFLINE }

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class DiscoverSearchState(
    val queryInput: String = "",
    val debouncedQuery: String = "",
    val filters: CatalogueFilters = CatalogueFilters(),
    val page: Int = 1,
    val pageSize: Int = 4,
)

@OptIn(FlowPreview::class)
class BookVerseViewModel(private val container: AppContainer) : ViewModel() {

    private val _languageMode = MutableStateFlow(container.languageManager.loadMode())
    val languageMode: StateFlow<AppLanguageMode> = _languageMode.asStateFlow()

    private val _reduceEffects = MutableStateFlow(container.performanceMonitor.isReduceEffectsEnabled())
    val reduceEffects: StateFlow<Boolean> = _reduceEffects.asStateFlow()

    private val _showReduceEffectsSuggestion = MutableStateFlow(false)
    val showReduceEffectsSuggestion: StateFlow<Boolean> = _showReduceEffectsSuggestion.asStateFlow()

    private val _debugState = MutableStateFlow(CatalogueDebugState.AUTOMATIC)
    val debugState: StateFlow<CatalogueDebugState> = _debugState.asStateFlow()

    private val _homeLanguage = MutableStateFlow<BookLanguage?>(null)
    val homeLanguage: StateFlow<BookLanguage?> = _homeLanguage.asStateFlow()

    private val _homeCatalogue = MutableStateFlow<UiState<CatalogueHome>>(UiState.Loading)
    val homeCatalogue: StateFlow<UiState<CatalogueHome>> = _homeCatalogue.asStateFlow()

    val catalogueSyncStatus: StateFlow<CatalogueSyncStatus> = container.catalogueRepository.syncStatus

    private val _searchState = MutableStateFlow(DiscoverSearchState())
    val searchState: StateFlow<DiscoverSearchState> = _searchState.asStateFlow()

    private val _rawQuery = MutableStateFlow("")
    private val _searchResults = MutableStateFlow<UiState<CataloguePage>>(UiState.Loading)
    val searchResults: StateFlow<UiState<CataloguePage>> = _searchResults.asStateFlow()

    private val _readerPreferences = MutableStateFlow(container.readerPreferencesStore.load())
    val readerPreferences: StateFlow<ReaderPreferences> = _readerPreferences.asStateFlow()

    val continueReadingBook: StateFlow<Book?> = container.libraryRepository
        .observeContinueReading()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val downloadedBooks: StateFlow<List<Book>> = container.libraryRepository
        .observeDownloadedBooks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val bookmarkedBooks: StateFlow<List<Book>> = container.libraryRepository
        .observeBookmarkedBooks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val readerBookmarks: StateFlow<List<ReaderBookmark>> = container.libraryRepository
        .observeReaderBookmarks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val readingHistory: StateFlow<List<Book>> = container.libraryRepository
        .observeHistoryBooks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val readingLists: StateFlow<List<ReadingListEntity>> = container.libraryRepository
        .observeReadingLists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val downloadedSizeBytes: StateFlow<Long> = container.libraryRepository
        .observeDownloadedSize()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    private val _writerDrafts = MutableStateFlow<List<WriterDraftEntity>>(emptyList())
    val writerDrafts: StateFlow<List<WriterDraftEntity>> = _writerDrafts.asStateFlow()

    init {
        loadHomeCatalogue()
        viewModelScope.launch {
            container.libraryRepository.observeWriterDrafts().collect { list ->
                _writerDrafts.value = list
            }
        }
        viewModelScope.launch {
            _rawQuery
                .debounce(300)
                .collect { debounced ->
                    _searchState.value = _searchState.value.copy(
                        debouncedQuery = debounced,
                        page = 1,
                    )
                }
        }
        viewModelScope.launch {
            combine(
                _searchState,
                _debugState,
            ) { req, _ -> req }
                .collect { req ->
                    executeSearch(req)
                }
        }
        val assessment = container.performanceMonitor.assessDeviceCapability()
        if (assessment.shouldSuggestReduceEffects) {
            _showReduceEffectsSuggestion.value = true
        }
    }

    fun onSlowFramesDetected() {
        if (!_reduceEffects.value && !container.performanceMonitor.isSuggestionDismissed()) {
            _showReduceEffectsSuggestion.value = true
        }
    }

    fun acceptReduceEffectsSuggestion() {
        setReduceEffects(true)
        container.performanceMonitor.markSuggestionDismissed()
        _showReduceEffectsSuggestion.value = false
    }

    fun dismissReduceEffectsSuggestion() {
        container.performanceMonitor.markSuggestionDismissed()
        _showReduceEffectsSuggestion.value = false
    }

    fun setLanguageMode(mode: AppLanguageMode) {
        container.languageManager.saveMode(mode)
        _languageMode.value = mode
    }

    fun setReduceEffects(enabled: Boolean) {
        container.performanceMonitor.setReduceEffectsEnabled(enabled)
        _reduceEffects.value = enabled
    }

    fun setDebugState(state: CatalogueDebugState) {
        _debugState.value = state
    }

    fun selectHomeLanguage(language: BookLanguage?) {
        _homeLanguage.value = language
        loadHomeCatalogue()
    }

    fun loadHomeCatalogue(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _homeCatalogue.value = UiState.Loading
            runCatching {
                if (forceRefresh) {
                    container.catalogueRepository.refresh(force = true)
                }
                container.catalogueRepository.getHome(_homeLanguage.value)
            }.onSuccess {
                _homeCatalogue.value = UiState.Success(it)
            }.onFailure {
                _homeCatalogue.value = UiState.Error(it.message ?: "Error loading catalogue")
            }
        }
    }

    fun setSearchQuery(query: String) {
        _searchState.value = _searchState.value.copy(queryInput = query)
        _rawQuery.value = query
    }

    fun setSearchFilters(filters: CatalogueFilters) {
        _searchState.value = _searchState.value.copy(filters = filters, page = 1)
    }

    fun setSearchPage(page: Int) {
        _searchState.value = _searchState.value.copy(page = page.coerceAtLeast(1))
    }

    fun retrySearch() {
        viewModelScope.launch {
            _searchResults.value = UiState.Loading
            runCatching {
                container.catalogueRepository.refresh(force = true)
            }
            executeSearch(_searchState.value)
        }
    }

    private suspend fun executeSearch(request: DiscoverSearchState) {
        _searchResults.value = UiState.Loading
        runCatching {
            container.catalogueRepository.search(
                query = request.debouncedQuery,
                filters = request.filters,
                page = request.page,
                pageSize = request.pageSize,
            )
        }.onSuccess {
            _searchResults.value = UiState.Success(it)
        }.onFailure {
            _searchResults.value = UiState.Error(it.message ?: "Search unavailable")
        }
    }

    suspend fun getBook(bookId: String): Book? {
        return container.libraryRepository.getBook(bookId)
            ?: container.libraryRepository.getCachedCatalogueBook(bookId)
            ?: container.catalogueRepository.getBook(bookId)
    }

    suspend fun getReportableBooks(): List<Book> {
        val combined = LinkedHashMap<String, Book>()
        downloadedBooks.value.forEach { combined[it.id] = it }
        container.libraryRepository.getCachedCatalogueBooks().take(20).forEach {
            combined.putIfAbsent(it.id, it)
        }
        return combined.values.toList()
    }

    suspend fun submitCopyrightReport(
        bookId: String,
        bookTitle: String,
        source: String,
        reason: String,
    ) {
        container.libraryRepository.saveCopyrightReport(
            bookId = bookId,
            bookTitle = bookTitle,
            source = source,
            reason = reason,
        )
    }

    suspend fun getWriterDraft(id: Long): WriterDraftEntity? =
        container.libraryRepository.getWriterDraft(id)

    suspend fun saveWriterDraft(draft: WriterDraftEntity): Long {
        val id = container.libraryRepository.saveWriterDraft(draft)
        _writerDrafts.value = container.libraryRepository.getWriterDrafts()
        return id
    }

    suspend fun markWriterDraftHandedOff(id: Long) {
        container.libraryRepository.markWriterDraftHandedOff(id)
        _writerDrafts.value = container.libraryRepository.getWriterDrafts()
    }

    suspend fun deleteWriterDraft(id: Long) {
        container.libraryRepository.deleteWriterDraft(id)
        _writerDrafts.value = container.libraryRepository.getWriterDrafts()
    }

    suspend fun importWriterAttachment(
        context: android.content.Context,
        uri: android.net.Uri,
    ): ValidatedWriterAttachment = withContext(Dispatchers.IO) {
        container.writerDraftValidator.importFromUri(context, uri)
    }

    fun observeDownload(bookId: String): Flow<DownloadEntity?> =
        container.libraryRepository.observeDownload(bookId)

    fun observeBookmarked(bookId: String): Flow<Boolean> =
        container.libraryRepository.observeBookmarked(bookId)

    fun observeListBooks(listId: Long): Flow<List<Book>> =
        container.libraryRepository.observeListBooks(listId)

    suspend fun startDownload(book: Book, onProgress: (Float) -> Unit) {
        container.downloadManager.download(book, onProgress)
    }

    suspend fun pauseDownload(bookId: String) {
        container.downloadManager.pause(bookId)
    }

    suspend fun cancelDownload(bookId: String) {
        container.downloadManager.cancel(bookId)
    }

    suspend fun deleteDownload(bookId: String) {
        container.downloadManager.delete(bookId)
    }

    suspend fun clearDownloads() {
        container.downloadManager.clearDownloads()
    }

    suspend fun toggleBookBookmark(book: Book) {
        container.libraryRepository.cacheBook(book)
        container.libraryRepository.toggleBookmark(book.id)
    }

    suspend fun createReadingList(name: String) {
        if (name.isNotBlank()) {
            container.libraryRepository.createReadingList(name)
        }
    }

    suspend fun renameReadingList(id: Long, name: String) {
        if (name.isNotBlank()) {
            container.libraryRepository.renameReadingList(id, name)
        }
    }

    suspend fun deleteReadingList(id: Long) {
        container.libraryRepository.deleteReadingList(id)
    }

    suspend fun getReadingLists(): List<ReadingListEntity> =
        container.libraryRepository.getReadingLists()

    suspend fun addBookToList(listId: Long, book: Book) {
        container.libraryRepository.cacheBook(book)
        container.libraryRepository.addBookToList(listId, book.id)
    }

    fun updateReaderPreferences(transform: (ReaderPreferences) -> ReaderPreferences) {
        val updated = transform(_readerPreferences.value)
        _readerPreferences.value = updated
        container.readerPreferencesStore.save(updated)
    }

    fun setReaderFontSize(size: Float) = updateReaderPreferences {
        it.copy(fontSize = size.coerceIn(16f, 34f))
    }

    fun setReaderFontFamily(family: ReaderFontFamily) = updateReaderPreferences {
        it.copy(fontFamily = family)
    }

    fun setReaderLineHeight(lineHeight: Float) = updateReaderPreferences {
        it.copy(lineHeight = lineHeight.coerceIn(1.4f, 2.5f))
    }

    fun setReaderColorTheme(theme: ReaderColorTheme) = updateReaderPreferences {
        it.copy(colorTheme = theme)
    }

    fun setReaderBrightness(brightness: Float) = updateReaderPreferences {
        it.copy(brightness = brightness.coerceIn(0.55f, 1f))
    }

    suspend fun loadReaderDocument(bookId: String): ReaderDocument {
        val book = getBook(bookId)
            ?: throw FileValidationException("This book is not available offline.")
        val download = container.libraryRepository.getDownload(book.id)
        if (download?.status != DownloadStatus.COMPLETED.wireName || download.path == null) {
            throw FileValidationException("Download this book before opening it in the offline reader.")
        }
        val file = File(download.path)
        var comicDocument: ComicDocument? = null
        var chapters: List<ReaderChapter> = emptyList()

        when (book.format) {
            BookFormat.CBZ -> {
                comicDocument = container.comicLoader.load(download.path, book)
            }
            BookFormat.EPUB -> {
                chapters = container.epubLoader.loadEpub(file, book)
            }
            BookFormat.PDF -> {
                container.epubLoader.validatePdf(file, book)
            }
        }

        container.libraryRepository.cacheBook(book)
        container.libraryRepository.recordHistory(book.id)
        val savedProgress = container.libraryRepository.getProgress(book.id)
        val location = savedProgress?.first ?: when (book.format) {
            BookFormat.CBZ -> ReaderPosition.comic(0)
            BookFormat.PDF -> ReaderPosition.pdf(1)
            BookFormat.EPUB -> ReaderPosition.epub(0, 0f)
        }
        return ReaderDocument(
            book = book,
            filePath = download.path,
            location = location,
            percentage = savedProgress?.second ?: 0f,
            chapters = chapters,
            comicDocument = comicDocument,
        )
    }

    suspend fun saveReaderProgress(bookId: String, location: String, percentage: Float) {
        container.libraryRepository.saveProgress(bookId, location, percentage)
    }

    suspend fun toggleReaderBookmark(bookId: String, location: String): Boolean {
        container.libraryRepository.toggleBookmarkAt(bookId, location)
        val list = container.libraryRepository.getReaderBookmarks()
        return list.any { it.bookId == bookId && it.location == location }
    }

    suspend fun isLocationBookmarked(bookId: String, location: String): Boolean {
        val list = container.libraryRepository.getReaderBookmarks()
        return list.any { it.bookId == bookId && it.location == location }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BookVerseViewModel(container) as T
        }
    }
}
