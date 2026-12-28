package org.s3m4su.accesspath.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlin.math.abs
import org.s3m4su.accesspath.ui.PlatformBackHandler
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

// =============================================================================
// FOTOS
// =============================================================================

/**
 * Placeholder visual de una foto. Se usa como respaldo mientras carga o si
 * falla una imagen real: deriva un degradado deterministico a partir del
 * [seed] para que cada foto se vea distinta y reconocible.
 */
@Composable
fun PhotoPlaceholder(
    seed: String,
    modifier: Modifier = Modifier
) {
    val hash = abs(seed.hashCode())
    val hue = (hash % 360).toFloat()
    val top = Color.hsv(hue, 0.45f, if (AccessPathTheme.isDark) 0.40f else 0.78f)
    val bottom = Color.hsv((hue + 28f) % 360f, 0.55f, if (AccessPathTheme.isDark) 0.26f else 0.62f)

    Box(
        modifier = modifier.background(Brush.linearGradient(listOf(top, bottom))),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.Image,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.55f),
            modifier = Modifier.size(36.dp)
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
 * muestra el degradado deterministico de [PhotoPlaceholder] para no dejar un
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
        placeholder = androidx.compose.ui.graphics.painter.ColorPainter(colors.surfaceVariant),
        error = androidx.compose.ui.graphics.painter.ColorPainter(colors.surfaceVariant),
        onError = { failed = true }
    )
}

/**
 * Galeria de fotos del detalle: una foto principal grande y, debajo, un
 * carrusel horizontal con el resto de fotos. El ultimo elemento del carrusel
 * es siempre una tarjeta para anadir una foto (si se pasa [onAddPhoto]).
 * Tocar una foto abre el visor a pantalla completa via [onPhotoClick] (indice
 * dentro de [photos]). Si no hay fotos y se pasa [onAddPhoto], toda la zona
 * vacia es tocable para abrir la aportacion de foto.
 */
@Composable
fun PhotoGallery(
    photos: List<GalleryPhoto>,
    onPhotoClick: (Int) -> Unit,
    onAddPhoto: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors

    if (photos.isEmpty()) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .then(
                    if (onAddPhoto != null) {
                        Modifier.clickable(
                            onClickLabel = "Añadir una foto"
                        ) { onAddPhoto() }
                    } else {
                        Modifier
                    }
                ),
            shape = RoundedCornerShape(20.dp),
            color = colors.surfaceVariant
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Image,
                    contentDescription = null,
                    tint = colors.textTertiary,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = "Aún no hay fotos de este sitio",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textTertiary
                )
                if (onAddPhoto != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhotoCamera,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Toca para añadir una foto",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                            color = colors.primary
                        )
                    }
                }
            }
        }
        return
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Foto principal
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClickLabel = "Ampliar ${photos.first().contentDescription}") {
                    onPhotoClick(0)
                }
        ) {
            RemotePhoto(
                url = photos.first().thumbUrl ?: photos.first().url,
                contentDescription = photos.first().contentDescription,
                modifier = Modifier.fillMaxSize()
            )

            // Pildora con el total de fotos
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.7f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhotoCamera,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "${photos.size} foto${if (photos.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    )
                }
            }
        }

        // Carrusel horizontal con el resto de fotos y, al final, la tarjeta
        // para anadir una foto. Siempre presente aunque solo haya una foto.
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(photos.drop(1)) { index, photo ->
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClickLabel = "Ampliar ${photo.contentDescription}") {
                            onPhotoClick(index + 1)
                        }
                ) {
                    RemotePhoto(
                        url = photo.thumbUrl ?: photo.url,
                        contentDescription = photo.contentDescription,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            if (onAddPhoto != null) {
                item {
                    AddPhotoTile(onClick = onAddPhoto)
                }
            }
        }
    }
}

/** Ultima pieza del carrusel: acceso directo a anadir una foto al sitio. */
@Composable
private fun AddPhotoTile(onClick: () -> Unit) {
    val colors = AccessPathTheme.colors
    Column(
        modifier = Modifier
            .size(84.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceVariant)
            .border(1.dp, colors.primary.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .clickable(onClickLabel = "Añadir foto") { onClick() }
            .padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.PhotoCamera,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = "Añadir foto",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = colors.primary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.padding(top = 4.dp)
        )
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
