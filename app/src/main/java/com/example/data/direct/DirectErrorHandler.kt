package com.example.data.direct

import android.util.Log
import com.example.model.DirectErrorLogEntry
import org.json.JSONObject
import java.util.UUID

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE,
    BACKUP,
    RESTORE
}

object DirectErrorHandler {
    private const val TAG = "DirectLocalError"

    private val recentBuffer = ArrayDeque<DirectErrorLogEntry>(40)

    @Synchronized
    fun recordLocalError(
        exception: Throwable,
        operationType: OperationType,
        target: String
    ): String {
        val message = exception.message?.takeIf { it.isNotBlank() } ?: exception.javaClass.simpleName
        val entry = DirectErrorLogEntry(
            id = "err_${UUID.randomUUID()}",
            operation = operationType.name,
            target = target,
            message = message,
            createdAtMs = System.currentTimeMillis()
        )
        if (recentBuffer.size >= 40) recentBuffer.removeFirst()
        recentBuffer.addLast(entry)

        val payload = JSONObject().apply {
            put("operation", operationType.name.lowercase())
            put("target", target)
            put("error", message)
            put("timestampMs", entry.createdAtMs)
        }
        Log.e(TAG, payload.toString())
        return message
    }

    @Synchronized
    fun getRecentErrors(): List<DirectErrorLogEntry> = recentBuffer.toList().reversed()

    @Synchronized
    fun clearRecentErrors() {
        recentBuffer.clear()
    }
}
