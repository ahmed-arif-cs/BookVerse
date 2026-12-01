package com.agcompanies.bookverse.features.settings

import android.text.format.Formatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.agcompanies.bookverse.R
import com.agcompanies.bookverse.app.BookVerseViewModel
import com.agcompanies.bookverse.core.i18n.AppLanguageMode
import com.agcompanies.bookverse.core.theme.AppColors
import com.agcompanies.bookverse.core.theme.AppRadii
import com.agcompanies.bookverse.core.theme.AppSpacing
import com.agcompanies.bookverse.core.theme.LocalReduceEffects
import com.agcompanies.bookverse.features.reader.ReaderSettingsSheet
import com.agcompanies.bookverse.shared.components.PillButton
import com.agcompanies.bookverse.shared.components.PillButtonVariant
import com.agcompanies.bookverse.shared.components.SectionHeader
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun SettingsScreen(
    viewModel: BookVerseViewModel,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenWriterMode: () -> Unit = {},
) {
    val languageMode by viewModel.languageMode.collectAsState()
    val reduceEffects by viewModel.reduceEffects.collectAsState()
    val downloadedBytes by viewModel.downloadedSizeBytes.collectAsState()
    val readerPreferences by viewModel.readerPreferences.collectAsState()

    var showLanguageDialog by remember { mutableStateOf(false) }
    var showReaderDefaults by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showReportCopyrightDialog by remember { mutableStateOf(false) }
    var reportableBooks by remember { mutableStateOf<List<com.agcompanies.bookverse.features.catalogue.domain.Book>>(emptyList()) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val dialogContainer = if (LocalReduceEffects.current) AppColors.Surface else AppColors.GlassSurface

    val systemLangName = if (Locale.getDefault().language == "ur") {
        stringResource(R.string.lang_urdu)
    } else {
        stringResource(R.string.lang_english)
    }
    val currentLanguageLabel = when (languageMode) {
        AppLanguageMode.SYSTEM -> stringResource(R.string.settings_language_system, systemLangName)
        AppLanguageMode.ENGLISH -> stringResource(R.string.settings_language_english)
        AppLanguageMode.URDU -> stringResource(R.string.settings_language_urdu)
    }

    val formattedStorage = Formatter.formatShortFileSize(context, downloadedBytes)

    Scaffold(
        modifier = modifier.testTag("settings_screen"),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .testTag("settings_list"),
                contentPadding = PaddingValues(
                    horizontal = AppSpacing.PageHorizontal,
                    vertical = AppSpacing.Large,
                ),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.Large),
            ) {
                item {
                    SectionHeader(title = stringResource(R.string.settings_section_preferences))
                }

                item {
                    SettingsRowCard(
                        icon = Icons.Outlined.Language,
                        title = stringResource(R.string.settings_language_title),
                        subtitle = currentLanguageLabel,
                        onClick = { showLanguageDialog = true },
                        modifier = Modifier.testTag("settings_language_row"),
                    )
                }

                item {
                    SettingsRowCard(
                        icon = Icons.Outlined.Palette,
                        title = stringResource(R.string.settings_theme_title),
                        subtitle = stringResource(R.string.settings_theme_subtitle),
                    )
                }

                item {
                    SettingsRowCard(
                        icon = Icons.AutoMirrored.Outlined.MenuBook,
                        title = stringResource(R.string.settings_reader_defaults_title),
                        subtitle = stringResource(R.string.settings_reader_defaults_subtitle),
                        onClick = { showReaderDefaults = true },
                        modifier = Modifier.testTag("settings_reader_defaults_row"),
                    )
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(AppRadii.Card),
                        color = AppColors.Surface,
                        border = BorderStroke(1.dp, AppColors.Border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(AppSpacing.Large),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Storage,
                                contentDescription = null,
                                tint = AppColors.PrimaryDark,
                            )
                            Spacer(Modifier.width(AppSpacing.Large))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_storage_title),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = stringResource(R.string.settings_storage_used, formattedStorage),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            Spacer(Modifier.width(AppSpacing.Small))
                            PillButton(
                                label = stringResource(R.string.settings_storage_clear),
                                variant = PillButtonVariant.OUTLINED,
                                enabled = downloadedBytes > 0L,
                                onClick = { showClearDialog = true },
                                modifier = Modifier.testTag("settings_clear_downloads"),
                            )
                        }
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(AppRadii.Card),
                        color = AppColors.Surface,
                        border = BorderStroke(1.dp, AppColors.Border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AppSpacing.Large, vertical = AppSpacing.Medium),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = AppColors.PrimaryDark,
                            )
                            Spacer(Modifier.width(AppSpacing.Large))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_reduce_effects_title),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = stringResource(R.string.settings_reduce_effects_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            Spacer(Modifier.width(AppSpacing.Small))
                            Switch(
                                checked = reduceEffects,
                                onCheckedChange = viewModel::setReduceEffects,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = AppColors.Surface,
                                    checkedTrackColor = AppColors.PrimaryDark,
                                ),
                                modifier = Modifier.testTag("settings_reduce_effects_switch"),
                            )
                        }
                    }
                }

                item {
                    SectionHeader(title = stringResource(R.string.settings_about_section))
                }

                item {
                    SettingsRowCard(
                        icon = Icons.Outlined.Info,
                        title = stringResource(R.string.settings_about_privacy_title),
                        subtitle = stringResource(R.string.settings_about_privacy_subtitle),
                        onClick = onOpenAbout,
                    )
                }

                item {
                    SettingsRowCard(
                        icon = Icons.Outlined.EditNote,
                        title = stringResource(R.string.settings_become_writer_title),
                        subtitle = stringResource(R.string.settings_become_writer_subtitle),
                        onClick = onOpenWriterMode,
                        modifier = Modifier.testTag("settings_become_writer_row"),
                    )
                }

                item {
                    SettingsRowCard(
                        icon = Icons.Outlined.Flag,
                        title = stringResource(R.string.settings_report_copyright_title),
                        subtitle = stringResource(R.string.settings_report_copyright_subtitle),
                        onClick = {
                            reportableBooks = viewModel.downloadedBooks.value
                            showReportCopyrightDialog = true
                            scope.launch {
                                reportableBooks = viewModel.getReportableBooks()
                            }
                        },
                        modifier = Modifier.testTag("settings_report_copyright_row"),
                    )
                }
            }
        }
    }

    if (showLanguageDialog) {
        val options = listOf(
            Triple(
                AppLanguageMode.SYSTEM,
                stringResource(R.string.settings_language_system, systemLangName),
                "lang_option_system",
            ),
            Triple(
                AppLanguageMode.ENGLISH,
                stringResource(R.string.settings_language_english),
                "lang_option_en",
            ),
            Triple(
                AppLanguageMode.URDU,
                stringResource(R.string.settings_language_urdu),
                "lang_option_ur",
            ),
        )
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            containerColor = dialogContainer,
            title = { Text(stringResource(R.string.settings_language_dialog_title)) },
            text = {
                Column {
                    options.forEach { (mode, label, tag) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag(tag)
                                .clickable(role = Role.RadioButton) {
                                    viewModel.setLanguageMode(mode)
                                    showLanguageDialog = false
                                }
                                .padding(vertical = AppSpacing.Small),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = languageMode == mode,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(selectedColor = AppColors.PrimaryDark),
                            )
                            Spacer(Modifier.width(AppSpacing.Medium))
                            Text(text = label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showReaderDefaults) {
        ReaderSettingsSheet(
            preferences = readerPreferences,
            onFontSizeChange = viewModel::setReaderFontSize,
            onFontFamilyChange = viewModel::setReaderFontFamily,
            onLineHeightChange = viewModel::setReaderLineHeight,
            onColorThemeChange = viewModel::setReaderColorTheme,
            onBrightnessChange = viewModel::setReaderBrightness,
            onDismiss = { showReaderDefaults = false },
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = dialogContainer,
            title = { Text(stringResource(R.string.settings_storage_clear_title)) },
            text = { Text(stringResource(R.string.settings_storage_clear_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        scope.launch {
                            viewModel.clearDownloads()
                            snackbarHostState.showSnackbar(context.getString(R.string.settings_storage_cleared))
                        }
                    },
                ) {
                    Text(stringResource(R.string.action_delete), color = AppColors.Error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showReportCopyrightDialog) {
        ReportCopyrightDialog(
            candidateBooks = reportableBooks,
            onDismiss = { showReportCopyrightDialog = false },
            onSubmit = { id, title, source, reason ->
                showReportCopyrightDialog = false
                scope.launch {
                    viewModel.submitCopyrightReport(id, title, source, reason)
                    val intent = buildCopyrightMailtoIntent(id, title, source, reason)
                    runCatching { context.startActivity(intent) }
                    snackbarHostState.showSnackbar(context.getString(R.string.report_copyright_saved))
                }
            },
        )
    }
}

@Composable
private fun SettingsRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(AppRadii.Card),
        color = AppColors.Surface,
        border = BorderStroke(1.dp, AppColors.Border),
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            ),
    ) {
        Row(
            modifier = Modifier.padding(AppSpacing.Large),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AppColors.PrimaryDark,
            )
            Spacer(Modifier.width(AppSpacing.Large))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(text = subtitle, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
