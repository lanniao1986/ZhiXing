package com.zhixing.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ============ 品牌兼容色（旧引用保留，数值更新为清新粉彩） ============
val Primary = Color(0xFF35B8A4)
val PrimaryLight = Color(0xFF7FDCCB)
val PrimaryDark = Color(0xFF14544B)
val Accent = Color(0xFFFFC24B)
val Study = Color(0xFF3FC49A)
val Entertainment = Color(0xFFFF9A62)

/**
 * 知行「清新可爱」色板：薄荷奶绿为主色，蜜桃/薰衣草/奶黄/樱粉作点缀。
 * 所有界面统一从这里取色，保证明暗两套主题观感一致。
 */
@Immutable
data class ZXColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceSoft: Color,
    val primary: Color,
    val primarySoft: Color,
    val onPrimary: Color,
    val peach: Color,
    val peachSoft: Color,
    val lavender: Color,
    val lavenderSoft: Color,
    val yellow: Color,
    val yellowSoft: Color,
    val pink: Color,
    val pinkSoft: Color,
    val sky: Color,
    val skySoft: Color,
    val mint: Color,
    val mintSoft: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textFaint: Color,
    val outline: Color,
    val danger: Color,
    val dangerSoft: Color,
    val nightTop: Color,
    val nightBottom: Color
)

private val LightZXColors = ZXColors(
    isDark = false,
    background = Color(0xFFF3FAF8),
    surface = Color(0xFFFFFFFF),
    surfaceSoft = Color(0xFFF0F7F5),
    primary = Color(0xFF35B8A4),
    primarySoft = Color(0xFFD8F4EE),
    onPrimary = Color(0xFFFFFFFF),
    peach = Color(0xFFFF9A62),
    peachSoft = Color(0xFFFFEADB),
    lavender = Color(0xFF9B85F0),
    lavenderSoft = Color(0xFFEDE7FF),
    yellow = Color(0xFFE39A26),
    yellowSoft = Color(0xFFFFF3D1),
    pink = Color(0xFFFF85A1),
    pinkSoft = Color(0xFFFFE6EC),
    sky = Color(0xFF4FA9EF),
    skySoft = Color(0xFFE1F1FD),
    mint = Color(0xFF3FC49A),
    mintSoft = Color(0xFFDDF6EC),
    textPrimary = Color(0xFF20343A),
    textSecondary = Color(0xFF647E86),
    textFaint = Color(0xFF9BB0B6),
    outline = Color(0xFFE2EFEC),
    danger = Color(0xFFF26B6B),
    dangerSoft = Color(0xFFFFE7E7),
    nightTop = Color(0xFF1E2450),
    nightBottom = Color(0xFF0B0E22)
)

private val DarkZXColors = ZXColors(
    isDark = true,
    background = Color(0xFF0E181B),
    surface = Color(0xFF16262A),
    surfaceSoft = Color(0xFF1E3237),
    primary = Color(0xFF5AD6C2),
    primarySoft = Color(0xFF1D3C39),
    onPrimary = Color(0xFF07332D),
    peach = Color(0xFFFFAE85),
    peachSoft = Color(0xFF3C2A20),
    lavender = Color(0xFFB6A4FF),
    lavenderSoft = Color(0xFF2B2648),
    yellow = Color(0xFFFFD36B),
    yellowSoft = Color(0xFF3A311A),
    pink = Color(0xFFFF9DB4),
    pinkSoft = Color(0xFF3D222A),
    sky = Color(0xFF86C9F7),
    skySoft = Color(0xFF1C3344),
    mint = Color(0xFF6BD9B3),
    mintSoft = Color(0xFF1B3B32),
    textPrimary = Color(0xFFE6F2F0),
    textSecondary = Color(0xFF9AB4B9),
    textFaint = Color(0xFF6E8A90),
    outline = Color(0xFF264046),
    danger = Color(0xFFFF8585),
    dangerSoft = Color(0xFF40222A),
    nightTop = Color(0xFF1E2450),
    nightBottom = Color(0xFF0B0E22)
)

private val LocalZXColors = staticCompositionLocalOf { LightZXColors }

/** 取当前主题色板：ZXTheme.colors.primary 等。 */
object ZXTheme {
    val colors: ZXColors
        @Composable
        @ReadOnlyComposable
        get() = LocalZXColors.current
}

private fun zxColorScheme(c: ZXColors) = if (c.isDark) {
    darkColorScheme(
        primary = c.primary, onPrimary = c.onPrimary,
        primaryContainer = c.primarySoft, onPrimaryContainer = Color(0xFFC9F4EC),
        secondary = c.peach, onSecondary = Color(0xFF3A1F10),
        secondaryContainer = c.peachSoft, onSecondaryContainer = c.peach,
        tertiary = c.lavender, onTertiary = Color(0xFF1E1640),
        tertiaryContainer = c.lavenderSoft, onTertiaryContainer = c.lavender,
        background = c.background, onBackground = c.textPrimary,
        surface = c.surface, onSurface = c.textPrimary,
        surfaceVariant = c.surfaceSoft, onSurfaceVariant = c.textSecondary,
        outline = c.outline, outlineVariant = c.outline,
        error = c.danger, onError = Color.White,
        errorContainer = c.dangerSoft, onErrorContainer = c.danger,
        surfaceTint = Color.Transparent
    )
} else {
    lightColorScheme(
        primary = c.primary, onPrimary = c.onPrimary,
        primaryContainer = c.primarySoft, onPrimaryContainer = Color(0xFF0E4B43),
        secondary = c.peach, onSecondary = Color.White,
        secondaryContainer = c.peachSoft, onSecondaryContainer = Color(0xFF7A3E1C),
        tertiary = c.lavender, onTertiary = Color.White,
        tertiaryContainer = c.lavenderSoft, onTertiaryContainer = Color(0xFF3F3180),
        background = c.background, onBackground = c.textPrimary,
        surface = c.surface, onSurface = c.textPrimary,
        surfaceVariant = c.surfaceSoft, onSurfaceVariant = c.textSecondary,
        outline = c.outline, outlineVariant = c.outline,
        error = c.danger, onError = Color.White,
        errorContainer = c.dangerSoft, onErrorContainer = Color(0xFF7A1F1F),
        surfaceTint = Color.Transparent
    )
}

private val ZXTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 26.sp, lineHeight = 34.sp,
        fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp
    ),
    headlineSmall = TextStyle(
        fontSize = 22.sp, lineHeight = 30.sp,
        fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 10.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium)
)

private val ZXShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ZhiXingTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkZXColors else LightZXColors
    CompositionLocalProvider(LocalZXColors provides colors) {
        MaterialTheme(
            colorScheme = zxColorScheme(colors),
            typography = ZXTypography,
            shapes = ZXShapes,
            content = content
        )
    }
}
