package com.thecrow.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

// 1.90: Aram — «الوكيل والتطبيق عموما يعملون بالخلفية 100%
// حتى لو غادرت التطبيق يجب ان يبقى شغال بدون انقطاع».
// Root gaps before: (1) the foreground service ran only during a
// busy turn and was stopped at completion/stop, so leaving the app
// idle left nothing keeping the agent alive; (2) the agent turn
// itself was launched in the Compose composition scope, so
// destroying the activity (swiping the app away) cancelled the
// work even while the service lived. Now: an always-on specialUse
// foreground service (started on launch, boot and app update,
// restarted on task removal, watchdogged by WorkManager), the
// agent turn runs in an application scope that no activity
// lifecycle can cancel, and battery-optimization exemption is
// requested once. Honest limits stay: force-stop and aggressive
// battery restriction can still stop everything, and no work
// happens without internet — the checkpoint resumes on return.
const val CROW190_ALWAYS_BACKGROUND = true

/** Application-lifetime scope: agent turns launched here survive
 *  leaving/destroying the activity; only Aram's explicit stop
 *  (workJob cancel) or process death ends them. */
object CrowBackground {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    @Volatile var serviceRunning = false
}

/** The always-on service never stops itself for idleness or for a
 *  task stop — «توقف» stops the task, not the agent's presence. */
fun crow190ShouldKeepAlive(taskStopped: Boolean, busy: Boolean): Boolean =
    CROW190_ALWAYS_BACKGROUND

/** Notification line for the always-on service. */
fun crow190ServiceText(working: Boolean): String =
    if (working) "الغراب يشتغل على مهمتك بالخلفية…"
    else "الغراب شغال بالخلفية وجاهز"

/** Ask for battery exemption once, only while not already exempt. */
fun crow190ShouldAskBatteryExemption(
    ignoring: Boolean, askedBefore: Boolean): Boolean =
    CROW190_ALWAYS_BACKGROUND && !ignoring && !askedBefore

fun crow190IsIgnoringBattery(ctx: Context): Boolean = try {
    val pm = ctx.getSystemService(PowerManager::class.java)
    pm?.isIgnoringBatteryOptimizations(ctx.packageName) == true
} catch (e: Throwable) { false }

/** Boot / app-update: bring the always-on service back. A refused
 *  background FGS start is caught inside start(); the WorkManager
 *  watchdog and next launch retry it. */
class CrowBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        CrowWorkService.start(context)
        crow190ScheduleWatchdog(context)
    }
}

/** Periodic watchdog: if the system killed the service/process,
 *  try to raise the always-on service again. */
class Crow190WatchdogWorker(
    ctx: Context, params: WorkerParameters
) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        if (!CrowBackground.serviceRunning)
            CrowWorkService.start(applicationContext)
        return Result.success()
    }
}

fun crow190ScheduleWatchdog(ctx: Context) {
    try {
        val req = PeriodicWorkRequestBuilder<Crow190WatchdogWorker>(
            15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
            "crow190-watchdog", ExistingPeriodicWorkPolicy.KEEP, req)
    } catch (e: Throwable) {
        logHandledError(ctx, "crow190-watchdog", e)
    }
}
