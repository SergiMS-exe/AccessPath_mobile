package org.s3m4su.accesspath.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * El menu lateral se quedo en navegacion basica: el perfil de accesibilidad y
 * el modo oscuro/claro se movieron a la pantalla de Configuracion.
 */
class DrawerMenuItemTest {

    @Test
    fun `el menu lateral expone inicio, guardados, valoraciones y configuracion`() {
        assertEquals(
            listOf(
                DrawerMenuItem.HOME,
                DrawerMenuItem.SAVED_PLACES,
                DrawerMenuItem.MY_REVIEWS,
                DrawerMenuItem.SETTINGS
            ),
            DrawerMenuItem.entries
        )
    }

    @Test
    fun `el menu lateral ya no incluye el perfil de accesibilidad`() {
        assertFalse(DrawerMenuItem.entries.any { it.name == "ACCESSIBILITY_PROFILE" })
    }

    @Test
    fun `configuracion sigue siendo un item del menu`() {
        assertTrue(DrawerMenuItem.entries.contains(DrawerMenuItem.SETTINGS))
    }
}
