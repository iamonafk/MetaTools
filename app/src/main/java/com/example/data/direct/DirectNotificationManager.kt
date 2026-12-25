package com.example.data.direct

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.DirectNotificationDiagnostics

object DirectNotificationManager {
    const val EXTRA_DIRECT_CONVERSATION_ID = "extra_direct_conversation_id"

    const val CH_MESSAGES = "direct_messages"
    const val CH_REQUESTS = "direct_requests"
    const val CH_REACTIONS = "direct_reactions"
    const val CH_MEDIA = "direct_media"
    const val CH_VOICE = "direct_voice"
    const val CH_SECURITY = "direct_security"

    private const val GROUP_KEY = "com.example.direct.GROUP"
    private const val SUMMARY_ID = 94000

    private var lastAlertSummary: String = "No alerts sent in this session."

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channels = listOf(
            NotificationChannel(CH_MESSAGES, "Direct Messages", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Incoming 1-to-1 MetaTools Direct messages"
            },
            NotificationChannel(CH_REQUESTS, "Message Requests", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "New conversation requests from permitted users"
            },
            NotificationChannel(CH_REACTIONS, "Message Reactions", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Emoji reactions on your messages"
            },
            NotificationChannel(CH_MEDIA, "Photos & Videos", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Incoming photo and video attachments"
            },
            NotificationChannel(CH_VOICE, "Voice Messages", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Incoming voice notes"
            },
            NotificationChannel(CH_SECURITY, "Security Alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Session, sign-in, and privacy alerts"
            }
        )
        channels.forEach { manager.createNotificationChannel(it) }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun showMessageNotification(
        context: Context,
        conversationId: String,
        senderName: String,
        previewText: String,
        channelId: String = CH_MESSAGES,
        hidePreviewOnLockScreen: Boolean = true,
        muted: Boolean = false
    ) {
        if (muted || !hasNotificationPermission(context)) return
        ensureChannels(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_DIRECT_CONVERSATION_ID, conversationId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            conversationId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = if (hidePreviewOnLockScreen) previewText else previewText
        val publicPlaceholder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.inbox_unread)
            .setContentTitle("MetaTools Direct")
            .setContentText("New message")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.inbox_unread)
            .setContentTitle(senderName)
            .setContentText(contentText)
            .setPublicVersion(publicPlaceholder)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setGroup(GROUP_KEY)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        val summary = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.inbox_unread)
            .setContentTitle("MetaTools Direct")
            .setContentText("You have unread messages")
            .setGroup(GROUP_KEY)
            .setGroupSummary(true)
            .setAutoCancel(true)
            .build()

        runCatching {
            val nm = NotificationManagerCompat.from(context)
            nm.notify(conversationId.hashCode(), notification)
            nm.notify(SUMMARY_ID, summary)
            lastAlertSummary = "Sent to $senderName thread"
        }.onFailure {
            lastAlertSummary = "Delivery blocked: ${it.message ?: "unknown"}"
        }
    }

    fun getDiagnostics(
        context: Context,
        realtimeListenerActive: Boolean,
        lockScreenHidden: Boolean
    ): DirectNotificationDiagnostics {
        ensureChannels(context)
        val count = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(NotificationManager::class.java)
                ?.notificationChannels
                ?.count { it.id.startsWith("direct_") } ?: 0
        } else 6
        return DirectNotificationDiagnostics(
            postNotificationGranted = hasNotificationPermission(context),
            channelsRegistered = count,
            inAppRealtimeActive = realtimeListenerActive,
            lockScreenPrivacyHidden = lockScreenHidden,
            fcmConfigured = false,
            lastAlertSummary = lastAlertSummary
        )
    }
}
