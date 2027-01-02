package org.s3m4su.accesspath.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.accessibility.AccessibilityState
import org.s3m4su.accesspath.data.accessibility.fitLabelText
import org.s3m4su.accesspath.data.accessibility.fitResultReason
import org.s3m4su.accesspath.data.accessibility.fitResultState
import org.s3m4su.accesspath.data.api.FitDto
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/** Grupos por resultado de "Apto para mi", en el orden en que se muestran. */
private val FitGroups: List<Pair<AccessibilityState, String>> = listOf(
    AccessibilityState.GREEN to "Encajan contigo",
    AccessibilityState.YELLOW to "Con salvedades",
    AccessibilityState.RED to "No encajan",
    AccessibilityState.NO_DATA to "Faltan datos"
)

private class PlaceGroup(
    val state: AccessibilityState,
    val title: String,
    val places: List<Place>
)

/** Estado del grupo de un lugar, o null si no hay resultado de fit para el. */
private fun fitGroupState(fit: FitDto?): AccessibilityState? =
    fit?.takeIf { it.available }?.let { fitResultState(it.result) }

/**
 * Listado de sitios reutilizable (sitios guardados, sitios cercanos, etc.).
 *
 * Centraliza los estados de carga, error y vacio y la fila visual de cada
 * sitio. Las filas van agrupadas en una sola tarjeta con separadores; con
 * [groupByFit] y resultados de fit, en un grupo plegable por resultado. Las
 * pantallas que lo usan solo anaden su cabecera y, si lo necesitan, un
 * [trailing] por fila (quitar de guardados, distancia, etc.).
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
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    trailing: (@Composable (Place) -> Unit)? = null,
    /** "Apto para mi" por lugar (opcional; da color al marcador y el texto). */
    fitForPlace: ((Place) -> FitDto?)? = null,
    /** Si es false, la segunda linea muestra el estado/fit en lugar de la direccion. */
    showAddress: Boolean = true,
    // Paginacion opcional. Si [onLoadMore] no es null, al llegar a
    // [loadMoreThreshold] (porcentaje del total de items visibles) se pide la
    // siguiente pagina; "Cargar mas" cubre los casos sin desplazamiento.
    listState: LazyListState = rememberLazyListState(),
    onLoadMore: (() -> Unit)? = null,
    loadingMore: Boolean = false,
    endReached: Boolean = false,
    loadMoreThreshold: Float = 0.7f,
    /** Separa las filas por resultado de fit cuando lo hay. */
    groupByFit: Boolean = false
) {
    val colors = AccessPathTheme.colors
    val hasPlaces = places.isNotEmpty()
    val showInitialSkeleton = rememberDelayedLoading(loading && !hasPlaces)
    val showLoadMoreSkeleton = rememberDelayedLoading(
        loadingMore,
        delayMillis = 150L,
        minVisibleMillis = 300L
    )

    // Abiertos: lo que le sirve a la persona. Lo demas empieza plegado.
    var openGroups by remember {
        mutableStateOf(setOf(AccessibilityState.GREEN, AccessibilityState.YELLOW))
    }
    val groups: List<PlaceGroup>? = if (
        groupByFit && places.any { fitGroupState(fitForPlace?.invoke(it)) != null }
    ) {
        // Sin resultado (recien anadido o sin calcular) cuenta como "Faltan datos".
        val byState = places.groupBy {
            fitGroupState(fitForPlace?.invoke(it)) ?: AccessibilityState.NO_DATA
        }
        FitGroups.mapNotNull { (state, title) ->
            byState[state]?.let { PlaceGroup(state, title, it) }
        }
    } else {
        null
    }

    if (onLoadMore != null) {
        // Items que debe tener la lista ahora: filas, cabeceras, pie y margen.
        val expectedItems = 2 + (groups?.sumOf { group ->
            1 + if (group.state in openGroups) group.places.size else 0
        } ?: places.size)
        // Items ya maquetados cuando se ve el final de una lista que desplaza;
        // 0 si no toca pedir nada.
        val itemsNearEnd by remember(listState, loadMoreThreshold) {
            derivedStateOf {
                val info = listState.layoutInfo
                val total = info.totalItemsCount
                val lastVisible = info.visibleItemsInfo.lastOrNull()?.index
                val scrolls = listState.canScrollForward || listState.canScrollBackward
                val thresholdIndex = ((total - 1) * loadMoreThreshold.coerceIn(0f, 1f)).toInt()
                if (scrolls && lastVisible != null && lastVisible >= thresholdIndex) total else 0
            }
        }
        // Una pagina por crecimiento: si la ultima cayo en grupos plegados o
        // la oculto un filtro, la lista no crece y no se encadenan peticiones.
        var itemsAtLastRequest by remember { mutableStateOf(0) }
        LaunchedEffect(loading, hasPlaces) {
            if (loading || !hasPlaces) itemsAtLastRequest = 0
        }
        LaunchedEffect(itemsNearEnd, expectedItems, loading, loadingMore, endReached, error) {
            if (hasPlaces && !loading && !loadingMore && !endReached && error == null &&
                // Si no coinciden, la maquetacion es de antes de llegar la pagina.
                itemsNearEnd == expectedItems && itemsNearEnd > itemsAtLastRequest
            ) {
                itemsAtLastRequest = itemsNearEnd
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
            message = emptyMessage,
            // Un filtro en cliente puede vaciar lo cargado aunque queden paginas.
            onLoadMore = onLoadMore?.takeIf { !endReached },
            loadingMore = loadingMore
        )

        else -> Column(modifier = modifier.fillMaxSize()) {
            // Error puntual (p.ej. al quitar un sitio o al fallar la siguiente
            // pagina): se muestra sobre la lista sin perder los sitios ya
            // cargados y ofrece reintentar.
            if (error != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.error,
                        modifier = Modifier.weight(1f)
                    )
                    if (onRetry != null) {
                        TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Reintentar", color = colors.primary)
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = contentPadding
            ) {
                if (groups == null) {
                    itemsIndexed(places, key = { _, place -> place.id }) { index, place ->
                        GroupedRow(
                            place = place,
                            isFirst = index == 0,
                            isLast = index == places.lastIndex,
                            corner = 14.dp,
                            onClick = { onPlaceClick(place) },
                            trailing = trailing,
                            fit = fitForPlace?.invoke(place),
                            showAddress = showAddress
                        )
                    }
                } else {
                    groups.forEachIndexed { groupIndex, group ->
                        fitGroup(
                            group = group,
                            isFirstGroup = groupIndex == 0,
                            expanded = group.state in openGroups,
                            onToggle = {
                                openGroups = if (group.state in openGroups) {
                                    openGroups - group.state
                                } else {
                                    openGroups + group.state
                                }
                            },
                            onPlaceClick = onPlaceClick,
                            trailing = trailing,
                            fitForPlace = fitForPlace,
                            showAddress = showAddress
                        )
                    }
                }

                if (onLoadMore != null) {
                    item(key = "__list_footer__") {
                        PlaceListFooter(
                            loadingMore = loadingMore || showLoadMoreSkeleton,
                            showSkeleton = showLoadMoreSkeleton,
                            endReached = endReached,
                            // Con error ya se ofrece "Reintentar" arriba.
                            onLoadMore = onLoadMore.takeIf { error == null }
                        )
                    }
                }
                item(key = "__list_bottom__") {
                    Spacer(modifier = Modifier.navigationBarsPadding())
                }
            }
        }
    }
}

/** Cabecera plegable y filas de un grupo. Cada fila es un item: se reciclan. */
private fun LazyListScope.fitGroup(
    group: PlaceGroup,
    isFirstGroup: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onPlaceClick: (Place) -> Unit,
    trailing: (@Composable (Place) -> Unit)?,
    fitForPlace: ((Place) -> FitDto?)?,
    showAddress: Boolean
) {
    item(key = "__group_${group.state.name}__") {
        FitGroupHeader(
            title = group.title,
            count = group.places.size,
            state = group.state,
            expanded = expanded,
            onToggle = onToggle,
            modifier = Modifier.padding(top = if (isFirstGroup) 0.dp else 14.dp)
        )
    }
    if (!expanded) return
    itemsIndexed(group.places, key = { _, place -> place.id }) { index, place ->
        val fit = fitForPlace?.invoke(place)
        val isLast = index == group.places.lastIndex
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(
                    if (isLast) {
                        RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp)
                    } else {
                        RoundedCornerShape(0.dp)
                    }
                )
                .background(group.state.softBgColor())
                .padding(start = 4.dp, end = 4.dp, bottom = if (isLast) 4.dp else 0.dp)
        ) {
            GroupedRow(
                place = place,
                isFirst = index == 0,
                isLast = isLast,
                corner = 11.dp,
                onClick = { onPlaceClick(place) },
                trailing = trailing,
                fit = fit,
                showAddress = showAddress,
                groupLabel = group.title,
                // El grupo ya dice el resultado: en la fila solo va el motivo.
                statusText = if (fitGroupState(fit) != null) {
                    fitResultReason(fit)
                } else {
                    place.overallState.label
                }
            )
        }
    }
}

@Composable
private fun FitGroupHeader(
    title: String,
    count: Int,
    state: AccessibilityState,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors
    val shape = if (expanded) {
        RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
    } else {
        RoundedCornerShape(14.dp)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(state.softBgColor())
            .clickable(role = Role.Button, onClick = onToggle)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) {
                heading()
                contentDescription = "$title, " + if (count == 1) "1 sitio" else "$count sitios"
                stateDescription = if (expanded) "Desplegado" else "Plegado"
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f, fill = false)
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textPrimary
        )
        Spacer(modifier = Modifier.weight(1f))
        Icon(
            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = null,
            tint = if (colors.isDark) colors.textPrimary else colors.textSecondary
        )
    }
}

/** Fila dentro de una tarjeta comun: redondea los extremos y pone separador. */
@Composable
private fun GroupedRow(
    place: Place,
    isFirst: Boolean,
    isLast: Boolean,
    corner: Dp,
    onClick: () -> Unit,
    trailing: (@Composable (Place) -> Unit)?,
    fit: FitDto?,
    showAddress: Boolean,
    statusText: String? = null,
    groupLabel: String? = null
) {
    val colors = AccessPathTheme.colors
    val top = if (isFirst) corner else 0.dp
    val bottom = if (isLast) corner else 0.dp
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(
                RoundedCornerShape(
                    topStart = top,
                    topEnd = top,
                    bottomStart = bottom,
                    bottomEnd = bottom
                )
            )
            .background(colors.surface)
    ) {
        if (!isFirst) HorizontalDivider(color = colors.line)
        PlaceListRow(
            place = place,
            onClick = onClick,
            trailing = trailing,
            fit = fit,
            showAddress = showAddress,
            statusText = statusText,
            groupLabel = groupLabel
        )
    }
}

/** Pie de la lista paginada: siempre un unico item, cambie lo que cambie. */
@Composable
private fun PlaceListFooter(
    loadingMore: Boolean,
    showSkeleton: Boolean,
    endReached: Boolean,
    onLoadMore: (() -> Unit)?
) {
    when {
        loadingMore -> SkeletonLayout(
            show = showSkeleton,
            loadingLabel = "Cargando más sitios",
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp)
        ) {
            PlaceListRowSkeleton(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(AccessPathTheme.colors.surface)
            )
        }

        endReached -> Text(
            text = "No hay más sitios cercanos",
            style = MaterialTheme.typography.bodyMedium,
            color = AccessPathTheme.colors.textTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp)
        )

        onLoadMore != null -> SecondaryButton(
            text = "Cargar más",
            onClick = onLoadMore,
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp)
        )
    }
}

/**
 * Fila de un sitio como en la web: marcador (color segun fit o estado),
 * nombre, direccion, motivo o estado y [trailing] opcional a la derecha. No
 * pinta fondo: lo pone la tarjeta que agrupa las filas.
 *
 * [statusText] sustituye al texto del estado; vacio, no se muestra.
 * [groupLabel] es el grupo de la fila: el lector de pantalla lo dice en cada
 * una, para no depender de haber pasado antes por la cabecera.
 */
@Composable
fun PlaceListRow(
    place: Place,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable (Place) -> Unit)? = null,
    fit: FitDto? = null,
    showAddress: Boolean = true,
    statusText: String? = null,
    groupLabel: String? = null
) {
    val colors = AccessPathTheme.colors
    val pinState = fitGroupState(fit) ?: place.overallState
    val stateText = statusText ?: fitLabelText(fit) ?: place.overallState.label

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { if (groupLabel != null) stateDescription = groupLabel }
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
        PlacePin(state = pinState, width = 22.dp)

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = place.name,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (showAddress && place.address.isNotBlank()) {
                Text(
                    text = place.address,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (stateText.isNotBlank()) {
                Text(
                    text = stateText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (showAddress) colors.textPrimary else colors.textSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        trailing?.invoke(place)
    }
}

/**
 * Estado de carga: una tarjeta con filas skeleton con la misma silueta que
 * [PlaceListRow]. El numero de filas es fijo y cabe en el area visible de un
 * movil sin desplazar nada al llegar los datos.
 */
@Composable
private fun PlaceListLoading(
    showSkeleton: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors
    SkeletonLayout(
        show = showSkeleton,
        loadingLabel = "Cargando sitios",
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surface)
        ) {
            repeat(4) { index ->
                if (index > 0) HorizontalDivider(color = colors.line)
                PlaceListRowSkeleton()
            }
        }
    }
}

@Composable
private fun PlaceListRowSkeleton(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SkeletonBlock(
            modifier = Modifier.width(22.dp).height(32.dp),
            shape = RoundedCornerShape(11.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SkeletonBlock(modifier = Modifier.fillMaxWidth(0.65f).height(18.dp))
            SkeletonBlock(modifier = Modifier.fillMaxWidth(0.9f).height(16.dp))
        }
    }
}

/** Estado vacio: no es un error, el tono es el mismo que el resto de la app. */
@Composable
private fun PlaceListEmpty(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    onLoadMore: (() -> Unit)? = null,
    loadingMore: Boolean = false
) {
    val colors = AccessPathTheme.colors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size(40.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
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
        if (onLoadMore != null) {
            SecondaryButton(
                text = if (loadingMore) "Cargando…" else "Cargar más",
                onClick = onLoadMore,
                enabled = !loadingMore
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
            .padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.error,
            textAlign = TextAlign.Center
        )
        if (onRetry != null) {
            SecondaryButton(text = "Reintentar", onClick = onRetry)
        }
    }
}
