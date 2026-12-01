package com.agcompanies.bookverse.features.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.agcompanies.bookverse.R
import com.agcompanies.bookverse.core.theme.AppColors
import com.agcompanies.bookverse.core.theme.AppSpacing
import com.agcompanies.bookverse.core.theme.LocalReduceEffects
import com.agcompanies.bookverse.features.catalogue.data.CatalogueConfig
import com.agcompanies.bookverse.features.catalogue.domain.Book

@Composable
fun ReportCopyrightDialog(
    initialBook: Book? = null,
    candidateBooks: List<Book> = emptyList(),
    onDismiss: () -> Unit,
    onSubmit: (bookId: String, bookTitle: String, source: String, reason: String) -> Unit,
) {
    val defaultBook = initialBook ?: candidateBooks.firstOrNull()
    var bookId by remember(initialBook) { mutableStateOf(defaultBook?.id.orEmpty()) }
    var bookTitle by remember(initialBook) { mutableStateOf(defaultBook?.title.orEmpty()) }
    var source by remember(initialBook) { mutableStateOf(defaultBook?.source.orEmpty()) }
    var reason by remember { mutableStateOf("") }
    var pickerExpanded by remember { mutableStateOf(false) }

    val dialogContainer = if (LocalReduceEffects.current) AppColors.Surface else AppColors.GlassSurface

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dialogContainer,
        title = {
            Text(
                text = stringResource(R.string.report_copyright_dialog_title),
                modifier = Modifier.testTag("report_copyright_dialog_title"),
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.Medium),
            ) {
                Text(
                    text = stringResource(R.string.report_copyright_dialog_desc),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (initialBook == null && candidateBooks.isNotEmpty()) {
                    Box {
                        OutlinedButton(
                            onClick = { pickerExpanded = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("report_copyright_pick_book"),
                        ) {
                            Text(stringResource(R.string.report_copyright_pick_cached))
                        }
                        DropdownMenu(
                            expanded = pickerExpanded,
                            onDismissRequest = { pickerExpanded = false },
                        ) {
                            candidateBooks.forEach { candidate ->
                                DropdownMenuItem(
                                    text = { Text("${candidate.title} (${candidate.id})") },
                                    onClick = {
                                        pickerExpanded = false
                                        bookId = candidate.id
                                        bookTitle = candidate.title
                                        source = candidate.source
                                    },
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = bookId,
                    onValueChange = { bookId = it },
                    label = { Text(stringResource(R.string.report_copyright_book_id_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("report_copyright_id_input"),
                )
                OutlinedTextField(
                    value = bookTitle,
                    onValueChange = { bookTitle = it },
                    label = { Text(stringResource(R.string.report_copyright_book_title_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("report_copyright_title_input"),
                )
                OutlinedTextField(
                    value = source,
                    onValueChange = { source = it },
                    label = { Text(stringResource(R.string.report_copyright_source_label)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("report_copyright_source_input"),
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(stringResource(R.string.report_copyright_reason_label)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("report_copyright_reason_input"),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(bookId, bookTitle, source, reason) },
                enabled = bookId.isNotBlank() || bookTitle.isNotBlank(),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("report_copyright_submit_button"),
            ) {
                Text(stringResource(R.string.report_copyright_submit))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

fun buildCopyrightMailtoIntent(
    bookId: String,
    bookTitle: String,
    source: String,
    reason: String,
    recipientEmail: String = CatalogueConfig.COPYRIGHT_REPORT_EMAIL,
): Intent {
    val cleanId = bookId.trim().ifEmpty { "unspecified" }
    val cleanTitle = bookTitle.trim().ifEmpty { "Unspecified Book" }
    val cleanSource = source.trim().ifEmpty { "Unknown source" }
    val subject = "BookVerse Copyright Report: $cleanTitle ($cleanId)"
    val body = buildString {
        appendLine("BookVerse Copyright / Takedown Report")
        appendLine("Book ID: $cleanId")
        appendLine("Title: $cleanTitle")
        appendLine("Source: $cleanSource")
        if (reason.isNotBlank()) {
            appendLine("Details: ${reason.trim()}")
        }
    }.trim()

    val mailtoUri = Uri.parse(
        "mailto:${recipientEmail.trim()}" +
            "?subject=${Uri.encode(subject)}" +
            "&body=${Uri.encode(body)}",
    )
    return Intent(Intent.ACTION_SENDTO, mailtoUri)
}
