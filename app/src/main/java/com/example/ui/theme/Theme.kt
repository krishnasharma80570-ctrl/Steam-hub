package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun AllOttStreamerTheme(
    provider: String? = "All",
    content: @Composable () -> Unit
) {
    val primaryColor = when (provider) {
        "Netflix" -> NetflixRed
        "Prime Video" -> PrimeBlue
        "Disney+" -> DisneyBlue
        "Crunchyroll" -> CrunchyrollOrange
        "HBO Max" -> HboMaxPurple
        else -> DefaultGold
    }

    val colorScheme = darkColorScheme(
        primary = primaryColor,
        secondary = primaryColor.copy(alpha = 0.8f),
        tertiary = primaryColor.copy(alpha = 0.5f),
        background = DarkBg,
        surface = DarkSurface,
        onBackground = Color.White,
        onSurface = Color.White,
        onPrimary = Color.White,
        onSecondary = Color.White
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
