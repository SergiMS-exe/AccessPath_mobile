package org.s3m4su.accesspath.data.legal

/**
 * Version de los textos legales. Debe coincidir con LEGAL_VERSION de la web.
 * BORRADOR: pendiente de revision legal. Subirla cada vez que cambien los textos.
 */
const val LEGAL_VERSION = "2026-12-28-borrador"

/** Rutas legales publicadas en la web (mismo dominio que la API). */
object LegalLinks {
    const val PRIVACY = "/legal/privacidad"
    const val TERMS = "/legal/terminos"
    const val LEGAL_NOTICE = "/legal/aviso-legal"
    const val LOCAL_STORAGE = "/legal/almacenamiento-local"
    const val CONTENT_RULES = "/legal/normas-de-contenido"
    const val ACCESSIBILITY = "/legal/accesibilidad"
    const val DELETE_ACCOUNT = "/eliminar-cuenta"
    const val FORGOT_PASSWORD = "/recuperar-contrasena"
}

/** Atribuciones exigidas por las licencias de los datos y mapas. */
val DATA_ATTRIBUTIONS: List<String> = listOf(
    "Lugares: © Overture Maps Foundation (CDLA Permissive 2.0 y licencias de sus fuentes).",
    "Mapa: © colaboradores de OpenStreetMap (ODbL).",
    "Teselas y estilo: OpenFreeMap y OpenMapTiles."
)
