package com.agcompanies.bookverse.features.writer

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.agcompanies.bookverse.R
import com.agcompanies.bookverse.app.BookVerseViewModel
import com.agcompanies.bookverse.core.theme.AppColors
import com.agcompanies.bookverse.core.theme.AppRadii
import com.agcompanies.bookverse.core.theme.AppSpacing
import com.agcompanies.bookverse.core.theme.UrduFontFamily
import com.agcompanies.bookverse.features.catalogue.domain.BookFormat
import com.agcompanies.bookverse.features.catalogue.domain.BookLanguage
import com.agcompanies.bookverse.features.library.data.WriterDraftEntity
import com.agcompanies.bookverse.shared.components.PillButton
import com.agcompanies.bookverse.shared.components.PillButtonVariant
import com.agcompanies.bookverse.shared.components.SectionHeader
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WriterSubmissionScreen(
    initialDraftId: Long?,
    viewModel: BookVerseViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val drafts by viewModel.writerDrafts.collectAsState()

    var currentDraftId by rememberSaveable { mutableLongStateOf(initialDraftId ?: 0L) }
    var draftCreatedAtMs by rememberSaveable { mutableLongStateOf(0L) }
    var draftStatus by rememberSaveable { mutableStateOf(WriterDraftStatus.DRAFT.wireName) }
    var draftSubmittedAtMs by remember { mutableStateOf<Long?>(null) }

    var title by rememberSaveable { mutableStateOf("") }
    var authorName by rememberSaveable { mutableStateOf("") }
    var languageCode by rememberSaveable { mutableStateOf(BookLanguage.EN.code) }
    var category by rememberSaveable { mutableStateOf(WriterDraftValidator.WRITER_CATEGORIES.first()) }
    var description by rememberSaveable { mutableStateOf("") }
    var modeWire by rememberSaveable { mutableStateOf(WriterSubmissionMode.TEXT.wireName) }
    var inlineText by rememberSaveable { mutableStateOf("") }
    var licenseWire by rememberSaveable { mutableStateOf(WriterLicenseChoice.CC_BY_4_0.wireCode) }
    var agreementAccepted by rememberSaveable { mutableStateOf(false) }

    var attachment by remember { mutableStateOf<ValidatedWriterAttachment?>(null) }
    var persistedAttachmentPath by remember { mutableStateOf<String?>(null) }
    var fileImportError by remember { mutableStateOf<String?>(null) }
    var validationErrors by remember { mutableStateOf<Set<WriterFieldError>>(emptySet()) }
    var isImportingFile by remember { mutableStateOf(false) }

    fun applyDraft(loaded: WriterDraftEntity) {
        currentDraftId = loaded.id
        draftCreatedAtMs = loaded.createdAtMs
        draftStatus = loaded.status
        draftSubmittedAtMs = loaded.submittedAtMs
        title = loaded.title
        authorName = loaded.authorName
        languageCode = if (loaded.language.equals("ur", ignoreCase = true)) {
            BookLanguage.UR.code
        } else {
            BookLanguage.EN.code
        }
        category = loaded.category.ifBlank { WriterDraftValidator.WRITER_CATEGORIES.first() }
        description = loaded.description
        modeWire = WriterSubmissionMode.fromWire(loaded.submissionMode).wireName
        inlineText = loaded.inlineText
        licenseWire = WriterLicenseChoice.fromWire(loaded.licenseChoice).wireCode
        agreementAccepted = loaded.agreementAccepted
        persistedAttachmentPath = loaded.attachedFilePath
        attachment = if (!loaded.attachedFilePath.isNullOrBlank() && !loaded.attachedFormat.isNullOrBlank()) {
            val resolvedFormat = WriterDraftValidator.detectFormat("submission.${loaded.attachedFormat}")
                ?: BookFormat.EPUB
            ValidatedWriterAttachment(
                fileName = loaded.attachedFileName ?: "submission.${loaded.attachedFormat}",
                savedPath = loaded.attachedFilePath,
                format = resolvedFormat,
                sizeBytes = loaded.attachedSizeBytes,
                checksumSha256 = loaded.attachedChecksum.orEmpty(),
            )
        } else {
            null
        }
        fileImportError = null
        validationErrors = emptySet()
    }

    LaunchedEffect(initialDraftId) {
        if (initialDraftId != null && initialDraftId > 0L) {
            viewModel.getWriterDraft(initialDraftId)?.let(::applyDraft)
        }
    }

    val activityResultRegistryOwner = LocalActivityResultRegistryOwner.current
    val openDocumentLauncher = if (activityResultRegistryOwner != null) {
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument(),
        ) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            isImportingFile = true
            fileImportError = null
            scope.launch {
                runCatching {
                    viewModel.importWriterAttachment(context, uri)
                }.onSuccess { imported ->
                    val previous = attachment
                    if (previous != null && previous.savedPath != persistedAttachmentPath && previous.savedPath != imported.savedPath) {
                        runCatching { File(previous.savedPath).delete() }
                    }
                    attachment = imported
                    validationErrors = validationErrors - setOf(
                        WriterFieldError.FILE_REQUIRED,
                        WriterFieldError.FILE_MISSING_ON_DISK,
                    )
                }.onFailure { err ->
                    fileImportError = err.message ?: context.getString(R.string.writer_err_file_required)
                }
                isImportingFile = false
            }
        }
    } else {
        null
    }

    fun buildDraftEntity(targetStatus: String = draftStatus): WriterDraftEntity {
        val now = System.currentTimeMillis()
        val chosenAttachment = attachment
        return WriterDraftEntity(
            id = currentDraftId,
            title = title.trim(),
            authorName = authorName.trim(),
            language = languageCode,
            category = category,
            description = description.trim(),
            submissionMode = modeWire,
            inlineText = inlineText,
            attachedFileName = chosenAttachment?.fileName,
            attachedFilePath = chosenAttachment?.savedPath,
            attachedFormat = chosenAttachment?.format?.extension,
            attachedSizeBytes = chosenAttachment?.sizeBytes ?: 0L,
            attachedChecksum = chosenAttachment?.checksumSha256,
            licenseChoice = licenseWire,
            agreementAccepted = agreementAccepted,
            status = targetStatus,
            createdAtMs = draftCreatedAtMs.takeIf { it > 0L } ?: now,
            updatedAtMs = now,
            submittedAtMs = draftSubmittedAtMs,
        )
    }

    fun currentFormInput(): WriterFormInput = WriterFormInput(
        title = title,
        authorName = authorName,
        language = if (languageCode == BookLanguage.UR.code) BookLanguage.UR else BookLanguage.EN,
        category = category,
        description = description,
        mode = WriterSubmissionMode.fromWire(modeWire),
        inlineText = inlineText,
        attachment = attachment,
        licenseChoice = WriterLicenseChoice.fromWire(licenseWire),
        agreementAccepted = agreementAccepted,
    )

    BackHandler(onBack = onBack)

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = AppColors.Secondary,
        selectedLabelColor = AppColors.DeepTeal,
    )
    val selectedLanguage = if (languageCode == BookLanguage.UR.code) BookLanguage.UR else BookLanguage.EN
    val selectedMode = WriterSubmissionMode.fromWire(modeWire)
    val selectedLicense = WriterLicenseChoice.fromWire(licenseWire)
    val manuscriptTextStyle = if (selectedLanguage == BookLanguage.UR) {
        MaterialTheme.typography.bodyLarge.copy(fontFamily = UrduFontFamily)
    } else {
        MaterialTheme.typography.bodyLarge
    }

    Scaffold(
        modifier = modifier.testTag("writer_submission_screen"),
        containerColor = AppColors.Background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.writer_form_title)) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("writer_form_back"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = AppColors.Background,
                    titleContentColor = AppColors.TextPrimary,
                ),
            )
        },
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
                    .testTag("writer_form_list"),
                contentPadding = PaddingValues(
                    horizontal = AppSpacing.PageHorizontal,
                    vertical = AppSpacing.Large,
                ),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.Large),
            ) {
                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = {
                            title = it
                            validationErrors = validationErrors - setOf(
                                WriterFieldError.TITLE_REQUIRED,
                                WriterFieldError.TITLE_TOO_LONG,
                            )
                        },
                        label = { Text(stringResource(R.string.writer_field_title)) },
                        singleLine = true,
                        isError = WriterFieldError.TITLE_REQUIRED in validationErrors ||
                            WriterFieldError.TITLE_TOO_LONG in validationErrors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("writer_title_input"),
                    )
                    if (WriterFieldError.TITLE_REQUIRED in validationErrors) {
                        WriterErrorText(
                            text = stringResource(R.string.writer_err_title_required),
                            tag = "writer_err_title",
                        )
                    } else if (WriterFieldError.TITLE_TOO_LONG in validationErrors) {
                        WriterErrorText(
                            text = stringResource(R.string.writer_err_title_too_long),
                            tag = "writer_err_title",
                        )
                    }
                }

                item {
                    OutlinedTextField(
                        value = authorName,
                        onValueChange = {
                            authorName = it
                            validationErrors = validationErrors - WriterFieldError.AUTHOR_REQUIRED
                        },
                        label = { Text(stringResource(R.string.writer_field_author)) },
                        singleLine = true,
                        isError = WriterFieldError.AUTHOR_REQUIRED in validationErrors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("writer_author_input"),
                    )
                    if (WriterFieldError.AUTHOR_REQUIRED in validationErrors) {
                        WriterErrorText(
                            text = stringResource(R.string.writer_err_author_required),
                            tag = "writer_err_author",
                        )
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.Small)) {
                        Text(
                            text = stringResource(R.string.writer_field_language),
                            style = MaterialTheme.typography.titleSmall,
                            color = AppColors.TextPrimary,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.Small)) {
                            FilterChip(
                                selected = selectedLanguage == BookLanguage.EN,
                                onClick = { languageCode = BookLanguage.EN.code },
                                label = { Text(stringResource(R.string.lang_english)) },
                                colors = chipColors,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("writer_lang_en"),
                            )
                            FilterChip(
                                selected = selectedLanguage == BookLanguage.UR,
                                onClick = { languageCode = BookLanguage.UR.code },
                                label = { Text(stringResource(R.string.lang_urdu)) },
                                colors = chipColors,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("writer_lang_ur"),
                            )
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.Small)) {
                        Text(
                            text = stringResource(R.string.writer_field_category),
                            style = MaterialTheme.typography.titleSmall,
                            color = AppColors.TextPrimary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.Small),
                            verticalArrangement = Arrangement.spacedBy(AppSpacing.XSmall),
                        ) {
                            WriterDraftValidator.WRITER_CATEGORIES.forEach { cat ->
                                FilterChip(
                                    selected = category == cat,
                                    onClick = { category = cat },
                                    label = { Text(localizedCategoryLabel(cat)) },
                                    colors = chipColors,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("writer_cat_${cat.lowercase()}"),
                                )
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = description,
                        onValueChange = {
                            description = it
                            validationErrors = validationErrors - setOf(
                                WriterFieldError.DESCRIPTION_REQUIRED,
                                WriterFieldError.DESCRIPTION_TOO_LONG,
                            )
                        },
                        label = { Text(stringResource(R.string.writer_field_description)) },
                        minLines = 2,
                        maxLines = 4,
                        isError = WriterFieldError.DESCRIPTION_REQUIRED in validationErrors ||
                            WriterFieldError.DESCRIPTION_TOO_LONG in validationErrors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("writer_description_input"),
                    )
                    if (WriterFieldError.DESCRIPTION_REQUIRED in validationErrors) {
                        WriterErrorText(
                            text = stringResource(R.string.writer_err_description_required),
                            tag = "writer_err_description",
                        )
                    } else if (WriterFieldError.DESCRIPTION_TOO_LONG in validationErrors) {
                        WriterErrorText(
                            text = stringResource(R.string.writer_err_description_too_long),
                            tag = "writer_err_description",
                        )
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.Small)) {
                        Text(
                            text = stringResource(R.string.writer_mode_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = AppColors.TextPrimary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.Small),
                            verticalArrangement = Arrangement.spacedBy(AppSpacing.XSmall),
                        ) {
                            FilterChip(
                                selected = selectedMode == WriterSubmissionMode.TEXT,
                                onClick = {
                                    modeWire = WriterSubmissionMode.TEXT.wireName
                                    validationErrors = validationErrors - setOf(
                                        WriterFieldError.FILE_REQUIRED,
                                        WriterFieldError.FILE_MISSING_ON_DISK,
                                    )
                                },
                                label = { Text(stringResource(R.string.writer_mode_text)) },
                                colors = chipColors,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("writer_mode_text"),
                            )
                            FilterChip(
                                selected = selectedMode == WriterSubmissionMode.FILE,
                                onClick = {
                                    modeWire = WriterSubmissionMode.FILE.wireName
                                    validationErrors = validationErrors - WriterFieldError.INLINE_TEXT_TOO_SHORT
                                },
                                label = { Text(stringResource(R.string.writer_mode_file)) },
                                colors = chipColors,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("writer_mode_file"),
                            )
                        }
                    }
                }

                if (selectedMode == WriterSubmissionMode.TEXT) {
                    item {
                        OutlinedTextField(
                            value = inlineText,
                            onValueChange = {
                                inlineText = it
                                validationErrors = validationErrors - WriterFieldError.INLINE_TEXT_TOO_SHORT
                            },
                            label = { Text(stringResource(R.string.writer_field_inline_text)) },
                            textStyle = manuscriptTextStyle,
                            minLines = 6,
                            maxLines = 12,
                            isError = WriterFieldError.INLINE_TEXT_TOO_SHORT in validationErrors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("writer_inline_text_input"),
                        )
                        if (WriterFieldError.INLINE_TEXT_TOO_SHORT in validationErrors) {
                            WriterErrorText(
                                text = stringResource(R.string.writer_err_text_too_short),
                                tag = "writer_err_text",
                            )
                        }
                    }
                } else {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.Small)) {
                            PillButton(
                                label = stringResource(R.string.writer_pick_file_button),
                                icon = Icons.Outlined.AttachFile,
                                variant = PillButtonVariant.OUTLINED,
                                enabled = !isImportingFile,
                                onClick = {
                                    val launcher = openDocumentLauncher
                                    if (launcher != null) {
                                        launcher.launch(
                                            arrayOf(
                                                "application/epub+zip",
                                                "application/pdf",
                                                "application/x-cbz",
                                                "application/zip",
                                                "application/octet-stream",
                                            ),
                                        )
                                    } else {
                                        fileImportError = context.getString(R.string.writer_err_file_required)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("writer_pick_file_button"),
                            )

                            attachment?.let { chosen ->
                                val sizeFormatted = Formatter.formatShortFileSize(context, chosen.sizeBytes)
                                Surface(
                                    shape = RoundedCornerShape(AppRadii.Card),
                                    color = AppColors.Surface,
                                    border = BorderStroke(1.dp, AppColors.Primary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("writer_file_summary"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(AppSpacing.Medium),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.CheckCircle,
                                            contentDescription = null,
                                            tint = AppColors.Success,
                                        )
                                        Spacer(Modifier.width(AppSpacing.Small))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stringResource(
                                                    R.string.writer_file_selected_summary,
                                                    chosen.fileName,
                                                    chosen.format.extension.uppercase(),
                                                    sizeFormatted,
                                                ),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = AppColors.TextPrimary,
                                            )
                                            Text(
                                                text = "${stringResource(R.string.writer_file_checksum_label)}: ${chosen.checksumSha256.take(16)}…",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = AppColors.TextSecondary,
                                            )
                                        }
                                    }
                                }
                            }

                            fileImportError?.let { err ->
                                WriterErrorText(text = err, tag = "writer_file_error")
                            }
                            if (WriterFieldError.FILE_REQUIRED in validationErrors) {
                                WriterErrorText(
                                    text = stringResource(R.string.writer_err_file_required),
                                    tag = "writer_err_file",
                                )
                            } else if (WriterFieldError.FILE_MISSING_ON_DISK in validationErrors) {
                                WriterErrorText(
                                    text = stringResource(R.string.writer_err_file_missing),
                                    tag = "writer_err_file",
                                )
                            }
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.Small)) {
                        Text(
                            text = stringResource(R.string.writer_license_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = AppColors.TextPrimary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.Small),
                            verticalArrangement = Arrangement.spacedBy(AppSpacing.XSmall),
                        ) {
                            WriterLicenseChoice.entries.forEach { choice ->
                                FilterChip(
                                    selected = selectedLicense == choice,
                                    onClick = { licenseWire = choice.wireCode },
                                    label = { Text(licenseLabel(choice)) },
                                    colors = chipColors,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("writer_license_${choice.name}"),
                                )
                            }
                        }
                    }
                }

                item {
                    WriterInfoCard(
                        icon = Icons.Outlined.Lock,
                        iconTint = AppColors.PrimaryDark,
                        borderColor = AppColors.Border,
                        title = stringResource(R.string.writer_privacy_title),
                        body = stringResource(R.string.writer_privacy_body),
                    )
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(AppRadii.Card),
                        color = AppColors.Surface,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (WriterFieldError.AGREEMENT_REQUIRED in validationErrors) {
                                AppColors.Error
                            } else {
                                AppColors.Border
                            },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(AppSpacing.Large)) {
                            Text(
                                text = stringResource(R.string.writer_agreement_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = AppColors.TextPrimary,
                            )
                            Spacer(Modifier.height(AppSpacing.Small))
                            Text(
                                text = stringResource(R.string.writer_agreement_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = AppColors.TextSecondary,
                            )
                            Spacer(Modifier.height(AppSpacing.Medium))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("writer_agreement_checkbox")
                                    .clickable(role = Role.Checkbox) {
                                        agreementAccepted = !agreementAccepted
                                        if (agreementAccepted) {
                                            validationErrors = validationErrors - WriterFieldError.AGREEMENT_REQUIRED
                                        }
                                    },
                            ) {
                                Checkbox(
                                    checked = agreementAccepted,
                                    onCheckedChange = null,
                                    colors = CheckboxDefaults.colors(checkedColor = AppColors.PrimaryDark),
                                )
                                Spacer(Modifier.width(AppSpacing.Small))
                                Text(
                                    text = stringResource(R.string.writer_agreement_checkbox),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AppColors.TextPrimary,
                                )
                            }
                            if (WriterFieldError.AGREEMENT_REQUIRED in validationErrors) {
                                WriterErrorText(
                                    text = stringResource(R.string.writer_err_agreement_required),
                                    tag = "writer_err_agreement",
                                )
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.Medium),
                    ) {
                        PillButton(
                            label = stringResource(R.string.writer_save_draft),
                            icon = Icons.Outlined.Save,
                            variant = PillButtonVariant.OUTLINED,
                            onClick = {
                                scope.launch {
                                    val savedId = viewModel.saveWriterDraft(
                                        buildDraftEntity(targetStatus = WriterDraftStatus.DRAFT.wireName),
                                    )
                                    currentDraftId = savedId
                                    draftStatus = WriterDraftStatus.DRAFT.wireName
                                    persistedAttachmentPath = attachment?.savedPath
                                    snackbarHostState.showSnackbar(
                                        context.getString(R.string.writer_draft_saved_msg),
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("writer_save_draft_button"),
                        )

                        PillButton(
                            label = stringResource(R.string.writer_submit_email),
                            icon = Icons.Outlined.Email,
                            variant = PillButtonVariant.PRIMARY,
                            onClick = {
                                val result = validateWriterForm(currentFormInput())
                                if (!result.isValid) {
                                    validationErrors = result.errors
                                    return@PillButton
                                }
                                validationErrors = emptySet()
                                scope.launch {
                                    val savedId = viewModel.saveWriterDraft(
                                        buildDraftEntity(targetStatus = WriterDraftStatus.DRAFT.wireName),
                                    )
                                    currentDraftId = savedId
                                    persistedAttachmentPath = attachment?.savedPath
                                    viewModel.markWriterDraftHandedOff(savedId)
                                    draftStatus = WriterDraftStatus.HANDED_OFF.wireName
                                    val updated = viewModel.getWriterDraft(savedId)
                                        ?: buildDraftEntity(targetStatus = WriterDraftStatus.HANDED_OFF.wireName)
                                            .copy(id = savedId)
                                    val intent = WriterSubmissionIntent.buildIntent(context, updated)
                                    val launched = runCatching { context.startActivity(intent) }.isSuccess
                                    snackbarHostState.showSnackbar(
                                        context.getString(
                                            if (launched) {
                                                R.string.writer_email_opened_msg
                                            } else {
                                                R.string.writer_no_email_app_msg
                                            },
                                        ),
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("writer_submit_button"),
                        )
                    }
                }

                item {
                    SectionHeader(
                        title = stringResource(R.string.writer_drafts_section_title),
                        modifier = Modifier.testTag("writer_drafts_list"),
                        action = {
                            Text(
                                text = stringResource(R.string.writer_drafts_count, drafts.size),
                                style = MaterialTheme.typography.labelLarge,
                                color = AppColors.PrimaryDark,
                            )
                        },
                    )
                }

                if (drafts.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(AppRadii.Card),
                            color = AppColors.Surface,
                            border = BorderStroke(1.dp, AppColors.Border),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(R.string.writer_drafts_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = AppColors.TextSecondary,
                                modifier = Modifier.padding(AppSpacing.Large),
                            )
                        }
                    }
                } else {
                    items(drafts, key = { it.id }) { draft ->
                        WriterDraftRowCard(
                            draft = draft,
                            onEdit = { applyDraft(draft) },
                            onDelete = {
                                scope.launch {
                                    if (currentDraftId == draft.id) {
                                        currentDraftId = 0L
                                        persistedAttachmentPath = null
                                    }
                                    viewModel.deleteWriterDraft(draft.id)
                                }
                            },
                            editTag = "writer_edit_draft_${draft.id}",
                            deleteTag = "writer_delete_draft_${draft.id}",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WriterErrorText(
    text: String,
    tag: String,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = AppColors.Error,
        modifier = Modifier
            .padding(top = AppSpacing.XSmall)
            .testTag(tag),
    )
}

@Composable
private fun localizedCategoryLabel(category: String): String = when (category) {
    "Poetry" -> stringResource(R.string.category_poetry)
    "Novels" -> stringResource(R.string.category_novels)
    "Stories" -> stringResource(R.string.category_stories)
    "Comics" -> stringResource(R.string.category_comics)
    else -> category
}

@Composable
private fun licenseLabel(choice: WriterLicenseChoice): String = when (choice) {
    WriterLicenseChoice.CC_BY_4_0 -> stringResource(R.string.writer_license_cc_by)
    WriterLicenseChoice.CC_BY_SA_4_0 -> stringResource(R.string.writer_license_cc_by_sa)
    WriterLicenseChoice.CC0_1_0 -> stringResource(R.string.writer_license_cc0)
    WriterLicenseChoice.BOOKVERSE_NON_EXCLUSIVE -> stringResource(R.string.writer_license_non_exclusive)
}
