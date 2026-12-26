package com.example.data.direct

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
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

    private var lastAlertSummary: String = "No local alerts posted in this session."

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channels = listOf(
            NotificationChannel(CH_MESSAGES, "Direct Messages (Local)", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Local notifications for saved MetaTools Direct messages"
                enableVibration(true)
            },
            NotificationChannel(CH_REQUESTS, "Message Requests (Local)", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "New local message requests between MetaTools profiles"
            },
            NotificationChannel(CH_REACTIONS, "Message Reactions", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Emoji reactions recorded locally"
            },
            NotificationChannel(CH_MEDIA, "Photos & Videos", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Local photo and video attachment alerts"
            },
            NotificationChannel(CH_VOICE, "Voice Messages", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Local voice note alerts"
                enableVibration(true)
            },
            NotificationChannel(CH_SECURITY, "Security & Integrity", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Local privacy, backup, and integrity alerts"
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

    fun openSystemNotificationSettings(context: Context) {
        runCatching {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = android.net.Uri.parse("package:${context.packageName}")
                }
            }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun showLocalNotification(
        context: Context,
        conversationId: String,
        senderName: String,
        previewText: String,
        channelId: String = CH_MESSAGES,
        hidePreviewOnLockScreen: Boolean = true,
        soundEnabled: Boolean = true,
        vibrationEnabled: Boolean = true,
        groupingEnabled: Boolean = true,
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

        val safeBody = if (hidePreviewOnLockScreen) "New local message" else previewText
        val publicPlaceholder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.inbox_unread)
            .setContentTitle("MetaTools Direct")
            .setContentText("New local message")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.inbox_unread)
            .setContentTitle(if (hidePreviewOnLockScreen) "MetaTools Direct" else senderName)
            .setContentText(safeBody)
            .setPublicVersion(publicPlaceholder)
            .setVisibility(
                if (hidePreviewOnLockScreen) NotificationCompat.VISIBILITY_PRIVATE
                else NotificationCompat.VISIBILITY_PUBLIC
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)

        if (groupingEnabled) builder.setGroup(GROUP_KEY)
        if (!soundEnabled && !vibrationEnabled) builder.setSilent(true)
        else {
            var defaults = 0
            if (soundEnabled) defaults = defaults or NotificationCompat.DEFAULT_SOUND
            if (vibrationEnabled) defaults = defaults or NotificationCompat.DEFAULT_VIBRATE
            builder.setDefaults(defaults)
        }

        runCatching {
            val nm = NotificationManagerCompat.from(context)
            nm.notify(conversationId.hashCode(), builder.build())
            if (groupingEnabled) {
                val summary = NotificationCompat.Builder(context, channelId)
                    .setSmallIcon(R.drawable.inbox_unread)
                    .setContentTitle("MetaTools Direct")
                    .setContentText("Local unread messages available")
                    .setGroup(GROUP_KEY)
                    .setGroupSummary(true)
                    .setAutoCancel(true)
                    .build()
                nm.notify(SUMMARY_ID, summary)
            }
            lastAlertSummary = "Local alert posted for $senderName"
        }.onFailure {
            lastAlertSummary = "Notification skipped: ${it.message ?: "unknown"}"
        }
    }

    fun getDiagnostics(
        context: Context,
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
            lockScreenPrivacyHidden = lockScreenHidden,
            localOnlyMode = true,
            lastAlertSummary = lastAlertSummary
        )
    }
}
