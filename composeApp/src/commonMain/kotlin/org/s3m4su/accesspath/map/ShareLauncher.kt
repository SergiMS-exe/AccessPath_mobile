package org.s3m4su.accesspath.map

/**
 * Abre el selector de compartir/guardar del sistema con un texto (usado para la
 * exportacion de datos en JSON). El usuario decide donde guardarlo.
 */
expect fun shareText(title: String, text: String)
