package com.sarim.jiotvplus.mobile.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object StreamColors {
    val Ink = Color(0xFF06080C)
    val NavBar = Color(0xFF0B0E14)
    val SurfaceLow = Color(0xFF0F131B)
    val SurfaceMid = Color(0xFF151B25)
    val SurfaceHigh = Color(0xFF1C2330)
    val Line = Color(0xFF232B38)
    val TextPrimary = Color(0xFFF4F6FA)
    val TextSecondary = Color(0xFFB5BDC9)
    val TextMuted = Color(0xFF838E9E)
    val Lime = Color(0xFFC6F36B)
    val LimeSoft = Color(0xFF253219)
    val LimeBorder = Color(0xFF4F6A34)
    val OnLime = Color(0xFF111808)
    val Teal = Color(0xFF7CE0CE)
    val Amber = Color(0xFFE9BA6A)
    val AmberBg = Color(0xFF241D12)
    val Coral = Color(0xFFF07B7B)
    val CoralBg = Color(0xFF2A1618)
    val LiveRed = Color(0xFFFF5A5F)
}

private val StreamDarkColorScheme = darkColorScheme(
    primary = StreamColors.Lime,
    onPrimary = StreamColors.OnLime,
    primaryContainer = StreamColors.LimeSoft,
    onPrimaryContainer = StreamColors.Lime,
    secondary = StreamColors.Teal,
    onSecondary = Color(0xFF06201C),
    background = StreamColors.Ink,
    onBackground = StreamColors.TextPrimary,
    surface = StreamColors.SurfaceLow,
    onSurface = StreamColors.TextPrimary,
    surfaceVariant = StreamColors.SurfaceHigh,
    onSurfaceVariant = StreamColors.TextMuted,
    outline = StreamColors.Line,
    error = StreamColors.Coral,
    onError = Color(0xFF24090B)
)

private val StreamTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 30.sp,
        lineHeight = 35.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp
    ),
    headlineSmall = TextStyle(
        fontSize = 23.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.25).sp
    ),
    titleLarge = TextStyle(
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal
    ),
    labelMedium = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp
    ),
    labelSmall = TextStyle(
        fontSize = 9.5.sp,
        lineHeight = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.4.sp
    )
)

@Composable
fun StreamMobileTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StreamDarkColorScheme,
        typography = StreamTypography,
        content = content
    )
}
