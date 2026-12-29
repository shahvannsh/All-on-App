package com.allonapp.planner

import android.app.Application
import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

// Palette: one ground, one ink, one accent (emerald). Surfaces separate by tone step, never by shadow or line.
val Ink = Color(0xFF111513)
val Emerald = Color(0xFF0B7A5C)
val EmeraldBright = Color(0xFF3DDBA7)
val GroundLight = Color(0xFFF4F5F2)
val GroundDark = Color(0xFF0E1210)

private val LightColors = lightColorScheme(
    primary = Emerald,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFE8DC),
    onPrimaryContainer = Ink,
    secondary = Emerald,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDE9DD),
    onSecondaryContainer = Ink,
    tertiary = Emerald,
    background = Color(0xFFEBEEE9),
    onBackground = Ink,
    surface = Color(0xFFEBEEE9),
    onSurface = Ink,
    surfaceVariant = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFF2B322D),
    surfaceTint = GroundLight,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEFF1ED),
    surfaceContainer = Color(0xFFE9ECE7),
    surfaceContainerHigh = Color(0xFFE2E6DF),
    surfaceContainerHighest = Color(0xFFDCE0D9),
    outline = Color(0xFF6F786F)
)

// High contrast: pure black/white ink, saturated accent, opaque surfaces, no glass (WCAG AAA text contrast).
private val ContrastLight = lightColorScheme(
    primary = Color(0xFF0030B0), onPrimary = Color.White,
    primaryContainer = Color(0xFFE6E6E6), onPrimaryContainer = Color.Black,
    secondary = Color(0xFF0030B0), onSecondary = Color.White,
    secondaryContainer = Color(0xFFC9D8FF), onSecondaryContainer = Color.Black,
    tertiary = Color(0xFF0030B0),
    background = Color.White, onBackground = Color.Black,
    surface = Color.White, onSurface = Color.Black,
    surfaceVariant = Color(0xFFEDEDED), onSurfaceVariant = Color(0xFF1A1A1A),
    surfaceTint = Color.White,
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF2F2F2), surfaceContainer = Color(0xFFEDEDED),
    surfaceContainerHigh = Color(0xFFE6E6E6), surfaceContainerHighest = Color(0xFFDCDCDC),
    outline = Color.Black, error = Color(0xFFB00020)
)

private val ContrastDark = darkColorScheme(
    primary = Color(0xFFFFD400), onPrimary = Color.Black,
    primaryContainer = Color(0xFF262626), onPrimaryContainer = Color.White,
    secondary = Color(0xFFFFD400), onSecondary = Color.Black,
    secondaryContainer = Color(0xFF5C4E00), onSecondaryContainer = Color.White,
    tertiary = Color(0xFFFFD400),
    background = Color.Black, onBackground = Color.White,
    surface = Color.Black, onSurface = Color.White,
    surfaceVariant = Color(0xFF1C1C1C), onSurfaceVariant = Color(0xFFF0F0F0),
    surfaceTint = Color.Black,
    surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF141414), surfaceContainer = Color(0xFF1C1C1C),
    surfaceContainerHigh = Color(0xFF262626), surfaceContainerHighest = Color(0xFF303030),
    outline = Color.White, error = Color(0xFFFF8A80)
)

private val DarkColors = darkColorScheme(
    primary = EmeraldBright,
    onPrimary = Color(0xFF00382A),
    primaryContainer = Color(0xFF1F3B30),
    onPrimaryContainer = Color(0xFFF0F4F1),
    secondary = EmeraldBright,
    onSecondary = Color(0xFF00382A),
    secondaryContainer = Color(0xFF1F4A3B),
    onSecondaryContainer = Color(0xFFD2F3E6),
    tertiary = EmeraldBright,
    background = GroundDark,
    onBackground = Color(0xFFE6EAE5),
    surface = GroundDark,
    onSurface = Color(0xFFE6EAE5),
    surfaceVariant = Color(0xFF1E2622),
    onSurfaceVariant = Color(0xFFD2DAD4),
    surfaceTint = GroundDark,
    surfaceContainerLowest = Color(0xFF0A0D0B),
    surfaceContainerLow = Color(0xFF141915),
    surfaceContainer = Color(0xFF1A201C),
    surfaceContainerHigh = Color(0xFF212823),
    surfaceContainerHighest = Color(0xFF29312C),
    outline = Color(0xFF86908A)
)

val Poppins = FontFamily(
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
    Font(R.font.poppins_bold, FontWeight.Bold)
)

private fun ts(size: Int, line: Int, w: FontWeight, ls: Double = 0.0) =
    TextStyle(fontFamily = Poppins, fontWeight = w, fontSize = size.sp, lineHeight = line.sp, letterSpacing = ls.sp)

/** Body text uses the system font so Hindi/Marathi (Devanagari) look consistent; headings keep Poppins. */
private fun tb(size: Int, line: Int, w: FontWeight, ls: Double = 0.0) =
    TextStyle(fontFamily = FontFamily.Default, fontWeight = w, fontSize = size.sp, lineHeight = line.sp, letterSpacing = ls.sp)

val AppTypography = Typography(
    displayLarge = ts(48, 56, FontWeight.Bold),
    displayMedium = ts(38, 46, FontWeight.Bold),
    displaySmall = ts(30, 38, FontWeight.SemiBold),
    headlineLarge = ts(28, 36, FontWeight.SemiBold),
    headlineMedium = ts(24, 32, FontWeight.SemiBold),
    headlineSmall = ts(22, 30, FontWeight.SemiBold),
    titleLarge = ts(24, 32, FontWeight.SemiBold),
    titleMedium = ts(18, 26, FontWeight.SemiBold, 0.0),
    titleSmall = ts(16, 22, FontWeight.Medium, 0.0),
    bodyLarge = tb(18, 27, FontWeight.Medium, 0.0),
    bodyMedium = tb(16, 24, FontWeight.Medium, 0.0),
    bodySmall = tb(14, 20, FontWeight.Medium, 0.0),
    labelLarge = tb(16, 22, FontWeight.Medium, 0.0),
    labelMedium = tb(14, 18, FontWeight.Medium, 0.1),
    labelSmall = tb(12, 16, FontWeight.Medium, 0.1)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Composable
fun isDarkTheme(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

class ThemeViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE)
    private val _mode = MutableStateFlow(
        ThemeMode.entries.getOrElse(prefs.getInt("theme_mode", 0)) { ThemeMode.SYSTEM }
    )
    val mode: StateFlow<ThemeMode> = _mode

    fun setMode(m: ThemeMode) {
        _mode.value = m
        viewModelScope.launch { prefs.edit().putInt("theme_mode", m.ordinal).apply() }
    }
}

/** Colour palettes. "dynamic" follows the wallpaper on Android 12+. */
/** Optional frosted-glass look. Off by default because plain solid cards are easier to read. */
object GlassStore {
    private val state = MutableStateFlow(false)
    private var loaded = false

    fun flow(context: Context): StateFlow<Boolean> {
        if (!loaded) {
            loaded = true
            state.value = context.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE).getBoolean("pf_glass", false)
        }
        return state
    }

    fun set(context: Context, on: Boolean) {
        context.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE).edit().putBoolean("pf_glass", on).apply()
        state.value = on
    }
}

object PaletteStore {
    val ids = listOf("aurora", "ocean", "sunset", "amoled", "dynamic", "contrast")
    private val state = MutableStateFlow("aurora")
    private var loaded = false

    fun flow(context: Context): StateFlow<String> {
        if (!loaded) {
            loaded = true
            state.value = context.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE).getString("pf_palette", "aurora") ?: "aurora"
        }
        return state
    }

    fun set(context: Context, id: String) {
        context.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE).edit().putString("pf_palette", id).apply()
        state.value = id
    }
}

private val OceanLight = lightColorScheme(
    primary = Color(0xFF0077B6), onPrimary = Color.White, primaryContainer = Color(0xFFBFE4F7), onPrimaryContainer = Color(0xFF03233A),
    secondary = Color(0xFF00897B), onSecondary = Color.White, secondaryContainer = Color(0xFFC8F0EA), tertiary = Color(0xFFEF6C00),
    background = Color(0xFFF4FAFD), onBackground = Color(0xFF0A1F2C), surface = Color(0xFFF4FAFD), onSurface = Color(0xFF0A1F2C),
    surfaceVariant = Color(0xFFE1F0F7), onSurfaceVariant = Color(0xFF173547), outline = Color(0xFF5C7889)
)
private val OceanDark = darkColorScheme(
    primary = Color(0xFF4CC9F0), onPrimary = Color(0xFF03233A), primaryContainer = Color(0xFF0B4F6C), onPrimaryContainer = Color(0xFFBFE4F7),
    secondary = Color(0xFF5DD6C4), onSecondary = Color(0xFF00201B), secondaryContainer = Color(0xFF00544A), tertiary = Color(0xFFFFB74D),
    background = Color(0xFF0A1822), onBackground = Color(0xFFE2F3FA), surface = Color(0xFF0A1822), onSurface = Color(0xFFE2F3FA),
    surfaceVariant = Color(0xFF12303F), onSurfaceVariant = Color(0xFFBBD7E5), outline = Color(0xFF86A5B6)
)
private val SunsetLight = lightColorScheme(
    primary = Color(0xFFD9480F), onPrimary = Color.White, primaryContainer = Color(0xFFFFD8C7), onPrimaryContainer = Color(0xFF3A1004),
    secondary = Color(0xFFB5179E), onSecondary = Color.White, secondaryContainer = Color(0xFFF8D4F0), tertiary = Color(0xFF8A6D00),
    background = Color(0xFFFFF8F5), onBackground = Color(0xFF2B1510), surface = Color(0xFFFFF8F5), onSurface = Color(0xFF2B1510),
    surfaceVariant = Color(0xFFFBE9E2), onSurfaceVariant = Color(0xFF4A2C22), outline = Color(0xFF8A6A5F)
)
private val SunsetDark = darkColorScheme(
    primary = Color(0xFFFF8A65), onPrimary = Color(0xFF3A1004), primaryContainer = Color(0xFF7A2E10), onPrimaryContainer = Color(0xFFFFD8C7),
    secondary = Color(0xFFF48FB1), onSecondary = Color(0xFF3B0A24), secondaryContainer = Color(0xFF6B1F4E), tertiary = Color(0xFFFFD54F),
    background = Color(0xFF1C1210), onBackground = Color(0xFFFBE9E2), surface = Color(0xFF1C1210), onSurface = Color(0xFFFBE9E2),
    surfaceVariant = Color(0xFF33201A), onSurfaceVariant = Color(0xFFE2C4B8), outline = Color(0xFFA98A7E)
)
private val AmoledDark = darkColorScheme(
    primary = EmeraldBright, onPrimary = Color(0xFF00382A), primaryContainer = Color(0xFF16201B), onPrimaryContainer = Color(0xFFE6EAE5),
    secondary = EmeraldBright, onSecondary = Color(0xFF00382A), secondaryContainer = Color(0xFF1F4A3B), tertiary = EmeraldBright,
    background = Color.Black, onBackground = Color(0xFFE6EAE5), surface = Color.Black, onSurface = Color(0xFFE6EAE5),
    surfaceVariant = Color(0xFF141A16), onSurfaceVariant = Color(0xFFAAB3AD), outline = Color(0xFF86908A)
)

@Composable
fun AutopilotTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = isDarkTheme(mode)
    val context = androidx.compose.ui.platform.LocalContext.current
    val palette by PaletteStore.flow(context).collectAsState()
    val scheme = when {
        palette == "dynamic" && android.os.Build.VERSION.SDK_INT >= 31 ->
            if (dark) androidx.compose.material3.dynamicDarkColorScheme(context) else androidx.compose.material3.dynamicLightColorScheme(context)
        palette == "contrast" -> if (dark) ContrastDark else ContrastLight
        palette == "ocean" -> if (dark) OceanDark else OceanLight
        palette == "sunset" -> if (dark) SunsetDark else SunsetLight
        palette == "amoled" -> if (dark) AmoledDark else LightColors
        else -> if (dark) DarkColors else LightColors
    }
    val glass = if (dark) Color(0xFF0A0F0C).copy(alpha = 0.58f) else Color.White.copy(alpha = 0.66f)
    val glassStrong = if (dark) Color(0xFF0A0F0C).copy(alpha = 0.68f) else Color.White.copy(alpha = 0.55f)
    val contrast = palette == "contrast"
    val glassOn by GlassStore.flow(context).collectAsState()
    val useGlass = glassOn && !contrast
    val wall by WallpaperStore.flow(context).collectAsState()
    val glassScheme = if (!useGlass) scheme else scheme.copy(
        surfaceVariant = glass,
        surfaceContainerLow = glass,
        surfaceContainer = glass,
        primaryContainer = glassStrong
    )
    MaterialTheme(
        colorScheme = glassScheme,
        typography = AppTypography,
        shapes = AppShapes
    ) {
        val d = androidx.compose.ui.platform.LocalDensity.current
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, d.fontScale.coerceAtMost(1.5f)),
            // Plain text outside cards must follow the theme: without this it falls back to black, even in dark mode.
            androidx.compose.material3.LocalContentColor provides glassScheme.onBackground
        ) {
            Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                if (wall.has && !contrast) WallpaperBackground(wall, scheme.background)
                else if (!useGlass) Box(androidx.compose.ui.Modifier.fillMaxSize().background(scheme.background))
                else GlassBackdrop(dark, scheme.background, scheme.primary, scheme.secondary)
                content()
            }
        }
    }
}

/** Soft colour blobs behind everything so the translucent surfaces have something to frost. */
@Composable
fun GlassBackdrop(dark: Boolean, ground: Color, a: Color, b: Color) {
    val k = if (dark) 0.26f else 0.26f
    androidx.compose.foundation.Canvas(androidx.compose.ui.Modifier.fillMaxSize()) {
        drawRect(ground)
        val w = size.width
        val h = size.height
        val r1 = w * 0.9f
        val r2 = w * 0.8f
        val r3 = w * 0.7f
        drawCircle(
            brush = androidx.compose.ui.graphics.Brush.radialGradient(listOf(a.copy(alpha = k), Color.Transparent), center = androidx.compose.ui.geometry.Offset(w * 0.1f, h * 0.12f), radius = r1),
            radius = r1, center = androidx.compose.ui.geometry.Offset(w * 0.1f, h * 0.12f)
        )
        drawCircle(
            brush = androidx.compose.ui.graphics.Brush.radialGradient(listOf(b.copy(alpha = k * 0.8f), Color.Transparent), center = androidx.compose.ui.geometry.Offset(w * 0.95f, h * 0.5f), radius = r2),
            radius = r2, center = androidx.compose.ui.geometry.Offset(w * 0.95f, h * 0.5f)
        )
        drawCircle(
            brush = androidx.compose.ui.graphics.Brush.radialGradient(listOf(a.copy(alpha = k * 0.7f), Color.Transparent), center = androidx.compose.ui.geometry.Offset(w * 0.3f, h * 0.95f), radius = r3),
            radius = r3, center = androidx.compose.ui.geometry.Offset(w * 0.3f, h * 0.95f)
        )
    }
}

/** Bright-to-faint edge that gives glass panels their rim light. */
@Composable
fun glassEdge(): androidx.compose.ui.graphics.Brush {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val hi = if (dark) 0.28f else 0.85f
    val lo = if (dark) 0.04f else 0.15f
    return androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color.White.copy(alpha = hi), Color.White.copy(alpha = lo)))
}
