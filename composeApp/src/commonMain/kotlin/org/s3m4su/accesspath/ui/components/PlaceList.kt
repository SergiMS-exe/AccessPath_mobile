package org.s3m4su.accesspath.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.api.FitDto
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/**
 * Listado de sitios reutilizable (sitios guardados, sitios cercanos, etc.).
 *
 * Centraliza los estados de carga, error y vacio y la fila visual de cada
 * sitio (icono de categoria, nombre, direccion y semaforo de accesibilidad).
 * Las pantallas que lo usan solo anaden su cabecera y, si lo necesitan, un
 * [trailing] por fila (corazon de guardado, distancia, etc.).
 */
@Composable
fun PlaceList(
    places: List<Place>,
    onPlaceClick: (Place) -> Unit,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    error: String? = null,
    onRetry: (() -> Unit)? = null,
    emptyIcon: ImageVector = Icons.Filled.Place,
    emptyTitle: String = "No hay sitios",
    emptyMessage: String = "",
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    trailing: (@Composable (Place) -> Unit)? = null,
    /** "Apto para mi" por lugar (opcional; se muestra como chip bajo el semaforo). */
    fitForPlace: ((Place) -> FitDto?)? = null,
    // Paginacion / scroll infinito opcional. Si [onLoadMore] no es null, al
    // llegar a [loadMoreThreshold] (porcentaje del total de items visibles) se
    // pide la siguiente pagina.
    listState: LazyListState = rememberLazyListState(),
    onLoadMore: (() -> Unit)? = null,
    loadingMore: Boolean = false,
    endReached: Boolean = false,
    loadMoreThreshold: Float = 0.7f
) {
    val colors = AccessPathTheme.colors
    val hasPlaces = places.isNotEmpty()
    val showInitialSkeleton = rememberDelayedLoading(loading && !hasPlaces)
    val showLoadMoreSkeleton = rememberDelayedLoading(
        loadingMore,
        delayMillis = 150L,
        minVisibleMillis = 300L
    )

    if (onLoadMore != null) {
        val shouldLoadMore by remember(listState, loadMoreThreshold, places.size) {
            derivedStateOf {
                val info = listState.layoutInfo
                val total = info.totalItemsCount
                if (total == 0) return@derivedStateOf false
                val lastVisible = info.visibleItemsInfo.lastOrNull()?.index
                    ?: return@derivedStateOf false
                val thresholdIndex = ((total - 1) * loadMoreThreshold.coerceIn(0f, 1f)).toInt()
                lastVisible >= thresholdIndex
            }
        }
        LaunchedEffect(shouldLoadMore, loadingMore, endReached, error) {
            if (shouldLoadMore && !loadingMore && !endReached && error == null) {
                onLoadMore()
            }
        }
    }

    when {
        (loading && !hasPlaces) || showInitialSkeleton -> PlaceListLoading(
            showSkeleton = showInitialSkeleton,
            modifier = modifier
        )

        error != null && !hasPlaces -> PlaceListError(
            modifier = modifier,
            message = error,
            onRetry = onRetry
        )

        !hasPlaces -> PlaceListEmpty(
            modifier = modifier,
            icon = emptyIcon,
            title = emptyTitle,
            message = emptyMessage
        )

        else -> Column(modifier = modifier.fillMaxSize()) {
            // Error puntual (p.ej. al quitar un sitio o al fallar la siguiente
            // pagina): se muestra sobre la lista sin perder los sitios ya
            // cargados y ofrece reintentar.
            if (error != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.error,
                        modifier = Modifier.weight(1f)
                    )
                    if (onRetry != null) {
                        TextButton(onClick = onRetry) {
                            Text("Reintentar", color = colors.primary)
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(places, key = { it.id }) { place ->
                    PlaceListRow(
                        place = place,
                        onClick = { onPlaceClick(place) },
                        trailing = trailing,
                        fit = fitForPlace?.invoke(place)
                    )
                }
                if (onLoadMore != null && (loadingMore || showLoadMoreSkeleton)) {
                    item(key = "__nearby_loading_more__") {
                        SkeletonLayout(
                            show = showLoadMoreSkeleton,
                            loadingLabel = "Cargando mas sitios",
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            PlaceListRowSkeleton()
                        }
                    }
                } else if (onLoadMore != null && endReached) {
                    item(key = "__nearby_end__") {
                        Text(
                            text = "No hay mas sitios cercanos",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textTertiary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Fila de un sitio: icono de categoria, nombre, direccion y semaforo de
 * accesibilidad con el estado global del lugar. [trailing] permite anadir una
 * accion o dato a la derecha (corazon de guardado, distancia, etc.).
 */
@Composable
fun PlaceListRow(
    place: Place,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable (Place) -> Unit)? = null,
    fit: FitDto? = null
) {
    val colors = AccessPathTheme.colors

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(
                    start = 12.dp,
                    end = if (trailing != null) 8.dp else 16.dp,
                    top = 14.dp,
                    bottom = 14.dp
                ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.primary.copy(alpha = 0.10f)
            ) {
                Icon(
                    imageVector = place.category.getIcon(),
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier
                        .padding(10.dp)
                        .size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = place.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (place.address.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = place.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                AccessibilityStateChip(state = place.overallState)
                FitBadge(
                    fit = fit,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            trailing?.invoke(place)
        }
    }
}

/**
 * Estado de carga: filas skeleton con la misma silueta que [PlaceListRow]
 * (tile de categoria, nombre, direccion y chip de estado). El numero de filas
 * es fijo y cabe en el area visible de un movil sin desplazar nada al llegar
 * los datos.
 */
@Composable
private fun PlaceListLoading(
    showSkeleton: Boolean,
    modifier: Modifier = Modifier
) {
    SkeletonLayout(
        show = showSkeleton,
        loadingLabel = "Cargando sitios",
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            repeat(4) {
                PlaceListRowSkeleton()
            }
        }
    }
}

@Composable
private fun PlaceListRowSkeleton() {
    val colors = AccessPathTheme.colors

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SkeletonBlock(
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(12.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SkeletonBlock(modifier = Modifier.fillMaxWidth(0.65f).height(16.dp))
                SkeletonBlock(modifier = Modifier.fillMaxWidth(0.9f).height(12.dp))
                SkeletonBlock(
                    modifier = Modifier.width(92.dp).height(26.dp),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }
    }
}

/** Estado vacio: no es un error, el tono es el mismo que el resto de la app. */
@Composable
private fun PlaceListEmpty(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size(48.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary,
            textAlign = TextAlign.Center
        )
        if (message.isNotEmpty()) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** Estado de error: mensaje del backend y boton para reintentar la carga. */
@Composable
private fun PlaceListError(
    message: String,
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.error,
            textAlign = TextAlign.Center
        )
        if (onRetry != null) {
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
            ) {
                Text(text = "Reintentar", fontWeight = FontWeight.Medium)
            }
        }
    }
}
