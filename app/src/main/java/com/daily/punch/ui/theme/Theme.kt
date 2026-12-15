package com.daily.punch.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.daily.punch.R

object DailyColors {
    val Black = Color(0xFF000000)
    val Charcoal = Color(0xFF111113)
    val Hairline = Color(0xFF222226)
    val OffWhite = Color(0xFFF4F4F6)
    val Zinc = Color(0xFF6E6E77)
    val SafetyOrange = Color(0xFFFF4D00)
    val RecordedSurface = Color(0xFF141417)
    val RecordedBorder = Color(0xFF2E2E34)
    val Sage = Color(0xFF4ADE80)
    val SageSurface = Color(0xFF1C3829)
    val MissedRing = Color(0xFF7F1D1D)
    val MissedText = Color(0xFFEF4444)
    val Future = Color(0xFF3F3F46)
    val OnOrange = Color(0xFF0A0A0B)
}

/** Curated OLED-safe task accents. All are bright enough for near-black text on top. */
val AccentSwatches: List<Int> = listOf(
    0xFFFF4D00.toInt(), // safety orange
    0xFF4ADE80.toInt(), // emerald
    0xFF22D3EE.toInt(), // electric cyan
    0xFFFBBF24.toInt(), // amber
    0xFFF87171.toInt(), // crimson
    0xFFA78BFA.toInt(), // violet
    0xFF60A5FA.toInt(), // cobalt
    0xFFF4F4F6.toInt(), // off-white
    0xFFF472B6.toInt(), // rose
    0xFFA3E635.toInt(), // lime
)

val InterFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

val MonoFamily = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_medium, FontWeight.Medium),
    Font(R.font.jetbrains_mono_bold, FontWeight.Bold),
)

private val DailyTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 48.sp,
        letterSpacing = (-1).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = MonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 9.sp,
        letterSpacing = 1.4.sp,
    ),
)

private val DailyColorScheme = darkColorScheme(
    primary = DailyColors.SafetyOrange,
    onPrimary = DailyColors.OnOrange,
    secondary = DailyColors.Sage,
    onSecondary = DailyColors.Black,
    background = DailyColors.Black,
    onBackground = DailyColors.OffWhite,
    surface = DailyColors.Charcoal,
    onSurface = DailyColors.OffWhite,
    surfaceVariant = DailyColors.RecordedSurface,
    onSurfaceVariant = DailyColors.Zinc,
    outline = DailyColors.Hairline,
    error = DailyColors.MissedText,
    onError = DailyColors.Black,
    scrim = DailyColors.Black,
)

@Composable
fun DailyPunchTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DailyColorScheme,
        typography = DailyTypography,
        content = content,
    )
}
