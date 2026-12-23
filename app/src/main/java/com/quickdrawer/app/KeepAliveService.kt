package com.quickdrawer.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.quickdrawer.app.data.AppRepository
import com.quickdrawer.app.data.CategoryStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Keeps the process alive (foreground service, quiet notification) so the drawer opens instantly:
 * the app list and icons stay loaded and are refreshed whenever apps are installed, updated or removed.
 */
class KeepAliveService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val packagesChanged = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            scope.launch { AppRepository.getApps(applicationContext, forceRefresh = true) }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val notification = buildNotification()
        // Android can refuse this when restarting us in the background; that must not take the app down
        val started = runCatching {
            if (Build.VERSION.SDK_INT >= 34) startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            else startForeground(NOTIF_ID, notification)
        }.isSuccess
        if (!started) { stopSelf(); return }
        registerReceiver(packagesChanged, IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        })
        scope.launch { AppRepository.getApps(applicationContext) } // warm the cache
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        runCatching { unregisterReceiver(packagesChanged) }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Keep The Apps ready", NotificationManager.IMPORTANCE_MIN).apply {
                description = "Keeps the drawer loaded so it opens instantly. You can hide this notification here."
                setShowBadge(false)
            }
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle("The Apps is ready")
            .setContentText("Tap to open the drawer")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL = "keep_alive"
        private const val NOTIF_ID = 1

        fun sync(context: Context) {
            val enabled = CategoryStore(context.applicationContext).load().keepAlive
            val intent = Intent(context, KeepAliveService::class.java)
            if (enabled) runCatching { context.startForegroundService(intent) }
            else context.stopService(intent)
        }
    }
}

/** Restarts the keep-alive service after a reboot or an app update. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        KeepAliveService.sync(context)
    }
}
