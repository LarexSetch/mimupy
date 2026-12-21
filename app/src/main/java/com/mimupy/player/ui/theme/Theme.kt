package com.mimupy.player.ui.theme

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

private val LightColors = lightColorScheme(
    primary = Color(0xFF1E5B48),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD5EEE2),
    onPrimaryContainer = Color(0xFF0A3326),
    secondary = Color(0xFFB4532A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFE1D2),
    onSecondaryContainer = Color(0xFF431B09),
    tertiary = Color(0xFF5E5D3D),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE5E3BC),
    onTertiaryContainer = Color(0xFF1B1B04),
    background = Color(0xFFF7F4EE),
    onBackground = Color(0xFF1B1C19),
    surface = Color(0xFFFDFBF7),
    onSurface = Color(0xFF1B1C19),
    surfaceVariant = Color(0xFFE9E5DC),
    onSurfaceVariant = Color(0xFF5C5B55),
    surfaceTint = Color(0xFF1E5B48),
    inverseSurface = Color(0xFF30312D),
    inverseOnSurface = Color(0xFFF3F1EB),
    inversePrimary = Color(0xFF8FD6B6),
    outline = Color(0xFF8A877F),
    outlineVariant = Color(0xFFD8D3C8),
    surfaceBright = Color(0xFFFDFBF7),
    surfaceDim = Color(0xFFDCD9D2),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF9F6F1),
    surfaceContainer = Color(0xFFF2EFE8),
    surfaceContainerHigh = Color(0xFFECE8E1),
    surfaceContainerHighest = Color(0xFFE6E2DB),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8FD6B6),
    onPrimary = Color(0xFF003828),
    primaryContainer = Color(0xFF174D3C),
    onPrimaryContainer = Color(0xFFC5F1DC),
    secondary = Color(0xFFF3B28F),
    onSecondary = Color(0xFF52230D),
    secondaryContainer = Color(0xFF63321C),
    onSecondaryContainer = Color(0xFFFFDBCA),
    tertiary = Color(0xFFC9C7A2),
    onTertiary = Color(0xFF323219),
    tertiaryContainer = Color(0xFF49482C),
    onTertiaryContainer = Color(0xFFE5E3BC),
    background = Color(0xFF0F1210),
    onBackground = Color(0xFFE5E3DD),
    surface = Color(0xFF131714),
    onSurface = Color(0xFFE5E3DD),
    surfaceVariant = Color(0xFF272B27),
    onSurfaceVariant = Color(0xFFBFC5BD),
    surfaceTint = Color(0xFF8FD6B6),
    inverseSurface = Color(0xFFE5E3DD),
    inverseOnSurface = Color(0xFF30312D),
    inversePrimary = Color(0xFF1E5B48),
    outline = Color(0xFF899089),
    outlineVariant = Color(0xFF3E443F),
    surfaceBright = Color(0xFF343A35),
    surfaceDim = Color(0xFF0F1210),
    surfaceContainerLowest = Color(0xFF0A0D0B),
    surfaceContainerLow = Color(0xFF171B18),
    surfaceContainer = Color(0xFF1C211D),
    surfaceContainerHigh = Color(0xFF262B27),
    surfaceContainerHighest = Color(0xFF313632),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val MimupyTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.7).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 27.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 23.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 21.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 23.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 19.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.3.sp,
    ),
)

@Composable
fun MimupyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = MimupyTypography,
        content = content,
    )
}
