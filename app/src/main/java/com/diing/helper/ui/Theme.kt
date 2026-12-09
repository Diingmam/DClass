package com.diing.helper.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class Palette(
    val dark: Boolean,
    val primary: Color,
    val primarySoft: Color,
    val warn: Color,
    val warnSoft: Color,
    val bg: Color,
    val card: Color,
    val textMain: Color,
    val textSub: Color,
    val divider: Color
)

private val LightPalette = Palette(
    dark = false,
    primary = Color(0xFF0A84FF),
    primarySoft = Color(0xFFE5F1FF),
    warn = Color(0xFFFF3B30),
    warnSoft = Color(0xFFFFEBEA),
    bg = Color(0xFFF2F2F7),
    card = Color(0xFFFFFFFF),
    textMain = Color(0xFF1C1C1E),
    textSub = Color(0xFF6C6C70),
    divider = Color(0xFFE5E5EA)
)

private val DarkPalette = Palette(
    dark = true,
    primary = Color(0xFF0A84FF),
    primarySoft = Color(0xFF102A43),
    warn = Color(0xFFFF453A),
    warnSoft = Color(0xFF3A1C1C),
    bg = Color(0xFF000000),
    card = Color(0xFF1C1C1E),
    textMain = Color(0xFFF2F2F7),
    textSub = Color(0xFF8E8E93),
    divider = Color(0xFF38383A)
)

private var palette by mutableStateOf(LightPalette)

val Primary: Color get() = palette.primary
val PrimarySoft: Color get() = palette.primarySoft
val Warn: Color get() = palette.warn
val WarnSoft: Color get() = palette.warnSoft
val Bg: Color get() = palette.bg
val CardWhite: Color get() = palette.card
val TextMain: Color get() = palette.textMain
val TextSub: Color get() = palette.textSub
val Divider: Color get() = palette.divider

/** Apple 系统色扩展，玻璃与数据可视化统一使用。 */
val AccentTeal: Color get() = if (IsDark) Color(0xFF40C8E0) else Color(0xFF30B0C7)
val AccentPurple: Color get() = if (IsDark) Color(0xFFCF8AF7) else Color(0xFFAF52DE)
val AccentPink: Color get() = if (IsDark) Color(0xFFFF6482) else Color(0xFFFF2D55)
val AccentOrange: Color get() = if (IsDark) Color(0xFFFFB340) else Color(0xFFFF9500)
val Success: Color get() = if (IsDark) Color(0xFF4CD964) else Color(0xFF34C759)

/** 玻璃面板的填充、描边和边缘高光。 */
val GlassFill: Color get() = if (IsDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.54f)
val GlassFillStrong: Color get() = if (IsDark) Color.White.copy(alpha = 0.13f) else Color.White.copy(alpha = 0.72f)
/** 悬浮在内容之上的玻璃层：比普通卡片更透，保证底层内容可见。 */
val GlassOverlay: Color get() = if (IsDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.30f)
val GlassStroke: Color get() = if (IsDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.76f)
val GlassShadow: Color get() = Color.Black.copy(alpha = if (IsDark) 0.45f else 0.12f)
val SurfaceSunken: Color get() = if (IsDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.035f)

/** 当前是否深色，课程块透明度等需要按主题微调 */
val IsDark: Boolean get() = palette.dark

/** 由 App 根根据「浅色/深色/跟随系统」调用 */
fun applyAppPalette(dark: Boolean) {
    val target = if (dark) DarkPalette else LightPalette
    if (palette !== target) palette = target
}

/** 课程可选的 10 种颜色，采用 Apple 系统色系。 */
val CourseColors = listOf(
    "0A84FF", "30B0C7", "34C759", "FF9F0A", "FF375F",
    "BF5AF2", "5E5CE6", "64D2FF", "AC8E68", "8E8E93"
)

private fun colorScheme() = if (palette.dark) {
    darkColorScheme(
        primary = Primary,
        onPrimary = Color.White,
        primaryContainer = PrimarySoft,
        onPrimaryContainer = Primary,
        secondary = AccentTeal,
        onSecondary = Color(0xFF001F24),
        background = Bg,
        onBackground = TextMain,
        surface = CardWhite,
        onSurface = TextMain,
        surfaceVariant = Color(0xFF1C1C1E),
        onSurfaceVariant = TextSub,
        surfaceContainerLowest = Color(0xFF000000),
        surfaceContainerLow = Color(0xFF111113),
        surfaceContainer = Color(0xFF161618),
        surfaceContainerHigh = Color(0xFF1C1C1E),
        surfaceContainerHighest = Color(0xFF2C2C2E),
        outline = Divider,
        outlineVariant = Color.White.copy(alpha = 0.10f),
        error = Warn,
        onError = Color.White,
        scrim = Color.Black
    )
} else {
    lightColorScheme(
        primary = Primary,
        onPrimary = Color.White,
        primaryContainer = PrimarySoft,
        onPrimaryContainer = Primary,
        secondary = AccentTeal,
        onSecondary = Color.White,
        background = Bg,
        onBackground = TextMain,
        surface = CardWhite,
        onSurface = TextMain,
        surfaceVariant = Color(0xFFF2F2F7),
        onSurfaceVariant = TextSub,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFFAFAFC),
        surfaceContainer = Color(0xFFF7F7FA),
        surfaceContainerHigh = Color(0xFFFFFFFF),
        surfaceContainerHighest = Color(0xFFF2F2F7),
        outline = Divider,
        outlineVariant = Color.Black.copy(alpha = 0.08f),
        error = Warn,
        onError = Color.White,
        scrim = Color.Black
    )
}

private fun typography() = Typography(
    displayLarge = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5f).sp, color = TextMain),
    headlineLarge = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4f).sp, color = TextMain),
    headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3f).sp, color = TextMain),
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2f).sp, color = TextMain),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1f).sp, color = TextMain),
    titleSmall = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextMain),
    bodyLarge = TextStyle(fontSize = 16.sp, color = TextMain),
    bodyMedium = TextStyle(fontSize = 14.sp, color = TextMain),
    bodySmall = TextStyle(fontSize = 12.sp, color = TextSub),
    labelLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium)
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun CourseHelperTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = colorScheme(),
        typography = typography(),
        shapes = shapes,
        content = content
    )
}
