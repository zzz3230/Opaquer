package com.opaquer_app.opaquer.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.opaquer_app.opaquer.MainActivity
import com.opaquer_app.opaquer.R


class ArchiveService : Service() {

    private lateinit var notification: Notification

    override fun onBind(intent: Intent?): IBinder? {
        Log.d("Lifecycle", "service onBind")
        return null
    }

    override fun onCreate() {
        super.onCreate()
        Log.d("Lifecycle", "service onCreate")

        val notificationManager =
            getSystemService(NotificationManager::class.java)

        val channel = NotificationChannel(
            "archive_service",
            "Обработка архивов",
            NotificationManager.IMPORTANCE_LOW
        )

        val largeIcon = BitmapFactory.decodeResource(
            resources,
            R.drawable.cat
        )

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE
        )

        notificationManager.createNotificationChannel(channel)

        notification = NotificationCompat.Builder(
            this,
            "archive_service"
        )
            .setContentTitle("Unsaved changes")
            .setContentText("Your archive has unsaved changes")
            .setSmallIcon(R.drawable.cat)
            .setLargeIcon(largeIcon)
            .setOngoing(true)
            .setForegroundServiceBehavior(
                NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE
            )
            .setContentIntent(pendingIntent)
            .build()

    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d("Lifecycle", "service onStartCommand")
        startForeground(1, notification)
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        Log.d("Lifecycle", "service onTaskRemoved")
    }

    override fun onDestroy() {
        Log.d("Lifecycle", "service onDestroy")
    }
}