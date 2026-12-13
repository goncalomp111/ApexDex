package com.apexdex.app.feature.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apexdex.app.core.util.formatDistance
import com.apexdex.app.data.model.ContentCategory
import com.apexdex.app.data.model.ContentItem
import com.apexdex.app.data.model.UserProfile
import com.apexdex.app.ui.components.ContentMediaGallery
import com.apexdex.app.ui.components.DeletePostConfirmationDialog
import com.apexdex.app.ui.components.EmptyOrErrorState
import com.apexdex.app.ui.components.InitialsAvatar
import com.apexdex.app.ui.components.PostOptionsBottomSheet
import com.apexdex.app.ui.components.RarityBadge
import com.apexdex.app.ui.components.RouteVectorMapCard
import com.apexdex.app.ui.components.ShareToUserBottomSheet
import com.apexdex.app.ui.components.categoryDefaultDrawableRes
import com.apexdex.app.ui.components.copyContentDetailsToClipboard
import com.apexdex.app.ui.components.exportRouteGpx
import com.apexdex.app.ui.components.formatShortDate
import com.apexdex.app.ui.components.launchNativeShare
import com.apexdex.app.ui.components.launchRouteWaypointsNavigation
import com.apexdex.app.ui.components.parseRoutePoints
import com.apexdex.app.ui.theme.ApexDexThemeTokens
import com.apexdex.app.ui.theme.KpiValueStyle
import com.apexdex.app.ui.theme.TabularMetricStyle
import com.apexdex.app.ui.theme.TelemetryLabelStyle
import kotlinx.coroutines.launch
import java.util.Locale

private data class TelemetryTileData(
    val label: String,
    val value: String,
    val accentColor: Color? = null
)

@Composable
fun ContentDetailRoute(
    viewModel: ContentDetailViewModel,
    onBackClick: () -> Unit,
    onAuthorClick: (Int) -> Unit,
    onOpenAuth: () -> Unit,
    onEditContent: (Int) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(state.isDeleted) {
        if (state.isDeleted) {
            onBackClick()
        }
    }

    ContentDetailScreen(
        state = state,
        onBackClick = onBackClick,
        onRefresh = viewModel::refresh,
        onAuthorClick = onAuthorClick,
        onOpenAuth = onOpenAuth,
        onEditContent = onEditContent,
        onDeleteContent = viewModel::deleteContent,
        onShowFeedback = viewModel::showFeedback,
        onDismissGuestPrompt = viewModel::dismissGuestPrompt,
        onDismissFeedback = viewModel::dismissFeedback,
        onRate = viewModel::rateContent,
        onToggleLike = viewModel::toggleLike,
        onCommentInputChanged = viewModel::onCommentInputChanged,
        onPostComment = viewModel::postComment,
        onOpenGarage = viewModel::openGarageSheet,
        onCloseGarage = viewModel::closeGarageSheet,
        onNewCollectionNameChanged = viewModel::onNewCollectionNameChanged,
        onCreateCollectionAndAdd = viewModel::createCollectionAndAdd,
        onToggleCollectionItem = viewModel::toggleCollectionMembership,
        onOpenShareUser = viewModel::openShareUserSheet,
        onCloseShareUser = viewModel::closeShareUserSheet,
        onShareMessageChanged = viewModel::onShareMessageChanged,
        onShareWithUser = viewModel::shareWithUser,
        onNativeShare = {
            val item = state.content ?: return@ContentDetailScreen
            launchNativeShare(context, item)
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContentDetailScreen(
    state: ContentDetailUiState,
    onBackClick: () -> Unit,
    onRefresh: () -> Unit,
    onAuthorClick: (Int) -> Unit,
    onOpenAuth: () -> Unit,
    onEditContent: (Int) -> Unit = {},
    onDeleteContent: () -> Unit = {},
    onShowFeedback: (String) -> Unit = {},
    onDismissGuestPrompt: () -> Unit,
    onDismissFeedback: () -> Unit,
    onRate: (Int) -> Unit,
    onToggleLike: () -> Unit,
    onCommentInputChanged: (String) -> Unit,
    onPostComment: () -> Unit,
    onOpenGarage: () -> Unit,
    onCloseGarage: () -> Unit,
    onNewCollectionNameChanged: (String) -> Unit,
    onCreateCollectionAndAdd: () -> Unit,
    onToggleCollectionItem: (Int, Boolean) -> Unit,
    onOpenShareUser: () -> Unit,
    onCloseShareUser: () -> Unit,
    onShareMessageChanged: (String) -> Unit,
    onShareWithUser: (UserProfile) -> Unit,
    onNativeShare: () -> Unit
) {
    val colors = ApexDexThemeTokens.colors
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showPostOptionsSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onDismissFeedback()
        }
    }

    LaunchedEffect(state.errorMessage) {
        val err = state.errorMessage
        if (!err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
            onDismissFeedback()
        }
    }

    LaunchedEffect(state.guestPromptMessage) {
        val msg = state.guestPromptMessage
        if (!msg.isNullOrBlank()) {
            val result = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = "Entrar",
                withDismissAction = true,
                duration = SnackbarDuration.Short
            )
            onDismissGuestPrompt()
            if (result == SnackbarResult.ActionPerformed) {
                onOpenAuth()
            }
        }
    }

    if (state.showGarageSheet) {
        ModalBottomSheet(
            onDismissRequest = onCloseGarage,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Guardar em Lista",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = state.newCollectionName,
                        onValueChange = onNewCollectionNameChanged,
                        placeholder = { Text("Nova lista (ex.: Sonho PT)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onCreateCollectionAndAdd,
                        enabled = state.newCollectionName.isNotBlank() && !state.isActionBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("Criar")
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                if (state.userCollections.isEmpty()) {
                    Text(
                        text = "Sem listas criadas. Cria a primeira acima.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                    ) {
                        items(state.userCollections, key = { it.id }) { col ->
                            val contentId = state.content?.id ?: -1
                            val isInside = contentId in col.contentIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleCollectionItem(col.id, isInside) }
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = col.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${col.itemsCount} item(s)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                }
                                if (isInside) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Guardado",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (state.showShareUserSheet) {
        ShareToUserBottomSheet(
            title = "Enviar por Mensagem",
            users = state.availableUsers,
            noteInput = state.shareMessageInput,
            onNoteChanged = onShareMessageChanged,
            onSelectUser = onShareWithUser,
            onDismiss = onCloseShareUser,
            isBusy = state.isActionBusy
        )
    }

    val activeContentForMenu = state.content
    val isOwnContent = activeContentForMenu != null &&
        state.currentUserId != null &&
        activeContentForMenu.authorId == state.currentUserId
    val parsedMenuRoutePoints = remember(activeContentForMenu?.routePointsJson) {
        parseRoutePoints(activeContentForMenu?.routePointsJson)
    }
    val canExportGpx = activeContentForMenu != null &&
        activeContentForMenu.category == ContentCategory.ROAD_TRIP &&
        (parsedMenuRoutePoints.isNotEmpty() || (activeContentForMenu.latitude != null && activeContentForMenu.longitude != null))

    if (showPostOptionsSheet && activeContentForMenu != null) {
        PostOptionsBottomSheet(
            item = activeContentForMenu,
            isOwnPost = isOwnContent,
            onDismiss = { showPostOptionsSheet = false },
            onShareExternal = onNativeShare,
            onCopyDetails = {
                copyContentDetailsToClipboard(context, activeContentForMenu)
                onShowFeedback("Detalhes copiados!")
            },
            onViewAuthor = { onAuthorClick(activeContentForMenu.authorId) },
            onEditClick = if (isOwnContent) { { onEditContent(activeContentForMenu.id) } } else null,
            onRequestDelete = if (isOwnContent) { { showDeleteConfirm = true } } else null,
            onExportGpx = if (canExportGpx) {
                {
                    val ok = exportRouteGpx(context, activeContentForMenu, parsedMenuRoutePoints)
                    if (!ok) onShowFeedback("Não foi possível exportar o ficheiro GPX.")
                }
            } else {
                null
            }
        )
    }

    if (showDeleteConfirm && activeContentForMenu != null) {
        DeletePostConfirmationDialog(
            postTitle = activeContentForMenu.title,
            onConfirm = {
                showDeleteConfirm = false
                onDeleteContent()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // TopBar limpa (partilha movida para o menu 3 pontinhos)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .height(52.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Voltar",
                        tint = colors.textPrimary
                    )
                }
                Text(
                    text = state.content?.category?.labelPt ?: "Publicação",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            if (state.isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                )
            }

            val item = state.content
            if (item == null && !state.isLoading) {
                EmptyOrErrorState(
                    title = "Publicação não encontrada",
                    subtitle = state.errorMessage ?: "Verifica a tua ligação e tenta novamente.",
                    actionLabel = "Tentar novamente",
                    onActionClick = onRefresh
                )
                return
            }

            if (item != null) {
                val hasMedia = item.allImageUrls.isNotEmpty() || !item.videoUrl.isNullOrBlank()
                val isVehiclePost = item.category == ContentCategory.CAR_SPOTTING ||
                    item.category == ContentCategory.MOTO_SPOTTING

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    // Bloco Principal Editorial (superfície branca limpa sobre Porcelain)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(bottom = 16.dp)
                    ) {
                        // 1. Cabeçalho do Autor + Data + 3 Pontinhos (...)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onAuthorClick(item.authorId) }
                            ) {
                                InitialsAvatar(username = item.authorUsername, sizeDp = 36)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.authorUsername,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!item.locationName.isNullOrBlank() || (item.latitude != null && item.longitude != null)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Outlined.LocationOn,
                                                contentDescription = "Localização",
                                                tint = colors.textSecondary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(modifier = Modifier.width(2.dp))
                                            Text(
                                                text = item.locationName ?: "Localização GPS",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                val dateStr = formatShortDate(item.createdAt)
                                if (dateStr.isNotEmpty()) {
                                    Text(
                                        text = dateStr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                }
                                IconButton(
                                    onClick = { showPostOptionsSheet = true },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = "Mais opções",
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        // 2. Galeria 3:4 Edge-to-Edge ou imagem padrão da categoria
                        if (hasMedia) {
                            ContentMediaGallery(
                                imageUrls = item.allImageUrls,
                                videoUrl = item.videoUrl,
                                aspectRatio = 3f / 4f,
                                contentDescription = item.title,
                                cornerRadius = 0.dp,
                                categoryBadgeLabel = item.category.labelPt,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(3f / 4f)
                                    .background(Color(0xFF111820))
                            ) {
                                Image(
                                    painter = painterResource(id = categoryDefaultDrawableRes(item.category)),
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(12.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFF111820).copy(alpha = 0.72f)
                                ) {
                                    Text(
                                        text = item.category.labelPt,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // 3. Título Editorial, Descrição & Ficha de Veículo
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.textPrimary
                            )

                            if (item.description.isNotBlank()) {
                                Text(
                                    text = item.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }

                            // Ficha Técnica limpa para Carros/Motas
                            if (isVehiclePost) {
                                val hasSpecs = !item.vehicleMake.isNullOrBlank() ||
                                    !item.vehicleModel.isNullOrBlank() ||
                                    item.vehicleYear != null ||
                                    item.rarity != null
                                if (hasSpecs) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    VehicleSpecsEditorialStrip(item = item)
                                }
                            }

                            // 4. Botão Principal GPS / Waypoints (Rotas com traçado ou coordenadas)
                            val detailRoutePoints = remember(item.routePointsJson) {
                                parseRoutePoints(item.routePointsJson)
                            }
                            if (item.category == ContentCategory.ROAD_TRIP &&
                                (detailRoutePoints.size >= 2 || (item.latitude != null && item.longitude != null))
                            ) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Button(
                                    onClick = {
                                        val launched = launchRouteWaypointsNavigation(
                                            context = context,
                                            routePoints = detailRoutePoints,
                                            fallbackLat = item.latitude,
                                            fallbackLng = item.longitude,
                                            label = item.locationName ?: item.title
                                        )
                                        if (!launched) {
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Nenhuma app de mapas instalada neste dispositivo.")
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Navigation,
                                        contentDescription = "Seguir Rota no GPS",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (detailRoutePoints.size >= 2) {
                                            "Seguir Rota no GPS"
                                        } else {
                                            "Abrir no GPS / Navegar"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // 5. Linha limpa de ações secundárias (Gosto, Enviar, Guardar — partilha externa no menu ...)
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DetailActionChip(
                                    icon = if (state.isLikedLocally) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                    label = "${item.likesCount}",
                                    tint = if (state.isLikedLocally) colors.accentTelemetry else colors.textPrimary,
                                    onClick = onToggleLike
                                )
                                DetailActionChip(
                                    icon = Icons.AutoMirrored.Rounded.Send,
                                    label = "Enviar",
                                    tint = colors.textPrimary,
                                    onClick = onOpenShareUser
                                )
                                DetailActionChip(
                                    icon = Icons.Outlined.BookmarkAdd,
                                    label = "Guardar",
                                    tint = colors.textPrimary,
                                    onClick = onOpenGarage
                                )
                            }
                        }
                    }

                    // 5b. Mapa Geográfico Real OSMdroid do Traçado GPS (para Rotas com >= 2 pontos)
                    val routeMapPoints = remember(item.routePointsJson) {
                        parseRoutePoints(item.routePointsJson)
                    }
                    if (item.category == ContentCategory.ROAD_TRIP && routeMapPoints.size >= 2) {
                        Spacer(modifier = Modifier.height(10.dp))
                        RouteVectorMapCard(
                            routePoints = routeMapPoints,
                            distanceKm = item.distanceKm,
                            onFollowRouteGps = {
                                val opened = launchRouteWaypointsNavigation(
                                    context = context,
                                    routePoints = routeMapPoints,
                                    fallbackLat = item.latitude,
                                    fallbackLng = item.longitude,
                                    label = item.locationName ?: item.title
                                )
                                if (!opened) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Nenhuma app de mapas disponível neste dispositivo.")
                                    }
                                }
                            },
                            onExportGpx = {
                                val ok = exportRouteGpx(context, item, routeMapPoints)
                                if (!ok) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Não foi possível exportar o ficheiro GPX.")
                                    }
                                }
                            }
                        )
                    }

                    // 6. Painel de Telemetria Tecnológico (2 colunas suaves — apenas métricas disponíveis)
                    if (!isVehiclePost) {
                        val telemetryTiles = buildList {
                            if (item.distanceKm > 0.0) {
                                add(TelemetryTileData("DISTÂNCIA", formatDistance(item.distanceKm)))
                            }
                            if (item.avgSpeedKmh > 0.0) {
                                add(TelemetryTileData("VEL. MÉDIA", String.format(Locale.US, "%.1f km/h", item.avgSpeedKmh)))
                            }
                            if (item.maxGForce > 0.0) {
                                add(TelemetryTileData("PICO G", String.format(Locale.US, "%.2f G", item.maxGForce), colors.accentTelemetry))
                            }
                            if (item.roadSmoothness > 0.0) {
                                val label = when {
                                    item.roadSmoothness >= 80.0 -> "Suave"
                                    item.roadSmoothness >= 50.0 -> "Moderado"
                                    else -> "Irregular"
                                }
                                add(TelemetryTileData("PISO", "$label · ${item.roadSmoothness.toInt()}"))
                            }
                        }
                        if (telemetryTiles.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "TELEMETRIA",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                                telemetryTiles.chunked(2).forEach { rowTiles ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        rowTiles.forEach { tile ->
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(colors.surfaceSecondary)
                                                    .padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = tile.label,
                                                    style = TelemetryLabelStyle,
                                                    color = colors.textSecondary,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = tile.value,
                                                    style = KpiValueStyle,
                                                    color = tile.accentColor ?: colors.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (rowTiles.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // 7. Secção de Avaliação (5 estrelas interativas + média em destaque + visualizações)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val selectedScore = state.ratingSummary?.currentUserScore
                        val avg = state.ratingSummary?.avgRating ?: item.avgRating
                        val totalRatings = state.ratingSummary?.totalRatings ?: item.ratingsCount

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (totalRatings > 0) String.format(Locale.US, "%.1f", avg) else "--",
                                    style = KpiValueStyle,
                                    color = colors.textPrimary
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = colors.accentTelemetry,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (totalRatings == 1) "1 avaliação" else "$totalRatings avaliações",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                            Text(
                                text = "${item.viewsCount} vistas",
                                style = TabularMetricStyle,
                                color = colors.textSecondary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                for (star in 1..5) {
                                    val active = (selectedScore ?: 0) >= star
                                    IconButton(
                                        onClick = { onRate(star) },
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (active) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                            contentDescription = "Avaliar com $star estrelas",
                                            tint = if (active) colors.accentTelemetry else colors.textSecondary,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = if (selectedScore != null && selectedScore > 0) {
                                    "A tua nota: $selectedScore/5"
                                } else {
                                    "Avaliar"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // 8. Secção de Comentários Natural (avatar 32.dp, autor, data, texto + campo na base)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "COMENTÁRIOS (${state.comments.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )

                        if (state.comments.isEmpty()) {
                            Text(
                                text = "Ainda sem comentários.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        } else {
                            state.comments.forEach { comment ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    InitialsAvatar(
                                        username = comment.username,
                                        sizeDp = 32,
                                        modifier = Modifier.clickable { onAuthorClick(comment.userId) }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = comment.username,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = colors.textPrimary,
                                                modifier = Modifier.clickable { onAuthorClick(comment.userId) }
                                            )
                                            val dateLabel = formatDetailShortDate(comment.createdAt)
                                            if (dateLabel.isNotEmpty()) {
                                                Text(
                                                    text = dateLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.textSecondary
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = comment.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.textPrimary
                                        )
                                    }
                                }
                                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = state.commentInput,
                                onValueChange = onCommentInputChanged,
                                placeholder = { Text("Escreve um comentário...") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onPostComment,
                                enabled = state.commentInput.isNotBlank() && !state.isActionBusy
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Enviar comentário",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }
}

@Composable
private fun DetailActionChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = tint,
            maxLines = 1
        )
    }
}

@Composable
private fun VehicleSpecsEditorialStrip(item: ContentItem) {
    val colors = ApexDexThemeTokens.colors
    val makeModel = listOfNotNull(
        item.vehicleMake?.takeIf { it.isNotBlank() },
        item.vehicleModel?.takeIf { it.isNotBlank() }
    ).joinToString(" ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceSecondary)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "FICHA DO VEÍCULO",
                style = TelemetryLabelStyle,
                color = colors.textSecondary
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (makeModel.isNotBlank()) {
                    Text(
                        text = makeModel,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (item.vehicleYear != null) {
                    Text(
                        text = item.vehicleYear.toString(),
                        style = TabularMetricStyle,
                        color = colors.textSecondary
                    )
                }
            }
        }
        if (item.rarity != null) {
            Spacer(modifier = Modifier.width(8.dp))
            RarityBadge(rarity = item.rarity)
        }
    }
}

@Composable
private fun DetailNoPhotoBanner(
    item: ContentItem,
    modifier: Modifier = Modifier
) {
    val colors = ApexDexThemeTokens.colors
    val icon = when (item.category) {
        ContentCategory.ROAD_TRIP -> Icons.Rounded.Route
        ContentCategory.CAR_SPOTTING -> Icons.Rounded.DirectionsCar
        ContentCategory.MOTO_SPOTTING -> Icons.Rounded.TwoWheeler
        ContentCategory.SCENIC_SPOT -> Icons.Rounded.Landscape
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(120.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceSecondary),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = item.category.labelPt,
            tint = colors.textSecondary.copy(alpha = 0.35f),
            modifier = Modifier.size(48.dp)
        )
    }
}

private fun formatDetailShortDate(isoTimestamp: String): String {
    if (isoTimestamp.length < 10) return ""
    val parts = isoTimestamp.substring(0, 10).split('-')
    if (parts.size != 3) return ""
    val day = parts[2].toIntOrNull() ?: return ""
    val month = when (parts[1].toIntOrNull()) {
        1 -> "JAN"
        2 -> "FEV"
        3 -> "MAR"
        4 -> "ABR"
        5 -> "MAI"
        6 -> "JUN"
        7 -> "JUL"
        8 -> "AGO"
        9 -> "SET"
        10 -> "OUT"
        11 -> "NOV"
        12 -> "DEZ"
        else -> return ""
    }
    return String.format(Locale.US, "%02d %s", day, month)
}
