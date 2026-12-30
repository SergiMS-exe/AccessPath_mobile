package org.s3m4su.accesspath.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertTrue

class WcagContrastTest {

    private fun hexToRgb(color: Color): Triple<Int, Int, Int> {
        val argb = color.toArgb()
        return Triple(
            (argb shr 16) and 0xFF,
            (argb shr 8) and 0xFF,
            argb and 0xFF
        )
    }

    private fun hexStringToColor(s: String): Color {
        val h = s.removePrefix("#")
        val r = h.substring(0, 2).toInt(16)
        val g = h.substring(2, 4).toInt(16)
        val b = h.substring(4, 6).toInt(16)
        return Color(red = r, green = g, blue = b)
    }

    private fun lum(rgb: Triple<Int, Int, Int>): Double {
        fun channel(c: Int): Double {
            val s = c / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(rgb.first) + 0.7152 * channel(rgb.second) + 0.0722 * channel(rgb.third)
    }

    fun ratio(fg: Color, bg: Color): Double {
        val l1 = lum(hexToRgb(fg))
        val l2 = lum(hexToRgb(bg))
        val max = maxOf(l1, l2)
        val min = minOf(l1, l2)
        return (max + 0.05) / (min + 0.05)
    }

    fun ratio(fg: String, bg: String): Double = ratio(hexStringToColor(fg), hexStringToColor(bg))

    private fun assertAA(fg: Color, bg: Color, context: String) {
        val r = ratio(fg, bg)
        assertTrue(r >= 4.5, "$context: contrasto $r:1 < AA 4.5:1 (fg=$fg bg=$bg)")
    }

    private fun assertAA(fg: Color, bg: String, context: String) {
        assertAA(fg, hexStringToColor(bg), context)
    }

    private fun assertAA(fg: String, bg: String, context: String) {
        assertAA(hexStringToColor(fg), hexStringToColor(bg), context)
    }

    @Test
    fun `light theme textPrimary on all surfaces meets AA`() {
        for (bg in listOf(AppColors.Light.surface, AppColors.Light.background, AppColors.Light.surfaceVariant)) {
            assertAA(AppColors.Light.textPrimary, bg, "textPrimary on $bg")
        }
    }

    @Test
    fun `light theme textSecondary on all surfaces meets AA`() {
        // textSecondary #5C5C5C: >= 6:1 sobre los 3 fondos claros.
        for (bg in listOf(AppColors.Light.surface, AppColors.Light.background, AppColors.Light.surfaceVariant)) {
            assertAA(AppColors.Light.textSecondary, bg, "textSecondary on $bg")
        }
    }

    @Test
    fun `light theme textTertiary meets AA on all surfaces after fix`() {
        for (bg in listOf(AppColors.Light.surface, AppColors.Light.background, AppColors.Light.surfaceVariant)) {
            assertAA(AppColors.Light.textTertiary, bg, "textTertiary on $bg")
        }
    }

    @Test
    fun `dark theme textSecondary and textTertiary meet AA on all surfaces`() {
        for (bg in listOf(AppColors.Dark.surface, AppColors.Dark.background, AppColors.Dark.surfaceVariant)) {
            assertAA(AppColors.Dark.textSecondary, bg, "textSecondary on $bg (dark)")
            assertAA(AppColors.Dark.textTertiary, bg, "textTertiary on $bg (dark)")
        }
    }

    @Test
    fun `light theme accessibility palette contrasts meet AA on bg colors`() {
        assertAA(AccessibilityColors.Light.veryEasy, AccessibilityColors.Light.veryEasyBg, "veryEasy on veryEasyBg")
        assertAA(AccessibilityColors.Light.easy, AccessibilityColors.Light.easyBg, "easy on easyBg")
        assertAA(AccessibilityColors.Light.moderate, AccessibilityColors.Light.moderateBg, "moderate on moderateBg")
        assertAA(AccessibilityColors.Light.difficult, AccessibilityColors.Light.difficultBg, "difficult on difficultBg")
        assertAA(AccessibilityColors.Light.noData, AccessibilityColors.Light.noDataBg, "noData on noDataBg")
    }

    @Test
    fun `dark theme textPrimary on all surfaces meets AA`() {
        for (bg in listOf(AppColors.Dark.surface, AppColors.Dark.background, AppColors.Dark.surfaceVariant)) {
            assertAA(AppColors.Dark.textPrimary, bg, "textPrimary on $bg (dark)")
        }
    }

    @Test
    fun `dark theme accessibility palette contrasts meet AA`() {
        assertAA(AccessibilityColors.Dark.veryEasy, AccessibilityColors.Dark.veryEasyBg, "veryEasy on veryEasyBg (dark)")
        assertAA(AccessibilityColors.Dark.easy, AccessibilityColors.Dark.easyBg, "easy on easyBg (dark)")
        assertAA(AccessibilityColors.Dark.moderate, AccessibilityColors.Dark.moderateBg, "moderate on moderateBg (dark)")
        assertAA(AccessibilityColors.Dark.difficult, AccessibilityColors.Dark.difficultBg, "difficult on difficultBg (dark)")
        assertAA(AccessibilityColors.Dark.noData, AccessibilityColors.Dark.noDataBg, "noData on noDataBg (dark)")
    }

    @Test
    fun `light theme accent and status colors meet AA as text on light surfaces`() {
        val accents = listOf(
            "primary" to AppColors.Light.primary,
            "secondary" to AppColors.Light.secondary,
            "success" to AppColors.Light.success,
            "warning" to AppColors.Light.warning,
            "error" to AppColors.Light.error,
        )
        for ((name, color) in accents) {
            assertAA(color, "#FFFFFF", "$name on surface")
            assertAA(color, "#FBF9FE", "$name on background")
        }
    }

    @Test
    fun `dark theme accent and status colors meet AA as text on dark surface`() {
        val accents = listOf(
            "primary" to AppColors.Dark.primary,
            "secondary" to AppColors.Dark.secondary,
            "success" to AppColors.Dark.success,
            "warning" to AppColors.Dark.warning,
            "error" to AppColors.Dark.error,
        )
        for ((name, color) in accents) {
            assertAA(color, "#1E1E1E", "$name on surface (dark)")
            assertAA(color, "#121212", "$name on background (dark)")
        }
    }

    @Test
    fun `light theme purple primary and variant meet AA as text and onPrimary on primary`() {
        for (bg in listOf("#FFFFFF", "#FBF9FE", "#F3EEFB")) {
            assertAA(AppColors.Light.primary, bg, "primary on $bg")
            assertAA(AppColors.Light.primaryVariant, bg, "primaryVariant on $bg")
        }
        assertAA(AppColors.Light.onPrimary, AppColors.Light.primary, "onPrimary on primary")
    }

    @Test
    fun `dark theme purple primary and variant meet AA as text and onPrimary on primary`() {
        for (bg in listOf("#1E1E1E", "#121212", "#2B2636")) {
            assertAA(AppColors.Dark.primary, bg, "primary on $bg (dark)")
            assertAA(AppColors.Dark.primaryVariant, bg, "primaryVariant on $bg (dark)")
        }
        assertAA(AppColors.Dark.onPrimary, AppColors.Dark.primary, "onPrimary on primary (dark)")
    }

    @Test
    fun `light and dark access grey meet AA on their backgrounds and surfaces`() {
        assertAA(AppColors.Light.accessGrey, AppColors.Light.accessGreyBg, "accessGrey on accessGreyBg")
        for (bg in listOf(AppColors.Light.surface, AppColors.Light.background, AppColors.Light.surfaceVariant)) {
            assertAA(AppColors.Light.accessGrey, bg, "accessGrey on $bg")
        }
        assertAA(AppColors.Dark.accessGrey, AppColors.Dark.accessGreyBg, "accessGrey on accessGreyBg (dark)")
        for (bg in listOf(AppColors.Dark.surface, AppColors.Dark.background, AppColors.Dark.surfaceVariant)) {
            assertAA(AppColors.Dark.accessGrey, bg, "accessGrey on $bg (dark)")
        }
    }

    @Test
    fun `texts and links meet AA on header, tint and soft state backgrounds`() {
        for ((theme, c) in listOf("light" to LightAccessPathColors, "dark" to DarkAccessPathColors)) {
            val backgrounds = listOf(
                "header" to c.header,
                "tint" to c.tint,
                "stateGreenBg" to c.stateGreenBg,
                "stateYellowBg" to c.stateYellowBg,
                "stateRedBg" to c.stateRedBg,
                "stateGreyBg" to c.stateGreyBg
            )
            for ((name, bg) in backgrounds) {
                assertAA(c.textPrimary, bg, "textPrimary on $name ($theme)")
                assertAA(c.textSecondary, bg, "textSecondary on $name ($theme)")
                assertAA(c.primary, bg, "primary on $name ($theme)")
            }
        }
    }

    @Test
    fun `contrast ratio helper returns expected values for known pairs`() {
        assertTrue(kotlin.math.abs(ratio("#FFFFFF", "#000000") - 21.0) < 0.1)
        assertTrue(kotlin.math.abs(ratio("#000000", "#FFFFFF") - 21.0) < 0.1)
        assertTrue(kotlin.math.abs(ratio("#FFFFFF", "#FFFFFF") - 1.0) < 0.01)
    }
}