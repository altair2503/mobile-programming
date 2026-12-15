package kbtu.hw2.bookshelf.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kbtu.hw2.bookshelf.domain.ShelfEntry
import kbtu.hw2.bookshelf.domain.ShelfStatus
import kbtu.hw2.bookshelf.ui.common.formatDate

/** One book on the user's shelf, with the actions that make sense for its status. */
@Composable
fun ShelfCard(
    entry: ShelfEntry,
    onOpen: () -> Unit,
    onUpdateProgress: () -> Unit,
    onMove: (ShelfStatus) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            BookCover(
                coverUrl = entry.bookCoverUrl,
                title = entry.bookTitle,
                modifier = Modifier
                    .width(56.dp)
                    .height(80.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = entry.bookTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = entry.bookAuthor,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                StatusBadge(text = entry.status.label, color = MaterialTheme.colorScheme.primary)

                when (entry.status) {
                    ShelfStatus.CURRENTLY_READING -> {
                        LinearProgressIndicator(
                            progress = { entry.progress },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "Page ${entry.currentPage} of ${entry.bookPages}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ShelfStatus.READ -> entry.finishedAt?.let {
                        Text(
                            text = "Finished ${it.formatDate()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ShelfStatus.WANT_TO_READ -> Unit
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    when (entry.status) {
                        ShelfStatus.WANT_TO_READ -> {
                            Button(onClick = { onMove(ShelfStatus.CURRENTLY_READING) }) { Text("Start") }
                            OutlinedButton(onClick = { onMove(ShelfStatus.READ) }) { Text("Mark read") }
                        }
                        ShelfStatus.CURRENTLY_READING -> {
                            Button(onClick = onUpdateProgress) { Text("Progress") }
                            OutlinedButton(onClick = { onMove(ShelfStatus.READ) }) { Text("Mark read") }
                        }
                        ShelfStatus.READ -> {
                            OutlinedButton(onClick = { onMove(ShelfStatus.CURRENTLY_READING) }) { Text("Read again") }
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(onClick = onRemove) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Remove ${entry.bookTitle} from shelf",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}
