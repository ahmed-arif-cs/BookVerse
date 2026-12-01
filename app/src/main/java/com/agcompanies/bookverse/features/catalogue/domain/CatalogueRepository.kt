package com.agcompanies.bookverse.features.catalogue.domain

import kotlinx.coroutines.flow.StateFlow

interface CatalogueRepository {
    val syncStatus: StateFlow<CatalogueSyncStatus>

    suspend fun getHome(language: BookLanguage? = null): CatalogueHome

    suspend fun search(
        query: String,
        filters: CatalogueFilters,
        page: Int,
        pageSize: Int,
    ): CataloguePage

    suspend fun getBook(id: String): Book?

    suspend fun refresh(force: Boolean = true) {
        // Default no-op for in-memory test repositories
    }
}
