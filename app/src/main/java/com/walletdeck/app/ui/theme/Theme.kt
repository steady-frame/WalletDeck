package com.walletdeck.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object WalletColors {
    val Background = Color(0xFF0A0C10)
    val Surface = Color(0xFF131720)
    val SurfaceElevated = Color(0xFF1C2230)
    val SurfaceBorder = Color(0xFF2B3345)
    val Primary = Color(0xFF60A5FA)
    val OnPrimary = Color(0xFF071324)
    val OfflineGreen = Color(0xFF10B981)
    val OfflineGreenBg = Color(0xFF062C22)
    val GoldAccent = Color(0xFFF5C563)
    val Danger = Color(0xFFEF4444)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
}

private val WalletDarkColorScheme = darkColorScheme(
    primary = WalletColors.Primary,
    onPrimary = WalletColors.OnPrimary,
    primaryContainer = Color(0xFF1E3A5F),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = WalletColors.OfflineGreen,
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = WalletColors.OfflineGreenBg,
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = WalletColors.GoldAccent,
    background = WalletColors.Background,
    onBackground = WalletColors.TextPrimary,
    surface = WalletColors.Surface,
    onSurface = WalletColors.TextPrimary,
    surfaceVariant = WalletColors.SurfaceElevated,
    onSurfaceVariant = WalletColors.TextSecondary,
    outline = WalletColors.SurfaceBorder,
    error = WalletColors.Danger,
    onError = Color.White
)

private val WalletTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

@Composable
fun WalletDeckTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = WalletDarkColorScheme,
        typography = WalletTypography,
        content = content
    )
}
