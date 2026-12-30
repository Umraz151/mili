package com.mili.app.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.mili.app.Graph
import com.mili.app.MainActivity
import com.mili.app.MiliApp
import com.mili.app.R
import com.mili.app.core.Phase
import com.mili.app.core.SessionState
import com.mili.app.live.LiveSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Keeps the live session alive while another app is in front, and owns the floating bubble.
 */
class MiliService : Service() {

    private lateinit var session: LiveSession
    private lateinit var windowManager: WindowManager
    private var bubble: BubbleView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WindowManager::class.java)
        session = LiveSession(this, Graph.prefs)
        session.onEnded = { reason ->
            if (reason.isNotBlank()) SessionState.notice.value = reason
            SessionState.phase.value = Phase.IDLE
        }
        startForegroundCompat()
        if (Graph.prefs.bubbleEnabled) showBubble()
        scope.launch {
            SessionState.phase.collect { phase -> bubble?.setPhase(phase) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                session.stop("Stopped")
                SessionState.resetSession()
                stopSelf()
            }
            else -> session.start()
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?) = null

    override fun onDestroy() {
        session.stop("Session ended")
        hideBubble()
        scope.cancel()
        super.onDestroy()
    }

    private fun startForegroundCompat() {
        val openIntent = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, MiliService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification: Notification = NotificationCompat.Builder(this, MiliApp.CHANNEL_SESSION)
            .setSmallIcon(R.drawable.ic_stat_mili)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText("Tap to open Mili. Stop from here any time.")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.notification_stop), stopIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else 0
        ServiceCompat.startForeground(this, NOTIF_ID, notification, type)
    }

    private fun showBubble() {
        if (bubble != null) return
        if (!android.provider.Settings.canDrawOverlays(this)) return
        val size = (72 * resources.displayMetrics.density).toInt()
        val params = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = (10 * resources.displayMetrics.density).toInt()
            y = (resources.displayMetrics.heightPixels * 0.55f).toInt()
        }
        val view = BubbleView(this)
        view.setPhase(SessionState.phase.value)
        view.onTap = {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }
        view.onLongPress = {
            session.stop("Stopped")
            SessionState.resetSession()
            stopSelf()
        }
        view.onDrag = { dx, dy ->
            params.x -= dx.toInt()
            params.y += dy.toInt()
            try {
                windowManager.updateViewLayout(view, params)
            } catch (t: Throwable) {
            }
        }
        try {
            windowManager.addView(view, params)
            bubble = view
            bubbleParams = params
        } catch (t: Throwable) {
            bubble = null
        }
    }

    private fun hideBubble() {
        bubble?.let {
            try {
                windowManager.removeView(it)
            } catch (t: Throwable) {
            }
        }
        bubble = null
        bubbleParams = null
    }

    companion object {
        private const val NOTIF_ID = 42
        const val ACTION_START = "com.mili.app.action.START"
        const val ACTION_STOP = "com.mili.app.action.STOP"

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, MiliService::class.java).setAction(ACTION_START)
            )
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, MiliService::class.java).setAction(ACTION_STOP)
            )
        }
    }
}
