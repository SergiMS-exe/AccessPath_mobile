package org.s3m4su.accesspath.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.Font
import org.s3m4su.accesspath.resources.Res
import org.s3m4su.accesspath.resources.instrument_sans_medium
import org.s3m4su.accesspath.resources.instrument_sans_regular
import org.s3m4su.accesspath.resources.instrument_sans_semibold

// ===========================================
// COLORES DE ACCESIBILIDAD - Alto contraste
// ===========================================
object AccessibilityColors {
    // Colores para modo claro - WCAG AA compliant
    object Light {
        val veryEasy = Color(0xFF1B5E20)      // Verde oscuro - contraste 7:1
        val veryEasyBg = Color(0xFFE8F5E9)    // Verde muy claro
        val easy = Color(0xFF01579B)           // Azul oscuro - contraste >= 5:1
        val easyBg = Color(0xFFE1F5FE)         // Azul muy claro
        val moderate = Color(0xFFB34700)       // Naranja oscuro - 5.0:1 sobre su fondo
        val moderateBg = Color(0xFFFFF3E0)    // Naranja muy claro
        val difficult = Color(0xFFC62828)      // Rojo oscuro - contraste 4.9:1 sobre su fondo
        val difficultBg = Color(0xFFFFEBEE)   // Rojo muy claro
        val noData = Color(0xFF616161)         // Gris de accesibilidad
        val noDataBg = Color(0xFFF0F0F0)       // Gris claro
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
        val noData = Color(0xFFBDBDBD)         // Gris claro
        val noDataBg = Color(0xFF424242)       // Gris oscuro
    }
}

// ===========================================
// COLORES DE LA APP
// ===========================================
object AppColors {
    // Paleta morada de AccessPath: mismos valores que los tokens --ap-* de
    // AccessPath_web/src/styles.css (tabla 2.1 del PROMPT).
    object Light {
        // Superficies
        val surface = Color(0xFFFFFFFF)
        val surfaceVariant = Color(0xFFF3EEFB)
        val background = Color(0xFFFBF9FE)
        val header = Color(0xFFEFE8FB)         // Cabeceras y menu
        val tint = Color(0xFFE6DCF8)           // Resaltes: caja de perfil, fila elegida

        // Textos (AA sobre los tres fondos)
        val textPrimary = Color(0xFF1F1F1F)
        val textSecondary = Color(0xFF5C5C5C)
        val textTertiary = Color(0xFF666666)

        // Acentos
        val primary = Color(0xFF6200EE)
        val primaryVariant = Color(0xFF3700B3)
        val onPrimary = Color(0xFFFFFFFF)
        val secondary = Color(0xFF0F766E)
        val success = Color(0xFF157347)
        val warning = Color(0xFFA34600)
        val error = Color(0xFFB00020)

        // Lineas y UI
        val line = Color(0xFFE4E4E4)
        val lineStrong = Color(0xFF757575)
        val divider = line
        val iconTint = textPrimary
        val starRating = Color(0xFFB45309)
        val shadow = Color(0x14000000)

        // Accesibilidad y marcadores
        val accessGrey = Color(0xFF616161)
        val accessGreyBg = Color(0xFFF0F0F0)
        val stateGreenBg = Color(0xFFE0F4E5)   // Fondos suaves por estado
        val stateYellowBg = Color(0xFFFFF0C7)
        val stateRedBg = Color(0xFFFDE3DF)
        val stateGreyBg = Color(0xFFE9E6EE)
        val markerGreen = Color(0xFF34A853)
        val markerYellow = Color(0xFFFBBC04)
        val markerRed = Color(0xFFEA4335)
        val markerGrey = Color(0xFF757575)
    }

    object Dark {
        // Superficies
        val surface = Color(0xFF1E1E1E)
        val surfaceVariant = Color(0xFF2B2636)
        val background = Color(0xFF121212)
        val header = Color(0xFF231C30)
        val tint = Color(0xFF35274D)

        // Textos
        val textPrimary = Color(0xFFE1E1E1)
        val textSecondary = Color(0xFFB0B0B0)
        val textTertiary = Color(0xFFA8A8A8)

        // Acentos
        val primary = Color(0xFFBB86FC)
        val primaryVariant = Color(0xFFCFA8FF)
        val onPrimary = Color(0xFF000000)
        val secondary = Color(0xFF5EC8BD)
        val success = Color(0xFF5FD39A)
        val warning = Color(0xFFE8B15C)
        val error = Color(0xFFF08080)

        // Lineas y UI
        val line = Color(0xFF3D3D3D)
        val lineStrong = Color(0xFF8A8A8A)
        val divider = line
        val iconTint = textPrimary
        val starRating = Color(0xFFE8B15C)
        val shadow = Color(0x66000000)

        // Accesibilidad y marcadores (mismos marcadores que en claro)
        val accessGrey = Color(0xFFBDBDBD)
        val accessGreyBg = Color(0xFF424242)
        val stateGreenBg = Color(0xFF1C3522)
        val stateYellowBg = Color(0xFF3A3110)
        val stateRedBg = Color(0xFF44211F)
        val stateGreyBg = Color(0xFF33303A)
        val markerGreen = Color(0xFF34A853)
        val markerYellow = Color(0xFFFBBC04)
        val markerRed = Color(0xFFEA4335)
        val markerGrey = Color(0xFF757575)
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
    /** Cabeceras y menu lateral. */
    val header: Color,
    val tint: Color,
    // Textos
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    // Acentos
    val primary: Color,
    val primaryVariant: Color,
    val onPrimary: Color,
    val secondary: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    // UI Elements
    val line: Color,
    val lineStrong: Color,
    val divider: Color,
    val iconTint: Color,
    val starRating: Color,
    // Marcadores
    val markerGreen: Color,
    val markerYellow: Color,
    val markerRed: Color,
    val markerGrey: Color,
    // Fondos suaves por estado (tarjeta de la ficha, cabeceras de grupo)
    val stateGreenBg: Color,
    val stateYellowBg: Color,
    val stateRedBg: Color,
    val stateGreyBg: Color,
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
    val accessNoDataBg: Color,
    val accessGrey: Color,
    val accessGreyBg: Color
)

val LightAccessPathColors = AccessPathColors(
    isDark = false,
    surface = AppColors.Light.surface,
    surfaceVariant = AppColors.Light.surfaceVariant,
    background = AppColors.Light.background,
    header = AppColors.Light.header,
    tint = AppColors.Light.tint,
    textPrimary = AppColors.Light.textPrimary,
    textSecondary = AppColors.Light.textSecondary,
    textTertiary = AppColors.Light.textTertiary,
    primary = AppColors.Light.primary,
    primaryVariant = AppColors.Light.primaryVariant,
    onPrimary = AppColors.Light.onPrimary,
    secondary = AppColors.Light.secondary,
    success = AppColors.Light.success,
    warning = AppColors.Light.warning,
    error = AppColors.Light.error,
    line = AppColors.Light.line,
    lineStrong = AppColors.Light.lineStrong,
    divider = AppColors.Light.divider,
    iconTint = AppColors.Light.iconTint,
    starRating = AppColors.Light.starRating,
    markerGreen = AppColors.Light.markerGreen,
    markerYellow = AppColors.Light.markerYellow,
    markerRed = AppColors.Light.markerRed,
    markerGrey = AppColors.Light.markerGrey,
    stateGreenBg = AppColors.Light.stateGreenBg,
    stateYellowBg = AppColors.Light.stateYellowBg,
    stateRedBg = AppColors.Light.stateRedBg,
    stateGreyBg = AppColors.Light.stateGreyBg,
    accessVeryEasy = AccessibilityColors.Light.veryEasy,
    accessVeryEasyBg = AccessibilityColors.Light.veryEasyBg,
    accessEasy = AccessibilityColors.Light.easy,
    accessEasyBg = AccessibilityColors.Light.easyBg,
    accessModerate = AccessibilityColors.Light.moderate,
    accessModerateBg = AccessibilityColors.Light.moderateBg,
    accessDifficult = AccessibilityColors.Light.difficult,
    accessDifficultBg = AccessibilityColors.Light.difficultBg,
    accessNoData = AccessibilityColors.Light.noData,
    accessNoDataBg = AccessibilityColors.Light.noDataBg,
    accessGrey = AppColors.Light.accessGrey,
    accessGreyBg = AppColors.Light.accessGreyBg
)

val DarkAccessPathColors = AccessPathColors(
    isDark = true,
    surface = AppColors.Dark.surface,
    surfaceVariant = AppColors.Dark.surfaceVariant,
    background = AppColors.Dark.background,
    header = AppColors.Dark.header,
    tint = AppColors.Dark.tint,
    textPrimary = AppColors.Dark.textPrimary,
    textSecondary = AppColors.Dark.textSecondary,
    textTertiary = AppColors.Dark.textTertiary,
    primary = AppColors.Dark.primary,
    primaryVariant = AppColors.Dark.primaryVariant,
    onPrimary = AppColors.Dark.onPrimary,
    secondary = AppColors.Dark.secondary,
    success = AppColors.Dark.success,
    warning = AppColors.Dark.warning,
    error = AppColors.Dark.error,
    line = AppColors.Dark.line,
    lineStrong = AppColors.Dark.lineStrong,
    divider = AppColors.Dark.divider,
    iconTint = AppColors.Dark.iconTint,
    starRating = AppColors.Dark.starRating,
    markerGreen = AppColors.Dark.markerGreen,
    markerYellow = AppColors.Dark.markerYellow,
    markerRed = AppColors.Dark.markerRed,
    markerGrey = AppColors.Dark.markerGrey,
    stateGreenBg = AppColors.Dark.stateGreenBg,
    stateYellowBg = AppColors.Dark.stateYellowBg,
    stateRedBg = AppColors.Dark.stateRedBg,
    stateGreyBg = AppColors.Dark.stateGreyBg,
    accessVeryEasy = AccessibilityColors.Dark.veryEasy,
    accessVeryEasyBg = AccessibilityColors.Dark.veryEasyBg,
    accessEasy = AccessibilityColors.Dark.easy,
    accessEasyBg = AccessibilityColors.Dark.easyBg,
    accessModerate = AccessibilityColors.Dark.moderate,
    accessModerateBg = AccessibilityColors.Dark.moderateBg,
    accessDifficult = AccessibilityColors.Dark.difficult,
    accessDifficultBg = AccessibilityColors.Dark.difficultBg,
    accessNoData = AccessibilityColors.Dark.noData,
    accessNoDataBg = AccessibilityColors.Dark.noDataBg,
    accessGrey = AppColors.Dark.accessGrey,
    accessGreyBg = AppColors.Dark.accessGreyBg
)

val LocalAccessPathColors = staticCompositionLocalOf { LightAccessPathColors }

// CompositionLocal para el callback de toggle (permite cambiar el tema desde cualquier lugar)
val LocalDarkModeToggle = staticCompositionLocalOf<(Boolean) -> Unit> { {} }

// Material3 color schemes
private val LightColorScheme = lightColorScheme(
    primary = AppColors.Light.primary,
    onPrimary = AppColors.Light.onPrimary,
    primaryContainer = AppColors.Light.tint,
    onPrimaryContainer = AppColors.Light.primary,
    secondary = AppColors.Light.secondary,
    onSecondary = Color.White,
    background = AppColors.Light.background,
    onBackground = AppColors.Light.textPrimary,
    surface = AppColors.Light.surface,
    onSurface = AppColors.Light.textPrimary,
    surfaceVariant = AppColors.Light.surfaceVariant,
    onSurfaceVariant = AppColors.Light.textSecondary,
    secondaryContainer = AppColors.Light.tint,
    onSecondaryContainer = AppColors.Light.textPrimary,
    // Hojas y dialogos en superficie neutra, sin el tinte morado de Material
    surfaceTint = AppColors.Light.surface,
    surfaceContainerLowest = AppColors.Light.surface,
    surfaceContainerLow = AppColors.Light.surface,
    surfaceContainer = AppColors.Light.surface,
    surfaceContainerHigh = AppColors.Light.surface,
    surfaceContainerHighest = AppColors.Light.surfaceVariant,
    outline = AppColors.Light.lineStrong,
    outlineVariant = AppColors.Light.line,
    error = AppColors.Light.error,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = AppColors.Dark.primary,
    onPrimary = AppColors.Dark.onPrimary,
    primaryContainer = AppColors.Dark.tint,
    onPrimaryContainer = AppColors.Dark.primary,
    secondary = AppColors.Dark.secondary,
    onSecondary = AppColors.Dark.onPrimary,
    background = AppColors.Dark.background,
    onBackground = AppColors.Dark.textPrimary,
    surface = AppColors.Dark.surface,
    onSurface = AppColors.Dark.textPrimary,
    surfaceVariant = AppColors.Dark.surfaceVariant,
    onSurfaceVariant = AppColors.Dark.textSecondary,
    secondaryContainer = AppColors.Dark.tint,
    onSecondaryContainer = AppColors.Dark.textPrimary,
    // Hojas y dialogos en superficie neutra, sin el tinte morado de Material
    surfaceTint = AppColors.Dark.surface,
    surfaceContainerLowest = AppColors.Dark.surface,
    surfaceContainerLow = AppColors.Dark.surface,
    surfaceContainer = AppColors.Dark.surface,
    surfaceContainerHigh = AppColors.Dark.surface,
    surfaceContainerHighest = AppColors.Dark.surfaceVariant,
    outline = AppColors.Dark.lineStrong,
    outlineVariant = AppColors.Dark.line,
    error = AppColors.Dark.error,
    onError = AppColors.Dark.onPrimary
)

/** Instrument Sans empaquetada en composeResources/font (licencia OFL en docs/licencias). */
@Composable
private fun instrumentSansFamily(): FontFamily = FontFamily(
    Font(Res.font.instrument_sans_regular, FontWeight.Normal),
    Font(Res.font.instrument_sans_medium, FontWeight.Medium),
    Font(Res.font.instrument_sans_semibold, FontWeight.SemiBold)
)

/** Escala tipografica: pesos 400/500/600 (sin 700-900), sin mayusculas decorativas. */
private fun accessPathTypography(family: FontFamily): Typography = Typography(
    displayLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 44.sp, lineHeight = 48.sp, letterSpacing = (-1.3).sp),
    displayMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 38.sp, lineHeight = 42.sp, letterSpacing = (-1.1).sp),
    displaySmall = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-1).sp),
    headlineLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 34.sp, letterSpacing = (-0.9).sp),
    headlineMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 29.sp, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 27.sp, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp, letterSpacing = (-0.1).sp),
    titleSmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 23.sp),
    bodySmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 22.sp),
    labelMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 20.sp),
    labelSmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 19.sp)
)

@Composable
fun AccessPathTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    onDarkThemeChange: (Boolean) -> Unit = {},
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkAccessPathColors else LightAccessPathColors
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val family = instrumentSansFamily()
    val typography = remember(family) { accessPathTypography(family) }

    CompositionLocalProvider(
        LocalAccessPathColors provides colors,
        LocalDarkModeToggle provides onDarkThemeChange
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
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
