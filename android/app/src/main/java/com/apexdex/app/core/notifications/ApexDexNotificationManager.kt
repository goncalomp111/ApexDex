package com.apexdex.app.core.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.apexdex.app.MainActivity
import com.apexdex.app.data.model.AppNotification

class ApexDexNotificationManager(private val context: Context) {

    private val appContext = context.applicationContext

    fun ensureChannelRegistered() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = appContext.getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Atualizações Sociais & ApexDex",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notificações de gostos, comentários, avaliações, seguidores e partilhas."
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun notifySocialEvent(notification: AppNotification) {
        ensureChannelRegistered()
        if (!hasNotificationPermission()) {
            // Degrada silenciosamente se POST_NOTIFICATIONS foi negada
            return
        }

        val deepLinkUri = buildDeepLinkUri(notification)
        val intent = Intent(Intent.ACTION_VIEW, deepLinkUri, appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            notification.id,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(notification.title)
            .setContentText(notification.message)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        runCatching {
            NotificationManagerCompat.from(appContext).notify(
                NOTIFICATION_ID_BASE + notification.id,
                builder.build()
            )
        }
    }

    private fun buildDeepLinkUri(notification: AppNotification): Uri {
        val refId = notification.referenceId
        return when (notification.type.uppercase()) {
            "MESSAGE" -> if (refId != null) {
                Uri.parse("apexdex://messages/$refId")
            } else {
                Uri.parse("apexdex://messages")
            }
            "SHARE" -> if (refId != null) {
                Uri.parse("apexdex://content/$refId")
            } else {
                Uri.parse("apexdex://messages")
            }
            "FOLLOW" -> if (refId != null) {
                Uri.parse("apexdex://profile/$refId")
            } else {
                Uri.parse("apexdex://notifications")
            }
            "LIKE", "COMMENT", "RATE", "NEW_CONTENT" -> if (refId != null) {
                Uri.parse("apexdex://content/$refId")
            } else {
                Uri.parse("apexdex://notifications")
            }
            else -> Uri.parse("apexdex://notifications")
        }
    }

    companion object {
        const val CHANNEL_ID = "apexdex_social_updates"
        private const val NOTIFICATION_ID_BASE = 2000
    }
}
