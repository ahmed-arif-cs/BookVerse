package com.agcompanies.bookverse

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.agcompanies.bookverse.BookAndValidationTest.Companion.ZipInputEntry
import com.agcompanies.bookverse.BookAndValidationTest.Companion.buildZipBytes
import com.agcompanies.bookverse.app.AppContainer
import com.agcompanies.bookverse.app.BookVerseShell
import com.agcompanies.bookverse.app.BookVerseViewModel
import com.agcompanies.bookverse.core.theme.BookVerseTheme
import com.agcompanies.bookverse.features.catalogue.data.CatalogueConfig
import com.agcompanies.bookverse.features.catalogue.data.MockCatalogueRepository
import com.agcompanies.bookverse.features.catalogue.domain.BookFormat
import com.agcompanies.bookverse.features.catalogue.domain.BookLanguage
import com.agcompanies.bookverse.features.library.data.BookDatabase
import com.agcompanies.bookverse.features.library.data.BookFileValidator
import com.agcompanies.bookverse.features.library.data.FileValidationException
import com.agcompanies.bookverse.features.library.data.LibraryRepository
import com.agcompanies.bookverse.features.library.data.WriterDraftEntity
import com.agcompanies.bookverse.features.writer.MAXIMUM_WRITER_EMAIL_ATTACHMENT_BYTES
import com.agcompanies.bookverse.features.writer.ValidatedWriterAttachment
import com.agcompanies.bookverse.features.writer.WriterDraftStatus
import com.agcompanies.bookverse.features.writer.WriterDraftValidator
import com.agcompanies.bookverse.features.writer.WriterFieldError
import com.agcompanies.bookverse.features.writer.WriterFormInput
import com.agcompanies.bookverse.features.writer.WriterLicenseChoice
import com.agcompanies.bookverse.features.writer.WriterSubmissionIntent
import com.agcompanies.bookverse.features.writer.WriterSubmissionMode
import com.agcompanies.bookverse.features.writer.validateWriterForm
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class WriterSubmissionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `form validation enforces required fields, length bounds, file existence, and agreement`() {
        val empty = WriterFormInput(
            title = "  ",
            authorName = "",
            language = BookLanguage.EN,
            category = "Poetry",
            description = "",
            mode = WriterSubmissionMode.TEXT,
            inlineText = "short",
            attachment = null,
            licenseChoice = WriterLicenseChoice.CC_BY_4_0,
            agreementAccepted = false,
        )
        val invalidResult = validateWriterForm(empty)
        assertFalse(invalidResult.isValid)
        assertTrue(WriterFieldError.TITLE_REQUIRED in invalidResult.errors)
        assertTrue(WriterFieldError.AUTHOR_REQUIRED in invalidResult.errors)
        assertTrue(WriterFieldError.DESCRIPTION_REQUIRED in invalidResult.errors)
        assertTrue(WriterFieldError.INLINE_TEXT_TOO_SHORT in invalidResult.errors)
        assertTrue(WriterFieldError.AGREEMENT_REQUIRED in invalidResult.errors)

        val validText = empty.copy(
            title = "Poems of Dawn",
            authorName = "Sara Khan",
            description = "Original bilingual collection of quiet morning poems.",
            inlineText = "This manuscript contains enough original verse for submission.",
            agreementAccepted = true,
        )
        assertTrue(validateWriterForm(validText).isValid)

        val missingFile = validText.copy(
            mode = WriterSubmissionMode.FILE,
            attachment = ValidatedWriterAttachment(
                fileName = "missing.pdf",
                savedPath = "/tmp/does-not-exist-bookverse.pdf",
                format = BookFormat.PDF,
                sizeBytes = 512L,
                checksumSha256 = "a".repeat(64),
            ),
        )
        val missingFileResult = validateWriterForm(missingFile, verifyAttachmentExists = true)
        assertTrue(WriterFieldError.FILE_MISSING_ON_DISK in missingFileResult.errors)
    }

    @Test
    fun `attachment validator accepts valid EPUB and PDF and rejects oversized, fake, traversal, and unsupported files`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempDir = File(context.filesDir, "writer_validator_test_${System.currentTimeMillis()}").apply {
            mkdirs()
        }
        try {
            val validator = WriterDraftValidator(BookFileValidator(), tempDir)

            val pdfBytes = "%PDF-1.7\n1 0 obj<<>>endobj\n%%EOF".toByteArray()
            val storedPdf = validator.validateAndStoreBytes("poem_collection.pdf", pdfBytes)
            assertEquals(BookFormat.PDF, storedPdf.format)
            assertTrue(File(storedPdf.savedPath).exists())
            assertEquals(BookFileValidator.sha256Hex(pdfBytes), storedPdf.checksumSha256)

            val validEpub = buildZipBytes(
                listOf(
                    ZipInputEntry("mimetype", "application/epub+zip".toByteArray(), stored = true),
                    ZipInputEntry("OPS/chapter1.xhtml", "<html><body><p>Hello</p></body></html>".toByteArray(), stored = false),
                ),
            )
            val storedEpub = validator.validateAndStoreBytes("novel.epub", validEpub)
            assertEquals(BookFormat.EPUB, storedEpub.format)
            assertTrue(File(storedEpub.savedPath).exists())

            assertFailsValidation {
                validator.validateAndStoreBytes("malware.exe", byteArrayOf(1, 2, 3))
            }
            assertFailsValidation {
                validator.validateAndStoreBytes("fake.pdf", "not actually a pdf".toByteArray())
            }
            val unsafeZip = buildZipBytes(
                listOf(
                    ZipInputEntry("mimetype", "application/epub+zip".toByteArray(), stored = true),
                    ZipInputEntry("../evil.txt", "bad".toByteArray(), stored = false),
                ),
            )
            assertFailsValidation {
                validator.validateAndStoreBytes("evil.epub", unsafeZip)
            }
            val oversized = ByteArray((MAXIMUM_WRITER_EMAIL_ATTACHMENT_BYTES + 1L).toInt())
            System.arraycopy("%PDF-1.7".toByteArray(), 0, oversized, 0, 8)
            assertFailsValidation {
                validator.validateAndStoreBytes("too_big.pdf", oversized)
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `room persistence saves, updates, marks handed off, deletes files, and migration 2_3 creates table`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BookDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = LibraryRepository(db.libraryDao())
        val draftsDir = File(context.filesDir, "writer_repo_test_${System.currentTimeMillis()}").apply {
            mkdirs()
        }

        try {
            val attached = File(draftsDir, "sample.pdf").apply {
                writeBytes("%PDF-1.7\n%%EOF".toByteArray())
            }
            val id = repo.saveWriterDraft(
                WriterDraftEntity(
                    title = "Morning Echoes",
                    authorName = "Zainab Ali",
                    language = "ur",
                    category = "Poetry",
                    description = "Urdu ghazals written in 2026.",
                    submissionMode = WriterSubmissionMode.FILE.wireName,
                    inlineText = "",
                    attachedFileName = "sample.pdf",
                    attachedFilePath = attached.absolutePath,
                    attachedFormat = "pdf",
                    attachedSizeBytes = attached.length(),
                    attachedChecksum = BookFileValidator.sha256Hex(attached.readBytes()),
                    licenseChoice = WriterLicenseChoice.CC_BY_4_0.wireCode,
                    agreementAccepted = true,
                    status = WriterDraftStatus.DRAFT.wireName,
                    createdAtMs = 100L,
                    updatedAtMs = 100L,
                ),
            )
            val loaded = repo.getWriterDraft(id)
            assertNotNull(loaded)
            assertEquals("Morning Echoes", loaded!!.title)
            assertEquals(WriterDraftStatus.DRAFT.wireName, loaded.status)

            repo.markWriterDraftHandedOff(id)
            val handedOff = repo.getWriterDraft(id)!!
            assertEquals(WriterDraftStatus.HANDED_OFF.wireName, handedOff.status)
            assertNotNull(handedOff.submittedAtMs)

            repo.deleteWriterDraft(id)
            assertEquals(null, repo.getWriterDraft(id))
            assertFalse("Deleting draft should clean up local attachment file", attached.exists())

            // Verify MIGRATION_2_3 SQL executes cleanly on a v2 database schema
            val config = SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null) // in-memory SQLite
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(2) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            // Minimal v2 database before migration 2 -> 3
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    },
                )
                .build()
            val helper = FrameworkSQLiteOpenHelperFactory().create(config)
            val rawDb = helper.writableDatabase
            BookDatabase.MIGRATION_2_3.migrate(rawDb)
            rawDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='writer_drafts'").use { cursor ->
                assertTrue("writer_drafts table must exist after MIGRATION_2_3", cursor.moveToFirst())
            }
            helper.close()
        } finally {
            db.close()
            draftsDir.deleteRecursively()
        }
    }

    @Test
    fun `submission intent builds mailto for inline text and FileProvider share for attachment`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val writerDir = File(context.filesDir, "writer_drafts").apply { mkdirs() }
        val file = File(writerDir, "intent_test.pdf").apply {
            writeBytes("%PDF-1.7\n%%EOF".toByteArray())
        }

        try {
            val textDraft = WriterDraftEntity(
                id = 1L,
                title = "Desert Rain",
                authorName = "Nadia Malik",
                language = "en",
                category = "Stories",
                description = "A short story about monsoon winds.",
                submissionMode = WriterSubmissionMode.TEXT.wireName,
                inlineText = "The rain arrived right before sunset across the dunes.",
                licenseChoice = WriterLicenseChoice.CC0_1_0.wireCode,
                agreementAccepted = true,
                status = WriterDraftStatus.DRAFT.wireName,
                createdAtMs = 1L,
                updatedAtMs = 1L,
            )
            val mailtoIntent = WriterSubmissionIntent.buildIntent(context, textDraft)
            assertEquals(Intent.ACTION_SENDTO, mailtoIntent.action)
            val dataStr = mailtoIntent.data.toString()
            assertTrue(
                "mailto URI must keep @ unencoded: $dataStr",
                dataStr.startsWith("mailto:${CatalogueConfig.WRITER_SUBMISSION_EMAIL}?"),
            )
            val decodedBody = Uri.decode(dataStr)
            assertTrue(decodedBody.contains("Desert Rain"))
            assertTrue(decodedBody.contains("CC0 1.0"))

            val fileDraft = textDraft.copy(
                submissionMode = WriterSubmissionMode.FILE.wireName,
                inlineText = "",
                attachedFileName = "intent_test.pdf",
                attachedFilePath = file.absolutePath,
                attachedFormat = "pdf",
                attachedSizeBytes = file.length(),
                attachedChecksum = BookFileValidator.sha256Hex(file.readBytes()),
            )
            val shareIntent = WriterSubmissionIntent.buildIntent(context, fileDraft)
            assertEquals(Intent.ACTION_SEND, shareIntent.action)
            assertEquals("application/pdf", shareIntent.type)
            val streamUri = shareIntent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            assertNotNull(streamUri)
            assertEquals("content", streamUri!!.scheme)
            assertTrue((shareIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
        } finally {
            file.delete()
        }
    }

    @Test
    fun `compose navigation opens writer intro with limitations card, saves draft, validates, and submits`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val container = AppContainer(
            context = baseContext,
            inMemoryDb = true,
            catalogueRepositoryOverride = MockCatalogueRepository(),
        )
        container.performanceMonitor.markSuggestionDismissed()
        val viewModel = BookVerseViewModel(container)

        composeRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Ltr,
            ) {
                BookVerseTheme(isUrdu = false, reduceEffects = false) {
                    BookVerseShell(viewModel = viewModel)
                }
            }
        }

        // Open drawer -> Become a writer
        composeRule.onNodeWithTag("drawer_menu_button").performClick()
        composeRule.onNodeWithTag("drawer_become_writer").performScrollTo().performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasText("Become a writer")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("writer_intro_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("writer_intro_list").performScrollToNode(hasTestTag("writer_limitations_card"))
        composeRule.onNodeWithTag("writer_limitations_card").assertIsDisplayed()

        // Navigate into form
        composeRule.onNodeWithTag("writer_intro_list").performScrollToNode(hasTestTag("writer_intro_start_cta"))
        composeRule.onNodeWithTag("writer_intro_start_cta").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasText("Submit your work")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("writer_submission_screen").assertIsDisplayed()

        // Submit empty form -> blocked with validation errors
        composeRule.onNodeWithTag("writer_form_list").performScrollToNode(hasTestTag("writer_submit_button"))
        composeRule.onNodeWithTag("writer_submit_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("writer_form_list").performScrollToNode(hasTestTag("writer_err_title"))
        composeRule.onNodeWithTag("writer_err_title").assertIsDisplayed()
        composeRule.onNodeWithTag("writer_form_list").performScrollToNode(hasTestTag("writer_err_agreement"))
        composeRule.onNodeWithTag("writer_err_agreement").assertIsDisplayed()

        // Fill valid fields
        composeRule.onNodeWithTag("writer_form_list").performScrollToNode(hasTestTag("writer_title_input"))
        composeRule.onNodeWithTag("writer_title_input").performTextInput("Emerald Verses")
        composeRule.onNodeWithTag("writer_form_list").performScrollToNode(hasTestTag("writer_author_input"))
        composeRule.onNodeWithTag("writer_author_input").performTextInput("Bilal Ahmad")
        composeRule.onNodeWithTag("writer_form_list").performScrollToNode(hasTestTag("writer_description_input"))
        composeRule.onNodeWithTag("writer_description_input").performTextInput("Short anthology of nature poems.")
        composeRule.onNodeWithTag("writer_form_list").performScrollToNode(hasTestTag("writer_inline_text_input"))
        composeRule.onNodeWithTag("writer_inline_text_input").performTextInput(
            "Quiet rivers carry light across green valleys at dawn.",
        )

        // Save draft locally
        composeRule.onNodeWithTag("writer_form_list").performScrollToNode(hasTestTag("writer_save_draft_button"))
        composeRule.onNodeWithTag("writer_save_draft_button").performClick()
        composeRule.waitUntil(5_000) {
            Thread.sleep(20)
            viewModel.writerDrafts.value.any { it.title == "Emerald Verses" }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("writer_form_list").performScrollToNode(hasText("Draft"))
        composeRule.onAllNodes(hasText("Draft"))[0].assertIsDisplayed()

        // Accept DRAFT agreement and submit -> transitions status to Sent to email app
        composeRule.onNodeWithTag("writer_form_list").performScrollToNode(hasTestTag("writer_agreement_checkbox"))
        composeRule.onNodeWithTag("writer_agreement_checkbox").performClick()
        composeRule.onNodeWithTag("writer_form_list").performScrollToNode(hasTestTag("writer_submit_button"))
        composeRule.onNodeWithTag("writer_submit_button").performClick()
        composeRule.waitUntil(5_000) {
            Thread.sleep(20)
            viewModel.writerDrafts.value.any {
                it.title == "Emerald Verses" && it.status == WriterDraftStatus.HANDED_OFF.wireName
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("writer_form_list")
            .performScrollToNode(hasText("Sent to email app", substring = true))
        composeRule.onAllNodes(hasText("Sent to email app", substring = true))[0].assertIsDisplayed()
    }

    private fun assertFailsValidation(block: () -> Unit) {
        var failed = false
        try {
            block()
        } catch (_: FileValidationException) {
            failed = true
        }
        assertTrue("Expected FileValidationException", failed)
    }
}
