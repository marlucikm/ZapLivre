package com.example.calls

import android.Manifest
import android.app.KeyguardManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object CallNotificationHelper {
    const val CHANNEL_MESSAGES = "zap_messages"
    const val CHANNEL_CALLS_INCOMING = "zap_calls_incoming"
    const val CHANNEL_CALLS_ONGOING = "zap_calls_ongoing"
    const val NOTIF_ID_ONGOING_CALL = 2001
    const val NOTIF_ID_INCOMING_CALL = 2002

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val msgChannel = NotificationChannel(
            CHANNEL_MESSAGES,
            "Mensagens",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notificações de novas mensagens e menções"
            enableVibration(true)
        }

        val incomingChannel = NotificationChannel(
            CHANNEL_CALLS_INCOMING,
            "Chamadas recebidas",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alertas compactos ou em tela cheia para chamadas"
            enableVibration(true)
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }

        val ongoingChannel = NotificationChannel(
            CHANNEL_CALLS_ONGOING,
            "Chamada em andamento",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Mantém o áudio da chamada ativo fora do aplicativo"
        }

        nm.createNotificationChannels(listOf(msgChannel, incomingChannel, ongoingChannel))
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showMessageNotification(
        context: Context,
        chatId: String,
        senderName: String,
        messagePreview: String
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_chat_id", chatId)
        }
        val pi = PendingIntent.getActivity(
            context,
            chatId.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(senderName)
            .setContentText(messagePreview)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        nm.notify(chatId.hashCode(), notif)
    }

    fun showIncomingCallNotification(context: Context, state: ActiveCallState) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        val isLocked = km.isKeyguardLocked

        val acceptIntent = Intent(context, CallForegroundService::class.java).apply {
            action = CallForegroundService.ACTION_ACCEPT
        }
        val acceptPi = PendingIntent.getService(
            context, 101, acceptIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val declineIntent = Intent(context, CallForegroundService::class.java).apply {
            action = CallForegroundService.ACTION_DECLINE
        }
        val declinePi = PendingIntent.getService(
            context, 102, declineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val fullScreenIntent = Intent(context, IncomingCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val fullScreenPi = PendingIntent.getActivity(
            context, 103, fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val callerPerson = Person.Builder()
            .setName(state.peerName.ifBlank { state.peerNumber })
            .build()

        val builder = NotificationCompat.Builder(context, CHANNEL_CALLS_INCOMING)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setOngoing(true)
            .setAutoCancel(false)
            .setStyle(
                NotificationCompat.CallStyle.forIncomingCall(callerPerson, declinePi, acceptPi)
                    .setIsVideo(state.isVideo)
            )
            .setContentIntent(fullScreenPi)

        // Only launch full-screen lockscreen call UI when device is locked;
        // when unlocked/playing, keep it as a compact heads-up banner!
        if (isLocked) {
            builder.setFullScreenIntent(fullScreenPi, true)
        }

        nm.notify(NOTIF_ID_INCOMING_CALL, builder.build())
    }

    fun cancelIncomingNotification(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NOTIF_ID_INCOMING_CALL)
    }

    fun buildOngoingCallNotification(context: Context, state: ActiveCallState): android.app.Notification {
        ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_call_screen", true)
        }
        val openPi = PendingIntent.getActivity(
            context, 201, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val hangUpIntent = Intent(context, CallForegroundService::class.java).apply {
            action = CallForegroundService.ACTION_HANG_UP
        }
        val hangUpPi = PendingIntent.getService(
            context, 202, hangUpIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val peerPerson = Person.Builder()
            .setName(state.peerName.ifBlank { state.peerNumber })
            .build()

        val label = when {
            state.isScreenSharing -> "Compartilhando tela • ${state.peerName}"
            state.isVideo -> "Chamada de vídeo • ${state.peerName}"
            else -> "Chamada de voz • ${state.peerName}"
        }

        return NotificationCompat.Builder(context, CHANNEL_CALLS_ONGOING)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(label)
            .setContentText(if (state.isMuted) "Microfone silenciado" else "Áudio ativo em segundo plano")
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setStyle(
                NotificationCompat.CallStyle.forOngoingCall(peerPerson, hangUpPi)
                    .setIsVideo(state.isVideo)
            )
            .setContentIntent(openPi)
            .build()
    }
}
