package com.agcompanies.bookverse.features.discover

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.agcompanies.bookverse.R
import com.agcompanies.bookverse.app.CatalogueDebugState
import com.agcompanies.bookverse.app.DiscoverSearchState
import com.agcompanies.bookverse.app.UiState
import com.agcompanies.bookverse.core.theme.AppColors
import com.agcompanies.bookverse.core.theme.AppRadii
import com.agcompanies.bookverse.core.theme.AppSpacing
import com.agcompanies.bookverse.features.catalogue.domain.BookFormat
import com.agcompanies.bookverse.features.catalogue.domain.BookLanguage
import com.agcompanies.bookverse.features.catalogue.domain.CatalogueFilters
import com.agcompanies.bookverse.features.catalogue.domain.CataloguePage
import com.agcompanies.bookverse.features.catalogue.presentation.CatalogueDebugControls
import com.agcompanies.bookverse.features.catalogue.presentation.OfflineSimulationBanner
import com.agcompanies.bookverse.shared.components.CatalogueBookCard
import com.agcompanies.bookverse.shared.components.EmptyState
import com.agcompanies.bookverse.shared.components.ErrorState
import com.agcompanies.bookverse.shared.components.LoadingSkeleton
import com.agcompanies.bookverse.shared.components.PillButton

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiscoverScreen(
    searchState: DiscoverSearchState,
    resultsState: UiState<CataloguePage>,
    debugState: CatalogueDebugState,
    isOfflineFallback: Boolean = false,
    onQueryChange: (String) -> Unit,
    onFiltersChange: (CatalogueFilters) -> Unit,
    onPageChange: (Int) -> Unit,
    onSelectDebugState: (CatalogueDebugState) -> Unit,
    onRetry: () -> Unit,
    onOpenBook: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val categories = listOf(
        null to stringResource(R.string.category_all),
        "Poetry" to stringResource(R.string.category_poetry),
        "Novels" to stringResource(R.string.category_novels),
        "Stories" to stringResource(R.string.category_stories),
        "Comics" to stringResource(R.string.category_comics),
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("discover_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 152.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(
                horizontal = AppSpacing.PageHorizontal,
                vertical = AppSpacing.Large,
            ),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.Medium),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.Medium),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.Medium)) {
                    CatalogueDebugControls(
                        currentState = debugState,
                        onSelectState = onSelectDebugState,
                    )
                    if (debugState == CatalogueDebugState.OFFLINE) {
                        OfflineSimulationBanner(text = stringResource(R.string.offline_simulation_home))
                    } else if (isOfflineFallback) {
                        OfflineSimulationBanner(
                            text = stringResource(R.string.offline_cached_catalogue_banner),
                            modifier = Modifier.testTag("discover_offline_cache_banner"),
                        )
                    }
                    OutlinedTextField(
                        value = searchState.queryInput,
                        onValueChange = onQueryChange,
                        placeholder = { Text(stringResource(R.string.discover_search_hint)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = stringResource(R.string.cd_search_catalogue),
                                tint = AppColors.PrimaryDark,
                            )
                        },
                        trailingIcon = {
                            if (searchState.queryInput.isNotEmpty()) {
                                IconButton(
                                    onClick = { onQueryChange("") },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("discover_clear_search"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.cd_clear_search),
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(AppRadii.Card),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = AppColors.Surface,
                            unfocusedContainerColor = AppColors.Surface,
                            focusedBorderColor = AppColors.PrimaryDark,
                            unfocusedBorderColor = AppColors.Border,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("discover_search_input"),
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.Small),
                    ) {
                        items(categories) { (categoryValue, label) ->
                            val selected = searchState.filters.category == categoryValue
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onFiltersChange(searchState.filters.copy(category = categoryValue))
                                },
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
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.Small),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.Small),
                    ) {
                        LanguageFilterDropdown(
                            selected = searchState.filters.language,
                            onSelect = { onFiltersChange(searchState.filters.copy(language = it)) },
                        )
                        FormatFilterDropdown(
                            selected = searchState.filters.format,
                            onSelect = { onFiltersChange(searchState.filters.copy(format = it)) },
                        )
                        FilterChip(
                            selected = searchState.filters.freeOnly,
                            onClick = {
                                onFiltersChange(searchState.filters.copy(freeOnly = !searchState.filters.freeOnly))
                            },
                            label = { Text(stringResource(R.string.filter_free)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AppColors.Secondary,
                                selectedLabelColor = AppColors.DeepTeal,
                                containerColor = AppColors.Surface,
                            ),
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                        FilterChip(
                            selected = searchState.filters.publicDomainOnly,
                            onClick = {
                                onFiltersChange(
                                    searchState.filters.copy(publicDomainOnly = !searchState.filters.publicDomainOnly),
                                )
                            },
                            label = { Text(stringResource(R.string.filter_public_domain)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AppColors.Secondary,
                                selectedLabelColor = AppColors.DeepTeal,
                                containerColor = AppColors.Surface,
                            ),
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }
            }

            when {
                debugState == CatalogueDebugState.LOADING || resultsState is UiState.Loading -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.Large)) {
                            LoadingSkeleton(lines = 3)
                            LoadingSkeleton(lines = 3)
                        }
                    }
                }

                debugState == CatalogueDebugState.ERROR || resultsState is UiState.Error -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            ErrorState(
                                title = stringResource(R.string.discover_error_title),
                                description = stringResource(R.string.discover_error_desc),
                            )
                            PillButton(
                                label = stringResource(R.string.retry),
                                onClick = onRetry,
                            )
                        }
                    }
                }

                debugState == CatalogueDebugState.EMPTY ||
                    (resultsState is UiState.Success && resultsState.data.books.isEmpty()) -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyState(
                            title = stringResource(R.string.discover_empty_title),
                            description = stringResource(R.string.discover_empty_desc),
                            modifier = Modifier.testTag("discover_empty"),
                        )
                    }
                }

                resultsState is UiState.Success -> {
                    val pageData = resultsState.data
                    items(pageData.books, key = { it.id }) { book ->
                        CatalogueBookCard(
                            book = book,
                            onClick = { onOpenBook(book.id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(258.dp),
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        PaginationRow(
                            page = pageData.page,
                            totalCount = pageData.totalCount,
                            hasPrevious = pageData.page > 1,
                            hasNext = pageData.hasMore,
                            onPrevious = { onPageChange(pageData.page - 1) },
                            onNext = { onPageChange(pageData.page + 1) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguageFilterDropdown(
    selected: BookLanguage?,
    onSelect: (BookLanguage?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val label = when (selected) {
        null -> stringResource(R.string.filter_language_all)
        BookLanguage.EN -> stringResource(R.string.lang_english)
        BookLanguage.UR -> stringResource(R.string.lang_urdu)
    }

    Box {
        OutlinedButton(
            onClick = { expanded = true },
            shape = RoundedCornerShape(AppRadii.Small),
            border = BorderStroke(1.dp, AppColors.Border),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("discover_lang_filter"),
        ) {
            Text(label, color = AppColors.TextPrimary)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.filter_language_all)) },
                onClick = { expanded = false; onSelect(null) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.lang_urdu)) },
                onClick = { expanded = false; onSelect(BookLanguage.UR) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.lang_english)) },
                onClick = { expanded = false; onSelect(BookLanguage.EN) },
            )
        }
    }
}

@Composable
private fun FormatFilterDropdown(
    selected: BookFormat?,
    onSelect: (BookFormat?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val label = selected?.extension?.uppercase() ?: stringResource(R.string.filter_format_any)

    Box {
        OutlinedButton(
            onClick = { expanded = true },
            shape = RoundedCornerShape(AppRadii.Small),
            border = BorderStroke(1.dp, AppColors.Border),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("discover_format_filter"),
        ) {
            Text(label, color = AppColors.TextPrimary)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.filter_format_any)) },
                onClick = { expanded = false; onSelect(null) },
            )
            BookFormat.entries.forEach { format ->
                DropdownMenuItem(
                    text = { Text(format.extension.uppercase()) },
                    onClick = { expanded = false; onSelect(format) },
                )
            }
        }
    }
}

@Composable
private fun PaginationRow(
    page: Int,
    totalCount: Int,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = AppSpacing.Small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        IconButton(
            onClick = onPrevious,
            enabled = hasPrevious,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("discover_prev_page"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.cd_previous_page),
            )
        }
        Spacer(Modifier.width(AppSpacing.Small))
        Text(
            text = stringResource(R.string.discover_page_summary, page, totalCount),
            style = MaterialTheme.typography.labelLarge,
        )
        Spacer(Modifier.width(AppSpacing.Small))
        IconButton(
            onClick = onNext,
            enabled = hasNext,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("discover_next_page"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = stringResource(R.string.cd_next_page),
            )
        }
    }
}
