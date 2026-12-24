package com.example.ui.theme

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class AppThemeMode(val code: String, val labelEn: String, val labelBn: String) {
    SYSTEM("system", "Auto", "অটো"),
    LIGHT("light", "Light", "লাইট"),
    DARK("dark", "Dark", "ডার্ক");

    companion object {
        private const val PREFS = "enamul_telecom_prefs"
        private const val KEY_MODE = "app_theme_mode"

        fun load(context: Context): AppThemeMode {
            val code = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_MODE, SYSTEM.code)
            return entries.firstOrNull { it.code == code } ?: SYSTEM
        }

        fun save(context: Context, mode: AppThemeMode) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_MODE, mode.code)
                .apply()
        }
    }
}

enum class AppColorPalette(
    val code: String,
    val labelEn: String,
    val labelBn: String,
    val swatch: Color,
    val heroStart: Color,
    val heroMid: Color,
    val heroEnd: Color,
    val lightPrimaryContainer: Color,
    val lightOnPrimaryContainer: Color,
    val lightBg: Color,
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkPrimaryContainer: Color,
    val darkBg: Color,
    val darkSurface: Color,
    val darkSurfaceVariant: Color,
    val darkOutline: Color,
) {
    EMERALD(
        code = "emerald",
        labelEn = "Emerald",
        labelBn = "সবুজ",
        swatch = Color(0xFF0B6B52),
        heroStart = Color(0xFF074A39),
        heroMid = Color(0xFF0B6B52),
        heroEnd = Color(0xFF108A6B),
        lightPrimaryContainer = Color(0xFFD6EFE5),
        lightOnPrimaryContainer = Color(0xFF053326),
        lightBg = Color(0xFFF5F7F4),
        darkPrimary = Color(0xFF5CE0B7),
        darkOnPrimary = Color(0xFF003829),
        darkPrimaryContainer = Color(0xFF0B4F3C),
        darkBg = Color(0xFF0D1613),
        darkSurface = Color(0xFF14211C),
        darkSurfaceVariant = Color(0xFF1F312A),
        darkOutline = Color(0xFF2F473E),
    ),
    ENAMUL_BRAND(
        code = "brand",
        labelEn = "Navy Red",
        labelBn = "লোগো রঙ",
        swatch = Color(0xFFB81D24),
        heroStart = Color(0xFF091B30),
        heroMid = Color(0xFF0F2D52),
        heroEnd = Color(0xFFB81D24),
        lightPrimaryContainer = Color(0xFFDDE7F4),
        lightOnPrimaryContainer = Color(0xFF091B30),
        lightBg = Color(0xFFF4F6FA),
        darkPrimary = Color(0xFFFF8A8E),
        darkOnPrimary = Color(0xFF4A0A0D),
        darkPrimaryContainer = Color(0xFF163253),
        darkBg = Color(0xFF0C121B),
        darkSurface = Color(0xFF131D2B),
        darkSurfaceVariant = Color(0xFF1E2D40),
        darkOutline = Color(0xFF2E425B),
    ),
    ROYAL_BLUE(
        code = "blue",
        labelEn = "Blue",
        labelBn = "নীল",
        swatch = Color(0xFF1D4ED8),
        heroStart = Color(0xFF1E3A8A),
        heroMid = Color(0xFF1D4ED8),
        heroEnd = Color(0xFF2563EB),
        lightPrimaryContainer = Color(0xFFDBEAFE),
        lightOnPrimaryContainer = Color(0xFF1E3A8A),
        lightBg = Color(0xFFF4F7FC),
        darkPrimary = Color(0xFF93C5FD),
        darkOnPrimary = Color(0xFF0F2B6B),
        darkPrimaryContainer = Color(0xFF1E3A8A),
        darkBg = Color(0xFF0C121E),
        darkSurface = Color(0xFF131D30),
        darkSurfaceVariant = Color(0xFF1D2B44),
        darkOutline = Color(0xFF2F4368),
    ),
    SUNSET(
        code = "sunset",
        labelEn = "Orange",
        labelBn = "কমলা",
        swatch = Color(0xFFC2410C),
        heroStart = Color(0xFF7C2D12),
        heroMid = Color(0xFFC2410C),
        heroEnd = Color(0xFFEA580C),
        lightPrimaryContainer = Color(0xFFFFEDD5),
        lightOnPrimaryContainer = Color(0xFF7C2D12),
        lightBg = Color(0xFFFCF7F4),
        darkPrimary = Color(0xFFFDBA74),
        darkOnPrimary = Color(0xFF5A1E08),
        darkPrimaryContainer = Color(0xFF7C2D12),
        darkBg = Color(0xFF19110E),
        darkSurface = Color(0xFF241813),
        darkSurfaceVariant = Color(0xFF34241C),
        darkOutline = Color(0xFF4D3529),
    ),
    PURPLE(
        code = "purple",
        labelEn = "Purple",
        labelBn = "বেগুনি",
        swatch = Color(0xFF6D28D9),
        heroStart = Color(0xFF4C1D95),
        heroMid = Color(0xFF6D28D9),
        heroEnd = Color(0xFF7C3AED),
        lightPrimaryContainer = Color(0xFFEDE9FE),
        lightOnPrimaryContainer = Color(0xFF4C1D95),
        lightBg = Color(0xFFF7F5FC),
        darkPrimary = Color(0xFFC4B5FD),
        darkOnPrimary = Color(0xFF2E1065),
        darkPrimaryContainer = Color(0xFF4C1D95),
        darkBg = Color(0xFF120E1A),
        darkSurface = Color(0xFF1B1526),
        darkSurfaceVariant = Color(0xFF271F37),
        darkOutline = Color(0xFF3D3155),
    );

    fun toLightScheme(): ColorScheme = lightColorScheme(
        primary = if (this == ENAMUL_BRAND) heroMid else swatch,
        onPrimary = PureSurface,
        primaryContainer = lightPrimaryContainer,
        onPrimaryContainer = lightOnPrimaryContainer,
        secondary = if (this == ENAMUL_BRAND) swatch else AmberGuarantee,
        onSecondary = PureSurface,
        secondaryContainer = if (this == ENAMUL_BRAND) Color(0xFFFEE2E2) else AmberContainer,
        onSecondaryContainer = if (this == ENAMUL_BRAND) Color(0xFF6B1414) else AmberOnContainer,
        tertiary = SmsBlue,
        onTertiary = PureSurface,
        tertiaryContainer = SmsContainer,
        background = lightBg,
        onBackground = InkPrimary,
        surface = PureSurface,
        onSurface = InkPrimary,
        surfaceVariant = SoftSurfaceVariant,
        onSurfaceVariant = InkSecondary,
        outline = OutlineSubtle,
        error = CoralAlert,
        onError = PureSurface,
        errorContainer = CoralContainer,
        onErrorContainer = CoralOnContainer,
    )

    fun toDarkScheme(): ColorScheme = darkColorScheme(
        primary = darkPrimary,
        onPrimary = darkOnPrimary,
        primaryContainer = darkPrimaryContainer,
        onPrimaryContainer = lightPrimaryContainer,
        secondary = AmberContainer,
        onSecondary = AmberOnContainer,
        secondaryContainer = AmberOnContainer,
        onSecondaryContainer = AmberContainer,
        background = darkBg,
        onBackground = DarkInkPrimary,
        surface = darkSurface,
        onSurface = DarkInkPrimary,
        surfaceVariant = darkSurfaceVariant,
        onSurfaceVariant = DarkInkSecondary,
        outline = darkOutline,
        error = CoralContainer,
        onError = CoralOnContainer,
        errorContainer = CoralOnContainer,
        onErrorContainer = CoralContainer,
    )

    companion object {
        private const val PREFS = "enamul_telecom_prefs"
        private const val KEY_PALETTE = "app_color_palette"

        fun load(context: Context): AppColorPalette {
            val code = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_PALETTE, EMERALD.code)
            return entries.firstOrNull { it.code == code } ?: EMERALD
        }

        fun save(context: Context, palette: AppColorPalette) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_PALETTE, palette.code)
                .apply()
        }
    }
}

data class AppThemeController(
    val palette: AppColorPalette = AppColorPalette.EMERALD,
    val mode: AppThemeMode = AppThemeMode.SYSTEM,
    val setPalette: (AppColorPalette) -> Unit = {},
    val setMode: (AppThemeMode) -> Unit = {},
)

val LocalAppThemeController = compositionLocalOf { AppThemeController() }

private val DokanShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun DokanHisabTheme(
    palette: AppColorPalette = AppColorPalette.EMERALD,
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val colorScheme = if (darkTheme) palette.toDarkScheme() else palette.toLightScheme()
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DokanTypography,
        shapes = DokanShapes,
        content = content
    )
}
