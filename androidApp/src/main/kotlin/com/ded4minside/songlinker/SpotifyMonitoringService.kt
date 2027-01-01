package com.ded4minside.songlinker

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.content.pm.PackageManager
import android.os.IBinder
import android.content.pm.ServiceInfo
import com.ded4minside.songlinker.data.EncodedSongLinkRepository
import com.ded4minside.songlinker.data.SongLinkTextStorage
import com.ded4minside.songlinker.spotify.SpotifyAutomationEngine
import com.ded4minside.songlinker.spotify.auth.AndroidSpotifyClientSettingsStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

class SpotifyMonitoringService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitoringJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopMonitoring()
                getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_RUNNING, false).apply()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                if (Build.VERSION.SDK_INT >= 34) {
                    startForeground(NOTIFICATION_ID, notification("Monitoring Spotify playback"), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
                } else {
                    startForeground(NOTIFICATION_ID, notification("Monitoring Spotify playback"))
                }
                getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                    .putBoolean(KEY_RUNNING, true)
                    .putLong(KEY_HEARTBEAT, System.currentTimeMillis())
                    .apply()
                if (monitoringJob?.isActive != true) startMonitoring()
            }
        }
        return START_NOT_STICKY
    }

    private fun startMonitoring() {
        val repository = EncodedSongLinkRepository(AndroidServiceSongLinkStorage(this))
        val settings = AndroidSpotifyClientSettingsStorage(this)
        val engine = SpotifyAutomationEngine(repository, settings, { System.currentTimeMillis() })
        monitoringJob = serviceScope.launch {
            while (isActive) {
                val message = try {
                    engine.pollOnce().statusMessage
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    "Connection issue · will retry automatically"
                }
                updateNotification(message)
                val intervalSeconds = (runCatching { settings.readPollingIntervalSeconds() }.getOrNull() ?: 5).coerceIn(5, 30)
                delay(intervalSeconds * 1_000L)
            }
        }
    }

    private fun stopMonitoring() {
        monitoringJob?.cancel()
        monitoringJob = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Song Linker monitoring",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows when Song Linker is checking Spotify playback."
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun notification(message: String): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopService = PendingIntent.getService(
            this,
            2,
            Intent(this, SpotifyMonitoringService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setSmallIcon(R.drawable.ic_song_linker_notification)
            .setContentTitle("Song Linker is monitoring")
            .setContentText(message.take(120))
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(android.R.drawable.ic_media_pause, "Stop", stopService).build())
            .build()
    }

    private fun updateNotification(message: String) {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_STATUS, message)
            .putLong(KEY_HEARTBEAT, System.currentTimeMillis())
            .apply()
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(message))
    }

    override fun onDestroy() {
        stopMonitoring()
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_RUNNING, false).apply()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private class AndroidServiceSongLinkStorage(context: Context) : SongLinkTextStorage {
        private val file = File(context.applicationContext.filesDir, "song-links-v1.dat")
        override suspend fun read(): String? = if (file.isFile) file.readText(Charsets.UTF_8) else null
        override suspend fun write(value: String) {
            val temp = File(file.parentFile, "${file.name}.tmp")
            temp.writeText(value, Charsets.UTF_8)
            try {
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } finally {
                if (temp.exists()) temp.delete()
            }
        }
    }

    companion object {
        const val ACTION_STOP = "com.ded4minside.songlinker.action.STOP_MONITORING"
        internal const val PREFS_NAME = "song_linker_monitoring_state"
        internal const val KEY_RUNNING = "running"
        internal const val KEY_HEARTBEAT = "heartbeat"
        internal const val KEY_STATUS = "status"
        internal const val KEY_START_AT_BOOT = "start_at_boot"
        private const val CHANNEL_ID = "song_linker_monitoring"
        private const val NOTIFICATION_ID = 4102
        private const val POLL_INTERVAL_MILLIS = 5_000L
    }
}

class AndroidMonitoringController(private val context: Context) : MonitoringController {
    override val supportsBootStart: Boolean get() = true

    override val startAtBootEnabled: Boolean
        get() = context.getSharedPreferences(SpotifyMonitoringService.PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(SpotifyMonitoringService.KEY_START_AT_BOOT, false)

    override fun setStartAtBootEnabled(enabled: Boolean) {
        context.getSharedPreferences(SpotifyMonitoringService.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(SpotifyMonitoringService.KEY_START_AT_BOOT, enabled).apply()
    }

    override val statusMessage: String?
        get() = context.getSharedPreferences(SpotifyMonitoringService.PREFS_NAME, Context.MODE_PRIVATE)
            .getString(SpotifyMonitoringService.KEY_STATUS, null)
    override val isRunning: Boolean
        get() {
            val preferences = context.getSharedPreferences(SpotifyMonitoringService.PREFS_NAME, Context.MODE_PRIVATE)
            val heartbeat = preferences.getLong(SpotifyMonitoringService.KEY_HEARTBEAT, 0L)
            return preferences.getBoolean(SpotifyMonitoringService.KEY_RUNNING, false) &&
                heartbeat > 0L && System.currentTimeMillis() - heartbeat < 90_000L
        }

    override fun start() {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            (context as? Activity)?.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 4103)
        }
        val intent = Intent(context, SpotifyMonitoringService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent)
        else context.startService(intent)
        context.getSharedPreferences(SpotifyMonitoringService.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(SpotifyMonitoringService.KEY_RUNNING, true)
            .remove(SpotifyMonitoringService.KEY_STATUS).apply()
    }

    override fun stop() {
        context.getSharedPreferences(SpotifyMonitoringService.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(SpotifyMonitoringService.KEY_RUNNING, false).apply()
        context.startService(
            Intent(context, SpotifyMonitoringService::class.java).setAction(SpotifyMonitoringService.ACTION_STOP)
        )
    }
}
