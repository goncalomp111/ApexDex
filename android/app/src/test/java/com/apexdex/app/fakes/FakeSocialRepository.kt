package com.apexdex.app.fakes

import com.apexdex.app.data.model.CommentItem
import com.apexdex.app.data.model.DirectMessage
import com.apexdex.app.data.model.GarageCollection
import com.apexdex.app.data.model.InboxThread
import com.apexdex.app.data.model.RatingSummary
import com.apexdex.app.data.repository.SocialRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeSocialRepository : SocialRepository {

    val collectionsFlow = MutableStateFlow<List<GarageCollection>>(emptyList())
    val commentsByContent = mutableMapOf<Int, MutableList<CommentItem>>()
    val ratingsByContent = mutableMapOf<Int, MutableMap<Int, Int>>()

    override fun observeUserCollections(userId: Int): Flow<List<GarageCollection>> =
        collectionsFlow.map { list -> list.filter { it.userId == userId } }

    override fun observeCollection(collectionId: Int): Flow<GarageCollection?> =
        collectionsFlow.map { list -> list.firstOrNull { it.id == collectionId } }

    override suspend fun getRatings(contentId: Int, currentUserId: Int?): Result<RatingSummary> {
        val scores = ratingsByContent[contentId].orEmpty()
        val avg = if (scores.isEmpty()) 0.0 else scores.values.average()
        val hist = (0..5).associateWith { star -> scores.values.count { it == star } }
        return Result.success(
            RatingSummary(
                contentId = contentId,
                avgRating = avg,
                totalRatings = scores.size,
                histogram = hist,
                currentUserScore = currentUserId?.let { scores[it] }
            )
        )
    }

    override suspend fun rateContent(
        contentId: Int,
        score: Int,
        currentUserId: Int?
    ): Result<RatingSummary> {
        val uid = currentUserId ?: 1
        ratingsByContent.getOrPut(contentId) { mutableMapOf() }[uid] = score
        return getRatings(contentId, uid)
    }

    override suspend fun toggleLike(contentId: Int): Result<Pair<Boolean, Int>> =
        Result.success(true to 1)

    override suspend fun getComments(contentId: Int): Result<List<CommentItem>> =
        Result.success(commentsByContent[contentId]?.toList() ?: emptyList())

    override suspend fun postComment(contentId: Int, text: String): Result<CommentItem> {
        val comment = CommentItem(
            id = (commentsByContent[contentId]?.size ?: 0) + 1,
            contentId = contentId,
            userId = 1,
            username = "diogo_gt",
            text = text,
            createdAt = "2026-12-04T20:00:00Z"
        )
        commentsByContent.getOrPut(contentId) { mutableListOf() }.add(comment)
        return Result.success(comment)
    }

    override suspend fun refreshUserCollections(userId: Int): Result<List<GarageCollection>> =
        Result.success(collectionsFlow.value.filter { it.userId == userId })

    override suspend fun createCollection(name: String, description: String?): Result<GarageCollection> {
        val col = GarageCollection(
            id = (collectionsFlow.value.maxOfOrNull { it.id } ?: 0) + 1,
            userId = 1,
            username = "diogo_gt",
            name = name,
            description = description,
            isPublic = true,
            itemsCount = 0,
            contentIds = emptyList(),
            createdAt = "2026-12-04T20:00:00Z"
        )
        collectionsFlow.value = collectionsFlow.value + col
        return Result.success(col)
    }

    override suspend fun addItemToCollection(collectionId: Int, contentId: Int): Result<GarageCollection> {
        val updated = collectionsFlow.value.map { col ->
            if (col.id == collectionId && contentId !in col.contentIds) {
                val ids = col.contentIds + contentId
                col.copy(contentIds = ids, itemsCount = ids.size)
            } else {
                col
            }
        }
        collectionsFlow.value = updated
        return Result.success(updated.first { it.id == collectionId })
    }

    override suspend fun removeItemFromCollection(collectionId: Int, contentId: Int): Result<GarageCollection> {
        val updated = collectionsFlow.value.map { col ->
            if (col.id == collectionId) {
                val ids = col.contentIds.filter { it != contentId }
                col.copy(contentIds = ids, itemsCount = ids.size)
            } else {
                col
            }
        }
        collectionsFlow.value = updated
        return Result.success(updated.first { it.id == collectionId })
    }

    override suspend fun shareMessage(
        recipientId: Int,
        contentId: Int?,
        message: String
    ): Result<DirectMessage> = Result.success(
        DirectMessage(1, 1, "diogo_gt", recipientId, contentId, message, "2026-12-04T20:00:00Z")
    )

    override suspend fun getInbox(): Result<List<InboxThread>> = Result.success(emptyList())

    override suspend fun getThread(otherUserId: Int): Result<List<DirectMessage>> =
        Result.success(emptyList())
}
