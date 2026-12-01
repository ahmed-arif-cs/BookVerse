package com.agcompanies.bookverse.features.catalogue.data

import com.agcompanies.bookverse.features.catalogue.domain.Book
import com.agcompanies.bookverse.features.catalogue.domain.BookFormat
import com.agcompanies.bookverse.features.catalogue.domain.BookLanguage
import com.agcompanies.bookverse.features.catalogue.domain.CatalogueFilters
import com.agcompanies.bookverse.features.catalogue.domain.CatalogueHome
import com.agcompanies.bookverse.features.catalogue.domain.CataloguePage
import com.agcompanies.bookverse.features.catalogue.domain.CatalogueRepository
import com.agcompanies.bookverse.features.catalogue.domain.CatalogueSyncStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MockCatalogueRepository : CatalogueRepository {

    private val _syncStatus = MutableStateFlow(CatalogueSyncStatus(cachedCount = mockBooks.size))
    override val syncStatus: StateFlow<CatalogueSyncStatus> = _syncStatus.asStateFlow()

    override suspend fun getHome(language: BookLanguage?): CatalogueHome {
        val recentlyAdded = mockBooks
            .filter { language == null || it.language == language }
            .take(5)
        val urduClassics = mockBooks
            .filter {
                it.language == BookLanguage.UR &&
                    (language == null || language == BookLanguage.UR)
            }
            .take(5)
        val freeEnglishNovels = mockBooks
            .filter {
                it.language == BookLanguage.EN &&
                    it.category == "Novels" &&
                    it.isFree &&
                    (language == null || language == BookLanguage.EN)
            }
            .take(5)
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
        val normalized = query.trim().lowercase()
        val matches = mockBooks.filter { book ->
            val textMatches = normalized.isEmpty() ||
                book.title.lowercase().contains(normalized) ||
                book.authorLabel.lowercase().contains(normalized) ||
                book.description.lowercase().contains(normalized) ||
                book.category.lowercase().contains(normalized)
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

    override suspend fun getBook(id: String): Book? = mockBooks.firstOrNull { it.id == id }

    companion object {
        val mockBooks: List<Book> = listOf(
            mockBook(
                id = "sample-1",
                title = "Sample Book 1",
                authors = listOf("Sample Author A"),
                language = BookLanguage.EN,
                category = "Novels",
                description = "MOCK description for the first sample novel.",
                format = BookFormat.EPUB,
                daysAgo = 1,
            ),
            mockBook(
                id = "sample-2",
                title = "نمونہ کتاب ۲",
                authors = listOf("نمونہ مصنف ب"),
                language = BookLanguage.UR,
                category = "Poetry",
                description = "دوسری نمونہ کتاب کی عارضی تفصیل۔",
                format = BookFormat.PDF,
                daysAgo = 2,
            ),
            mockBook(
                id = "sample-3",
                title = "Sample Book 3",
                authors = listOf("Sample Author C"),
                language = BookLanguage.EN,
                category = "Stories",
                description = "MOCK description for the third sample book.",
                format = BookFormat.EPUB,
                daysAgo = 3,
            ),
            mockBook(
                id = "sample-4",
                title = "نمونہ ناول ۴",
                authors = listOf("نمونہ مصنف د"),
                language = BookLanguage.UR,
                category = "Novels",
                description = "چوتھے اردو نمونہ ناول کی عارضی تفصیل۔",
                format = BookFormat.PDF,
                daysAgo = 4,
            ),
            mockBook(
                id = "sample-5",
                title = "Sample Book 5",
                authors = listOf("Sample Author E"),
                language = BookLanguage.EN,
                category = "Comics",
                description = "MOCK description for the fifth sample comic.",
                format = BookFormat.CBZ,
                daysAgo = 5,
            ),
            mockBook(
                id = "sample-6",
                title = "نمونہ افسانے ۶",
                authors = listOf("نمونہ مصنف ف"),
                language = BookLanguage.UR,
                category = "Stories",
                description = "چھٹی اردو نمونہ کتاب کی عارضی تفصیل۔",
                format = BookFormat.EPUB,
                daysAgo = 6,
            ),
            mockBook(
                id = "sample-7",
                title = "Sample Book 7",
                authors = listOf("Sample Author G"),
                language = BookLanguage.EN,
                category = "Novels",
                description = "MOCK description for the seventh sample book.",
                format = BookFormat.PDF,
                daysAgo = 7,
            ),
            mockBook(
                id = "sample-8",
                title = "نمونہ شاعری ۸",
                authors = listOf("نمونہ شاعر ح"),
                language = BookLanguage.UR,
                category = "Poetry",
                description = "آٹھویں اردو نمونہ کتاب کی عارضی تفصیل۔",
                format = BookFormat.EPUB,
                daysAgo = 8,
            ),
        )

        private fun mockBook(
            id: String,
            title: String,
            authors: List<String>,
            language: BookLanguage,
            category: String,
            description: String,
            format: BookFormat,
            daysAgo: Int,
        ) = Book(
            id = id,
            title = title,
            authors = authors,
            language = language,
            category = category,
            description = description,
            coverUrl = null,
            format = format,
            fileUrl = "mock://catalogue/$id",
            fileSizeBytes = 1024L * daysAgo,
            checksum = "MOCK-$id",
            source = "MOCK source — TODO: replace with a verified catalogue source",
            license = "MOCK — Public Domain (fictional; not a real license claim)",
            attribution = "MOCK fixture; no real author or source",
            permissionStatus = "MOCK — no real permission has been granted",
            addedAtIso = "2026-01-0${9 - daysAgo}T00:00:00Z",
            downloadCount = daysAgo * 10,
        )
    }
}
