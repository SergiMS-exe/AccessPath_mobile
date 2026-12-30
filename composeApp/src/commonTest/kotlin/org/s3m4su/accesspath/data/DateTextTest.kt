package org.s3m4su.accesspath.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DateTextTest {

    @Test
    fun `convierte fechas ISO en dia y mes`() {
        assertEquals("12 de diciembre", dayMonthEs("2026-12-12T10:00:00Z"))
        assertEquals("1 de enero", dayMonthEs("2026-01-01"))
        assertEquals("28 de septiembre", dayMonthEs(" 2026-09-28T23:59:59.123+02:00 "))
    }

    @Test
    fun `devuelve null si no hay fecha o no se entiende`() {
        assertNull(dayMonthEs(null))
        assertNull(dayMonthEs(""))
        assertNull(dayMonthEs("ayer"))
        assertNull(dayMonthEs("2026-13-01"))
        assertNull(dayMonthEs("2026-00-10"))
        assertNull(dayMonthEs("2026-10-00"))
    }
}
