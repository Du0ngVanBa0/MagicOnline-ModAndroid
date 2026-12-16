package com.du0ngvanba0.magiconlinemod.ui.theme

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Persisted Light/Dark preference (same behaviour as the MagicDB web toggle). */
object ThemeStore {
    private const val PREF = "magic_mod_prefs"
    private const val KEY = "theme_mode"

    var mode: ThemeMode by mutableStateOf(ThemeMode.SYSTEM)
        private set

    fun init(context: Context) {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, "SYSTEM")
        mode = runCatching { ThemeMode.valueOf(raw ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM)
    }

    fun set(context: Context, newMode: ThemeMode) {
        mode = newMode
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY, newMode.name).apply()
    }
}

/** Extra semantic tokens that mirror MagicDB web `tokens.css`. */
@Immutable
class ExtraColors(
    val canvas: Color,
    val surfaceHover: Color,
    val textMuted: Color,
    val accentSoft: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val modeNormal: Color,
    val modeHard: Color,
    val modeSss: Color,
    val isDark: Boolean
)

val LocalExtraColors = staticCompositionLocalOf<ExtraColors> { error("ExtraColors not provided") }

object AppColors {
    val extra: ExtraColors
        @Composable get() = LocalExtraColors.current
}

private val DarkScheme = ColorScheme(
    primary = Color(0xFFCD8DE2),
    onPrimary = Color(0xFF16161D),
    primaryContainer = Color(0xFF3A2748),
    onPrimaryContainer = Color(0xFFF1D6FA),
    inversePrimary = Color(0xFF9038BD),
    secondary = Color(0xFFCD8DE2),
    onSecondary = Color(0xFF16161D),
    secondaryContainer = Color(0xFF3A2748),
    onSecondaryContainer = Color(0xFFF1D6FA),
    tertiary = Color(0xFF5BD6A0),
    onTertiary = Color(0xFF06241A),
    tertiaryContainer = Color(0xFF123A2B),
    onTertiaryContainer = Color(0xFFBFF1DB),
    background = Color(0xFF16161D),
    onBackground = Color(0xFFE4EBF1),
    surface = Color(0xFF1C1E26),
    onSurface = Color(0xFFE4EBF1),
    surfaceVariant = Color(0xFF252732),
    onSurfaceVariant = Color(0xFF9AA6B6),
    surfaceTint = Color(0xFFCD8DE2),
    inverseSurface = Color(0xFFE4EBF1),
    inverseOnSurface = Color(0xFF16161D),
    error = Color(0xFFF27C7C),
    onError = Color(0xFF3B0A0A),
    errorContainer = Color(0xFF4A1C1C),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF454759),
    outlineVariant = Color(0xFF31323F),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF2B2D3B),
    surfaceContainer = Color(0xFF1C1E26),
    surfaceContainerHigh = Color(0xFF252732),
    surfaceContainerHighest = Color(0xFF2B2D3B),
    surfaceContainerLow = Color(0xFF191B22),
    surfaceContainerLowest = Color(0xFF16161D),
    surfaceDim = Color(0xFF16161D)
)

private val LightScheme = ColorScheme(
    primary = Color(0xFF9038BD),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF0DDF8),
    onPrimaryContainer = Color(0xFF3B0F52),
    inversePrimary = Color(0xFFCD8DE2),
    secondary = Color(0xFF9038BD),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF0DDF8),
    onSecondaryContainer = Color(0xFF3B0F52),
    tertiary = Color(0xFF1F8A5B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD3F2E3),
    onTertiaryContainer = Color(0xFF06301F),
    background = Color(0xFFF2EEE8),
    onBackground = Color(0xFF202132),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF202132),
    surfaceVariant = Color(0xFFF7F5F2),
    onSurfaceVariant = Color(0xFF5A5D72),
    surfaceTint = Color(0xFF9038BD),
    inverseSurface = Color(0xFF202132),
    inverseOnSurface = Color(0xFFF2EEE8),
    error = Color(0xFFC53030),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFDE2E2),
    onErrorContainer = Color(0xFF5A0F0F),
    outline = Color(0xFFBDB4A8),
    outlineVariant = Color(0xFFD9D2C9),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF7F5F2),
    surfaceContainerHighest = Color(0xFFE9E4DD),
    surfaceContainerLow = Color(0xFFFAF8F5),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFE9E4DD)
)

private val DarkExtra = ExtraColors(
    canvas = Color(0xFF16161D),
    surfaceHover = Color(0xFF2B2D3B),
    textMuted = Color(0xFF6F7B90),
    accentSoft = Color(0x24CD8DE2),
    success = Color(0xFF4ADE80),
    warning = Color(0xFFF59E0B),
    danger = Color(0xFFF27C7C),
    modeNormal = Color(0xFF4CD694),
    modeHard = Color(0xFFF99A4A),
    modeSss = Color(0xFFCD8DE2),
    isDark = true
)

private val LightExtra = ExtraColors(
    canvas = Color(0xFFF2EEE8),
    surfaceHover = Color(0xFFE9E4DD),
    textMuted = Color(0xFF7E8295),
    accentSoft = Color(0x1C9038BD),
    success = Color(0xFF1F8A5B),
    warning = Color(0xFFB7791F),
    danger = Color(0xFFC53030),
    modeNormal = Color(0xFF1F8A5B),
    modeHard = Color(0xFFC25E0C),
    modeSss = Color(0xFF9038BD),
    isDark = false
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun isAppDark(): Boolean = when (ThemeStore.mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun MagicTheme(content: @Composable () -> Unit) {
    val dark = isAppDark()
    val scheme = if (dark) DarkScheme else LightScheme
    val extra = if (dark) DarkExtra else LightExtra
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        window.statusBarColor = scheme.surface.toArgb()
        window.navigationBarColor = scheme.surface.toArgb()
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
    }
    CompositionLocalProvider(LocalExtraColors provides extra) {
        MaterialTheme(colorScheme = scheme, shapes = AppShapes, content = content)
    }
}
