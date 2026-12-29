package org.s3m4su.accesspath.ui.place

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import org.s3m4su.accesspath.map.MapViewWithMarkers
import org.s3m4su.accesspath.map.openInGoogleMaps
import org.s3m4su.accesspath.ui.components.GalleryPhoto
import org.s3m4su.accesspath.ui.components.PhotoGallery
import org.s3m4su.accesspath.ui.components.PhotoLightbox
import org.s3m4su.accesspath.ui.components.PlacePin
import org.s3m4su.accesspath.ui.components.RemotePhoto
import org.s3m4su.accesspath.ui.components.ReportBlockActions
import org.s3m4su.accesspath.ui.components.SkeletonBlock
import org.s3m4su.accesspath.ui.components.SkeletonLayout
import org.s3m4su.accesspath.ui.components.markerColor
import org.s3m4su.accesspath.ui.components.rememberDelayedLoading
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/**
 * Detalle de un lugar (consumo). En la ficha: tarjeta unica de accesibilidad
 * (veredicto de "Apto para mi" si hay perfil y lineas por estado) y acceso al
 * desglose completo a pantalla completa con secciones plegables. Debajo,
 * "Que cuenta la gente" ya visible sin scroll infinito. Nada de medias ni
 * numeros globales.
 */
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

    // Valoracion propia entregada por el servidor (my_submission): nunca se
    // deduce de la lista publica ni por nombre de usuario.
    val mySubmission: MySubmission? = detail?.mySubmission

    // Snackbar para confirmar "Direccion copiada" al tocar la direccion.
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    Box(modifier = modifier.fillMaxSize().background(colors.background)) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            // Cabecera con boton de volver
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = colors.iconTint
                    )
                }
                Text(
                    text = place.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
            ) {
                PhotoGallery(
                    photos = galleryPhotos,
                    onPhotoClick = { index -> lightboxIndex = index },
                    onAddPhoto = { onContribute(place, ContributeEntry.Photo) }
                )

                Spacer(modifier = Modifier.height(12.dp))

                // 1) Tarjeta unica de ubicacion: minimapa con el sitio centrado
                //    y la direccion debajo. Tocar la direccion la copia al
                //    portapapeles y muestra un Snackbar confirmando.
                LocationCard(
                    place = place,
                    address = detail?.address ?: place.address,
                    onAddressClick = {
                        clipboard.setText(AnnotatedString(detail?.address ?: place.address))
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Direccion copiada")
                        }
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                // 2) Tarjeta unica de accesibilidad: veredicto de "Apto para mi"
                //    (si hay perfil) y lineas del semaforo, con acceso al
                //    desglose completo a pantalla completa.
                AccessibilityCard(
                    dimensions = dimensions,
                    fit = state.fit,
                    hasSession = hasSession,
                    loading = state.loading,
                    showSkeleton = showSkeleton,
                    onOpenDetail = { showAccessibilityDialog = true },
                    onOpenProfile = onOpenProfile,
                    onContribute = { onContribute(place, ContributeEntry.Rating) }
                )

                // 3) Descripcion (si existe), tambien en su propia tarjeta.
                (detail?.description ?: place.description)?.takeIf { it.isNotBlank() }?.let { description ->
                    Spacer(modifier = Modifier.height(12.dp))
                    DescriptionCard(description = description)
                }

                Spacer(modifier = Modifier.height(16.dp))

                state.error?.let { error ->
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .padding(bottom = 8.dp)
                            .semantics { liveRegion = LiveRegionMode.Assertive }
                    )
                }

                // Acciones: la experiencia es la unica puerta de escritura.
                if (mySubmission != null) {
                    MyRatingBadge(
                        submission = mySubmission,
                        onOpen = { onContribute(place, ContributeEntry.Rating) }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onContribute(place, ContributeEntry.Rating) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(text = "Editar mi experiencia", fontWeight = FontWeight.Medium)
                        }
                    }
                } else {
                    Button(
                        onClick = { onContribute(place, ContributeEntry.Rating) },
                        enabled = !state.loading,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.RateReview,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(text = "Cuenta tu experiencia", fontWeight = FontWeight.Medium)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Que cuenta la gente — ahora visible sin atravesar el desglose.
                val submissions = detail?.submissions.orEmpty()
                SectionTitle(
                    text = if (submissions.isEmpty()) "Qué cuenta la gente"
                    else "Qué cuenta la gente (${submissions.size})"
                )
                Spacer(modifier = Modifier.height(12.dp))

                if (state.loading || showSkeleton) {
                    SkeletonLayout(
                        show = showSkeleton,
                        loadingLabel = "Cargando comentarios",
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SubmissionCardSkeleton(withPhotos = true)
                            SubmissionCardSkeleton(withPhotos = false)
                        }
                    }
                } else if (submissions.isEmpty()) {
                    EmptySubmissions(
                        onClick = { onContribute(place, ContributeEntry.Comment) }
                    )
                } else {
                    // Antes de los comentarios, pista clara de que se puede
                    // aportar un comentario propio (opcional).
                    AddCommentPromptCard(
                        onClick = { onContribute(place, ContributeEntry.Comment) }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        submissions.forEach { submission ->
                            SubmissionCard(
                                submission = submission,
                                onPhotoClick = { url ->
                                    val target = galleryPhotos.indexOfFirst { it.url == url }
                                    if (target >= 0) lightboxIndex = target
                                }
                            )
                            ReportBlockActions(
                                submissionId = submission.id,
                                authorName = submission.authorName,
                                hasComment = !submission.comment.isNullOrBlank(),
                                photos = submission.photos,
                                onBlocked = { place.id.toLongOrNull()?.let(viewModel::load) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                ReportBlockActions(
                    placeId = place.id.toLongOrNull(),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )

                Spacer(modifier = Modifier.height(32.dp))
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

        // Snackbar anclado abajo: usado por la direccion copiable para confirmar
        // que la accion se ha realizado.
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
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

/**
 * Tarjeta unica de ubicacion: minimapa con el sitio centrado y su marcador de
 * semaforo, y debajo la direccion copiable (el SnackbarHost del padre muestra
 * la confirmacion). El icono Copy aparece al final para reforzar la pista
 * visual sin contaminar la lectura normal.
 */
@Composable
private fun LocationCard(
    place: Place,
    address: String,
    onAddressClick: () -> Unit
) {
    val colors = AccessPathTheme.colors

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .background(colors.surfaceVariant)
            ) {
                MapViewWithMarkers(
                    modifier = Modifier.fillMaxSize(),
                    latitude = place.latitude,
                    longitude = place.longitude,
                    zoom = 16f,
                    places = listOf(place),
                    onPlaceClick = {},
                    onCameraIdle = null,
                    onMapClick = null
                )

                // Capa clicable sobre el minimapa: abre Google Maps en este sitio.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(onClickLabel = "Abrir en Google Maps") {
                            openInGoogleMaps(place.latitude, place.longitude, place.name, address)
                        },
                    contentAlignment = Alignment.BottomEnd
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Map,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Abrir en Google Maps",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onAddressClick() }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = address,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "Copiar direccion",
                    tint = colors.iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Tarjeta unica de accesibilidad de la ficha: une el veredicto de "Apto para
 * mi" (si hay perfil) y el resumen del semaforo en una sola pieza. Sin datos
 * avisa y ofrece contar la experiencia.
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
    onContribute: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors
    val hasAnyData = remember(dimensions) {
        dimensions.any { dimension ->
            visibleCriteria(dimension).any { it.state != AccessibilityState.NO_DATA }
        }
    }
    val fitAvailable = fit?.available == true
    val verdictState = if (fitAvailable) fit?.result?.let { fitResultState(it) } else null
    val title = if (fitAvailable && fit?.result != null) {
        fitDisplayLabel(fit) ?: "Accesibilidad"
    } else {
        "Accesibilidad"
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

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isLoadingEmpty) {
                SkeletonLayout(
                    show = showSkeleton,
                    loadingLabel = "Cargando accesibilidad",
                    modifier = Modifier.fillMaxWidth()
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
            } else if (!hasAnyData) {
                Text(
                    text = "Aún no hay datos de accesibilidad",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 24.sp,
                        lineHeight = 29.sp
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onContribute,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(
                        text = "Contar mi experiencia",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    verdictState?.let { state ->
                        PlacePin(state = state, width = 22.dp)
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 24.sp,
                            lineHeight = 29.sp
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        modifier = Modifier.semantics { heading() }
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = 17.sp,
                                        lineHeight = 22.sp
                                    ),
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = line.text,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = 17.sp,
                                        lineHeight = 23.sp
                                    ),
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            if (invite != null) {
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = colors.line)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = invite,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 15.sp,
                        lineHeight = 21.sp
                    ),
                    color = colors.textSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button, onClick = onOpenProfile),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ir a mi perfil de accesibilidad",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 15.sp,
                            lineHeight = 20.sp
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = colors.primary,
                        textDecoration = TextDecoration.Underline
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable(
                        enabled = !loading,
                        role = Role.Button,
                        onClick = onOpenDetail
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ver toda la accesibilidad",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 17.sp,
                        lineHeight = 22.sp
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = if (loading) colors.textTertiary else colors.primary
                )
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = if (loading) colors.textTertiary else colors.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/**
 * Tarjeta de descripcion libre del lugar. Separada de direccion y semaforo
 * para que la jerarquia sea: cabecera (nombre) → direccion → accesibilidad →
 * descripcion → comentarios.
 */
@Composable
private fun DescriptionCard(description: String) {
    val colors = AccessPathTheme.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        )
    }
}

private val MONTHS_ES = listOf(
    "enero", "febrero", "marzo", "abril", "mayo", "junio",
    "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre"
)

private data class CriterionPhoto(
    val url: String,
    val label: String?,
    val contributionId: Long?
)

private fun dayMonth(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val parts = raw.take(10).split("-")
    if (parts.size != 3) return null
    if (parts[0].length != 4 || parts[0].toIntOrNull() == null) return null
    val month = parts[1].toIntOrNull() ?: return null
    val day = parts[2].toIntOrNull() ?: return null
    if (month !in 1..12 || day !in 1..31) return null
    return "$day de ${MONTHS_ES[month - 1]}"
}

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
    val lastDataText = remember(lastDataRaw) { dayMonth(lastDataRaw) }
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
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 24.sp,
                            lineHeight = 29.sp
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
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
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 16.sp,
                                lineHeight = 20.sp
                            ),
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
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 17.sp,
                                    lineHeight = 24.sp
                                ),
                                color = colors.textSecondary,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .heightIn(min = 44.dp)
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
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 17.sp,
                                    lineHeight = 22.sp
                                ),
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
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 17.sp,
                            lineHeight = 24.sp
                        ),
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .clickable(role = Role.Button) {
                                onDismiss()
                                onOpenPriorities()
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Cambiar mis prioridades",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 17.sp,
                                lineHeight = 22.sp
                            ),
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
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 18.sp,
                        lineHeight = 24.sp
                    ),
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
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 16.sp,
                            lineHeight = 22.sp
                        ),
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
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 17.sp,
                    lineHeight = 24.sp
                ),
                color = colors.textSecondary,
                modifier = Modifier.weight(1f)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = answer ?: stateLabel,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 17.sp,
                        lineHeight = 24.sp
                    ),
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
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 15.sp,
                    lineHeight = 20.sp
                ),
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
                    modifier = Modifier.heightIn(min = 44.dp),
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = "Ver $count ${if (count == 1) "foto" else "fotos"}",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 15.sp,
                            lineHeight = 20.sp
                        ),
                        color = colors.primary,
                        textDecoration = TextDecoration.Underline
                    )
                }
            }
        }
    }
}

/** Tarjeta de "que cuenta la gente": autor, comentario y fotos. */
@Composable
private fun SubmissionCard(
    submission: PlaceSubmission,
    onPhotoClick: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.primary.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = submission.authorName.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = colors.primary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = submission.authorName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary
                    )
                    submission.createdAt?.let { date ->
                        Text(
                            text = date.take(10),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textTertiary
                        )
                    }
                }
            }

            submission.comment?.let { comment ->
                Text(
                    text = comment,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }

            if (submission.photos.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(submission.photos) { _, photo ->
                        val alt = photo.altText(submission.authorName)
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClickLabel = "Ampliar $alt") { onPhotoClick(photo.url) }
                        ) {
                            RemotePhoto(
                                url = photo.displayUrl,
                                contentDescription = alt,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Tarjeta skeleton con la misma silueta que [SubmissionCard]. */
@Composable
private fun SubmissionCardSkeleton(withPhotos: Boolean) {
    val colors = AccessPathTheme.colors

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SkeletonBlock(modifier = Modifier.size(40.dp), shape = CircleShape)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SkeletonBlock(modifier = Modifier.width(140.dp).height(16.dp))
                    SkeletonBlock(modifier = Modifier.width(88.dp).height(12.dp))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SkeletonBlock(modifier = Modifier.fillMaxWidth().height(14.dp))
                SkeletonBlock(modifier = Modifier.fillMaxWidth().height(14.dp))
                SkeletonBlock(modifier = Modifier.fillMaxWidth(0.7f).height(14.dp))
            }
            if (withPhotos) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBlock(
                        modifier = Modifier.size(72.dp),
                        shape = RoundedCornerShape(12.dp)
                    )
                    SkeletonBlock(
                        modifier = Modifier.size(72.dp),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Medium,
        color = AccessPathTheme.colors.textPrimary
    )
}

/**
 * Pista tocable que aparece antes de los comentarios existentes para indicar
 * que cualquiera puede aportar tambien su propio comentario (opcional).
 */
@Composable
private fun AddCommentPromptCard(onClick: () -> Unit) {
    val colors = AccessPathTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .clickable(onClickLabel = "Añadir un comentario") { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "Añade tu comentario",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary
            )
            Text(
                text = "¿Has estado aquí? Cuenta tu experiencia. Es opcional.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
private fun EmptySubmissions(onClick: () -> Unit = {}) {
    val colors = AccessPathTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Añadir un comentario") { onClick() },
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceVariant
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Aún nadie ha contado nada",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = colors.textSecondary
            )
            Text(
                text = "Sé la primera persona en valorar la accesibilidad de este sitio.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textTertiary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Toca para añadir un comentario",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = colors.primary
                )
            }
        }
    }
}

/**
 * Indicador compacto de "ya has valorado este sitio". Chip + texto resumen
 * (fecha, respuestas y fotos). Tocable: abre la pantalla unica de experiencia
 * para editar lo publicado.
 */
@Composable
private fun MyRatingBadge(
    submission: MySubmission,
    onOpen: () -> Unit
) {
    val colors = AccessPathTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Editar mi experiencia") { onOpen() },
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = colors.success,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Tu valoración",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary
                )
                val parts = buildList {
                    submission.createdAt?.let { add("publicada el ${it.take(10)}") }
                    if (submission.answers.isNotEmpty()) {
                        add("${submission.answers.size} respuesta${if (submission.answers.size == 1) "" else "s"}")
                    }
                    if (submission.photos.isNotEmpty()) {
                        add("${submission.photos.size} foto${if (submission.photos.size == 1) "" else "s"}")
                    }
                    submission.comment?.takeIf { it.isNotBlank() }?.let { add("con comentario") }
                }
                if (parts.isNotEmpty()) {
                    Text(
                        text = parts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textTertiary
                    )
                }
            }
            Text(
                text = "Editar",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = colors.primary
            )
        }
    }
}
