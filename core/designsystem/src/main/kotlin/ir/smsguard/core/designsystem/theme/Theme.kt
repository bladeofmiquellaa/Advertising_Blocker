package ir.smsguard.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ir.smsguard.core.designsystem.R

val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)

private val Navy = Color(0xFF14284B)
private val NavyLight = Color(0xFF9DB4E8)
private val Teal = Color(0xFF00897B)
private val TealLight = Color(0xFF4FD8C4)

private val LightColors = lightColorScheme(
    primary = Navy,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E2FF),
    onPrimaryContainer = Color(0xFF001A43),
    secondary = Teal,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFB2F0E6),
    onSecondaryContainer = Color(0xFF00201C),
    tertiary = Color(0xFF6B5778),
    background = Color(0xFFF6F7FB),
    onBackground = Color(0xFF1A1C20),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1C20),
    surfaceVariant = Color(0xFFE1E2EC),
    onSurfaceVariant = Color(0xFF44474F),
    surfaceContainer = Color(0xFFF0F1F6),
    surfaceContainerHigh = Color(0xFFE9EAF0),
    surfaceContainerLow = Color(0xFFF9FAFD),
    outline = Color(0xFF757780),
    outlineVariant = Color(0xFFC5C6D0),
    error = Color(0xFFBA1A1A),
)

private val DarkColors = darkColorScheme(
    primary = NavyLight,
    onPrimary = Color(0xFF002E69),
    primaryContainer = Color(0xFF26406E),
    onPrimaryContainer = Color(0xFFD9E2FF),
    secondary = TealLight,
    onSecondary = Color(0xFF003731),
    secondaryContainer = Color(0xFF005048),
    onSecondaryContainer = Color(0xFFB2F0E6),
    tertiary = Color(0xFFD7BDE4),
    background = Color(0xFF121418),
    onBackground = Color(0xFFE3E2E6),
    surface = Color(0xFF1A1C21),
    onSurface = Color(0xFFE3E2E6),
    surfaceVariant = Color(0xFF2E3138),
    onSurfaceVariant = Color(0xFFC5C6D0),
    surfaceContainer = Color(0xFF1F2227),
    surfaceContainerHigh = Color(0xFF292C32),
    surfaceContainerLow = Color(0xFF17191D),
    outline = Color(0xFF8F9099),
    outlineVariant = Color(0xFF44474F),
    error = Color(0xFFFFB4AB),
)

/** Semantic status colors (classification badges, charts). */
@Immutable
data class StatusColors(
    val safe: Color,
    val suspicious: Color,
    val promotional: Color,
    val protected: Color,
    val unknown: Color,
    val onStatus: Color,
)

private val LightStatus = StatusColors(
    safe = Color(0xFF2E7D32),
    suspicious = Color(0xFFB26A00),
    promotional = Color(0xFFC62828),
    protected = Color(0xFF00796B),
    unknown = Color(0xFF616161),
    onStatus = Color.White,
)

private val DarkStatus = StatusColors(
    safe = Color(0xFF81C784),
    suspicious = Color(0xFFFFCA28),
    promotional = Color(0xFFEF9A9A),
    protected = Color(0xFF4DB6AC),
    unknown = Color(0xFFBDBDBD),
    onStatus = Color(0xFF111111),
)

val LocalStatusColors = staticCompositionLocalOf { LightStatus }

private fun typography(): Typography {
    val base = Typography()
    fun TextStyle.v() = copy(fontFamily = Vazirmatn)
    return Typography(
        displayLarge = base.displayLarge.v(),
        displayMedium = base.displayMedium.v(),
        displaySmall = base.displaySmall.v(),
        headlineLarge = base.headlineLarge.v(),
        headlineMedium = base.headlineMedium.v(),
        headlineSmall = base.headlineSmall.v().copy(fontWeight = FontWeight.Bold),
        titleLarge = base.titleLarge.v().copy(fontWeight = FontWeight.Bold),
        titleMedium = base.titleMedium.v().copy(fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.v().copy(fontWeight = FontWeight.SemiBold),
        bodyLarge = base.bodyLarge.v(),
        bodyMedium = base.bodyMedium.v(),
        bodySmall = base.bodySmall.v(),
        labelLarge = base.labelLarge.v().copy(fontWeight = FontWeight.Medium),
        labelMedium = base.labelMedium.v(),
        labelSmall = base.labelSmall.v(),
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/**
 * Application theme: Material 3, Vazirmatn, forced right-to-left layout and a user selectable text scale.
 */
@Composable
fun SmsGuardTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    textScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val colors: ColorScheme = if (darkTheme) DarkColors else LightColors
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalStatusColors provides if (darkTheme) DarkStatus else LightStatus,
        LocalDensity provides Density(density.density, density.fontScale * textScale),
    ) {
        MaterialTheme(colorScheme = colors, typography = typography(), shapes = AppShapes, content = content)
    }
}
