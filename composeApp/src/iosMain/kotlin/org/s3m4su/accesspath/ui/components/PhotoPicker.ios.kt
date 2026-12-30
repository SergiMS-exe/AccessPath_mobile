@file:OptIn(
    kotlinx.cinterop.ExperimentalForeignApi::class,
    kotlin.io.encoding.ExperimentalEncodingApi::class
)

package org.s3m4su.accesspath.ui.components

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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlin.io.encoding.Base64
import kotlinx.cinterop.useContents
import org.jetbrains.skia.Image as SkiaImage
import org.s3m4su.accesspath.ui.theme.AccessPathTheme
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.Foundation.base64EncodedStringWithOptions
import platform.PhotosUI.PHPickerConfiguration
import platform.PhotosUI.PHPickerFilter
import platform.PhotosUI.PHPickerResult
import platform.PhotosUI.PHPickerViewController
import platform.PhotosUI.PHPickerViewControllerDelegateProtocol
import platform.UIKit.UIGraphicsBeginImageContextWithOptions
import platform.UIKit.UIGraphicsEndImageContext
import platform.UIKit.UIGraphicsGetImageFromCurrentImageContext

// Mismo lado mayor que Android y la web: una foto de iPhone de 12-48 MP sin
// reducir tarda mucho en subir por red movil y el servidor rechaza mas de 40 MP.
private const val MAX_PHOTO_DIMENSION = 1600.0
private const val MAX_OUTPUT_PHOTO_BYTES = 4 * 1024 * 1024

@Composable
actual fun rememberPhotoPickerLauncher(
    onPhotoPicked: (PickedPhoto?) -> Unit
): () -> Unit {
    val currentCallback = rememberUpdatedState(onPhotoPicked)
    val launcher = remember { IosPhotoPickerLauncher() }
    launcher.onPicked = { photo -> currentCallback.value(photo) }
    return remember(launcher) { { launcher.launch() } }
}

@Composable
actual fun PickedPhotoThumbnail(
    base64: String,
    contentDescription: String,
    modifier: Modifier
) {
    val colors = AccessPathTheme.colors
    val bitmap: ImageBitmap? = remember(base64) {
        runCatching {
            val bytes = Base64.decode(base64)
            SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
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

private class IosPhotoPickerLauncher {
    var onPicked: ((PickedPhoto?) -> Unit)? = null
    private var delegate: PhotoPickerDelegate? = null

    fun launch() {
        val root = topViewController()
        if (root == null) {
            onPicked?.invoke(null)
            return
        }
        val configuration = PHPickerConfiguration().apply {
            filter = PHPickerFilter.imagesFilter
            selectionLimit = 1
        }
        val picker = PHPickerViewController(configuration = configuration)
        val pickerDelegate = PhotoPickerDelegate { photo ->
            delegate = null
            onPicked?.invoke(photo)
        }
        delegate = pickerDelegate
        picker.delegate = pickerDelegate
        root.presentViewController(picker, animated = true, completion = null)
    }
}

private class PhotoPickerDelegate(
    private val onResult: (PickedPhoto?) -> Unit
) : platform.darwin.NSObject(), PHPickerViewControllerDelegateProtocol {

    override fun picker(picker: PHPickerViewController, didFinishPicking: List<*>) {
        picker.dismissViewControllerAnimated(true, completion = null)
        val result = didFinishPicking.firstOrNull() as? PHPickerResult
        val provider = result?.itemProvider
        val typeId = "public.image"
        if (provider == null || !provider.hasItemConformingToTypeIdentifier(typeId)) {
            finish(null)
            return
        }
        provider.loadDataRepresentationForTypeIdentifier(typeId) { data, _ ->
            val photo = data?.let { toPickedPhoto(it) }
            platform.darwin.dispatch_async(platform.darwin.dispatch_get_main_queue()) {
                finish(photo)
            }
        }
    }

    private fun finish(photo: PickedPhoto?) {
        onResult(photo)
    }
}

private fun toPickedPhoto(data: NSData): PickedPhoto? {
    val image = platform.UIKit.UIImage(data = data)?.let(::downscale) ?: return null
    var quality = 0.82
    var jpeg = platform.UIKit.UIImageJPEGRepresentation(image, quality)
    while (jpeg != null &&
        jpeg.length > MAX_OUTPUT_PHOTO_BYTES.toULong() &&
        quality > 0.35
    ) {
        quality -= 0.12
        jpeg = platform.UIKit.UIImageJPEGRepresentation(image, quality)
    }
    val bytes = jpeg ?: return null
    if (bytes.length == 0uL) return null
    return PickedPhoto(
        base64 = bytes.base64EncodedStringWithOptions(0uL),
        sizeBytes = bytes.length.toInt()
    )
}

/** Reduce la imagen a MAX_PHOTO_DIMENSION de lado mayor; si ya cabe, no la toca. */
private fun downscale(image: platform.UIKit.UIImage): platform.UIKit.UIImage {
    // size va en puntos: se multiplica por scale para obtener pixeles.
    val pixelWidth = image.size.useContents { this.width } * image.scale
    val pixelHeight = image.size.useContents { this.height } * image.scale
    val longest = maxOf(pixelWidth, pixelHeight)
    if (longest <= MAX_PHOTO_DIMENSION) return image
    val ratio = MAX_PHOTO_DIMENSION / longest
    val targetWidth = pixelWidth * ratio
    val targetHeight = pixelHeight * ratio
    // Escala 1.0: el lienzo mide exactamente esos pixeles, no los de la pantalla.
    UIGraphicsBeginImageContextWithOptions(CGSizeMake(targetWidth, targetHeight), true, 1.0)
    // drawInRect aplica la orientacion EXIF.
    image.drawInRect(CGRectMake(0.0, 0.0, targetWidth, targetHeight))
    val resized = UIGraphicsGetImageFromCurrentImageContext()
    UIGraphicsEndImageContext()
    return resized ?: image
}

private fun topViewController(): platform.UIKit.UIViewController? {
    var current = platform.UIKit.UIApplication.sharedApplication.keyWindow?.rootViewController
    while (current?.presentedViewController != null) {
        current = current.presentedViewController
    }
    return current
}
