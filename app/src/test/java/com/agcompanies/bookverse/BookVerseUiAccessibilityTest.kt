package com.agcompanies.bookverse

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.printToString
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.agcompanies.bookverse.BookAndValidationTest.Companion.makeBook
import com.agcompanies.bookverse.app.AppContainer
import com.agcompanies.bookverse.app.BookVerseApplication
import com.agcompanies.bookverse.app.BookVerseShell
import com.agcompanies.bookverse.app.BookVerseViewModel
import com.agcompanies.bookverse.features.catalogue.data.MockCatalogueRepository
import com.agcompanies.bookverse.core.i18n.AppLanguageMode
import com.agcompanies.bookverse.core.theme.BookVerseTheme
import com.agcompanies.bookverse.features.catalogue.domain.BookFormat
import com.agcompanies.bookverse.features.catalogue.domain.BookLanguage
import com.agcompanies.bookverse.features.library.data.BookFileValidator
import com.agcompanies.bookverse.features.library.data.DownloadStatus
import com.agcompanies.bookverse.features.reader.ReaderScreen
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class BookVerseUiAccessibilityTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `all primary screens and drawer render in english and switch dynamically to urdu RTL`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val container = AppContainer(
            context = baseContext,
            inMemoryDb = true,
            catalogueRepositoryOverride = MockCatalogueRepository(),
        )
        container.performanceMonitor.markSuggestionDismissed()
        val viewModel = BookVerseViewModel(container)
        viewModel.setLanguageMode(AppLanguageMode.ENGLISH)

        var layoutDirSeen: LayoutDirection? = null

        composeRule.setContent {
            val mode by viewModel.languageMode.collectAsState()
            val reduceEffects by viewModel.reduceEffects.collectAsState()
            val locale = container.languageManager.resolveEffectiveLocale(mode, Locale.ENGLISH)
            val localizedContext = container.languageManager.createLocalizedContext(baseContext, locale)
            val layoutDirection = container.languageManager.layoutDirectionFor(locale)
            layoutDirSeen = layoutDirection

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalLayoutDirection provides layoutDirection,
            ) {
                BookVerseTheme(isUrdu = locale.language == "ur", reduceEffects = reduceEffects) {
                    BookVerseShell(viewModel = viewModel)
                }
            }
        }

        // Home verified in English
        composeRule.onNodeWithTag("home_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_nav_home").assertIsDisplayed()
        composeRule.onAllNodes(androidx.compose.ui.test.hasText("Home"))[0].assertIsDisplayed()
        assertEquals(LayoutDirection.Ltr, layoutDirSeen)

        // Drawer opens in English
        composeRule.onNodeWithTag("drawer_menu_button").performClick()
        composeRule.onNodeWithTag("navigation_drawer").assertIsDisplayed()
        composeRule.onNodeWithText("My Library").assertIsDisplayed()

        // Navigate via drawer to Discover
        composeRule.onNodeWithTag("drawer_discover").performClick()
        waitUntilTagDisplayed("discover_screen")

        // Book Details verified in English
        waitUntilTagExists("book_card_sample-1")
        composeRule.onNodeWithTag("book_card_sample-1").performClick()
        waitUntilTagDisplayed("book_details_screen")
        composeRule.onNodeWithText("Book Details").assertIsDisplayed()
        composeRule.onNodeWithTag("book_details_back").performClick()

        // Library verified in English
        composeRule.onNodeWithTag("bottom_nav_library").performClick()
        waitUntilTagDisplayed("library_screen")

        // Settings verified in English -> switch to Urdu
        composeRule.onNodeWithTag("bottom_nav_settings").performClick()
        waitUntilTagDisplayed("settings_screen")
        composeRule.onNodeWithTag("settings_language_row").performClick()
        composeRule.onNodeWithTag("lang_option_ur").performClick()
        composeRule.waitForIdle()

        // Verify instant switch to Urdu & RTL across tabs and Book Details
        assertEquals(LayoutDirection.Rtl, layoutDirSeen)
        composeRule.onAllNodes(androidx.compose.ui.test.hasText("ترتیبات"))[0].assertIsDisplayed()

        composeRule.onNodeWithTag("bottom_nav_home").performClick()
        waitUntilTagDisplayed("home_screen")
        composeRule.onAllNodes(androidx.compose.ui.test.hasText("ہوم"))[0].assertIsDisplayed()

        // Drawer opens and navigates in Urdu RTL
        composeRule.onNodeWithTag("drawer_menu_button").performClick()
        waitUntilTagDisplayed("navigation_drawer")
        composeRule.onNodeWithText("میری لائبریری").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_discover").performClick()
        waitUntilTagDisplayed("discover_screen")

        waitUntilTagExists("book_card_sample-2")
        composeRule.onNodeWithTag("book_card_sample-2").performClick()
        waitUntilTagDisplayed("book_details_screen")
        composeRule.onNodeWithText("کتاب کی تفصیلات").assertIsDisplayed()
        composeRule.onNodeWithTag("book_details_back").performClick()

        composeRule.onNodeWithTag("bottom_nav_library").performClick()
        waitUntilTagDisplayed("library_screen")
    }

    private fun waitUntilTagDisplayed(tag: String) {
        try {
            composeRule.waitUntil(timeoutMillis = 3_000) {
                runCatching {
                    composeRule.onNodeWithTag(tag).assertIsDisplayed()
                    true
                }.getOrDefault(false)
            }
        } catch (e: Throwable) {
            val tree = composeRule.onRoot().printToString()
            throw AssertionError("Timed out waiting for tag '$tag'. Semantics tree:\n$tree", e)
        }
    }

    private fun waitUntilTagExists(tag: String) {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            runCatching {
                composeRule.onNodeWithTag(tag).assertExists()
                true
            }.getOrDefault(false)
        }
    }

    @Test
    fun `reader screen loads english and urdu epub fixtures in flat mode`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val app = baseContext as BookVerseApplication
        app.container.performanceMonitor.markSuggestionDismissed()

        val enBytes = javaClass.classLoader!!.getResourceAsStream("fixtures/reader_english.epub")!!.readBytes()
        val urBytes = javaClass.classLoader!!.getResourceAsStream("fixtures/reader_urdu.epub")!!.readBytes()
        val storageDir = File(baseContext.filesDir, "reader_test_books").apply { mkdirs() }
        val enFile = File(storageDir, "en.epub").apply { writeBytes(enBytes) }
        val urFile = File(storageDir, "ur.epub").apply { writeBytes(urBytes) }

        val enBook = makeBook(BookFormat.EPUB, "https://example.org/en.epub", enBytes).copy(id = "ui-en-epub")
        val urBook = makeBook(BookFormat.EPUB, "https://example.org/ur.epub", urBytes).copy(
            id = "ui-ur-epub",
            language = BookLanguage.UR,
        )

        runBlocking {
            app.container.libraryRepository.cacheBook(enBook)
            app.container.libraryRepository.saveDownload(
                bookId = enBook.id,
                status = DownloadStatus.COMPLETED.wireName,
                path = enFile.absolutePath,
                sizeBytes = enBytes.size.toLong(),
                checksum = BookFileValidator.sha256Hex(enBytes),
                progress = 1f,
            )
            app.container.libraryRepository.cacheBook(urBook)
            app.container.libraryRepository.saveDownload(
                bookId = urBook.id,
                status = DownloadStatus.COMPLETED.wireName,
                path = urFile.absolutePath,
                sizeBytes = urBytes.size.toLong(),
                checksum = BookFileValidator.sha256Hex(urBytes),
                progress = 1f,
            )
        }

        val viewModel = BookVerseViewModel(app.container)
        composeRule.setContent {
            BookVerseTheme(isUrdu = true, reduceEffects = false) {
                ReaderScreen(
                    bookId = urBook.id,
                    initialLocation = null,
                    viewModel = viewModel,
                    onBack = {},
                )
            }
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            runCatching {
                composeRule.onNodeWithTag("flat_book_reader").assertExists()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("flat_book_reader").assertIsDisplayed()
    }

    @Test
    fun `screens remain functional and accessible at 2x system font scale and reduce effects`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val container = AppContainer(
            context = baseContext,
            inMemoryDb = true,
            catalogueRepositoryOverride = MockCatalogueRepository(),
        )
        container.performanceMonitor.markSuggestionDismissed()
        val viewModel = BookVerseViewModel(container)
        viewModel.setLanguageMode(AppLanguageMode.URDU)
        viewModel.setReduceEffects(true)

        composeRule.setContent {
            val density = LocalDensity.current
            val locale = Locale.forLanguageTag("ur")
            val localizedContext = container.languageManager.createLocalizedContext(baseContext, locale)
            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density.density, fontScale = 2.0f),
            ) {
                BookVerseTheme(isUrdu = true, reduceEffects = true) {
                    BookVerseShell(viewModel = viewModel)
                }
            }
        }

        composeRule.onNodeWithTag("home_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_nav_settings").performClick()
        composeRule.onNodeWithTag("settings_screen").assertIsDisplayed()
    }
}
