package com.apexdex.app.data.repository

import com.apexdex.app.core.database.UserDao
import com.apexdex.app.core.datastore.SessionAndPreferencesManager
import com.apexdex.app.core.datastore.SessionState
import com.apexdex.app.core.network.ApexDexApiService
import com.apexdex.app.core.network.LoginRequestDto
import com.apexdex.app.core.network.RegisterRequestDto
import com.apexdex.app.data.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

interface AuthRepository {
    val sessionFlow: Flow<SessionState>
    suspend fun login(username: String, password: String): Result<UserProfile>
    suspend fun register(
        username: String,
        email: String,
        password: String,
        fullName: String?,
        bio: String?,
        interests: List<String>
    ): Result<UserProfile>
    suspend fun enterGuestMode()
    suspend fun logout()
    suspend fun toggleTheme()
}

class DefaultAuthRepository(
    private val api: ApexDexApiService,
    private val userDao: UserDao,
    private val sessionManager: SessionAndPreferencesManager
) : AuthRepository {
    override val sessionFlow: Flow<SessionState> = sessionManager.sessionFlow

    override suspend fun login(username: String, password: String): Result<UserProfile> =
        withContext(Dispatchers.IO) {
            runCatching {
                val response = api.login(LoginRequestDto(username = username.trim(), password = password))
                sessionManager.saveAuthenticatedSession(
                    token = response.accessToken,
                    userId = response.user.id,
                    username = response.user.username,
                    interests = response.user.interests
                )
                val entity = response.user.toEntity()
                userDao.upsert(entity)
                entity.toDomain()
            }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
        }

    override suspend fun register(
        username: String,
        email: String,
        password: String,
        fullName: String?,
        bio: String?,
        interests: List<String>
    ): Result<UserProfile> = withContext(Dispatchers.IO) {
        runCatching {
            val response = api.register(
                RegisterRequestDto(
                    username = username.trim(),
                    email = email.trim(),
                    password = password,
                    fullName = fullName?.trim()?.takeIf { it.isNotEmpty() },
                    bio = bio?.trim()?.takeIf { it.isNotEmpty() },
                    interests = interests
                )
            )
            sessionManager.saveAuthenticatedSession(
                token = response.accessToken,
                userId = response.user.id,
                username = response.user.username,
                interests = response.user.interests
            )
            val entity = response.user.toEntity()
            userDao.upsert(entity)
            entity.toDomain()
        }.recoverCatching { throw IllegalStateException(it.toFriendlyMessage(), it) }
    }

    override suspend fun enterGuestMode() {
        withContext(Dispatchers.IO) {
            sessionManager.enterGuestMode()
        }
    }

    override suspend fun logout() {
        withContext(Dispatchers.IO) {
            sessionManager.clearSession()
        }
    }

    override suspend fun toggleTheme() {
        withContext(Dispatchers.IO) {
            sessionManager.toggleLightDarkTheme()
        }
    }
}
