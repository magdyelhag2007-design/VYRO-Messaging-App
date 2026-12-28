package com.example.core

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
import com.example.domain.model.NotificationType
import com.example.domain.model.VyroNotification

/**
 * Local Android system notifications (NotificationCompat) triggered from live Firestore snapshots.
 * NOTE: True terminated-app push delivery requires FCM (firebase-messaging) plus a trusted server
 * (Cloud Functions on Blaze plan or an external server holding the service account key).
 */
object VyroNotificationHelper {
    const val CHANNEL_MESSAGES = "vyro_messages"
    const val CHANNEL_FRIENDS = "vyro_friends"
    const val CHANNEL_CALLS = "vyro_calls"
    const val CHANNEL_CALL_UPDATES = "vyro_call_updates"

    const val EXTRA_OPEN_TYPE = "vyro_open_type"
    const val EXTRA_TARGET_ID = "vyro_target_id"
    const val EXTRA_ACTOR_UID = "vyro_actor_uid"
    const val EXTRA_ACTOR_NAME = "vyro_actor_name"
    const val EXTRA_ACTOR_USERNAME = "vyro_actor_username"
    const val EXTRA_ACTOR_COLOR = "vyro_actor_color"

    private val shownNotificationIds = LinkedHashSet<String>()
    private const val MAX_DEDUP_CACHE = 300

    fun ensureChannels(context: Context, isArabic: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channels = listOf(
            NotificationChannel(
                CHANNEL_MESSAGES,
                if (isArabic) "الرسائل والإشارات" else "Messages & Mentions",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = if (isArabic) "إشعارات الرسائل الجديدة والإشارات في المجموعات" else "New message and group mention alerts"
            },
            NotificationChannel(
                CHANNEL_FRIENDS,
                if (isArabic) "طلبات الصداقة" else "Friend Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = if (isArabic) "طلبات الصداقة والقبول والرفض" else "Friend requests, accepts, and declines"
            },
            NotificationChannel(
                CHANNEL_CALLS,
                if (isArabic) "المكالمات الواردة" else "Incoming Calls",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = if (isArabic) "تنبيهات المكالمات الصوتية والمرئية الواردة" else "Incoming voice and video call alerts"
                enableVibration(true)
            },
            NotificationChannel(
                CHANNEL_CALL_UPDATES,
                if (isArabic) "المكالمات الفائتة وتحديثاتها" else "Missed Calls & Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = if (isArabic) "المكالمات الفائتة وإنهاء المكالمات" else "Missed call and call status updates"
            }
        )
        channels.forEach { manager.createNotificationChannel(it) }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun showSystemNotification(
        context: Context,
        notif: VyroNotification,
        isArabic: Boolean
    ) {
        if (notif.id.isBlank() || notif.read) return
        if (!hasNotificationPermission(context)) return
        synchronized(shownNotificationIds) {
            if (!shownNotificationIds.add(notif.id)) return
            if (shownNotificationIds.size > MAX_DEDUP_CACHE) {
                val it = shownNotificationIds.iterator()
                if (it.hasNext()) {
                    it.next()
                    it.remove()
                }
            }
        }
        ensureChannels(context, isArabic)

        val type = notif.typeEnum()
        val (channelId, priority, title, body) = when (type) {
            NotificationType.NEW_MESSAGE -> Quad(
                CHANNEL_MESSAGES,
                NotificationCompat.PRIORITY_HIGH,
                notif.actorDisplayName,
                notif.preview?.takeIf { it.isNotBlank() } ?: if (isArabic) "رسالة جديدة" else "New message"
            )
            NotificationType.GROUP_MENTION -> Quad(
                CHANNEL_MESSAGES,
                NotificationCompat.PRIORITY_HIGH,
                if (isArabic) "إشارة من ${notif.actorDisplayName}" else "${notif.actorDisplayName} mentioned you",
                notif.preview?.takeIf { it.isNotBlank() } ?: "@mention"
            )
            NotificationType.FRIEND_REQUEST -> Quad(
                CHANNEL_FRIENDS,
                NotificationCompat.PRIORITY_DEFAULT,
                if (isArabic) "طلب صداقة جديد" else "New friend request",
                if (isArabic) "${notif.actorDisplayName} أرسل لك طلب صداقة" else "${notif.actorDisplayName} sent you a friend request"
            )
            NotificationType.FRIEND_ACCEPTED -> Quad(
                CHANNEL_FRIENDS,
                NotificationCompat.PRIORITY_DEFAULT,
                if (isArabic) "تم قبول الصداقة" else "Friend request accepted",
                if (isArabic) "قبل ${notif.actorDisplayName} طلب صداقتك" else "${notif.actorDisplayName} accepted your request"
            )
            NotificationType.FRIEND_REJECTED -> Quad(
                CHANNEL_FRIENDS,
                NotificationCompat.PRIORITY_LOW,
                if (isArabic) "تحديث طلب صداقة" else "Friend request update",
                if (isArabic) "تم رفض طلب الصداقة من ${notif.actorDisplayName}" else "${notif.actorDisplayName} declined your request"
            )
            NotificationType.INCOMING_CALL -> Quad(
                CHANNEL_CALLS,
                NotificationCompat.PRIORITY_MAX,
                if (notif.preview == "VIDEO") {
                    if (isArabic) "مكالمة فيديو واردة" else "Incoming video call"
                } else {
                    if (isArabic) "مكالمة صوتية واردة" else "Incoming voice call"
                },
                notif.actorDisplayName
            )
            NotificationType.MISSED_CALL -> Quad(
                CHANNEL_CALL_UPDATES,
                NotificationCompat.PRIORITY_HIGH,
                if (isArabic) "مكالمة فائتة" else "Missed call",
                if (isArabic) "مكالمة فائتة من ${notif.actorDisplayName}" else "Missed call from ${notif.actorDisplayName}"
            )
            NotificationType.CALL_ENDED -> Quad(
                CHANNEL_CALL_UPDATES,
                NotificationCompat.PRIORITY_DEFAULT,
                if (isArabic) "تحديث مكالمة" else "Call update",
                if (notif.preview == "REJECTED") {
                    if (isArabic) "رفض ${notif.actorDisplayName} المكالمة" else "${notif.actorDisplayName} declined the call"
                } else {
                    if (isArabic) "انتهت المكالمة مع ${notif.actorDisplayName}" else "Call ended with ${notif.actorDisplayName}"
                }
            )
            NotificationType.ADMIN_NOTICE -> Quad(
                CHANNEL_FRIENDS,
                NotificationCompat.PRIORITY_HIGH,
                if (isArabic) "إشعار إداري من VYRO" else "VYRO Admin Notice",
                notif.preview?.takeIf { it.isNotBlank() } ?: if (isArabic) "رسالة من إدارة VYRO" else "Notice from VYRO administration"
            )
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TYPE, type.name)
            putExtra(EXTRA_TARGET_ID, notif.conversationId ?: notif.requestId)
            putExtra(EXTRA_ACTOR_UID, notif.actorUid)
            putExtra(EXTRA_ACTOR_NAME, notif.actorDisplayName)
            putExtra(EXTRA_ACTOR_USERNAME, notif.actorUsername)
            putExtra(EXTRA_ACTOR_COLOR, notif.actorAvatarColor)
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getActivity(context, notif.id.hashCode(), intent, piFlags)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setOnlyAlertOnce(true)
        if (type == NotificationType.INCOMING_CALL) {
            builder.setCategory(NotificationCompat.CATEGORY_CALL)
        } else if (type == NotificationType.NEW_MESSAGE || type == NotificationType.GROUP_MENTION) {
            builder.setCategory(NotificationCompat.CATEGORY_MESSAGE)
        }

        try {
            NotificationManagerCompat.from(context).notify(notif.id.hashCode(), builder.build())
        } catch (_: SecurityException) {
            // Permission revoked at runtime.
        }
    }

    fun markExistingAsSeen(ids: Collection<String>) {
        synchronized(shownNotificationIds) {
            ids.forEach { id ->
                if (id.isNotBlank()) shownNotificationIds.add(id)
            }
        }
    }

    private data class Quad(
        val channelId: String,
        val priority: Int,
        val title: String,
        val body: String
    )
}
