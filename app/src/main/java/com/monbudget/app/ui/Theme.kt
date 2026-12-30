package com.monbudget.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Couleurs des données : séries validées pour le daltonisme, états toujours doublés d'un texte. */
data class DataColors(
    val income: Color, val expense: Color,
    val track: Color, val warning: Color, val critical: Color,
    val hero: Color, val onHero: Color, val onHeroSoft: Color,
)

private val lightData = DataColors(
    income = Color(0xFF257DE0), expense = Color(0xFFF47230),
    track = Color(0xFFDCE6F3), warning = Color(0xFFFBB315), critical = Color(0xFFDC3C3D),
    hero = Color(0xFF0F3F80), onHero = Color.White, onHeroSoft = Color(0xFFCCE0F8),
)
private val darkData = DataColors(
    income = Color(0xFF338CED), expense = Color(0xFFE76624),
    track = Color(0xFF2B3442), warning = Color(0xFFFBB315), critical = Color(0xFFDC3C3D),
    hero = Color(0xFF16345E), onHero = Color.White, onHeroSoft = Color(0xFFB6CDEA),
)

val LocalDataColors = staticCompositionLocalOf { lightData }

private val light = lightColorScheme(
    primary = Color(0xFF1757AC), onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E7FA), onPrimaryContainer = Color(0xFF0B2F62),
    secondaryContainer = Color(0xFFD9E7FA), onSecondaryContainer = Color(0xFF0B2F62),
    background = Color(0xFFF4F6FA), onBackground = Color(0xFF191B1F),
    surface = Color(0xFFF4F6FA), onSurface = Color(0xFF191B1F),
    onSurfaceVariant = Color(0xFF585E69), surfaceVariant = Color(0xFFE6EAF1),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color.White, surfaceContainerHigh = Color.White, surfaceContainerHighest = Color(0xFFE9EDF4),
    outline = Color(0xFF7A818D), outlineVariant = Color(0xFFDDE1E9),
    error = Color(0xFFB3261E),
)
private val dark = darkColorScheme(
    primary = Color(0xFF9DC8F7), onPrimary = Color(0xFF06264F),
    primaryContainer = Color(0xFF1C4274), onPrimaryContainer = Color(0xFFDCEAFC),
    secondaryContainer = Color(0xFF1C4274), onSecondaryContainer = Color(0xFFDCEAFC),
    background = Color(0xFF101113), onBackground = Color(0xFFECEDEF),
    surface = Color(0xFF101113), onSurface = Color(0xFFECEDEF),
    onSurfaceVariant = Color(0xFFA5ABB6), surfaceVariant = Color(0xFF2A2D33),
    surfaceContainerLowest = Color(0xFF191919), surfaceContainerLow = Color(0xFF191B1E),
    surfaceContainer = Color(0xFF191B1E), surfaceContainerHigh = Color(0xFF212429), surfaceContainerHighest = Color(0xFF2A2D33),
    outline = Color(0xFF8A909B), outlineVariant = Color(0xFF30343B),
    error = Color(0xFFF2B8B5),
)

@Composable
fun BudgetTheme(content: @Composable () -> Unit) {
    val isDark = isSystemInDarkTheme()
    CompositionLocalProvider(LocalDataColors provides if (isDark) darkData else lightData) {
        MaterialTheme(colorScheme = if (isDark) dark else light, content = content)
    }
}
