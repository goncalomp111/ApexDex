package com.apexdex.app.core.network

import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface ApexDexApiService {

    // --- user-service ---
    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequestDto): AuthResponseDto

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequestDto): AuthResponseDto

    @GET("users/me")
    suspend fun getMe(): UserDto

    @PUT("users/me")
    suspend fun updateProfile(@Body request: UserProfileUpdateRequestDto): UserDto

    @Multipart
    @POST("users/me/cover")
    suspend fun uploadProfileCover(@Part file: MultipartBody.Part): UserDto

    @GET("users/{userId}")
    suspend fun getUser(@Path("userId") userId: Int): UserDto

    @GET("users")
    suspend fun searchUsers(
        @Query("q") query: String = "",
        @Query("limit") limit: Int = 30
    ): List<UserDto>

    @PUT("users/me/interests")
    suspend fun updateInterests(@Body request: InterestsUpdateRequestDto): UserDto

    @POST("users/{userId}/follow")
    suspend fun followUser(@Path("userId") userId: Int): FollowActionResponseDto

    @DELETE("users/{userId}/follow")
    suspend fun unfollowUser(@Path("userId") userId: Int): FollowActionResponseDto

    @GET("users/{userId}/followers")
    suspend fun getFollowers(@Path("userId") userId: Int): List<UserDto>

    @GET("users/{userId}/following")
    suspend fun getFollowing(@Path("userId") userId: Int): List<UserDto>

    // --- content-service ---
    @Multipart
    @POST("contents/upload")
    suspend fun uploadImage(@Part file: MultipartBody.Part): UploadResponseDto

    @Multipart
    @POST("contents/identify")
    suspend fun identifyVehicle(
        @Part image: MultipartBody.Part? = null,
        @Part("category") category: RequestBody,
        @Part("ocr_text") ocrText: RequestBody? = null,
        @Part("hint") hint: RequestBody? = null,
        @Part("labels") labels: RequestBody? = null
    ): VehicleIdentifyResponseDto

    @POST("contents")
    suspend fun createContent(@Body request: ContentCreateRequestDto): ContentDto

    @GET("contents")
    suspend fun getContents(
        @Query("category") category: String? = null,
        @Query("q") query: String? = null,
        @Query("sort_by") sortBy: String = "recent",
        @Query("user_id") userId: Int? = null,
        @Query("limit") limit: Int = 50,
        @Query("offset") offset: Int = 0
    ): ContentListResponseDto

    @GET("contents/feed/personalized")
    suspend fun getPersonalizedFeed(
        @Query("interests") interests: String? = null,
        @Query("following_ids") followingIds: String? = null,
        @Query("limit") limit: Int = 50,
        @Query("offset") offset: Int = 0
    ): ContentListResponseDto

    @GET("contents/{contentId}")
    suspend fun getContentDetail(@Path("contentId") contentId: Int): ContentDto

    @PUT("contents/{contentId}")
    suspend fun updateContent(
        @Path("contentId") contentId: Int,
        @Body request: ContentUpdateRequestDto
    ): ContentDto

    @DELETE("contents/{contentId}")
    suspend fun deleteContent(@Path("contentId") contentId: Int): ContentDeleteResponseDto

    // --- social-service ---
    @POST("social/contents/{contentId}/rate")
    suspend fun rateContent(
        @Path("contentId") contentId: Int,
        @Body request: RateRequestDto
    ): RatingsSummaryDto

    @GET("social/contents/{contentId}/ratings")
    suspend fun getContentRatings(@Path("contentId") contentId: Int): RatingsSummaryDto

    @POST("social/contents/{contentId}/like")
    suspend fun toggleLike(@Path("contentId") contentId: Int): LikeToggleResponseDto

    @GET("social/contents/{contentId}/comments")
    suspend fun getContentComments(@Path("contentId") contentId: Int): List<CommentDto>

    @POST("social/contents/{contentId}/comments")
    suspend fun postComment(
        @Path("contentId") contentId: Int,
        @Body request: CommentCreateRequestDto
    ): CommentDto

    @GET("social/users/{userId}/collections")
    suspend fun getUserCollections(@Path("userId") userId: Int): List<CollectionDto>

    @POST("social/collections")
    suspend fun createCollection(@Body request: CollectionCreateRequestDto): CollectionDto

    @POST("social/collections/{collectionId}/items")
    suspend fun addCollectionItem(
        @Path("collectionId") collectionId: Int,
        @Body request: CollectionAddItemRequestDto
    ): CollectionDto

    @DELETE("social/collections/{collectionId}/items/{contentId}")
    suspend fun removeCollectionItem(
        @Path("collectionId") collectionId: Int,
        @Path("contentId") contentId: Int
    ): CollectionDto

    @POST("social/messages/share")
    suspend fun shareMessage(@Body request: ShareMessageRequestDto): MessageDto

    @GET("social/messages/inbox")
    suspend fun getInbox(): List<InboxConversationDto>

    @GET("social/messages/thread/{otherUserId}")
    suspend fun getMessageThread(@Path("otherUserId") otherUserId: Int): List<MessageDto>

    // --- analytics-service ---
    @POST("analytics/views/{contentId}")
    suspend fun recordView(@Path("contentId") contentId: Int): ViewRecordResponseDto

    @GET("analytics/users/{userId}/dashboard")
    suspend fun getUserDashboard(@Path("userId") userId: Int): UserDashboardDto

    // --- notification-service ---
    @GET("notifications/{userId}")
    suspend fun getNotifications(@Path("userId") userId: Int): NotificationsListResponseDto

    @PATCH("notifications/{notificationId}/read")
    suspend fun markNotificationRead(@Path("notificationId") notificationId: Int): NotificationDto
}
