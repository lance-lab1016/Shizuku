package com.personal.bgrunner

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock

class KeepAliveService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }
    private var lastReminder = 0L

    private val check = object : Runnable {
        override fun run() {
            val now = SystemClock.elapsedRealtime()
            if (now - maxOf(Session.lastTouch, lastReminder) >= REMIND_AFTER_MS) {
                lastReminder = now
                notifications.notify(
                    2, build("reminder", "Roblox may disconnect soon", "Tap to open it and interact.")
                )
            }
            handler.postDelayed(this, 30_000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        notifications.createNotificationChannel(
            NotificationChannel("running", "Running", NotificationManager.IMPORTANCE_LOW)
        )
        notifications.createNotificationChannel(
            NotificationChannel("reminder", "Idle reminder", NotificationManager.IMPORTANCE_HIGH)
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(1, build("running", "Roblox is running", "Tap to view or control it."))
        handler.removeCallbacks(check)
        handler.post(check)
        return START_NOT_STICKY
    }

    private fun build(channel: String, title: String, text: String): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, ViewerActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, channel)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(channel == "reminder")
            .build()
    }

    override fun onDestroy() {
        handler.removeCallbacks(check)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private companion object {
        const val REMIND_AFTER_MS = 15 * 60 * 1000L
    }
}
