package com.example.data

import com.example.model.UniversalFlag

/**
 * Lightweight in-memory handoff payload bridging an active comparison in
 * the Mapping Tool directly into Mapping Comparator & Backup Updater Studio
 * without duplicating any backup updater engine or UI.
 */
data class MappingCompareHandoffPayload(
    val oldSourceName: String,
    val oldFlags: List<UniversalFlag>,
    val newSourceName: String,
    val newFlags: List<UniversalFlag>,
    val createdAt: Long = System.currentTimeMillis()
)

object MappingCompareHandoff {
    @Volatile
    private var pendingPayload: MappingCompareHandoffPayload? = null

    fun setPending(payload: MappingCompareHandoffPayload) {
        pendingPayload = payload
    }

    fun consumePending(): MappingCompareHandoffPayload? {
        val current = pendingPayload
        pendingPayload = null
        return current
    }
}
