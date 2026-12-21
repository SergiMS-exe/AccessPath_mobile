package org.s3m4su.accesspath.ui.theme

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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// ===========================================
// COLORES DE ACCESIBILIDAD - Alto contraste
// ===========================================
object AccessibilityColors {
    // Colores para modo claro - WCAG AA compliant
    object Light {
        val veryEasy = Color(0xFF1B5E20)      // Verde oscuro - contraste 7:1
        val veryEasyBg = Color(0xFFE8F5E9)    // Verde muy claro
        val easy = Color(0xFF01579B)           // Azul oscuro - contraste >= 5:1
        val easyBg = Color(0xFFE1F5FE)        // Azul muy claro
        val moderate = Color(0xFFB34700)       // Naranja oscuro - 5.0:1 sobre su fondo
        val moderateBg = Color(0xFFFFF3E0)    // Naranja muy claro
        val difficult = Color(0xFFC62828)      // Rojo oscuro - contraste 4.9:1 sobre su fondo
        val difficultBg = Color(0xFFFFEBEE)   // Rojo muy claro
        val noData = Color(0xFF526071)         // Gris azulado
        val noDataBg = Color(0xFFEEF1F5)      // Gris frio claro
    }

    // Colores para modo oscuro
    object Dark {
        val veryEasy = Color(0xFF81C784)      // Verde claro
        val veryEasyBg = Color(0xFF1B3D1F)    // Verde oscuro
        val easy = Color(0xFF4FC3F7)           // Azul claro
        val easyBg = Color(0xFF0D3347)        // Azul oscuro
        val moderate = Color(0xFFFFB74D)       // Naranja claro
        val moderateBg = Color(0xFF4A2800)    // Naranja oscuro
        val difficult = Color(0xFFE57373)      // Rojo claro
        val difficultBg = Color(0xFF4A1C1C)   // Rojo oscuro
        val noData = Color(0xFFA3ADBD)         // Gris claro
        val noDataBg = Color(0xFF232834)      // Gris oscuro
    }
}

// ===========================================
// COLORES DE LA APP
// ===========================================
object AppColors {
    // Direccion "mapa y senaletica": rampa fria tipo tinta + un solo azul senal.
    // Mismos valores que los tokens --ap-* de AccessPath_web/src/styles.css.
    object Light {
        // Superficies
        val surface = Color(0xFFFFFFFF)
        val surfaceVariant = Color(0xFFECEFF4)
        val background = Color(0xFFF5F7FA)

        // Textos (AA: secundario 7:1, terciario >= 4.5:1 sobre los tres fondos)
        val textPrimary = Color(0xFF111827)
        val textSecondary = Color(0xFF4B5565)
        val textTertiary = Color(0xFF5C687C)

        // Acentos (texto/icono >= 4.5:1 sobre fondos claros)
        val primary = Color(0xFF1D4ED8)
        val primaryVariant = Color(0xFF1E40AF)
        val secondary = Color(0xFF0F766E)
        val success = Color(0xFF157347)
        val warning = Color(0xFFA34600)
        val error = Color(0xFFB00020)

        // UI Elements
        val divider = Color(0xFF78859A)
        val iconTint = Color(0xFF111827)
        val starRating = Color(0xFFB45309)
        val shadow = Color(0x14000000)
    }

    object Dark {
        // Superficies
        val surface = Color(0xFF11141C)
        val surfaceVariant = Color(0xFF1A1E28)
        val background = Color(0xFF0B0D14)

        // Textos
        val textPrimary = Color(0xFFEEF0F5)
        val textSecondary = Color(0xFFA3A9B8)
        val textTertiary = Color(0xFF838CA4)

        // Acentos
        val primary = Color(0xFF7EA2FF)
        val primaryVariant = Color(0xFF5B82F0)
        val secondary = Color(0xFF5EC8BD)
        val success = Color(0xFF5FD39A)
        val warning = Color(0xFFE8B15C)
        val error = Color(0xFFF08080)

        // UI Elements
        val divider = Color(0xFF262B36)
        val iconTint = Color(0xFFEEF0F5)
        val starRating = Color(0xFFE8B15C)
        val shadow = Color(0x66000000)
    }
}

// ===========================================
// COLOR SCHEME WRAPPER
// ===========================================
data class AccessPathColors(
    val isDark: Boolean,
    // Superficies
    val surface: Color,
    val surfaceVariant: Color,
    val background: Color,
    // Textos
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    // Acentos
    val primary: Color,
    val primaryVariant: Color,
    val secondary: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    // UI Elements
    val divider: Color,
    val iconTint: Color,
    val starRating: Color,
    // Accesibilidad
    val accessVeryEasy: Color,
    val accessVeryEasyBg: Color,
    val accessEasy: Color,
    val accessEasyBg: Color,
    val accessModerate: Color,
    val accessModerateBg: Color,
    val accessDifficult: Color,
    val accessDifficultBg: Color,
    val accessNoData: Color,
    val accessNoDataBg: Color
)

val LightAccessPathColors = AccessPathColors(
    isDark = false,
    surface = AppColors.Light.surface,
    surfaceVariant = AppColors.Light.surfaceVariant,
    background = AppColors.Light.background,
    textPrimary = AppColors.Light.textPrimary,
    textSecondary = AppColors.Light.textSecondary,
    textTertiary = AppColors.Light.textTertiary,
    primary = AppColors.Light.primary,
    primaryVariant = AppColors.Light.primaryVariant,
    secondary = AppColors.Light.secondary,
    success = AppColors.Light.success,
    warning = AppColors.Light.warning,
    error = AppColors.Light.error,
    divider = AppColors.Light.divider,
    iconTint = AppColors.Light.iconTint,
    starRating = AppColors.Light.starRating,
    accessVeryEasy = AccessibilityColors.Light.veryEasy,
    accessVeryEasyBg = AccessibilityColors.Light.veryEasyBg,
    accessEasy = AccessibilityColors.Light.easy,
    accessEasyBg = AccessibilityColors.Light.easyBg,
    accessModerate = AccessibilityColors.Light.moderate,
    accessModerateBg = AccessibilityColors.Light.moderateBg,
    accessDifficult = AccessibilityColors.Light.difficult,
    accessDifficultBg = AccessibilityColors.Light.difficultBg,
    accessNoData = AccessibilityColors.Light.noData,
    accessNoDataBg = AccessibilityColors.Light.noDataBg
)

val DarkAccessPathColors = AccessPathColors(
    isDark = true,
    surface = AppColors.Dark.surface,
    surfaceVariant = AppColors.Dark.surfaceVariant,
    background = AppColors.Dark.background,
    textPrimary = AppColors.Dark.textPrimary,
    textSecondary = AppColors.Dark.textSecondary,
    textTertiary = AppColors.Dark.textTertiary,
    primary = AppColors.Dark.primary,
    primaryVariant = AppColors.Dark.primaryVariant,
    secondary = AppColors.Dark.secondary,
    success = AppColors.Dark.success,
    warning = AppColors.Dark.warning,
    error = AppColors.Dark.error,
    divider = AppColors.Dark.divider,
    iconTint = AppColors.Dark.iconTint,
    starRating = AppColors.Dark.starRating,
    accessVeryEasy = AccessibilityColors.Dark.veryEasy,
    accessVeryEasyBg = AccessibilityColors.Dark.veryEasyBg,
    accessEasy = AccessibilityColors.Dark.easy,
    accessEasyBg = AccessibilityColors.Dark.easyBg,
    accessModerate = AccessibilityColors.Dark.moderate,
    accessModerateBg = AccessibilityColors.Dark.moderateBg,
    accessDifficult = AccessibilityColors.Dark.difficult,
    accessDifficultBg = AccessibilityColors.Dark.difficultBg,
    accessNoData = AccessibilityColors.Dark.noData,
    accessNoDataBg = AccessibilityColors.Dark.noDataBg
)

val LocalAccessPathColors = staticCompositionLocalOf { LightAccessPathColors }

// CompositionLocal para el callback de toggle (permite cambiar el tema desde cualquier lugar)
val LocalDarkModeToggle = staticCompositionLocalOf<(Boolean) -> Unit> { {} }

// Material3 color schemes
private val LightColorScheme = lightColorScheme(
    primary = AppColors.Light.primary,
    onPrimary = Color.White,
    primaryContainer = AppColors.Light.surfaceVariant,
    onPrimaryContainer = AppColors.Light.primary,
    secondary = AppColors.Light.secondary,
    onSecondary = Color.White,
    background = AppColors.Light.background,
    onBackground = AppColors.Light.textPrimary,
    surface = AppColors.Light.surface,
    onSurface = AppColors.Light.textPrimary,
    surfaceVariant = AppColors.Light.surfaceVariant,
    onSurfaceVariant = AppColors.Light.textSecondary,
    outline = AppColors.Light.divider,
    outlineVariant = Color(0xFFD8DEE8),
    error = AppColors.Light.error,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = AppColors.Dark.primary,
    onPrimary = Color(0xFF0B1020),
    primaryContainer = AppColors.Dark.surfaceVariant,
    onPrimaryContainer = AppColors.Dark.primary,
    secondary = AppColors.Dark.secondary,
    onSecondary = Color(0xFF0B1020),
    background = AppColors.Dark.background,
    onBackground = AppColors.Dark.textPrimary,
    surface = AppColors.Dark.surface,
    onSurface = AppColors.Dark.textPrimary,
    surfaceVariant = AppColors.Dark.surfaceVariant,
    onSurfaceVariant = AppColors.Dark.textSecondary,
    outline = AppColors.Dark.divider,
    outlineVariant = Color(0xFF262B36),
    error = AppColors.Dark.error,
    onError = Color(0xFF0B1020)
)

// Tipografia: pesos 400/500/600 (sin 700-900), sin mayusculas decorativas.
// La familia del sistema mantiene el rendering nativo hasta empaquetar Instrument Sans.
val AccessPathTypography = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 44.sp, lineHeight = 48.sp, letterSpacing = (-1).sp),
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.4).sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 26.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 18.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 11.sp, lineHeight = 15.sp)
)

@Composable
fun AccessPathTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    onDarkThemeChange: (Boolean) -> Unit = {},
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkAccessPathColors else LightAccessPathColors
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(
        LocalAccessPathColors provides colors,
        LocalDarkModeToggle provides onDarkThemeChange
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AccessPathTypography,
            content = content
        )
    }
}

// Helper para acceder a los colores y funciones del tema desde cualquier composable
object AccessPathTheme {
    val colors: AccessPathColors
        @Composable
        get() = LocalAccessPathColors.current

    val isDark: Boolean
        @Composable
        get() = LocalAccessPathColors.current.isDark

    val toggleDarkMode: (Boolean) -> Unit
        @Composable
        get() = LocalDarkModeToggle.current
}
