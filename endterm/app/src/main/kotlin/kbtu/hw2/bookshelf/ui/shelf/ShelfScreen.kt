package kbtu.hw2.bookshelf.ui.shelf

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kbtu.hw2.bookshelf.domain.ShelfEntry
import kbtu.hw2.bookshelf.domain.ShelfStatus
import kbtu.hw2.bookshelf.ui.common.CollectUiEvents
import kbtu.hw2.bookshelf.ui.components.EmptyState
import kbtu.hw2.bookshelf.ui.components.BookStatsChart
import kbtu.hw2.bookshelf.ui.components.ErrorState
import kbtu.hw2.bookshelf.ui.components.LoadingState
import kbtu.hw2.bookshelf.ui.components.ReadingProgressDialog
import kbtu.hw2.bookshelf.ui.components.ShelfCard
import kbtu.hw2.bookshelf.ui.theme.Dimens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShelfScreen(
    viewModel: ShelfViewModel,
    onBack: () -> Unit,
    onOpenBook: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    CollectUiEvents(viewModel.events)

    /** The entry whose progress is being edited. Not saved across rotation: the dialog is simply closed. */
    var progressTarget by remember { mutableStateOf<ShelfEntry?>(null) }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("My shelf") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = Dimens.screenPadding,
                end = Dimens.screenPadding,
                top = Dimens.cardSpacing,
                bottom = Dimens.screenPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(Dimens.cardSpacing),
        ) {
            item(key = "filters") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ShelfFilter.entries.forEach { filter ->
                        val count = filter.status?.let { uiState.counts[it] } ?: uiState.totalCount
                        FilterChip(
                            selected = uiState.filter == filter,
                            onClick = { viewModel.setFilter(filter) },
                            label = { Text("${filter.label} ($count)") },
                        )
                    }
                }
            }

            if (uiState.totalCount > 0) {
                item(key = "stats") {
                    BookStatsChart(title = "Your shelf", bars = uiState.chartBars)
                }
            }

            if (uiState.isSyncing && uiState.totalCount > 0) {
                item(key = "sync") {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            when {
                uiState.totalCount == 0 && uiState.isSyncing -> item(key = "loading") {
                    LoadingState(message = "Loading your shelf…")
                }
                uiState.totalCount == 0 && uiState.syncError != null -> item(key = "error") {
                    ErrorState(
                        title = "Could not load your shelf",
                        message = uiState.syncError.orEmpty(),
                        onRetry = viewModel::retry,
                    )
                }
                uiState.totalCount == 0 -> item(key = "empty") {
                    EmptyState(
                        title = "Your shelf is empty",
                        message = "Open a book and add it to Want to read or Currently reading.",
                    )
                }
                uiState.sections.isEmpty() -> item(key = "no-matches") {
                    EmptyState(
                        title = "Nothing here",
                        message = "No books in \"${uiState.filter.label}\" yet.",
                    )
                }
                else -> uiState.sections.forEach { section ->
                    item(key = "header:${section.status.name}") {
                        Text(
                            text = "${section.status.label} (${section.entries.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    items(section.entries, key = { it.bookId }) { entry ->
                        ShelfCard(
                            entry = entry,
                            onOpen = { onOpenBook(entry.bookId) },
                            onUpdateProgress = { progressTarget = entry },
                            onMove = { status -> viewModel.moveTo(entry.bookId, status) },
                            onRemove = { viewModel.remove(entry.bookId) },
                        )
                    }
                }
            }
        }
    }

    progressTarget?.let { entry ->
        ReadingProgressDialog(
            bookTitle = entry.bookTitle,
            pages = entry.bookPages,
            initialPage = entry.currentPage,
            onSave = { page ->
                viewModel.updateProgress(entry.bookId, page)
                progressTarget = null
            },
            onDismiss = { progressTarget = null },
        )
    }
}
