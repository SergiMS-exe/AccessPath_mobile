package org.s3m4su.accesspath.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.accessibility.fitLabelText
import org.s3m4su.accesspath.data.accessibility.fitResultState
import org.s3m4su.accesspath.data.api.FitDto
import org.s3m4su.accesspath.data.auth.AuthRepository
import org.s3m4su.accesspath.data.auth.AuthState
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
import org.s3m4su.accesspath.ui.components.PlacePin
import org.s3m4su.accesspath.ui.components.PrimaryButton
import org.s3m4su.accesspath.ui.components.SectionTitle
import org.s3m4su.accesspath.ui.components.SkeletonBlock
import org.s3m4su.accesspath.ui.components.SkeletonLayout
import org.s3m4su.accesspath.ui.components.rememberDelayedLoading
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/** Inicio: que buscamos para ti, sitios guardados y lo ultimo que has contado. */
@Composable
fun HomeScreen(
    onDrawerItemSelected: (DrawerMenuItem) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenPriorities: () -> Unit,
    onPlaceSelected: (Place) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors
    val viewModel: HomeViewModel = viewModel(key = "home") { HomeViewModel() }
    val state by viewModel.state.collectAsState()
    val reviews by MyReviewsStore.items.collectAsState()
    val authState by AuthRepository.state.collectAsState()
    val username = (authState as? AuthState.Authenticated)?.user?.username.orEmpty()

    LaunchedEffect(Unit) {
        viewModel.refresh()
        MyReviewsStore.refresh()
    }

    AppDrawer(
        selectedItem = DrawerMenuItem.EXPLORE,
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
                HeaderTitle(title = if (username.isBlank()) "Hola" else "Hola, $username")

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    ProfileBox(
                        needs = state.needs,
                        failed = state.profileFailed,
                        onOpenProfile = onOpenProfile,
                        onOpenPriorities = onOpenPriorities,
                        onRetry = { viewModel.loadProfile() }
                    )

                    PrimaryButton(
                        text = "Abrir el mapa",
                        onClick = { onDrawerItemSelected(DrawerMenuItem.EXPLORE) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    SavedSection(
                        state = state,
                        onSeeAll = { onDrawerItemSelected(DrawerMenuItem.SAVED_PLACES) },
                        onRetry = { viewModel.loadSaved() },
                        onPlaceSelected = onPlaceSelected
                    )

                    ReviewsSection(
                        reviews = reviews.take(3),
                        onSeeAll = { onDrawerItemSelected(DrawerMenuItem.MY_REVIEWS) },
                        onReviewSelected = { onPlaceSelected(it.toPlace()) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileBox(
    needs: List<String>?,
    failed: Boolean,
    onOpenProfile: () -> Unit,
    onOpenPriorities: () -> Unit,
    onRetry: () -> Unit
) {
    val colors = AccessPathTheme.colors
    val showSkeleton = rememberDelayedLoading(needs == null && !failed)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.tint, RoundedCornerShape(14.dp))
            .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        when {
            needs != null -> SectionTitle(text = needSummary(needs))

            failed -> Text(
                text = "No hemos podido cargar tu perfil",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )

            else -> SkeletonLayout(
                show = showSkeleton,
                loadingLabel = "Cargando tu perfil",
                modifier = Modifier.fillMaxWidth()
            ) {
                SkeletonBlock(modifier = Modifier.fillMaxWidth(0.9f).height(54.dp))
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            if (failed) {
                LinkText(text = "Reintentar", onClick = onRetry)
            }
            LinkText(text = "Cambiar mi perfil", onClick = onOpenProfile)
            LinkText(text = "Ajustar prioridades", onClick = onOpenPriorities)
        }
    }
}

@Composable
private fun SavedSection(
    state: HomeUiState,
    onSeeAll: () -> Unit,
    onRetry: () -> Unit,
    onPlaceSelected: (Place) -> Unit
) {
    val colors = AccessPathTheme.colors
    val showSkeleton = rememberDelayedLoading(state.savedLoading && state.saved.isEmpty())

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(
            title = "Sitios guardados",
            linkText = "Ver todos",
            linkDescription = "Ver todos los sitios guardados",
            onLinkClick = onSeeAll.takeIf { state.saved.isNotEmpty() }
        )
        when {
            state.saved.isNotEmpty() -> GroupCard {
                state.saved.forEachIndexed { index, place ->
                    if (index > 0) HorizontalDivider(color = colors.line)
                    SavedRow(
                        place = place,
                        fit = place.id.toLongOrNull()?.let { state.fitByPlaceId[it] },
                        onClick = { onPlaceSelected(place) }
                    )
                }
            }

            state.savedLoading -> SkeletonLayout(
                show = showSkeleton,
                loadingLabel = "Cargando sitios guardados",
                modifier = Modifier.fillMaxWidth()
            ) {
                SkeletonBlock(
                    modifier = Modifier.fillMaxWidth().height(144.dp),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            state.savedError != null -> Column {
                Text(
                    text = state.savedError,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
                LinkText(text = "Reintentar", onClick = onRetry)
            }

            else -> EmptyText("Todavía no has guardado ningún sitio.")
        }
    }
}

@Composable
private fun ReviewsSection(
    reviews: List<RecentReview>,
    onSeeAll: () -> Unit,
    onReviewSelected: (RecentReview) -> Unit
) {
    val colors = AccessPathTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(
            title = "Lo que has contado",
            linkText = "Ver todo",
            linkDescription = "Ver todo lo que has contado",
            onLinkClick = onSeeAll.takeIf { reviews.isNotEmpty() }
        )
        if (reviews.isEmpty()) {
            EmptyText("Todavía no has contado nada.")
        } else {
            GroupCard {
                reviews.forEachIndexed { index, review ->
                    if (index > 0) HorizontalDivider(color = colors.line)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { onReviewSelected(review) }
                            .heightIn(min = 72.dp)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
                    ) {
                        RowName(review.name)
                        dayMonthEs(review.reviewedAt)?.let { date ->
                            Text(
                                text = date,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Titulo de seccion con su enlace a la lista completa (si hay algo que ver). */
@Composable
private fun SectionHeader(
    title: String,
    linkText: String,
    linkDescription: String,
    onLinkClick: (() -> Unit)?
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SectionTitle(text = title, modifier = Modifier.weight(1f))
        if (onLinkClick != null) {
            LinkText(
                text = linkText,
                onClick = onLinkClick,
                modifier = Modifier.semantics { contentDescription = linkDescription }
            )
        }
    }
}

@Composable
private fun SavedRow(place: Place, fit: FitDto?, onClick: () -> Unit) {
    val pinState = fit?.takeIf { it.available }?.result?.let { fitResultState(it) }
        ?: place.overallState
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 72.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PlacePin(state = pinState, width = 24.dp)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            RowName(place.name)
            Text(
                text = fitLabelText(fit) ?: place.overallState.label,
                style = MaterialTheme.typography.bodyMedium,
                color = AccessPathTheme.colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RowName(name: String) {
    Text(
        text = name,
        style = MaterialTheme.typography.titleMedium,
        color = AccessPathTheme.colors.textPrimary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun EmptyText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = AccessPathTheme.colors.textSecondary
    )
}
