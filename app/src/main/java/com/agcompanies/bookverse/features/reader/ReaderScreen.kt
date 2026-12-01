package com.agcompanies.bookverse.features.reader

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agcompanies.bookverse.R
import com.agcompanies.bookverse.app.BookVerseViewModel
import com.agcompanies.bookverse.app.UiState
import com.agcompanies.bookverse.core.theme.AppColors
import com.agcompanies.bookverse.core.theme.AppSpacing
import com.agcompanies.bookverse.core.theme.UrduFontFamily
import com.agcompanies.bookverse.features.catalogue.domain.BookLanguage
import com.agcompanies.bookverse.features.reader.application.ReaderColorTheme
import com.agcompanies.bookverse.features.reader.application.ReaderFontFamily
import com.agcompanies.bookverse.features.reader.application.ReaderPreferences
import com.agcompanies.bookverse.features.reader.data.PdfPageRenderer
import com.agcompanies.bookverse.features.reader.domain.ReaderDocument
import com.agcompanies.bookverse.features.reader.domain.ReaderPosition
import com.agcompanies.bookverse.shared.components.EmptyState
import com.agcompanies.bookverse.shared.components.ErrorState
import com.agcompanies.bookverse.shared.components.LoadingSkeleton
import com.agcompanies.bookverse.shared.components.PillButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun ReaderScreen(
    bookId: String,
    initialLocation: String?,
    viewModel: BookVerseViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val preferences by viewModel.readerPreferences.collectAsState()
    var docState by remember(bookId) { mutableStateOf<UiState<ReaderDocument>>(UiState.Loading) }

    fun loadDoc() {
        docState = UiState.Loading
    }

    LaunchedEffect(bookId, docState is UiState.Loading) {
        if (docState is UiState.Loading) {
            docState = runCatching { viewModel.loadReaderDocument(bookId) }
                .fold(
                    onSuccess = { UiState.Success(it) },
                    onFailure = { UiState.Error(it.message ?: "Failed to open book") },
                )
        }
    }

    when (val state = docState) {
        is UiState.Loading -> {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .background(AppColors.Surface)
                    .statusBarsPadding()
                    .padding(AppSpacing.PageHorizontal, AppSpacing.Large),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                    )
                }
                Spacer(Modifier.height(AppSpacing.Large))
                LoadingSkeleton(lines = 5)
            }
        }

        is UiState.Error -> {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .background(AppColors.Background)
                    .statusBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                ErrorState(
                    title = stringResource(R.string.reader_open_error_title),
                    description = state.message,
                )
                PillButton(
                    label = stringResource(R.string.reader_try_again),
                    onClick = { loadDoc() },
                )
            }
        }

        is UiState.Success -> {
            val document = state.data
            if (document.isComic && document.comicDocument != null) {
                ComicReaderScreen(
                    document = document,
                    initialLocation = initialLocation,
                    preferences = preferences,
                    viewModel = viewModel,
                    onBack = onBack,
                )
            } else {
                FlatBookReader(
                    document = document,
                    initialLocation = initialLocation,
                    preferences = preferences,
                    viewModel = viewModel,
                    onBack = onBack,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FlatBookReader(
    document: ReaderDocument,
    initialLocation: String?,
    preferences: ReaderPreferences,
    viewModel: BookVerseViewModel,
    onBack: () -> Unit,
) {
    val book = document.book
    val isUrduBook = book.language == BookLanguage.UR
    val bgColor = when (preferences.colorTheme) {
        ReaderColorTheme.LIGHT -> AppColors.Surface
        ReaderColorTheme.SEPIA -> AppColors.ReaderSepiaBackground
        ReaderColorTheme.DARK -> AppColors.ReaderDarkBackground
    }
    val fgColor = when (preferences.colorTheme) {
        ReaderColorTheme.LIGHT -> AppColors.TextPrimary
        ReaderColorTheme.SEPIA -> AppColors.ReaderSepiaText
        ReaderColorTheme.DARK -> AppColors.ReaderDarkText
    }

    var controlsVisible by remember { mutableStateOf(true) }
    var showAppearanceSheet by remember { mutableStateOf(false) }
    var showTocSheet by remember { mutableStateOf(false) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var isBookmarked by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    val pdfRenderer = remember(document.filePath, document.isPdf) {
        if (document.isPdf) PdfPageRenderer(File(document.filePath)) else null
    }
    DisposableEffect(pdfRenderer) {
        onDispose { pdfRenderer?.close() }
    }

    val totalCount = when {
        document.isPdf -> (pdfRenderer?.pageCount ?: 1).coerceAtLeast(1)
        else -> document.chapters.size
    }

    val effectiveLocation = initialLocation ?: document.location
    val initialPage = when {
        document.isPdf -> (ReaderPosition.pdfPage(effectiveLocation) - 1).coerceIn(0, (totalCount - 1).coerceAtLeast(0))
        totalCount > 0 -> ReaderPosition.epubChapter(effectiveLocation).coerceIn(0, totalCount - 1)
        else -> 0
    }

    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { totalCount.coerceAtLeast(1) })
    val currentLocation = if (document.isPdf) {
        ReaderPosition.pdf(pagerState.currentPage + 1)
    } else {
        ReaderPosition.epub(pagerState.currentPage, 0f)
    }

    LaunchedEffect(currentLocation) {
        isBookmarked = viewModel.isLocationBookmarked(book.id, currentLocation)
        delay(350)
        val percentage = if (totalCount <= 1) 1f else (pagerState.currentPage + 1).toFloat() / totalCount.toFloat()
        viewModel.saveReaderProgress(book.id, currentLocation, percentage)
    }

    val readerLayoutDirection = if (isUrduBook) LayoutDirection.Rtl else LayoutDirection.Ltr

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .testTag("flat_book_reader"),
    ) {
        if (!document.isPdf && document.chapters.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.reader_no_chapters),
                description = book.title,
                modifier = Modifier.align(Alignment.Center),
            )
        } else {
            CompositionLocalProvider(LocalLayoutDirection provides readerLayoutDirection) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { controlsVisible = !controlsVisible },
                ) { page ->
                    if (document.isPdf && pdfRenderer != null) {
                        PdfPageView(
                            renderer = pdfRenderer,
                            pageIndex = page,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        val chapter = document.chapters[page]
                        val textFontFamily = when {
                            isUrduBook -> UrduFontFamily
                            preferences.fontFamily == ReaderFontFamily.SERIF -> FontFamily.Serif
                            preferences.fontFamily == ReaderFontFamily.NASTALIQ -> UrduFontFamily
                            else -> MaterialTheme.typography.bodyLarge.fontFamily ?: FontFamily.SansSerif
                        }
                        val scrollState = rememberScrollState()
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(scrollState)
                                .padding(
                                    horizontal = AppSpacing.PageHorizontal,
                                    vertical = 76.dp,
                                ),
                        ) {
                            Text(
                                text = chapter.title,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = textFontFamily,
                                    color = fgColor,
                                ),
                            )
                            Spacer(Modifier.height(AppSpacing.Large))
                            Text(
                                text = chapter.text,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = textFontFamily,
                                    fontSize = preferences.fontSize.sp,
                                    lineHeight = (preferences.fontSize * preferences.lineHeight).sp,
                                    color = fgColor,
                                ),
                            )
                        }
                    }
                }
            }
        }

        if (preferences.brightness < 0.99f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = (1f - preferences.brightness).coerceIn(0f, 0.45f))),
            )
        }

        if (controlsVisible) {
            // Flat reader top bar (no glassmorphism per design rule C5)
            Surface(
                color = bgColor.copy(alpha = 0.96f),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
            ) {
                Row(
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(horizontal = AppSpacing.Small, vertical = AppSpacing.XSmall),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = fgColor,
                        )
                    }
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = if (isUrduBook) UrduFontFamily else MaterialTheme.typography.titleMedium.fontFamily,
                            color = fgColor,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            scope.launch {
                                isBookmarked = viewModel.toggleReaderBookmark(book.id, currentLocation)
                            }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = stringResource(
                                if (isBookmarked) R.string.cd_bookmark_remove else R.string.cd_bookmark_add,
                            ),
                            tint = fgColor,
                        )
                    }
                    IconButton(
                        onClick = {
                            if (document.isPdf) showJumpDialog = true else showTocSheet = true
                        },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.List,
                            contentDescription = stringResource(R.string.cd_chapters_or_pages),
                            tint = fgColor,
                        )
                    }
                    IconButton(
                        onClick = { showAppearanceSheet = true },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = stringResource(R.string.cd_reader_appearance),
                            tint = fgColor,
                        )
                    }
                }
            }

            // Flat reader bottom bar
            Surface(
                color = bgColor.copy(alpha = 0.96f),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
            ) {
                Column(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = AppSpacing.PageHorizontal, vertical = AppSpacing.Medium),
                ) {
                    val countSafe = totalCount.coerceAtLeast(1)
                    val label = if (document.isPdf) {
                        stringResource(R.string.reader_page_of, pagerState.currentPage + 1, countSafe)
                    } else {
                        stringResource(R.string.reader_chapter_progress, pagerState.currentPage + 1, countSafe)
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(color = fgColor),
                    )
                    if (countSafe > 1) {
                        Slider(
                            value = pagerState.currentPage.toFloat(),
                            onValueChange = { target ->
                                scope.launch { pagerState.scrollToPage(target.toInt().coerceIn(0, countSafe - 1)) }
                            },
                            valueRange = 0f..(countSafe - 1).toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = AppColors.Primary,
                                activeTrackColor = AppColors.Primary,
                            ),
                        )
                    }
                }
            }
        }
    }

    if (showAppearanceSheet) {
        ReaderSettingsSheet(
            preferences = preferences,
            onFontSizeChange = viewModel::setReaderFontSize,
            onFontFamilyChange = viewModel::setReaderFontFamily,
            onLineHeightChange = viewModel::setReaderLineHeight,
            onColorThemeChange = viewModel::setReaderColorTheme,
            onBrightnessChange = viewModel::setReaderBrightness,
            onDismiss = { showAppearanceSheet = false },
        )
    }

    if (showTocSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTocSheet = false },
            containerColor = AppColors.Surface,
        ) {
            Column(modifier = Modifier.padding(AppSpacing.Large)) {
                Text(
                    text = stringResource(R.string.reader_toc),
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(AppSpacing.Medium))
                LazyColumn {
                    itemsIndexed(document.chapters) { index, chapter ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    showTocSheet = false
                                    scope.launch { pagerState.animateScrollToPage(index) }
                                }
                                .padding(vertical = AppSpacing.Medium),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = chapter.title,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = if (isUrduBook) UrduFontFamily else MaterialTheme.typography.bodyLarge.fontFamily,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        HorizontalDivider(color = AppColors.Border)
                    }
                }
            }
        }
    }

    if (showJumpDialog && document.isPdf) {
        var pageInput by remember { mutableStateOf((pagerState.currentPage + 1).toString()) }
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            containerColor = AppColors.Surface,
            title = { Text(stringResource(R.string.reader_go_to_page)) },
            text = {
                OutlinedTextField(
                    value = pageInput,
                    onValueChange = { pageInput = it },
                    label = { Text(stringResource(R.string.reader_page_range, totalCount)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = pageInput.toIntOrNull()?.coerceIn(1, totalCount)
                        showJumpDialog = false
                        if (target != null) {
                            scope.launch { pagerState.scrollToPage(target - 1) }
                        }
                    },
                ) {
                    Text(stringResource(R.string.reader_go))
                }
            },
            dismissButton = {
                TextButton(onClick = { showJumpDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun PdfPageView(
    renderer: PdfPageRenderer,
    pageIndex: Int,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val targetWidthPx = with(LocalDensity.current) { maxWidth.toPx().toInt().coerceAtLeast(320) }
        val bitmap by produceState<Bitmap?>(initialValue = null, pageIndex, targetWidthPx) {
            value = runCatching { renderer.renderPage(pageIndex, targetWidthPx) }.getOrNull()
        }

        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = stringResource(R.string.reader_page_label, pageIndex + 1),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            LoadingSkeleton(lines = 4, modifier = Modifier.padding(AppSpacing.PageHorizontal))
        }
    }
}
