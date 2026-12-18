package org.s3m4su.accesspath.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import org.s3m4su.accesspath.ui.theme.AccessPathTheme
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.max

private const val MAX_PHOTO_DIMENSION = 1600
private const val JPEG_QUALITY_FIRST = 82
// Limites espejo de los del backend (5 MiB decodificados): el picker lee como
// maximo 20 MiB de entrada, reduce dimensiones y comprime para no subir fotos
// gigantes ni agotar memoria.
private const val MAX_INPUT_PHOTO_BYTES = 20 * 1024 * 1024
private const val MAX_OUTPUT_PHOTO_BYTES = 4 * 1024 * 1024

@Composable
actual fun rememberPhotoPickerLauncher(
    onPhotoPicked: (PickedPhoto?) -> Unit
): () -> Unit {
    val context = LocalContext.current
    val currentCallback = rememberUpdatedState(onPhotoPicked)
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) {
            currentCallback.value(null)
        } else {
            val photo = runCatching { readPickedPhoto(context, uri) }.getOrNull()
            currentCallback.value(photo)
        }
    }
    return remember(launcher) {
        { launcher.launch("image/*") }
    }
}

private fun readAllBytesLimited(context: Context, uri: Uri): ByteArray {
    val input = context.contentResolver.openInputStream(uri)
        ?: error("No se pudo abrir la imagen")
    return input.use { stream ->
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = stream.read(buffer)
            if (read < 0) break
            total += read
            if (total > MAX_INPUT_PHOTO_BYTES) {
                error("La foto es demasiado grande")
            }
            out.write(buffer, 0, read)
        }
        out.toByteArray()
    }
}

private fun readPickedPhoto(context: Context, uri: Uri): PickedPhoto {
    val original = readAllBytesLimited(context, uri)
    if (original.isEmpty()) error("La imagen esta vacia")

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(original, 0, original.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        error("Formato de imagen no soportado")
    }
    var sampleSize = 1
    while (max(bounds.outWidth, bounds.outHeight) / sampleSize > MAX_PHOTO_DIMENSION) {
        sampleSize *= 2
    }

    val decoded = BitmapFactory.decodeByteArray(
        original,
        0,
        original.size,
        BitmapFactory.Options().apply { inSampleSize = sampleSize }
    ) ?: error("Formato de imagen no soportado")

    val orientation = runCatching {
        ExifInterface(ByteArrayInputStream(original)).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    val oriented = applyExifOrientation(decoded, orientation)
    if (oriented !== decoded) decoded.recycle()
    try {
        val bytes = compressToLimit(oriented)
        return PickedPhoto(
            base64 = Base64.encodeToString(bytes, Base64.NO_WRAP),
            sizeBytes = bytes.size
        )
    } finally {
        oriented.recycle()
    }
}

/** Aplica la orientacion EXIF para que la foto no se vea girada al subirla. */
private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.postRotate(90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.postRotate(270f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        else -> return bitmap
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}

/** Comprime en JPEG bajando calidad hasta entrar en el limite de salida. */
private fun compressToLimit(bitmap: Bitmap): ByteArray {
    for (quality in intArrayOf(JPEG_QUALITY_FIRST, 72, 62, 52, 42, 32)) {
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
        val bytes = output.toByteArray()
        if (bytes.size <= MAX_OUTPUT_PHOTO_BYTES) {
            return bytes
        }
    }
    error("La foto sigue siendo demasiado grande")
}

@Composable
actual fun PickedPhotoThumbnail(
    base64: String,
    contentDescription: String,
    modifier: Modifier
) {
    val colors = AccessPathTheme.colors
    val bitmap = remember(base64) {
        runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(colors.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.PhotoCamera,
                contentDescription = contentDescription,
                tint = colors.textSecondary,
                modifier = Modifier.fillMaxSize(0.5f)
            )
        }
    }
}
