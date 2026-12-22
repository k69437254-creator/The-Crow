package com.thecrow.app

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

/** Keeps Crow working in the background while a task runs, and notifies on completion. */
class CrowService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // A foreground-service failure must never take the whole app down with it.
        try { return startWork(intent) } catch (e: Throwable) { stopSelf(); return START_NOT_STICKY }
    }
    private fun startWork(intent: Intent?): Int {
        val text = intent?.getStringExtra("text") ?: "الغراب يعمل…"
        ensureChannel(this)
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notif = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Crow 🐦‍⬛").setContentText(text)
            .setContentIntent(open).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 29)
            startForeground(7, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else startForeground(7, notif)
        return START_NOT_STICKY
    }
    companion object {
        const val CHANNEL = "crow_work"
        fun ensureChannel(ctx: Context) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "عمل الغراب", NotificationManager.IMPORTANCE_LOW))
        }
        fun start(ctx: Context, text: String) {
            try { ctx.startForegroundService(Intent(ctx, CrowService::class.java).putExtra("text", text)) } catch (e: Throwable) {}
        }
        fun stop(ctx: Context) { try { ctx.stopService(Intent(ctx, CrowService::class.java)) } catch (e: Throwable) {} }
        fun done(ctx: Context, text: String) {
            ensureChannel(ctx)
            val open = PendingIntent.getActivity(ctx, 1, Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val notif = NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Crow أنهى المهمة 🐦‍⬛").setContentText(text.take(120))
                .setStyle(NotificationCompat.BigTextStyle().bigText(text.take(500)))
                .setContentIntent(open).setAutoCancel(true).build()
            try { ctx.getSystemService(NotificationManager::class.java).notify(8, notif) } catch (e: Throwable) {}
        }
    }
}
