package fr.ch720n.pulse.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Semantic tokens from Stitch DESIGN.md (CH720N Pulse — Design System)
object PulseColors {
    val Success = Color(0xFF146C2E)
    val OnSuccess = Color(0xFFFFFFFF)
    val SuccessContainer = Color(0xFFC4EED0)
    val OnSuccessContainer = Color(0xFF072711)

    val Warning = Color(0xFF8C5000)
    val WarningContainer = Color(0xFFFFDCC2)
    val OnWarningContainer = Color(0xFF2D1600)
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF004394),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF005AC1),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFF4B5E87),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD8E2FF),
    onSecondaryContainer = Color(0xFF1B3055),
    tertiary = Color(0xFF7C2D00),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDBCD),
    onTertiaryContainer = Color(0xFF360F00),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF9F9FF),
    onBackground = Color(0xFF191B22),
    surface = Color(0xFFF9F9FF),
    onSurface = Color(0xFF191B22),
    surfaceVariant = Color(0xFFDEE2F1),
    onSurfaceVariant = Color(0xFF424753),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F3FC),
    surfaceContainer = Color(0xFFEDEDF6),
    surfaceContainerHigh = Color(0xFFE7E7F1),
    surfaceContainerHighest = Color(0xFFE1E2EB),
    outline = Color(0xFF727784),
    outlineVariant = Color(0xFFC2C6D5),
    inverseSurface = Color(0xFF2E3037),
    inverseOnSurface = Color(0xFFEFF0F9),
    inversePrimary = Color(0xFFADC6FF)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFADC6FF),
    onPrimary = Color(0xFF002E69),
    primaryContainer = Color(0xFF005AC1),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFFB3C6F5),
    onSecondary = Color(0xFF1B3055),
    secondaryContainer = Color(0xFF354970),
    onSecondaryContainer = Color(0xFFD8E2FF),
    tertiary = Color(0xFFFFB596),
    onTertiary = Color(0xFF581E00),
    tertiaryContainer = Color(0xFF7C2E00),
    onTertiaryContainer = Color(0xFFFFDBCD),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF11131A),
    onBackground = Color(0xFFE1E2EB),
    surface = Color(0xFF11131A),
    onSurface = Color(0xFFE1E2EB),
    surfaceVariant = Color(0xFF424753),
    onSurfaceVariant = Color(0xFFC2C6D5),
    surfaceContainerLowest = Color(0xFF0C0E14),
    surfaceContainerLow = Color(0xFF191B22),
    surfaceContainer = Color(0xFF1D2026),
    surfaceContainerHigh = Color(0xFF272A31),
    surfaceContainerHighest = Color(0xFF32353C),
    outline = Color(0xFF8C909E),
    outlineVariant = Color(0xFF424753),
    inverseSurface = Color(0xFFE1E2EB),
    inverseOnSurface = Color(0xFF2E3037),
    inversePrimary = Color(0xFF005AC1)
)

private val PulseTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.25).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.25).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum"
    )
)

@Composable
fun PulseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = PulseTypography,
        content = content
    )
}
