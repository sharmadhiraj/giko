package com.sharmadhiraj.giko

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

object Notifications {
    const val PROGRESS = "progress"
    const val QUESTIONS = "questions"
    const val PAIRING_ID = 1
    const val TASK_ID = 2
    const val QUESTION_ID = 3
    const val READY_ID = 4
    const val RESULT_ID = 5

    fun createChannels(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannels(
            listOf(
                NotificationChannel(PROGRESS, "Working", NotificationManager.IMPORTANCE_LOW),
                NotificationChannel(QUESTIONS, "Questions for you", NotificationManager.IMPORTANCE_HIGH),
            ),
        )
    }

    fun build(context: Context, channel: String, title: String, text: String): Notification.Builder {
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(context, channel).setSmallIcon(R.drawable.ic_agent).setContentTitle(title).setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text)).setContentIntent(open).setOngoing(true)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
    }
}
