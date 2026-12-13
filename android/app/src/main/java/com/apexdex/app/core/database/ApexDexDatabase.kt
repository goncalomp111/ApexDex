package com.apexdex.app.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ContentEntity::class,
        UserEntity::class,
        CollectionEntity::class,
        PendingUploadEntity::class,
        PendingSocialActionEntity::class,
        NotificationEntity::class,
        DraftEntity::class
    ],
    version = 5,
    exportSchema = true
)
abstract class ApexDexDatabase : RoomDatabase() {
    abstract fun contentDao(): ContentDao
    abstract fun userDao(): UserDao
    abstract fun collectionDao(): CollectionDao
    abstract fun pendingUploadDao(): PendingUploadDao
    abstract fun pendingSocialActionDao(): PendingSocialActionDao
    abstract fun notificationDao(): NotificationDao
    abstract fun draftDao(): DraftDao

    companion object {
        fun create(context: Context): ApexDexDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                ApexDexDatabase::class.java,
                "apexdex_offline.db"
            ).fallbackToDestructiveMigration().build()
        }
    }
}
