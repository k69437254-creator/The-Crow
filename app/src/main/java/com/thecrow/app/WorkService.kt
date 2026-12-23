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
 * Foreground work service: الغراب keeps working in the background even when
 * آرام leaves the chat or the app, with an ongoing notification, and a
 * completion notification when done. Fully guarded: if the system refuses
 * the foreground start (battery policy), work continues in-process and the
 * limit is honest — a force-stop still ends everything.
 */
class CrowWorkService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        try { wakeLock?.release() } catch (e: Throwable) { }
        wakeLock = null
        super.onDestroy()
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
            val notif = buildNotification(this, "الغراب يشتغل على مهمتك…", ongoing = true)
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(NOTIF_ID, notif)
            }
        } catch (e: Throwable) {
            logHandledError(this, "work-service", e)
            stopSelf()
        }
        return START_STICKY
    }

    companion object {
        const val CHANNEL = "crow_work"
        const val NOTIF_ID = 7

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

        fun start(ctx: Context) {
            try {
                val intent = Intent(ctx, CrowWorkService::class.java)
                if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(intent)
                else ctx.startService(intent)
            } catch (e: Throwable) {
                logHandledError(ctx, "work-service-start", e)
            }
        }

        fun stop(ctx: Context) {
            try { ctx.stopService(Intent(ctx, CrowWorkService::class.java)) }
            catch (e: Throwable) { /* already stopped */ }
        }
    }
}
