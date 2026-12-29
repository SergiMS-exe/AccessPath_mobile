package org.s3m4su.accesspath.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.accessibility.fitLabelText
import org.s3m4su.accesspath.data.accessibility.fitResultState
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
    /** "Apto para mi" por lugar (opcional; da color al marcador y el texto). */
    fitForPlace: ((Place) -> FitDto?)? = null,
    /** Si es false, la segunda linea muestra el estado/fit en lugar de la direccion. */
    showAddress: Boolean = true,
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
                        fit = fitForPlace?.invoke(place),
                        showAddress = showAddress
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
 * Fila de un sitio como en la web: marcador (color segun fit o estado),
 * nombre, direccion o resultado y [trailing] opcional a la derecha (distancia,
 * quitar de guardados, etc.). El estado siempre acompana al color en texto.
 */
@Composable
fun PlaceListRow(
    place: Place,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable (Place) -> Unit)? = null,
    fit: FitDto? = null,
    showAddress: Boolean = true
) {
    val colors = AccessPathTheme.colors
    val pinState = fit?.takeIf { it.available }?.result?.let { fitResultState(it) }
        ?: place.overallState
    val stateText = fitLabelText(fit) ?: place.overallState.label

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 72.dp)
                .padding(
                    start = 16.dp,
                    end = if (trailing != null) 4.dp else 16.dp,
                    top = 12.dp,
                    bottom = 12.dp
                ),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlacePin(state = pinState, width = 24.dp)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = place.name,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 17.sp,
                        lineHeight = 22.sp
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (showAddress) {
                    Text(
                        text = place.address.ifBlank { "Dirección no disponible" },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 15.sp,
                            lineHeight = 20.sp
                        ),
                        color = colors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = stateText,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 15.sp,
                        lineHeight = 20.sp
                    ),
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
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
                modifier = Modifier.width(24.dp).height(35.dp),
                shape = RoundedCornerShape(12.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SkeletonBlock(modifier = Modifier.fillMaxWidth(0.65f).height(17.dp))
                SkeletonBlock(modifier = Modifier.fillMaxWidth(0.9f).height(15.dp))
                SkeletonBlock(modifier = Modifier.fillMaxWidth(0.55f).height(15.dp))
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
