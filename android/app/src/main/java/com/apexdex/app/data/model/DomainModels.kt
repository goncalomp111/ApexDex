package com.apexdex.app.data.model

enum class ContentCategory(val apiValue: String, val labelPt: String) {
    ROAD_TRIP("ROAD_TRIP", "Rotas"),
    CAR_SPOTTING("CAR_SPOTTING", "Carros"),
    MOTO_SPOTTING("MOTO_SPOTTING", "Motas"),
    SCENIC_SPOT("SCENIC_SPOT", "Spots");

    companion object {
        fun fromApi(raw: String?): ContentCategory {
            return entries.firstOrNull { it.apiValue == raw?.uppercase() } ?: ROAD_TRIP
        }
    }
}

enum class VehicleRarity(val apiValue: String, val labelPt: String) {
    COMMON("COMMON", "Comum"),
    RARE("RARE", "Raro"),
    EPIC("EPIC", "Épico"),
    LEGENDARY("LEGENDARY", "Lendário");

    companion object {
        fun fromApi(raw: String?): VehicleRarity? {
            if (raw.isNullOrBlank()) return null
            return entries.firstOrNull { it.apiValue == raw.uppercase() }
        }
    }
}

enum class SortOption(val apiValue: String, val labelPt: String) {
    RECENT("recent", "Mais recentes"),
    RATING("rating", "Melhor classificação"),
    INTERACTIONS("interactions", "Mais interações"),
    VIEWS("views", "Mais vistos")
}

data class ContentItem(
    val id: Int,
    val authorId: Int,
    val authorUsername: String,
    val title: String,
    val description: String,
    val category: ContentCategory,
    val captureMode: String,
    val imageUrl: String?,
    val mediaUrls: List<String> = emptyList(),
    val videoUrl: String? = null,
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
    val rarity: VehicleRarity?,
    val likesCount: Int,
    val commentsCount: Int,
    val ratingsCount: Int,
    val avgRating: Double,
    val viewsCount: Int,
    val createdAt: String
) {
    val allImageUrls: List<String>
        get() = mediaUrls.ifEmpty { listOfNotNull(imageUrl) }
}

data class LocalDraft(
    val localId: Long = 0L,
    val title: String = "",
    val description: String = "",
    val category: ContentCategory = ContentCategory.ROAD_TRIP,
    val captureMode: String = "LOCAL",
    val mediaPaths: List<String> = emptyList(),
    val videoPath: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationName: String? = null,
    val distanceKm: Double = 0.0,
    val avgSpeedKmh: Double = 0.0,
    val maxGForce: Double = 0.0,
    val roadSmoothness: Double = 0.0,
    val routePointsJson: String? = null,
    val vehicleMake: String? = null,
    val vehicleModel: String? = null,
    val vehicleYear: Int? = null,
    val rarity: VehicleRarity? = null,
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class VehicleIdentificationResult(
    val vehicleMake: String? = null,
    val vehicleModel: String? = null,
    val vehicleYear: Int? = null,
    val rarity: VehicleRarity = VehicleRarity.COMMON,
    val confidence: Double = 0.55,
    val isExactMatch: Boolean = false,
    val detectedTypeLabel: String? = null,
    val ocrTextDetected: List<String> = emptyList(),
    val matchedLabels: List<String> = emptyList(),
    val notes: String? = null,
    val source: String = "local_fallback"
) {
    val isGeminiSource: Boolean
        get() = source.contains("gemini", ignoreCase = true)
}

data class UserProfile(
    val id: Int,
    val username: String,
    val email: String?,
    val fullName: String?,
    val bio: String?,
    val avatarUrl: String?,
    val coverUrl: String? = null,
    val interests: List<String>,
    val followersCount: Int,
    val followingCount: Int,
    val isFollowing: Boolean?
)

data class RatingSummary(
    val contentId: Int,
    val avgRating: Double,
    val totalRatings: Int,
    val histogram: Map<Int, Int>,
    val currentUserScore: Int? = null,
    val likedByMe: Boolean = false
)

data class CommentItem(
    val id: Int,
    val contentId: Int,
    val userId: Int,
    val username: String,
    val text: String,
    val createdAt: String
)

data class GarageCollection(
    val id: Int,
    val userId: Int,
    val username: String,
    val name: String,
    val description: String?,
    val isPublic: Boolean,
    val itemsCount: Int,
    val contentIds: List<Int>,
    val createdAt: String
)

data class DirectMessage(
    val id: Int,
    val senderId: Int,
    val senderUsername: String,
    val recipientId: Int,
    val contentId: Int?,
    val message: String,
    val createdAt: String
)

data class InboxThread(
    val otherUserId: Int,
    val otherUsername: String?,
    val lastMessage: DirectMessage,
    val messagesCount: Int
)

data class UserDashboard(
    val userId: Int,
    val totalContents: Int,
    val totalViews: Int,
    val totalComments: Int,
    val totalLikes: Int,
    val avgRating: Double,
    val totalRatings: Int,
    val ratingHistogram: Map<Int, Int>,
    val totalDistanceKm: Double,
    val pokedexByRarity: Map<VehicleRarity, Int>,
    val contentsByCategory: Map<ContentCategory, Int>,
    val degradedServices: List<String> = emptyList()
)

data class AppNotification(
    val id: Int,
    val userId: Int,
    val actorId: Int?,
    val actorUsername: String?,
    val type: String,
    val title: String,
    val message: String,
    val referenceId: Int?,
    val isRead: Boolean,
    val createdAt: String
)
