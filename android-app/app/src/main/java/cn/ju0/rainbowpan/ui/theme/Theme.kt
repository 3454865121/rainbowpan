package cn.ju0.rainbowpan.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 应用调色板。
 *
 * 设计取向：干净的 Material 3，单强调色，靠留白分层，不用玻璃/半透明叠层。
 * 只保留两个色相——中性灰阶 + 强调蓝，减少视觉噪音。
 */
data class Palette(
    val dark: Boolean,
    /** 页面底色 */
    val bg: Color,
    /** 卡片/列表行底色 */
    val card: Color,
    /** 分隔线、描边 */
    val line: Color,
    /** 主文字 */
    val ink: Color,
    /** 次要文字 */
    val inkDim: Color,
    /** 辅助文字（时间、大小） */
    val inkDim3: Color,
    /** 强调色 */
    val accent: Color,
    /** 强调色浅底（选中背景） */
    val accentSoft: Color,
    /** 底部导航栏底色 */
    val dock: Color,
    /** 危险色 */
    val danger: Color
)

val LightPalette = Palette(
    dark = false,
    bg = Color(0xFFF6F7F9),
    card = Color(0xFFFFFFFF),
    line = Color(0xFFE8EAEE),
    ink = Color(0xFF1A1C1E),
    inkDim = Color(0xFF5F6368),
    inkDim3 = Color(0xFF9AA0A6),
    accent = Color(0xFF2F6FED),
    accentSoft = Color(0xFFE8F0FE),
    dock = Color(0xFFFFFFFF),
    danger = Color(0xFFD93025)
)

val DarkPalette = Palette(
    dark = true,
    bg = Color(0xFF121316),
    card = Color(0xFF1C1D21),
    line = Color(0xFF2A2C31),
    ink = Color(0xFFE8EAED),
    inkDim = Color(0xFF9AA0A6),
    inkDim3 = Color(0xFF6B7076),
    accent = Color(0xFF6A9BFF),
    accentSoft = Color(0xFF1E2A44),
    dock = Color(0xFF1A1B1F),
    danger = Color(0xFFF28B82)
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

@Composable
fun Palette.current(): Palette = this

/** 主题入口 */
@Composable
fun RainbowTheme(
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val p = if (dark) DarkPalette else LightPalette
    val scheme = if (dark) {
        darkColorScheme(
            primary = p.accent,
            background = p.bg,
            surface = p.card,
            onPrimary = Color.White,
            onBackground = p.ink,
            onSurface = p.ink,
            error = p.danger
        )
    } else {
        lightColorScheme(
            primary = p.accent,
            background = p.bg,
            surface = p.card,
            onPrimary = Color.White,
            onBackground = p.ink,
            onSurface = p.ink,
            error = p.danger
        )
    }
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(
            colorScheme = scheme,
            typography = RainbowTypography,
            content = content
        )
    }
}

private val RainbowTypography = Typography(
    bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Normal),
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Normal)
)
