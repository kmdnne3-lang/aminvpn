package com.aras.client.ui.compose

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import com.aras.client.R
import androidx.compose.material3.Typography
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.aras.client.AppConfig
import com.aras.client.handler.MmkvManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private val LightColor = lightColorScheme(
    primary = Color(0xFF6D28D9), // Aurora Violet
    onPrimary = Color(0xFFFFFFFF), // White
    primaryContainer = Color(0xFFE6DCFA), // Pale Violet
    onPrimaryContainer = Color(0xFF1E0B44), // Deep Ink Violet
    secondary = Color(0xFF8B5CF6), // Lilac
    onSecondary = Color(0xFFFFFFFF), // White
    secondaryContainer = Color(0xFFEAE2FB), // Pale Lilac
    onSecondaryContainer = Color(0xFF21104A), // Deep Lilac Ink
    tertiary = Color(0xFFB23FA7), // Aurora Magenta
    onTertiary = Color(0xFFFFFFFF), // White
    tertiaryContainer = Color(0xFFFAD7F4), // Pale Magenta
    onTertiaryContainer = Color(0xFF3A0F36), // Deep Magenta Ink
    error = Color(0xFFBA1A1A), // Red
    errorContainer = Color(0xFFFFDAD6), // Light Red
    onError = Color(0xFFFFFFFF), // White
    onErrorContainer = Color(0xFF410002), // Dark Red
    background = Color(0xFFF8F6FC), // Porcelain Lavender
    onBackground = Color(0xFF1C1A24), // Ink
    surface = Color(0xFFFDFCFF), // White
    onSurface = Color(0xFF1C1A24), // Ink
    surfaceVariant = Color(0xFFE9E5F4), // Lavender Gray
    onSurfaceVariant = Color(0xFF4A4458), // Violet Gray
    outline = Color(0xFF7B7390), // Muted Violet Gray
    outlineVariant = Color(0xFFDCD7EA), // Pale Lavender
    inverseSurface = Color(0xFF1C1A24), // Ink
    inverseOnSurface = Color(0xFFF8F6FC), // Porcelain
    inversePrimary = Color(0xFFB69DFF), // Light Violet
    scrim = Color(0xFF000000), // Black
    surfaceTint = Color(0xFF6D28D9), // Aurora Violet
    surfaceContainerLowest = Color(0xFFFFFFFF), // White
    surfaceContainerLow = Color(0xFFF6F3FC), // Pale Lavender
    surfaceContainer = Color(0xFFF1EDF9), // Lavender
    surfaceContainerHigh = Color(0xFFECE7F6), // Deeper Lavender
    surfaceContainerHighest = Color(0xFFE6E1F2), // Lavender Edge
)

private val DarkColor = darkColorScheme(
    primary = Color(0xFFB69DFF), // Light Aurora Violet
    onPrimary = Color(0xFF1D1140), // Deep Ink Violet
    primaryContainer = Color(0xFF4C2A9E), // Deep Violet
    onPrimaryContainer = Color(0xFFE7DCFF), // Pale Violet
    secondary = Color(0xFFD6B4FF), // Pale Lilac
    onSecondary = Color(0xFF2A1045), // Deep Lilac Ink
    secondaryContainer = Color(0xFF472272), // Deep Lilac
    onSecondaryContainer = Color(0xFFEFD9FF), // Pale Lilac
    tertiary = Color(0xFFE48ADF), // Light Magenta
    onTertiary = Color(0xFF2E0A2E), // Deep Magenta Ink
    tertiaryContainer = Color(0xFF57185C), // Deep Magenta
    onTertiaryContainer = Color(0xFFFFD7F2), // Pale Magenta
    error = Color(0xFFFFB4AB), // Light Red
    errorContainer = Color(0xFF93000A), // Dark Red
    onError = Color(0xFF690005), // Deep Red
    onErrorContainer = Color(0xFFFFDAD6), // Light Red
    background = Color(0xFF14121C), // Deep Ink
    onBackground = Color(0xFFE9E5F2), // Pale Lavender Light
    surface = Color(0xFF181520), // Ink Surface
    onSurface = Color(0xFFE9E5F2), // Pale Lavender Light
    surfaceVariant = Color(0xFF2A2536), // Violet Charcoal
    onSurfaceVariant = Color(0xFFCFC6E0), // Lavender Gray
    outline = Color(0xFF9A8FB3), // Muted Violet
    outlineVariant = Color(0xFF2E2840), // Violet Edge
    inverseSurface = Color(0xFFE9E5F2), // Pale Lavender Light
    inverseOnSurface = Color(0xFF14121C), // Deep Ink
    inversePrimary = Color(0xFF6D28D9), // Aurora Violet
    scrim = Color(0xFF000000), // Black
    surfaceTint = Color(0xFFB69DFF), // Light Violet
    surfaceContainerLowest = Color(0xFF100E17), // Abyss Ink
    surfaceContainerLow = Color(0xFF1B1826), // Ink
    surfaceContainer = Color(0xFF201C2E), // Violet Ink
    surfaceContainerHigh = Color(0xFF2A2539), // Violet Charcoal
    surfaceContainerHighest = Color(0xFF352F45), // Violet Gray
)

// Semantic Colors
val colorPing = Color(0xFF34A853) // Green
val colorPingRed = Color(0xFFE1554F) // Soft Red
val colorConfigType = Color(0xFF8B5CF6) // Lilac (protocol badges)
val colorFabActive = Color(0xFF6D28D9) // Aurora Violet
val colorFabInactiveLight = Color(0xFFB7AEC9) // Violet Gray
val colorFabInactiveDark = Color(0xFF474056) // Ink Gray
val dividerColorLight = Color(0xFFDCD7EA) // Pale Lavender
val dividerColorDark = Color(0xFF2E2840) // Violet Edge
val colorSelectedGlow = Color(0xFFA78BFA) // Violet glow for selected card

// Toast Colors 70%
val toastNormalBgLight = Color(0xB3353A3E) // Dark Gray
val toastNormalBgDark = Color(0xB34A4F54) // Darker Gray
val toastSuccessBg = Color(0xB3388E3C) // Green
val toastErrorBg = Color(0xB3D50000) // Red
val toastInfoBg = Color(0xB33F51B5) // Indigo Blue
val toastIconCircleBg = Color(0x33FFFFFF) // Semi-transparent White
val toastTextColor = Color.White // White

// The app owns its theme outright: four fixed choices, never derived from the
// device's light/dark or Material You settings. Dark Dynamic is the default for
// everyone, on every launch.
enum class AppThemeMode(val code: String) {
    DARK_DYNAMIC("dark_dynamic"),
    DARK_NORMAL("dark_normal"),
    LIGHT_DYNAMIC("light_dynamic"),
    LIGHT_NORMAL("light_normal");

    val isDark: Boolean get() = this == DARK_DYNAMIC || this == DARK_NORMAL
    val isDynamic: Boolean get() = this == DARK_DYNAMIC || this == LIGHT_DYNAMIC

    companion object {
        fun fromCode(code: String?): AppThemeMode =
            entries.firstOrNull { it.code == code } ?: DARK_DYNAMIC
    }
}

object ThemeManager {
    private fun readTheme(): AppThemeMode = AppThemeMode.fromCode(
        MmkvManager.decodeSettingsString(AppConfig.PREF_APP_THEME, AppThemeMode.DARK_DYNAMIC.code)
    )

    private val _theme = MutableStateFlow(readTheme())
    val theme: StateFlow<AppThemeMode> = _theme.asStateFlow()

    fun setTheme(mode: AppThemeMode) {
        MmkvManager.encodeSettings(AppConfig.PREF_APP_THEME, mode.code)
        _theme.value = mode
    }

    fun refresh() {
        _theme.value = readTheme()
    }
}

// Latin/English UI text (and the forced Latin digits) uses Inter
// (github.com/rsms/inter, v4.1, OFL-1.1). Persian text uses Dastkhat
// (github.com/dastyar-io/dastkhat-font, OFL-1.1). Compose resolves a FontFamily
// per glyph in list order, so putting Inter first means it wins for every Latin
// glyph it carries while Persian glyphs — which Inter lacks — fall through to
// Dastkhat. Vazirmatn stays last as the per-weight fallback for any rare glyph
// neither Inter nor Dastkhat carries, so nothing renders as tofu.
private val AppFontFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
    Font(R.font.dastkhat_regular, FontWeight.Normal),
    Font(R.font.dastkhat_medium, FontWeight.Medium),
    Font(R.font.dastkhat_semibold, FontWeight.SemiBold),
    Font(R.font.dastkhat_bold, FontWeight.Bold),
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)

private val defaultTypography = Typography()

val AppTypography = Typography(
    displayLarge = defaultTypography.displayLarge.copy(fontFamily = AppFontFamily),
    displayMedium = defaultTypography.displayMedium.copy(fontFamily = AppFontFamily),
    displaySmall = defaultTypography.displaySmall.copy(fontFamily = AppFontFamily),
    headlineLarge = defaultTypography.headlineLarge.copy(fontFamily = AppFontFamily),
    headlineMedium = defaultTypography.headlineMedium.copy(fontFamily = AppFontFamily),
    headlineSmall = defaultTypography.headlineSmall.copy(fontFamily = AppFontFamily),
    titleLarge = defaultTypography.titleLarge.copy(fontFamily = AppFontFamily),
    titleMedium = defaultTypography.titleMedium.copy(fontFamily = AppFontFamily),
    titleSmall = defaultTypography.titleSmall.copy(fontFamily = AppFontFamily),
    bodyLarge = defaultTypography.bodyLarge.copy(fontFamily = AppFontFamily),
    bodyMedium = defaultTypography.bodyMedium.copy(fontFamily = AppFontFamily),
    bodySmall = defaultTypography.bodySmall.copy(fontFamily = AppFontFamily),
    labelLarge = defaultTypography.labelLarge.copy(fontFamily = AppFontFamily),
    labelMedium = defaultTypography.labelMedium.copy(fontFamily = AppFontFamily),
    labelSmall = defaultTypography.labelSmall.copy(fontFamily = AppFontFamily),
)

@Composable
fun resolveDarkTheme(): Boolean {
    val mode by ThemeManager.theme.collectAsState()
    return mode.isDark
}

val LocalDarkTheme = compositionLocalOf { false }

@Composable
fun AppTheme(
    content: @Composable () -> Unit
) {
    val mode by ThemeManager.theme.collectAsState()
    val darkTheme = mode.isDark
    val context = LocalContext.current
    // Dynamic needs Android 12+; on anything older a dynamic choice silently
    // falls back to the fixed Aras palette for its light/dark half.
    val colorScheme = when {
        mode.isDynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColor
        else -> LightColor
    }
    val snackbarController = rememberAppSnackbarController()

    val isTv = rememberIsTelevision()
    val configuration = LocalConfiguration.current
    val baseDensity = LocalDensity.current
    // Cap the system font scale: oversized user fonts break fixed-height
    // chrome (the 50dp top-bar wordmark, sheet tiles) instead of just making
    // text bigger. A mild cap keeps accessibility without breaking layout.
    //
    // On a TV the density is rebased to the 960dp Leanback design width: a
    // 1080p panel otherwise reports 1920dp, drawing every control at half the
    // physical size a viewer across the room can read. The window width in dp
    // shrinks by the same factor, so the existing layout keeps its proportions.
    val cappedDensity = Density(
        density = if (isTv) baseDensity.density * tvDensityFactor(configuration.screenWidthDp)
        else baseDensity.density,
        fontScale = baseDensity.fontScale.coerceIn(1f, 1.15f)
    )
    // The top bar and the group rail keep the glass treatment even though the
    // rest of the app is back on the stock surface theme.
    val glassPalette = if (darkTheme) DarkGlassPalette else LightGlassPalette

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val window = activity.window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalDarkTheme provides darkTheme,
        LocalTvMode provides isTv,
        LocalGlassPalette provides glassPalette,
        LocalAppSnackbar provides snackbarController,
        LocalDensity provides cappedDensity
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AppSnackbarBridge(controller = snackbarController)
                // TV panels overscan: keep every control inside the safe centre.
                Box(
                    modifier = if (isTv) {
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp, vertical = 24.dp)
                    } else {
                        Modifier
                    }
                ) {
                    content()
                }
                AppSnackbarHost(hostState = snackbarController.hostState)
            }
        }
    }
}
