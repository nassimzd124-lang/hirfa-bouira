package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProfileEntity::class,
        ListingEntity::class,
        CommentEntity::class,
        ReviewEntity::class,
        ThreadEntity::class,
        MessageEntity::class,
        BlockEntity::class,
        DraftEntity::class,
        SyncQueueEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class HirfaDatabase : RoomDatabase() {
    abstract fun dao(): HirfaDao

    companion object {
        @Volatile
        private var INSTANCE: HirfaDatabase? = null

        fun getInstance(context: Context): HirfaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    HirfaDatabase::class.java,
                    "hirfa_bouira.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
        }
    }
}
