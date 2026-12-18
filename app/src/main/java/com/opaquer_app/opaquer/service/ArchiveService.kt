package com.opaquer_app.opaquer.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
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

        notificationManager.createNotificationChannel(channel)

        notification = NotificationCompat.Builder(
            this,
            "archive_service"
        )
            .setContentTitle("Шифрование архива")
            .setContentText("Выполняется обработка файлов")
            .setSmallIcon(R.drawable.cat)
            .setProgress(100, 65, false)
            .setOngoing(true)
            .setForegroundServiceBehavior(
                NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE
            )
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