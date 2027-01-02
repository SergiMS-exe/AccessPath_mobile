package org.s3m4su.accesspath.ui.nearby

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.accessibility.AccessibilityState
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/** Orden de la lista. Con grupos por encaje, ordena dentro de cada grupo. */
enum class PlaceSort(val label: String) {
    DISTANCE("Más cercanos"),
    NAME("Nombre (A-Z)"),
    ACCESSIBILITY("Más accesibles")
}

/**
 * Ordena los sitios. Los que no tienen distancia van al final, y en los empates
 * manda la distancia. [stateOf] da el estado que ve la persona.
 */
fun List<Place>.sortedFor(
    sort: PlaceSort,
    distances: Map<String, Double>,
    stateOf: (Place) -> AccessibilityState = { it.overallState }
): List<Place> {
    val byDistance = compareBy<Place> { distances[it.id] ?: Double.MAX_VALUE }
    return when (sort) {
        PlaceSort.DISTANCE -> sortedWith(byDistance)
        PlaceSort.NAME -> sortedWith(compareBy<Place> { it.name.sortKey() }.then(byDistance))
        PlaceSort.ACCESSIBILITY -> sortedWith(
            compareBy<Place> { stateOf(it).rank() }.then(byDistance)
        )
    }
}

private fun AccessibilityState.rank(): Int = when (this) {
    AccessibilityState.GREEN -> 0
    AccessibilityState.YELLOW -> 1
    AccessibilityState.RED -> 2
    AccessibilityState.NO_DATA -> 3
}

/** Clave alfabetica sin distinguir mayusculas ni tildes (la n con virgulilla va tras la n). */
private fun String.sortKey(): String = lowercase()
    .replace('\u00e1', 'a')
    .replace('\u00e9', 'e')
    .replace('\u00ed', 'i')
    .replace('\u00f3', 'o')
    .replace('\u00fa', 'u')
    .replace('\u00fc', 'u')
    .replace("\u00f1", "n~")

/** Boton que muestra el orden actual y deja cambiarlo. */
@Composable
fun SortSelector(
    selected: PlaceSort,
    onSelected: (PlaceSort) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors
    var open by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        TextButton(onClick = { open = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(
                imageVector = Icons.Filled.SwapVert,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.padding(end = 8.dp)
            )
            Text("Ordenar: ${selected.label}", color = colors.primary)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            PlaceSort.entries.forEach { sort ->
                val isSelected = sort == selected
                DropdownMenuItem(
                    text = { Text(sort.label) },
                    onClick = {
                        open = false
                        onSelected(sort)
                    },
                    trailingIcon = if (isSelected) {
                        { Icon(Icons.Filled.Check, contentDescription = null) }
                    } else {
                        null
                    },
                    modifier = Modifier.semantics { this.selected = isSelected }
                )
            }
        }
    }
}
