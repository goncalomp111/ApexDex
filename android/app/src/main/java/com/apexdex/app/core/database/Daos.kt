package com.apexdex.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ContentDao {
    @Query("SELECT * FROM contents ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<ContentEntity>>

    @Query("SELECT * FROM contents WHERE isPersonalized = 1 ORDER BY relevanceScore DESC, createdAt DESC")
    fun observePersonalized(): Flow<List<ContentEntity>>

    @Query("SELECT * FROM contents WHERE authorId = :userId ORDER BY createdAt DESC, id DESC")
    fun observeByAuthor(userId: Int): Flow<List<ContentEntity>>

    @Query("SELECT * FROM contents WHERE id = :contentId LIMIT 1")
    fun observeById(contentId: Int): Flow<ContentEntity?>

    @Query("SELECT * FROM contents WHERE id = :contentId LIMIT 1")
    suspend fun getByIdOnce(contentId: Int): ContentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<ContentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ContentEntity)

    @Query("DELETE FROM contents WHERE id = :contentId")
    suspend fun deleteById(contentId: Int)

    @Query("UPDATE contents SET viewsCount = :viewsCount WHERE id = :contentId")
    suspend fun updateViewsCount(contentId: Int, viewsCount: Int)

    @Query("DELETE FROM contents WHERE isPersonalized = 1")
    suspend fun clearPersonalizedFlags()
}

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    fun observeById(userId: Int): Flow<UserEntity?>

    @Query(
        "SELECT * FROM users WHERE (:q = '' OR username LIKE '%' || :q || '%' " +
            "OR COALESCE(fullName, '') LIKE '%' || :q || '%' " +
            "OR COALESCE(bio, '') LIKE '%' || :q || '%') ORDER BY username ASC"
    )
    fun searchUsers(q: String): Flow<List<UserEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(user: UserEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(users: List<UserEntity>)
}

@Dao
interface CollectionDao {
    @Query("SELECT * FROM collections WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeByUser(userId: Int): Flow<List<CollectionEntity>>

    @Query("SELECT * FROM collections WHERE id = :collectionId LIMIT 1")
    fun observeById(collectionId: Int): Flow<CollectionEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(collection: CollectionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(collections: List<CollectionEntity>)
}

@Dao
interface PendingUploadDao {
    @Query("SELECT * FROM pending_uploads ORDER BY createdAtMs ASC")
    fun observeAll(): Flow<List<PendingUploadEntity>>

    @Query("SELECT * FROM pending_uploads ORDER BY createdAtMs ASC")
    suspend fun getAllOnce(): List<PendingUploadEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: PendingUploadEntity): Long

    @Query("DELETE FROM pending_uploads WHERE localId = :localId")
    suspend fun deleteById(localId: Long)

    @Query("UPDATE pending_uploads SET retryCount = retryCount + 1, lastError = :error WHERE localId = :localId")
    suspend fun recordFailure(localId: Long, error: String?)
}

@Dao
interface PendingSocialActionDao {
    @Query("SELECT COUNT(*) FROM pending_social_actions")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM pending_social_actions ORDER BY createdAtMs ASC")
    suspend fun getAllOnce(): List<PendingSocialActionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(action: PendingSocialActionEntity): Long

    @Query("DELETE FROM pending_social_actions WHERE localId = :localId")
    suspend fun deleteById(localId: Long)

    @Query("UPDATE pending_social_actions SET retryCount = retryCount + 1 WHERE localId = :localId")
    suspend fun incrementRetry(localId: Long)
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications WHERE userId = :userId ORDER BY id DESC")
    fun observeByUser(userId: Int): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM notifications WHERE userId = :userId AND isRead = 0")
    fun observeUnreadCount(userId: Int): Flow<Int>

    @Query("SELECT id FROM notifications WHERE userId = :userId")
    suspend fun getExistingIdsForUser(userId: Int): List<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: NotificationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<NotificationEntity>)
}

@Dao
interface DraftDao {
    @Query("SELECT * FROM drafts ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<DraftEntity>>

    @Query("SELECT * FROM drafts WHERE localId = :localId LIMIT 1")
    suspend fun getById(localId: Long): DraftEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(draft: DraftEntity): Long

    @Query("DELETE FROM drafts WHERE localId = :localId")
    suspend fun deleteById(localId: Long)
}
