package org.s3m4su.accesspath.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

// Selector de fotos pendiente de implementar en iOS (UIImagePickerController /
// PHPickerViewController). De momento el boton no lanza selector en iOS.
@Composable
actual fun rememberPhotoPickerLauncher(
    onPhotoPicked: (PickedPhoto?) -> Unit
): () -> Unit = { onPhotoPicked(null) }

@Composable
actual fun PickedPhotoThumbnail(
    base64: String,
    contentDescription: String,
    modifier: Modifier
) {
    val colors = AccessPathTheme.colors
    Box(
        modifier = modifier.background(colors.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.PhotoCamera,
            contentDescription = contentDescription,
            tint = colors.textSecondary
        )
    }
}
