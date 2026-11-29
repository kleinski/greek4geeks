package de.kleinski.greek4geeks.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import de.kleinski.greek4geeks.domain.model.DarkModePreference
import de.kleinski.greek4geeks.domain.model.ThemeSource

private val AegeanLightColors = lightColorScheme(
    primary = Color(0xFF165A7D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD1E9F6),
    onPrimaryContainer = Color(0xFF00263A),
    secondary = Color(0xFF4D664A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD0ECD0),
    onSecondaryContainer = Color(0xFF0B220B),
    tertiary = Color(0xFFB55835),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDBD0),
    onTertiaryContainer = Color(0xFF3A1204),
    background = Color(0xFFFAF8F4),
    onBackground = Color(0xFF1B1C1A),
    surface = Color(0xFFFAF8F4),
    onSurface = Color(0xFF1B1C1A),
    surfaceVariant = Color(0xFFEBE6DC),
    onSurfaceVariant = Color(0xFF4C4A44),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F3EC),
    surfaceContainer = Color(0xFFF1EDE5),
    surfaceContainerHigh = Color(0xFFE8E2D7),
    surfaceContainerHighest = Color(0xFFDFD8CB),
    outline = Color(0xFF817B70),
    outlineVariant = Color(0xFFD5CEC2),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF)
)

private val AegeanDarkColors = darkColorScheme(
    primary = Color(0xFF82C8EA),
    onPrimary = Color(0xFF00344C),
    primaryContainer = Color(0xFF0C425E),
    onPrimaryContainer = Color(0xFFD1E9F6),
    secondary = Color(0xFFB3CFAF),
    onSecondary = Color(0xFF1E361D),
    secondaryContainer = Color(0xFF364D34),
    onSecondaryContainer = Color(0xFFD0ECD0),
    tertiary = Color(0xFFF0A082),
    onTertiary = Color(0xFF4E1B06),
    tertiaryContainer = Color(0xFF6B2F17),
    onTertiaryContainer = Color(0xFFFFDBD0),
    background = Color(0xFF0F161C),
    onBackground = Color(0xFFE6E9EC),
    surface = Color(0xFF0F161C),
    onSurface = Color(0xFFE6E9EC),
    surfaceVariant = Color(0xFF1E2933),
    onSurfaceVariant = Color(0xFFB6C0C9),
    surfaceContainerLowest = Color(0xFF0A1014),
    surfaceContainerLow = Color(0xFF141D24),
    surfaceContainer = Color(0xFF18222B),
    surfaceContainerHigh = Color(0xFF222E39),
    surfaceContainerHighest = Color(0xFF2B3946),
    outline = Color(0xFF6F7F8E),
    outlineVariant = Color(0xFF2F3D4A),
    error = Color(0xFFF28B82),
    onError = Color(0xFF5C110C)
)

@Immutable
data class ExtendedColors(
    val correct: Color,
    val correctContainer: Color,
    val onCorrectContainer: Color,
    val unsure: Color,
    val unsureContainer: Color,
    val wrong: Color,
    val wrongContainer: Color,
    val onWrongContainer: Color,
    val endingHighlight: Color,
    val aspectImperfective: Color,
    val aspectPerfective: Color
)

private val LightExtendedColors = ExtendedColors(
    correct = Color(0xFF2E6F40),
    correctContainer = Color(0xFFDCEEE0),
    onCorrectContainer = Color(0xFF10381C),
    unsure = Color(0xFFA66A00),
    unsureContainer = Color(0xFFFFEBC2),
    wrong = Color(0xFFB3261E),
    wrongContainer = Color(0xFFF9DEDC),
    onWrongContainer = Color(0xFF410E0B),
    endingHighlight = Color(0xFFB55835),
    aspectImperfective = Color(0xFF165A7D),
    aspectPerfective = Color(0xFFB55835)
)

private val DarkExtendedColors = ExtendedColors(
    correct = Color(0xFF7ED496),
    correctContainer = Color(0xFF173822),
    onCorrectContainer = Color(0xFFC8F0D2),
    unsure = Color(0xFFF5BE5B),
    unsureContainer = Color(0xFF3E2C0B),
    wrong = Color(0xFFF28B82),
    wrongContainer = Color(0xFF4A1815),
    onWrongContainer = Color(0xFFFADBD8),
    endingHighlight = Color(0xFFF0A082),
    aspectImperfective = Color(0xFF82C8EA),
    aspectPerfective = Color(0xFFF0A082)
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }

val GreekSentenceStyle = TextStyle(
    fontSize = 19.sp,
    lineHeight = 28.sp,
    fontWeight = FontWeight.Medium,
    letterSpacing = 0.1.sp
)

private val Greek4GeeksTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 23.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 27.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun Greek4GeeksTheme(
    themeSource: ThemeSource = ThemeSource.AEGEAN,
    darkModePreference: DarkModePreference = DarkModePreference.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (darkModePreference) {
        DarkModePreference.SYSTEM -> isSystemInDarkTheme()
        DarkModePreference.LIGHT -> false
        DarkModePreference.DARK -> true
    }

    val context = LocalContext.current
    val colorScheme = when {
        themeSource == ThemeSource.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        isDark -> AegeanDarkColors
        else -> AegeanLightColors
    }

    val extended = if (isDark) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalExtendedColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Greek4GeeksTypography,
            content = content
        )
    }
}
