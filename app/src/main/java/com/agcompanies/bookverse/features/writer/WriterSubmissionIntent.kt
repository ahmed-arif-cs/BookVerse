package com.agcompanies.bookverse.features.writer

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.agcompanies.bookverse.features.catalogue.data.CatalogueConfig
import com.agcompanies.bookverse.features.library.data.WriterDraftEntity
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.io.File

object WriterSubmissionIntent {

    private val prettyJson = Json { prettyPrint = true }

    fun buildSubmissionMetadataJson(draft: WriterDraftEntity): String {
        val obj: JsonObject = buildJsonObject {
            put("title", JsonPrimitive(draft.title.trim()))
            put("authorName", JsonPrimitive(draft.authorName.trim()))
            put("language", JsonPrimitive(draft.language.trim()))
            put("category", JsonPrimitive(draft.category.trim()))
            put("description", JsonPrimitive(draft.description.trim()))
            put("submissionMode", JsonPrimitive(draft.submissionMode))
            put("licenseChoice", JsonPrimitive(draft.licenseChoice))
            put("agreementAccepted", JsonPrimitive(draft.agreementAccepted))
            if (draft.submissionMode == WriterSubmissionMode.FILE.wireName) {
                put("format", JsonPrimitive(draft.attachedFormat.orEmpty()))
                put("attachedFileName", JsonPrimitive(draft.attachedFileName.orEmpty()))
                put("fileSizeBytes", JsonPrimitive(draft.attachedSizeBytes))
                put("checksumSha256", JsonPrimitive(draft.attachedChecksum.orEmpty()))
            } else {
                put("inlineText", JsonPrimitive(draft.inlineText.trim()))
            }
        }
        return prettyJson.encodeToString(obj)
    }

    fun buildSubmissionBody(draft: WriterDraftEntity): String = buildString {
        appendLine("BookVerse Writer Submission (DRAFT Agreement Confirmed)")
        appendLine("Please keep the JSON block below intact for moderator review.")
        appendLine()
        appendLine("--- SUBMISSION JSON ---")
        appendLine(buildSubmissionMetadataJson(draft))
        appendLine("--- END SUBMISSION JSON ---")
        if (draft.submissionMode == WriterSubmissionMode.FILE.wireName) {
            appendLine()
            appendLine("Attached file: ${draft.attachedFileName ?: "file"} (${draft.attachedSizeBytes} bytes)")
            appendLine("SHA-256: ${draft.attachedChecksum ?: "unavailable"}")
        }
    }.trim()

    fun buildIntent(
        context: Context,
        draft: WriterDraftEntity,
        recipientEmail: String = CatalogueConfig.WRITER_SUBMISSION_EMAIL,
    ): Intent {
        val subject = "BookVerse Writer Submission: ${draft.title.trim()} (${draft.language.uppercase()})"
        val body = buildSubmissionBody(draft)
        val cleanRecipient = recipientEmail.trim()

        if (draft.submissionMode == WriterSubmissionMode.FILE.wireName && !draft.attachedFilePath.isNullOrBlank()) {
            val file = File(draft.attachedFilePath)
            if (file.exists()) {
                val contentUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file,
                )
                val mime = when (draft.attachedFormat?.lowercase()) {
                    "pdf" -> "application/pdf"
                    "epub" -> "application/epub+zip"
                    else -> "application/octet-stream"
                }
                return Intent(Intent.ACTION_SEND).apply {
                    type = mime
                    putExtra(Intent.EXTRA_EMAIL, arrayOf(cleanRecipient))
                    putExtra(Intent.EXTRA_SUBJECT, subject)
                    putExtra(Intent.EXTRA_TEXT, body)
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
        }

        val mailto = Uri.parse(
            "mailto:$cleanRecipient?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}",
        )
        return Intent(Intent.ACTION_SENDTO, mailto)
    }
}
