package com.example.data.direct.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DirectLocalDao {
    // Profiles
    @Query("SELECT * FROM local_direct_profiles ORDER BY isPrimaryIdentity DESC, displayName COLLATE NOCASE ASC")
    fun observeAllProfiles(): Flow<List<LocalDirectProfileEntity>>

    @Query("SELECT * FROM local_direct_profiles ORDER BY isPrimaryIdentity DESC, displayName COLLATE NOCASE ASC")
    suspend fun getAllProfiles(): List<LocalDirectProfileEntity>

    @Query("SELECT * FROM local_direct_profiles WHERE id = :id LIMIT 1")
    suspend fun getProfileById(id: String): LocalDirectProfileEntity?

    @Query("SELECT * FROM local_direct_profiles WHERE LOWER(username) = LOWER(:username) LIMIT 1")
    suspend fun getProfileByUsername(username: String): LocalDirectProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(entity: LocalDirectProfileEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertProfileIfAbsent(entity: LocalDirectProfileEntity)

    @Query("DELETE FROM local_direct_profiles WHERE id = :id AND isPrimaryIdentity = 0")
    suspend fun deleteSecondaryProfile(id: String)

    // Conversations
    @Query("SELECT * FROM local_conversations ORDER BY CASE WHEN lastMessageAtMs > 0 THEN lastMessageAtMs ELSE updatedAtMs END DESC")
    fun observeAllConversations(): Flow<List<LocalConversationEntity>>

    @Query("SELECT * FROM local_conversations ORDER BY CASE WHEN lastMessageAtMs > 0 THEN lastMessageAtMs ELSE updatedAtMs END DESC")
    suspend fun getAllConversations(): List<LocalConversationEntity>

    @Query("SELECT * FROM local_conversations WHERE id = :id LIMIT 1")
    suspend fun getConversationById(id: String): LocalConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(entity: LocalConversationEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertConversationIfAbsent(entity: LocalConversationEntity)

    @Query("DELETE FROM local_conversations WHERE id = :id")
    suspend fun deleteConversationById(id: String)

    @Query("UPDATE local_conversations SET draftText = :draft, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun updateDraft(id: String, draft: String, updatedAtMs: Long)

    // Messages
    @Query("SELECT * FROM local_messages WHERE conversationId = :conversationId ORDER BY createdAtMs ASC LIMIT :limit")
    fun observeMessages(conversationId: String, limit: Int): Flow<List<LocalMessageEntity>>

    @Query("SELECT * FROM local_messages ORDER BY createdAtMs ASC")
    suspend fun getAllMessages(): List<LocalMessageEntity>

    @Query("SELECT * FROM local_messages WHERE conversationId = :conversationId ORDER BY createdAtMs ASC")
    suspend fun getMessagesForConversation(conversationId: String): List<LocalMessageEntity>

    @Query("SELECT * FROM local_messages WHERE id = :id LIMIT 1")
    suspend fun getMessageById(id: String): LocalMessageEntity?

    @Query("SELECT * FROM local_messages WHERE LOWER(text) LIKE '%' || LOWER(:query) || '%' OR LOWER(mediaFileName) LIKE '%' || LOWER(:query) || '%' ORDER BY createdAtMs DESC LIMIT 100")
    suspend fun searchAllMessages(query: String): List<LocalMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(entity: LocalMessageEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMessageIfAbsent(entity: LocalMessageEntity)

    @Query("DELETE FROM local_messages WHERE conversationId = :conversationId")
    suspend fun deleteMessagesByConversation(conversationId: String)

    @Query("SELECT COUNT(*) FROM local_messages")
    suspend fun countAllMessages(): Int

    @Query("SELECT COUNT(*) FROM local_messages WHERE type = :type")
    suspend fun countMessagesByType(type: String): Int

    @Query("SELECT mediaLocalPath FROM local_messages WHERE mediaLocalPath != ''")
    suspend fun getAllReferencedMediaPaths(): List<String>

    @Query("SELECT mediaThumbLocalPath FROM local_messages WHERE mediaThumbLocalPath != ''")
    suspend fun getAllReferencedThumbPaths(): List<String>

    @Query("SELECT avatarFilePath FROM local_direct_profiles WHERE avatarFilePath != ''")
    suspend fun getAllReferencedAvatarPaths(): List<String>

    // Blocks
    @Query("SELECT * FROM local_blocks WHERE ownerUid = :ownerUid ORDER BY createdAtMs DESC")
    fun observeBlocks(ownerUid: String): Flow<List<LocalBlockEntity>>

    @Query("SELECT * FROM local_blocks")
    suspend fun getAllBlocks(): List<LocalBlockEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBlock(entity: LocalBlockEntity)

    @Query("DELETE FROM local_blocks WHERE ownerUid = :ownerUid AND blockedUid = :blockedUid")
    suspend fun deleteBlock(ownerUid: String, blockedUid: String)

    // Restricted
    @Query("SELECT * FROM local_restricted WHERE ownerUid = :ownerUid ORDER BY createdAtMs DESC")
    fun observeRestricted(ownerUid: String): Flow<List<LocalRestrictedEntity>>

    @Query("SELECT * FROM local_restricted")
    suspend fun getAllRestricted(): List<LocalRestrictedEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRestricted(entity: LocalRestrictedEntity)

    @Query("DELETE FROM local_restricted WHERE ownerUid = :ownerUid AND restrictedUid = :restrictedUid")
    suspend fun deleteRestricted(ownerUid: String, restrictedUid: String)

    // Connections
    @Query("SELECT * FROM local_connections WHERE ownerUid = :ownerUid ORDER BY updatedAtMs DESC")
    fun observeConnections(ownerUid: String): Flow<List<LocalConnectionEntity>>

    @Query("SELECT * FROM local_connections")
    suspend fun getAllConnections(): List<LocalConnectionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConnection(entity: LocalConnectionEntity)

    @Query("DELETE FROM local_connections WHERE ownerUid = :ownerUid AND targetUid = :targetUid")
    suspend fun deleteConnection(ownerUid: String, targetUid: String)

    // Favorites & Recents
    @Query("SELECT * FROM local_favorite_profiles WHERE ownerUid = :ownerUid ORDER BY createdAtMs DESC")
    fun observeFavorites(ownerUid: String): Flow<List<LocalFavoriteProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavorite(entity: LocalFavoriteProfileEntity)

    @Query("DELETE FROM local_favorite_profiles WHERE ownerUid = :ownerUid AND profileId = :profileId")
    suspend fun deleteFavorite(ownerUid: String, profileId: String)

    @Query("SELECT * FROM local_recent_profiles WHERE ownerUid = :ownerUid ORDER BY viewedAtMs DESC LIMIT 20")
    fun observeRecents(ownerUid: String): Flow<List<LocalRecentProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecent(entity: LocalRecentProfileEntity)

    // Bookmarks
    @Query("SELECT * FROM local_bookmarks WHERE ownerUid = :ownerUid ORDER BY createdAtMs DESC")
    fun observeBookmarks(ownerUid: String): Flow<List<LocalBookmarkEntity>>

    @Query("SELECT * FROM local_bookmarks")
    suspend fun getAllBookmarks(): List<LocalBookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmark(entity: LocalBookmarkEntity)

    @Query("DELETE FROM local_bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: String)

    // Reports
    @Query("SELECT * FROM local_reports ORDER BY createdAtMs DESC")
    fun observeReports(): Flow<List<LocalReportEntity>>

    @Query("SELECT * FROM local_reports")
    suspend fun getAllReports(): List<LocalReportEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReport(entity: LocalReportEntity)

    // Security Events
    @Query("SELECT * FROM local_security_events WHERE ownerUid = :ownerUid ORDER BY createdAtMs DESC LIMIT 60")
    fun observeSecurityEvents(ownerUid: String): Flow<List<LocalSecurityEventEntity>>

    @Query("SELECT * FROM local_security_events")
    suspend fun getAllSecurityEvents(): List<LocalSecurityEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSecurityEvent(entity: LocalSecurityEventEntity)

    // Error Logs
    @Query("SELECT * FROM local_error_logs ORDER BY createdAtMs DESC LIMIT 50")
    suspend fun getRecentErrorLogs(): List<LocalErrorLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertErrorLog(entity: LocalErrorLogEntity)

    @Query("DELETE FROM local_error_logs")
    suspend fun clearErrorLogs()
}
