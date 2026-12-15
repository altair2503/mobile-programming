package kbtu.hw2.bookshelf.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * One bar of [BookStatsChart]. [fraction] is the bar height in 0..1 relative to the tallest bar,
 * and [percent] is the share of all books in whole percent.
 */
data class ChartBar(
    val label: String,
    val count: Int,
    val fraction: Float,
    val percent: Int,
)

/** Compact bar chart drawn with Compose [Canvas] in the theme colors. Shows an empty state when all counts are zero. */
@Composable
fun BookStatsChart(
    title: String,
    bars: List<ChartBar>,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        if (bars.all { it.count == 0 }) {
            EmptyState(
                title = "No books yet",
                message = "Books you add to your shelf will be charted here.",
            )
            return@Card
        }

        val colors = MaterialTheme.colorScheme
        val barColors = listOf(colors.primary, colors.secondary, colors.tertiary)

        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                bars.forEachIndexed { index, bar ->
                    val barColor = barColors[index % barColors.size]
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(bar.count.toString(), style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(4.dp))
                        Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
                            val barHeight = size.height * bar.fraction
                            drawRect(
                                color = barColor,
                                topLeft = Offset(0f, size.height - barHeight),
                                size = Size(size.width, barHeight),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = bar.label,
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "${bar.percent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
