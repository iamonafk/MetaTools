package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "mapping_sources",
    indices = [Index(value = ["sourceType"], unique = true)]
)
data class MappingSourceEntity(
    @PrimaryKey val sourceType: String, // "BUILT_IN" or "CUSTOM"
    val name: String,
    val fingerprint: String,
    val byteSize: Long,
    val universalCount: Int,
    val subFlagCount: Int,
    val categoryCount: Int,
    val updatedAt: Long
)

@Entity(
    tableName = "mapping_categories",
    primaryKeys = ["sourceType", "categoryName"],
    indices = [Index(value = ["sourceType", "sortOrder"])]
)
data class MappingCategoryEntity(
    val sourceType: String,
    val categoryName: String,
    val universalCount: Int,
    val subFlagCount: Int,
    val sortOrder: Int
)

@Entity(
    tableName = "cached_universal_flags",
    primaryKeys = ["sourceType", "sortIndex"],
    indices = [
        Index(value = ["sourceType", "category"]),
        Index(value = ["sourceType", "code"]),
        Index(value = ["sourceType", "nameLower"])
    ]
)
data class CachedUniversalFlagEntity(
    val sourceType: String,
    val sortIndex: Int,
    val code: String,
    val name: String,
    val nameLower: String,
    val category: String,
    val subCount: Int,
    val originalEntry: String
)

@Entity(
    tableName = "operation_history",
    indices = [Index(value = ["toolId", "timestamp"])]
)
data class OperationHistoryEntity(
    @PrimaryKey val id: String,
    val toolId: String,
    val title: String,
    val detail: String,
    val success: Boolean,
    val durationMs: Long,
    val timestamp: Long
)

@Entity(tableName = "tool_preferences")
data class ToolPreferenceEntity(
    @PrimaryKey val prefKey: String,
    val prefValue: String,
    val updatedAt: Long
)

@Entity(tableName = "file_cache_metadata")
data class FileCacheMetadataEntity(
    @PrimaryKey val slotKey: String,
    val fileName: String,
    val format: String,
    val byteSize: Long,
    val universalCount: Int,
    val subFlagCount: Int,
    val fingerprint: String,
    val updatedAt: Long
)
