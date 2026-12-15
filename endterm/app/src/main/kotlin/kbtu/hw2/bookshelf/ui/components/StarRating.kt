package kbtu.hw2.bookshelf.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kbtu.hw2.bookshelf.ui.theme.StarGold

/** Read-only stars for an average rating (rounded to whole stars). */
@Composable
fun StarRating(
    rating: Double,
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
) {
    val filled = Math.round(rating).toInt()
    Row(modifier = modifier) {
        repeat(5) { index ->
            Icon(
                imageVector = if (index < filled) Icons.Default.Star else Icons.Default.StarBorder,
                contentDescription = null,
                tint = StarGold,
                modifier = Modifier.size(size),
            )
        }
    }
}

/** Tappable stars for choosing a rating from 1 to 5. */
@Composable
fun StarPicker(
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier) {
        repeat(5) { index ->
            IconButton(onClick = { onValueChange(index + 1) }) {
                Icon(
                    imageVector = if (index < value) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "${index + 1} stars",
                    tint = StarGold,
                )
            }
        }
    }
}
