package com.thecrow.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Crash protection for الغراب.
 *
 * Root-cause removal first: the app no longer starts a foreground service on
 * every send (a known Android 12+ crash class when the service cannot enter
 * the foreground in time), completion uses a plain notification, and every
 * risky path (startup load, send, attachments, terminal, settings save,
 * WebView, bitmap decode, notifications) is guarded locally.
 *
 * Last line of defence: an uncaught-exception handler writes a local crash
 * log and restarts the chat once, where the log is shown to آرام instead of
 * the system "app stopped" dialog. A second crash within 30 seconds falls
 * through to the system handler so it can never loop forever.
 */
class CrowApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // 1.90: always-on background — raise the service and its
        // watchdog with the process itself, not only with a task.
        CrowWorkService.start(this)
        crow190ScheduleWatchdog(this)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try { writeCrashLog(this, thread.name, error) } catch (e: Throwable) { /* never mask */ }
            val prefs = getSharedPreferences("crow_crash", MODE_PRIVATE)
            val lastRestart = prefs.getLong("last_restart", 0L)
            val now = System.currentTimeMillis()
            if (now - lastRestart > 30_000L) {
                prefs.edit().putLong("last_restart", now).apply()
                try {
                    val intent = Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        .putExtra("crash_recovered", true)
                    startActivity(intent)
                    android.os.Process.killProcess(android.os.Process.myPid())
                    return@setDefaultUncaughtExceptionHandler
                } catch (e: Throwable) { /* fall through to system */ }
            }
            previous?.uncaughtException(thread, error)
        }
    }
}

fun formatCrash(threadName: String, error: Throwable, timeMs: Long): String {
    val whenText = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(timeMs))
    val trace = error.stackTrace.take(18).joinToString("\n") { "  at $it" }
    return "[$whenText] خيط: $threadName\n${error.javaClass.name}: ${error.message ?: ""}\n$trace"
}

fun crashLogFile(ctx: Context): File =
    File(ctx.filesDir, "crow-computer/logs/crash.txt").apply { parentFile?.mkdirs() }

fun writeCrashLog(ctx: Context, threadName: String, error: Throwable) {
    val f = crashLogFile(ctx)
    val entry = formatCrash(threadName, error, System.currentTimeMillis()) + "\n\n"
    val old = if (f.exists()) f.readText().takeLast(12000) else ""
    f.writeText(old + entry)
}

/** Record a handled error so آرام can see it in Settings instead of a crash. */
fun logHandledError(ctx: Context, where: String, error: Throwable) {
    try { writeCrashLog(ctx, "handled:$where", error) } catch (e: Throwable) { /* ignore */ }
}

fun readCrashLog(ctx: Context): String = try {
    val f = crashLogFile(ctx)
    if (!f.exists()) "" else {
        val text = f.readText()
        // سجل MonotonicFrameClock من نسخة قديمة أُصلح جذرياً: لا يظهر
        // لآرام بعد التحديث ولا يبقى ملفاً يطارده.
        if (text.contains("MonotonicFrameClock")) { f.delete(); "" }
        else text.takeLast(6000)
    }
} catch (e: Throwable) { "" }

fun clearCrashLog(ctx: Context) {
    try { crashLogFile(ctx).delete() } catch (e: Throwable) { /* ignore */ }
}

/** Completion notification only — no foreground service, fully guarded. */
object CrowNotify {
    private const val CHANNEL = "crow_work"
    fun done(ctx: Context, text: String) {
        try {
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "عمل الغراب", NotificationManager.IMPORTANCE_LOW))
            val open = PendingIntent.getActivity(ctx, 1, Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val notif = NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("الغراب أنهى المهمة 🐦‍⬛")
                .setContentText(text.take(120))
                .setStyle(NotificationCompat.BigTextStyle().bigText(text.take(500)))
                .setContentIntent(open).setAutoCancel(true).build()
            nm.notify(8, notif)
        } catch (e: Throwable) {
            logHandledError(ctx, "notification", e)
        }
    }
}
