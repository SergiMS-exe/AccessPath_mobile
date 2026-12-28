package org.s3m4su.accesspath.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.s3m4su.accesspath.data.PlaceCategory
import org.s3m4su.accesspath.data.accessibility.AccessibilityState
import org.s3m4su.accesspath.data.api.FormApi
import org.s3m4su.accesspath.data.api.PlaceFilters
import org.s3m4su.accesspath.ui.landing.PlaceFilter
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

private data class CatalogCriterion(val token: String, val label: String, val group: String)

/**
 * Hoja de filtros por criterio, categoria y semaforo. Los cambios se aplican
 * al instante sobre [PlaceFilter], que los traduce a [PlaceFilters] para que
 * el servidor los aplique en SQL.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaceFilterSheet(
    visible: Boolean,
    filter: PlaceFilter,
    resultCount: Int? = null,
    onDismiss: () -> Unit,
    onCriterionToggle: (String) -> Unit,
    onIncludePartialChange: (Boolean) -> Unit,
    onConfirmedOnlyChange: (Boolean) -> Unit,
    onCategoriesChange: (Set<PlaceCategory>) -> Unit,
    onStatesChange: (Set<AccessibilityState>) -> Unit,
    onClearFilters: () -> Unit
) {
    if (!visible) return
    val colors = AccessPathTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var catalog by remember { mutableStateOf<List<CatalogCriterion>>(emptyList()) }
    var catalogLoaded by remember { mutableStateOf(false) }
    var catalogLoading by remember { mutableStateOf(false) }
    var catalogError by remember { mutableStateOf<String?>(null) }
    var showMore by remember { mutableStateOf(false) }

    LaunchedEffect(showMore, visible) {
        if (!showMore || catalogLoaded || catalogLoading) return@LaunchedEffect
        catalogLoading = true
        catalogError = null
        FormApi.dimensions()
            .onSuccess { dimensions ->
                catalog = dimensions.flatMap { dim ->
                    dim.criteria.map { c -> CatalogCriterion(c.key, c.prompt, dim.name) }
                }
                catalogLoaded = true
                catalogLoading = false
            }
            .onFailure { err ->
                catalogLoading = false
                catalogError = err.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudieron cargar más filtros."
            }
    }

    val quickKeys = remember { PlaceFilters.QUICK.flatMap { it.second.split("|") }.toSet() }
    val extraCatalog = remember(catalog) { catalog.filter { it.token !in quickKeys } }
    val labelByToken = remember(catalog) {
        PlaceFilters.QUICK.associate { it.second to it.first } +
            catalog.associate { it.token to it.label }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Filtros de accesibilidad",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() }
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar filtros",
                        tint = colors.iconTint
                    )
                }
            }

            if (filter.activeCount > 0 || filter.query.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (resultCount != null) {
                        Text(
                            text = if (resultCount == 1) "1 sitio cumple los filtros"
                            else "$resultCount sitios cumplen los filtros",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    } else {
                        Text(
                            text = "${filter.activeCount} filtro${if (filter.activeCount == 1) "" else "s"} activo${if (filter.activeCount == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }
                    TextButton(
                        onClick = onClearFilters,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Limpiar todo", color = colors.primary)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filter.criteria.isNotEmpty()) {
                    Text(
                        text = "Filtros activos",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary
                    )
                    ActiveCriteriaChips(
                        criteria = filter.criteria,
                        labelByToken = labelByToken,
                        onRemove = onCriterionToggle
                    )
                }

                Text(
                    text = "Debe cumplirse (en verde)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Text(
                    text = "Un criterio sin datos nunca cumple el filtro.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textTertiary
                )
                PlaceFilters.QUICK.forEach { (label, token) ->
                    FilterCheckRow(
                        label = label,
                        hint = null,
                        checked = token in filter.criteria,
                        onCheckedChange = { onCriterionToggle(token) }
                    )
                }

                TextButton(
                    onClick = { showMore = !showMore },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = if (showMore) "Ocultar más filtros" else "Más filtros",
                        color = colors.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
                if (showMore) {
                    when {
                        catalogLoading -> Text(
                            text = "Cargando más filtros…",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textTertiary,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        )
                        catalogError != null -> Text(
                            text = catalogError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive }
                        )
                        else -> extraCatalog.forEach { item ->
                            FilterCheckRow(
                                label = item.label,
                                hint = item.group,
                                checked = item.token in filter.criteria,
                                onCheckedChange = { onCriterionToggle(item.token) }
                            )
                        }
                    }
                }

                Text(
                    text = "Categoría",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(top = 8.dp)
                )
                CategoryChips(
                    selected = filter.categories,
                    onChange = onCategoriesChange
                )

                Text(
                    text = "Estado de accesibilidad",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(top = 8.dp)
                )
                StateChips(
                    selected = filter.states,
                    onChange = onStatesChange
                )

                Spacer(modifier = Modifier.height(4.dp))
                FilterCheckRow(
                    label = "Incluir parciales (amarillo)",
                    hint = null,
                    checked = filter.includePartial,
                    onCheckedChange = onIncludePartialChange
                )
                FilterCheckRow(
                    label = "Solo datos confirmados (2 o más respuestas, de los últimos 12 meses)",
                    hint = null,
                    checked = filter.confirmedOnly,
                    onCheckedChange = onConfirmedOnlyChange
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
                    .heightIn(min = 56.dp),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
            ) {
                Text("Aplicar filtros", fontWeight = FontWeight.Medium)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveCriteriaChips(
    criteria: Set<String>,
    labelByToken: Map<String, String>,
    onRemove: (String) -> Unit
) {
    val colors = AccessPathTheme.colors
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        criteria.forEach { token ->
            FilterChip(
                selected = true,
                onClick = { onRemove(token) },
                label = { Text(labelByToken[token] ?: token) },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Quitar filtro",
                        modifier = Modifier.size(18.dp)
                    )
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics(mergeDescendants = true) {
                        stateDescription = "Filtro activo. Toca para quitarlo"
                    },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = colors.primary.copy(alpha = 0.15f),
                    selectedLabelColor = colors.primary,
                    selectedTrailingIconColor = colors.primary
                )
            )
        }
    }
}

@Composable
private fun FilterCheckRow(
    label: String,
    hint: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = AccessPathTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(vertical = 4.dp)
            .semantics(mergeDescendants = true) {
                stateDescription = if (checked) "Seleccionado" else "No seleccionado"
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary
            )
            if (!hint.isNullOrBlank()) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textTertiary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryChips(
    selected: Set<PlaceCategory>,
    onChange: (Set<PlaceCategory>) -> Unit
) {
    val colors = AccessPathTheme.colors
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        PlaceCategory.entries.forEach { category ->
            val isSelected = category in selected
            FilterChip(
                selected = isSelected,
                onClick = {
                    val next = selected.toMutableSet().apply {
                        if (isSelected) remove(category) else add(category)
                    }
                    onChange(next)
                },
                label = { Text(category.getDisplayName()) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics(mergeDescendants = true) {
                        stateDescription = if (isSelected) "Seleccionado" else "No seleccionado"
                    },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = colors.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StateChips(
    selected: Set<AccessibilityState>,
    onChange: (Set<AccessibilityState>) -> Unit
) {
    val colors = AccessPathTheme.colors
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        AccessibilityState.entries.forEach { state ->
            val isSelected = state in selected
            FilterChip(
                selected = isSelected,
                onClick = {
                    val next = selected.toMutableSet().apply {
                        if (isSelected) remove(state) else add(state)
                    }
                    onChange(next)
                },
                label = { Text(state.label) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics(mergeDescendants = true) {
                        stateDescription = if (isSelected) "Seleccionado" else "No seleccionado"
                    },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = state.getColor(),
                    selectedLabelColor = state.getOnColor()
                )
            )
        }
    }
}
