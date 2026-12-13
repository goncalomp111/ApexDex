package com.apexdex.app.fakes

import com.apexdex.app.data.model.ContentCategory
import com.apexdex.app.data.model.ContentItem
import com.apexdex.app.data.model.LocalDraft
import com.apexdex.app.data.model.SortOption
import com.apexdex.app.data.repository.ContentRepository
import com.apexdex.app.data.repository.PublishContentInput
import com.apexdex.app.data.repository.PublishOutcome
import com.apexdex.app.data.repository.SyncPendingResult
import com.apexdex.app.data.repository.UpdateContentInput
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeContentRepository(
    initialContents: List<ContentItem> = emptyList(),
    initialPersonalized: List<ContentItem> = emptyList()
) : ContentRepository {

    val allContentsFlow = MutableStateFlow(initialContents)
    val personalizedFlow = MutableStateFlow(initialPersonalized)
    val pendingUploadsFlow = MutableStateFlow<List<PublishContentInput>>(emptyList())
    val draftsFlow = MutableStateFlow<List<LocalDraft>>(emptyList())
    var isNetworkConnected: Boolean = true
    var shouldFailRemote: Boolean = false

    override fun observeDrafts(): Flow<List<LocalDraft>> = draftsFlow

    override suspend fun getDraftById(localId: Long): LocalDraft? =
        draftsFlow.value.firstOrNull { it.localId == localId }

    override suspend fun saveDraft(draft: LocalDraft): Long {
        val id = if (draft.localId > 0L) draft.localId else (draftsFlow.value.maxOfOrNull { it.localId } ?: 0L) + 1L
        val saved = draft.copy(localId = id)
        draftsFlow.value = listOf(saved) + draftsFlow.value.filterNot { it.localId == id }
        return id
    }

    override suspend fun deleteDraft(localId: Long) {
        draftsFlow.value = draftsFlow.value.filterNot { it.localId == localId }
    }

    override fun observeAllContents(): Flow<List<ContentItem>> = allContentsFlow

    override fun observePersonalizedFeed(): Flow<List<ContentItem>> = personalizedFlow

    override fun observeUserContents(userId: Int): Flow<List<ContentItem>> =
        allContentsFlow.map { list -> list.filter { it.authorId == userId } }

    override fun observeContentById(contentId: Int): Flow<ContentItem?> =
        allContentsFlow.map { list -> list.firstOrNull { it.id == contentId } }

    override suspend fun getContentByIdOnce(contentId: Int): ContentItem? =
        allContentsFlow.value.firstOrNull { it.id == contentId }

    override suspend fun updateContent(contentId: Int, input: UpdateContentInput): Result<ContentItem> {
        if (shouldFailRemote) return Result.failure(IllegalStateException("Erro simulado"))
        val existing = allContentsFlow.value.firstOrNull { it.id == contentId }
            ?: return Result.failure(IllegalStateException("Conteúdo não encontrado"))
        val updated = existing.copy(
            title = input.title.trim(),
            description = input.description.trim(),
            category = input.category,
            locationName = input.locationName,
            latitude = input.latitude,
            longitude = input.longitude,
            distanceKm = input.distanceKm,
            avgSpeedKmh = input.avgSpeedKmh,
            maxGForce = input.maxGForce,
            roadSmoothness = input.roadSmoothness,
            vehicleMake = input.vehicleMake,
            vehicleModel = input.vehicleModel,
            vehicleYear = input.vehicleYear,
            rarity = input.rarity
        )
        allContentsFlow.value = allContentsFlow.value.map { if (it.id == contentId) updated else it }
        return Result.success(updated)
    }

    override suspend fun deleteContent(contentId: Int): Result<Unit> {
        if (shouldFailRemote) return Result.failure(IllegalStateException("Erro simulado"))
        allContentsFlow.value = allContentsFlow.value.filterNot { it.id == contentId }
        personalizedFlow.value = personalizedFlow.value.filterNot { it.id == contentId }
        return Result.success(Unit)
    }

    override fun observePendingUploadsCount(): Flow<Int> =
        pendingUploadsFlow.map { it.size }

    override suspend fun refreshContents(
        category: ContentCategory?,
        query: String?,
        sortBy: SortOption,
        userId: Int?
    ): Result<List<String>> {
        if (shouldFailRemote) return Result.failure(IllegalStateException("Erro simulado"))
        return Result.success(emptyList())
    }

    override suspend fun refreshPersonalizedFeed(interests: Set<String>): Result<List<String>> {
        if (shouldFailRemote) return Result.failure(IllegalStateException("Erro simulado"))
        return Result.success(emptyList())
    }

    override suspend fun refreshContentDetail(contentId: Int): Result<Unit> = Result.success(Unit)

    override suspend fun recordViewNonBlocking(contentId: Int) = Unit

    override suspend fun publishContent(input: PublishContentInput): Result<PublishOutcome> {
        if (!isNetworkConnected || shouldFailRemote) {
            pendingUploadsFlow.value = pendingUploadsFlow.value + input
            return Result.success(PublishOutcome.SavedOffline(pendingUploadsFlow.value.size.toLong()))
        }
        val nextId = (allContentsFlow.value.maxOfOrNull { it.id } ?: 0) + 1
        val created = ContentItem(
            id = nextId,
            authorId = 1,
            authorUsername = "diogo_gt",
            title = input.title,
            description = input.description,
            category = input.category,
            captureMode = input.captureMode,
            imageUrl = input.localImagePath,
            latitude = input.latitude,
            longitude = input.longitude,
            locationName = input.locationName,
            distanceKm = input.distanceKm,
            avgSpeedKmh = input.avgSpeedKmh,
            maxGForce = input.maxGForce,
            roadSmoothness = input.roadSmoothness,
            routePointsJson = input.routePointsJson,
            vehicleMake = input.vehicleMake,
            vehicleModel = input.vehicleModel,
            vehicleYear = input.vehicleYear,
            rarity = input.rarity,
            likesCount = 0,
            commentsCount = 0,
            ratingsCount = 0,
            avgRating = 0.0,
            viewsCount = 0,
            createdAt = "2026-12-04T20:00:00Z"
        )
        allContentsFlow.value = listOf(created) + allContentsFlow.value
        return Result.success(PublishOutcome.PublishedOnline(created))
    }

    override suspend fun syncPendingUploadsNow(): SyncPendingResult {
        if (!isNetworkConnected || shouldFailRemote) {
            return SyncPendingResult(0, pendingUploadsFlow.value.size, "Sem ligação")
        }
        val toSync = pendingUploadsFlow.value
        if (toSync.isEmpty()) return SyncPendingResult()
        var synced = 0
        toSync.forEach { input ->
            val res = publishContent(input)
            if (res.isSuccess) synced++
        }
        pendingUploadsFlow.value = emptyList()
        return SyncPendingResult(syncedCount = synced, failedCount = 0)
    }
}
