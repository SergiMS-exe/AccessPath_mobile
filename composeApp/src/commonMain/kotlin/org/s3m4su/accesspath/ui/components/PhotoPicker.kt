package org.s3m4su.accesspath.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Foto elegida por el usuario, ya preparada en base64 para enviarla al backend. */
data class PickedPhoto(
    val base64: String,
    val sizeBytes: Int,
    val mimeType: String = "image/jpeg"
)

/**
 * Lanzador multiplataforma para elegir una foto de la galeria. Devuelve una
 * lambda que abre el selector; el resultado llega en [onPhotoPicked] (null si
 * el usuario cancela o no se puede leer la imagen).
 */
@Composable
expect fun rememberPhotoPickerLauncher(
    onPhotoPicked: (PickedPhoto?) -> Unit
): () -> Unit

/** Vista previa de la foto elegida (miniatura) dentro del formulario. */
@Composable
expect fun PickedPhotoThumbnail(
    base64: String,
    contentDescription: String,
    modifier: Modifier = Modifier
)

/** Tamano legible para mostrar junto a la foto adjunta. */
fun formatPhotoSize(sizeBytes: Int): String {
    if (sizeBytes < 1024) return "$sizeBytes B"
    val kb = sizeBytes / 1024
    if (kb < 1024) return "$kb KB"
    val tenths = (sizeBytes * 10) / (1024 * 1024)
    val whole = tenths / 10
    val decimal = tenths % 10
    return if (decimal == 0) "$whole MB" else "$whole,$decimal MB"
}
