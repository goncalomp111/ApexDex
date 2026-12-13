package com.apexdex.app.data.repository

import com.apexdex.app.core.database.CollectionDao
import com.apexdex.app.core.database.ContentDao
import com.apexdex.app.core.database.PendingSocialActionDao
import com.apexdex.app.core.database.PendingSocialActionEntity
import com.apexdex.app.core.device.NetworkStatusProvider
import com.apexdex.app.core.network.ApexDexApiService
import com.apexdex.app.core.network.CollectionAddItemRequestDto
import com.apexdex.app.core.network.CollectionCreateRequestDto
import com.apexdex.app.core.network.CommentCreateRequestDto
import com.apexdex.app.core.network.RateRequestDto
import com.apexdex.app.core.network.ShareMessageRequestDto
import com.apexdex.app.data.model.CommentItem
import com.apexdex.app.data.model.DirectMessage
import com.apexdex.app.data.model.GarageCollection
import com.apexdex.app.data.model.InboxThread
import com.apexdex.app.data.model.RatingSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.time.Instant

interface SocialRepository {
    fun observeUserCollections(userId: Int): Flow<List<GarageCollection>>
    fun observeCollection(collectionId: Int): Flow<GarageCollection?>
    fun observePendingSocialActionsCount(): Flow<Int> = flowOf(0)
    suspend fun syncPendingSocialActionsNow(): SyncPendingResult = SyncPendingResult()
    suspend fun getRatings(contentId: Int, currentUserId: Int?): Result<RatingSummary>
    suspend fun rateContent(contentId: Int, score: Int, currentUserId: Int?): Result<RatingSummary>
    suspend fun toggleLike(contentId: Int): Result<Pair<Boolean, Int>>
    suspend fun getComments(contentId: Int): Result<List<CommentItem>>
    suspend fun postComment(contentId: Int, text: String): Result<CommentItem>
    suspend fun refreshUserCollections(userId: Int): Result<List<GarageCollection>>
    suspend fun createCollection(name: String, description: String? = null): Result<GarageCollection>
    suspend fun addItemToCollection(collectionId: Int, contentId: Int): Result<GarageCollection>
    suspend fun removeItemFromCollection(collectionId: Int, contentId: Int): Result<GarageCollection>
    suspend fun shareMessage(recipientId: Int, contentId: Int?, message: String): Result<DirectMessage>
    suspend fun getInbox(): Result<List<InboxThread>>
    suspend fun getThread(otherUserId: Int): Result<List<DirectMessage>>
}

class DefaultSocialRepository(
    private val api: ApexDexApiService,
    private val collectionDao: CollectionDao,
    private val contentDao: ContentDao,
    private val pendingSocialActionDao: PendingSocialActionDao? = null,
    private val networkStatusProvider: NetworkStatusProvider? = null,
    private val scheduleOfflineSync: (() -> Unit)? = null
) : SocialRepository {

    private val syncMutex = Mutex()

    override fun observeUserCollections(userId: Int): Flow<List<GarageCollection>> =
        collectionDao.observeByUser(userId).map { list -> list.map { it.toDomain() } }

    override fun observeCollection(collectionId: Int): Flow<GarageCollection?> =
        collectionDao.observeById(collectionId).map { it?.toDomain() }

    override fun observePendingSocialActionsCount(): Flow<Int> =
        pendingSocialActionDao?.observeCount() ?: flowOf(0)

    override suspend fun syncPendingSocialActionsNow(): SyncPendingResult = withContext(Dispatchers.IO) {
        val dao = pendingSocialActionDao ?: return@withContext SyncPendingResult()
        syncMutex.withLock {
            val actions = dao.getAllOnce()
            if (actions.isEmpty()) return@withLock SyncPendingResult()

            val online = networkStatusProvider?.networkStatus?.value?.isConnected ?: true
            if (!online) {
                scheduleOfflineSync?.invoke()
                return@withLock SyncPendingResult(0, actions.size, "Sem ligação à internet.")
            }

            var synced = 0
            var failed = 0
            var lastError: String? = null
            val touchedContentIds = mutableSetOf<Int>()

            for (action in actions) {
                try {
                    when (action.actionType) {
                        ACTION_LIKE -> api.toggleLike(action.contentId)
                        ACTION_RATE -> {
                            val score = (action.score ?: 5).coerceIn(0, 5)
                            api.rateContent(action.contentId, RateRequestDto(score))
                        }
                        ACTION_COMMENT -> {
                            val text = action.text?.trim().orEmpty()
                            if (text.isNotEmpty()) {
                                api.postComment(action.contentId, CommentCreateRequestDto(text))
                            }
                        }
                    }
                    dao.deleteById(action.localId)
                    touchedContentIds += action.contentId
                    synced++
                } catch (err: Exception) {
                    val isPermanentClientError = err is HttpException && err.code() in 400..499 && err.code() != 401
                    if (isPermanentClientError || action.retryCount >= 4) {
                        dao.deleteById(action.localId)
                    } else {
                        dao.incrementRetry(action.localId)
                        failed++
                    }
                    lastError = err.toFriendlyMessage()
                }
            }

            touchedContentIds.forEach { cid ->
                runCatching {
                    val updated = api.getContentDetail(cid)
                    contentDao.upsert(updated.toEntity())
                }
            }

            if (failed > 0) {
                scheduleOfflineSync?.invoke()
            }
            SyncPendingResult(syncedCount = synced, failedCount = failed, lastError = lastError)
        }
    }

    override suspend fun getRatings(contentId: Int, currentUserId: Int?): Result<RatingSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                api.getContentRatings(contentId).toDomain(currentUserId)
            }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
        }

    override suspend fun rateContent(
        contentId: Int,
        score: Int,
        currentUserId: Int?
    ): Result<RatingSummary> = withContext(Dispatchers.IO) {
        val online = networkStatusProvider?.networkStatus?.value?.isConnected ?: true
        if (online) {
            val remote = runCatching {
                val summary = api.rateContent(contentId, RateRequestDto(score)).toDomain(currentUserId)
                runCatching {
                    val updated = api.getContentDetail(contentId)
                    contentDao.upsert(updated.toEntity())
                }
                summary
            }
            if (remote.isSuccess) return@withContext remote
            val cause = remote.exceptionOrNull()
            if (cause is HttpException && cause.code() in 400..499) {
                return@withContext Result.failure(IllegalStateException(cause.toFriendlyMessage(), cause))
            }
        }

        // Queue offline se Room DAO disponível
        val dao = pendingSocialActionDao
        if (dao != null) {
            dao.insert(
                PendingSocialActionEntity(
                    actionType = ACTION_RATE,
                    contentId = contentId,
                    score = score
                )
            )
            scheduleOfflineSync?.invoke()
            val cached = contentDao.getByIdOnce(contentId)
            return@withContext Result.success(
                RatingSummary(
                    contentId = contentId,
                    avgRating = cached?.avgRating?.takeIf { it > 0.0 } ?: score.toDouble(),
                    totalRatings = maxOf((cached?.ratingsCount ?: 0) + 1, 1),
                    histogram = (0..5).associateWith { if (it == score) 1 else 0 },
                    currentUserScore = score,
                    likedByMe = false
                )
            )
        }
        Result.failure(IllegalStateException("Sem ligação ao servidor."))
    }

    override suspend fun toggleLike(contentId: Int): Result<Pair<Boolean, Int>> =
        withContext(Dispatchers.IO) {
            val online = networkStatusProvider?.networkStatus?.value?.isConnected ?: true
            if (online) {
                val remote = runCatching {
                    val res = api.toggleLike(contentId)
                    runCatching {
                        val updated = api.getContentDetail(contentId)
                        contentDao.upsert(updated.toEntity())
                    }
                    res.liked to res.likesCount
                }
                if (remote.isSuccess) return@withContext remote
                val cause = remote.exceptionOrNull()
                if (cause is HttpException && cause.code() in 400..499) {
                    return@withContext Result.failure(IllegalStateException(cause.toFriendlyMessage(), cause))
                }
            }

            val dao = pendingSocialActionDao
            if (dao != null) {
                dao.insert(
                    PendingSocialActionEntity(
                        actionType = ACTION_LIKE,
                        contentId = contentId
                    )
                )
                scheduleOfflineSync?.invoke()
                val cachedLikes = contentDao.getByIdOnce(contentId)?.likesCount ?: 0
                return@withContext Result.success(true to (cachedLikes + 1))
            }
            Result.failure(IllegalStateException("Sem ligação ao servidor."))
        }

    override suspend fun getComments(contentId: Int): Result<List<CommentItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                api.getContentComments(contentId).map { it.toDomain() }
            }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
        }

    override suspend fun postComment(contentId: Int, text: String): Result<CommentItem> =
        withContext(Dispatchers.IO) {
            val trimmed = text.trim()
            val online = networkStatusProvider?.networkStatus?.value?.isConnected ?: true
            if (online) {
                val remote = runCatching {
                    val created = api.postComment(contentId, CommentCreateRequestDto(trimmed)).toDomain()
                    runCatching {
                        val updated = api.getContentDetail(contentId)
                        contentDao.upsert(updated.toEntity())
                    }
                    created
                }
                if (remote.isSuccess) return@withContext remote
                val cause = remote.exceptionOrNull()
                if (cause is HttpException && cause.code() in 400..499) {
                    return@withContext Result.failure(IllegalStateException(cause.toFriendlyMessage(), cause))
                }
            }

            val dao = pendingSocialActionDao
            if (dao != null) {
                val localId = dao.insert(
                    PendingSocialActionEntity(
                        actionType = ACTION_COMMENT,
                        contentId = contentId,
                        text = trimmed
                    )
                )
                scheduleOfflineSync?.invoke()
                return@withContext Result.success(
                    CommentItem(
                        id = -localId.toInt(),
                        contentId = contentId,
                        userId = 0,
                        username = "Tu (pendente)",
                        text = trimmed,
                        createdAt = Instant.now().toString()
                    )
                )
            }
            Result.failure(IllegalStateException("Sem ligação ao servidor."))
        }

    override suspend fun refreshUserCollections(userId: Int): Result<List<GarageCollection>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val dtos = api.getUserCollections(userId)
                val entities = dtos.map { it.toEntity() }
                collectionDao.upsertAll(entities)
                entities.map { it.toDomain() }
            }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
        }

    override suspend fun createCollection(
        name: String,
        description: String?
    ): Result<GarageCollection> = withContext(Dispatchers.IO) {
        runCatching {
            val dto = api.createCollection(
                CollectionCreateRequestDto(
                    name = name.trim(),
                    description = description?.trim()?.takeIf { it.isNotEmpty() },
                    isPublic = true
                )
            )
            val entity = dto.toEntity()
            collectionDao.upsert(entity)
            entity.toDomain()
        }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
    }

    override suspend fun addItemToCollection(collectionId: Int, contentId: Int): Result<GarageCollection> =
        withContext(Dispatchers.IO) {
            runCatching {
                val dto = api.addCollectionItem(collectionId, CollectionAddItemRequestDto(contentId))
                val entity = dto.toEntity()
                collectionDao.upsert(entity)
                entity.toDomain()
            }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
        }

    override suspend fun removeItemFromCollection(collectionId: Int, contentId: Int): Result<GarageCollection> =
        withContext(Dispatchers.IO) {
            runCatching {
                val dto = api.removeCollectionItem(collectionId, contentId)
                val entity = dto.toEntity()
                collectionDao.upsert(entity)
                entity.toDomain()
            }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
        }

    override suspend fun shareMessage(
        recipientId: Int,
        contentId: Int?,
        message: String
    ): Result<DirectMessage> = withContext(Dispatchers.IO) {
        runCatching {
            api.shareMessage(
                ShareMessageRequestDto(
                    recipientId = recipientId,
                    contentId = contentId,
                    message = message.trim()
                )
            ).toDomain()
        }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
    }

    override suspend fun getInbox(): Result<List<InboxThread>> = withContext(Dispatchers.IO) {
        runCatching {
            api.getInbox().map { it.toDomain() }
        }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
    }

    override suspend fun getThread(otherUserId: Int): Result<List<DirectMessage>> =
        withContext(Dispatchers.IO) {
            runCatching {
                api.getMessageThread(otherUserId).map { it.toDomain() }
            }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
        }

    companion object {
        const val ACTION_LIKE = "LIKE"
        const val ACTION_RATE = "RATE"
        const val ACTION_COMMENT = "COMMENT"
    }
}
