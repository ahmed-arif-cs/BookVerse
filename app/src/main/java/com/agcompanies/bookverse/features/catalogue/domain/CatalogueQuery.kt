package com.agcompanies.bookverse.features.catalogue.domain

data class CatalogueFilters(
    val language: BookLanguage? = null,
    val category: String? = null,
    val freeOnly: Boolean = false,
    val publicDomainOnly: Boolean = false,
    val format: BookFormat? = null,
) {
    fun matches(book: Book): Boolean {
        if (language != null && book.language != language) return false
        if (!category.isNullOrBlank() && !book.category.equals(category, ignoreCase = true)) {
            return false
        }
        if (freeOnly && !book.isFree) return false
        if (publicDomainOnly && !book.isPublicDomain) return false
        if (format != null && book.format != format) return false
        return true
    }
}

data class CataloguePage(
    val books: List<Book>,
    val totalCount: Int,
    val page: Int,
    val pageSize: Int,
) {
    val hasMore: Boolean
        get() = page * pageSize < totalCount
}

data class CatalogueHome(
    val recentlyAdded: List<Book>,
    val urduClassics: List<Book>,
    val freeEnglishNovels: List<Book>,
)

data class CatalogueSyncStatus(
    val isOfflineFallback: Boolean = false,
    val lastSyncedAtMs: Long? = null,
    val cachedCount: Int = 0,
    val skippedInvalidCount: Int = 0,
    val lastError: String? = null,
)
