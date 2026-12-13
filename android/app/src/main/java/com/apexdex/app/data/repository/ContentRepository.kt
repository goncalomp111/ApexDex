package com.apexdex.app.data.repository

import com.apexdex.app.core.database.ContentDao
import com.apexdex.app.core.database.DraftDao
import com.apexdex.app.core.database.PendingUploadDao
import com.apexdex.app.core.database.PendingUploadEntity
import com.apexdex.app.core.device.NetworkStatusProvider
import com.apexdex.app.core.hardware.VehicleAiScanner
import com.apexdex.app.core.network.ApexDexApiService
import com.apexdex.app.core.network.ContentCreateRequestDto
import com.apexdex.app.core.network.ContentUpdateRequestDto
import com.apexdex.app.core.network.VehicleIdentifyRequestDto
import com.apexdex.app.data.model.ContentCategory
import com.apexdex.app.data.model.ContentItem
import com.apexdex.app.data.model.LocalDraft
import com.apexdex.app.data.model.SortOption
import com.apexdex.app.data.model.VehicleIdentificationResult
import com.apexdex.app.data.model.VehicleRarity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import java.io.File

data class SyncPendingResult(
    val syncedCount: Int = 0,
    val failedCount: Int = 0,
    val lastError: String? = null
)

sealed interface PublishOutcome {
    data class PublishedOnline(val item: ContentItem) : PublishOutcome
    data class SavedOffline(val localId: Long) : PublishOutcome
}

data class PublishContentInput(
    val title: String,
    val description: String,
    val category: ContentCategory,
    val captureMode: String,
    val localImagePath: String?,
    val localImagePaths: List<String> = listOfNotNull(localImagePath),
    val localVideoPath: String? = null,
    val latitude: Double?,
    val longitude: Double?,
    val locationName: String?,
    val distanceKm: Double,
    val avgSpeedKmh: Double,
    val maxGForce: Double,
    val roadSmoothness: Double,
    val routePointsJson: String?,
    val vehicleMake: String?,
    val vehicleModel: String?,
    val vehicleYear: Int?,
    val rarity: VehicleRarity?
)

data class UpdateContentInput(
    val title: String,
    val description: String,
    val category: ContentCategory,
    val locationName: String?,
    val latitude: Double?,
    val longitude: Double?,
    val distanceKm: Double,
    val avgSpeedKmh: Double,
    val maxGForce: Double,
    val roadSmoothness: Double,
    val vehicleMake: String?,
    val vehicleModel: String?,
    val vehicleYear: Int?,
    val rarity: VehicleRarity?,
    val newLocalImagePaths: List<String> = emptyList(),
    val existingMediaUrls: List<String> = emptyList(),
    val newLocalVideoPath: String? = null,
    val existingVideoUrl: String? = null
)

interface ContentRepository {
    fun observeAllContents(): Flow<List<ContentItem>>
    fun observePersonalizedFeed(): Flow<List<ContentItem>>
    fun observeUserContents(userId: Int): Flow<List<ContentItem>>
    fun observeContentById(contentId: Int): Flow<ContentItem?>
    suspend fun getContentByIdOnce(contentId: Int): ContentItem? = null
    fun observePendingUploadsCount(): Flow<Int>
    fun observeDrafts(): Flow<List<LocalDraft>> = flowOf(emptyList())

    suspend fun getDraftById(localId: Long): LocalDraft? = null
    suspend fun saveDraft(draft: LocalDraft): Long = 0L
    suspend fun deleteDraft(localId: Long) = Unit

    suspend fun refreshContents(
        category: ContentCategory? = null,
        query: String? = null,
        sortBy: SortOption = SortOption.RECENT,
        userId: Int? = null
    ): Result<List<String>>

    suspend fun refreshPersonalizedFeed(interests: Set<String> = emptySet()): Result<List<String>>
    suspend fun refreshContentDetail(contentId: Int): Result<Unit>
    suspend fun recordViewNonBlocking(contentId: Int)
    suspend fun publishContent(input: PublishContentInput): Result<PublishOutcome>
    suspend fun updateContent(contentId: Int, input: UpdateContentInput): Result<ContentItem> =
        Result.failure(UnsupportedOperationException())
    suspend fun deleteContent(contentId: Int): Result<Unit> =
        Result.failure(UnsupportedOperationException())
    suspend fun syncPendingUploadsNow(): SyncPendingResult = SyncPendingResult()

    suspend fun identifyVehicle(
        imagePath: String? = null,
        labels: List<String> = emptyList(),
        ocrText: List<String> = emptyList(),
        hint: String? = null,
        category: ContentCategory
    ): Result<VehicleIdentificationResult> =
        Result.success(VehicleAiScanner.identifyOfflineFallback(labels, ocrText, hint, category))
}

class DefaultContentRepository(
    private val api: ApexDexApiService,
    private val contentDao: ContentDao,
    private val pendingUploadDao: PendingUploadDao,
    private val draftDao: DraftDao,
    private val networkStatusProvider: NetworkStatusProvider,
    private val scheduleOfflineSync: () -> Unit
) : ContentRepository {
    private val syncMutex = Mutex()
    override fun observeAllContents(): Flow<List<ContentItem>> =
        contentDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observePersonalizedFeed(): Flow<List<ContentItem>> =
        contentDao.observePersonalized().map { list -> list.map { it.toDomain() } }

    override fun observeUserContents(userId: Int): Flow<List<ContentItem>> =
        contentDao.observeByAuthor(userId).map { list -> list.map { it.toDomain() } }

    override fun observeContentById(contentId: Int): Flow<ContentItem?> =
        contentDao.observeById(contentId).map { it?.toDomain() }

    override suspend fun getContentByIdOnce(contentId: Int): ContentItem? = withContext(Dispatchers.IO) {
        contentDao.getByIdOnce(contentId)?.toDomain()
    }

    override fun observePendingUploadsCount(): Flow<Int> =
        pendingUploadDao.observeAll().map { it.size }

    override fun observeDrafts(): Flow<List<LocalDraft>> =
        draftDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getDraftById(localId: Long): LocalDraft? = withContext(Dispatchers.IO) {
        draftDao.getById(localId)?.toDomain()
    }

    override suspend fun saveDraft(draft: LocalDraft): Long = withContext(Dispatchers.IO) {
        draftDao.upsert(draft.copy(updatedAtMs = System.currentTimeMillis()).toEntity())
    }

    override suspend fun deleteDraft(localId: Long) = withContext(Dispatchers.IO) {
        draftDao.deleteById(localId)
    }

    override suspend fun refreshContents(
        category: ContentCategory?,
        query: String?,
        sortBy: SortOption,
        userId: Int?
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val response = api.getContents(
                category = category?.apiValue,
                query = query?.takeIf { it.isNotBlank() },
                sortBy = sortBy.apiValue,
                userId = userId,
                limit = 100
            )
            contentDao.upsertAll(
                response.items.map { it.toEntity(isPersonalized = false, relevanceScore = 0.0) }
            )
            response.degradedServices
        }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
    }

    override suspend fun refreshPersonalizedFeed(
        interests: Set<String>
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val interestsCsv = interests.takeIf { it.isNotEmpty() }?.joinToString(",")
            val response = api.getPersonalizedFeed(interests = interestsCsv, limit = 100)
            contentDao.clearPersonalizedFlags()
            contentDao.upsertAll(
                response.items.map {
                    it.toEntity(
                        isPersonalized = true,
                        relevanceScore = it.relevanceScore ?: 0.0
                    )
                }
            )
            response.degradedServices
        }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
    }

    override suspend fun refreshContentDetail(contentId: Int): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val dto = api.getContentDetail(contentId)
            val existing = contentDao.getByIdOnce(contentId)
            val entity = dto.toEntity()
            val preservedViews = maxOf(existing?.viewsCount ?: 0, entity.viewsCount)
            contentDao.upsert(entity.copy(viewsCount = preservedViews))
            Unit
        }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
    }

    override suspend fun recordViewNonBlocking(contentId: Int) {
        if (contentId <= 0) return
        withContext(Dispatchers.IO) {
            runCatching {
                val res = api.recordView(contentId)
                if (res.viewsCount > 0) {
                    contentDao.updateViewsCount(contentId, res.viewsCount)
                }
            }
        }
    }

    override suspend fun identifyVehicle(
        imagePath: String?,
        labels: List<String>,
        ocrText: List<String>,
        hint: String?,
        category: ContentCategory
    ): Result<VehicleIdentificationResult> = withContext(Dispatchers.IO) {
        if (networkStatusProvider.networkStatus.value.isConnected) {
            val remote = runCatching {
                val textPlain = "text/plain".toMediaTypeOrNull()
                val imagePart = imagePath
                    ?.takeIf { it.isNotBlank() }
                    ?.let { File(it) }
                    ?.takeIf { it.exists() && it.length() > 0L }
                    ?.let { file ->
                        val mime = inferImageMimeType(file.name)
                        MultipartBody.Part.createFormData(
                            "image",
                            file.name,
                            file.asRequestBody(mime.toMediaTypeOrNull())
                        )
                    }
                val categoryBody = category.apiValue.toRequestBody(textPlain)
                val ocrBody = ocrText
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .takeIf { it.isNotEmpty() }
                    ?.joinToString("\n")
                    ?.toRequestBody(textPlain)
                val hintBody = hint
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.toRequestBody(textPlain)
                val labelsBody = labels
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .takeIf { it.isNotEmpty() }
                    ?.joinToString(",")
                    ?.toRequestBody(textPlain)

                api.identifyVehicle(
                    image = imagePart,
                    category = categoryBody,
                    ocrText = ocrBody,
                    hint = hintBody,
                    labels = labelsBody
                ).toDomain()
            }
            if (remote.isSuccess) return@withContext remote
        }
        Result.success(VehicleAiScanner.identifyOfflineFallback(labels, ocrText, hint, category))
    }

    override suspend fun syncPendingUploadsNow(): SyncPendingResult = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            val pendingItems = pendingUploadDao.getAllOnce()
            if (pendingItems.isEmpty()) return@withLock SyncPendingResult()

            if (!networkStatusProvider.networkStatus.value.isConnected) {
                scheduleOfflineSync()
                return@withLock SyncPendingResult(
                    syncedCount = 0,
                    failedCount = pendingItems.size,
                    lastError = "Sem ligação à internet."
                )
            }

            var synced = 0
            var failed = 0
            var lastError: String? = null

            for (draft in pendingItems) {
                try {
                    val mediaPaths = draft.localMediaPathsCsv
                        .split("|")
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .ifEmpty { listOfNotNull(draft.localImagePath?.takeIf { it.isNotBlank() }) }
                        .distinct()

                    val uploadedUrls = mutableListOf<String>()
                    for (path in mediaPaths) {
                        val file = File(path)
                        if (file.exists() && file.canRead() && file.length() > 0L) {
                            // Ignora graciosamente ficheiros corrompidos ou inválidos sem bloquear os metadados
                            runCatching {
                                val mime = inferImageMimeType(file.name)
                                val reqBody = file.asRequestBody(mime.toMediaTypeOrNull())
                                val part = MultipartBody.Part.createFormData("file", file.name, reqBody)
                                api.uploadImage(part).imageUrl
                            }.onSuccess { url ->
                                uploadedUrls += url
                            }
                        }
                    }

                    var uploadedVideoUrl: String? = null
                    val localVideo = draft.localVideoPath
                    if (!localVideo.isNullOrBlank()) {
                        val cleanLocalVideo = localVideo.substringBefore("#")
                        val fitFragment = localVideo.substringAfter("#", "")
                        val vFile = File(cleanLocalVideo)
                        if (vFile.exists() && vFile.canRead() && vFile.length() > 0L) {
                            runCatching {
                                val mime = inferVideoMimeType(vFile.name)
                                val reqBody = vFile.asRequestBody(mime.toMediaTypeOrNull())
                                val part = MultipartBody.Part.createFormData("file", vFile.name, reqBody)
                                val rawUrl = api.uploadImage(part).imageUrl
                                if (fitFragment.isNotBlank()) "$rawUrl#$fitFragment" else rawUrl
                            }.onSuccess { url ->
                                uploadedVideoUrl = url
                            }
                        }
                    }

                    val safeTitle = draft.title.trim().let { if (it.length >= 2) it else "Publicação ApexDex" }
                    val safeDesc = draft.description.trim().ifBlank { safeTitle }

                    val created = api.createContent(
                        ContentCreateRequestDto(
                            title = safeTitle,
                            description = safeDesc,
                            category = draft.category,
                            captureMode = draft.captureMode.ifBlank { "LOCAL" },
                            imageUrl = uploadedUrls.firstOrNull(),
                            mediaUrls = uploadedUrls,
                            videoUrl = uploadedVideoUrl,
                            latitude = draft.latitude,
                            longitude = draft.longitude,
                            locationName = draft.locationName?.trim()?.takeIf { it.isNotEmpty() },
                            distanceKm = draft.distanceKm.coerceAtLeast(0.0),
                            avgSpeedKmh = draft.avgSpeedKmh.coerceAtLeast(0.0),
                            maxGForce = draft.maxGForce.coerceAtLeast(0.0),
                            roadSmoothness = draft.roadSmoothness.coerceAtLeast(0.0),
                            routePointsJson = draft.routePointsJson?.takeIf { it.isNotBlank() },
                            vehicleMake = draft.vehicleMake?.trim()?.takeIf { it.isNotEmpty() },
                            vehicleModel = draft.vehicleModel?.trim()?.takeIf { it.isNotEmpty() },
                            vehicleYear = draft.vehicleYear?.takeIf { it in 1885..2035 },
                            rarity = draft.rarity?.takeIf { it.isNotBlank() }
                        )
                    )

                    contentDao.upsert(created.toEntity())
                    pendingUploadDao.deleteById(draft.localId)
                    synced++
                } catch (err: Exception) {
                    val isPermanentClientError = err is HttpException && err.code() in 400..499 && err.code() != 401
                    val exceededMaxRetries = draft.retryCount >= 4
                    if (isPermanentClientError || exceededMaxRetries) {
                        // Evita loop infinito com itens permanentemente inválidos
                        pendingUploadDao.deleteById(draft.localId)
                    } else {
                        pendingUploadDao.recordFailure(draft.localId, err.toFriendlyMessage())
                        failed++
                    }
                    lastError = err.toFriendlyMessage()
                }
            }

            if (failed > 0) {
                scheduleOfflineSync()
            }

            SyncPendingResult(syncedCount = synced, failedCount = failed, lastError = lastError)
        }
    }

    private fun inferImageMimeType(filename: String): String = when (filename.substringAfterLast('.', "").lowercase()) {
        "png" -> "image/png"
        "webp" -> "image/webp"
        else -> "image/jpeg"
    }

    private fun inferVideoMimeType(filename: String): String = when (filename.substringAfterLast('.', "").lowercase()) {
        "mov" -> "video/quicktime"
        "webm" -> "video/webm"
        "mkv" -> "video/x-matroska"
        else -> "video/mp4"
    }

    override suspend fun publishContent(input: PublishContentInput): Result<PublishOutcome> =
        withContext(Dispatchers.IO) {
            val allLocalImages = input.localImagePaths.ifEmpty { listOfNotNull(input.localImagePath) }
                .filter { it.isNotBlank() }
                .distinct()
            val isOnline = networkStatusProvider.networkStatus.value.isConnected

            if (isOnline) {
                val remoteAttempt = runCatching {
                    val uploadedImageUrls = mutableListOf<String>()
                    for (path in allLocalImages) {
                        val file = File(path)
                        if (file.exists()) {
                            val reqBody = file.asRequestBody("image/jpeg".toMediaTypeOrNull())
                            val part = MultipartBody.Part.createFormData("file", file.name, reqBody)
                            uploadedImageUrls += api.uploadImage(part).imageUrl
                        }
                    }

                    var uploadedVideoUrl: String? = null
                    val localVideo = input.localVideoPath
                    if (!localVideo.isNullOrBlank()) {
                        val cleanLocalVideo = localVideo.substringBefore("#")
                        val fitFragment = localVideo.substringAfter("#", "")
                        val vFile = File(cleanLocalVideo)
                        if (vFile.exists()) {
                            val reqBody = vFile.asRequestBody("video/mp4".toMediaTypeOrNull())
                            val part = MultipartBody.Part.createFormData("file", vFile.name, reqBody)
                            val rawUrl = api.uploadImage(part).imageUrl
                            uploadedVideoUrl = if (fitFragment.isNotBlank()) "$rawUrl#$fitFragment" else rawUrl
                        }
                    }

                    val createdDto = api.createContent(
                        ContentCreateRequestDto(
                            title = input.title.trim(),
                            description = input.description.trim(),
                            category = input.category.apiValue,
                            captureMode = input.captureMode,
                            imageUrl = uploadedImageUrls.firstOrNull(),
                            mediaUrls = uploadedImageUrls,
                            videoUrl = uploadedVideoUrl,
                            latitude = input.latitude,
                            longitude = input.longitude,
                            locationName = input.locationName?.trim()?.takeIf { it.isNotEmpty() },
                            distanceKm = input.distanceKm,
                            avgSpeedKmh = input.avgSpeedKmh,
                            maxGForce = input.maxGForce,
                            roadSmoothness = input.roadSmoothness,
                            routePointsJson = input.routePointsJson,
                            vehicleMake = input.vehicleMake?.trim()?.takeIf { it.isNotEmpty() },
                            vehicleModel = input.vehicleModel?.trim()?.takeIf { it.isNotEmpty() },
                            vehicleYear = input.vehicleYear,
                            rarity = input.rarity?.apiValue
                        )
                    )
                    val entity = createdDto.toEntity()
                    contentDao.upsert(entity)
                    PublishOutcome.PublishedOnline(entity.toDomain())
                }
                if (remoteAttempt.isSuccess) {
                    return@withContext remoteAttempt
                }
                val cause = remoteAttempt.exceptionOrNull()
                if (cause is HttpException && cause.code() in 400..499) {
                    return@withContext Result.failure(IllegalStateException(cause.toFriendlyMessage(), cause))
                }
            }

            val localId = pendingUploadDao.insert(
                PendingUploadEntity(
                    title = input.title.trim(),
                    description = input.description.trim(),
                    category = input.category.apiValue,
                    captureMode = input.captureMode,
                    localImagePath = allLocalImages.firstOrNull(),
                    localMediaPathsCsv = allLocalImages.joinToString("|"),
                    localVideoPath = input.localVideoPath,
                    latitude = input.latitude,
                    longitude = input.longitude,
                    locationName = input.locationName?.trim()?.takeIf { it.isNotEmpty() },
                    distanceKm = input.distanceKm,
                    avgSpeedKmh = input.avgSpeedKmh,
                    maxGForce = input.maxGForce,
                    roadSmoothness = input.roadSmoothness,
                    routePointsJson = input.routePointsJson,
                    vehicleMake = input.vehicleMake?.trim()?.takeIf { it.isNotEmpty() },
                    vehicleModel = input.vehicleModel?.trim()?.takeIf { it.isNotEmpty() },
                    vehicleYear = input.vehicleYear,
                    rarity = input.rarity?.apiValue
                )
            )
            scheduleOfflineSync()
            Result.success(PublishOutcome.SavedOffline(localId))
        }

    override suspend fun updateContent(
        contentId: Int,
        input: UpdateContentInput
    ): Result<ContentItem> = withContext(Dispatchers.IO) {
        runCatching {
            val uploadedNewImages = mutableListOf<String>()
            for (path in input.newLocalImagePaths.filter { it.isNotBlank() }.distinct()) {
                val file = File(path)
                if (file.exists()) {
                    val mime = inferImageMimeType(file.name)
                    val reqBody = file.asRequestBody(mime.toMediaTypeOrNull())
                    val part = MultipartBody.Part.createFormData("file", file.name, reqBody)
                    uploadedNewImages += api.uploadImage(part).imageUrl
                }
            }
            val finalMediaUrls = (input.existingMediaUrls + uploadedNewImages)
                .filter { it.isNotBlank() }
                .distinct()

            var finalVideoUrl = input.existingVideoUrl
            val newVideo = input.newLocalVideoPath
            if (!newVideo.isNullOrBlank()) {
                val cleanNewVideo = newVideo.substringBefore("#")
                val fitFragment = newVideo.substringAfter("#", "")
                val vFile = File(cleanNewVideo)
                if (vFile.exists()) {
                    val mime = inferVideoMimeType(vFile.name)
                    val reqBody = vFile.asRequestBody(mime.toMediaTypeOrNull())
                    val part = MultipartBody.Part.createFormData("file", vFile.name, reqBody)
                    val rawUrl = api.uploadImage(part).imageUrl
                    finalVideoUrl = if (fitFragment.isNotBlank()) "$rawUrl#$fitFragment" else rawUrl
                }
            }

            val updatedDto = api.updateContent(
                contentId = contentId,
                request = ContentUpdateRequestDto(
                    title = input.title.trim(),
                    description = input.description.trim(),
                    category = input.category.apiValue,
                    imageUrl = finalMediaUrls.firstOrNull(),
                    mediaUrls = finalMediaUrls,
                    videoUrl = finalVideoUrl,
                    latitude = input.latitude,
                    longitude = input.longitude,
                    locationName = input.locationName?.trim().orEmpty(),
                    distanceKm = input.distanceKm,
                    avgSpeedKmh = input.avgSpeedKmh,
                    maxGForce = input.maxGForce,
                    roadSmoothness = input.roadSmoothness,
                    vehicleMake = input.vehicleMake?.trim().orEmpty(),
                    vehicleModel = input.vehicleModel?.trim().orEmpty(),
                    vehicleYear = input.vehicleYear,
                    rarity = input.rarity?.apiValue
                )
            )
            val entity = updatedDto.toEntity()
            contentDao.upsert(entity)
            entity.toDomain()
        }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
    }

    override suspend fun deleteContent(contentId: Int): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            api.deleteContent(contentId)
            contentDao.deleteById(contentId)
        }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
    }
}
