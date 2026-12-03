package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        MappingSourceEntity::class,
        MappingCategoryEntity::class,
        CachedUniversalFlagEntity::class,
        OperationHistoryEntity::class,
        ToolPreferenceEntity::class,
        FileCacheMetadataEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MetaToolsDatabase : RoomDatabase() {
    abstract fun metaToolsDao(): MetaToolsDao

    companion object {
        @Volatile
        private var INSTANCE: MetaToolsDatabase? = null

        fun getInstance(context: Context): MetaToolsDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MetaToolsDatabase::class.java,
                    "metatools_cache.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
