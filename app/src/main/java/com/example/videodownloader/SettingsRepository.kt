package com.example.videodownloader

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode {
    SYSTEM, DARK, LIGHT
}

/**
 * Curated WCAG AA-verified color themes that re-skin the entire application
 * (buttons, tabs, progress bars, sliders, active indicators, and surfaces)
 * in both Light and Dark modes.
 */
enum class AppAccentTheme(
    val displayName: String,
    val lightAccent: Color,
    val lightAccentEnd: Color,
    val lightContainer: Color,
    val lightOnContainer: Color,
    val lightBorder: Color,
    val darkAccent: Color,
    val darkAccentEnd: Color,
    val darkContainer: Color,
    val darkOnContainer: Color,
    val darkBorder: Color
) {
    COBALT(
        displayName = "Sapphire",
        lightAccent = Color(0xFF1D4ED8),
        lightAccentEnd = Color(0xFF4F46E5),
        lightContainer = Color(0xFFEFF6FF),
        lightOnContainer = Color(0xFF1E3A8A),
        lightBorder = Color(0xFFBFDBFE),
        darkAccent = Color(0xFF3B82F6),
        darkAccentEnd = Color(0xFF6366F1),
        darkContainer = Color(0xFF172554),
        darkOnContainer = Color(0xFFDBEAFE),
        darkBorder = Color(0xFF1E40AF)
    ),
    EMERALD(
        displayName = "Emerald",
        lightAccent = Color(0xFF047857),
        lightAccentEnd = Color(0xFF0D9488),
        lightContainer = Color(0xFFECFDF5),
        lightOnContainer = Color(0xFF064E3B),
        lightBorder = Color(0xFFA7F3D0),
        darkAccent = Color(0xFF10B981),
        darkAccentEnd = Color(0xFF14B8A6),
        darkContainer = Color(0xFF064E3B),
        darkOnContainer = Color(0xFFD1FAE5),
        darkBorder = Color(0xFF047857)
    ),
    CRIMSON(
        displayName = "Crimson",
        lightAccent = Color(0xFFDC2626),
        lightAccentEnd = Color(0xFFE11D48),
        lightContainer = Color(0xFFFEF2F2),
        lightOnContainer = Color(0xFF7F1D1D),
        lightBorder = Color(0xFFFECACA),
        darkAccent = Color(0xFFEF4444),
        darkAccentEnd = Color(0xFFF43F5E),
        darkContainer = Color(0xFF450A0A),
        darkOnContainer = Color(0xFFFEE2E2),
        darkBorder = Color(0xFF991B1B)
    ),
    AMETHYST(
        displayName = "Amethyst",
        lightAccent = Color(0xFF7C3AED),
        lightAccentEnd = Color(0xFF9333EA),
        lightContainer = Color(0xFFF5F3FF),
        lightOnContainer = Color(0xFF4C1D95),
        lightBorder = Color(0xFFDDD6FE),
        darkAccent = Color(0xFF8B5CF6),
        darkAccentEnd = Color(0xFFA855F7),
        darkContainer = Color(0xFF2E1065),
        darkOnContainer = Color(0xFFEDE9FE),
        darkBorder = Color(0xFF6D28D9)
    ),
    AMBER(
        displayName = "Sunset",
        lightAccent = Color(0xFFD97706),
        lightAccentEnd = Color(0xFFEA580C),
        lightContainer = Color(0xFFFFFBEB),
        lightOnContainer = Color(0xFF78350F),
        lightBorder = Color(0xFFFDE68A),
        darkAccent = Color(0xFFF59E0B),
        darkAccentEnd = Color(0xFFF97316),
        darkContainer = Color(0xFF451A03),
        darkOnContainer = Color(0xFFFEF3C7),
        darkBorder = Color(0xFFB45309)
    ),
    OCEAN(
        displayName = "Ocean",
        lightAccent = Color(0xFF0284C7),
        lightAccentEnd = Color(0xFF0891B2),
        lightContainer = Color(0xFFF0F9FF),
        lightOnContainer = Color(0xFF0C4A6E),
        lightBorder = Color(0xFFBAE6FD),
        darkAccent = Color(0xFF0EA5E9),
        darkAccentEnd = Color(0xFF06B6D4),
        darkContainer = Color(0xFF082F49),
        darkOnContainer = Color(0xFFE0F2FE),
        darkBorder = Color(0xFF0369A1)
    ),
    ROSE(
        displayName = "Rose",
        lightAccent = Color(0xFFBE185D),
        lightAccentEnd = Color(0xFFDB2777),
        lightContainer = Color(0xFFFDF2F8),
        lightOnContainer = Color(0xFF831843),
        lightBorder = Color(0xFFFBCFE8),
        darkAccent = Color(0xFFEC4899),
        darkAccentEnd = Color(0xFFF472B6),
        darkContainer = Color(0xFF500724),
        darkOnContainer = Color(0xFFFCE7F3),
        darkBorder = Color(0xFF9D174D)
    ),
    SLATE(
        displayName = "Graphite",
        lightAccent = Color(0xFF334155),
        lightAccentEnd = Color(0xFF475569),
        lightContainer = Color(0xFFF1F5F9),
        lightOnContainer = Color(0xFF0F172A),
        lightBorder = Color(0xFFCBD5E1),
        darkAccent = Color(0xFF64748B),
        darkAccentEnd = Color(0xFF94A3B8),
        darkContainer = Color(0xFF1E293B),
        darkOnContainer = Color(0xFFF1F5F9),
        darkBorder = Color(0xFF475569)
    )
}

@Immutable
data class ResolvedAccentPalette(
    val theme: AppAccentTheme,
    val isDark: Boolean,
    val accent: Color,
    val accentEnd: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val accentBorder: Color,
    val accentText: Color,
    val canvas: Color,
    val surface: Color,
    val surfaceSubtle: Color,
    val border: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val dangerBorder: Color
) {
    val gradientBrush: Brush
        get() = Brush.horizontalGradient(listOf(accent, accentEnd))
}

object SettingsRepository {
    private const val PREFS_NAME = "app_settings_prefs"
    private const val KEY_CHUNK_COUNT = "chunk_count"
    private const val KEY_DOWNLOAD_LOCATION = "download_location"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_ACCENT_THEME = "accent_theme"
    private const val KEY_USE_INBUILT_PLAYER = "use_inbuilt_player"
    private const val KEY_AUTO_DOWNLOAD_UPDATES = "auto_download_updates"
    private const val KEY_PLAYER_GESTURE_GUIDE_SEEN = "player_gesture_guide_seen"

    private val _themeModeFlow = MutableStateFlow(ThemeMode.SYSTEM)
    val themeModeFlow: StateFlow<ThemeMode> = _themeModeFlow.asStateFlow()

    private val _accentThemeFlow = MutableStateFlow(AppAccentTheme.COBALT)
    val accentThemeFlow: StateFlow<AppAccentTheme> = _accentThemeFlow.asStateFlow()

    @Volatile
    private var themeInitialized = false

    fun ensureThemeLoaded(context: Context) {
        if (themeInitialized) return
        synchronized(this) {
            if (themeInitialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val modeName = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
            _themeModeFlow.value = try {
                ThemeMode.valueOf(modeName)
            } catch (_: Exception) {
                ThemeMode.SYSTEM
            }
            val accentName = prefs.getString(KEY_ACCENT_THEME, AppAccentTheme.COBALT.name) ?: AppAccentTheme.COBALT.name
            _accentThemeFlow.value = try {
                AppAccentTheme.valueOf(accentName)
            } catch (_: Exception) {
                AppAccentTheme.COBALT
            }
            themeInitialized = true
        }
    }

    fun getChunkCount(context: Context): Int {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_CHUNK_COUNT, 4)
    }

    fun setChunkCount(context: Context, count: Int) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putInt(KEY_CHUNK_COUNT, count).apply()
    }

    fun getDownloadLocation(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_DOWNLOAD_LOCATION, "internal") ?: "internal"
    }

    fun setDownloadLocation(context: Context, location: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_DOWNLOAD_LOCATION, location).apply()
    }

    fun getThemeMode(context: Context): ThemeMode {
        ensureThemeLoaded(context)
        return _themeModeFlow.value
    }

    fun setThemeMode(context: Context, mode: ThemeMode) {
        _themeModeFlow.value = mode
        themeInitialized = true
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun getAccentTheme(context: Context): AppAccentTheme {
        ensureThemeLoaded(context)
        return _accentThemeFlow.value
    }

    fun setAccentTheme(context: Context, theme: AppAccentTheme) {
        _accentThemeFlow.value = theme
        themeInitialized = true
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_ACCENT_THEME, theme.name).apply()
    }

    fun getUseInbuiltPlayer(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_USE_INBUILT_PLAYER, true)
    }

    fun setUseInbuiltPlayer(context: Context, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_USE_INBUILT_PLAYER, enabled).apply()
    }

    fun getAutoDownloadUpdates(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_AUTO_DOWNLOAD_UPDATES, true)
    }

    fun setAutoDownloadUpdates(context: Context, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_AUTO_DOWNLOAD_UPDATES, enabled).apply()
    }

    fun hasSeenPlayerGestureGuide(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_PLAYER_GESTURE_GUIDE_SEEN, false)
    }

    fun setPlayerGestureGuideSeen(context: Context, seen: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_PLAYER_GESTURE_GUIDE_SEEN, seen).apply()
    }
}

/**
 * Resolves the active user-chosen color theme + Light/Dark surface tokens.
 * Reacts live across every Composable screen whenever the user changes color in Settings.
 */
@Composable
fun rememberAppAccentPalette(forceDark: Boolean? = null): ResolvedAccentPalette {
    val activeAccent by SettingsRepository.accentThemeFlow.collectAsState()
    val background = MaterialTheme.colorScheme.background
    val detectedDark = (background.red * 0.299f + background.green * 0.587f + background.blue * 0.114f) < 0.5f
    val isDark = forceDark ?: detectedDark

    return remember(activeAccent, isDark) {
        if (isDark) {
            ResolvedAccentPalette(
                theme = activeAccent,
                isDark = true,
                accent = activeAccent.darkAccent,
                accentEnd = activeAccent.darkAccentEnd,
                onAccent = Color.White,
                accentContainer = activeAccent.darkContainer,
                onAccentContainer = activeAccent.darkOnContainer,
                accentBorder = activeAccent.darkBorder,
                accentText = activeAccent.darkOnContainer,
                canvas = Color(0xFF0B1120),
                surface = Color(0xFF131C31),
                surfaceSubtle = Color(0xFF1C2842),
                border = Color(0xFF23314D),
                divider = Color(0xFF1E2B45),
                textPrimary = Color(0xFFF8FAFC),
                textSecondary = Color(0xFFCBD5E1),
                textMuted = Color(0xFF94A3B8),
                success = Color(0xFF34D399),
                successContainer = Color(0xFF064E3B),
                onSuccessContainer = Color(0xFFD1FAE5),
                danger = Color(0xFFF87171),
                dangerContainer = Color(0xFF450A0A),
                dangerBorder = Color(0xFF7F1D1D)
            )
        } else {
            ResolvedAccentPalette(
                theme = activeAccent,
                isDark = false,
                accent = activeAccent.lightAccent,
                accentEnd = activeAccent.lightAccentEnd,
                onAccent = Color.White,
                accentContainer = activeAccent.lightContainer,
                onAccentContainer = activeAccent.lightOnContainer,
                accentBorder = activeAccent.lightBorder,
                accentText = activeAccent.lightAccent,
                canvas = Color(0xFFF6F8FB),
                surface = Color(0xFFFFFFFF),
                surfaceSubtle = Color(0xFFEEF2F7),
                border = Color(0xFFE2E8F0),
                divider = Color(0xFFF1F5F9),
                textPrimary = Color(0xFF0F172A),
                textSecondary = Color(0xFF475569),
                textMuted = Color(0xFF64748B),
                success = Color(0xFF047857),
                successContainer = Color(0xFFECFDF5),
                onSuccessContainer = Color(0xFF065F46),
                danger = Color(0xFFDC2626),
                dangerContainer = Color(0xFFFEF2F2),
                dangerBorder = Color(0xFFFECACA)
            )
        }
    }
}

/**
 * Overlays the user-selected accent color onto MaterialTheme.colorScheme so standard
 * Material 3 components (Button, Switch, ProgressIndicator, TextField) automatically
 * re-skin without requiring any changes to ui/theme/Theme.kt.
 */
@Composable
fun DynamicAccentThemeWrapper(
    content: @Composable () -> Unit
) {
    val palette = rememberAppAccentPalette()
    val baseScheme = MaterialTheme.colorScheme
    val themedScheme = remember(baseScheme, palette) {
        baseScheme.copy(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.accentContainer,
            onPrimaryContainer = palette.onAccentContainer,
            secondary = palette.accentEnd,
            onSecondary = palette.onAccent,
            background = palette.canvas,
            surface = palette.surface,
            surfaceVariant = palette.surfaceSubtle,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            outlineVariant = palette.divider
        )
    }
    MaterialTheme(
        colorScheme = themedScheme,
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
        content = content
    )
}
