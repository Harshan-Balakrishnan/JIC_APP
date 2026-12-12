package com.janushan.icecream.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ============================================================
// JANUSHAN ICE CREAM — OFFICIAL BRAND PALETTE
// Navy blue + white remain the primary brand identity.
// Flavour colours are supporting accents only.
// ============================================================

// Primary brand blues
val MidnightNavy = Color(0xFF071B49)
val Navy = Color(0xFF0B2F6B)
val ElevatedNavy = Color(0xFF174A91)
val RoyalBlue = Navy

// Brand surfaces
val White = Color(0xFFFFFFFF)
val Milk = White
val Cream = Color(0xFFFFFCF7)
val MilkSoft = Color(0xFFF0F4FA)
val JicBackground = Color(0xFFF7F9FC)

// Supporting brand accents — never replace navy/white
val IceBlue = Color(0xFFBED0E9)
val Gold = Color(0xFFC99535)
val GoldSoft = Color(0xFFF6E9C9)
val BrandRed = Color(0xFFC44D63)

// Restrained flavour accents for product artwork, labels and category details
val PistachioAccent = Color(0xFF8FA77A)
val BerryAccent = Color(0xFFBE4C66)
val BerrySoft = Color(0xFFF7E8ED)
val MangoAccent = Color(0xFFD79A2D)
val LavenderAccent = Color(0xFFB5A4D0)

// Text colours
val TextSecondary = Color(0xFF657187)
val Ink = Color(0xFF111C31)

// ============================================================
// JANUSHAN — MATERIAL 3 COLOUR SYSTEM
// ============================================================

private val JicColorScheme = lightColorScheme(
    primary = Navy,
    onPrimary = White,
    primaryContainer = Color(0xFFE7EDF7),
    onPrimaryContainer = MidnightNavy,

    secondary = Gold,
    onSecondary = MidnightNavy,
    secondaryContainer = GoldSoft,
    onSecondaryContainer = Ink,

    tertiary = BerryAccent,
    onTertiary = White,
    tertiaryContainer = BerrySoft,
    onTertiaryContainer = Color(0xFF5B2432),

    background = JicBackground,
    onBackground = Ink,
    surface = White,
    onSurface = Ink,
    surfaceVariant = MilkSoft,
    onSurfaceVariant = TextSecondary,

    outline = Color(0xFFD5DEEA),
    outlineVariant = Color(0xFFE7ECF3),

    error = BrandRed,
    onError = White
)

// ============================================================
// JANUSHAN — EDITORIAL + CLEAR INTERFACE TYPOGRAPHY
// Serif display headings add character; sans-serif body text
// keeps ordering, prices and controls easy to scan.
// ============================================================

private val JicTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        letterSpacing = (-0.6).sp
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.4).sp
    ),
    displaySmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 36.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 27.sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 21.sp
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp
    )
)

// ============================================================
// JANUSHAN — SHAPE SYSTEM
// Use varied shapes intentionally; do not wrap every element
// in the same oversized rounded card.
// ============================================================

private val JicShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

// Keep the existing public theme entry point so current callers
// do not need navigation or application-startup changes.
@Composable
fun JanushanTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = JicColorScheme,
        typography = JicTypography,
        shapes = JicShapes,
        content = content
    )
}
