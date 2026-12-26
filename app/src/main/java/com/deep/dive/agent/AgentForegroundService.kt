package com.deep.dive.agent

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.deep.dive.DeepDiveApp
import com.deep.dive.MainActivity
import com.deep.dive.overlay.FloatingAgentManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Foreground microphone service that keeps the DEEP-DIVE voice session and floating
 * overlay alive while the user interacts with other Android apps.
 */
class AgentForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var overlayManager: FloatingAgentManager
    private lateinit var notificationManager: NotificationManager

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannel()

        val app = application as DeepDiveApp
        overlayManager = FloatingAgentManager(
            context = this,
            onStopAgent = { app.sessionManager.turnOffAgent() },
            onCancelConfirmation = { app.sessionManager.cancelPendingConfirmation() }
        )

        _isRunning.value = true

        serviceScope.launch {
            app.sessionManager.state.collect { snapshot ->
                val settings = app.preferences.settingsFlow.first()
                updateNotification(snapshot)
                if (snapshot.isSessionActive && settings.floatingOverlayEnabled && overlayManager.canShowOverlay()) {
                    overlayManager.show(snapshot)
                    overlayManager.update(snapshot)
                } else {
                    overlayManager.remove()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as DeepDiveApp
        when (intent?.action) {
            ACTION_STOP -> {
                app.sessionManager.turnOffAgent()
                stopSelfCleanly()
                return START_NOT_STICKY
            }
            ACTION_RESTART_LISTENING -> {
                startInForeground(app.sessionManager.state.value)
                app.sessionManager.restartListening()
            }
            ACTION_START, null -> {
                startInForeground(app.sessionManager.state.value)
                if (!app.sessionManager.state.value.isSessionActive) {
                    app.sessionManager.startAgent()
                }
            }
        }
        return START_STICKY
    }

    private fun startInForeground(snapshot: AgentSessionSnapshot) {
        val notification = buildNotification(snapshot)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopSelfCleanly() {
        overlayManager.remove()
        _isRunning.value = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        overlayManager.remove()
        _isRunning.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "DeepDive Voice Agent",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Active status and controls for the DeepDive voice agent."
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun updateNotification(snapshot: AgentSessionSnapshot) {
        if (!_isRunning.value) return
        notificationManager.notify(NOTIFICATION_ID, buildNotification(snapshot))
    }

    private fun buildNotification(snapshot: AgentSessionSnapshot): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, AgentForegroundService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = when {
            snapshot.currentTask.isNotBlank() && snapshot.agentState.name == "EXECUTING" -> snapshot.currentTask
            snapshot.partialTranscript.isNotBlank() -> snapshot.partialTranscript
            snapshot.lastCommand.isNotBlank() -> snapshot.lastCommand
            else -> "State: ${snapshot.agentState.label}"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("DeepDive · ${snapshot.agentState.label}")
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .addAction(0, "Stop Agent", stopIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "deep_dive_agent_channel"
        private const val NOTIFICATION_ID = 4201

        const val ACTION_START = "com.deep.dive.action.START_AGENT"
        const val ACTION_STOP = "com.deep.dive.action.STOP_AGENT"
        const val ACTION_RESTART_LISTENING = "com.deep.dive.action.RESTART_LISTENING"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, AgentForegroundService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, AgentForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
