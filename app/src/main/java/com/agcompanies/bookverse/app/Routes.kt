package com.agcompanies.bookverse.app

import kotlinx.serialization.Serializable

@Serializable
sealed interface BookVerseRoute {
    @Serializable
    data object Home : BookVerseRoute

    @Serializable
    data object Discover : BookVerseRoute

    @Serializable
    data class Library(val initialTabIndex: Int = 0) : BookVerseRoute

    @Serializable
    data object Settings : BookVerseRoute

    @Serializable
    data class BookDetails(val bookId: String) : BookVerseRoute

    @Serializable
    data class Reader(val bookId: String, val initialLocation: String? = null) : BookVerseRoute

    @Serializable
    data class Placeholder(val titleKey: String, val isStub: Boolean = false) : BookVerseRoute

    @Serializable
    data object WriterIntro : BookVerseRoute

    @Serializable
    data class WriterSubmission(val draftId: Long? = null) : BookVerseRoute
}
