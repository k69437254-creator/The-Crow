package com.thecrow.app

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
import android.os.PowerManager
import androidx.core.app.NotificationCompat

/**
 * 1.90 always-on foreground service: الغراب والتطبيق يشتغلان
 * بالخلفية 100% حتى لو غادر آرام التطبيق — started on launch,
 * boot and update, restarted on task removal, never stopped for
 * idleness or a task stop («توقف» stops the task only). Fully
 * guarded: if the system refuses a background start, the watchdog
 * and next launch retry; force-stop / aggressive battery
 * restriction remain honest limits.
 */
class CrowWorkService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        CrowBackground.serviceRunning = false
        try { wakeLock?.release() } catch (e: Throwable) { }
        wakeLock = null
        super.onDestroy()
    }

    // Swiping the app away must not end the agent: ask the system
    // to restart the service right away (START_STICKY + alarm).
    override fun onTaskRemoved(rootIntent: Intent?) {
        try {
            val restart = Intent(applicationContext, CrowWorkService::class.java)
            val pi = PendingIntent.getService(
                applicationContext, 2, restart,
                PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE)
            val am = getSystemService(android.app.AlarmManager::class.java)
            am?.set(android.app.AlarmManager.ELAPSED_REALTIME_WAKEUP,
                android.os.SystemClock.elapsedRealtime() + 1000, pi)
        } catch (e: Throwable) {
            logHandledError(this, "work-service-task-removed", e)
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            // 1.40 item 6: keep the live conversation executing in
            // the background while Aram leaves the app; released
            // with the service. Force-stop/no-net remain honest
            // limits — the saved session resumes on reopen/net.
            if (wakeLock == null) {
                val pm = getSystemService(PowerManager::class.java)
                wakeLock = pm?.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK, "crow:work")
                    ?.apply { setReferenceCounted(false); acquire() }
            }
            val working = intent?.getBooleanExtra(EXTRA_WORKING, false) == true
            val notif = buildNotification(this, crow190ServiceText(working),
                ongoing = true)
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIF_ID, notif,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIF_ID, notif)
            }
            CrowBackground.serviceRunning = true
        } catch (e: Throwable) {
            logHandledError(this, "work-service", e)
            stopSelf()
        }
        return START_STICKY
    }

    companion object {
        const val CHANNEL = "crow_work"
        const val NOTIF_ID = 7
        const val EXTRA_WORKING = "crow190_working"

        fun buildNotification(ctx: Context, text: String, ongoing: Boolean): Notification {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(
                NotificationChannel(CHANNEL, "عمل الغراب", NotificationManager.IMPORTANCE_LOW))
            val open = PendingIntent.getActivity(ctx, 1, Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            return NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("الغراب 🐦‍⬛")
                .setContentText(text.take(140))
                .setStyle(NotificationCompat.BigTextStyle().bigText(text.take(500)))
                .setContentIntent(open)
                .setOngoing(ongoing)
                .setAutoCancel(!ongoing)
                .build()
        }

        fun start(ctx: Context, working: Boolean = false) {
            try {
                val intent = Intent(ctx, CrowWorkService::class.java)
                    .putExtra(EXTRA_WORKING, working)
                if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(intent)
                else ctx.startService(intent)
            } catch (e: Throwable) {
                logHandledError(ctx, "work-service-start", e)
            }
        }

        // 1.90: a finished/stopped TASK never stops the always-on
        // service — it only returns the notification to idle.
        fun stop(ctx: Context) {
            if (crow190ShouldKeepAlive(taskStopped = true, busy = false))
                start(ctx, working = false)
        }
    }
}
