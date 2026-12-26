package com.example.data.direct.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        LocalDirectProfileEntity::class,
        LocalConversationEntity::class,
        LocalMessageEntity::class,
        LocalBlockEntity::class,
        LocalRestrictedEntity::class,
        LocalConnectionEntity::class,
        LocalFavoriteProfileEntity::class,
        LocalRecentProfileEntity::class,
        LocalBookmarkEntity::class,
        LocalReportEntity::class,
        LocalSecurityEventEntity::class,
        LocalErrorLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class DirectLocalDatabase : RoomDatabase() {
    abstract fun directDao(): DirectLocalDao

    fun runIntegrityCheck(): Pair<Boolean, String> = runCatching {
        val cursor = openHelper.readableDatabase.query("PRAGMA integrity_check")
        cursor.use {
            if (it.moveToFirst()) {
                val res = it.getString(0) ?: "unknown"
                (res.equals("ok", ignoreCase = true)) to res
            } else {
                false to "empty integrity response"
            }
        }
    }.getOrElse { false to (it.message ?: "integrity check failed") }

    companion object {
        const val DB_NAME = "metatools_direct_local.db"

        /**
         * Explicit non-destructive migration registry.
         * Never use fallbackToDestructiveMigration() on user-authored messages.
         */
        val ALL_MIGRATIONS: Array<Migration> = emptyArray()

        @Volatile
        private var instance: DirectLocalDatabase? = null

        fun getInstance(context: Context): DirectLocalDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    DirectLocalDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(*ALL_MIGRATIONS)
                    .addCallback(object : Callback() {
                        override fun onOpen(db: SupportSQLiteDatabase) {
                            super.onOpen(db)
                            runCatching { db.execSQL("PRAGMA foreign_keys = ON") }
                        }
                    })
                    .build()
                    .also { instance = it }
            }
    }
}
