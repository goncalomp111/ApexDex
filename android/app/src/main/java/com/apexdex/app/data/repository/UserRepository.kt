package com.apexdex.app.data.repository

import com.apexdex.app.core.database.UserDao
import com.apexdex.app.core.datastore.SessionAndPreferencesManager
import com.apexdex.app.core.network.ApexDexApiService
import com.apexdex.app.core.network.UserProfileUpdateRequestDto
import com.apexdex.app.data.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File

interface UserRepository {
    fun observeUser(userId: Int): Flow<UserProfile?>
    fun searchCachedUsers(query: String): Flow<List<UserProfile>>
    suspend fun refreshUserProfile(userId: Int): Result<UserProfile>
    suspend fun refreshSearchUsers(query: String): Result<List<UserProfile>>
    suspend fun toggleFollow(userId: Int, currentlyFollowing: Boolean): Result<Boolean>
    suspend fun updateMyProfile(
        fullName: String?,
        bio: String?,
        interests: List<String>,
        coverUrl: String? = null
    ): Result<UserProfile> = Result.failure(UnsupportedOperationException())
    suspend fun uploadCoverImage(localFilePath: String): Result<UserProfile> =
        Result.failure(UnsupportedOperationException())
    suspend fun getFollowers(userId: Int): Result<List<UserProfile>> = Result.success(emptyList())
    suspend fun getFollowing(userId: Int): Result<List<UserProfile>> = Result.success(emptyList())
}

class DefaultUserRepository(
    private val api: ApexDexApiService,
    private val userDao: UserDao,
    private val sessionManager: SessionAndPreferencesManager? = null
) : UserRepository {
    override fun observeUser(userId: Int): Flow<UserProfile?> =
        userDao.observeById(userId).map { it?.toDomain() }

    override fun searchCachedUsers(query: String): Flow<List<UserProfile>> =
        userDao.searchUsers(query.trim()).map { list -> list.map { it.toDomain() } }

    override suspend fun refreshUserProfile(userId: Int): Result<UserProfile> =
        withContext(Dispatchers.IO) {
            runCatching {
                val dto = api.getUser(userId)
                val entity = dto.toEntity()
                userDao.upsert(entity)
                entity.toDomain()
            }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
        }

    override suspend fun refreshSearchUsers(query: String): Result<List<UserProfile>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val list = api.searchUsers(query = query.trim(), limit = 40)
                val entities = list.map { it.toEntity() }
                userDao.upsertAll(entities)
                entities.map { it.toDomain() }
            }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
        }

    override suspend fun toggleFollow(userId: Int, currentlyFollowing: Boolean): Result<Boolean> =
        withContext(Dispatchers.IO) {
            runCatching {
                val res = if (currentlyFollowing) {
                    api.unfollowUser(userId)
                } else {
                    api.followUser(userId)
                }
                runCatching {
                    val refreshed = api.getUser(userId)
                    userDao.upsert(refreshed.toEntity())
                }
                res.following
            }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
        }

    override suspend fun updateMyProfile(
        fullName: String?,
        bio: String?,
        interests: List<String>,
        coverUrl: String?
    ): Result<UserProfile> = withContext(Dispatchers.IO) {
        runCatching {
            val dto = api.updateProfile(
                UserProfileUpdateRequestDto(
                    fullName = fullName?.trim().orEmpty(),
                    bio = bio?.trim().orEmpty(),
                    coverUrl = coverUrl,
                    interests = interests
                )
            )
            val entity = dto.toEntity()
            userDao.upsert(entity)
            sessionManager?.updateInterests(dto.interests)
            entity.toDomain()
        }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
    }

    override suspend fun uploadCoverImage(localFilePath: String): Result<UserProfile> =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(localFilePath)
                require(file.exists()) { "Ficheiro de imagem de capa não encontrado." }
                val mime = when (file.extension.lowercase()) {
                    "png" -> "image/png"
                    "webp" -> "image/webp"
                    else -> "image/jpeg"
                }
                val reqBody = file.asRequestBody(mime.toMediaTypeOrNull())
                val part = MultipartBody.Part.createFormData("file", file.name, reqBody)
                val dto = api.uploadProfileCover(part)
                val entity = dto.toEntity()
                userDao.upsert(entity)
                entity.toDomain()
            }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
        }

    override suspend fun getFollowers(userId: Int): Result<List<UserProfile>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val dtos = api.getFollowers(userId)
                val entities = dtos.map { it.toEntity() }
                userDao.upsertAll(entities)
                entities.map { it.toDomain() }
            }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
        }

    override suspend fun getFollowing(userId: Int): Result<List<UserProfile>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val dtos = api.getFollowing(userId)
                val entities = dtos.map { it.toEntity() }
                userDao.upsertAll(entities)
                entities.map { it.toDomain() }
            }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
        }
}
