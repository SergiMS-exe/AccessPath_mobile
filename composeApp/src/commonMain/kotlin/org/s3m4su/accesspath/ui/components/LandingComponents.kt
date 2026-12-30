package org.s3m4su.accesspath.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.PlaceCategory
import org.s3m4su.accesspath.data.accessibility.AccessibilityState
import org.s3m4su.accesspath.data.accessibility.DimensionScore
import org.s3m4su.accesspath.data.accessibility.fitDisplayLabel
import org.s3m4su.accesspath.data.accessibility.fitResultState
import org.s3m4su.accesspath.data.accessibility.visibleCriteria
import org.s3m4su.accesspath.data.api.AutocompleteItemDto
import org.s3m4su.accesspath.data.api.FitDto
import org.s3m4su.accesspath.data.api.PlaceApi
import org.s3m4su.accesspath.ui.landing.PlaceFilter
import org.s3m4su.accesspath.ui.landing.applyFilter
import org.s3m4su.accesspath.ui.theme.AccessPathTheme
import kotlin.math.roundToInt
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Buscador: menu o lupa, campo, limpiar y "Filtros". Debajo se despliegan las
 * sugerencias (sitios cargados y catalogo externo).
 */
@OptIn(ExperimentalUuidApi::class)
@Composable
fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onMenuClick: () -> Unit,
    filter: PlaceFilter,
    onCategoriesChange: (Set<PlaceCategory>) -> Unit,
    onStatesChange: (Set<AccessibilityState>) -> Unit,
    onCriterionToggle: (String) -> Unit = {},
    onIncludePartialChange: (Boolean) -> Unit = {},
    onConfirmedOnlyChange: (Boolean) -> Unit = {},
    onOnlyFitChange: (Boolean) -> Unit = {},
    onClearFilters: () -> Unit,
    places: List<Place>,
    onPlaceSelected: (Place) -> Unit,
    onPlaceAdded: (Place) -> Unit,
    onActiveChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    /** false cuando la pantalla ya tiene el menu en su cabecera: sale la lupa. */
    showMenu: Boolean = true,
    /** Ofrece "Estado general del sitio" en los filtros (solo en el mapa). */
    showStates: Boolean = true,
    fitByPlaceId: Map<Long, FitDto> = emptyMap(),
    /** Los sitios se estan cargando: el recuento aun no vale. */
    placesLoading: Boolean = false,
    /** Quedan paginas por pedir: el recuento es un minimo. */
    morePlaces: Boolean = false,
    outerPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
) {
    val colors = AccessPathTheme.colors
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    var showFilters by remember { mutableStateOf(false) }
    var isActive by remember { mutableStateOf(false) }
    var catalogMode by remember { mutableStateOf(false) }
    var catalogSuggestions by remember { mutableStateOf<List<AutocompleteItemDto>>(emptyList()) }
    var isCatalogSearching by remember { mutableStateOf(false) }
    var isImporting by remember { mutableStateOf(false) }
    var catalogError by remember { mutableStateOf<String?>(null) }
    var sessionToken by remember { mutableStateOf(Uuid.random().toString()) }

    val showDropdown = isActive && query.isNotEmpty()

    val filteredPlaces = remember(places, query) {
        if (query.isBlank()) emptyList()
        else places.filter {
            it.name.contains(query, ignoreCase = true) ||
            it.address.contains(query, ignoreCase = true)
        }.take(5)
    }

    LaunchedEffect(query, catalogMode) {
        if (!catalogMode || query.length < 3) {
            catalogSuggestions = emptyList()
            return@LaunchedEffect
        }
        delay(300)
        isCatalogSearching = true
        catalogError = null
        PlaceApi.search(query, sessionToken)
            .onSuccess { catalogSuggestions = it }
            .onFailure { catalogError = "Error al buscar. Intenta de nuevo." }
        isCatalogSearching = false
    }

    fun dismiss() {
        focusManager.clearFocus()
        isActive = false
        catalogMode = false
        catalogSuggestions = emptyList()
        catalogError = null
    }

    val fitAvailable = remember(fitByPlaceId) {
        fitByPlaceId.values.any { it.available && it.result != null }
    }
    val resultCount = remember(places, filter, fitByPlaceId) {
        places.applyFilter(filter, fitByPlaceId).size
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(outerPadding),
        shape = RoundedCornerShape(10.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.lineStrong)
    ) {
        Column {
            // --- Fila de busqueda ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (catalogMode) {
                    IconButton(
                        onClick = {
                            catalogMode = false
                            catalogSuggestions = emptyList()
                            catalogError = null
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = colors.iconTint
                        )
                    }
                } else if (showMenu) {
                    IconButton(onClick = onMenuClick, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Abrir menú",
                            tint = colors.iconTint
                        )
                    }
                } else {
                    Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = colors.textSecondary
                        )
                    }
                }

                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.primary),
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = "Buscar un sitio" }
                        .onFocusChanged { state ->
                            if (state.isFocused) {
                                isActive = true
                                onActiveChange(true)
                            } else {
                                scope.launch {
                                    delay(100)
                                    isActive = false
                                    onActiveChange(false)
                                    catalogMode = false
                                    catalogSuggestions = emptyList()
                                }
                            }
                        },
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .padding(start = 4.dp, end = 8.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "Buscar un sitio",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clearAndSetSemantics {}
                                )
                            }
                            innerTextField()
                        }
                    }
                )

                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            onQueryChange("")
                            dismiss()
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Borrar la búsqueda",
                            tint = colors.iconTint
                        )
                    }
                }

                if (!catalogMode) {
                    FiltersButton(
                        activeCount = filter.activeCount,
                        // Mientras se escribe, el hueco es para el texto.
                        compact = isActive && query.isNotEmpty(),
                        onClick = {
                            focusManager.clearFocus()
                            isActive = false
                            onActiveChange(false)
                            catalogMode = false
                            catalogSuggestions = emptyList()
                            showFilters = true
                        }
                    )
                }
            }

            // --- Dropdown de resultados ---
            AnimatedVisibility(
                visible = showDropdown,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = colors.line)

                    if (catalogMode) {
                        when {
                            isImporting -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = colors.primary,
                                        strokeWidth = 2.dp
                                    )
                                    Text(
                                        text = "Añadiendo lugar...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                            isCatalogSearching -> {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = colors.primary,
                                        strokeWidth = 2.dp
                                    )
                                }
                            }
                            catalogError != null -> {
                                Text(
                                    text = catalogError!!,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                                )
                            }
                            catalogSuggestions.isNotEmpty() -> {
                                LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                                    items(catalogSuggestions) { item ->
                                        GoogleSuggestionRow(
                                            item = item,
                                            enabled = !isImporting,
                                            onClick = {
                                                scope.launch {
                                                    isImporting = true
                                                    catalogError = null
                                                    PlaceApi.importPlace(item.source, item.externalId, item.localPlaceId)
                                                        .onSuccess { place ->
                                                            onPlaceAdded(place)
                                                            dismiss()
                                                        }
                                                        .onFailure {
                                                            catalogError = when {
                                                                it.message?.contains("429") == true ->
                                                                    "Demasiadas peticiones. Espera un momento."
                                                                // Mensaje del backend (p.ej. sitio cerrado permanentemente).
                                                                !it.message.isNullOrBlank() && it is IllegalStateException ->
                                                                    it.message
                                                                else -> "Error al añadir el lugar"
                                                            }
                                                        }
                                                    isImporting = false
                                                }
                                            }
                                        )
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 20.dp),
                                            color = colors.line
                                        )
                                    }
                                }
                            }
                            query.length >= 3 -> {
                                Text(
                                    text = "No se encontraron resultados",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textTertiary,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                                )
                            }
                        }
                    } else {
                        // Resultados de AccessPath
                        if (filteredPlaces.isNotEmpty()) {
                            LazyColumn(modifier = Modifier.heightIn(max = 240.dp)) {
                                items(filteredPlaces) { place ->
                                    AccessPathPlaceRow(place = place) {
                                        dismiss()
                                        onPlaceSelected(place)
                                    }
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 20.dp),
                                        color = colors.line
                                    )
                                }
                            }
                        }

                        // Fila para buscar en el catalogo
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple()
                                ) { catalogMode = true }
                                .padding(horizontal = 20.dp, vertical = 13.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Buscar \"$query\" en el catálogo",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = colors.primary,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // --- Hoja de filtros ---
            PlaceFilterSheet(
                visible = showFilters,
                filter = filter,
                resultCount = if (placesLoading) null else resultCount,
                moreResults = morePlaces,
                fitAvailable = fitAvailable,
                showStates = showStates,
                onDismiss = { showFilters = false },
                onOnlyFitChange = onOnlyFitChange,
                onCriterionToggle = onCriterionToggle,
                onIncludePartialChange = onIncludePartialChange,
                onConfirmedOnlyChange = onConfirmedOnlyChange,
                onCategoriesChange = onCategoriesChange,
                onStatesChange = onStatesChange,
                onClearFilters = onClearFilters
            )
        }
    }
}

/** Boton "Filtros" del buscador, con cuantos hay puestos. */
@Composable
private fun FiltersButton(
    activeCount: Int,
    compact: Boolean,
    onClick: () -> Unit
) {
    val colors = AccessPathTheme.colors
    val description = when (activeCount) {
        0 -> "Filtros"
        1 -> "Filtros, 1 puesto"
        else -> "Filtros, $activeCount puestos"
    }
    val label = when {
        compact && activeCount > 0 -> "$activeCount"
        compact -> null
        activeCount > 0 -> "Filtros · $activeCount"
        else -> "Filtros"
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 50.dp)
            .widthIn(min = 48.dp)
            .padding(horizontal = 12.dp)
            .semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.FilterList,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(22.dp)
        )
        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.primary,
                maxLines = 1,
                modifier = Modifier.clearAndSetSemantics {}
            )
        }
    }
}

/**
 * Ficha breve del sitio elegido en el mapa: nombre, veredicto, estado por
 * dimension y las dos acciones. Se cierra tambien arrastrando hacia abajo.
 */
@Composable
fun PlaceBottomSheet(
    place: Place,
    onDismiss: () -> Unit,
    onDetailsClick: () -> Unit,
    onNavigateClick: () -> Unit,
    isSaved: Boolean = false,
    onToggleSaved: (() -> Unit)? = null,
    fit: FitDto? = null,
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors
    val offsetY = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val dismissThreshold = 180f
    val dismissOffset = 800f

    val fitLabel = fitDisplayLabel(fit)
    val fitState = fit?.takeIf { it.available }?.let { fitResultState(it.result) }
    val dimensionLines = remember(place.dimensions) { summaryDimensions(place.dimensions) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .offset { IntOffset(0, offsetY.value.roundToInt()) }
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { delta ->
                    scope.launch {
                        if (offsetY.value + delta >= 0f) {
                            offsetY.snapTo(offsetY.value + delta)
                        }
                    }
                },
                onDragStopped = {
                    scope.launch {
                        if (offsetY.value > dismissThreshold) {
                            offsetY.animateTo(
                                targetValue = dismissOffset,
                                animationSpec = tween(250)
                            )
                            onDismiss()
                        } else {
                            offsetY.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(250)
                            )
                        }
                    }
                }
            )
            .semantics { paneTitle = place.name },
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        color = colors.surface,
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // Solo desplaza si no cabe: si cabe, el gesto es el de cerrar.
                .verticalScroll(
                    state = scrollState,
                    enabled = scrollState.maxValue in 1 until Int.MAX_VALUE
                )
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 8.dp, end = 8.dp)
                ) {
                    Text(
                        text = place.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() }
                    )
                    val subtitle = placeSubtitle(place)
                    if (subtitle.isNotEmpty()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }

                // Solo se puede guardar un sitio importado (id numerico).
                if (onToggleSaved != null && place.id.toLongOrNull() != null) {
                    IconButton(onClick = onToggleSaved, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = if (isSaved) {
                                Icons.Filled.Bookmark
                            } else {
                                Icons.Outlined.BookmarkBorder
                            },
                            contentDescription = if (isSaved) {
                                "Quitar de sitios guardados"
                            } else {
                                "Guardar sitio"
                            },
                            tint = if (isSaved) colors.primary else colors.iconTint
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar ficha",
                        tint = colors.iconTint
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlacePin(state = fitState ?: place.overallState, width = 24.dp)
                Text(
                    text = fitLabel ?: place.overallState.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
            }

            if (dimensionLines.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    dimensionLines.forEach { (name, state) ->
                        DimensionLine(name = name, state = state)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PrimaryButton(
                    text = "Ver el sitio",
                    onClick = onDetailsClick,
                    modifier = Modifier.weight(1f)
                )
                SecondaryButton(
                    text = "Cómo llegar",
                    onClick = onNavigateClick,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/** "Museo, Calle Santa Ana, 1". El tipo "Otro" no dice nada y se omite. */
private fun placeSubtitle(place: Place): String = listOfNotNull(
    place.category.takeIf { it != PlaceCategory.OTHER }?.getDisplayName(),
    place.address.takeIf { it.isNotBlank() }
).joinToString(", ")

private const val MAX_DIMENSION_LINES = 4

/**
 * Dimensiones con datos para la ficha breve, como mucho cuatro. Si hay mas, se
 * quedan las que tienen pegas; el orden siempre es el del servidor.
 */
private fun summaryDimensions(
    dimensions: List<DimensionScore>
): List<Pair<String, AccessibilityState>> {
    val withData = dimensions
        .map { it.name to dimensionState(it) }
        .filter { it.second != AccessibilityState.NO_DATA }
    val chosen = withData.indices
        .sortedBy { index ->
            when (withData[index].second) {
                AccessibilityState.RED -> 0
                AccessibilityState.YELLOW -> 1
                else -> 2
            }
        }
        .take(MAX_DIMENSION_LINES)
        .sorted()
    return chosen.map { withData[it] }
}

/**
 * Peor criterio con datos. El mapa manda la dimension sin criterios: entonces
 * vale el estado que calcula el servidor.
 */
private fun dimensionState(dimension: DimensionScore): AccessibilityState {
    val states = visibleCriteria(dimension).map { it.state }
    return when {
        AccessibilityState.RED in states -> AccessibilityState.RED
        AccessibilityState.YELLOW in states -> AccessibilityState.YELLOW
        AccessibilityState.GREEN in states -> AccessibilityState.GREEN
        else -> dimension.state
    }
}

@Composable
private fun DimensionLine(name: String, state: AccessibilityState) {
    val colors = AccessPathTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textPrimary,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(state.markerColor())
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = state.label,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textPrimary
        )
    }
}

@Composable
fun MapControlButtons(
    onMyLocationClick: () -> Unit,
    onZoomInClick: () -> Unit,
    onZoomOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FloatingActionButton(
            onClick = onMyLocationClick,
            containerColor = colors.surface,
            contentColor = colors.primary,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = 4.dp,
                pressedElevation = 8.dp
            )
        ) {
            Icon(
                imageVector = Icons.Default.MyLocation,
                contentDescription = "Mi ubicación"
            )
        }

        // Grupo +/- con la misma silueta cuadrada y el mismo radio que el FAB
        // de arriba (56dp, RoundedCornerShape 28dp = circular). Antes los
        // IconButton tenian 48dp y el Surface esquinas de 28dp con botones
        // internos, lo que dejaba el conjunto visiblemente mas pequeno y
        // desalineado con el FAB de centrar. Se anade role=Button y
        // contentDescription en el Box para que TalkBack siga anunciando el
        // boton (perdemos la semantica que daba IconButton al cambiar a Box).
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = colors.surface,
            shadowElevation = 4.dp
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clickable(onClick = onZoomInClick)
                        .semantics { role = Role.Button },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Acercar mapa",
                        tint = colors.iconTint
                    )
                }
                HorizontalDivider(
                    modifier = Modifier
                        .width(40.dp)
                        .align(Alignment.CenterHorizontally),
                    color = colors.line
                )
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clickable(onClick = onZoomOutClick)
                        .semantics { role = Role.Button },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = "Alejar mapa",
                        tint = colors.iconTint
                    )
                }
            }
        }
    }
}


@Composable
private fun AccessPathPlaceRow(place: Place, onClick: () -> Unit) {
    val colors = AccessPathTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = place.category.getIcon(),
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = place.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary
            )
            if (place.address.isNotEmpty()) {
                Text(
                    text = place.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun GoogleSuggestionRow(
    item: AutocompleteItemDto,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = AccessPathTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Place,
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.mainText,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary
            )
            Text(
                text = item.secondaryText,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
    }
}

fun PlaceCategory.getIcon(): ImageVector = when (this) {
    PlaceCategory.RESTAURANT -> Icons.Default.Restaurant
    PlaceCategory.CAFE -> Icons.Default.LocalCafe
    PlaceCategory.HOTEL -> Icons.Default.Hotel
    PlaceCategory.MUSEUM -> Icons.Default.Museum
    PlaceCategory.THEATER -> Icons.Default.Theaters
    PlaceCategory.LIBRARY -> Icons.Default.LocalLibrary
    PlaceCategory.SHOP -> Icons.Default.Store
    PlaceCategory.MALL -> Icons.Default.ShoppingBag
    PlaceCategory.HOSPITAL -> Icons.Default.LocalHospital
    PlaceCategory.PHARMACY -> Icons.Default.LocalPharmacy
    PlaceCategory.PARK -> Icons.Default.Park
    PlaceCategory.TRANSPORT -> Icons.Default.DirectionsTransit
    PlaceCategory.OTHER -> Icons.Default.Place
}
