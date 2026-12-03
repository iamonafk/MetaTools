package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface MetaToolsDao {

    @Query("SELECT * FROM mapping_sources WHERE sourceType = :sourceType LIMIT 1")
    suspend fun getMappingSource(sourceType: String): MappingSourceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMappingSource(source: MappingSourceEntity)

    @Query("SELECT * FROM mapping_categories WHERE sourceType = :sourceType ORDER BY sortOrder ASC")
    suspend fun getCategoriesForSource(sourceType: String): List<MappingCategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<MappingCategoryEntity>)

    @Query("DELETE FROM mapping_categories WHERE sourceType = :sourceType")
    suspend fun deleteCategoriesForSource(sourceType: String)

    @Query("SELECT * FROM cached_universal_flags WHERE sourceType = :sourceType ORDER BY sortIndex ASC")
    suspend fun getAllFlagsForSource(sourceType: String): List<CachedUniversalFlagEntity>

    @Query("SELECT * FROM cached_universal_flags WHERE sourceType = :sourceType ORDER BY sortIndex ASC LIMIT :limit OFFSET :offset")
    suspend fun getFlagsPaged(sourceType: String, limit: Int, offset: Int): List<CachedUniversalFlagEntity>

    @Query("SELECT * FROM cached_universal_flags WHERE sourceType = :sourceType AND category = :category ORDER BY sortIndex ASC LIMIT :limit OFFSET :offset")
    suspend fun getFlagsByCategoryPaged(
        sourceType: String,
        category: String,
        limit: Int,
        offset: Int
    ): List<CachedUniversalFlagEntity>

    @Query("SELECT COUNT(*) FROM cached_universal_flags WHERE sourceType = :sourceType")
    suspend fun getFlagCountForSource(sourceType: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFlagBatch(flags: List<CachedUniversalFlagEntity>)

    @Query("DELETE FROM cached_universal_flags WHERE sourceType = :sourceType")
    suspend fun deleteFlagsForSource(sourceType: String)

    @Transaction
    suspend fun replaceMappingSnapshot(
        source: MappingSourceEntity,
        categories: List<MappingCategoryEntity>,
        flags: List<CachedUniversalFlagEntity>
    ) {
        deleteFlagsForSource(source.sourceType)
        deleteCategoriesForSource(source.sourceType)
        upsertMappingSource(source)
        if (categories.isNotEmpty()) {
            insertCategories(categories)
        }
        flags.chunked(500).forEach { batch ->
            insertFlagBatch(batch)
        }
    }

    @Transaction
    suspend fun clearMappingSnapshot(sourceType: String) {
        deleteFlagsForSource(sourceType)
        deleteCategoriesForSource(sourceType)
    }

    // Operation History
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOperationHistory(entry: OperationHistoryEntity)

    @Query("SELECT * FROM operation_history WHERE toolId = :toolId ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getOperationHistory(toolId: String, limit: Int = 30): List<OperationHistoryEntity>

    @Query("DELETE FROM operation_history WHERE toolId = :toolId AND id NOT IN (SELECT id FROM operation_history WHERE toolId = :toolId ORDER BY timestamp DESC LIMIT :keepLimit)")
    suspend fun trimOperationHistory(toolId: String, keepLimit: Int = 50)

    // Tool Preferences
    @Query("SELECT prefValue FROM tool_preferences WHERE prefKey = :key LIMIT 1")
    suspend fun getPreference(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putPreference(pref: ToolPreferenceEntity)

    // File Cache Metadata
    @Query("SELECT * FROM file_cache_metadata WHERE slotKey = :slotKey LIMIT 1")
    suspend fun getFileCacheMetadata(slotKey: String): FileCacheMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFileCacheMetadata(meta: FileCacheMetadataEntity)

    @Query("DELETE FROM file_cache_metadata WHERE slotKey = :slotKey")
    suspend fun deleteFileCacheMetadata(slotKey: String)
}
