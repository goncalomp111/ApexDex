package com.apexdex.app.feature.publish

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apexdex.app.core.device.BatteryStatusProvider
import com.apexdex.app.core.device.NetworkStatusProvider
import com.apexdex.app.core.hardware.CatalogVehicleOption
import com.apexdex.app.core.hardware.LocationProvider
import com.apexdex.app.core.hardware.MediaFitMode
import com.apexdex.app.core.hardware.VehicleAiScanner
import com.apexdex.app.core.hardware.VehicleLabelExtractor
import com.apexdex.app.data.model.ContentCategory
import com.apexdex.app.data.model.LocalDraft
import com.apexdex.app.data.model.VehicleIdentificationResult
import com.apexdex.app.data.model.VehicleRarity
import com.apexdex.app.data.repository.AuthRepository
import com.apexdex.app.data.repository.ContentRepository
import com.apexdex.app.data.repository.PublishContentInput
import com.apexdex.app.data.repository.PublishOutcome
import com.apexdex.app.data.repository.UpdateContentInput
import com.apexdex.app.service.RecordingController
import com.apexdex.app.service.RecordingMetrics
import com.apexdex.app.service.RecordingStatus
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

enum class CaptureModeOption(val apiValue: String, val labelPt: String) {
    LIVE("LIVE", "Ao Vivo"),
    LOCAL("LOCAL", "Dados Locais")
}

data class PublishUiState(
    val isGuest: Boolean = false,
    val activeDraftId: Long? = null,
    val editingContentId: Int? = null,
    val existingRemoteMediaUrls: List<String> = emptyList(),
    val existingRemoteVideoUrl: String? = null,
    val captureMode: CaptureModeOption = CaptureModeOption.LIVE,
    val category: ContentCategory = ContentCategory.ROAD_TRIP,
    val title: String = "",
    val description: String = "",
    val locationName: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val distanceKmText: String = "",
    val avgSpeedText: String = "",
    val maxGForceText: String = "",
    val roadSmoothnessScore: Double = 0.0,
    val routePointsJson: String? = null,
    val localImagePath: String? = null,
    val localImagePaths: List<String> = emptyList(),
    val localVideoPath: String? = null,
    val videoFitMode: MediaFitMode = MediaFitMode.CROP,
    val includeTelemetryOverlay: Boolean = false,
    val vehicleMake: String = "",
    val vehicleModel: String = "",
    val vehicleYearText: String = "",
    val rarity: VehicleRarity? = null,
    val isIdentifyingVehicle: Boolean = false,
    val aiSuggestion: VehicleIdentificationResult? = null,
    val aiConfirmQuery: String = "",
    val aiCatalogMatches: List<CatalogVehicleOption> = emptyList(),
    val isLocationFallbackActive: Boolean = false,
    val recordingMetrics: RecordingMetrics = RecordingMetrics(),
    val showDetailsFormForLiveTrip: Boolean = false,
    val pendingUploadsCount: Int = 0,
    val isOffline: Boolean = false,
    val isLowBattery: Boolean = false,
    val batteryPercent: Int = 100,
    val isSubmitting: Boolean = false,
    val statusBannerMessage: String? = null,
    val errorMessage: String? = null,
    val publishedContentId: Int? = null
)

private data class PublishFormState(
    val activeDraftId: Long? = null,
    val editingContentId: Int? = null,
    val existingRemoteMediaUrls: List<String> = emptyList(),
    val existingRemoteVideoUrl: String? = null,
    val captureMode: CaptureModeOption = CaptureModeOption.LIVE,
    val category: ContentCategory = ContentCategory.ROAD_TRIP,
    val title: String = "",
    val description: String = "",
    val locationName: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val distanceKmText: String = "",
    val avgSpeedText: String = "",
    val maxGForceText: String = "",
    val roadSmoothnessScore: Double = 0.0,
    val routePointsJson: String? = null,
    val localImagePaths: List<String> = emptyList(),
    val localVideoPath: String? = null,
    val videoFitMode: MediaFitMode = MediaFitMode.CROP,
    val includeTelemetryOverlay: Boolean = false,
    val vehicleMake: String = "",
    val vehicleModel: String = "",
    val vehicleYearText: String = "",
    val rarity: VehicleRarity? = null,
    val isIdentifyingVehicle: Boolean = false,
    val aiSuggestion: VehicleIdentificationResult? = null,
    val aiConfirmQuery: String = "",
    val lastVisualLabels: List<String> = emptyList(),
    val lastOcrTokens: List<String> = emptyList(),
    val isLocationFallbackActive: Boolean = false,
    val showDetailsFormForLiveTrip: Boolean = false,
    val isSubmitting: Boolean = false,
    val statusBannerMessage: String? = null,
    val errorMessage: String? = null,
    val publishedContentId: Int? = null
)

class PublishViewModel(
    private val contentRepository: ContentRepository,
    authRepository: AuthRepository,
    private val recordingCoordinator: RecordingController,
    private val locationTracker: LocationProvider,
    networkStatusProvider: NetworkStatusProvider,
    batteryStatusProvider: BatteryStatusProvider,
    private val vehicleLabelExtractor: VehicleLabelExtractor? = null,
    initialDraftId: Long? = null,
    initialEditContentId: Int? = null
) : ViewModel() {

    private val formState = MutableStateFlow(PublishFormState())

    private val environmentFlow = combine(
        authRepository.sessionFlow,
        contentRepository.observePendingUploadsCount(),
        networkStatusProvider.networkStatus,
        batteryStatusProvider.batteryState
    ) { session, pendingCount, network, battery ->
        EnvSnapshot(
            isGuest = !session.isLoggedIn,
            pendingCount = pendingCount,
            isOffline = !network.isConnected,
            isLowBattery = battery.isLowBattery,
            batteryPercent = battery.levelPercent
        )
    }

    val uiState: StateFlow<PublishUiState> = combine(
        formState,
        recordingCoordinator.metrics,
        environmentFlow
    ) { form, metrics, env ->
        PublishUiState(
            isGuest = env.isGuest,
            activeDraftId = form.activeDraftId,
            editingContentId = form.editingContentId,
            existingRemoteMediaUrls = form.existingRemoteMediaUrls,
            existingRemoteVideoUrl = form.existingRemoteVideoUrl,
            captureMode = form.captureMode,
            category = form.category,
            title = form.title,
            description = form.description,
            locationName = form.locationName,
            latitude = form.latitude,
            longitude = form.longitude,
            distanceKmText = form.distanceKmText,
            avgSpeedText = form.avgSpeedText,
            maxGForceText = form.maxGForceText,
            roadSmoothnessScore = form.roadSmoothnessScore,
            routePointsJson = form.routePointsJson,
            localImagePath = form.localImagePaths.firstOrNull(),
            localImagePaths = form.localImagePaths,
            localVideoPath = form.localVideoPath,
            videoFitMode = form.videoFitMode,
            includeTelemetryOverlay = form.includeTelemetryOverlay,
            vehicleMake = form.vehicleMake,
            vehicleModel = form.vehicleModel,
            vehicleYearText = form.vehicleYearText,
            rarity = form.rarity,
            isIdentifyingVehicle = form.isIdentifyingVehicle,
            aiSuggestion = form.aiSuggestion,
            aiConfirmQuery = form.aiConfirmQuery,
            aiCatalogMatches = if (form.aiSuggestion != null && !form.aiSuggestion.isExactMatch) {
                VehicleAiScanner.searchCatalog(form.aiConfirmQuery, form.category)
            } else {
                emptyList()
            },
            isLocationFallbackActive = form.isLocationFallbackActive,
            recordingMetrics = metrics,
            showDetailsFormForLiveTrip = form.showDetailsFormForLiveTrip,
            pendingUploadsCount = env.pendingCount,
            isOffline = env.isOffline,
            isLowBattery = env.isLowBattery,
            batteryPercent = env.batteryPercent,
            isSubmitting = form.isSubmitting,
            statusBannerMessage = form.statusBannerMessage,
            errorMessage = form.errorMessage,
            publishedContentId = form.publishedContentId
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PublishUiState()
    )

    init {
        if (initialEditContentId != null) {
            loadContentForEdit(initialEditContentId)
        } else if (initialDraftId != null) {
            loadDraft(initialDraftId)
        }
    }

    fun loadContentForEdit(contentId: Int) {
        viewModelScope.launch {
            var existing = contentRepository.getContentByIdOnce(contentId)
            if (existing == null) {
                contentRepository.refreshContentDetail(contentId)
                existing = contentRepository.getContentByIdOnce(contentId)
            }
            val item = existing ?: return@launch
            formState.value = PublishFormState(
                editingContentId = item.id,
                existingRemoteMediaUrls = item.allImageUrls,
                existingRemoteVideoUrl = item.videoUrl,
                videoFitMode = MediaFitMode.fromUrlFragment(item.videoUrl),
                captureMode = CaptureModeOption.LOCAL,
                category = item.category,
                title = item.title,
                description = item.description,
                locationName = item.locationName.orEmpty(),
                latitude = item.latitude,
                longitude = item.longitude,
                distanceKmText = if (item.distanceKm > 0.0) String.format(Locale.US, "%.2f", item.distanceKm) else "",
                avgSpeedText = if (item.avgSpeedKmh > 0.0) String.format(Locale.US, "%.1f", item.avgSpeedKmh) else "",
                maxGForceText = if (item.maxGForce > 0.0) String.format(Locale.US, "%.2f", item.maxGForce) else "",
                roadSmoothnessScore = item.roadSmoothness,
                routePointsJson = item.routePointsJson,
                vehicleMake = item.vehicleMake.orEmpty(),
                vehicleModel = item.vehicleModel.orEmpty(),
                vehicleYearText = item.vehicleYear?.toString().orEmpty(),
                rarity = item.rarity,
                showDetailsFormForLiveTrip = true,
                statusBannerMessage = "Modo edição — altera os campos e guarda."
            )
        }
    }

    fun loadDraft(draftId: Long) {
        viewModelScope.launch {
            val draft = contentRepository.getDraftById(draftId) ?: return@launch
            val mode = if (draft.captureMode.equals("LIVE", ignoreCase = true)) {
                CaptureModeOption.LIVE
            } else {
                CaptureModeOption.LOCAL
            }
            formState.value = PublishFormState(
                activeDraftId = draft.localId,
                captureMode = mode,
                category = draft.category,
                title = draft.title,
                description = draft.description,
                locationName = draft.locationName.orEmpty(),
                latitude = draft.latitude,
                longitude = draft.longitude,
                distanceKmText = if (draft.distanceKm > 0.0) String.format(Locale.US, "%.2f", draft.distanceKm) else "",
                avgSpeedText = if (draft.avgSpeedKmh > 0.0) String.format(Locale.US, "%.1f", draft.avgSpeedKmh) else "",
                maxGForceText = if (draft.maxGForce > 0.0) String.format(Locale.US, "%.2f", draft.maxGForce) else "",
                roadSmoothnessScore = draft.roadSmoothness,
                routePointsJson = draft.routePointsJson,
                localImagePaths = draft.mediaPaths,
                localVideoPath = draft.videoPath,
                videoFitMode = MediaFitMode.fromUrlFragment(draft.videoPath),
                vehicleMake = draft.vehicleMake.orEmpty(),
                vehicleModel = draft.vehicleModel.orEmpty(),
                vehicleYearText = draft.vehicleYear?.toString().orEmpty(),
                rarity = draft.rarity,
                showDetailsFormForLiveTrip = true,
                statusBannerMessage = "Rascunho carregado — pronto a editar ou publicar."
            )
        }
    }

    fun setCaptureMode(mode: CaptureModeOption) {
        formState.update {
            it.copy(
                captureMode = mode,
                errorMessage = null,
                statusBannerMessage = null,
                showDetailsFormForLiveTrip = mode == CaptureModeOption.LOCAL
            )
        }
    }

    fun setCategory(category: ContentCategory) {
        val isVehicle = category == ContentCategory.CAR_SPOTTING || category == ContentCategory.MOTO_SPOTTING
        formState.update {
            it.copy(
                category = category,
                rarity = if (isVehicle) it.rarity else null,
                aiSuggestion = null,
                errorMessage = null,
                statusBannerMessage = null
            )
        }
    }

    fun onTitleChanged(v: String) = formState.update { it.copy(title = v, errorMessage = null) }
    fun onDescriptionChanged(v: String) = formState.update { it.copy(description = v, errorMessage = null) }
    fun onLocationNameChanged(v: String) = formState.update { it.copy(locationName = v) }
    fun onDistanceKmChanged(v: String) = formState.update { it.copy(distanceKmText = v) }
    fun onAvgSpeedChanged(v: String) = formState.update { it.copy(avgSpeedText = v) }
    fun onMaxGForceChanged(v: String) = formState.update { it.copy(maxGForceText = v) }
    fun onVehicleMakeChanged(v: String) = formState.update { it.copy(vehicleMake = v) }
    fun onVehicleModelChanged(v: String) = formState.update { it.copy(vehicleModel = v) }
    fun onVehicleYearChanged(v: String) = formState.update { it.copy(vehicleYearText = v) }
    fun setRarity(r: VehicleRarity) = formState.update { it.copy(rarity = r) }

    fun activateLocationFallback() {
        formState.update {
            it.copy(
                isLocationFallbackActive = true,
                showDetailsFormForLiveTrip = true,
                statusBannerMessage = "Permissão de localização recusada — preenchimento manual ativado."
            )
        }
    }

    fun onRecordingStarted() {
        recordingCoordinator.startFresh()
        formState.update {
            it.copy(
                isLocationFallbackActive = false,
                showDetailsFormForLiveTrip = false,
                statusBannerMessage = null,
                errorMessage = null
            )
        }
    }

    fun togglePauseRecording() {
        val status = recordingCoordinator.metrics.value.status
        if (status == RecordingStatus.RECORDING) {
            recordingCoordinator.pause()
        } else if (status == RecordingStatus.PAUSED) {
            recordingCoordinator.resume()
        }
    }

    fun finishRecordingAndFillDetails() {
        recordingCoordinator.finish()
        val m = recordingCoordinator.metrics.value
        formState.update {
            it.copy(
                showDetailsFormForLiveTrip = true,
                distanceKmText = String.format(Locale.US, "%.2f", m.distanceKm),
                avgSpeedText = String.format(Locale.US, "%.1f", m.avgSpeedKmh),
                maxGForceText = String.format(Locale.US, "%.2f", m.maxGForce),
                roadSmoothnessScore = m.smoothnessScore,
                latitude = m.lastLatitude ?: it.latitude,
                longitude = m.lastLongitude ?: it.longitude,
                routePointsJson = m.toRoutePointsJson()
            )
        }
    }

    fun onImageCompressed(path: String?) {
        if (path == null) {
            formState.update { it.copy(errorMessage = "Não foi possível processar a imagem selecionada.") }
            return
        }
        formState.update {
            val updated = (it.localImagePaths + path).distinct().take(5)
            it.copy(localImagePaths = updated, aiSuggestion = null, errorMessage = null)
        }
    }

    fun onImagesCompressed(paths: List<String>) {
        val valid = paths.filter { it.isNotBlank() }
        if (valid.isEmpty()) {
            formState.update { it.copy(errorMessage = "Não foi possível processar as imagens selecionadas.") }
            return
        }
        formState.update {
            val updated = (it.localImagePaths + valid).distinct().take(5)
            it.copy(localImagePaths = updated, aiSuggestion = null, errorMessage = null)
        }
    }

    fun removeImageAt(index: Int) {
        formState.update { state ->
            if (index !in state.localImagePaths.indices) return@update state
            val updated = state.localImagePaths.toMutableList().apply { removeAt(index) }
            state.copy(localImagePaths = updated, aiSuggestion = null)
        }
    }

    fun replaceImageAt(index: Int, newPath: String) {
        if (newPath.isBlank()) return
        formState.update { state ->
            if (index !in state.localImagePaths.indices) return@update state
            val updated = state.localImagePaths.toMutableList().apply { set(index, newPath) }
            state.copy(
                localImagePaths = updated,
                aiSuggestion = if (index == 0) null else state.aiSuggestion,
                statusBannerMessage = "Enquadramento 3:4 aplicado.",
                errorMessage = null
            )
        }
    }

    fun onVideoAttached(path: String?) {
        if (path == null) {
            formState.update { it.copy(errorMessage = "Não foi possível anexar o vídeo selecionado.") }
            return
        }
        formState.update { state ->
            val clean = path.substringBefore("#")
            val withFragment = "$clean#fit=${state.videoFitMode.fragmentValue}"
            state.copy(
                localVideoPath = withFragment,
                statusBannerMessage = "Vídeo anexado à publicação.",
                errorMessage = null
            )
        }
    }

    fun setVideoFitMode(mode: MediaFitMode) {
        formState.update { state ->
            val updatedVideo = state.localVideoPath?.let { existing ->
                "${existing.substringBefore("#")}#fit=${mode.fragmentValue}"
            }
            state.copy(
                videoFitMode = mode,
                localVideoPath = updatedVideo,
                statusBannerMessage = "Enquadramento do vídeo: ${mode.labelPt}."
            )
        }
    }

    fun setIncludeTelemetryOverlay(enabled: Boolean) {
        formState.update { it.copy(includeTelemetryOverlay = enabled) }
    }

    fun clearVideo() {
        formState.update { it.copy(localVideoPath = null) }
    }

    fun stampCurrentLocation() {
        viewModelScope.launch {
            val pt = locationTracker.getCurrentLocation()
            if (pt != null) {
                formState.update {
                    it.copy(
                        latitude = pt.latitude,
                        longitude = pt.longitude,
                        statusBannerMessage = String.format(
                            Locale.US,
                            "Localização GPS carimbada (%.4f, %.4f).",
                            pt.latitude,
                            pt.longitude
                        )
                    )
                }
            }
        }
    }

    fun clearLocation() {
        formState.update {
            it.copy(
                latitude = null,
                longitude = null,
                statusBannerMessage = "Localização GPS removida."
            )
        }
    }

    fun identifyVehicleWithAi() {
        val state = formState.value
        val photoPath = state.localImagePaths.firstOrNull()
        if (photoPath.isNullOrBlank()) {
            formState.update { it.copy(errorMessage = "Seleciona primeiro uma fotografia do veículo.") }
            return
        }
        viewModelScope.launch {
            formState.update { it.copy(isIdentifyingVehicle = true, errorMessage = null) }
            val (scanData, preparedUploadPath) = coroutineScope {
                val ocrDeferred = async { vehicleLabelExtractor?.extractVisualData(photoPath) }
                val uploadDeferred = async {
                    vehicleLabelExtractor?.prepareImageForUpload(photoPath)?.absolutePath ?: photoPath
                }
                ocrDeferred.await() to uploadDeferred.await()
            }
            val labels = scanData?.labels ?: emptyList()
            val ocrTokens = scanData?.ocrTokens ?: emptyList()
            val hint = listOf(state.title, state.vehicleMake, state.vehicleModel, state.description)
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .ifBlank { null }
            val result = contentRepository.identifyVehicle(
                imagePath = preparedUploadPath,
                labels = labels,
                ocrText = ocrTokens,
                hint = hint,
                category = state.category
            )
            result.fold(
                onSuccess = { suggestion ->
                    formState.update {
                        it.copy(
                            isIdentifyingVehicle = false,
                            aiSuggestion = suggestion,
                            aiConfirmQuery = "",
                            lastVisualLabels = labels,
                            lastOcrTokens = ocrTokens
                        )
                    }
                },
                onFailure = { err ->
                    formState.update {
                        it.copy(
                            isIdentifyingVehicle = false,
                            errorMessage = err.message ?: "Não foi possível identificar o veículo."
                        )
                    }
                }
            )
        }
    }

    fun onAiConfirmQueryChanged(query: String) {
        formState.update { it.copy(aiConfirmQuery = query) }
    }

    fun selectCatalogVehicle(option: CatalogVehicleOption) {
        formState.update {
            it.copy(
                vehicleMake = option.make,
                vehicleModel = option.model,
                vehicleYearText = option.year.toString(),
                rarity = option.rarity,
                title = it.title.ifBlank { option.displayName },
                aiSuggestion = VehicleIdentificationResult(
                    vehicleMake = option.make,
                    vehicleModel = option.model,
                    vehicleYear = option.year,
                    rarity = option.rarity,
                    confidence = 0.96,
                    isExactMatch = true,
                    detectedTypeLabel = if (option.category == ContentCategory.MOTO_SPOTTING) "Motociclo" else "Automóvel",
                    source = "pokedex-confirmed"
                ),
                aiConfirmQuery = "",
                statusBannerMessage = "${option.displayName} · Raridade: ${option.rarity.labelPt}."
            )
        }
    }

    fun confirmAiQueryRarity() {
        val state = formState.value
        val typed = state.aiConfirmQuery.trim()
        if (typed.isEmpty()) return
        viewModelScope.launch {
            formState.update { it.copy(isIdentifyingVehicle = true, errorMessage = null) }
            val result = contentRepository.identifyVehicle(
                imagePath = null,
                labels = state.lastVisualLabels,
                ocrText = state.lastOcrTokens,
                hint = typed,
                category = state.category
            )
            result.fold(
                onSuccess = { suggestion ->
                    if (suggestion.isExactMatch && !suggestion.vehicleMake.isNullOrBlank()) {
                        formState.update {
                            it.copy(
                                isIdentifyingVehicle = false,
                                aiSuggestion = suggestion,
                                vehicleMake = suggestion.vehicleMake,
                                vehicleModel = suggestion.vehicleModel.orEmpty(),
                                vehicleYearText = suggestion.vehicleYear?.toString().orEmpty(),
                                rarity = suggestion.rarity,
                                title = it.title.ifBlank { "${suggestion.vehicleMake} ${suggestion.vehicleModel.orEmpty()}".trim() },
                                aiConfirmQuery = "",
                                statusBannerMessage = "${suggestion.vehicleMake} ${suggestion.vehicleModel.orEmpty()} · ${suggestion.rarity.labelPt}."
                            )
                        }
                    } else {
                        val parts = typed.split(" ", limit = 2)
                        val make = parts.firstOrNull().orEmpty()
                        val model = parts.getOrNull(1).orEmpty()
                        formState.update {
                            it.copy(
                                isIdentifyingVehicle = false,
                                vehicleMake = make,
                                vehicleModel = model,
                                rarity = suggestion.rarity,
                                title = it.title.ifBlank { typed },
                                aiConfirmQuery = "",
                                statusBannerMessage = "$typed · Raridade estimada: ${suggestion.rarity.labelPt}."
                            )
                        }
                    }
                },
                onFailure = {
                    formState.update { it.copy(isIdentifyingVehicle = false) }
                }
            )
        }
    }

    fun applyAiSuggestion() {
        val suggestion = formState.value.aiSuggestion ?: return
        formState.update {
            if (suggestion.isExactMatch && !suggestion.vehicleMake.isNullOrBlank()) {
                val fullName = listOfNotNull(suggestion.vehicleMake, suggestion.vehicleModel).joinToString(" ")
                it.copy(
                    vehicleMake = suggestion.vehicleMake,
                    vehicleModel = suggestion.vehicleModel.orEmpty(),
                    vehicleYearText = suggestion.vehicleYear?.toString() ?: it.vehicleYearText,
                    rarity = suggestion.rarity,
                    title = it.title.ifBlank { fullName },
                    statusBannerMessage = "Aplicado: $fullName (${suggestion.rarity.labelPt})."
                )
            } else {
                it.copy(
                    rarity = suggestion.rarity,
                    statusBannerMessage = "Raridade estimada aplicada (${suggestion.rarity.labelPt})."
                )
            }
        }
    }

    fun resetForm(
        statusBannerMessage: String? = null,
        publishedContentId: Int? = null
    ) {
        recordingCoordinator.reset()
        formState.value = PublishFormState(
            statusBannerMessage = statusBannerMessage,
            publishedContentId = publishedContentId
        )
    }

    fun saveDraft() {
        val state = uiState.value
        if (state.isGuest) {
            formState.update { it.copy(errorMessage = "Inicia sessão para guardar rascunhos.") }
            return
        }
        val distanceKm = state.distanceKmText.replace(",", ".").toDoubleOrNull() ?: 0.0
        val avgSpeed = state.avgSpeedText.replace(",", ".").toDoubleOrNull() ?: 0.0
        val maxG = state.maxGForceText.replace(",", ".").toDoubleOrNull() ?: 0.0
        val vehicleYear = state.vehicleYearText.trim().toIntOrNull()
        val isVehicleCategory =
            state.category == ContentCategory.CAR_SPOTTING || state.category == ContentCategory.MOTO_SPOTTING

        viewModelScope.launch {
            contentRepository.saveDraft(
                LocalDraft(
                    localId = state.activeDraftId ?: 0L,
                    title = state.title.trim(),
                    description = state.description.trim(),
                    category = state.category,
                    captureMode = state.captureMode.apiValue,
                    mediaPaths = state.localImagePaths,
                    videoPath = state.localVideoPath,
                    latitude = state.latitude,
                    longitude = state.longitude,
                    locationName = state.locationName.trim().takeIf { it.isNotEmpty() },
                    distanceKm = distanceKm,
                    avgSpeedKmh = avgSpeed,
                    maxGForce = maxG,
                    roadSmoothness = state.roadSmoothnessScore,
                    routePointsJson = state.routePointsJson,
                    vehicleMake = state.vehicleMake.trim().takeIf { it.isNotEmpty() },
                    vehicleModel = state.vehicleModel.trim().takeIf { it.isNotEmpty() },
                    vehicleYear = vehicleYear,
                    rarity = if (isVehicleCategory) state.rarity else null
                )
            )
            resetForm(statusBannerMessage = "Rascunho guardado localmente no teu perfil!")
        }
    }

    fun clearPublishedEvent() {
        formState.update { it.copy(publishedContentId = null) }
    }

    fun submitPublish(overridePrimaryImagePath: String? = null) {
        val state = uiState.value
        if (state.isGuest) {
            formState.update { it.copy(errorMessage = "Inicia sessão para publicar conteúdos.") }
            return
        }
        if (state.title.trim().length < 2 || state.description.isBlank()) {
            formState.update { it.copy(errorMessage = "Título (mín. 2 carateres) e descrição são obrigatórios.") }
            return
        }

        val distanceKm = state.distanceKmText.replace(",", ".").toDoubleOrNull() ?: 0.0
        val avgSpeed = state.avgSpeedText.replace(",", ".").toDoubleOrNull() ?: 0.0
        val maxG = state.maxGForceText.replace(",", ".").toDoubleOrNull() ?: 0.0
        val vehicleYear = state.vehicleYearText.trim().toIntOrNull()
        val isVehicleCategory =
            state.category == ContentCategory.CAR_SPOTTING || state.category == ContentCategory.MOTO_SPOTTING
        val effectiveImagePaths = if (!overridePrimaryImagePath.isNullOrBlank() && state.localImagePaths.isNotEmpty()) {
            listOf(overridePrimaryImagePath) + state.localImagePaths.drop(1)
        } else {
            state.localImagePaths
        }

        viewModelScope.launch {
            formState.update { it.copy(isSubmitting = true, errorMessage = null, statusBannerMessage = null) }
            val editId = state.editingContentId
            if (editId != null) {
                val updateRes = contentRepository.updateContent(
                    contentId = editId,
                    input = UpdateContentInput(
                        title = state.title,
                        description = state.description,
                        category = state.category,
                        locationName = state.locationName,
                        latitude = state.latitude,
                        longitude = state.longitude,
                        distanceKm = distanceKm,
                        avgSpeedKmh = avgSpeed,
                        maxGForce = maxG,
                        roadSmoothness = state.roadSmoothnessScore,
                        vehicleMake = state.vehicleMake,
                        vehicleModel = state.vehicleModel,
                        vehicleYear = vehicleYear,
                        rarity = if (isVehicleCategory) state.rarity else null,
                        newLocalImagePaths = effectiveImagePaths,
                        existingMediaUrls = state.existingRemoteMediaUrls,
                        newLocalVideoPath = state.localVideoPath,
                        existingVideoUrl = state.existingRemoteVideoUrl
                    )
                )
                updateRes.fold(
                    onSuccess = { updated ->
                        resetForm(
                            statusBannerMessage = "Publicação atualizada!",
                            publishedContentId = updated.id
                        )
                    },
                    onFailure = { err ->
                        formState.update {
                            it.copy(
                                isSubmitting = false,
                                errorMessage = err.message ?: "Erro ao atualizar publicação."
                            )
                        }
                    }
                )
                return@launch
            }

            val result = contentRepository.publishContent(
                PublishContentInput(
                    title = state.title,
                    description = state.description,
                    category = state.category,
                    captureMode = state.captureMode.apiValue,
                    localImagePath = effectiveImagePaths.firstOrNull(),
                    localImagePaths = effectiveImagePaths,
                    localVideoPath = state.localVideoPath,
                    latitude = state.latitude,
                    longitude = state.longitude,
                    locationName = state.locationName,
                    distanceKm = distanceKm,
                    avgSpeedKmh = avgSpeed,
                    maxGForce = maxG,
                    roadSmoothness = state.roadSmoothnessScore,
                    routePointsJson = state.routePointsJson,
                    vehicleMake = state.vehicleMake,
                    vehicleModel = state.vehicleModel,
                    vehicleYear = vehicleYear,
                    rarity = if (isVehicleCategory) state.rarity else null
                )
            )

            result.fold(
                onSuccess = { outcome ->
                    state.activeDraftId?.let { contentRepository.deleteDraft(it) }
                    when (outcome) {
                        is PublishOutcome.PublishedOnline -> {
                            resetForm(
                                statusBannerMessage = "Publicado com sucesso!",
                                publishedContentId = outcome.item.id
                            )
                        }
                        is PublishOutcome.SavedOffline -> {
                            resetForm(
                                statusBannerMessage = "Guardado offline — será publicado automaticamente quando houver ligação."
                            )
                        }
                    }
                },
                onFailure = { err ->
                    formState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = err.message ?: "Erro ao publicar conteúdo."
                        )
                    }
                }
            )
        }
    }

    private data class EnvSnapshot(
        val isGuest: Boolean,
        val pendingCount: Int,
        val isOffline: Boolean,
        val isLowBattery: Boolean,
        val batteryPercent: Int
    )
}
