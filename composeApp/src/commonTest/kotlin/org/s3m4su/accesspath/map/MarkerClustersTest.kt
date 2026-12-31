package org.s3m4su.accesspath.map

import org.s3m4su.accesspath.data.Place
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MarkerClustersTest {

    private fun place(id: String, latitude: Double, longitude: Double) =
        Place(id = id, name = id, address = "", latitude = latitude, longitude = longitude)

    private val oviedo = listOf(
        place("1", 43.3614, -5.8494),
        place("2", 43.3616, -5.8496),
        place("3", 43.3612, -5.8491)
    )
    private val gijon = place("4", 43.5322, -5.6611)

    private fun sizes(zoom: Float, selectedId: String? = null) =
        clusterPlaces(oviedo + gijon, zoom, selectedId).map { it.places.size }

    @Test
    fun alAlejarJuntaLosCercanos() {
        assertEquals(listOf(3, 1), sizes(11f))
        assertEquals(listOf(4), sizes(4f))
    }

    @Test
    fun conZoomAltoNoAgrupa() {
        assertEquals(listOf(1, 1, 1, 1), sizes(CLUSTER_MAX_ZOOM.toFloat()))
    }

    @Test
    fun elSitioElegidoNoSeAgrupa() {
        val clusters = clusterPlaces(oviedo, 11f, selectedId = "2")
        assertEquals(listOf(2, 1), clusters.map { it.places.size })
        assertEquals("2", clusters.last().places.single().id)
    }

    @Test
    fun alPulsarUnGrupoElZoomLoAbre() {
        val cluster = clusterPlaces(oviedo + gijon, 4f).single()
        val zoom = zoomToSplit(cluster, 4f)
        assertTrue(zoom > 4f && zoom <= CLUSTER_MAX_ZOOM)
        assertTrue(clusterPlaces(cluster.places, zoom).size > 1)
    }
}
