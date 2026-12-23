package app.nearly.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.nearly.R
import app.nearly.data.ThemeChoice

/** Nearly's palette: deep navy nights, clean white days, one royal blue, a few soft accents. */
@Immutable
data class NearlyColors(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val outline: Color,
    val text: Color,
    val textMuted: Color,
    val primary: Color,
    val onPrimary: Color,
    val coral: Color,
    val cyan: Color,
    val violet: Color,
    val amber: Color,
    val green: Color,
)

val LightNearly = NearlyColors(
    isDark = false,
    bg = Color(0xFFF3F5FB),
    surface = Color(0xFFFFFFFF),
    surfaceHigh = Color(0xFFEDF1FA),
    outline = Color(0xFFE1E6F1),
    text = Color(0xFF0E1430),
    textMuted = Color(0xFF6B7491),
    primary = Color(0xFF1F5EFF),
    onPrimary = Color.White,
    coral = Color(0xFFFF5268),
    cyan = Color(0xFF19B8CC),
    violet = Color(0xFF8E6CFF),
    amber = Color(0xFFFFA928),
    green = Color(0xFF22C38E),
)

val DarkNearly = NearlyColors(
    isDark = true,
    bg = Color(0xFF0D1222),
    surface = Color(0xFF161C30),
    surfaceHigh = Color(0xFF1F2742),
    outline = Color(0xFF29324F),
    text = Color(0xFFF2F5FF),
    textMuted = Color(0xFF8D97B5),
    primary = Color(0xFF2D69FF),
    onPrimary = Color.White,
    coral = Color(0xFFFF5268),
    cyan = Color(0xFF3FD0E0),
    violet = Color(0xFF9B7DFF),
    amber = Color(0xFFFFB547),
    green = Color(0xFF34D399),
)

val LocalNearly = staticCompositionLocalOf { LightNearly }

@OptIn(ExperimentalTextApi::class)
private fun jakarta(weight: Int) = Font(
    R.font.plus_jakarta_sans,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val Jakarta = FontFamily(jakarta(400), jakarta(500), jakarta(600), jakarta(700), jakarta(800))

private fun style(size: Int, weight: Int, line: Int = (size * 1.3).toInt(), spacing: Double = 0.0) =
    TextStyle(fontFamily = Jakarta, fontSize = size.sp, fontWeight = FontWeight(weight), lineHeight = line.sp, letterSpacing = spacing.sp)

private val NearlyType = Typography(
    displayLarge = style(64, 800, 68, -1.5),
    displayMedium = style(44, 800, 48, -1.0),
    displaySmall = style(34, 700, 40, -0.5),
    headlineMedium = style(26, 700, 32, -0.3),
    headlineSmall = style(22, 700, 28),
    titleLarge = style(19, 700, 24),
    titleMedium = style(16, 700, 22),
    titleSmall = style(14, 600, 20),
    bodyLarge = style(16, 500, 23),
    bodyMedium = style(14, 500, 20),
    bodySmall = style(12, 500, 16),
    labelLarge = style(14, 700, 18),
    labelMedium = style(12, 600, 16, 0.2),
    labelSmall = style(10, 700, 14, 0.8),
)

@Composable
fun isDark(choice: ThemeChoice): Boolean = when (choice) {
    ThemeChoice.SYSTEM -> isSystemInDarkTheme()
    ThemeChoice.LIGHT -> false
    ThemeChoice.DARK -> true
}

@Composable
fun NearlyTheme(choice: ThemeChoice = ThemeChoice.SYSTEM, forceDark: Boolean = false, content: @Composable () -> Unit) {
    val dark = forceDark || isDark(choice)
    val c = if (dark) DarkNearly else LightNearly
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.primary, onPrimary = c.onPrimary, background = c.bg, onBackground = c.text,
            surface = c.surface, onSurface = c.text, surfaceVariant = c.surfaceHigh, onSurfaceVariant = c.textMuted,
            outline = c.outline, error = c.coral, secondary = c.cyan, tertiary = c.violet,
        )
    } else {
        lightColorScheme(
            primary = c.primary, onPrimary = c.onPrimary, background = c.bg, onBackground = c.text,
            surface = c.surface, onSurface = c.text, surfaceVariant = c.surfaceHigh, onSurfaceVariant = c.textMuted,
            outline = c.outline, error = c.coral, secondary = c.cyan, tertiary = c.violet,
        )
    }
    CompositionLocalProvider(LocalNearly provides c) {
        MaterialTheme(colorScheme = scheme, typography = NearlyType, content = content)
    }
}

object Nearly {
    val colors: NearlyColors
        @Composable get() = LocalNearly.current
}
