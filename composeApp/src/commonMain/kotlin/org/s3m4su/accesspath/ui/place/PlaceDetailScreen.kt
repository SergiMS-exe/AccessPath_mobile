package org.s3m4su.accesspath.ui.place

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.accessibility.AccessibilityState
import org.s3m4su.accesspath.data.accessibility.CriterionScore
import org.s3m4su.accesspath.data.accessibility.DimensionScore
import org.s3m4su.accesspath.data.accessibility.MyAnswer
import org.s3m4su.accesspath.data.accessibility.MySubmission
import org.s3m4su.accesspath.data.accessibility.PlaceSubmission
import org.s3m4su.accesspath.data.accessibility.blockingLines
import org.s3m4su.accesspath.data.accessibility.criterionAnswer
import org.s3m4su.accesspath.data.accessibility.criterionName
import org.s3m4su.accesspath.data.accessibility.fitDisplayLabel
import org.s3m4su.accesspath.data.accessibility.fitLines
import org.s3m4su.accesspath.data.accessibility.fitResultState
import org.s3m4su.accesspath.data.accessibility.sectionSummary
import org.s3m4su.accesspath.data.accessibility.sectionsToOpen
import org.s3m4su.accesspath.data.accessibility.visibleCriteria
import org.s3m4su.accesspath.data.api.FitDto
import org.s3m4su.accesspath.data.auth.AuthRepository
import org.s3m4su.accesspath.data.auth.AuthState
import org.s3m4su.accesspath.data.dayMonthEs
import org.s3m4su.accesspath.map.openInGoogleMaps
import org.s3m4su.accesspath.ui.components.GalleryPhoto
import org.s3m4su.accesspath.ui.components.GroupCard
import org.s3m4su.accesspath.ui.components.HeaderBar
import org.s3m4su.accesspath.ui.components.HeaderTitle
import org.s3m4su.accesspath.ui.components.LinkText
import org.s3m4su.accesspath.ui.components.PhotoGallery
import org.s3m4su.accesspath.ui.components.PhotoLightbox
import org.s3m4su.accesspath.ui.components.PlacePin
import org.s3m4su.accesspath.ui.components.PrimaryButton
import org.s3m4su.accesspath.ui.components.ReportBlockActions
import org.s3m4su.accesspath.ui.components.SectionTitle
import org.s3m4su.accesspath.ui.components.SkeletonBlock
import org.s3m4su.accesspath.ui.components.SkeletonLayout
import org.s3m4su.accesspath.ui.components.markerColor
import org.s3m4su.accesspath.ui.components.rememberDelayedLoading
import org.s3m4su.accesspath.ui.components.softBgColor
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/**
 * Ficha de un sitio. Orden: cabecera (nombre, direccion, como llegar), tarjeta
 * de accesibilidad con fondo segun el veredicto, "Contar mi experiencia",
 * fotos y comentarios. El desglose completo se abre a pantalla completa. Nada
 * de medias ni numeros globales.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaceDetailScreen(
    place: Place,
    onBack: () -> Unit,
    onContribute: (Place, ContributeEntry) -> Unit = { _, _ -> },
    onPlaceUpdated: ((Place) -> Unit)? = null,
    onOpenProfile: () -> Unit = {},
    onOpenPriorities: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors
    val viewModel: PlaceDetailViewModel = viewModel(key = "place-detail-${place.id}") { PlaceDetailViewModel() }
    val state by viewModel.state.collectAsState()
    val authState by AuthRepository.state.collectAsState()
    val hasSession = authState is AuthState.Authenticated
    val showSkeleton = rememberDelayedLoading(state.loading)

    // Recargar al entrar (tambien al volver de Contribute, para ver el semaforo actualizado).
    LaunchedEffect(place.id) {
        place.id.toLongOrNull()?.let { viewModel.load(it) }
    }

    var lightboxIndex by remember { mutableStateOf<Int?>(null) }
    var showAccessibilityDialog by remember { mutableStateOf(false) }

    val detail = state.detail
    // Propaga al padre el estado actualizado (para que el bottom sheet del
    // mapa no se quede con el semaforo antiguo al volver).
    LaunchedEffect(detail) {
        val d = detail ?: return@LaunchedEffect
        onPlaceUpdated?.invoke(
            place.copy(
                name = d.name,
                address = d.address.ifEmpty { place.address },
                description = d.description ?: place.description,
                dimensions = d.accessibility.dimensions,
                overallState = d.accessibility.overallState
            )
        )
    }
    val name = detail?.name?.takeIf { it.isNotBlank() } ?: place.name
    val address = detail?.address?.takeIf { it.isNotBlank() } ?: place.address
    val dimensions = detail?.accessibility?.dimensions ?: place.dimensions
    val galleryPhotos = remember(detail) {
        detail?.submissions.orEmpty().flatMap { submission ->
            submission.photos.map { photo ->
                GalleryPhoto(
                    url = photo.url,
                    thumbUrl = photo.thumbUrl,
                    contentDescription = photo.altText(submission.authorName)
                )
            }
        }
    }
    val openPhoto: (String) -> Unit = { url ->
        val target = galleryPhotos.indexOfFirst { it.url == url }
        if (target >= 0) lightboxIndex = target
    }

    // Valoracion propia entregada por el servidor (my_submission): nunca se
    // deduce de la lista publica ni por nombre de usuario.
    val mySubmission: MySubmission? = detail?.mySubmission

    // Avisos breves: direccion copiada, denuncia enviada, fallo al guardar.
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val notify: (String) -> Unit = { text ->
        coroutineScope.launch { snackbarHostState.showSnackbar(text) }
    }

    LaunchedEffect(state.savedError) {
        val message = state.savedError ?: return@LaunchedEffect
        notify(message)
        viewModel.clearSavedError()
    }

    Box(modifier = modifier.fillMaxSize().background(colors.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            HeaderBar(
                onBack = onBack,
                actions = {
                    val saved = state.isSaved
                    if (hasSession && saved != null) {
                        SaveToggle(saved = saved, onToggle = viewModel::toggleSaved)
                    }
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                HeaderTitle(title = name) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (address.isNotBlank()) {
                            Text(
                                text = address,
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textSecondary,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                        }
                        LinkText(
                            text = "Cómo llegar",
                            onClick = {
                                openInGoogleMaps(place.latitude, place.longitude, name, address)
                            }
                        )
                        if (address.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(address))
                                    notify("Dirección copiada")
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "Copiar dirección",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 22.dp)
                ) {
                    state.error?.let { error ->
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.error,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive }
                        )
                        LinkText(
                            text = "Reintentar",
                            onClick = { place.id.toLongOrNull()?.let(viewModel::load) }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    AccessibilityCard(
                        dimensions = dimensions,
                        fit = state.fit,
                        hasSession = hasSession,
                        loading = state.loading,
                        showSkeleton = showSkeleton,
                        onOpenDetail = { showAccessibilityDialog = true },
                        onOpenProfile = onOpenProfile
                    )

                    (detail?.description ?: place.description)?.takeIf { it.isNotBlank() }?.let { description ->
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = description,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // La experiencia es la unica puerta de escritura.
                    PrimaryButton(
                        text = if (mySubmission != null) "Editar mi experiencia" else "Contar mi experiencia",
                        onClick = { onContribute(place, ContributeEntry.Rating) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = mySubmission != null || !state.loading
                    )
                    dayMonthEs(mySubmission?.createdAt)?.let { date ->
                        Text(
                            text = "Publicada el $date",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }

                    // Sin detalle no se sabe si hay fotos o comentarios: no se
                    // afirma que esten vacios.
                    if (detail != null || state.loading || showSkeleton) {
                        Spacer(modifier = Modifier.height(24.dp))
                        if (detail == null) {
                            SkeletonLayout(
                                show = showSkeleton,
                                loadingLabel = "Cargando fotos",
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    repeat(3) {
                                        SkeletonBlock(
                                            modifier = Modifier.weight(1f).height(96.dp),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            PhotoGallery(
                                photos = galleryPhotos,
                                onPhotoClick = { index -> lightboxIndex = index },
                                onAddPhoto = { onContribute(place, ContributeEntry.Photo) }
                            )
                        }

                        Spacer(modifier = Modifier.height(24.dp))
                        SectionTitle(text = "Comentarios")
                        Spacer(modifier = Modifier.height(8.dp))

                        val submissions = detail?.submissions.orEmpty()
                        if (state.loading || showSkeleton) {
                            SkeletonLayout(
                                show = showSkeleton,
                                loadingLabel = "Cargando comentarios",
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(28.dp)
                                ) {
                                    repeat(2) { CommentSkeleton() }
                                }
                            }
                        } else if (submissions.isEmpty()) {
                            Text(
                                text = "Aún no hay comentarios.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textSecondary
                            )
                            LinkText(
                                text = "Escribir el primero",
                                onClick = { onContribute(place, ContributeEntry.Comment) }
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                submissions.forEach { submission ->
                                    CommentItem(
                                        submission = submission,
                                        onPhotoClick = openPhoto,
                                        onNotice = notify,
                                        onBlocked = { place.id.toLongOrNull()?.let(viewModel::load) }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                    ReportBlockActions(placeId = place.id.toLongOrNull())
                    Spacer(modifier = Modifier.navigationBarsPadding().height(24.dp))
                }
            }
        }

        // Visor de fotos a pantalla completa
        lightboxIndex?.let { index ->
            PhotoLightbox(
                photos = galleryPhotos,
                startIndex = index,
                onClose = { lightboxIndex = null }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .semantics { liveRegion = LiveRegionMode.Polite }
        )
    }

    if (showAccessibilityDialog) {
        val criterionPhotos = remember(detail) {
            detail?.submissions.orEmpty().flatMap { submission ->
                submission.photos.map { photo ->
                    CriterionPhoto(
                        url = photo.url,
                        label = photo.suggestedSlot,
                        contributionId = photo.contributionId
                    )
                }
            }
        }
        AccessibilityDetailDialog(
            dimensions = dimensions,
            fit = state.fit,
            photos = criterionPhotos,
            myAnswers = mySubmission?.answers.orEmpty(),
            onDismiss = { showAccessibilityDialog = false },
            onOpenPriorities = onOpenPriorities,
            onPhotoClick = { url ->
                val target = galleryPhotos.indexOfFirst { it.url == url }
                if (target >= 0) {
                    showAccessibilityDialog = false
                    lightboxIndex = target
                }
            }
        )
    }
}

/** Boton de guardar en favoritos: se anuncia con su estado, no solo con el icono. */
@Composable
private fun SaveToggle(saved: Boolean, onToggle: () -> Unit) {
    val colors = AccessPathTheme.colors
    IconToggleButton(
        checked = saved,
        onCheckedChange = { onToggle() },
        modifier = Modifier
            .size(48.dp)
            .semantics { stateDescription = if (saved) "Guardado" else "No guardado" }
    ) {
        Icon(
            imageVector = if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
            contentDescription = "Guardar sitio",
            tint = if (saved) colors.primary else colors.iconTint
        )
    }
}

/**
 * Tarjeta unica de accesibilidad de la ficha: une el veredicto de "Apto para
 * mi" (si hay perfil) y el resumen del semaforo en una sola pieza. El fondo
 * suave acompana al veredicto; sin veredicto queda en surface con linea.
 */
@Composable
private fun AccessibilityCard(
    dimensions: List<DimensionScore>,
    fit: FitDto?,
    hasSession: Boolean,
    loading: Boolean,
    showSkeleton: Boolean,
    onOpenDetail: () -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors
    val hasAnyData = remember(dimensions) {
        dimensions.any { dimension ->
            visibleCriteria(dimension).any { it.state != AccessibilityState.NO_DATA }
        }
    }
    val fitAvailable = fit?.available == true
    val verdictState = if (fitAvailable && hasAnyData) fit?.result?.let { fitResultState(it) } else null
    val title = when {
        !hasAnyData -> "Aún no hay datos de accesibilidad"
        fitAvailable && fit?.result != null -> fitDisplayLabel(fit) ?: "Accesibilidad"
        else -> "Accesibilidad"
    }
    val lines = remember(dimensions, fit, hasAnyData) {
        when {
            !hasAnyData -> emptyList()
            fit != null && fit.available -> fitLines(fit, dimensions)
            else -> blockingLines(dimensions)
        }
    }
    val invite = if (hasSession && fit != null && !fit.available) {
        if (fit.reason == "no_consent") {
            "Si lo deseas, activa tu perfil de necesidades (opcional) para ver si este sitio encaja contigo."
        } else {
            "Elige tus necesidades en tu perfil para ver si este sitio encaja contigo."
        }
    } else {
        null
    }
    val isLoadingEmpty = (loading || showSkeleton) && dimensions.isEmpty()

    if (isLoadingEmpty) {
        AccessibilityCardSkeleton(showSkeleton = showSkeleton, modifier = modifier)
        return
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = verdictState?.softBgColor() ?: colors.surface,
        border = if (verdictState == null) BorderStroke(1.dp, colors.line) else null,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 8.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                verdictState?.let { verdict ->
                    PlacePin(state = verdict, width = 22.dp)
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f).semantics { heading() }
                )
            }

            if (lines.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    lines.forEach { line ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 7.dp)
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(line.state.markerColor())
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = line.state.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = line.text,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            if (invite != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = invite,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textSecondary
                )
                LinkText(text = "Ir a mi perfil de accesibilidad", onClick = onOpenProfile)
            }

            if (hasAnyData) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(
                            enabled = !loading,
                            role = Role.Button,
                            onClick = onOpenDetail
                        ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ver toda la accesibilidad",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (loading) colors.textSecondary else colors.primary,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = if (loading) colors.textSecondary else colors.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

/** Silueta de la tarjeta de accesibilidad mientras no hay nada que pintar. */
@Composable
private fun AccessibilityCardSkeleton(showSkeleton: Boolean, modifier: Modifier = Modifier) {
    GroupCard(modifier = modifier.fillMaxWidth()) {
        SkeletonLayout(
            show = showSkeleton,
            loadingLabel = "Cargando accesibilidad",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SkeletonBlock(modifier = Modifier.fillMaxWidth(0.6f).height(24.dp))
                repeat(2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SkeletonBlock(modifier = Modifier.size(12.dp), shape = CircleShape)
                        SkeletonBlock(modifier = Modifier.fillMaxWidth(0.7f).height(17.dp))
                    }
                }
            }
        }
    }
}

private data class CriterionPhoto(
    val url: String,
    val label: String?,
    val contributionId: Long?
)

private fun normalizePhotoLabel(raw: String?): String? = when (raw?.trim()?.lowercase()) {
    "entrada", "entrance" -> "entrada"
    "aseo", "toilet", "bathroom" -> "aseo"
    "rampa", "ramp" -> "rampa"
    "ascensor", "elevator", "lift" -> "ascensor"
    "interior", "indoor", "inside" -> "interior"
    "otra", "other", "bar" -> "otra"
    else -> null
}

private fun photoCriterionKey(raw: String?): String? = when (normalizePhotoLabel(raw)) {
    "entrada", "rampa" -> "acceso.entrada"
    "aseo" -> "aseos.existe"
    "ascensor" -> "movilidad_interior.ascensor"
    "interior" -> "movilidad_interior.circulacion"
    else -> null
}

private fun photosForCriterion(
    criterion: CriterionScore,
    photos: List<CriterionPhoto>,
    myAnswers: List<MyAnswer>
): List<CriterionPhoto> {
    val ownContributions = myAnswers
        .filter { it.criterionId == criterion.criterionId }
        .map { it.contributionId }
        .toSet()
    return photos.filter { photo ->
        if (photo.contributionId != null && photo.contributionId in ownContributions) {
            return@filter true
        }
        photoCriterionKey(photo.label) == criterion.key
    }
}

/**
 * Pantalla completa "Toda la accesibilidad": dimensiones en orden de la API,
 * secciones plegables que abren solas las que tienen una pega para la persona.
 */
@Composable
private fun AccessibilityDetailDialog(
    dimensions: List<DimensionScore>,
    fit: FitDto?,
    photos: List<CriterionPhoto>,
    myAnswers: List<MyAnswer>,
    onDismiss: () -> Unit,
    onOpenPriorities: () -> Unit,
    onPhotoClick: (String) -> Unit
) {
    val colors = AccessPathTheme.colors
    val visibleDimensions = remember(dimensions) {
        dimensions
            .map { dimension -> dimension.copy(criteria = visibleCriteria(dimension)) }
            .filter { it.criteria.isNotEmpty() }
    }
    var expanded by remember(dimensions, fit) {
        mutableStateOf(sectionsToOpen(fit, visibleDimensions))
    }
    val allOpen = visibleDimensions.isNotEmpty() &&
        visibleDimensions.all { it.dimensionId in expanded }

    val lastDataRaw = remember(dimensions, fit) {
        val dates = dimensions
            .flatMap { it.criteria }
            .mapNotNull { it.confidence.lastContributionAt }
        (dates + listOfNotNull(fit?.lastDataAt)).maxOrNull()
    }
    val lastDataText = remember(lastDataRaw) { dayMonthEs(lastDataRaw) }
    val footerText = if (lastDataText != null) {
        "Último dato: $lastDataText. Es orientativo, confírmalo con el sitio antes de ir."
    } else {
        "Es orientativo, confírmalo con el sitio antes de ir."
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = colors.surface,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Toda la accesibilidad",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f).semantics { heading() }
                    )
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, colors.lineStrong),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.surface,
                            contentColor = colors.textPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Cerrar",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                ) {
                    if (visibleDimensions.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Este sitio todavía no tiene datos de accesibilidad.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable(role = Role.Button) {
                                    expanded = if (allOpen) {
                                        emptySet()
                                    } else {
                                        visibleDimensions.map { it.dimensionId }.toSet()
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (allOpen) "Cerrar todo" else "Abrir todo",
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.primary,
                                textDecoration = TextDecoration.Underline
                            )
                        }
                        visibleDimensions.forEach { dimension ->
                            AccessibilitySection(
                                dimension = dimension,
                                expanded = dimension.dimensionId in expanded,
                                photos = photos,
                                myAnswers = myAnswers,
                                onToggle = {
                                    expanded = if (dimension.dimensionId in expanded) {
                                        expanded - dimension.dimensionId
                                    } else {
                                        expanded + dimension.dimensionId
                                    }
                                },
                                onPhotoClick = onPhotoClick
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = colors.line)
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = footerText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.Button) {
                                onDismiss()
                                onOpenPriorities()
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Cambiar mis prioridades",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.primary,
                            textDecoration = TextDecoration.Underline
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun AccessibilitySection(
    dimension: DimensionScore,
    expanded: Boolean,
    photos: List<CriterionPhoto>,
    myAnswers: List<MyAnswer>,
    onToggle: () -> Unit,
    onPhotoClick: (String) -> Unit
) {
    val colors = AccessPathTheme.colors
    val summary = remember(dimension) { sectionSummary(dimension) }
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = colors.line)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 76.dp)
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics(mergeDescendants = true) {
                    stateDescription = if (expanded) "abierta" else "cerrada"
                }
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = dimension.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(summary.state.markerColor())
                    )
                    Text(
                        text = summary.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(24.dp)
            )
        }
        if (expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                dimension.criteria.forEach { criterion ->
                    CriterionDetailRow(
                        criterion = criterion,
                        photos = photos,
                        myAnswers = myAnswers,
                        onPhotoClick = onPhotoClick
                    )
                }
            }
        }
    }
}

@Composable
private fun CriterionDetailRow(
    criterion: CriterionScore,
    photos: List<CriterionPhoto>,
    myAnswers: List<MyAnswer>,
    onPhotoClick: (String) -> Unit
) {
    val colors = AccessPathTheme.colors
    val name = criterionName(criterion)
    val answer = criterionAnswer(criterion)
    val stateLabel = criterion.state.label
    val rowDescription = if (answer != null) {
        "$name: $answer ($stateLabel)"
    } else {
        "$name: $stateLabel"
    }
    val matchingPhotos = remember(criterion.criterionId, criterion.key, photos, myAnswers) {
        photosForCriterion(criterion, photos, myAnswers)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics { contentDescription = rowDescription },
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary,
                modifier = Modifier.weight(1f)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = answer ?: stateLabel,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textPrimary,
                    textAlign = TextAlign.End
                )
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(criterion.state.markerColor())
                )
            }
        }
        if (criterion.conflict) {
            Text(
                text = "Opiniones divididas",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
            )
        }
        if (matchingPhotos.isNotEmpty()) {
            val count = matchingPhotos.size
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                TextButton(
                    onClick = { onPhotoClick(matchingPhotos.first().url) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = "Ver $count ${if (count == 1) "foto" else "fotos"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.primary,
                        textDecoration = TextDecoration.Underline
                    )
                }
            }
        }
    }
}

/** Comentario plano: nombre y fecha, menu de moderacion, texto y acceso a sus fotos. */
@Composable
private fun CommentItem(
    submission: PlaceSubmission,
    onPhotoClick: (String) -> Unit,
    onNotice: (String) -> Unit,
    onBlocked: () -> Unit
) {
    val colors = AccessPathTheme.colors
    val date = dayMonthEs(submission.createdAt)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = colors.textPrimary, fontWeight = FontWeight.SemiBold)) {
                        append(submission.authorName)
                    }
                    if (date != null) append(" $date")
                },
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary,
                modifier = Modifier.weight(1f)
            )
            ReportBlockActions(
                submissionId = submission.id,
                authorName = submission.authorName,
                hasComment = !submission.comment.isNullOrBlank(),
                photos = submission.photos,
                onBlocked = onBlocked,
                asMenu = true,
                onNotice = onNotice
            )
        }
        submission.comment?.takeIf { it.isNotBlank() }?.let { comment ->
            Text(
                text = comment,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary
            )
        }
        val firstPhoto = submission.photos.firstOrNull()
        if (firstPhoto != null) {
            val count = submission.photos.size
            LinkText(
                text = if (count == 1) "Ver su foto" else "Ver sus $count fotos",
                onClick = { onPhotoClick(firstPhoto.url) }
            )
        }
    }
}

/** Silueta de [CommentItem] mientras carga. */
@Composable
private fun CommentSkeleton() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SkeletonBlock(modifier = Modifier.width(190.dp).height(17.dp))
        SkeletonBlock(modifier = Modifier.fillMaxWidth().height(15.dp))
        SkeletonBlock(modifier = Modifier.fillMaxWidth(0.7f).height(15.dp))
    }
}
