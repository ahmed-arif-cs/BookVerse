package com.agcompanies.bookverse.features.bookdetails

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.agcompanies.bookverse.app.CatalogueDebugState
import com.agcompanies.bookverse.app.UiState
import com.agcompanies.bookverse.core.theme.AppColors
import com.agcompanies.bookverse.core.theme.AppRadii
import com.agcompanies.bookverse.core.theme.AppSpacing
import com.agcompanies.bookverse.core.theme.UrduFontFamily
import com.agcompanies.bookverse.features.catalogue.domain.Book
import com.agcompanies.bookverse.features.catalogue.domain.BookLanguage
import com.agcompanies.bookverse.features.catalogue.presentation.CatalogueDebugControls
import com.agcompanies.bookverse.features.catalogue.presentation.OfflineSimulationBanner
import com.agcompanies.bookverse.features.library.data.DownloadEntity
import com.agcompanies.bookverse.features.library.data.DownloadStatus
import com.agcompanies.bookverse.features.library.data.ReadingListEntity
import com.agcompanies.bookverse.features.settings.ReportCopyrightDialog
import com.agcompanies.bookverse.features.settings.buildCopyrightMailtoIntent
import com.agcompanies.bookverse.shared.components.BookCoverArt
import com.agcompanies.bookverse.shared.components.EmptyState
import com.agcompanies.bookverse.shared.components.ErrorState
import com.agcompanies.bookverse.shared.components.LoadingSkeleton
import com.agcompanies.bookverse.shared.components.PillButton
import com.agcompanies.bookverse.shared.components.PillButtonVariant
import com.agcompanies.bookverse.shared.components.SectionHeader
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BookDetailsScreen(
    bookId: String,
    viewModel: BookVerseViewModel,
    onBack: () -> Unit,
    onReadBook: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val debugState by viewModel.debugState.collectAsState()
    val download by viewModel.observeDownload(bookId).collectAsState(initial = null)
    val isBookmarked by viewModel.observeBookmarked(bookId).collectAsState(initial = false)
    var bookState by remember(bookId) { mutableStateOf<UiState<Book?>>(UiState.Loading) }
    var liveProgress by remember(bookId) { mutableFloatStateOf(0f) }
    var addToListDialogLists by remember { mutableStateOf<List<ReadingListEntity>?>(null) }
    var showReportDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun reloadBook() {
        scope.launch {
            bookState = UiState.Loading
            bookState = runCatching { viewModel.getBook(bookId) }
                .fold(
                    onSuccess = { UiState.Success(it) },
                    onFailure = { UiState.Error(it.message ?: "Book details error") },
                )
        }
    }

    LaunchedEffect(bookId) {
        reloadBook()
    }

    Scaffold(
        modifier = modifier.testTag("book_details_screen"),
        containerColor = AppColors.Background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.book_details_title)) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("book_details_back"),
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
            when {
                debugState == CatalogueDebugState.LOADING || bookState is UiState.Loading -> {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .padding(AppSpacing.PageHorizontal),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.Large),
                    ) {
                        CatalogueDebugControls(debugState, viewModel::setDebugState)
                        LoadingSkeleton(lines = 4)
                    }
                }

                debugState == CatalogueDebugState.ERROR || bookState is UiState.Error -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .padding(AppSpacing.PageHorizontal),
                    ) {
                        CatalogueDebugControls(debugState, viewModel::setDebugState)
                        ErrorState(
                            title = stringResource(R.string.book_details_error_title),
                            description = stringResource(R.string.book_details_error_desc),
                        )
                        PillButton(label = stringResource(R.string.retry), onClick = ::reloadBook)
                    }
                }

                debugState == CatalogueDebugState.EMPTY || (bookState as? UiState.Success)?.data == null -> {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .padding(AppSpacing.PageHorizontal),
                    ) {
                        CatalogueDebugControls(debugState, viewModel::setDebugState)
                        EmptyState(
                            title = stringResource(R.string.book_not_found_title),
                            description = stringResource(R.string.book_not_found_desc),
                        )
                    }
                }

                else -> {
                    val book = (bookState as UiState.Success<Book?>).data!!
                    val isUrduBook = book.language == BookLanguage.UR
                    val titleStyle = if (isUrduBook) {
                        MaterialTheme.typography.headlineMedium.copy(fontFamily = UrduFontFamily)
                    } else {
                        MaterialTheme.typography.headlineMedium
                    }
                    val authorStyle = if (isUrduBook) {
                        MaterialTheme.typography.titleMedium.copy(fontFamily = UrduFontFamily)
                    } else {
                        MaterialTheme.typography.titleMedium
                    }
                    val bodyStyle = if (isUrduBook) {
                        MaterialTheme.typography.bodyLarge.copy(fontFamily = UrduFontFamily)
                    } else {
                        MaterialTheme.typography.bodyLarge
                    }

                    val status = download?.status
                    val isCompleted = status == DownloadStatus.COMPLETED.wireName
                    val isActive = status == DownloadStatus.QUEUED.wireName ||
                        status == DownloadStatus.DOWNLOADING.wireName
                    val isPaused = status == DownloadStatus.PAUSED.wireName
                    val isFailed = status == DownloadStatus.FAILED.wireName
                    val progress = maxOf(download?.progress ?: 0f, liveProgress).coerceIn(0f, 1f)

                    LazyColumn(
                        modifier = Modifier.widthIn(max = 760.dp),
                        contentPadding = PaddingValues(
                            horizontal = AppSpacing.PageHorizontal,
                            vertical = AppSpacing.Large,
                        ),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.XLarge),
                    ) {
                        item {
                            CatalogueDebugControls(debugState, viewModel::setDebugState)
                        }

                        if (debugState == CatalogueDebugState.OFFLINE) {
                            item {
                                OfflineSimulationBanner(
                                    text = stringResource(R.string.offline_simulation_details),
                                )
                            }
                        }

                        item {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.Large),
                            ) {
                                BookCoverArt(
                                    book = book,
                                    modifier = Modifier.size(width = 120.dp, height = 164.dp),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(AppSpacing.Small),
                                ) {
                                    Text(text = book.title, style = titleStyle)
                                    Text(
                                        text = book.authorLabel,
                                        style = authorStyle.copy(color = AppColors.TextSecondary),
                                    )
                                    Text(
                                        text = stringResource(
                                            if (book.license.startsWith("MOCK")) R.string.book_mock_meta else R.string.book_real_meta,
                                            book.format.extension.uppercase(),
                                            book.category,
                                        ),
                                        style = MaterialTheme.typography.labelLarge.copy(color = AppColors.PrimaryDark),
                                    )
                                }
                            }
                        }

                        if (isActive || isPaused) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.XSmall)) {
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        color = AppColors.Primary,
                                        trackColor = AppColors.Border,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.percent_downloaded,
                                            (progress * 100).toInt(),
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }

                        download?.error?.let { err ->
                            if (isFailed) {
                                item {
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.bodyMedium.copy(color = AppColors.Error),
                                    )
                                }
                            }
                        }

                        item {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.Medium),
                                verticalArrangement = Arrangement.spacedBy(AppSpacing.Medium),
                            ) {
                                if (isCompleted) {
                                    PillButton(
                                        label = stringResource(R.string.action_read),
                                        icon = Icons.AutoMirrored.Outlined.MenuBook,
                                        onClick = { onReadBook(book.id) },
                                        modifier = Modifier.testTag("book_read_button"),
                                    )
                                } else {
                                    val labelRes = when {
                                        isPaused -> R.string.action_resume
                                        isFailed -> R.string.retry
                                        else -> R.string.action_download
                                    }
                                    val icon = if (isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Download
                                    PillButton(
                                        label = stringResource(labelRes),
                                        icon = icon,
                                        enabled = !isActive,
                                        onClick = {
                                            scope.launch {
                                                runCatching {
                                                    viewModel.startDownload(book) { liveProgress = it }
                                                }.onFailure {
                                                    snackbarHostState.showSnackbar(
                                                        context.getString(
                                                            R.string.msg_download_failed_start,
                                                            it.message ?: "",
                                                        ),
                                                    )
                                                }
                                            }
                                        },
                                        modifier = Modifier.testTag("book_download_button"),
                                    )
                                }

                                if (isActive) {
                                    PillButton(
                                        label = stringResource(R.string.action_pause),
                                        icon = Icons.Outlined.Pause,
                                        variant = PillButtonVariant.SECONDARY,
                                        onClick = { scope.launch { viewModel.pauseDownload(book.id) } },
                                    )
                                    PillButton(
                                        label = stringResource(R.string.action_cancel),
                                        icon = Icons.Outlined.Cancel,
                                        variant = PillButtonVariant.OUTLINED,
                                        onClick = {
                                            liveProgress = 0f
                                            scope.launch { viewModel.cancelDownload(book.id) }
                                        },
                                    )
                                }

                                if (isPaused || isCompleted) {
                                    PillButton(
                                        label = stringResource(R.string.action_delete),
                                        icon = Icons.Outlined.DeleteOutline,
                                        variant = PillButtonVariant.OUTLINED,
                                        onClick = {
                                            liveProgress = 0f
                                            scope.launch { viewModel.deleteDownload(book.id) }
                                        },
                                    )
                                }

                                PillButton(
                                    label = stringResource(
                                        if (isBookmarked) R.string.action_bookmarked else R.string.action_bookmark,
                                    ),
                                    icon = if (isBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                    variant = PillButtonVariant.SECONDARY,
                                    onClick = {
                                        scope.launch {
                                            runCatching { viewModel.toggleBookBookmark(book) }
                                                .onFailure {
                                                    snackbarHostState.showSnackbar(
                                                        context.getString(
                                                            R.string.msg_bookmark_failed,
                                                            it.message ?: "",
                                                        ),
                                                    )
                                                }
                                        }
                                    },
                                    modifier = Modifier.testTag("book_bookmark_button"),
                                )

                                PillButton(
                                    label = stringResource(R.string.action_add_to_list),
                                    icon = Icons.AutoMirrored.Outlined.PlaylistAdd,
                                    variant = PillButtonVariant.OUTLINED,
                                    onClick = {
                                        scope.launch {
                                            val lists = viewModel.getReadingLists()
                                            if (lists.isEmpty()) {
                                                snackbarHostState.showSnackbar(
                                                    context.getString(R.string.msg_create_list_first),
                                                )
                                            } else {
                                                addToListDialogLists = lists
                                            }
                                        }
                                    },
                                )
                            }
                        }

                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.Small)) {
                                SectionHeader(title = stringResource(R.string.about_this_book))
                                Text(text = book.description, style = bodyStyle)
                            }
                        }

                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.Medium)) {
                                SectionHeader(title = stringResource(R.string.license_and_attribution))
                                Surface(
                                    shape = RoundedCornerShape(AppRadii.Card),
                                    color = AppColors.Surface,
                                    border = BorderStroke(1.dp, AppColors.Border),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(AppSpacing.Large),
                                        verticalArrangement = Arrangement.spacedBy(AppSpacing.Medium),
                                    ) {
                                        MetadataRow(stringResource(R.string.meta_source), book.source)
                                        MetadataRow(stringResource(R.string.meta_license), book.license)
                                        MetadataRow(stringResource(R.string.meta_attribution), book.attribution)
                                        MetadataRow(stringResource(R.string.meta_permission_status), book.permissionStatus)
                                    }
                                }
                                PillButton(
                                    label = stringResource(R.string.settings_report_copyright_title),
                                    icon = Icons.Outlined.Flag,
                                    variant = PillButtonVariant.OUTLINED,
                                    onClick = { showReportDialog = true },
                                    modifier = Modifier.testTag("book_report_copyright_button"),
                                )
                            }
                        }
                    }

                    if (showReportDialog) {
                        ReportCopyrightDialog(
                            initialBook = book,
                            onDismiss = { showReportDialog = false },
                            onSubmit = { id, title, src, reason ->
                                showReportDialog = false
                                scope.launch {
                                    viewModel.submitCopyrightReport(id, title, src, reason)
                                    val intent = buildCopyrightMailtoIntent(id, title, src, reason)
                                    runCatching { context.startActivity(intent) }
                                    snackbarHostState.showSnackbar(context.getString(R.string.report_copyright_saved))
                                }
                            },
                        )
                    }

                    addToListDialogLists?.let { lists ->
                        AlertDialog(
                            onDismissRequest = { addToListDialogLists = null },
                            containerColor = AppColors.GlassSurface,
                            title = { Text(stringResource(R.string.dialog_add_to_list_title)) },
                            text = {
                                Column {
                                    lists.forEach { list ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .minimumInteractiveComponentSize()
                                                .clickable(role = Role.Button) {
                                                    addToListDialogLists = null
                                                    scope.launch {
                                                        viewModel.addBookToList(list.id, book)
                                                        snackbarHostState.showSnackbar(
                                                            context.getString(R.string.msg_added_to_list),
                                                        )
                                                    }
                                                }
                                                .padding(vertical = AppSpacing.Medium),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(list.name, style = MaterialTheme.typography.titleMedium)
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { addToListDialogLists = null }) {
                                    Text(stringResource(R.string.action_cancel))
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.XSmall)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(color = AppColors.TextSecondary),
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium.copy(color = AppColors.TextPrimary))
    }
}
