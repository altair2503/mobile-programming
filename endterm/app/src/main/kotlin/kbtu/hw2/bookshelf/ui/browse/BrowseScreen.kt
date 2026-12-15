package kbtu.hw2.bookshelf.ui.browse

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kbtu.hw2.bookshelf.ui.common.CollectUiEvents
import kbtu.hw2.bookshelf.ui.components.BookCard
import kbtu.hw2.bookshelf.ui.components.BookSearchField
import kbtu.hw2.bookshelf.ui.components.EmptyState
import kbtu.hw2.bookshelf.ui.components.ErrorState
import kbtu.hw2.bookshelf.ui.components.LoadingState
import kbtu.hw2.bookshelf.ui.components.ProgressTabIcon
import kbtu.hw2.bookshelf.ui.theme.Dimens
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseScreen(
    viewModel: BrowseViewModel,
    onOpenBook: (String) -> Unit,
    onAddBook: () -> Unit,
    onOpenShelf: () -> Unit,
    onOpenDiscover: () -> Unit,
    onOpenAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    CollectUiEvents(viewModel.events)

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Reading Tracker") },
                actions = {
                    IconButton(onClick = onOpenAccount) {
                        Icon(Icons.Default.Person, contentDescription = "Account")
                    }
                    IconButton(onClick = onOpenDiscover) {
                        Icon(Icons.Default.Search, contentDescription = "Discover books online")
                    }
                    IconButton(onClick = onOpenShelf) {
                        ProgressTabIcon(
                            progress = uiState.readFraction,
                            selected = false,
                            contentDescription = "My shelf, ${(uiState.readFraction * 100).roundToInt()}% read",
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddBook,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Add book") },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // The whole screen scrolls: header, filters and list share one LazyColumn.
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = Dimens.screenPadding,
                    end = Dimens.screenPadding,
                    top = Dimens.cardSpacing,
                    bottom = 88.dp, // keeps the last card clear of the "Add book" button
                ),
                verticalArrangement = Arrangement.spacedBy(Dimens.cardSpacing),
            ) {
                item(key = "header:search") {
                    BookSearchField(
                        value = uiState.query,
                        onValueChange = viewModel::onQueryChange,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (uiState.genres.isNotEmpty()) {
                    item(key = "header:genres") {
                        GenreFilterRow(
                            genres = uiState.genres,
                            selectedGenre = uiState.selectedGenre,
                            onAllClick = viewModel::onAllGenresClick,
                            onGenreClick = viewModel::onGenreClick,
                        )
                    }
                }

                if (uiState.isSyncing && !uiState.isCatalogEmpty) {
                    item(key = "header:sync") {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }

                when {
                    uiState.isCatalogEmpty && uiState.isSyncing -> item(key = "state:loading") {
                        LoadingState(message = "Loading books from the server…")
                    }
                    uiState.isCatalogEmpty && uiState.syncError != null -> item(key = "state:error") {
                        ErrorState(
                            title = "Could not load books",
                            message = uiState.syncError.orEmpty(),
                            onRetry = viewModel::retryCatalog,
                        )
                    }
                    uiState.isCatalogEmpty -> item(key = "state:empty") {
                        EmptyState(
                            title = "No books yet",
                            message = "Tap \"Add book\" or discover books online with the search button.",
                        )
                    }
                    uiState.books.isEmpty() -> item(key = "state:no-matches") {
                        EmptyState(
                            title = "No matches",
                            message = "No books match your search or genre filter.",
                        )
                    }
                    else -> items(uiState.books, key = { it.id }) { book ->
                        BookCard(
                            book = book,
                            shelfStatus = uiState.shelfStatuses[book.id],
                            onClick = { onOpenBook(book.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GenreFilterRow(
    genres: Set<String>,
    selectedGenre: String?,
    onAllClick: () -> Unit,
    onGenreClick: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = selectedGenre == null,
            onClick = onAllClick,
            label = { Text("All genres", style = MaterialTheme.typography.labelLarge) },
        )
        genres.sorted().forEach { genre ->
            FilterChip(
                selected = selectedGenre == genre,
                onClick = { onGenreClick(genre) },
                label = { Text(genre) },
            )
        }
    }
}
