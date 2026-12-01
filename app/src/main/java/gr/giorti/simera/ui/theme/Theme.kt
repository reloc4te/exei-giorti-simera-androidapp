package gr.giorti.simera.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Gold used for favorites' stars throughout the app. */
val FavoriteGold = Color(0xFFF2B400)

private val Light = lightColorScheme(
    primary = Color(0xFF1E5AA8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E3FF),
    onPrimaryContainer = Color(0xFF001B3E),
    secondary = Color(0xFFB4456F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFD9E3),
    onSecondaryContainer = Color(0xFF3E0021),
    tertiary = Color(0xFF7A5900),
    tertiaryContainer = Color(0xFFFFDEA1),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFA9C7FF),
    onPrimary = Color(0xFF003063),
    primaryContainer = Color(0xFF00468C),
    onPrimaryContainer = Color(0xFFD6E3FF),
    secondary = Color(0xFFFFB0C9),
    onSecondary = Color(0xFF5E1138),
    secondaryContainer = Color(0xFF7C2B4F),
    onSecondaryContainer = Color(0xFFFFD9E3),
    tertiary = Color(0xFFF2BF48),
    tertiaryContainer = Color(0xFF5C4200),
)

@Composable
fun GiortiTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    // Brand colors on every device (no dynamic color) so the app keeps its own look.
    MaterialTheme(colorScheme = if (darkTheme) Dark else Light, content = content)
}
