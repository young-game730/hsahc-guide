package com.zc.hsahcguide.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

internal val PageInset = 20.dp
internal val TouchTarget = 48.dp

// 青瓷作主色，暖陶色只强调写作状态，蓝灰色用于资料分类。
private val LightColors = lightColorScheme(
    primary = Color(0xFF09675D), onPrimary = Color.White,
    primaryContainer = Color(0xFFD2EFE6), onPrimaryContainer = Color(0xFF073E37),
    secondary = Color(0xFF8B501F), onSecondary = Color.White,
    secondaryContainer = Color(0xFFF9E6CF), onSecondaryContainer = Color(0xFF643409),
    tertiary = Color(0xFF3A6076), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDBEBF4), onTertiaryContainer = Color(0xFF1D4054),
    background = Color(0xFFF3F7F4), onBackground = Color(0xFF152C28),
    surface = Color(0xFFFEFFFC), onSurface = Color(0xFF152C28),
    surfaceVariant = Color(0xFFE6EFEB), onSurfaceVariant = Color(0xFF465E58),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF6FAF7),
    surfaceContainer = Color(0xFFEDF4F0), surfaceContainerHigh = Color(0xFFE6EFEB),
    surfaceContainerHighest = Color(0xFFDCE8E3), surfaceTint = Color(0xFF09675D),
    surfaceDim = Color(0xFFD5DFDA), surfaceBright = Color(0xFFFEFFFC),
    inverseSurface = Color(0xFF263D38), inverseOnSurface = Color(0xFFF2FBF6),
    inversePrimary = Color(0xFF8EDBC8),
    outline = Color(0xFF5F766F), outlineVariant = Color(0xFFD2E1DA),
    error = Color(0xFFAB302B), onError = Color.White,
    errorContainer = Color(0xFFFFE1DB), onErrorContainer = Color(0xFF701511)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8EDBC8), onPrimary = Color(0xFF003830),
    primaryContainer = Color(0xFF194D44), onPrimaryContainer = Color(0xFFCBF5EA),
    secondary = Color(0xFFF4BD88), onSecondary = Color(0xFF482500),
    secondaryContainer = Color(0xFF55391F), onSecondaryContainer = Color(0xFFFFE1BD),
    tertiary = Color(0xFFA8CEE4), onTertiary = Color(0xFF0A3347),
    tertiaryContainer = Color(0xFF254655), onTertiaryContainer = Color(0xFFD5EEFF),
    background = Color(0xFF0F1B1A), onBackground = Color(0xFFE4F1EC),
    surface = Color(0xFF192826), onSurface = Color(0xFFE4F1EC),
    surfaceVariant = Color(0xFF283B37), onSurfaceVariant = Color(0xFFB9CFC7),
    surfaceContainerLowest = Color(0xFF0B1514), surfaceContainerLow = Color(0xFF152321),
    surfaceContainer = Color(0xFF1E302D), surfaceContainerHigh = Color(0xFF263A36),
    surfaceContainerHighest = Color(0xFF304440), surfaceTint = Color(0xFF8EDBC8),
    surfaceDim = Color(0xFF0F1B1A), surfaceBright = Color(0xFF354945),
    inverseSurface = Color(0xFFE0EFE9), inverseOnSurface = Color(0xFF213530),
    inversePrimary = Color(0xFF09675D),
    outline = Color(0xFF92ABA3), outlineVariant = Color(0xFF384E49),
    error = Color(0xFFFFB4A9), onError = Color(0xFF690B08),
    errorContainer = Color(0xFF792321), onErrorContainer = Color(0xFFFFDAD4)
)

private fun type(size: Int, leading: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontSize = size.sp, lineHeight = leading.sp, fontWeight = weight, letterSpacing = 0.sp)

private val HandbookType = Typography(
    headlineLarge = type(30, 40, FontWeight.Bold),
    headlineMedium = type(26, 36, FontWeight.Bold),
    headlineSmall = type(24, 33, FontWeight.Bold),
    titleLarge = type(21, 30, FontWeight.SemiBold),
    titleMedium = type(17, 25, FontWeight.SemiBold),
    titleSmall = type(15, 22, FontWeight.SemiBold),
    bodyLarge = type(16, 26), bodyMedium = type(15, 23), bodySmall = type(14, 21),
    labelLarge = type(15, 22, FontWeight.Medium),
    labelMedium = type(13, 19, FontWeight.Medium),
    labelSmall = type(12, 18, FontWeight.Medium)
)

private val HandbookShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp), small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun DemoTheme(mode: String, content: @Composable () -> Unit) {
    val dark = when (mode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(activity.window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = HandbookType,
        shapes = HandbookShapes,
        content = content
    )
}
