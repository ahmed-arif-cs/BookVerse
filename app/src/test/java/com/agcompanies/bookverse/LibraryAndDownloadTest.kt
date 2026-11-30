package com.agcompanies.bookverse

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.agcompanies.bookverse.core.performance.DevicePerformanceMonitor
import com.agcompanies.bookverse.features.catalogue.data.MockCatalogueRepository
import com.agcompanies.bookverse.features.library.data.BookDatabase
import com.agcompanies.bookverse.features.library.data.BookFileValidator
import com.agcompanies.bookverse.features.library.data.DownloadManager
import com.agcompanies.bookverse.features.library.data.DownloadStatus
import com.agcompanies.bookverse.features.library.data.LibraryRepository
import com.agcompanies.bookverse.features.reader.application.ReaderColorTheme
import com.agcompanies.bookverse.features.reader.application.ReaderFontFamily
import com.agcompanies.bookverse.features.reader.application.ReaderPreferences
import com.agcompanies.bookverse.features.reader.application.ReaderPreferencesStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LibraryAndDownloadTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var db: BookDatabase
    private lateinit var repo: LibraryRepository
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, BookDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = LibraryRepository(db.libraryDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `room FTS4 search, bookmarks, history, progress, and lists CRUD persist accurately`() = runTest {
        val sampleEn = MockCatalogueRepository.mockBooks.first()
        val sampleUr = MockCatalogueRepository.mockBooks[1]
        repo.cacheBook(sampleEn)
        repo.cacheBook(sampleUr)

        val ftsMatches = repo.searchBooks("Sample")
        assertTrue(ftsMatches.any { it.id == sampleEn.id })

        repo.toggleBookmarkAt(sampleEn.id, "epub:2:0.00")
        val bookmarks = repo.getReaderBookmarks()
        assertEquals(1, bookmarks.size)
        assertEquals("epub:2:0.00", bookmarks.single().location)

        repo.recordHistory(sampleEn.id)
        assertEquals(sampleEn.id, repo.observeHistoryBooks().first().single().id)

        repo.saveProgress(sampleEn.id, "epub:1:0.50", 0.5f)
        assertEquals(sampleEn.id, repo.observeContinueReading().first()?.id)

        val listId = repo.createReadingList("Favorites")
        repo.addBookToList(listId, sampleUr.id)
        assertEquals(listOf(sampleUr), repo.observeListBooks(listId).first())

        repo.renameReadingList(listId, "Urdu Picks")
        assertEquals("Urdu Picks", repo.getReadingLists().single().name)

        repo.deleteReadingList(listId)
        assertTrue(repo.getReadingLists().isEmpty())
    }

    @Test
    fun `download manager rejects non-https URLs and tracks storage clearing`() = runTest {
        val storageDir = File(tempFolder.root, "books").apply { mkdirs() }
        val dm = DownloadManager(repo, storageDir)
        val httpBook = MockCatalogueRepository.mockBooks.first().copy(
            fileUrl = "http://insecure.example.org/book.epub",
        )
        dm.download(httpBook)

        val state = repo.getDownload(httpBook.id)
        assertNotNull(state)
        assertEquals(DownloadStatus.FAILED.wireName, state?.status)
        assertTrue(state?.error?.contains("HTTPS") == true)

        val dummy = File(storageDir, "${BookFileValidator.sha256Hex("x".toByteArray())}.pdf").apply {
            writeBytes("%PDF-1.7".toByteArray())
        }
        assertTrue(dm.getDownloadedSize() >= dummy.length())
        dm.clearDownloads()
        assertEquals(0L, dm.getDownloadedSize())
    }

    @Test
    fun `reader preferences store and performance monitor persist and suggest appropriately`() {
        val prefsStore = ReaderPreferencesStore(context)
        val saved = ReaderPreferences(
            fontSize = 26f,
            fontFamily = ReaderFontFamily.SERIF,
            lineHeight = 2.2f,
            colorTheme = ReaderColorTheme.SEPIA,
            brightness = 0.8f,
        )
        prefsStore.save(saved)
        assertEquals(saved, prefsStore.load())

        val monitor = DevicePerformanceMonitor(context)
        monitor.setReduceEffectsEnabled(false)
        val slowAssess = monitor.assessDeviceCapability(
            slowFrameCount = DevicePerformanceMonitor.SLOW_FRAME_THRESHOLD,
        )
        assertTrue(slowAssess.shouldSuggestReduceEffects)

        monitor.markSuggestionDismissed()
        val afterDismiss = monitor.assessDeviceCapability(
            slowFrameCount = DevicePerformanceMonitor.SLOW_FRAME_THRESHOLD,
        )
        assertFalse(afterDismiss.shouldSuggestReduceEffects)
    }
}
