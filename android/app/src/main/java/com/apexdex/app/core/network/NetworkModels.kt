package com.apexdex.app.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RegisterRequestDto(
    val username: String,
    val email: String,
    val password: String,
    @SerialName("full_name") val fullName: String? = null,
    val bio: String? = null,
    val interests: List<String> = emptyList()
)

@Serializable
data class LoginRequestDto(
    val username: String,
    val password: String
)

@Serializable
data class InterestsUpdateRequestDto(
    val interests: List<String>
)

@Serializable
data class UserProfileUpdateRequestDto(
    @SerialName("full_name") val fullName: String? = null,
    val bio: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("cover_url") val coverUrl: String? = null,
    val interests: List<String>? = null
)

@Serializable
data class UserDto(
    val id: Int,
    val username: String,
    val email: String? = null,
    @SerialName("full_name") val fullName: String? = null,
    val bio: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("cover_url") val coverUrl: String? = null,
    val interests: List<String> = emptyList(),
    @SerialName("followers_count") val followersCount: Int = 0,
    @SerialName("following_count") val followingCount: Int = 0,
    @SerialName("is_following") val isFollowing: Boolean? = null,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class AuthResponseDto(
    @SerialName("access_token") val accessToken: String,
    @SerialName("token_type") val tokenType: String = "bearer",
    val user: UserDto
)

@Serializable
data class FollowActionResponseDto(
    @SerialName("user_id") val userId: Int,
    val following: Boolean,
    @SerialName("followers_count") val followersCount: Int
)

@Serializable
data class ContentDto(
    val id: Int,
    @SerialName("author_id") val authorId: Int,
    @SerialName("author_username") val authorUsername: String,
    val title: String,
    val description: String = "",
    val category: String,
    @SerialName("capture_mode") val captureMode: String = "LOCAL",
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("media_urls") val mediaUrls: List<String> = emptyList(),
    @SerialName("video_url") val videoUrl: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    @SerialName("location_name") val locationName: String? = null,
    @SerialName("distance_km") val distanceKm: Double = 0.0,
    @SerialName("avg_speed_kmh") val avgSpeedKmh: Double = 0.0,
    @SerialName("max_g_force") val maxGForce: Double = 0.0,
    @SerialName("road_smoothness") val roadSmoothness: Double = 0.0,
    @SerialName("route_points_json") val routePointsJson: String? = null,
    @SerialName("vehicle_make") val vehicleMake: String? = null,
    @SerialName("vehicle_model") val vehicleModel: String? = null,
    @SerialName("vehicle_year") val vehicleYear: Int? = null,
    val rarity: String? = null,
    @SerialName("likes_count") val likesCount: Int = 0,
    @SerialName("comments_count") val commentsCount: Int = 0,
    @SerialName("ratings_count") val ratingsCount: Int = 0,
    @SerialName("avg_rating") val avgRating: Double = 0.0,
    @SerialName("views_count") val viewsCount: Int = 0,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("relevance_score") val relevanceScore: Double? = null,
    @SerialName("match_reasons") val matchReasons: List<String> = emptyList()
)

@Serializable
data class ContentListResponseDto(
    val items: List<ContentDto> = emptyList(),
    val total: Int = 0,
    @SerialName("degraded_services") val degradedServices: List<String> = emptyList()
)

@Serializable
data class ContentCreateRequestDto(
    val title: String,
    val description: String,
    val category: String,
    @SerialName("capture_mode") val captureMode: String = "LOCAL",
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("media_urls") val mediaUrls: List<String> = emptyList(),
    @SerialName("video_url") val videoUrl: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    @SerialName("location_name") val locationName: String? = null,
    @SerialName("distance_km") val distanceKm: Double = 0.0,
    @SerialName("avg_speed_kmh") val avgSpeedKmh: Double = 0.0,
    @SerialName("max_g_force") val maxGForce: Double = 0.0,
    @SerialName("road_smoothness") val roadSmoothness: Double = 0.0,
    @SerialName("route_points_json") val routePointsJson: String? = null,
    @SerialName("vehicle_make") val vehicleMake: String? = null,
    @SerialName("vehicle_model") val vehicleModel: String? = null,
    @SerialName("vehicle_year") val vehicleYear: Int? = null,
    val rarity: String? = null
)

@Serializable
data class ContentUpdateRequestDto(
    val title: String? = null,
    val description: String? = null,
    val category: String? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("media_urls") val mediaUrls: List<String>? = null,
    @SerialName("video_url") val videoUrl: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    @SerialName("location_name") val locationName: String? = null,
    @SerialName("distance_km") val distanceKm: Double? = null,
    @SerialName("avg_speed_kmh") val avgSpeedKmh: Double? = null,
    @SerialName("max_g_force") val maxGForce: Double? = null,
    @SerialName("road_smoothness") val roadSmoothness: Double? = null,
    @SerialName("vehicle_make") val vehicleMake: String? = null,
    @SerialName("vehicle_model") val vehicleModel: String? = null,
    @SerialName("vehicle_year") val vehicleYear: Int? = null,
    val rarity: String? = null
)

@Serializable
data class ContentDeleteResponseDto(
    val deleted: Boolean = true,
    val id: Int = 0
)

@Serializable
data class UploadResponseDto(
    val filename: String,
    @SerialName("image_url") val imageUrl: String,
    @SerialName("media_type") val mediaType: String = "image"
)

@Serializable
data class VehicleIdentifyRequestDto(
    val labels: List<String> = emptyList(),
    @SerialName("ocr_text") val ocrText: List<String> = emptyList(),
    val hint: String? = null,
    val category: String = "CAR_SPOTTING"
)

@Serializable
data class VehicleIdentifyResponseDto(
    @SerialName("vehicle_make") val vehicleMake: String? = null,
    @SerialName("vehicle_model") val vehicleModel: String? = null,
    @SerialName("vehicle_year") val vehicleYear: Int? = null,
    val brand: String? = null,
    val model: String? = null,
    val year: Int? = null,
    val rarity: String = "COMMON",
    val confidence: Double = 0.55,
    @SerialName("is_exact_match") val isExactMatch: Boolean = false,
    @SerialName("detected_type_label") val detectedTypeLabel: String? = null,
    @SerialName("ocr_text_detected") val ocrTextDetected: List<String> = emptyList(),
    @SerialName("matched_labels") val matchedLabels: List<String> = emptyList(),
    val notes: String? = null,
    val source: String = "local_fallback"
)

@Serializable
data class CollectionDto(
    val id: Int,
    @SerialName("user_id") val userId: Int,
    val username: String,
    val name: String,
    val description: String? = null,
    @SerialName("is_public") val isPublic: Boolean = true,
    @SerialName("items_count") val itemsCount: Int = 0,
    @SerialName("content_ids") val contentIds: List<Int> = emptyList(),
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class RateRequestDto(val score: Int)

@Serializable
data class RatingItemDto(
    val id: Int,
    @SerialName("content_id") val contentId: Int,
    @SerialName("user_id") val userId: Int,
    val username: String,
    val score: Int,
    @SerialName("created_at") val createdAt: String
)

@Serializable
data class RatingsSummaryDto(
    @SerialName("content_id") val contentId: Int,
    @SerialName("avg_rating") val avgRating: Double,
    @SerialName("total_ratings") val totalRatings: Int,
    val histogram: Map<String, Int> = emptyMap(),
    val ratings: List<RatingItemDto> = emptyList(),
    @SerialName("liked_by_me") val likedByMe: Boolean = false
)

@Serializable
data class CommentDto(
    val id: Int,
    @SerialName("content_id") val contentId: Int,
    @SerialName("user_id") val userId: Int,
    val username: String,
    val text: String,
    @SerialName("created_at") val createdAt: String
)

@Serializable
data class LikeToggleResponseDto(
    @SerialName("content_id") val contentId: Int,
    val liked: Boolean,
    @SerialName("likes_count") val likesCount: Int
)

@Serializable
data class CommentCreateRequestDto(
    val text: String
)

@Serializable
data class CollectionCreateRequestDto(
    val name: String,
    val description: String? = null,
    @SerialName("is_public") val isPublic: Boolean = true
)

@Serializable
data class CollectionAddItemRequestDto(
    @SerialName("content_id") val contentId: Int
)

@Serializable
data class ShareMessageRequestDto(
    @SerialName("recipient_id") val recipientId: Int,
    @SerialName("content_id") val contentId: Int? = null,
    val message: String
)

@Serializable
data class MessageDto(
    val id: Int,
    @SerialName("sender_id") val senderId: Int,
    @SerialName("sender_username") val senderUsername: String,
    @SerialName("recipient_id") val recipientId: Int,
    @SerialName("content_id") val contentId: Int? = null,
    val message: String,
    @SerialName("created_at") val createdAt: String
)

@Serializable
data class InboxConversationDto(
    @SerialName("other_user_id") val otherUserId: Int,
    @SerialName("other_username") val otherUsername: String? = null,
    @SerialName("last_message") val lastMessage: MessageDto,
    @SerialName("messages_count") val messagesCount: Int = 0
)

@Serializable
data class ViewRecordResponseDto(
    @SerialName("content_id") val contentId: Int,
    @SerialName("views_count") val viewsCount: Int
)

@Serializable
data class UserDashboardDto(
    @SerialName("user_id") val userId: Int,
    @SerialName("total_contents") val totalContents: Int = 0,
    @SerialName("total_views") val totalViews: Int = 0,
    @SerialName("total_comments") val totalComments: Int = 0,
    @SerialName("total_likes") val totalLikes: Int = 0,
    @SerialName("avg_rating") val avgRating: Double = 0.0,
    @SerialName("total_ratings") val totalRatings: Int = 0,
    @SerialName("rating_histogram") val ratingHistogram: Map<String, Int> = emptyMap(),
    @SerialName("total_distance_km") val totalDistanceKm: Double = 0.0,
    @SerialName("pokedex_by_rarity") val pokedexByRarity: Map<String, Int> = emptyMap(),
    @SerialName("contents_by_category") val contentsByCategory: Map<String, Int> = emptyMap(),
    @SerialName("degraded_services") val degradedServices: List<String> = emptyList()
)

@Serializable
data class NotificationDto(
    val id: Int,
    @SerialName("user_id") val userId: Int,
    @SerialName("actor_id") val actorId: Int? = null,
    @SerialName("actor_username") val actorUsername: String? = null,
    val type: String,
    val title: String,
    val message: String,
    @SerialName("reference_id") val referenceId: Int? = null,
    @SerialName("is_read") val isRead: Boolean,
    @SerialName("created_at") val createdAt: String
)

@Serializable
data class NotificationsListResponseDto(
    @SerialName("user_id") val userId: Int,
    @SerialName("unread_count") val unreadCount: Int = 0,
    val notifications: List<NotificationDto> = emptyList()
)

@Serializable
data class ApiErrorDto(
    val detail: String? = null,
    val message: String? = null,
    val status: String? = null,
    val fallback: Boolean? = null
)
