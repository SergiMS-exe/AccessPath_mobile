package org.s3m4su.accesspath.ui.place

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import org.s3m4su.accesspath.data.Place
import org.s3m4su.accesspath.data.accessibility.AccessibilityState
import org.s3m4su.accesspath.data.accessibility.CriterionScore
import org.s3m4su.accesspath.data.accessibility.DimensionScore
import org.s3m4su.accesspath.data.accessibility.PlaceSubmission
import org.s3m4su.accesspath.data.auth.AuthRepository
import org.s3m4su.accesspath.data.auth.AuthState
import org.s3m4su.accesspath.map.MapViewWithMarkers
import org.s3m4su.accesspath.map.openInGoogleMaps
import org.s3m4su.accesspath.ui.components.PhotoGallery
import org.s3m4su.accesspath.ui.components.PhotoLightbox
import org.s3m4su.accesspath.ui.components.PhotoPlaceholder
import org.s3m4su.accesspath.ui.components.SkeletonBlock
import org.s3m4su.accesspath.ui.components.SkeletonLayout
import org.s3m4su.accesspath.ui.components.getColor
import org.s3m4su.accesspath.ui.components.rememberDelayedLoading
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

/**
 * Detalle de un lugar (consumo). En la ficha: mini-semaforo por dimension (un
 * vistazo, sin colapsar a un unico estado global) y acceso al desglose completo
 * en un popup que prioriza las dimensiones relevantes para el perfil del
 * usuario. Debajo, "Que cuenta la gente" ya visible sin scroll infinito.
 * Nada de medias ni numeros globales.
 */
@Composable
fun PlaceDetailScreen(
    place: Place,
    onBack: () -> Unit,
    onContribute: (Place, ContributeEntry) -> Unit = { _, _ -> },
    onPlaceUpdated: ((Place) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = AccessPathTheme.colors
    val viewModel: PlaceDetailViewModel = viewModel(key = "place-detail-${place.id}") { PlaceDetailViewModel() }
    val state by viewModel.state.collectAsState()
    val showSkeleton = rememberDelayedLoading(state.loading)

    // Recargar al entrar (tambien al volver de Contribute, para ver el semaforo actualizado).
    LaunchedEffect(place.id) {
        place.id.toLongOrNull()?.let { viewModel.load(it) }
    }

    var lightboxIndex by remember { mutableStateOf<Int?>(null) }
    var showAccessibilityDialog by remember { mutableStateOf(false) }
    var showMySubmissionDialog by remember { mutableStateOf(false) }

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
        detail?.submissions.orEmpty().flatMap { sub -> sub.photos.map { it.url } }
    }

    // Submission del usuario actual en este lugar, si existe. La fuente de
    // verdad para el flag "tienes submission" es el backend (campo
    // hasMySubmission en el detalle). Eso evita depender del username del
    // cliente, que puede divergir (mayusculas, acentos, anonimato, etc.).
    // Ademas, si el backend dice que hay submission, buscamos la nuestra por
    // authorName para alimentar el popup (comentario + fotos + fecha).
    val authState by AuthRepository.state.collectAsState()
    val currentUsername = (authState as? AuthState.Authenticated)?.user?.username
    val hasMine = detail?.hasMySubmission == true
    val mySubmission: PlaceSubmission? = remember(detail, currentUsername, hasMine) {
        if (!hasMine) null
        else if (currentUsername.isNullOrBlank()) detail.submissions.firstOrNull()
        else detail.submissions.firstOrNull { it.authorName == currentUsername }
            ?: detail.submissions.firstOrNull()
    }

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

                // 2) Mini-semaforo separado visualmente de la direccion. Si tiene
                //    mas de 4 dimensiones, se muestra colapsado con "Ver mas";
                //    el "Ver detalle" del pie abre el popup con el desglose.
                MiniSemaforoCard(
                    dimensions = dimensions,
                    loading = state.loading,
                    showSkeleton = showSkeleton,
                    onOpenDetail = { showAccessibilityDialog = true }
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

                // Acciones: si el usuario ya tiene submission propia en este lugar,
                // se parte en dos botones (continuar valorando + ver/editar mis
                // contribuciones). Si no, una sola puerta "Quiero valorar".
                if (mySubmission != null) {
                    MyRatingBadge(
                        submission = mySubmission,
                        onOpen = { showMySubmissionDialog = true }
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
                                imageVector = Icons.Default.RateReview,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(text = "Continuar valorando", fontWeight = FontWeight.Medium)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showMySubmissionDialog = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primary)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Mis contribuciones",
                                fontWeight = FontWeight.Medium
                            )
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
                            Text(text = "Quiero valorar", fontWeight = FontWeight.Medium)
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
                                    val target = galleryPhotos.indexOf(url)
                                    if (target >= 0) lightboxIndex = target
                                }
                            )
                            org.s3m4su.accesspath.ui.components.ReportBlockActions(
                                submissionId = submission.id,
                                authorName = submission.authorName,
                                hasComment = !submission.comment.isNullOrBlank()
                            )
                        }
                    }
                }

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
        AccessibilityDetailDialog(
            dimensions = dimensions,
            userNeeds = state.userNeeds,
            onDismiss = { showAccessibilityDialog = false }
        )
    }

    if (showMySubmissionDialog && mySubmission != null) {
        MySubmissionDialog(
            submission = mySubmission,
            onDismiss = { showMySubmissionDialog = false },
            onContinueRating = {
                showMySubmissionDialog = false
                onContribute(place, ContributeEntry.Rating)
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
 * Tarjeta del mini-semaforo por dimension. Si hay mas de 4 dimensiones con
 * datos, se muestra colapsada con un pie "Ver mas (N)"; al expandir, todas +
 * "Ver menos". Al pie, fuera del bloque colapsable, un enlace "Ver detalle"
 * abre el popup con el desglose completo (reemplaza al antiguo boton inferior
 * de la pantalla). Mantiene la misma jerarquia visual que AddressCard para
 * que las dos tarjetas "informativas" (direccion y semaforo) vivan al mismo
 * nivel.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MiniSemaforoCard(
    dimensions: List<DimensionScore>,
    loading: Boolean,
    showSkeleton: Boolean,
    onOpenDetail: () -> Unit
) {
    val colors = AccessPathTheme.colors
    val withData = dimensions.filter { it.state != AccessibilityState.NO_DATA }

    val collapsible = withData.size > COLLAPSED_THRESHOLD
    var expanded by remember(withData.size) { mutableStateOf(!collapsible) }
    val visible = if (expanded) withData else withData.take(COLLAPSED_THRESHOLD)
    val hidden = withData.size - visible.size
    val canOpenDetail = !loading && dimensions.isNotEmpty()

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when {
                (loading && dimensions.isEmpty()) || (showSkeleton && dimensions.isEmpty()) -> {
                    SkeletonLayout(
                        show = showSkeleton,
                        loadingLabel = "Cargando accesibilidad",
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(3) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SkeletonBlock(
                                        modifier = Modifier.size(10.dp),
                                        shape = CircleShape
                                    )
                                    SkeletonBlock(
                                        modifier = Modifier.width(56.dp).height(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                withData.isEmpty() -> {
                    MiniSemaforoItem(name = "Sin datos aún", state = AccessibilityState.NO_DATA)
                }
                else -> {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        visible.forEach { dimension ->
                            MiniSemaforoItem(
                                name = dimension.name,
                                state = dimension.state,
                                nContributions = dimension.nContributions
                            )
                        }
                    }

                    if (collapsible) {
                        TextButton(
                            onClick = { expanded = !expanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (expanded) "Ver menos" else "Ver mas ($hidden)",
                                fontWeight = FontWeight.Medium,
                                color = colors.primary
                            )
                            Icon(
                                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Pie de la tarjeta: abre el popup con el desglose completo.
            // Va siempre, aunque el bloque "Ver mas/menos" este colapsado, para
            // que la pista de "hay mas detalle debajo" no quede oculta.
            TextButton(
                onClick = onOpenDetail,
                enabled = canOpenDetail,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Ver detalle",
                    fontWeight = FontWeight.Medium,
                    color = if (canOpenDetail) colors.primary else colors.textTertiary
                )
                Icon(
                    imageVector = Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = if (canOpenDetail) colors.primary else colors.textTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun MiniSemaforoItem(
    name: String,
    state: AccessibilityState,
    nContributions: Int = 0
) {
    val colors = AccessPathTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(state.getColor())
        )
        Text(
            text = name,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary
        )
        Text(
            text = state.label,
            style = MaterialTheme.typography.labelMedium,
            color = state.getColor()
        )
        // Conteo de valoraciones que sustentan el estado. Refuerza la veracidad
        // visual: un "Accesible" con 12 valoraciones pesa mas que uno con 1.
        if (nContributions > 0) {
            Text(
                text = "· $nContributions ${if (nContributions == 1) "valoracion" else "valoraciones"}",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textTertiary
            )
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

/** Numero de dimensiones que se muestran por defecto antes de poder plegar. */
private const val COLLAPSED_THRESHOLD = 4

/**
 * Popup con el desglose completo. Si el usuario tiene perfil, primero las
 * dimensiones relevantes para sus necesidades ("Para ti") y el resto plegado
 * tras "Ver el resto". Sin perfil, todas por igual.
 */
@Composable
private fun AccessibilityDetailDialog(
    dimensions: List<DimensionScore>,
    userNeeds: Set<String>,
    onDismiss: () -> Unit
) {
    val colors = AccessPathTheme.colors

    // Una dimension es relevante si algun criterio suyo casa con las necesidades.
    val (relevant, others) = remember(dimensions, userNeeds) {
        if (userNeeds.isEmpty()) dimensions to emptyList()
        else dimensions.partition { dim ->
            dim.criteria.any { cr -> cr.profileTags.any { it in userNeeds } }
        }
    }
    var showOthers by remember { mutableStateOf(relevant.isEmpty()) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colors.background,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Accesibilidad en detalle",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar",
                            tint = colors.iconTint
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (userNeeds.isNotEmpty() && relevant.isNotEmpty()) {
                        Text(
                            text = "Para ti",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                            color = colors.primary
                        )
                    }
                    relevant.forEach { dimension ->
                        DimensionSemaforoCard(dimension = dimension)
                    }

                    if (others.isNotEmpty()) {
                        if (!showOthers) {
                            TextButton(
                                onClick = { showOthers = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Ver el resto (${others.size})",
                                    fontWeight = FontWeight.Medium,
                                    color = colors.primary
                                )
                            }
                        } else {
                            Text(
                                text = "Resto de dimensiones",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                                color = colors.textSecondary
                            )
                            others.forEach { dimension ->
                                DimensionSemaforoCard(dimension = dimension)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

/**
 * Tarjeta de una dimension: semaforo (texto + color) y desglose expandible
 * criterio a criterio con conteos, conflicto y ultima valoracion.
 */
@Composable
private fun DimensionSemaforoCard(dimension: DimensionScore) {
    val colors = AccessPathTheme.colors
    var expanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(16.dp)
                    .heightIn(min = 32.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = dimension.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(dimension.state.getColor())
                        )
                        Text(
                            text = dimension.state.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = dimension.state.getColor()
                        )
                        if (dimension.nContributions > 0) {
                            Text(
                                text = "· ${dimension.nContributions} " +
                                    if (dimension.nContributions == 1) "valoracion" else "valoraciones",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textTertiary
                            )
                        }
                        if (dimension.conflict) {
                            Text(
                                text = "Opiniones divididas",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textTertiary
                            )
                        }
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Ocultar detalle" else "Ver detalle",
                    tint = colors.iconTint
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    dimension.criteria.forEach { criterion ->
                        CriterionRow(criterion = criterion)
                    }
                }
            }
        }
    }
}

/** Fila de un criterio: prompt, punto de color + etiqueta, y confianza. */
@Composable
private fun CriterionRow(criterion: CriterionScore) {
    val colors = AccessPathTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceVariant)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = criterion.prompt,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(criterion.state.getColor())
                )
                Text(
                    text = criterion.state.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = criterion.state.getColor()
                )
            }
        }

        // Confianza: eje separado, informativo. No altera el color.
        val confidence = criterion.confidence
        val parts = buildList {
            if (confidence.nDefined > 0) add("${confidence.nDefined} respuesta${if (confidence.nDefined == 1) "" else "s"}")
            if (confidence.nUnsure > 0) add("${confidence.nUnsure} no lo sabía${if (confidence.nUnsure == 1) "" else "n"}")
            if (criterion.conflict) add("opiniones divididas")
            confidence.lastContributionAt?.let { add("última valoración: ${it.take(10)}") }
        }
        if (parts.isNotEmpty()) {
            Text(
                text = parts.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textTertiary
            )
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
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onPhotoClick(photo.url) }
                        ) {
                            PhotoPlaceholder(seed = photo.url, modifier = Modifier.fillMaxSize())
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
 * (fecha y, si hay, conteo de fotos). Tocable: abre el popup con el detalle
 * de la submission propia. Reemplaza visualmente al antiguo boton "Ver
 * accesibilidad en detalle" como senal de que existe una valoracion previa.
 */
@Composable
private fun MyRatingBadge(
    submission: PlaceSubmission,
    onOpen: () -> Unit
) {
    val colors = AccessPathTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen() },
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
                    if (submission.photos.isNotEmpty()) {
                        add(
                            "${submission.photos.size} foto" +
                                if (submission.photos.size == 1) "" else "s"
                        )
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
                text = "Ver detalle",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = colors.primary
            )
        }
    }
}

/**
 * Popup con la submission propia del usuario en este lugar. Muestra fecha,
 * comentario (si hay) y conteo de fotos como referencia. La unica accion de
 * escritura es "Continuar valorando" (cierra el popup y navega al bucle de
 * contribucion, que ya soporta deshacer/responder/editar comentario).
 * La edicion concreta de criterios ya respondidos queda en manos del bucle
 * ContributeScreen (que llama a GET /next-question y al deshacer via DELETE),
 * asi no duplicamos flujo aqui.
 */
@Composable
private fun MySubmissionDialog(
    submission: PlaceSubmission,
    onDismiss: () -> Unit,
    onContinueRating: () -> Unit
) {
    val colors = AccessPathTheme.colors

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colors.background,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tus contribuciones",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar",
                            tint = colors.iconTint
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Resumen: cuando se publico, que contiene.
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            submission.createdAt?.let { date ->
                                Text(
                                    text = "Publicada el ${date.take(10)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textTertiary
                                )
                            }
                            if (submission.photos.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PhotoCamera,
                                        contentDescription = null,
                                        tint = colors.iconTint,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = submission.photos.size.let {
                                            "$it foto${if (it == 1) "" else "s"}"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                            submission.comment?.takeIf { it.isNotBlank() }?.let { comment ->
                                Text(
                                    text = comment,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textPrimary
                                )
                            } ?: Text(
                                text = "Sin comentario escrito.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textTertiary
                            )
                        }
                    }

                    Text(
                        text = "Para editar o anadir mas respuestas a este sitio, " +
                            "continua valorando: podras cambiar tu comentario y " +
                            "deshacer o ampliar tus respuestas a los criterios.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textTertiary
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = onContinueRating,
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
                            Text(text = "Continuar valorando", fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}
