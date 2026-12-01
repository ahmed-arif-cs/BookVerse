package com.agcompanies.bookverse.features.reader

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.material.icons.outlined.WidthFull
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.agcompanies.bookverse.R
import com.agcompanies.bookverse.app.BookVerseViewModel
import com.agcompanies.bookverse.core.theme.AppColors
import com.agcompanies.bookverse.core.theme.AppSpacing
import com.agcompanies.bookverse.core.theme.UrduFontFamily
import com.agcompanies.bookverse.features.catalogue.domain.BookLanguage
import com.agcompanies.bookverse.features.reader.application.ReaderPreferences
import com.agcompanies.bookverse.features.reader.data.ComicDocumentLoader
import com.agcompanies.bookverse.features.reader.domain.ComicFitMode
import com.agcompanies.bookverse.features.reader.domain.ComicPageWindowCache
import com.agcompanies.bookverse.features.reader.domain.ComicReadingDirection
import com.agcompanies.bookverse.features.reader.domain.ComicReadingMode
import com.agcompanies.bookverse.features.reader.domain.ReaderDocument
import com.agcompanies.bookverse.features.reader.domain.ReaderPosition
import com.agcompanies.bookverse.shared.components.LoadingSkeleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ComicReaderScreen(
    document: ReaderDocument,
    initialLocation: String?,
    preferences: ReaderPreferences,
    viewModel: BookVerseViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val comic = document.comicDocument ?: return
    val book = document.book
    val isUrduBook = book.language == BookLanguage.UR
    val pageCount = comic.pageCount.coerceAtLeast(1)

    val cache = remember(document.filePath) { ComicPageWindowCache(comic.loadPage, capacity = 3) }
    DisposableEffect(cache) {
        onDispose { cache.clear() }
    }

    val startPage = ReaderPosition.comicPage(initialLocation ?: document.location).coerceIn(0, pageCount - 1)
    var currentPage by remember { mutableIntStateOf(startPage) }
    var direction by remember {
        mutableStateOf(
            if (isUrduBook) ComicReadingDirection.RIGHT_TO_LEFT else ComicReadingDirection.LEFT_TO_RIGHT,
        )
    }
    var mode by remember { mutableStateOf(ComicReadingMode.PAGED) }
    var fitMode by remember { mutableStateOf(ComicFitMode.FIT_SCREEN) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isBookmarked by remember { mutableStateOf(false) }

    val pagerState = rememberPagerState(initialPage = startPage, pageCount = { pageCount })
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = startPage)
    val scope = rememberCoroutineScope()

    LaunchedEffect(pagerState.currentPage, mode) {
        if (mode == ComicReadingMode.PAGED) {
            currentPage = pagerState.currentPage
        }
    }

    LaunchedEffect(listState.firstVisibleItemIndex, mode) {
        if (mode == ComicReadingMode.VERTICAL) {
            currentPage = listState.firstVisibleItemIndex
        }
    }

    LaunchedEffect(currentPage) {
        cache.warmAround(currentPage, pageCount)
        val location = ReaderPosition.comic(currentPage)
        isBookmarked = viewModel.isLocationBookmarked(book.id, location)
        delay(300)
        val percentage = if (pageCount <= 1) 1f else (currentPage + 1).toFloat() / pageCount.toFloat()
        viewModel.saveReaderProgress(book.id, location, percentage)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.ReaderDarkBackground)
            .testTag("comic_reader_screen"),
    ) {
        if (mode == ComicReadingMode.PAGED) {
            val layoutDir = if (direction.reversesPages) LayoutDirection.Rtl else LayoutDirection.Ltr
            CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    ZoomableComicPage(
                        cache = cache,
                        pageIndex = page,
                        fitMode = fitMode,
                        onToggleControls = { controlsVisible = !controlsVisible },
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { controlsVisible = !controlsVisible },
                verticalArrangement = Arrangement.spacedBy(AppSpacing.Small),
            ) {
                items(pageCount) { page ->
                    ZoomableComicPage(
                        cache = cache,
                        pageIndex = page,
                        fitMode = ComicFitMode.FIT_WIDTH,
                        onToggleControls = { controlsVisible = !controlsVisible },
                    )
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
            Surface(
                color = AppColors.ReaderDarkBackground.copy(alpha = 0.94f),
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
                            tint = AppColors.ReaderDarkText,
                        )
                    }
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = if (isUrduBook) UrduFontFamily else MaterialTheme.typography.titleMedium.fontFamily,
                            color = AppColors.ReaderDarkText,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            mode = if (mode == ComicReadingMode.PAGED) {
                                ComicReadingMode.VERTICAL
                            } else {
                                ComicReadingMode.PAGED
                            }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = if (mode == ComicReadingMode.PAGED) {
                                Icons.Outlined.ViewDay
                            } else {
                                Icons.Outlined.ViewCarousel
                            },
                            contentDescription = stringResource(
                                if (mode == ComicReadingMode.PAGED) {
                                    R.string.cd_comic_mode_vertical
                                } else {
                                    R.string.cd_comic_mode_paged
                                },
                            ),
                            tint = AppColors.ReaderDarkText,
                        )
                    }
                    IconButton(
                        onClick = { direction = direction.toggled() },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SwapHoriz,
                            contentDescription = stringResource(
                                if (direction.reversesPages) {
                                    R.string.cd_comic_direction_ltr
                                } else {
                                    R.string.cd_comic_direction_rtl
                                },
                            ),
                            tint = AppColors.ReaderDarkText,
                        )
                    }
                    IconButton(
                        onClick = {
                            fitMode = if (fitMode == ComicFitMode.FIT_SCREEN) {
                                ComicFitMode.FIT_WIDTH
                            } else {
                                ComicFitMode.FIT_SCREEN
                            }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = if (fitMode == ComicFitMode.FIT_SCREEN) {
                                Icons.Outlined.WidthFull
                            } else {
                                Icons.Outlined.FitScreen
                            },
                            contentDescription = stringResource(
                                if (fitMode == ComicFitMode.FIT_SCREEN) {
                                    R.string.cd_comic_fit_width
                                } else {
                                    R.string.cd_comic_fit_screen
                                },
                            ),
                            tint = AppColors.ReaderDarkText,
                        )
                    }
                    IconButton(
                        onClick = {
                            scope.launch {
                                val location = ReaderPosition.comic(currentPage)
                                isBookmarked = viewModel.toggleReaderBookmark(book.id, location)
                            }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = stringResource(
                                if (isBookmarked) R.string.cd_bookmark_remove else R.string.cd_bookmark_add,
                            ),
                            tint = AppColors.ReaderDarkText,
                        )
                    }
                }
            }

            Surface(
                color = AppColors.ReaderDarkBackground.copy(alpha = 0.94f),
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
                    Text(
                        text = stringResource(R.string.reader_page_of, currentPage + 1, pageCount),
                        style = MaterialTheme.typography.labelLarge.copy(color = AppColors.ReaderDarkText),
                    )
                    if (pageCount > 1) {
                        Slider(
                            value = currentPage.toFloat(),
                            onValueChange = { target ->
                                val idx = target.toInt().coerceIn(0, pageCount - 1)
                                scope.launch {
                                    if (mode == ComicReadingMode.PAGED) pagerState.scrollToPage(idx)
                                    else listState.scrollToItem(idx)
                                }
                            },
                            valueRange = 0f..(pageCount - 1).toFloat(),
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
}

@Composable
private fun ZoomableComicPage(
    cache: ComicPageWindowCache,
    pageIndex: Int,
    fitMode: ComicFitMode,
    onToggleControls: () -> Unit,
) {
    var scale by remember(pageIndex) { mutableFloatStateOf(1f) }
    var offset by remember(pageIndex) { mutableStateOf(Offset.Zero) }
    val transformableState = rememberTransformableState { zoomChange, offsetChange, _ ->
        val nextScale = (scale * zoomChange).coerceIn(1f, 3f)
        scale = nextScale
        offset = if (nextScale <= 1.01f) Offset.Zero else offset + offsetChange
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(pageIndex) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2f
                        }
                    },
                    onTap = { onToggleControls() },
                )
            }
            .then(
                if (scale > 1.05f) Modifier.transformable(transformableState) else Modifier,
            ),
        contentAlignment = Alignment.Center,
    ) {
        val maxWidthPx = with(LocalDensity.current) { maxWidth.toPx().toInt().coerceAtLeast(720) }
        val bitmap by produceState<Bitmap?>(initialValue = null, pageIndex, maxWidthPx) {
            value = runCatching {
                val bytes = cache.load(pageIndex)
                ComicDocumentLoader.decodeSampledBitmap(bytes, maxWidthPx)
            }.getOrNull()
        }

        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = stringResource(R.string.reader_page_label, pageIndex + 1),
                contentScale = if (fitMode == ComicFitMode.FIT_WIDTH) ContentScale.FillWidth else ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y,
                    ),
            )
        } else {
            LoadingSkeleton(lines = 4, modifier = Modifier.padding(AppSpacing.PageHorizontal))
        }
    }
}
