package com.agcompanies.bookverse.features.home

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agcompanies.bookverse.R
import com.agcompanies.bookverse.app.CatalogueDebugState
import com.agcompanies.bookverse.app.UiState
import com.agcompanies.bookverse.core.theme.AppColors
import com.agcompanies.bookverse.core.theme.AppSpacing
import com.agcompanies.bookverse.core.theme.UrduFontFamily
import com.agcompanies.bookverse.features.catalogue.domain.Book
import com.agcompanies.bookverse.features.catalogue.domain.BookLanguage
import com.agcompanies.bookverse.features.catalogue.domain.CatalogueHome
import com.agcompanies.bookverse.features.catalogue.presentation.CatalogueDebugControls
import com.agcompanies.bookverse.features.catalogue.presentation.OfflineSimulationBanner
import com.agcompanies.bookverse.shared.components.BookCardSurface
import com.agcompanies.bookverse.shared.components.BookCoverArt
import com.agcompanies.bookverse.shared.components.CatalogueBookCard
import com.agcompanies.bookverse.shared.components.EmptyState
import com.agcompanies.bookverse.shared.components.ErrorState
import com.agcompanies.bookverse.shared.components.LoadingSkeleton
import com.agcompanies.bookverse.shared.components.PillButton
import com.agcompanies.bookverse.shared.components.SectionHeader

@Composable
fun HomeScreen(
    homeState: UiState<CatalogueHome>,
    selectedLanguage: BookLanguage?,
    debugState: CatalogueDebugState,
    continueReadingBook: Book?,
    isOfflineFallback: Boolean = false,
    onSelectLanguage: (BookLanguage?) -> Unit,
    onSelectDebugState: (CatalogueDebugState) -> Unit,
    onRetry: () -> Unit,
    onOpenBook: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(
                horizontal = AppSpacing.PageHorizontal,
                vertical = AppSpacing.Large,
            ),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.XLarge),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.Small)) {
                    CatalogueDebugControls(
                        currentState = debugState,
                        onSelectState = onSelectDebugState,
                    )
                    Text(
                        text = stringResource(R.string.home_kicker),
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = AppColors.PrimaryDark,
                            letterSpacing = 0.8.sp,
                        ),
                    )
                    Text(
                        text = stringResource(R.string.home_headline),
                        style = MaterialTheme.typography.headlineMedium,
                    )
                }
            }

            if (debugState == CatalogueDebugState.OFFLINE) {
                item {
                    OfflineSimulationBanner(text = stringResource(R.string.offline_simulation_home))
                }
            } else if (isOfflineFallback) {
                item {
                    OfflineSimulationBanner(
                        text = stringResource(R.string.offline_cached_catalogue_banner),
                        modifier = Modifier.testTag("home_offline_cache_banner"),
                    )
                }
            }

            item {
                ContinueReadingCard(
                    book = continueReadingBook,
                    onOpenBook = onOpenBook,
                )
            }

            item {
                LanguageChipRow(
                    selectedLanguage = selectedLanguage,
                    onSelectLanguage = onSelectLanguage,
                )
            }

            when {
                debugState == CatalogueDebugState.LOADING || homeState is UiState.Loading -> {
                    item {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(AppSpacing.Large),
                            modifier = Modifier.testTag("home_loading"),
                        ) {
                            LoadingSkeleton(lines = 2)
                            LoadingSkeleton(lines = 3)
                        }
                    }
                }

                debugState == CatalogueDebugState.ERROR || homeState is UiState.Error -> {
                    item {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_error"),
                        ) {
                            ErrorState(
                                title = stringResource(R.string.home_error_title),
                                description = stringResource(R.string.home_error_desc),
                            )
                            PillButton(
                                label = stringResource(R.string.retry),
                                onClick = onRetry,
                                modifier = Modifier.testTag("home_retry_button"),
                            )
                        }
                    }
                }

                debugState == CatalogueDebugState.EMPTY -> {
                    item {
                        EmptyState(
                            title = stringResource(R.string.home_empty_title),
                            description = stringResource(R.string.home_empty_desc),
                            modifier = Modifier.testTag("home_empty"),
                        )
                    }
                }

                homeState is UiState.Success -> {
                    val data = homeState.data
                    item {
                        HomeShelfSection(
                            title = stringResource(R.string.shelf_recently_added),
                            books = data.recentlyAdded,
                            onOpenBook = onOpenBook,
                        )
                    }
                    if (selectedLanguage == null || selectedLanguage == BookLanguage.UR) {
                        item {
                            HomeShelfSection(
                                title = stringResource(R.string.shelf_urdu_classics),
                                books = data.urduClassics,
                                onOpenBook = onOpenBook,
                            )
                        }
                    }
                    if (selectedLanguage == null || selectedLanguage == BookLanguage.EN) {
                        item {
                            HomeShelfSection(
                                title = stringResource(R.string.shelf_free_english_novels),
                                books = data.freeEnglishNovels,
                                onOpenBook = onOpenBook,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinueReadingCard(
    book: Book?,
    onOpenBook: (String) -> Unit,
) {
    val openCd = if (book != null) {
        stringResource(R.string.cd_continue_reading_open, book.title)
    } else {
        stringResource(R.string.continue_reading_empty_title)
    }

    BookCardSurface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("continue_reading_card")
            .then(
                if (book != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .semantics { contentDescription = openCd }
                        .clickable(role = Role.Button) { onOpenBook(book.id) }
                } else {
                    Modifier
                },
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.Large),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (book != null) {
                BookCoverArt(
                    book = book,
                    modifier = Modifier.size(width = 52.dp, height = 72.dp),
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                    contentDescription = null,
                    tint = AppColors.PrimaryDark,
                    modifier = Modifier.size(32.dp),
                )
            }
            Spacer(Modifier.width(AppSpacing.Large))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.continue_reading_title),
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = AppColors.PrimaryDark,
                        letterSpacing = 0.8.sp,
                    ),
                )
                Spacer(Modifier.height(AppSpacing.XSmall))
                if (book != null) {
                    val isUrduBook = book.language == BookLanguage.UR
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = if (isUrduBook) UrduFontFamily else MaterialTheme.typography.titleMedium.fontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = book.authorLabel,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = if (isUrduBook) UrduFontFamily else MaterialTheme.typography.bodyMedium.fontFamily,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.continue_reading_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.continue_reading_empty_desc),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun LanguageChipRow(
    selectedLanguage: BookLanguage?,
    onSelectLanguage: (BookLanguage?) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.Small),
        modifier = Modifier.fillMaxWidth(),
    ) {
        HomeLanguageChip(
            label = stringResource(R.string.lang_all),
            selected = selectedLanguage == null,
            onClick = { onSelectLanguage(null) },
            testTag = "home_lang_all",
        )
        HomeLanguageChip(
            label = stringResource(R.string.lang_urdu),
            selected = selectedLanguage == BookLanguage.UR,
            onClick = { onSelectLanguage(BookLanguage.UR) },
            testTag = "home_lang_ur",
        )
        HomeLanguageChip(
            label = stringResource(R.string.lang_english),
            selected = selectedLanguage == BookLanguage.EN,
            onClick = { onSelectLanguage(BookLanguage.EN) },
            testTag = "home_lang_en",
        )
    }
}

@Composable
private fun HomeLanguageChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = AppColors.Secondary,
            selectedLabelColor = AppColors.DeepTeal,
            containerColor = AppColors.Surface,
            labelColor = AppColors.TextPrimary,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = AppColors.Border,
            selectedBorderColor = AppColors.PrimaryDark,
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag),
    )
}

@Composable
private fun HomeShelfSection(
    title: String,
    books: List<Book>,
    onOpenBook: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.Medium)) {
        SectionHeader(title = title)
        if (books.isEmpty()) {
            Text(
                text = stringResource(R.string.shelf_empty),
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.Medium),
            ) {
                items(books, key = { it.id }) { book ->
                    CatalogueBookCard(
                        book = book,
                        onClick = { onOpenBook(book.id) },
                        modifier = Modifier
                            .width(154.dp)
                            .height(242.dp),
                    )
                }
            }
        }
    }
}
