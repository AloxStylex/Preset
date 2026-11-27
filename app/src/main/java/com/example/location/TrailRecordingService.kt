package com.example.location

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
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.SendasApplication
import com.example.domain.GeoMath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class TrailRecordingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var recordingJob: Job? = null
    private var activeTrailId: Long = -1L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTrackingAndSelf()
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                val trailId = intent?.getLongExtra(EXTRA_TRAIL_ID, -1L) ?: -1L
                val isReturning = intent?.getBooleanExtra(EXTRA_IS_RETURNING, false) ?: false
                if (trailId > 0L) {
                    activeTrailId = trailId
                }
                val notification = buildNotification(
                    title = if (isReturning) {
                        getString(R.string.notif_returning_title)
                    } else {
                        getString(R.string.notif_recording_title)
                    },
                    text = "Registrando ubicación GPS sin conexión",
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
                startLocationLoop(isReturning)
                return START_STICKY
            }
            else -> return START_NOT_STICKY
        }
    }

    private fun startLocationLoop(isReturning: Boolean) {
        val app = application as SendasApplication
        app.container.locationTracker.startUpdates()
        recordingJob?.cancel()
        recordingJob = serviceScope.launch {
            app.container.locationTracker.currentLocation.collectLatest { snap ->
                if (snap == null || activeTrailId <= 0L) return@collectLatest
                if (!isReturning) {
                    app.container.trailRepository.recordLocationSample(
                        trailId = activeTrailId,
                        latitude = snap.latitude,
                        longitude = snap.longitude,
                        altitude = snap.altitude,
                        accuracyMeters = snap.accuracyMeters,
                        bearing = snap.bearing,
                    )
                }
                val details = app.container.trailRepository.getTrailWithDetails(activeTrailId)
                if (details != null) {
                    val distLabel = GeoMath.formatDistance(details.trail.distanceMeters)
                    val timeLabel = GeoMath.formatDuration(details.trail.durationMillis)
                    val notif = buildNotification(
                        title = if (isReturning) {
                            getString(R.string.notif_returning_title)
                        } else {
                            getString(R.string.notif_recording_title)
                        },
                        text = "$distLabel · $timeLabel · ${details.points.size} puntos",
                    )
                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.notify(NOTIFICATION_ID, notif)
                }
            }
        }
    }

    private fun stopTrackingAndSelf() {
        val app = application as SendasApplication
        app.container.locationTracker.stopUpdates()
        recordingJob?.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        super.onDestroy()
        recordingJob?.cancel()
        serviceScope.cancel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notif_channel_desc)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, text: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingOpen = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentIntent(pendingOpen)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "sendas_trail_tracking"
        private const val NOTIFICATION_ID = 1042
        private const val ACTION_START = "com.example.action.START_TRAIL_SERVICE"
        private const val ACTION_STOP = "com.example.action.STOP_TRAIL_SERVICE"
        private const val EXTRA_TRAIL_ID = "extra_trail_id"
        private const val EXTRA_IS_RETURNING = "extra_is_returning"

        fun start(context: Context, trailId: Long, isReturning: Boolean = false) {
            val intent = Intent(context, TrailRecordingService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TRAIL_ID, trailId)
                putExtra(EXTRA_IS_RETURNING, isReturning)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, TrailRecordingService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
