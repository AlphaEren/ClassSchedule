package com.lorat.classschedule.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 统一的视觉语言：冷白/深蓝灰底色、白色圆角卡片、蓝色主色。
 * 课表网格仍然用 surface（白/深色），二级页面统一用 background（浅灰蓝）来衬托卡片。
 */
private val Accent = Color(0xFF3D6BE5)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF9DB8FF),
    onPrimary = Color(0xFF10214D),
    primaryContainer = Color(0xFF23407F),
    onPrimaryContainer = Color(0xFFDCE6FF),
    secondary = Color(0xFF9DB8FF),
    onSecondary = Color(0xFF10214D),
    secondaryContainer = Color(0xFF263A66),
    onSecondaryContainer = Color(0xFFDCE6FF),
    tertiary = Color(0xFF8AD3D8),
    onTertiary = Color(0xFF08363A),
    background = Color(0xFF0E1116),
    onBackground = Color(0xFFE8ECF5),
    surface = Color(0xFF12161C),
    onSurface = Color(0xFFE8ECF5),
    surfaceVariant = Color(0xFF1D2430),
    onSurfaceVariant = Color(0xFF9AA6BC),
    surfaceContainerLowest = Color(0xFF0A0D12),
    surfaceContainerLow = Color(0xFF161B23),
    surfaceContainer = Color(0xFF1A202A),
    surfaceContainerHigh = Color(0xFF202836),
    surfaceContainerHighest = Color(0xFF252F3F),
    surfaceDim = Color(0xFF0A0D12),
    surfaceBright = Color(0xFF2F3A4D),
    outline = Color(0xFF5B6B85),
    outlineVariant = Color(0xFF2A3343),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF6E160F),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val LightColorScheme = lightColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FF),
    onPrimaryContainer = Color(0xFF16358F),
    secondary = Color(0xFF5B6C99),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4EBFA),
    onSecondaryContainer = Color(0xFF1C2B52),
    tertiary = Color(0xFF2F8A92),
    onTertiary = Color.White,
    background = Color(0xFFF2F5FB),
    onBackground = Color(0xFF1B1F27),
    surface = Color.White,
    onSurface = Color(0xFF1B1F27),
    surfaceVariant = Color(0xFFE9EEF7),
    onSurfaceVariant = Color(0xFF5F6B7E),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFE),
    surfaceContainer = Color(0xFFF1F5FB),
    surfaceContainerHigh = Color(0xFFEAF0F9),
    surfaceContainerHighest = Color(0xFFE3EBF7),
    surfaceDim = Color(0xFFDEE6F3),
    surfaceBright = Color.White,
    outline = Color(0xFFAAB4C5),
    outlineVariant = Color(0xFFDCE3EF),
    error = Color(0xFFD6463C),
    onError = Color.White,
    errorContainer = Color(0xFFFFE1DE),
    onErrorContainer = Color(0xFF6E160F),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ClassScheduleTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  MaterialTheme(colorScheme = colorScheme, typography = Typography, shapes = AppShapes, content = content)
}
