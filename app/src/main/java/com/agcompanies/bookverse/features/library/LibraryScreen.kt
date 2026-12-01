package com.agcompanies.bookverse.features.library

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.agcompanies.bookverse.R
import com.agcompanies.bookverse.app.BookVerseViewModel
import com.agcompanies.bookverse.core.theme.AppColors
import com.agcompanies.bookverse.core.theme.AppRadii
import com.agcompanies.bookverse.core.theme.AppSpacing
import com.agcompanies.bookverse.core.theme.LocalReduceEffects
import com.agcompanies.bookverse.core.theme.UrduFontFamily
import com.agcompanies.bookverse.features.catalogue.domain.Book
import com.agcompanies.bookverse.features.catalogue.domain.BookLanguage
import com.agcompanies.bookverse.features.library.data.ReadingListEntity
import com.agcompanies.bookverse.features.reader.domain.ReaderBookmark
import com.agcompanies.bookverse.features.reader.domain.ReaderPosition
import com.agcompanies.bookverse.shared.components.BookCoverArt
import com.agcompanies.bookverse.shared.components.EmptyState
import com.agcompanies.bookverse.shared.components.PillButton
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    initialTabIndex: Int,
    viewModel: BookVerseViewModel,
    onOpenBook: (String) -> Unit,
    onOpenReader: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(initialTabIndex.coerceIn(0, 3)) }
    LaunchedEffect(initialTabIndex) {
        selectedTab = initialTabIndex.coerceIn(0, 3)
    }

    val downloadedBooks by viewModel.downloadedBooks.collectAsState()
    val readerBookmarks by viewModel.readerBookmarks.collectAsState()
    val historyBooks by viewModel.readingHistory.collectAsState()
    val readingLists by viewModel.readingLists.collectAsState()

    var activeList by remember { mutableStateOf<ReadingListEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<ReadingListEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<ReadingListEntity?>(null) }

    val reduceEffects = LocalReduceEffects.current
    val dialogContainer = if (reduceEffects) AppColors.Surface else AppColors.GlassSurface
    val scope = rememberCoroutineScope()

    if (activeList != null) {
        BackHandler { activeList = null }
    }

    val tabs = listOf(
        stringResource(R.string.library_tab_downloaded),
        stringResource(R.string.library_tab_bookmarks),
        stringResource(R.string.library_tab_history),
        stringResource(R.string.library_tab_lists),
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("library_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PrimaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = AppColors.Background,
            contentColor = AppColors.PrimaryDark,
            modifier = Modifier.widthIn(max = 760.dp),
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = {
                        selectedTab = index
                        activeList = null
                    },
                    text = {
                        Text(
                            text = title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    modifier = Modifier.testTag("library_tab_$index"),
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
        ) {
            when (selectedTab) {
                0 -> BookListTab(
                    books = downloadedBooks,
                    emptyIcon = Icons.Outlined.DownloadDone,
                    emptyTitle = stringResource(R.string.library_empty_downloads_title),
                    emptyDescription = stringResource(R.string.library_empty_downloads_desc),
                    onOpenBook = onOpenBook,
                    trailingAction = { book ->
                        IconButton(
                            onClick = { scope.launch { viewModel.deleteDownload(book.id) } },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_delete_download),
                                tint = AppColors.TextSecondary,
                            )
                        }
                    },
                )

                1 -> BookmarksTab(
                    bookmarks = readerBookmarks,
                    onClickBookmark = { bookmark ->
                        if (bookmark.location == "book") {
                            onOpenBook(bookmark.bookId)
                        } else {
                            onOpenReader(bookmark.bookId, bookmark.location)
                        }
                    },
                )

                2 -> BookListTab(
                    books = historyBooks,
                    emptyIcon = Icons.Outlined.History,
                    emptyTitle = stringResource(R.string.library_empty_history_title),
                    emptyDescription = stringResource(R.string.library_empty_history_desc),
                    onOpenBook = onOpenBook,
                )

                3 -> {
                    val selectedList = activeList
                    if (selectedList != null) {
                        val listBooks by viewModel.observeListBooks(selectedList.id)
                            .collectAsState(initial = emptyList())
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(
                                    horizontal = AppSpacing.Medium,
                                    vertical = AppSpacing.Small,
                                ),
                            ) {
                                IconButton(
                                    onClick = { activeList = null },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                        contentDescription = stringResource(R.string.cd_back),
                                    )
                                }
                                Text(
                                    text = selectedList.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BookListTab(
                                books = listBooks,
                                emptyIcon = Icons.Outlined.FolderCopy,
                                emptyTitle = stringResource(R.string.list_empty_title),
                                emptyDescription = stringResource(R.string.list_empty_desc),
                                onOpenBook = onOpenBook,
                            )
                        }
                    } else {
                        ReadingListsTab(
                            lists = readingLists,
                            onCreateList = { showCreateDialog = true },
                            onOpenList = { activeList = it },
                            onRenameList = { renameTarget = it },
                            onDeleteList = { deleteTarget = it },
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        ListNameDialog(
            title = stringResource(R.string.dialog_new_list),
            initialName = "",
            containerColor = dialogContainer,
            onDismiss = { showCreateDialog = false },
            onSave = { name ->
                showCreateDialog = false
                scope.launch { viewModel.createReadingList(name) }
            },
        )
    }

    renameTarget?.let { target ->
        ListNameDialog(
            title = stringResource(R.string.dialog_rename_list),
            initialName = target.name,
            containerColor = dialogContainer,
            onDismiss = { renameTarget = null },
            onSave = { name ->
                renameTarget = null
                scope.launch { viewModel.renameReadingList(target.id, name) }
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = dialogContainer,
            title = { Text(stringResource(R.string.dialog_delete_list_title)) },
            text = { Text(stringResource(R.string.dialog_delete_list_body, target.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteTarget = null
                        scope.launch { viewModel.deleteReadingList(target.id) }
                    },
                ) {
                    Text(stringResource(R.string.action_delete), color = AppColors.Error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun BookListTab(
    books: List<Book>,
    emptyIcon: androidx.compose.ui.graphics.vector.ImageVector,
    emptyTitle: String,
    emptyDescription: String,
    onOpenBook: (String) -> Unit,
    trailingAction: (@Composable (Book) -> Unit)? = null,
) {
    if (books.isEmpty()) {
        EmptyState(
            title = emptyTitle,
            description = emptyDescription,
            icon = emptyIcon,
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(
            horizontal = AppSpacing.PageHorizontal,
            vertical = AppSpacing.Large,
        ),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.Medium),
    ) {
        items(books, key = { it.id }) { book ->
            val isUrduBook = book.language == BookLanguage.UR
            Surface(
                shape = RoundedCornerShape(AppRadii.Card),
                color = AppColors.Surface,
                border = BorderStroke(1.dp, AppColors.Border),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable(role = Role.Button) { onOpenBook(book.id) },
            ) {
                Row(
                    modifier = Modifier.padding(AppSpacing.Medium),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BookCoverArt(
                        book = book,
                        modifier = Modifier.size(width = 48.dp, height = 64.dp),
                    )
                    Spacer(Modifier.width(AppSpacing.Medium))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = book.title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = if (isUrduBook) UrduFontFamily else MaterialTheme.typography.titleMedium.fontFamily,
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
                    }
                    if (trailingAction != null) {
                        trailingAction(book)
                    }
                }
            }
        }
    }
}

@Composable
private fun BookmarksTab(
    bookmarks: List<ReaderBookmark>,
    onClickBookmark: (ReaderBookmark) -> Unit,
) {
    if (bookmarks.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.library_empty_bookmarks_title),
            description = stringResource(R.string.library_empty_bookmarks_desc),
            icon = Icons.Outlined.Bookmarks,
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(
            horizontal = AppSpacing.PageHorizontal,
            vertical = AppSpacing.Large,
        ),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.Medium),
    ) {
        items(bookmarks, key = { "${it.bookId}_${it.location}_${it.createdAtMs}" }) { bookmark ->
            val subtitle = when {
                bookmark.location.startsWith("pdf:") ->
                    stringResource(R.string.bookmark_page_label, ReaderPosition.pdfPage(bookmark.location))
                bookmark.location.startsWith("comic:") ->
                    stringResource(R.string.bookmark_page_label, ReaderPosition.comicPage(bookmark.location) + 1)
                bookmark.location.startsWith("epub:") ->
                    stringResource(R.string.bookmark_chapter_label, ReaderPosition.epubChapter(bookmark.location) + 1)
                else -> stringResource(R.string.bookmark_saved_position)
            }
            Surface(
                shape = RoundedCornerShape(AppRadii.Card),
                color = AppColors.Surface,
                border = BorderStroke(1.dp, AppColors.Border),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable(role = Role.Button) { onClickBookmark(bookmark) },
            ) {
                Row(
                    modifier = Modifier.padding(AppSpacing.Large),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Bookmark,
                        contentDescription = null,
                        tint = AppColors.PrimaryDark,
                    )
                    Spacer(Modifier.width(AppSpacing.Medium))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = bookmark.bookTitle,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(text = subtitle, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadingListsTab(
    lists: List<ReadingListEntity>,
    onCreateList: () -> Unit,
    onOpenList: (ReadingListEntity) -> Unit,
    onRenameList: (ReadingListEntity) -> Unit,
    onDeleteList: (ReadingListEntity) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.PageHorizontal, vertical = AppSpacing.Medium),
            horizontalArrangement = Arrangement.End,
        ) {
            PillButton(
                label = stringResource(R.string.new_list),
                icon = Icons.Outlined.Add,
                onClick = onCreateList,
                modifier = Modifier.testTag("library_new_list_button"),
            )
        }
        if (lists.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.library_empty_lists_title),
                description = stringResource(R.string.library_empty_lists_desc),
                icon = Icons.Outlined.FolderCopy,
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = AppSpacing.PageHorizontal, vertical = AppSpacing.Small),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.Medium),
            ) {
                items(lists, key = { it.id }) { list ->
                    var menuExpanded by remember { mutableStateOf(false) }
                    Surface(
                        shape = RoundedCornerShape(AppRadii.Card),
                        color = AppColors.Surface,
                        border = BorderStroke(1.dp, AppColors.Border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable(role = Role.Button) { onOpenList(list) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = AppSpacing.Large, vertical = AppSpacing.Medium),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FolderCopy,
                                contentDescription = null,
                                tint = AppColors.PrimaryDark,
                            )
                            Spacer(Modifier.width(AppSpacing.Medium))
                            Text(
                                text = list.name,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Box {
                                IconButton(
                                    onClick = { menuExpanded = true },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.MoreVert,
                                        contentDescription = stringResource(R.string.cd_list_actions, list.name),
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_rename)) },
                                        onClick = {
                                            menuExpanded = false
                                            onRenameList(list)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_delete)) },
                                        onClick = {
                                            menuExpanded = false
                                            onDeleteList(list)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ListNameDialog(
    title: String,
    initialName: String,
    containerColor: androidx.compose.ui.graphics.Color,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = containerColor,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.dialog_list_name_label)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("list_name_input"),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onSave(name) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("list_name_save"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
