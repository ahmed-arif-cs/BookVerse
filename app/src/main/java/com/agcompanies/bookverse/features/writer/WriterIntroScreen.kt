package com.agcompanies.bookverse.features.writer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.agcompanies.bookverse.R
import com.agcompanies.bookverse.app.BookVerseViewModel
import com.agcompanies.bookverse.core.theme.AppColors
import com.agcompanies.bookverse.core.theme.AppRadii
import com.agcompanies.bookverse.core.theme.AppSpacing
import com.agcompanies.bookverse.features.library.data.WriterDraftEntity
import com.agcompanies.bookverse.shared.components.GlassSurface
import com.agcompanies.bookverse.shared.components.PillButton
import com.agcompanies.bookverse.shared.components.PillButtonVariant
import com.agcompanies.bookverse.shared.components.SectionHeader
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WriterIntroScreen(
    viewModel: BookVerseViewModel,
    onBack: () -> Unit,
    onOpenForm: (Long?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val drafts by viewModel.writerDrafts.collectAsState()
    val scope = rememberCoroutineScope()

    BackHandler(onBack = onBack)

    Scaffold(
        modifier = modifier.testTag("writer_intro_screen"),
        containerColor = AppColors.Background,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.writer_intro_title)) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("writer_intro_back"),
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
                    .testTag("writer_intro_list"),
                contentPadding = PaddingValues(
                    horizontal = AppSpacing.PageHorizontal,
                    vertical = AppSpacing.Large,
                ),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.Large),
            ) {
                item {
                    GlassSurface(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(AppSpacing.XLarge)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = RoundedCornerShape(AppRadii.Small),
                                    color = AppColors.Secondary,
                                    modifier = Modifier.size(44.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.EditNote,
                                            contentDescription = null,
                                            tint = AppColors.DeepTeal,
                                        )
                                    }
                                }
                                Spacer(Modifier.width(AppSpacing.Medium))
                                Text(
                                    text = stringResource(R.string.writer_intro_headline),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = AppColors.TextPrimary,
                                )
                            }
                            Spacer(Modifier.height(AppSpacing.Medium))
                            Text(
                                text = stringResource(R.string.writer_intro_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = AppColors.TextSecondary,
                            )
                            Spacer(Modifier.height(AppSpacing.Large))
                            PillButton(
                                label = stringResource(R.string.writer_start_cta),
                                icon = Icons.Outlined.EditNote,
                                variant = PillButtonVariant.PRIMARY,
                                onClick = { onOpenForm(null) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("writer_intro_start_cta"),
                            )
                        }
                    }
                }

                item {
                    WriterInfoCard(
                        icon = Icons.Outlined.Info,
                        iconTint = AppColors.PrimaryDark,
                        borderColor = AppColors.Border,
                        title = stringResource(R.string.writer_intro_how_title),
                        body = buildString {
                            appendLine(stringResource(R.string.writer_intro_how_step1))
                            appendLine()
                            appendLine(stringResource(R.string.writer_intro_how_step2))
                            appendLine()
                            append(stringResource(R.string.writer_intro_how_step3))
                        },
                    )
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
                    WriterInfoCard(
                        icon = Icons.Outlined.WarningAmber,
                        iconTint = AppColors.Warning,
                        borderColor = AppColors.Warning.copy(alpha = 0.45f),
                        title = stringResource(R.string.writer_limitations_title),
                        body = stringResource(R.string.writer_limitations_body),
                        modifier = Modifier.testTag("writer_limitations_card"),
                    )
                }

                item {
                    SectionHeader(
                        title = stringResource(R.string.writer_drafts_section_title),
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
                            onEdit = { onOpenForm(draft.id) },
                            onDelete = { scope.launch { viewModel.deleteWriterDraft(draft.id) } },
                            editTag = "writer_intro_edit_draft_${draft.id}",
                            deleteTag = "writer_intro_delete_draft_${draft.id}",
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun WriterInfoCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: androidx.compose.ui.graphics.Color,
    borderColor: androidx.compose.ui.graphics.Color,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(AppRadii.Card),
        color = AppColors.Surface,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(AppSpacing.Large)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                )
                Spacer(Modifier.width(AppSpacing.Small))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = AppColors.TextPrimary,
                )
            }
            Spacer(Modifier.height(AppSpacing.Small))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.TextSecondary,
            )
        }
    }
}

@Composable
internal fun WriterDraftRowCard(
    draft: WriterDraftEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    editTag: String,
    deleteTag: String,
    modifier: Modifier = Modifier,
) {
    val isHandedOff = draft.status == WriterDraftStatus.HANDED_OFF.wireName
    val statusLabel = if (isHandedOff && draft.submittedAtMs != null) {
        val dateText = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(draft.submittedAtMs))
        stringResource(R.string.writer_draft_status_handed_off_date, dateText)
    } else if (isHandedOff) {
        stringResource(R.string.writer_status_handed_off)
    } else {
        stringResource(R.string.writer_status_draft)
    }

    Surface(
        shape = RoundedCornerShape(AppRadii.Card),
        color = AppColors.Surface,
        border = BorderStroke(1.dp, AppColors.Border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.Large),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = draft.title.ifBlank { stringResource(R.string.writer_status_draft) },
                    style = MaterialTheme.typography.titleMedium,
                    color = AppColors.TextPrimary,
                )
                Spacer(Modifier.height(AppSpacing.XSmall))
                Text(
                    text = "${draft.authorName.ifBlank { "—" }} · ${draft.language.uppercase()} · ${draft.category}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppColors.TextSecondary,
                )
                Spacer(Modifier.height(AppSpacing.XSmall))
                Surface(
                    shape = RoundedCornerShape(AppRadii.Small),
                    color = if (isHandedOff) AppColors.Secondary else AppColors.Background,
                    border = BorderStroke(1.dp, AppColors.Border),
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = if (isHandedOff) AppColors.DeepTeal else AppColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = AppSpacing.Small, vertical = AppSpacing.XSmall),
                    )
                }
            }
            Spacer(Modifier.width(AppSpacing.Small))
            TextButton(
                onClick = onEdit,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(editTag),
            ) {
                Text(stringResource(R.string.writer_resume_draft), color = AppColors.PrimaryDark)
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(deleteTag),
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.writer_cd_delete_draft, draft.title),
                    tint = AppColors.Error,
                )
            }
        }
    }
}
