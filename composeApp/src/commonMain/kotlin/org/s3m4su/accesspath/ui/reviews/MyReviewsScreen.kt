package org.s3m4su.accesspath.ui.reviews

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.dayMonthEs
import org.s3m4su.accesspath.data.reviews.MyReviewsStore
import org.s3m4su.accesspath.data.reviews.RecentReview
import org.s3m4su.accesspath.data.reviews.toPlace
import org.s3m4su.accesspath.ui.components.AppDrawer
import org.s3m4su.accesspath.ui.components.DrawerMenuItem
import org.s3m4su.accesspath.ui.components.GroupCard
import org.s3m4su.accesspath.ui.components.HeaderBar
import org.s3m4su.accesspath.ui.components.HeaderTitle
import org.s3m4su.accesspath.ui.components.LinkText
import org.s3m4su.accesspath.ui.components.PrimaryButton
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/**
 * Mis valoraciones: sitios valorados desde este dispositivo. El backend no
 * lista las valoraciones propias, asi que sale del historial local.
 */
@Composable
fun MyReviewsScreen(
    onDrawerItemSelected: (DrawerMenuItem) -> Unit,
    onPlaceSelected: (Place) -> Unit,
    onEditReview: (Place) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors
    val reviews by MyReviewsStore.items.collectAsState()
    var confirmingClear by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { MyReviewsStore.refresh() }

    AppDrawer(
        selectedItem = DrawerMenuItem.MY_REVIEWS,
        onItemSelected = onDrawerItemSelected,
        modifier = modifier
    ) { openDrawer ->
        Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
            HeaderBar(onMenu = openDrawer)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
            ) {
                HeaderTitle(title = "Mis valoraciones")

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    if (reviews.isEmpty()) {
                        IntroText("Aún no has valorado ningún sitio desde este dispositivo.")
                        PrimaryButton(
                            text = "Abrir el mapa",
                            onClick = { onDrawerItemSelected(DrawerMenuItem.EXPLORE) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        IntroText("Si algo ha cambiado, edítalo: el dato vuelve a contar como reciente.")
                        GroupCard {
                            reviews.forEachIndexed { index, review ->
                                if (index > 0) HorizontalDivider(color = colors.line)
                                ReviewRow(
                                    review = review,
                                    onClick = { onPlaceSelected(review.toPlace()) },
                                    onEdit = { onEditReview(review.toPlace()) }
                                )
                            }
                        }
                        LinkText(
                            text = "Borrar el historial de este dispositivo",
                            onClick = { confirmingClear = true },
                            color = colors.error
                        )
                    }
                }
            }
        }
    }

    if (confirmingClear) {
        AlertDialog(
            onDismissRequest = { confirmingClear = false },
            title = { Text("¿Borrar el historial?") },
            text = {
                Text("Esta lista se vacía en este dispositivo. Lo que ya has contado sigue publicado.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingClear = false
                        MyReviewsStore.clear()
                    }
                ) {
                    Text("Borrar", color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingClear = false }) {
                    Text("Cancelar", color = colors.textPrimary)
                }
            }
        )
    }
}

@Composable
private fun IntroText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = AccessPathTheme.colors.textSecondary
    )
}

@Composable
private fun ReviewRow(
    review: RecentReview,
    onClick: () -> Unit,
    onEdit: () -> Unit
) {
    val colors = AccessPathTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 72.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = review.name,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            dayMonthEs(review.reviewedAt)?.let { date ->
                Text(
                    text = date,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        }
        LinkText(
            text = "Editar",
            onClick = onEdit,
            modifier = Modifier.semantics {
                contentDescription = "Editar lo que contaste de ${review.name}"
            }
        )
    }
}
