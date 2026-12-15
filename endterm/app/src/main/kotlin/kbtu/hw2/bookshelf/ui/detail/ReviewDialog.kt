package kbtu.hw2.bookshelf.ui.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kbtu.hw2.bookshelf.domain.ReadingPolicy
import kbtu.hw2.bookshelf.ui.components.StarPicker

/** Rating (1-5 stars) and optional text. Edits survive rotation. */
@Composable
fun ReviewDialog(
    initialRating: Int,
    initialText: String,
    onSave: (rating: Int, text: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var rating by rememberSaveable { mutableStateOf(initialRating) }
    var text by rememberSaveable { mutableStateOf(initialText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Your rating and review") },
        text = {
            Column {
                StarPicker(value = rating, onValueChange = { rating = it })
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= ReadingPolicy.MAX_REVIEW_LENGTH) text = it },
                    label = { Text("Review (optional)") },
                    supportingText = { Text("${text.length}/${ReadingPolicy.MAX_REVIEW_LENGTH}") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(rating, text) },
                enabled = rating in ReadingPolicy.MIN_RATING..ReadingPolicy.MAX_RATING,
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
