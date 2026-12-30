package com.mili.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class MiliApp : Application() {

    override fun onCreate() {
        super.onCreate()
        Graph.prefs = MiliPrefs(this)
        createChannel()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_SESSION,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            mgr.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_SESSION = "mili_session"
    }
}

object Graph {
    lateinit var prefs: MiliPrefs
}
