package com.janushan.icecream.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ============================================================
// JANUSHAN ICE CREAM — BRAND COLORS
// ============================================================

// Core surfaces
val MidnightNavy = Color(0xFF001B5E)
val Navy = Color(0xFF002B80)
val ElevatedNavy = Color(0xFF0B46B8)

// Brand blue
val RoyalBlue = Color(0xFF00008B)

// Light / milk colors
val White = Color(0xFFFFFFFF)
val Cream = Color(0xFFFFFBF4)
val Milk = Color(0xFFFFFFFF)
val MilkSoft = Color(0xFFEAF1FF)

// Accent colors
val IceBlue = Color(0xFF8BC6FF)
val Gold = Color(0xFFF3BE53)
val GoldSoft = Color(0xFFFFE4A2)

// Status / brand colors
val BrandRed = Color(0xFFE91C35)

// Text colors
val TextSecondary = Color(0xFF667085)
val Ink = Color(0xFF071124)
val JicBackground = Color(0xFFF6F8FC)


// ============================================================
// JANUSHAN ICE CREAM — DARK COLOR SCHEME
// ============================================================

private val JicColorScheme = lightColorScheme(
    primary = RoyalBlue,
    onPrimary = White,
    primaryContainer = MilkSoft,
    onPrimaryContainer = Ink,
    secondary = Gold,
    onSecondary = Ink,
    secondaryContainer = Cream,
    onSecondaryContainer = Ink,
    tertiary = BrandRed,
    onTertiary = White,
    background = JicBackground,
    onBackground = Ink,
    surface = White,
    onSurface = Ink,
    surfaceVariant = MilkSoft,
    onSurfaceVariant = Ink,
    error = BrandRed,
    onError = White
)


// ============================================================
// JANUSHAN ICE CREAM — TYPOGRAPHY
// ============================================================

private val JicTypography = Typography(
    displayLarge = TextStyle(
        fontWeight = FontWeight.Black,
        fontSize = 42.sp,
        lineHeight = 44.sp
    ),

    displayMedium = TextStyle(
        fontWeight = FontWeight.Black,
        fontSize = 34.sp,
        lineHeight = 36.sp
    ),

    headlineLarge = TextStyle(
        fontWeight = FontWeight.Black,
        fontSize = 30.sp,
        lineHeight = 32.sp
    ),

    headlineMedium = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 25.sp,
        lineHeight = 28.sp
    ),

    titleLarge = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 21.sp,
        lineHeight = 25.sp
    ),

    titleMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 20.sp
    ),

    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),

    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),

    labelLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp
    )
)


// ============================================================
// JANUSHAN ICE CREAM — THEME
// ============================================================

@Composable
fun JanushanTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = JicColorScheme,
        typography = JicTypography,

        shapes = Shapes(
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(18.dp),
            large = RoundedCornerShape(28.dp)
        ),

        content = content
    )
}