package kbtu.hw2.bookshelf.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = BrownPrimary,
    onPrimary = Color.White,
    primaryContainer = BrownLight,
    onPrimaryContainer = BrownDark,
    secondary = BrownDark,
)

private val DarkColors = darkColorScheme(
    primary = BrownLight,
    onPrimary = BrownDark,
    primaryContainer = BrownDark,
    onPrimaryContainer = BrownLight,
    secondary = BrownLight,
)

@Composable
fun BookshelfTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        content = content,
    )
}
