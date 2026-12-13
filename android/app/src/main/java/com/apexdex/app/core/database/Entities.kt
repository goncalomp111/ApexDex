package com.apexdex.app.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "contents")
data class ContentEntity(
    @PrimaryKey val id: Int,
    val authorId: Int,
    val authorUsername: String,
    val title: String,
    val description: String,
    val category: String,
    val captureMode: String,
    val imageUrl: String?,
    val mediaUrlsCsv: String = "",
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
    val rarity: String?,
    val likesCount: Int,
    val commentsCount: Int,
    val ratingsCount: Int,
    val avgRating: Double,
    val viewsCount: Int,
    val createdAt: String,
    val isPersonalized: Boolean = false,
    val relevanceScore: Double = 0.0,
    val cachedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val id: Int,
    val username: String,
    val email: String?,
    val fullName: String?,
    val bio: String?,
    val avatarUrl: String?,
    val coverUrl: String? = null,
    val interestsCsv: String,
    val followersCount: Int,
    val followingCount: Int,
    val isFollowing: Boolean?,
    val createdAt: String?,
    val cachedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey val id: Int,
    val userId: Int,
    val username: String,
    val name: String,
    val description: String?,
    val isPublic: Boolean,
    val itemsCount: Int,
    val contentIdsCsv: String,
    val createdAt: String,
    val cachedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "pending_uploads")
data class PendingUploadEntity(
    @PrimaryKey(autoGenerate = true) val localId: Long = 0L,
    val title: String,
    val description: String,
    val category: String,
    val captureMode: String,
    val localImagePath: String?,
    val localMediaPathsCsv: String = "",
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
    val rarity: String?,
    val status: String = "PENDING_SYNC",
    val retryCount: Int = 0,
    val lastError: String? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "pending_social_actions")
data class PendingSocialActionEntity(
    @PrimaryKey(autoGenerate = true) val localId: Long = 0L,
    val actionType: String, // "LIKE" | "RATE" | "COMMENT"
    val contentId: Int,
    val score: Int? = null,
    val text: String? = null,
    val retryCount: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "drafts")
data class DraftEntity(
    @PrimaryKey(autoGenerate = true) val localId: Long = 0L,
    val title: String,
    val description: String,
    val category: String,
    val captureMode: String,
    val mediaUrisCsv: String = "",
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
    val rarity: String? = null,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey val id: Int,
    val userId: Int,
    val actorId: Int?,
    val actorUsername: String?,
    val type: String,
    val title: String,
    val message: String,
    val referenceId: Int?,
    val isRead: Boolean,
    val createdAt: String,
    val cachedAtMs: Long = System.currentTimeMillis()
)
