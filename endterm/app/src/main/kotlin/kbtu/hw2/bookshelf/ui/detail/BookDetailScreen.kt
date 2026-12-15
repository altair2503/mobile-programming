package kbtu.hw2.bookshelf.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kbtu.hw2.bookshelf.domain.Book
import kbtu.hw2.bookshelf.domain.ReadingPolicy
import kbtu.hw2.bookshelf.domain.TimerPhase
import kbtu.hw2.bookshelf.domain.TimerView
import kbtu.hw2.bookshelf.domain.formatCountdown
import kbtu.hw2.bookshelf.domain.Review
import kbtu.hw2.bookshelf.domain.ShelfEntry
import kbtu.hw2.bookshelf.domain.ShelfStatus
import kbtu.hw2.bookshelf.ui.common.CollectUiEvents
import kbtu.hw2.bookshelf.ui.common.SignInPrompts
import kbtu.hw2.bookshelf.ui.common.formatDate
import kbtu.hw2.bookshelf.ui.components.BookCover
import kbtu.hw2.bookshelf.ui.components.ConfirmDialog
import kbtu.hw2.bookshelf.ui.components.EmptyState
import kbtu.hw2.bookshelf.ui.components.ReadingProgressDialog
import kbtu.hw2.bookshelf.ui.components.StarRating
import kbtu.hw2.bookshelf.ui.theme.Dimens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookDetailScreen(
    viewModel: BookDetailViewModel,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val goalMinutes by viewModel.goalInputText.collectAsStateWithLifecycle()
    val timer by viewModel.timerView.collectAsStateWithLifecycle()
    CollectUiEvents(viewModel.events, onNavigateBack = onBack)
    val book = uiState.book
    val signedIn = uiState.currentUserId != null

    // Dialog state. Dialogs stay open across rotation; the entry they refer to is re-read from the cache.
    var showProgress by rememberSaveable { mutableStateOf(false) }
    var showReview by rememberSaveable { mutableStateOf(false) }
    var confirmDeleteBook by rememberSaveable { mutableStateOf(false) }

    /** Guests are sent to sign-in instead of performing a restricted action. */
    fun requireSignIn(action: () -> Unit) {
        if (signedIn) action() else SignInPrompts.request()
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = book?.title ?: "Book details",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (book != null) {
                        IconButton(onClick = { requireSignIn { onEdit(book.id) } }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit book")
                        }
                        IconButton(onClick = { requireSignIn { confirmDeleteBook = true } }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete book")
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        when {
            uiState.isLoading -> Unit
            book == null -> EmptyState(
                title = "Book not found",
                message = "This book may have been deleted.",
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize(),
            )
            else -> LazyColumn(
                modifier = Modifier.padding(innerPadding),
                contentPadding = PaddingValues(Dimens.screenPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.cardSpacing),
            ) {
                item(key = "info") {
                    BookHeader(book = book)
                }
                item(key = "shelf") {
                    ShelfSection(
                        entry = uiState.shelfEntry,
                        onSetShelf = { status -> requireSignIn { viewModel.setShelf(status) } },
                        onProgress = { requireSignIn { showProgress = true } },
                        onRemove = { requireSignIn { viewModel.removeFromShelf() } },
                    )
                }
                if (uiState.shelfEntry?.status == ShelfStatus.CURRENTLY_READING) {
                    item(key = "reading-goal") {
                        val activeTimer = timer
                        if (activeTimer == null) {
                            ReadingGoalSection(
                                minutesText = goalMinutes,
                                onMinutesChange = viewModel::onGoalInputChange,
                                onStart = { requireSignIn { viewModel.scheduleReadingGoal() } },
                            )
                        } else {
                            ReadingTimerCard(
                                timer = activeTimer,
                                onStart = viewModel::startTimer,
                                onPause = viewModel::pauseTimer,
                                onResume = viewModel::resumeTimer,
                                onReset = viewModel::resetTimer,
                                onAddFiveMinutes = viewModel::addFiveMinutes,
                                onClose = viewModel::closeTimer,
                            )
                        }
                    }
                }
                item(key = "reviews-header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Reviews (${uiState.reviews.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        OutlinedButton(onClick = { requireSignIn { showReview = true } }) {
                            Text(if (uiState.myReview == null) "Rate & review" else "Edit your review")
                        }
                    }
                }
                if (uiState.reviews.isEmpty()) {
                    item(key = "no-reviews") {
                        Text(
                            text = "No reviews yet. Be the first to rate this book.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    items(uiState.reviews, key = { it.id }) { review ->
                        ReviewCard(
                            review = review,
                            isMine = review.userId == uiState.currentUserId,
                            onDelete = viewModel::deleteReview,
                        )
                    }
                }
            }
        }
    }

    val shelfEntry = uiState.shelfEntry
    if (showProgress && book != null && shelfEntry != null) {
        ReadingProgressDialog(
            bookTitle = book.title,
            pages = book.pages,
            initialPage = shelfEntry.currentPage,
            onSave = { page ->
                viewModel.updateProgress(page)
                showProgress = false
            },
            onDismiss = { showProgress = false },
        )
    }

    if (showReview) {
        ReviewDialog(
            initialRating = uiState.myReview?.rating ?: 0,
            initialText = uiState.myReview?.text.orEmpty(),
            onSave = { rating, text ->
                viewModel.saveReview(rating, text)
                showReview = false
            },
            onDismiss = { showReview = false },
        )
    }

    if (confirmDeleteBook && book != null) {
        ConfirmDialog(
            title = "Delete \"${book.title}\"?",
            text = "The book and its reviews will be removed. Books on someone's shelf cannot be deleted.",
            confirmLabel = "Delete",
            onConfirm = {
                viewModel.deleteBook()
                confirmDeleteBook = false
            },
            onDismiss = { confirmDeleteBook = false },
        )
    }
}

@Composable
private fun BookHeader(book: Book) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BookCover(
            coverUrl = book.coverUrl,
            title = book.title,
            modifier = Modifier
                .padding(top = 8.dp)
                .width(160.dp)
                .height(240.dp)
                .shadow(elevation = 8.dp, shape = RoundedCornerShape(12.dp)),
        )
        Text(
            text = book.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            text = book.author,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            StarRating(rating = book.averageRating, size = 20.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (book.ratingsCount == 0) {
                    "No ratings yet"
                } else {
                    "${"%.1f".format(book.averageRating)} from ${book.ratingsCount} rating(s)"
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Text(
            text = "${book.pages} pages · ${book.genres.sorted().joinToString(" · ")}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ShelfSection(
    entry: ShelfEntry?,
    onSetShelf: (ShelfStatus) -> Unit,
    onProgress: () -> Unit,
    onRemove: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Your shelf",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ShelfStatus.entries.forEach { status ->
                FilterChip(
                    selected = entry?.status == status,
                    onClick = { onSetShelf(status) },
                    label = { Text(status.label, maxLines = 1) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (entry == null) {
            Text(
                text = "Not on your shelf yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            if (entry.status == ShelfStatus.CURRENTLY_READING) {
                LinearProgressIndicator(progress = { entry.progress }, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Page ${entry.currentPage} of ${entry.bookPages}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Button(onClick = onProgress) { Text("Update progress") }
                }
            }
            entry.finishedAt?.let {
                Text(
                    text = "Finished ${it.formatDate()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onRemove) {
                Text("Remove from shelf", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun ReadingGoalSection(
    minutesText: String,
    onMinutesChange: (String) -> Unit,
    onStart: () -> Unit,
) {
    val invalid = ReadingPolicy.parseGoalMinutes(minutesText) == null
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Set goal to read",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = minutesText,
                onValueChange = onMinutesChange,
                label = { Text("Minutes") },
                singleLine = true,
                isError = invalid,
                supportingText = { if (invalid) Text(BookDetailViewModel.GOAL_ERROR) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            Button(onClick = onStart) { Text("Start") }
        }
    }
}

/** Countdown card: big time, progress bar and the controls that fit the current state. */
@Composable
private fun ReadingTimerCard(
    timer: TimerView,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onReset: () -> Unit,
    onAddFiveMinutes: () -> Unit,
    onClose: () -> Unit,
) {
    val statusText = when (timer.phase) {
        TimerPhase.IDLE -> "Ready to start"
        TimerPhase.RUNNING -> "Reading…"
        TimerPhase.PAUSED -> "Paused"
        TimerPhase.FINISHED -> "Time is up!"
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Reading timer",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, contentDescription = "Close timer")
                }
            }
            Text(
                text = formatCountdown(timer.remainingMillis),
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = if (timer.phase == TimerPhase.FINISHED) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            LinearProgressIndicator(
                progress = { timer.progress },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (timer.phase) {
                    TimerPhase.IDLE -> Button(onClick = onStart) { Text("Start") }
                    TimerPhase.RUNNING -> Button(onClick = onPause) { Text("Pause") }
                    TimerPhase.PAUSED -> Button(onClick = onResume) { Text("Resume") }
                    TimerPhase.FINISHED -> Button(onClick = onStart) { Text("Start again") }
                }
                if (timer.phase != TimerPhase.IDLE) {
                    OutlinedButton(onClick = onReset) { Text("Reset") }
                }
            }
            if (timer.phase != TimerPhase.FINISHED) {
                TextButton(onClick = onAddFiveMinutes) { Text("+5 min") }
            }
        }
    }
}

@Composable
private fun ReviewCard(
    review: Review,
    isMine: Boolean,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StarRating(rating = review.rating.toDouble(), size = 14.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isMine) "${review.userName} (you)" else review.userName,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = review.updatedAt.formatDate(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (review.text.isNotBlank()) {
                Text(text = review.text, style = MaterialTheme.typography.bodyMedium)
            }
            if (isMine) {
                TextButton(onClick = onDelete) {
                    Text("Delete review", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
