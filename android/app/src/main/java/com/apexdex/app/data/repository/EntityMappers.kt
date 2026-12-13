package com.apexdex.app.data.repository

import com.apexdex.app.core.database.CollectionEntity
import com.apexdex.app.core.database.ContentEntity
import com.apexdex.app.core.database.DraftEntity
import com.apexdex.app.core.database.NotificationEntity
import com.apexdex.app.core.database.UserEntity
import com.apexdex.app.core.network.ApiErrorDto
import com.apexdex.app.core.network.CollectionDto
import com.apexdex.app.core.network.CommentDto
import com.apexdex.app.core.network.ContentDto
import com.apexdex.app.core.network.InboxConversationDto
import com.apexdex.app.core.network.MessageDto
import com.apexdex.app.core.network.NetworkModule
import com.apexdex.app.core.network.NotificationDto
import com.apexdex.app.core.network.RatingsSummaryDto
import com.apexdex.app.core.network.UserDashboardDto
import com.apexdex.app.core.network.UserDto
import com.apexdex.app.core.network.VehicleIdentifyResponseDto
import com.apexdex.app.data.model.AppNotification
import com.apexdex.app.data.model.CommentItem
import com.apexdex.app.data.model.ContentCategory
import com.apexdex.app.data.model.ContentItem
import com.apexdex.app.data.model.DirectMessage
import com.apexdex.app.data.model.GarageCollection
import com.apexdex.app.data.model.InboxThread
import com.apexdex.app.data.model.LocalDraft
import com.apexdex.app.data.model.RatingSummary
import com.apexdex.app.data.model.UserDashboard
import com.apexdex.app.data.model.UserProfile
import com.apexdex.app.data.model.VehicleIdentificationResult
import com.apexdex.app.data.model.VehicleRarity
import retrofit2.HttpException

fun ContentDto.toEntity(
    isPersonalized: Boolean = false,
    relevanceScore: Double = 0.0
): ContentEntity = ContentEntity(
    id = id,
    authorId = authorId,
    authorUsername = authorUsername,
    title = title,
    description = description,
    category = category,
    captureMode = captureMode,
    imageUrl = imageUrl ?: mediaUrls.firstOrNull(),
    mediaUrlsCsv = mediaUrls.ifEmpty { listOfNotNull(imageUrl) }.joinToString("|"),
    videoUrl = videoUrl,
    latitude = latitude,
    longitude = longitude,
    locationName = locationName,
    distanceKm = distanceKm,
    avgSpeedKmh = avgSpeedKmh,
    maxGForce = maxGForce,
    roadSmoothness = roadSmoothness,
    routePointsJson = routePointsJson,
    vehicleMake = vehicleMake,
    vehicleModel = vehicleModel,
    vehicleYear = vehicleYear,
    rarity = rarity,
    likesCount = likesCount,
    commentsCount = commentsCount,
    ratingsCount = ratingsCount,
    avgRating = avgRating,
    viewsCount = viewsCount,
    createdAt = createdAt,
    isPersonalized = isPersonalized,
    relevanceScore = relevanceScore
)

fun ContentEntity.toDomain(): ContentItem = ContentItem(
    id = id,
    authorId = authorId,
    authorUsername = authorUsername,
    title = title,
    description = description,
    category = ContentCategory.fromApi(category),
    captureMode = captureMode,
    imageUrl = imageUrl,
    mediaUrls = mediaUrlsCsv.split("|").map { it.trim() }.filter { it.isNotEmpty() }
        .ifEmpty { listOfNotNull(imageUrl) },
    videoUrl = videoUrl,
    latitude = latitude,
    longitude = longitude,
    locationName = locationName,
    distanceKm = distanceKm,
    avgSpeedKmh = avgSpeedKmh,
    maxGForce = maxGForce,
    roadSmoothness = roadSmoothness,
    routePointsJson = routePointsJson,
    vehicleMake = vehicleMake,
    vehicleModel = vehicleModel,
    vehicleYear = vehicleYear,
    rarity = VehicleRarity.fromApi(rarity),
    likesCount = likesCount,
    commentsCount = commentsCount,
    ratingsCount = ratingsCount,
    avgRating = avgRating,
    viewsCount = viewsCount,
    createdAt = createdAt
)

fun UserDto.toEntity(): UserEntity = UserEntity(
    id = id,
    username = username,
    email = email,
    fullName = fullName,
    bio = bio,
    avatarUrl = avatarUrl,
    coverUrl = coverUrl,
    interestsCsv = interests.joinToString(","),
    followersCount = followersCount,
    followingCount = followingCount,
    isFollowing = isFollowing,
    createdAt = createdAt
)

fun UserEntity.toDomain(): UserProfile = UserProfile(
    id = id,
    username = username,
    email = email,
    fullName = fullName,
    bio = bio,
    avatarUrl = avatarUrl,
    coverUrl = coverUrl,
    interests = interestsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
    followersCount = followersCount,
    followingCount = followingCount,
    isFollowing = isFollowing
)

fun CollectionDto.toEntity(): CollectionEntity = CollectionEntity(
    id = id,
    userId = userId,
    username = username,
    name = name,
    description = description,
    isPublic = isPublic,
    itemsCount = itemsCount,
    contentIdsCsv = contentIds.joinToString(","),
    createdAt = createdAt
)

fun CollectionEntity.toDomain(): GarageCollection = GarageCollection(
    id = id,
    userId = userId,
    username = username,
    name = name,
    description = description,
    isPublic = isPublic,
    itemsCount = itemsCount,
    contentIds = contentIdsCsv.split(",").mapNotNull { it.trim().toIntOrNull() },
    createdAt = createdAt
)

fun RatingsSummaryDto.toDomain(currentUserId: Int? = null): RatingSummary = RatingSummary(
    contentId = contentId,
    avgRating = avgRating,
    totalRatings = totalRatings,
    histogram = (0..5).associateWith { star -> histogram[star.toString()] ?: 0 },
    currentUserScore = currentUserId?.let { uid -> ratings.firstOrNull { it.userId == uid }?.score },
    likedByMe = likedByMe
)

fun CommentDto.toDomain(): CommentItem = CommentItem(
    id = id,
    contentId = contentId,
    userId = userId,
    username = username,
    text = text,
    createdAt = createdAt
)

fun MessageDto.toDomain(): DirectMessage = DirectMessage(
    id = id,
    senderId = senderId,
    senderUsername = senderUsername,
    recipientId = recipientId,
    contentId = contentId,
    message = message,
    createdAt = createdAt
)

fun InboxConversationDto.toDomain(): InboxThread = InboxThread(
    otherUserId = otherUserId,
    otherUsername = otherUsername,
    lastMessage = lastMessage.toDomain(),
    messagesCount = messagesCount
)

fun UserDashboardDto.toDomain(): UserDashboard = UserDashboard(
    userId = userId,
    totalContents = totalContents,
    totalViews = totalViews,
    totalComments = totalComments,
    totalLikes = totalLikes,
    avgRating = avgRating,
    totalRatings = totalRatings,
    ratingHistogram = (0..5).associateWith { star -> ratingHistogram[star.toString()] ?: 0 },
    totalDistanceKm = totalDistanceKm,
    pokedexByRarity = VehicleRarity.entries.associateWith { r -> pokedexByRarity[r.apiValue] ?: 0 },
    contentsByCategory = ContentCategory.entries.associateWith { c -> contentsByCategory[c.apiValue] ?: 0 },
    degradedServices = degradedServices
)

fun NotificationDto.toEntity(): NotificationEntity = NotificationEntity(
    id = id,
    userId = userId,
    actorId = actorId,
    actorUsername = actorUsername,
    type = type,
    title = title,
    message = message,
    referenceId = referenceId,
    isRead = isRead,
    createdAt = createdAt
)

fun NotificationEntity.toDomain(): AppNotification = AppNotification(
    id = id,
    userId = userId,
    actorId = actorId,
    actorUsername = actorUsername,
    type = type,
    title = title,
    message = message,
    referenceId = referenceId,
    isRead = isRead,
    createdAt = createdAt
)

fun DraftEntity.toDomain(): LocalDraft = LocalDraft(
    localId = localId,
    title = title,
    description = description,
    category = ContentCategory.fromApi(category),
    captureMode = captureMode,
    mediaPaths = mediaUrisCsv.split("|").map { it.trim() }.filter { it.isNotEmpty() },
    videoPath = videoPath,
    latitude = latitude,
    longitude = longitude,
    locationName = locationName,
    distanceKm = distanceKm,
    avgSpeedKmh = avgSpeedKmh,
    maxGForce = maxGForce,
    roadSmoothness = roadSmoothness,
    routePointsJson = routePointsJson,
    vehicleMake = vehicleMake,
    vehicleModel = vehicleModel,
    vehicleYear = vehicleYear,
    rarity = VehicleRarity.fromApi(rarity),
    updatedAtMs = updatedAtMs
)

fun LocalDraft.toEntity(): DraftEntity = DraftEntity(
    localId = localId,
    title = title,
    description = description,
    category = category.apiValue,
    captureMode = captureMode,
    mediaUrisCsv = mediaPaths.joinToString("|"),
    videoPath = videoPath,
    latitude = latitude,
    longitude = longitude,
    locationName = locationName,
    distanceKm = distanceKm,
    avgSpeedKmh = avgSpeedKmh,
    maxGForce = maxGForce,
    roadSmoothness = roadSmoothness,
    routePointsJson = routePointsJson,
    vehicleMake = vehicleMake,
    vehicleModel = vehicleModel,
    vehicleYear = vehicleYear,
    rarity = rarity?.apiValue,
    updatedAtMs = updatedAtMs
)

fun VehicleIdentifyResponseDto.toDomain(): VehicleIdentificationResult = VehicleIdentificationResult(
    vehicleMake = vehicleMake ?: brand,
    vehicleModel = vehicleModel ?: model,
    vehicleYear = vehicleYear ?: year,
    rarity = VehicleRarity.fromApi(rarity) ?: VehicleRarity.COMMON,
    confidence = confidence,
    isExactMatch = isExactMatch,
    detectedTypeLabel = detectedTypeLabel,
    ocrTextDetected = ocrTextDetected,
    matchedLabels = matchedLabels,
    notes = notes,
    source = source
)

fun Throwable.toFriendlyMessage(): String {
    if (this is HttpException) {
        val raw = runCatching { response()?.errorBody()?.string() }.getOrNull()
        if (!raw.isNullOrBlank()) {
            val parsed = runCatching { NetworkModule.json.decodeFromString<ApiErrorDto>(raw) }.getOrNull()
            val detail = parsed?.detail ?: parsed?.message
            if (!detail.isNullOrBlank()) return detail
        }
        return "Erro de servidor (HTTP ${code()})."
    }
    return "Sem ligação ao servidor. A utilizar dados locais."
}
