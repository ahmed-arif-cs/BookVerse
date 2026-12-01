package com.agcompanies.bookverse.features.writer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.agcompanies.bookverse.features.catalogue.domain.Book
import com.agcompanies.bookverse.features.catalogue.domain.BookFormat
import com.agcompanies.bookverse.features.catalogue.domain.BookLanguage
import com.agcompanies.bookverse.features.library.data.BookFileValidator
import com.agcompanies.bookverse.features.library.data.FileValidationException
import java.io.ByteArrayOutputStream
import java.io.File

const val MAXIMUM_WRITER_EMAIL_ATTACHMENT_BYTES: Long = 18L * 1024L * 1024L
const val MAXIMUM_WRITER_TITLE_LENGTH = 140
const val MAXIMUM_WRITER_DESCRIPTION_LENGTH = 1_500
const val MINIMUM_WRITER_INLINE_TEXT_CHARS = 20

enum class WriterSubmissionMode(val wireName: String) {
    TEXT("TEXT"),
    FILE("FILE");

    companion object {
        fun fromWire(value: String): WriterSubmissionMode =
            entries.firstOrNull { it.wireName.equals(value, ignoreCase = true) } ?: TEXT
    }
}

enum class WriterDraftStatus(val wireName: String) {
    DRAFT("DRAFT"),
    HANDED_OFF("HANDED_OFF");

    companion object {
        fun fromWire(value: String): WriterDraftStatus =
            entries.firstOrNull { it.wireName.equals(value, ignoreCase = true) } ?: DRAFT
    }
}

enum class WriterLicenseChoice(val wireCode: String) {
    CC_BY_4_0("CC BY 4.0"),
    CC_BY_SA_4_0("CC BY-SA 4.0"),
    CC0_1_0("CC0 1.0"),
    BOOKVERSE_NON_EXCLUSIVE("BOOKVERSE_NON_EXCLUSIVE");

    companion object {
        fun fromWire(value: String): WriterLicenseChoice =
            entries.firstOrNull { it.wireCode.equals(value, ignoreCase = true) } ?: CC_BY_4_0
    }
}

data class ValidatedWriterAttachment(
    val fileName: String,
    val savedPath: String,
    val format: BookFormat,
    val sizeBytes: Long,
    val checksumSha256: String,
)

enum class WriterFieldError {
    TITLE_REQUIRED,
    TITLE_TOO_LONG,
    AUTHOR_REQUIRED,
    DESCRIPTION_REQUIRED,
    DESCRIPTION_TOO_LONG,
    INLINE_TEXT_TOO_SHORT,
    FILE_REQUIRED,
    FILE_MISSING_ON_DISK,
    AGREEMENT_REQUIRED,
}

data class WriterFormInput(
    val title: String,
    val authorName: String,
    val language: BookLanguage,
    val category: String,
    val description: String,
    val mode: WriterSubmissionMode,
    val inlineText: String,
    val attachment: ValidatedWriterAttachment?,
    val licenseChoice: WriterLicenseChoice,
    val agreementAccepted: Boolean,
)

data class WriterValidationResult(
    val errors: Set<WriterFieldError>,
) {
    val isValid: Boolean get() = errors.isEmpty()
}

fun validateWriterForm(
    input: WriterFormInput,
    verifyAttachmentExists: Boolean = true,
): WriterValidationResult {
    val errors = LinkedHashSet<WriterFieldError>()

    val cleanTitle = input.title.trim()
    if (cleanTitle.isEmpty()) {
        errors.add(WriterFieldError.TITLE_REQUIRED)
    } else if (cleanTitle.length > MAXIMUM_WRITER_TITLE_LENGTH) {
        errors.add(WriterFieldError.TITLE_TOO_LONG)
    }

    if (input.authorName.trim().isEmpty()) {
        errors.add(WriterFieldError.AUTHOR_REQUIRED)
    }

    val cleanDesc = input.description.trim()
    if (cleanDesc.isEmpty()) {
        errors.add(WriterFieldError.DESCRIPTION_REQUIRED)
    } else if (cleanDesc.length > MAXIMUM_WRITER_DESCRIPTION_LENGTH) {
        errors.add(WriterFieldError.DESCRIPTION_TOO_LONG)
    }

    when (input.mode) {
        WriterSubmissionMode.TEXT -> {
            if (input.inlineText.trim().length < MINIMUM_WRITER_INLINE_TEXT_CHARS) {
                errors.add(WriterFieldError.INLINE_TEXT_TOO_SHORT)
            }
        }
        WriterSubmissionMode.FILE -> {
            val att = input.attachment
            if (att == null) {
                errors.add(WriterFieldError.FILE_REQUIRED)
            } else if (verifyAttachmentExists && !File(att.savedPath).exists()) {
                errors.add(WriterFieldError.FILE_MISSING_ON_DISK)
            }
        }
    }

    if (!input.agreementAccepted) {
        errors.add(WriterFieldError.AGREEMENT_REQUIRED)
    }

    return WriterValidationResult(errors = errors)
}

class WriterDraftValidator(
    private val fileValidator: BookFileValidator,
    private val storageDirectory: File,
) {
    fun validateAndStoreBytes(
        rawFileName: String,
        bytes: ByteArray,
    ): ValidatedWriterAttachment {
        val safeName = sanitizeDisplayFileName(rawFileName)
        val format = detectFormat(safeName)
            ?: throw FileValidationException("Unsupported file format. Please choose an .epub, .pdf, or .cbz file.")

        if (bytes.isEmpty()) {
            throw FileValidationException("The selected file is empty.")
        }
        if (bytes.size.toLong() > MAXIMUM_WRITER_EMAIL_ATTACHMENT_BYTES) {
            throw FileValidationException(
                "The selected file exceeds the 18 MiB email attachment limit.",
            )
        }

        val syntheticBook = Book(
            id = "writer-client-validation",
            title = safeName,
            authors = listOf("Writer"),
            language = BookLanguage.EN,
            category = "Stories",
            description = "Client validation check",
            coverUrl = null,
            format = format,
            fileUrl = "https://writer.bookverse.invalid/submission.${format.extension}",
            fileSizeBytes = bytes.size.toLong(),
            checksum = BookFileValidator.UNAVAILABLE_CHECKSUM,
            source = "BookVerse Writer Mode",
            license = "Writer Submission",
            attribution = "Writer",
            permissionStatus = "Pending client check",
            addedAtIso = "2026-11-30T00:00:00Z",
        )

        val sha256 = fileValidator.validateBytes(bytes, syntheticBook)
        if (!storageDirectory.exists()) {
            storageDirectory.mkdirs()
        }
        val destFile = File(storageDirectory, "draft_${System.currentTimeMillis()}_${sha256.take(8)}.${format.extension}")
        destFile.writeBytes(bytes)

        return ValidatedWriterAttachment(
            fileName = safeName,
            savedPath = destFile.absolutePath,
            format = format,
            sizeBytes = bytes.size.toLong(),
            checksumSha256 = sha256,
        )
    }

    fun importFromUri(context: Context, uri: Uri): ValidatedWriterAttachment {
        val displayName = resolveDisplayName(context, uri)
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw FileValidationException("Could not open the selected file.")

        val buffer = ByteArrayOutputStream()
        val chunk = ByteArray(16 * 1024)
        var total = 0L
        stream.use { input ->
            while (true) {
                val read = input.read(chunk)
                if (read <= 0) break
                total += read
                if (total > MAXIMUM_WRITER_EMAIL_ATTACHMENT_BYTES) {
                    throw FileValidationException("The selected file exceeds the 18 MiB email attachment limit.")
                }
                buffer.write(chunk, 0, read)
            }
        }
        return validateAndStoreBytes(displayName, buffer.toByteArray())
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "submission.bin"
    }

    companion object {
        val WRITER_CATEGORIES = listOf("Poetry", "Novels", "Stories", "Comics")

        fun detectFormat(fileName: String): BookFormat? {
            val lower = fileName.trim().lowercase()
            return when {
                lower.endsWith(".epub") -> BookFormat.EPUB
                lower.endsWith(".pdf") -> BookFormat.PDF
                lower.endsWith(".cbz") -> BookFormat.CBZ
                else -> null
            }
        }

        fun sanitizeDisplayFileName(raw: String): String {
            val leaf = raw.replace('\\', '/').substringAfterLast('/').trim()
            val cleaned = leaf.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            return cleaned.ifBlank { "submission.bin" }.take(96)
        }
    }
}
