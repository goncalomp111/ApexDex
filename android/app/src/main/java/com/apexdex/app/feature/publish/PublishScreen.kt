package com.apexdex.app.feature.publish

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.apexdex.app.core.hardware.CameraAndFileHelper
import com.apexdex.app.core.hardware.CatalogVehicleOption
import com.apexdex.app.core.network.NetworkModule
import com.apexdex.app.core.util.formatDistance
import com.apexdex.app.data.model.ContentCategory
import com.apexdex.app.service.RecordingStatus
import com.apexdex.app.service.RoadTripRecordingService
import com.apexdex.app.ui.components.OfflineBanner
import com.apexdex.app.ui.components.PhotoFramingDialog
import com.apexdex.app.ui.components.VideoFramingDialog
import com.apexdex.app.ui.components.categoryDefaultDrawableRes
import com.apexdex.app.ui.components.categoryIconVector
import com.apexdex.app.ui.components.rarityIndicatorColor
import com.apexdex.app.ui.theme.ApexDexThemeTokens
import com.apexdex.app.ui.theme.TabularMetricStyle
import com.apexdex.app.ui.theme.TelemetryLabelStyle
import com.apexdex.app.ui.theme.TelemetryValueStyle
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@Composable
fun PublishRoute(
    viewModel: PublishViewModel,
    cameraHelper: CameraAndFileHelper,
    onOpenAuth: () -> Unit,
    onPublishedSuccess: (Int) -> Unit,
    showBackButton: Boolean = false,
    onBackClick: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var showLocationRationale by remember { mutableStateOf(false) }
    var showCameraRationale by remember { mutableStateOf(false) }
    var framingPhotoTarget by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var isApplyingFraming by remember { mutableStateOf(false) }
    var showVideoFramingDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.publishedContentId) {
        val createdId = state.publishedContentId
        if (createdId != null) {
            viewModel.clearPublishedEvent()
            onPublishedSuccess(createdId)
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            scope.launch {
                val compressedPath = cameraHelper.compressUriAdaptively(uri)
                viewModel.onImageCompressed(compressedPath)
                if (compressedPath != null) {
                    val idx = viewModel.uiState.value.localImagePaths.indexOf(compressedPath)
                    if (idx >= 0) {
                        framingPhotoTarget = idx to compressedPath
                    }
                }
                if (hasLocationPermission(context)) {
                    viewModel.stampCurrentLocation()
                }
            }
        }
    }

    val pickMultipleMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val compressedPaths = uris.mapNotNull { cameraHelper.compressUriAdaptively(it) }
                viewModel.onImagesCompressed(compressedPaths)
                val firstAdded = compressedPaths.firstOrNull()
                if (firstAdded != null) {
                    val idx = viewModel.uiState.value.localImagePaths.indexOf(firstAdded)
                    if (idx >= 0) {
                        framingPhotoTarget = idx to firstAdded
                    }
                }
            }
        }
    }

    val pickVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val videoPath = cameraHelper.copyVideoLocally(uri)
                viewModel.onVideoAttached(videoPath)
                if (videoPath != null) {
                    showVideoFramingDialog = true
                }
            }
        }
    }

    val locationPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val locGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (locGranted) {
            viewModel.onRecordingStarted()
            RoadTripRecordingService.start(context)
        } else {
            viewModel.activateLocationFallback()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = cameraHelper.createTempCameraUri()
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        }
    }

    val stampLocationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            viewModel.stampCurrentLocation()
        } else {
            viewModel.activateLocationFallback()
        }
    }

    fun requestStartLiveRoadTrip() {
        val fineGranted = hasLocationPermission(context)
        val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        if (fineGranted && notifGranted) {
            viewModel.onRecordingStarted()
            RoadTripRecordingService.start(context)
            return
        }

        val activity = context as? Activity
        val shouldShowRationale = activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.ACCESS_FINE_LOCATION
            )

        if (shouldShowRationale) {
            showLocationRationale = true
        } else {
            val perms = buildList {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }.toTypedArray()
            locationPermissionsLauncher.launch(perms)
        }
    }

    fun requestCameraCapture() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            val uri = cameraHelper.createTempCameraUri()
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } else {
            val activity = context as? Activity
            if (activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
            ) {
                showCameraRationale = true
            } else {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }

    if (showLocationRationale) {
        AlertDialog(
            onDismissRequest = { showLocationRationale = false },
            title = { Text("Localização para Telemetria") },
            text = {
                Text(
                    "O ApexDex utiliza o GPS em primeiro plano para calcular distância real e velocidade, mesmo com o ecrã bloqueado. Se recusares, podes preencher os dados manualmente."
                )
            },
            confirmButton = {
                Button(onClick = {
                    showLocationRationale = false
                    val perms = buildList {
                        add(Manifest.permission.ACCESS_FINE_LOCATION)
                        add(Manifest.permission.ACCESS_COARSE_LOCATION)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }.toTypedArray()
                    locationPermissionsLauncher.launch(perms)
                }) {
                    Text("Permitir GPS")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showLocationRationale = false
                    viewModel.activateLocationFallback()
                }) {
                    Text("Manual")
                }
            }
        )
    }

    if (showCameraRationale) {
        AlertDialog(
            onDismissRequest = { showCameraRationale = false },
            title = { Text("Acesso à Câmara") },
            text = {
                Text("Precisamos da câmara para fotografar o veículo ou miradouro diretamente. Podes também escolher da galeria.")
            },
            confirmButton = {
                Button(onClick = {
                    showCameraRationale = false
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }) {
                    Text("Permitir Câmara")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCameraRationale = false }) {
                    Text("Usar Galeria")
                }
            }
        )
    }

    val activeFramingPhoto = framingPhotoTarget
    if (activeFramingPhoto != null) {
        PhotoFramingDialog(
            imagePath = activeFramingPhoto.second,
            isApplying = isApplyingFraming,
            onApply = { fitMode, scale, offsetXFraction, offsetYFraction, rotationDegrees ->
                scope.launch {
                    isApplyingFraming = true
                    val cropped = cameraHelper.saveCroppedImage(
                        sourcePath = activeFramingPhoto.second,
                        fitMode = fitMode,
                        scale = scale,
                        offsetXFraction = offsetXFraction,
                        offsetYFraction = offsetYFraction,
                        rotationDegrees = rotationDegrees
                    )
                    if (cropped != null) {
                        viewModel.replaceImageAt(activeFramingPhoto.first, cropped)
                    }
                    isApplyingFraming = false
                    framingPhotoTarget = null
                }
            },
            onDismiss = { framingPhotoTarget = null }
        )
    }

    val attachedVideoForFraming = state.localVideoPath
    if (showVideoFramingDialog && attachedVideoForFraming != null) {
        VideoFramingDialog(
            videoPath = attachedVideoForFraming,
            initialFitMode = state.videoFitMode,
            onApply = { selectedMode ->
                viewModel.setVideoFitMode(selectedMode)
                showVideoFramingDialog = false
            },
            onDismiss = { showVideoFramingDialog = false }
        )
    }

    PublishScreen(
        state = state,
        showBackButton = showBackButton,
        onBackClick = onBackClick,
        onOpenAuth = onOpenAuth,
        onCaptureModeSelected = viewModel::setCaptureMode,
        onCategorySelected = viewModel::setCategory,
        onStartRecording = { requestStartLiveRoadTrip() },
        onTogglePause = viewModel::togglePauseRecording,
        onFinishRecording = {
            viewModel.finishRecordingAndFillDetails()
            RoadTripRecordingService.stop(context)
        },
        onTakePhoto = { requestCameraCapture() },
        onPickFromGallery = {
            pickMultipleMediaLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        },
        onPickVideo = {
            pickVideoLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
            )
        },
        onFramePhotoAt = { index ->
            val path = state.localImagePaths.getOrNull(index)
            if (path != null) {
                framingPhotoTarget = index to path
            }
        },
        onFrameVideo = {
            if (state.localVideoPath != null) {
                showVideoFramingDialog = true
            }
        },
        onToggleTelemetryOverlay = viewModel::setIncludeTelemetryOverlay,
        onRemovePhotoAt = viewModel::removeImageAt,
        onClearVideo = viewModel::clearVideo,
        onStampGps = {
            if (hasLocationPermission(context)) {
                viewModel.stampCurrentLocation()
            } else {
                stampLocationLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        },
        onClearGps = viewModel::clearLocation,
        onIdentifyVehicle = viewModel::identifyVehicleWithAi,
        onApplyAiSuggestion = viewModel::applyAiSuggestion,
        onAiConfirmQueryChanged = viewModel::onAiConfirmQueryChanged,
        onSelectCatalogVehicle = viewModel::selectCatalogVehicle,
        onConfirmAiQueryRarity = viewModel::confirmAiQueryRarity,
        onSaveDraft = viewModel::saveDraft,
        onTitleChanged = viewModel::onTitleChanged,
        onDescriptionChanged = viewModel::onDescriptionChanged,
        onLocationNameChanged = viewModel::onLocationNameChanged,
        onDistanceKmChanged = viewModel::onDistanceKmChanged,
        onAvgSpeedChanged = viewModel::onAvgSpeedChanged,
        onMaxGForceChanged = viewModel::onMaxGForceChanged,
        onVehicleMakeChanged = viewModel::onVehicleMakeChanged,
        onVehicleModelChanged = viewModel::onVehicleModelChanged,
        onVehicleYearChanged = viewModel::onVehicleYearChanged,
        onSubmitPublish = {
            val primaryPath = state.localImagePaths.firstOrNull()
            val overlayLine = buildTelemetryOverlayLine(state)
            if (state.includeTelemetryOverlay && primaryPath != null && !overlayLine.isNullOrBlank()) {
                scope.launch {
                    val stampedPath = cameraHelper.applyTelemetryOverlay(
                        sourcePath = primaryPath,
                        primaryLine = overlayLine
                    )
                    viewModel.submitPublish(overridePrimaryImagePath = stampedPath ?: primaryPath)
                }
            } else {
                viewModel.submitPublish()
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PublishScreen(
    state: PublishUiState,
    showBackButton: Boolean = false,
    onBackClick: () -> Unit = {},
    onOpenAuth: () -> Unit,
    onCaptureModeSelected: (CaptureModeOption) -> Unit,
    onCategorySelected: (ContentCategory) -> Unit,
    onStartRecording: () -> Unit,
    onTogglePause: () -> Unit,
    onFinishRecording: () -> Unit,
    onTakePhoto: () -> Unit,
    onPickFromGallery: () -> Unit,
    onPickVideo: () -> Unit = {},
    onFramePhotoAt: (Int) -> Unit = {},
    onFrameVideo: () -> Unit = {},
    onToggleTelemetryOverlay: (Boolean) -> Unit = {},
    onRemovePhotoAt: (Int) -> Unit = {},
    onClearVideo: () -> Unit = {},
    onStampGps: () -> Unit,
    onClearGps: () -> Unit = {},
    onIdentifyVehicle: () -> Unit = {},
    onApplyAiSuggestion: () -> Unit = {},
    onAiConfirmQueryChanged: (String) -> Unit = {},
    onSelectCatalogVehicle: (CatalogVehicleOption) -> Unit = {},
    onConfirmAiQueryRarity: () -> Unit = {},
    onSaveDraft: () -> Unit = {},
    onTitleChanged: (String) -> Unit,
    onDescriptionChanged: (String) -> Unit,
    onLocationNameChanged: (String) -> Unit,
    onDistanceKmChanged: (String) -> Unit,
    onAvgSpeedChanged: (String) -> Unit,
    onMaxGForceChanged: (String) -> Unit,
    onVehicleMakeChanged: (String) -> Unit,
    onVehicleModelChanged: (String) -> Unit,
    onVehicleYearChanged: (String) -> Unit,
    onSubmitPublish: () -> Unit
) {
    val colors = ApexDexThemeTokens.colors
    val isVehicleCategory = state.category == ContentCategory.CAR_SPOTTING ||
        state.category == ContentCategory.MOTO_SPOTTING
    val isSpotCategory = state.category == ContentCategory.SCENIC_SPOT
    val isRouteCategory = state.category == ContentCategory.ROAD_TRIP

    if (state.isGuest) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Publicar no ApexDex",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Inicia sessão para gravar rotas ao vivo e partilhar avistamentos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onOpenAuth,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Entrar / Criar Conta")
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // TopBar limpa
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .height(52.dp)
                .padding(horizontal = if (showBackButton) 8.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showBackButton) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Voltar",
                        tint = colors.textPrimary
                    )
                }
            }
            Text(
                text = when {
                    state.editingContentId != null -> "Editar Publicação"
                    state.activeDraftId != null -> "Editar Rascunho"
                    else -> "Publicar"
                },
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )
        }
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.isOffline || state.isLowBattery) {
                Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp)) {
                    OfflineBanner(
                        isOffline = state.isOffline,
                        isLowBattery = state.isLowBattery,
                        batteryPercent = state.batteryPercent
                    )
                }
            }

            if (state.pendingUploadsCount > 0) {
                Text(
                    text = "${state.pendingUploadsCount} publicação(ões) pendente(s) na fila offline.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }

            if (state.statusBannerMessage != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.statusSuccess.copy(alpha = 0.08f))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = "Sucesso",
                        tint = colors.statusSuccess,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = state.statusBannerMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary
                    )
                }
            }

            if (state.errorMessage != null) {
                Text(
                    text = state.errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.statusError,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.statusError.copy(alpha = 0.08f))
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }

            // 1. Seletor de Modo (Ao Vivo / Dados Locais) + Chips de Categoria limpos
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Alternador plano Ao Vivo vs Dados Locais (oculto em modo edição de publicação existente)
                if (state.editingContentId == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        CaptureModeOption.entries.forEach { mode ->
                            val selected = state.captureMode == mode
                            Column(
                                modifier = Modifier
                                    .clickable { onCaptureModeSelected(mode) }
                                    .padding(top = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = mode.labelPt,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) colors.textPrimary else colors.textSecondary,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier
                                        .width(64.dp)
                                        .height(2.dp)
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                                        )
                                )
                            }
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }

                // Seletor de categoria apenas com ícones (sem rótulos de texto)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ContentCategory.entries.forEach { cat ->
                        val selected = state.category == cat
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else colors.surfaceSecondary,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else colors.borderSubtle
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clickable { onCategorySelected(cat) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = categoryIconVector(cat),
                                    contentDescription = cat.labelPt,
                                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else colors.textPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Painel de Telemetria Ao Vivo (Rotas LIVE) com indicador GPS + estado pulsante
            if (isRouteCategory &&
                state.captureMode == CaptureModeOption.LIVE &&
                !state.isLocationFallbackActive
            ) {
                val metrics = state.recordingMetrics
                val isRecordingNow = metrics.status == RecordingStatus.RECORDING
                val hasGpsSignal = metrics.lastLatitude != null || state.latitude != null
                val pulseTransition = rememberInfiniteTransition(label = "live_rec_pulse")
                val pulseAlpha by pulseTransition.animateFloat(
                    initialValue = 0.35f,
                    targetValue = 1.0f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 700, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "live_rec_alpha"
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(
                                        color = when {
                                            isRecordingNow -> colors.accentTelemetry.copy(alpha = pulseAlpha)
                                            hasGpsSignal -> colors.statusSuccess
                                            else -> colors.textSecondary.copy(alpha = 0.45f)
                                        },
                                        shape = CircleShape
                                    )
                            )
                            Text(
                                text = when {
                                    isRecordingNow -> "A GRAVAR TELEMETRIA"
                                    metrics.status == RecordingStatus.PAUSED -> "EM PAUSA"
                                    hasGpsSignal -> "SINAL GPS ATIVO"
                                    else -> "AGUARDANDO SINAL GPS"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isRecordingNow) colors.accentTelemetry else colors.textSecondary
                            )
                        }
                        val mins = metrics.elapsedSeconds / 60
                        val secs = metrics.elapsedSeconds % 60
                        Text(
                            text = String.format(Locale.US, "%02d:%02d", mins, secs),
                            style = TelemetryValueStyle,
                            color = if (isRecordingNow) colors.accentTelemetry else colors.textPrimary
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceSecondary)
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        LiveStatItem("DIST.", formatDistance(metrics.distanceKm), Modifier.weight(1f))
                        LiveStatItem("VEL.", String.format(Locale.US, "%.0f km/h", metrics.avgSpeedKmh), Modifier.weight(1f))
                        LiveStatItem("PICO G", String.format(Locale.US, "%.2f G", metrics.maxGForce), Modifier.weight(1f))
                        LiveStatItem("PISO", metrics.smoothnessLevel.labelPt, Modifier.weight(1f))
                    }

                    when (metrics.status) {
                        RecordingStatus.IDLE, RecordingStatus.FINISHED -> {
                            Button(
                                onClick = onStartRecording,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Iniciar gravação")
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Iniciar Gravação", maxLines = 1)
                            }
                        }

                        RecordingStatus.RECORDING, RecordingStatus.PAUSED -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = onTogglePause,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, colors.borderSubtle),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isRecordingNow) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = "Pausar ou retomar"
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (isRecordingNow) "Pausar" else "Retomar", maxLines = 1)
                                }
                                Button(
                                    onClick = onFinishRecording,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.accentTelemetry
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Stop, contentDescription = "Terminar gravação")
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Terminar", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            // 3. Secção Multimédia, Pré-visualização Fotográfica Ampla, GPS & Scanner IA
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isRouteCategory) "FOTOS / VÍDEO & GPS (OPCIONAL)" else "FOTOGRAFIA & LOCALIZAÇÃO",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )

                // Pré-visualização fotográfica 3:4 dominante com botão Enquadrar 3:4 e prévia do selo técnico
                val telemetryOverlayLine = remember(
                    state.category,
                    state.distanceKmText,
                    state.avgSpeedText,
                    state.maxGForceText,
                    state.recordingMetrics,
                    state.vehicleMake,
                    state.vehicleModel,
                    state.vehicleYearText
                ) {
                    buildTelemetryOverlayLine(state)
                }

                if (state.localImagePaths.isNotEmpty()) {
                    val primaryPhoto = state.localImagePaths.first()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(3f / 4f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF111820))
                    ) {
                        AsyncImage(
                            model = File(primaryPhoto),
                            contentDescription = "Pré-visualização principal 3:4",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Botão rápido para reabrir o enquadrador interativo 3:4
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF111820).copy(alpha = 0.78f),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                                .clickable { onFramePhotoAt(0) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Crop,
                                    contentDescription = "Enquadrar 3:4",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Enquadrar 3:4",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .size(28.dp)
                                .background(Color(0xFF111820).copy(alpha = 0.78f), CircleShape)
                                .clickable { onRemovePhotoAt(0) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remover foto principal",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        // Pré-visualização ao vivo do selo técnico na foto (estilo Strava / Motorsport)
                        if (state.includeTelemetryOverlay && !telemetryOverlayLine.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                Color(0xFF111820).copy(alpha = 0.72f),
                                                Color(0xFF111820).copy(alpha = 0.92f)
                                            )
                                        )
                                    )
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(3.dp)
                                                .height(16.dp)
                                                .background(colors.accentTelemetry, RoundedCornerShape(2.dp))
                                        )
                                        Text(
                                            text = telemetryOverlayLine,
                                            style = TabularMetricStyle.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp
                                            ),
                                            color = Color(0xFFF3F4F2),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "APEXDEX",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.6.sp,
                                            fontSize = 10.sp
                                        ),
                                        color = Color(0xFFF3F4F2).copy(alpha = 0.85f),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Interruptor discreto do selo técnico na foto (quando existem métricas ou veículo)
                    if (!telemetryOverlayLine.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Incluir selo técnico na foto",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = colors.textPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = telemetryOverlayLine,
                                    style = TabularMetricStyle.copy(fontSize = 12.sp),
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = state.includeTelemetryOverlay,
                                onCheckedChange = onToggleTelemetryOverlay
                            )
                        }
                    }
                }

                // Miniaturas adicionais (toque abre o enquadrador 3:4 para essa foto)
                val thumbs = state.localImagePaths.drop(1).mapIndexed { i, p -> (i + 1) to p }
                if (thumbs.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        itemsIndexed(thumbs) { _, (originalIndex, path) ->
                            Box(
                                modifier = Modifier
                                    .width(66.dp)
                                    .height(88.dp)
                                    .clickable { onFramePhotoAt(originalIndex) }
                            ) {
                                AsyncImage(
                                    model = File(path),
                                    contentDescription = "Foto ${originalIndex + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.surfaceSecondary)
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(20.dp)
                                        .background(Color(0xFF111820).copy(alpha = 0.72f), CircleShape)
                                        .clickable { onRemovePhotoAt(originalIndex) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remover foto",
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.localVideoPath != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceSecondary)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Videocam,
                                contentDescription = "Vídeo anexado",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Vídeo anexado",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = state.videoFitMode.labelPt,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = onFrameVideo,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("Enquadrar 3:4", maxLines = 1)
                            }
                            IconButton(onClick = onClearVideo, modifier = Modifier.size(28.dp)) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remover vídeo",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onTakePhoto,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = "Foto", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Foto", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onPickFromGallery,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.borderSubtle),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = "Galeria", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Galeria", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onPickVideo,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.borderSubtle),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Icon(Icons.Outlined.Videocam, contentDescription = "Vídeo", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Vídeo", maxLines = 1)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onStampGps,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.borderSubtle),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Icon(Icons.Outlined.MyLocation, contentDescription = "GPS", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.latitude != null && state.longitude != null) {
                                String.format(Locale.US, "GPS: %.4f, %.4f", state.latitude, state.longitude)
                            } else {
                                "Carimbar GPS"
                            },
                            style = TabularMetricStyle,
                            maxLines = 1
                        )
                    }
                    if (state.latitude != null && state.longitude != null) {
                        IconButton(onClick = onClearGps, modifier = Modifier.size(40.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Limpar localização",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // AI Car & Moto Scanner (ML Kit OCR + Etiquetas + Catálogo Pokédex Honesto)
                if (isVehicleCategory && state.localImagePaths.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onIdentifyVehicle,
                        enabled = !state.isIdentifyingVehicle,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        if (state.isIdentifyingVehicle) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("A analisar fotografia...", maxLines = 1)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Identificar Veículo IA",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Identificar Veículo (IA)",
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                        }
                    }

                    val aiResult = state.aiSuggestion
                    if (aiResult != null) {
                        val isGemini = aiResult.isGeminiSource
                        val rarityDotColor = rarityIndicatorColor(aiResult.rarity, colors.isDark)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surfaceSecondary)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isGemini) "GEMINI 3.5 FLASH LITE" else "MODO OFFLINE / FALLBACK",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isGemini) MaterialTheme.colorScheme.primary else colors.textSecondary
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(rarityDotColor, CircleShape)
                                    )
                                    Text(
                                        text = aiResult.rarity.labelPt,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textPrimary
                                    )
                                }
                            }

                            if (aiResult.isExactMatch && !aiResult.vehicleMake.isNullOrBlank()) {
                                val confidencePct = (aiResult.confidence * 100).toInt().coerceIn(1, 99)
                                val yearLabel = aiResult.vehicleYear?.let { " ($it)" }.orEmpty()
                                Text(
                                    text = "${aiResult.vehicleMake} ${aiResult.vehicleModel.orEmpty()}$yearLabel · $confidencePct%",
                                    style = TabularMetricStyle.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary
                                )
                                if (!aiResult.notes.isNullOrBlank()) {
                                    Text(
                                        text = aiResult.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary
                                    )
                                }
                                if (aiResult.ocrTextDetected.isNotEmpty()) {
                                    Text(
                                        text = "OCR auxiliar: ${aiResult.ocrTextDetected.take(3).joinToString(", ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                }
                                Button(
                                    onClick = onApplyAiSuggestion,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Aplicar Dados", maxLines = 1)
                                }
                            } else {
                                val typeLabel = aiResult.detectedTypeLabel ?: "Veículo"
                                Text(
                                    text = "$typeLabel · Raridade estimada: ${aiResult.rarity.labelPt}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = aiResult.notes ?: "Confirma a marca ou modelo no catálogo Pokédex:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = state.aiConfirmQuery,
                                        onValueChange = onAiConfirmQueryChanged,
                                        placeholder = { Text("Ex.: Porsche GT3, M3, MT-07") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = onConfirmAiQueryRarity,
                                        enabled = state.aiConfirmQuery.trim().isNotEmpty(),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                        modifier = Modifier.height(52.dp)
                                    ) {
                                        Text("Validar", maxLines = 1)
                                    }
                                }
                                if (state.aiCatalogMatches.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        state.aiCatalogMatches.forEach { option ->
                                            val dotColor = rarityIndicatorColor(option.rarity, colors.isDark)
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(1.dp, colors.borderSubtle),
                                                modifier = Modifier.clickable { onSelectCatalogVehicle(option) }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(7.dp)
                                                            .background(dotColor, CircleShape)
                                                    )
                                                    Text(
                                                        text = option.displayName,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = colors.textPrimary,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Formulário Dinâmico por Categoria + Pré-Visualização Compacta
            val showForm = !isRouteCategory ||
                state.captureMode == CaptureModeOption.LOCAL ||
                state.showDetailsFormForLiveTrip ||
                state.isLocationFallbackActive ||
                state.recordingMetrics.status == RecordingStatus.FINISHED

            if (showForm) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = when (state.category) {
                            ContentCategory.ROAD_TRIP -> "DETALHES DA ROTA"
                            ContentCategory.CAR_SPOTTING -> "FICHA DO AUTOMÓVEL"
                            ContentCategory.MOTO_SPOTTING -> "FICHA DA MOTA"
                            ContentCategory.SCENIC_SPOT -> "DETALHES DO MIRADOURO"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )

                    if (isVehicleCategory) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = state.vehicleMake,
                                onValueChange = onVehicleMakeChanged,
                                label = { Text("Marca") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = state.vehicleModel,
                                onValueChange = onVehicleModelChanged,
                                label = { Text("Modelo") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = state.vehicleYearText,
                            onValueChange = onVehicleYearChanged,
                            label = { Text("Ano") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        val assignedRarity = state.rarity
                        if (assignedRarity != null) {
                            val dotColor = rarityIndicatorColor(assignedRarity, colors.isDark)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(dotColor, CircleShape)
                                )
                                Text(
                                    text = "Raridade atribuída: ${assignedRarity.labelPt}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = state.title,
                        onValueChange = onTitleChanged,
                        label = {
                            Text(
                                when (state.category) {
                                    ContentCategory.SCENIC_SPOT -> "Nome do Miradouro / Spot"
                                    ContentCategory.ROAD_TRIP -> "Nome da Rota"
                                    else -> "Título"
                                }
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = state.locationName,
                        onValueChange = onLocationNameChanged,
                        label = { Text("Localização") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = state.description,
                        onValueChange = onDescriptionChanged,
                        label = {
                            Text(
                                if (state.category == ContentCategory.MOTO_SPOTTING) {
                                    "Cilindrada / Notas"
                                } else {
                                    "Descrição"
                                }
                            )
                        },
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (isRouteCategory) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = state.distanceKmText,
                                onValueChange = onDistanceKmChanged,
                                label = { Text("Dist. km", maxLines = 1) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = state.avgSpeedText,
                                onValueChange = onAvgSpeedChanged,
                                label = { Text("Vel. km/h", maxLines = 1) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = state.maxGForceText,
                                onValueChange = onMaxGForceChanged,
                                label = { Text("Pico G", maxLines = 1) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                    // 5. Pré-Visualização Compacta Antes de Publicar
                    PublishFeedPreviewCard(state = state)

                    Spacer(modifier = Modifier.height(4.dp))

                    // Botões finais (Publicar / Guardar Alterações em Apex Blue + Guardar Rascunho secundário)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (state.editingContentId == null) {
                            OutlinedButton(
                                onClick = onSaveDraft,
                                enabled = !state.isSubmitting,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, colors.borderSubtle),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BookmarkAdd,
                                    contentDescription = "Guardar Rascunho",
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Rascunho", maxLines = 1)
                            }
                        }

                        Button(
                            onClick = onSubmitPublish,
                            enabled = !state.isSubmitting,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            if (state.isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = if (state.editingContentId != null) "Guardar Alterações" else "Publicar",
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PublishFeedPreviewCard(state: PublishUiState) {
    val colors = ApexDexThemeTokens.colors
    val firstPhoto = state.localImagePaths.firstOrNull()?.takeIf { File(it).exists() }
    val existingRemotePhoto = NetworkModule.resolveMediaUrl(state.existingRemoteMediaUrls.firstOrNull())
    val distKm = state.distanceKmText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val speed = state.avgSpeedText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val maxG = state.maxGForceText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val vehicleLabel = listOf(state.vehicleMake, state.vehicleModel, state.vehicleYearText)
        .filter { it.isNotBlank() }
        .joinToString(" ")

    val summaryLine = when (state.category) {
        ContentCategory.ROAD_TRIP -> buildList {
            if (distKm > 0.0) add(formatDistance(distKm))
            if (speed > 0.0) add(String.format(Locale.US, "%.0f km/h", speed))
            if (maxG > 0.0) add(String.format(Locale.US, "%.2f G", maxG))
        }.joinToString(" · ").ifBlank { state.locationName.ifBlank { "Telemetria por preencher" } }

        ContentCategory.CAR_SPOTTING, ContentCategory.MOTO_SPOTTING ->
            vehicleLabel.ifBlank { state.locationName.ifBlank { "Ficha de veículo" } }

        ContentCategory.SCENIC_SPOT ->
            state.locationName.ifBlank { "Localização por definir" }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "PRÉ-VISUALIZAÇÃO NO FEED",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceSecondary)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (firstPhoto != null) {
                AsyncImage(
                    model = File(firstPhoto),
                    contentDescription = "Capa",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface)
                )
            } else if (existingRemotePhoto != null) {
                AsyncImage(
                    model = existingRemotePhoto,
                    contentDescription = "Capa",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface)
                )
            } else {
                Image(
                    painter = painterResource(id = categoryDefaultDrawableRes(state.category)),
                    contentDescription = state.category.labelPt,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = state.category.labelPt.uppercase(),
                    style = TelemetryLabelStyle,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = state.title.ifBlank { vehicleLabel.ifBlank { "Sem título ainda" } },
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = summaryLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LiveStatItem(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = ApexDexThemeTokens.colors
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = TelemetryValueStyle, color = colors.textPrimary, maxLines = 1)
        Text(text = label, style = TelemetryLabelStyle, color = colors.textSecondary, maxLines = 1)
    }
}

private fun buildTelemetryOverlayLine(state: PublishUiState): String? {
    return when (state.category) {
        ContentCategory.ROAD_TRIP -> {
            val distKm = state.distanceKmText.replace(",", ".").toDoubleOrNull()
                ?.takeIf { it > 0.0 }
                ?: state.recordingMetrics.distanceKm.takeIf { it > 0.0 }
            val speedKmh = state.avgSpeedText.replace(",", ".").toDoubleOrNull()
                ?.takeIf { it > 0.0 }
                ?: state.recordingMetrics.avgSpeedKmh.takeIf { it > 0.0 }
            val maxG = state.maxGForceText.replace(",", ".").toDoubleOrNull()
                ?.takeIf { it > 0.0 }
                ?: state.recordingMetrics.maxGForce.takeIf { it > 0.0 }

            buildList {
                if (distKm != null) add(formatDistance(distKm))
                if (speedKmh != null) add(String.format(Locale.US, "%.0f km/h", speedKmh))
                if (maxG != null) add(String.format(Locale.US, "%.2f G", maxG).replace(".", ","))
            }.joinToString(" · ").takeIf { it.isNotBlank() }
        }

        ContentCategory.CAR_SPOTTING, ContentCategory.MOTO_SPOTTING -> {
            val makeModel = listOf(state.vehicleMake.trim(), state.vehicleModel.trim())
                .filter { it.isNotEmpty() }
                .joinToString(" ")
            val year = state.vehicleYearText.trim().takeIf { it.length == 4 }
            if (makeModel.isBlank()) {
                null
            } else {
                listOfNotNull(makeModel, year).joinToString(" · ")
            }
        }

        ContentCategory.SCENIC_SPOT -> null
    }
}

private fun hasLocationPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
}
