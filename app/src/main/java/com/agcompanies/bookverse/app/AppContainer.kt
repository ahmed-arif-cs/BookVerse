package com.agcompanies.bookverse.app

import android.content.Context
import androidx.room.Room
import com.agcompanies.bookverse.core.i18n.AppLanguageManager
import com.agcompanies.bookverse.core.performance.DevicePerformanceMonitor
import com.agcompanies.bookverse.features.catalogue.data.RemoteCatalogueRepository
import com.agcompanies.bookverse.features.catalogue.domain.CatalogueRepository
import com.agcompanies.bookverse.features.library.data.BookDatabase
import com.agcompanies.bookverse.features.library.data.BookFileValidator
import com.agcompanies.bookverse.features.library.data.DownloadManager
import com.agcompanies.bookverse.features.library.data.LibraryRepository
import com.agcompanies.bookverse.features.reader.application.ReaderPreferencesStore
import com.agcompanies.bookverse.features.reader.data.ComicDocumentLoader
import com.agcompanies.bookverse.features.reader.data.EpubDocumentLoader
import com.agcompanies.bookverse.features.writer.WriterDraftValidator
import java.io.File

open class AppContainer(
    context: Context,
    inMemoryDb: Boolean = false,
    catalogueRepositoryOverride: CatalogueRepository? = null,
) {
    private val appContext = context.applicationContext

    val database: BookDatabase by lazy {
        if (inMemoryDb) {
            Room.inMemoryDatabaseBuilder(appContext, BookDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        } else {
            Room.databaseBuilder(appContext, BookDatabase::class.java, "bookverse.db")
                .addMigrations(BookDatabase.MIGRATION_1_2, BookDatabase.MIGRATION_2_3)
                .build()
        }
    }

    val libraryRepository: LibraryRepository by lazy {
        LibraryRepository(database.libraryDao())
    }

    val catalogueRepository: CatalogueRepository by lazy {
        catalogueRepositoryOverride ?: RemoteCatalogueRepository(libraryRepository = libraryRepository)
    }

    val fileValidator: BookFileValidator by lazy {
        BookFileValidator()
    }

    val downloadManager: DownloadManager by lazy {
        DownloadManager(
            repository = libraryRepository,
            storageDirectory = File(appContext.filesDir, "downloads"),
            validator = fileValidator,
        )
    }

    val epubLoader: EpubDocumentLoader by lazy {
        EpubDocumentLoader(fileValidator)
    }

    val comicLoader: ComicDocumentLoader by lazy {
        ComicDocumentLoader(fileValidator)
    }

    val readerPreferencesStore: ReaderPreferencesStore by lazy {
        ReaderPreferencesStore(appContext)
    }

    val languageManager: AppLanguageManager by lazy {
        AppLanguageManager(appContext)
    }

    val performanceMonitor: DevicePerformanceMonitor by lazy {
        DevicePerformanceMonitor(appContext)
    }

    val writerDraftsDir: File by lazy {
        File(appContext.filesDir, "writer_drafts")
    }

    val writerDraftValidator: WriterDraftValidator by lazy {
        WriterDraftValidator(
            fileValidator = fileValidator,
            storageDirectory = writerDraftsDir,
        )
    }
}
