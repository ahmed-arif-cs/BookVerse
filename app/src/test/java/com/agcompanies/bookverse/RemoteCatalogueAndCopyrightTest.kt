package com.agcompanies.bookverse

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.agcompanies.bookverse.BookAndValidationTest.Companion.ZipInputEntry
import com.agcompanies.bookverse.BookAndValidationTest.Companion.buildZipBytes
import com.agcompanies.bookverse.BookAndValidationTest.Companion.makeBook
import com.agcompanies.bookverse.app.AppContainer
import com.agcompanies.bookverse.app.BookVerseViewModel
import com.agcompanies.bookverse.core.theme.BookVerseTheme
import com.agcompanies.bookverse.features.catalogue.data.CatalogueConfig
import com.agcompanies.bookverse.features.catalogue.data.RemoteCatalogueRepository
import com.agcompanies.bookverse.features.catalogue.domain.BookFormat
import com.agcompanies.bookverse.features.catalogue.domain.CatalogueFilters
import com.agcompanies.bookverse.features.library.data.BookDatabase
import com.agcompanies.bookverse.features.library.data.BookFileValidator
import com.agcompanies.bookverse.features.library.data.FileValidationException
import com.agcompanies.bookverse.features.library.data.LibraryRepository
import com.agcompanies.bookverse.features.settings.SettingsScreen
import com.agcompanies.bookverse.features.settings.buildCopyrightMailtoIntent
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import okio.GzipSink
import okio.buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RemoteCatalogueAndCopyrightTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: BookDatabase
    private lateinit var libraryRepository: LibraryRepository
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, BookDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        libraryRepository = LibraryRepository(db.libraryDao())
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
        db.close()
    }

    private fun testHttpsRedirectClient(): OkHttpClient {
        val redirectInterceptor = Interceptor { chain ->
            val original = chain.request()
            val mapped = server.url(original.url.encodedPath)
            chain.proceed(original.newBuilder().url(mapped).build())
        }
        return OkHttpClient.Builder()
            .addInterceptor(redirectInterceptor)
            .build()
    }

    @Test
    fun `remote catalogue rejects non-HTTPS URLs before network access`() = runTest {
        val repo = RemoteCatalogueRepository(
            libraryRepository = libraryRepository,
            catalogueUrl = "http://insecure.example.org/catalogue.json",
            client = testHttpsRedirectClient(),
        )
        var rejected = false
        try {
            repo.getHome()
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue("Expected non-HTTPS URL rejection", rejected)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `remote catalogue syncs gzip feed, sends ETag on 304, skips bad records, and falls back offline`() = runTest {
        val payload = """
            {
              "version": 1,
              "generatedAt": "2026-11-30T00:00:00Z",
              "books": [
                {
                  "id": "gutenberg-1342",
                  "title": "Pride and Prejudice",
                  "authors": ["Austen, Jane"],
                  "language": "en",
                  "category": "Novels",
                  "description": "Public domain classic.",
                  "coverUrl": "https://www.gutenberg.org/cache/epub/1342/pg1342.cover.medium.jpg",
                  "format": "epub",
                  "fileUrl": "https://www.gutenberg.org/ebooks/1342.epub3.images",
                  "fileSizeBytes": 0,
                  "checksum": "unavailable",
                  "source": "Project Gutenberg via Gutendex",
                  "license": "Public Domain (United States)",
                  "attribution": "Jane Austen",
                  "permissionStatus": "Verified PD",
                  "addedAtIso": "2026-11-30T00:00:00Z",
                  "downloadCount": 50000
                },
                {
                  "id": "bad-http-record",
                  "title": "Bad Book",
                  "authors": ["Nobody"],
                  "language": "en",
                  "category": "Novels",
                  "description": "Should be skipped.",
                  "coverUrl": null,
                  "format": "epub",
                  "fileUrl": "http://insecure.example/bad.epub",
                  "fileSizeBytes": 100,
                  "checksum": "unavailable",
                  "source": "Bad",
                  "license": "Public Domain",
                  "attribution": "Bad",
                  "permissionStatus": "Bad",
                  "addedAtIso": "2026-11-30T00:00:00Z"
                }
              ]
            }
        """.trimIndent()

        val gzipBuffer = Buffer()
        GzipSink(gzipBuffer).buffer().use { it.writeUtf8(payload) }

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Encoding", "gzip")
                .addHeader("ETag", "\"etag-v1\"")
                .setBody(gzipBuffer),
        )
        server.enqueue(MockResponse().setResponseCode(304))

        val repo = RemoteCatalogueRepository(
            libraryRepository = libraryRepository,
            catalogueUrl = "https://catalogue.bookverse.invalid/catalogue.json",
            client = testHttpsRedirectClient(),
        )

        val home = repo.getHome()
        assertEquals(1, home.recentlyAdded.size)
        assertEquals("gutenberg-1342", home.recentlyAdded.single().id)
        assertEquals(1, repo.syncStatus.value.skippedInvalidCount)
        assertFalse(repo.syncStatus.value.isOfflineFallback)

        val firstRequest = server.takeRequest()
        assertEquals(null, firstRequest.getHeader("If-None-Match"))

        // Force refresh -> should send stored ETag and handle 304 cleanly
        repo.refresh(force = true)
        val secondRequest = server.takeRequest()
        assertEquals("\"etag-v1\"", secondRequest.getHeader("If-None-Match"))

        val searchPage = repo.search("Pride", CatalogueFilters(), page = 1, pageSize = 10)
        assertEquals(1, searchPage.totalCount)

        // Fresh repository instance when server returns 500 -> falls back to cached Room books
        server.enqueue(MockResponse().setResponseCode(500))
        val offlineRepo = RemoteCatalogueRepository(
            libraryRepository = libraryRepository,
            catalogueUrl = "https://catalogue.bookverse.invalid/catalogue.json",
            client = testHttpsRedirectClient(),
        )
        val cachedHome = offlineRepo.getHome()
        assertEquals(1, cachedHome.recentlyAdded.size)
        assertTrue(offlineRepo.syncStatus.value.isOfflineFallback)
    }

    @Test
    fun `remote catalogue throws when server fails and Room cache is empty`() = runTest {
        server.enqueue(MockResponse().setResponseCode(503))
        val repo = RemoteCatalogueRepository(
            libraryRepository = libraryRepository,
            catalogueUrl = "https://catalogue.bookverse.invalid/catalogue.json",
            client = testHttpsRedirectClient(),
        )
        var failed = false
        try {
            repo.getHome()
        } catch (_: IOException) {
            failed = true
        }
        assertTrue("Expected IOException when cache is empty and server fails", failed)
    }

    @Test
    fun `validator supports gutenberg epub3 images path and unavailable checksum while rejecting bad hashes`() {
        val validator = BookFileValidator()
        val epubBytes = buildZipBytes(
            listOf(
                ZipInputEntry("mimetype", "application/epub+zip".toByteArray(), stored = true),
                ZipInputEntry("chapter1.xhtml", "<html/>".toByteArray(), stored = false),
            ),
        )
        val book = makeBook(
            format = BookFormat.EPUB,
            url = "https://www.gutenberg.org/ebooks/1342.epub3.images",
            bytes = epubBytes,
        ).copy(checksum = BookFileValidator.UNAVAILABLE_CHECKSUM, fileSizeBytes = 0L)

        val computed = validator.validateBytes(epubBytes, book)
        assertEquals(BookFileValidator.sha256Hex(epubBytes), computed)

        var badHashFailed = false
        try {
            validator.validateBytes(epubBytes, book.copy(checksum = "not-a-valid-sha256"))
        } catch (_: FileValidationException) {
            badHashFailed = true
        }
        assertTrue("Invalid checksum format must still be rejected", badHashFailed)
    }

    @Test
    fun `report copyright builds prefilled mailto intent and persists local report from Settings`() {
        val mailto = buildCopyrightMailtoIntent(
            bookId = "gutenberg-1342",
            bookTitle = "Pride and Prejudice",
            source = "Project Gutenberg via Gutendex",
            reason = "Rights query",
        )
        assertEquals(Intent.ACTION_SENDTO, mailto.action)
        val uriString = mailto.dataString.orEmpty()
        assertTrue(uriString.startsWith("mailto:${CatalogueConfig.COPYRIGHT_REPORT_EMAIL}"))
        assertTrue(uriString.contains("gutenberg-1342"))
        assertTrue(uriString.contains("Pride"))

        val container = AppContainer(
            context = context,
            inMemoryDb = true,
            catalogueRepositoryOverride = com.agcompanies.bookverse.features.catalogue.data.MockCatalogueRepository(),
        )
        val viewModel = BookVerseViewModel(container)

        composeRule.setContent {
            BookVerseTheme {
                SettingsScreen(
                    viewModel = viewModel,
                    onOpenAbout = {},
                )
            }
        }

        composeRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_report_copyright_row"))
        composeRule.onNodeWithTag("settings_report_copyright_row").performClick()
        composeRule.onNodeWithTag("report_copyright_dialog_title").assertIsDisplayed()
        composeRule.onNodeWithTag("report_copyright_id_input").performTextReplacement("ia-sample-9")
        composeRule.onNodeWithTag("report_copyright_title_input").performTextReplacement("Sample Comic")
        composeRule.onNodeWithTag("report_copyright_source_input").performTextReplacement("Internet Archive")
        composeRule.onNodeWithTag("report_copyright_reason_input").performTextReplacement("Test takedown note")
        composeRule.onNodeWithTag("report_copyright_submit_button").performClick()
        composeRule.waitForIdle()

        val saved = runBlocking { container.libraryRepository.getCopyrightReports() }
        assertEquals(1, saved.size)
        val row = saved.single()
        assertEquals("ia-sample-9", row.bookId)
        assertEquals("Sample Comic", row.bookTitle)
        assertEquals("Internet Archive", row.source)
        assertEquals("Test takedown note", row.reason)
        assertNotNull(container.database)
        container.database.close()
    }
}
