package org.s3m4su.accesspath.ui.nearby

import kotlin.test.Test
import kotlin.test.assertEquals

class NearbyDistanceFormatTest {

    @Test
    fun `distances below one kilometre are shown in metres`() {
        assertEquals("350 m", formatDistanceKm(0.35))
        assertEquals("999 m", formatDistanceKm(0.999))
        assertEquals("0 m", formatDistanceKm(0.0))
    }

    @Test
    fun `distances from one kilometre use kilometres with decimal comma`() {
        assertEquals("1,2 km", formatDistanceKm(1.2))
        assertEquals("2,5 km", formatDistanceKm(2.45))
        assertEquals("5 km", formatDistanceKm(5.0))
    }
}
