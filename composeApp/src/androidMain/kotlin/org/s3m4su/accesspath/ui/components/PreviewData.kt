package org.s3m4su.accesspath.ui.components

import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.PlaceCategory
import org.s3m4su.accesspath.data.accessibility.AccessibilityState
import org.s3m4su.accesspath.data.accessibility.Confidence
import org.s3m4su.accesspath.data.accessibility.CriterionScore
import org.s3m4su.accesspath.data.accessibility.DimensionScore

// Datos de muestra compartidos por las previews de vistas y de componentes.
// `internal` para poder usarlos desde varios ficheros del mismo modulo.

private fun previewCriterion(
    id: Long,
    key: String,
    prompt: String,
    state: AccessibilityState,
    nYes: Int = 3,
    nNo: Int = 0
) = CriterionScore(
    criterionId = id,
    key = key,
    prompt = prompt,
    isBlocking = false,
    state = state,
    conflict = false,
    nYes = nYes,
    nNo = nNo,
    nUnsure = 1,
    qualityP50 = 4.0,
    confidence = Confidence(level = "medium", nDefined = nYes + nNo, nUnsure = 1)
)

private fun previewDimension(
    id: Long,
    key: String,
    name: String,
    state: AccessibilityState
) = DimensionScore(
    dimensionId = id,
    key = key,
    name = name,
    state = state,
    conflict = false,
    criteria = listOf(
        previewCriterion(id * 10 + 1, "$key.uno", "¿Criterio de ejemplo uno?", state),
        previewCriterion(id * 10 + 2, "$key.dos", "¿Criterio de ejemplo dos?", AccessibilityState.NO_DATA, nYes = 0)
    )
)

internal val previewPlaceCafe = Place(
    id = "1",
    name = "Café La Cúpula",
    address = "Calle del General Elorza, 56, Oviedo",
    latitude = 43.3669138,
    longitude = -5.8465834,
    category = PlaceCategory.CAFE,
    description = "Cafetería de barrio con terraza y entrada sin desnivel.",
    overallState = AccessibilityState.YELLOW,
    dimensions = listOf(
        previewDimension(1, "acceso", "Llegada y acceso", AccessibilityState.GREEN),
        previewDimension(2, "aseos", "Aseos adaptados", AccessibilityState.YELLOW)
    )
)

internal val previewPlaceMuseum = Place(
    id = "3",
    name = "Museo de Bellas Artes de Asturias",
    address = "Calle Santa Ana, 1, Oviedo",
    latitude = 43.36208234,
    longitude = -5.8442064,
    category = PlaceCategory.MUSEUM,
    description = "Museo de arte en el casco histórico con acceso a cota cero y ascensor a todas las plantas.",
    overallState = AccessibilityState.GREEN,
    dimensions = listOf(
        previewDimension(1, "acceso", "Llegada y acceso", AccessibilityState.GREEN),
        previewDimension(2, "aseos", "Aseos adaptados", AccessibilityState.GREEN),
        previewDimension(3, "sensorial_env", "Entorno sensorial", AccessibilityState.GREEN)
    )
)

internal val previewPlaceLibrary = Place(
    id = "5",
    name = "Biblioteca de Asturias Ramón Pérez de Ayala",
    address = "Plaza Daoíz y Velarde, 11, Oviedo",
    latitude = 43.35947498,
    longitude = -5.84664496,
    category = PlaceCategory.LIBRARY,
    description = "Sala de lectura accesible con puestos de altura regulable y lectores de pantalla.",
    overallState = AccessibilityState.GREEN,
    dimensions = listOf(
        previewDimension(1, "acceso", "Llegada y acceso", AccessibilityState.GREEN),
        previewDimension(4, "auditiva", "Comunicacion auditiva", AccessibilityState.GREEN)
    )
)

internal val previewPlaceDifficult = Place(
    id = "6",
    name = "Restaurante Sidrería El Ferroviario",
    address = "Calle La Gascona, 5, Oviedo",
    latitude = 43.36399675,
    longitude = -5.84414329,
    category = PlaceCategory.RESTAURANT,
    overallState = AccessibilityState.RED,
    dimensions = listOf(
        previewDimension(1, "acceso", "Llegada y acceso", AccessibilityState.RED)
    )
)

internal val previewPlaceNoData = Place(
    id = "99",
    name = "Farmacia Tamargo",
    address = "Avenida Hermanos Menéndez Pidal, 34, Oviedo",
    latitude = 43.3604688,
    longitude = -5.8587195,
    category = PlaceCategory.PHARMACY
)

internal val previewPlaces = listOf(
    previewPlaceCafe,
    previewPlaceMuseum,
    previewPlaceLibrary,
    previewPlaceDifficult,
    previewPlaceNoData
)

internal val previewUserContributor = UserProfile(
    name = "Ana Garcia",
    badge = "Colaboradora",
    contributorLevel = 3,
    reviewCount = 47
)

internal val previewUserBasic = UserProfile(
    name = "Carlos M.",
    contributorLevel = 1,
    reviewCount = 4
)

// --- Fotos (galeria) --------------------------------------------------------

internal val previewPhotos = listOf(
    GalleryPhoto("https://example.com/foto-1.jpg", contentDescription = "Foto de la entrada"),
    GalleryPhoto("https://example.com/foto-2.jpg", contentDescription = "Foto del aseo"),
    GalleryPhoto("https://example.com/foto-3.jpg", contentDescription = "Foto de la rampa"),
    GalleryPhoto("https://example.com/foto-4.jpg", contentDescription = "Foto del interior")
)
