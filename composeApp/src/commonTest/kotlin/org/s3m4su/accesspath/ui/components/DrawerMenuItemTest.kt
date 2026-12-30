package org.s3m4su.accesspath.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * El menu lateral solo lleva a pantallas: el perfil de accesibilidad y el modo
 * oscuro/claro viven en Configuracion.
 */
class DrawerMenuItemTest {

    @Test
    fun `el menu lateral expone sus seis destinos en orden`() {
        assertEquals(
            listOf(
                DrawerMenuItem.MAP,
                DrawerMenuItem.PLACES,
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
