package org.s3m4su.accesspath.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import org.s3m4su.accesspath.ui.PlatformBackHandler
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

// =============================================================================
// FOTOS
// =============================================================================

/**
 * Hueco de una foto: se usa mientras carga o si falla la imagen real. [seed]
 * alterna entre los dos tonos suaves del tema para distinguir fotos vecinas.
 */
@Composable
fun PhotoPlaceholder(
    seed: String,
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors
    val background = if (seed.hashCode() % 2 == 0) colors.tint else colors.header

    Box(
        modifier = modifier.background(background),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.Image,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(28.dp)
        )
    }
}

/** Foto de una galeria con su URL (miniatura opcional) y texto alternativo. */
data class GalleryPhoto(
    val url: String,
    val thumbUrl: String? = null,
    val contentDescription: String = "Foto del lugar"
)

/**
 * Imagen real remota con Coil (multiplataforma). Mientras carga o si falla se
 * muestra el fondo suave de [PhotoPlaceholder] para no dejar un
 * hueco vacio. El texto alternativo viaja siempre en [contentDescription].
 */
@Composable
fun RemotePhoto(
    url: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val colors = AccessPathTheme.colors
    var failed by remember(url) { mutableStateOf(false) }
    if (url.isBlank() || failed) {
        PhotoPlaceholder(seed = url, modifier = modifier)
        return
    }
    AsyncImage(
        model = url,
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier,
        placeholder = androidx.compose.ui.graphics.painter.ColorPainter(colors.tint),
        error = androidx.compose.ui.graphics.painter.ColorPainter(colors.tint),
        onError = { failed = true }
    )
}

/**
 * Fotos de la ficha en una fila de miniaturas: caben tres a lo ancho y se
 * desplaza si hay mas. Tocar una abre el visor via [onPhotoClick] (indice
 * dentro de [photos]). Con [onAddPhoto] se ofrece anadir una foto debajo; sin
 * fotos, ese boton es lo unico que se pinta.
 */
@Composable
fun PhotoGallery(
    photos: List<GalleryPhoto>,
    onPhotoClick: (Int) -> Unit,
    onAddPhoto: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (photos.isEmpty()) {
        if (onAddPhoto != null) {
            SecondaryButton(
                text = "Añadir una foto",
                onClick = onAddPhoto,
                modifier = modifier.fillMaxWidth(),
                icon = Icons.Filled.PhotoCamera
            )
        } else {
            Text(
                text = "Aún no hay fotos de este sitio.",
                style = MaterialTheme.typography.bodyLarge,
                color = AccessPathTheme.colors.textSecondary,
                modifier = modifier
            )
        }
        return
    }

    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val gap = 8.dp
            val thumbWidth = (maxWidth - gap * 2) / 3
            LazyRow(horizontalArrangement = Arrangement.spacedBy(gap)) {
                itemsIndexed(photos) { index, photo ->
                    RemotePhoto(
                        url = photo.thumbUrl ?: photo.url,
                        contentDescription = photo.contentDescription,
                        modifier = Modifier
                            .width(thumbWidth)
                            .height(96.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClickLabel = "Ampliar") { onPhotoClick(index) }
                    )
                }
            }
        }
        if (onAddPhoto != null) {
            LinkText(text = "Añadir foto", onClick = onAddPhoto)
        }
    }
}

/**
 * Visor de fotos a pantalla completa con paginacion horizontal. Se cierra con
 * el boton o con el gesto/boton de retroceso.
 */
@Composable
fun PhotoLightbox(
    photos: List<GalleryPhoto>,
    startIndex: Int,
    onClose: () -> Unit
) {
    PlatformBackHandler(enabled = true, onBack = onClose)

    val pagerState = rememberPagerState(
        initialPage = startIndex.coerceIn(0, (photos.size - 1).coerceAtLeast(0)),
        pageCount = { photos.size }
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.88f))
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 24.dp)
        ) { page ->
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                RemotePhoto(
                    url = photos[page].url,
                    contentDescription = photos[page].contentDescription,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.85f)
                        .clip(RoundedCornerShape(16.dp))
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Cerrar",
                    tint = Color.White
                )
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.7f)
            ) {
                Text(
                    text = "${pagerState.currentPage + 1} / ${photos.size}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}
