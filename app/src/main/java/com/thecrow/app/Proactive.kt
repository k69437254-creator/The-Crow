package com.thecrow.app

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Crow's awareness: if a task stays pending he investigates and tells آرام
 *  himself; at respectful hours he suggests ideas from آرام's recent
 *  requests. Max 8 notifications a day (آرام 1.96), quiet 23:00–08:00, off in Settings. */
class ProactiveWorker(ctx: Context, params: WorkerParameters) :
    CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val store = CrowStore(applicationContext)
        if (crow141StopLatched(store)) {
            store.clearCheckpoint(); store.pendingTask = ""
            return Result.success()
        }
        if (!store.proactive) return Result.success()
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (hour >= 23 || hour < 8) return Result.success()
        val today = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        if (store.proactiveDay != today) { store.proactiveDay = today; store.proactiveCount = 0 }
        if (store.proactiveCount >= CROW196_PROACTIVE_DAILY) return Result.success()

        // 1.40 item 1: self-review of tasks/projects/builds with
        // prepared fix, deduped; falls back to the 1.27 watch.
        (crow140ProactiveReview(store) ?:
            crow127ProactiveCheck(store))?.let { alert ->
            CrowNotify.done(applicationContext, alert)
            store.proactiveCount += 1
            try {
                val chat = store.loadChat().toMutableList()
                chat.add(Msg("crow", alert)); store.saveChat(chat)
            } catch (e: Throwable) { }
            return Result.success()
        }
        val pending = store.pendingTask
        val pendingAge = System.currentTimeMillis() - store.pendingSince
        val message = when {
            pending.isNotBlank() && pendingAge > 30 * 60 * 1000 -> {
                // Investigate himself: is it a build? a linked account?
                val hint = when {
                    pending.contains("بناء") || pending.contains("build", true) ||
                        pending.contains("apk", true) ->
                        "استكشفت بنفسي: غالباً البناء على GitHub لم يكتمل أو فشل؛ افتح المحادثة وأكمل مراقبته وإصلاحه فوراً."
                    pending.contains("github", true) || pending.contains("حساب") ->
                        "استكشفت بنفسي: قد يكون الربط ناقصاً؛ افتح المحادثة وأتحقق من الحساب وأكمل."
                    else -> "استكشفت بنفسي ولم أجد نتيجة مكتملة؛ افتح المحادثة وأكملها الآن بنفسي."
                }
                if (store.checkpointTask.isBlank()) store.pendingTask = ""
                "يا سيدي، مهمة ظلت معلقة: «${pending.take(120)}». $hint " +
                    if (store.checkpointTask.isNotBlank())
                        "وهي محفوظة بكمبيوتري، أستأنفها تلقائياً عند عودة النت أو فتح التطبيق."
                    else ""
            }
            else -> suggestionFor(store.recentRequests)
        } ?: return Result.success()
        CrowNotify.done(applicationContext, message)
        store.proactiveCount += 1
        // The suggestion also lands in chat history for when he opens the app.
        try {
            val chat = store.loadChat().toMutableList()
            chat.add(Msg("crow", message)); store.saveChat(chat)
        } catch (e: Throwable) { /* notification already sent */ }
        return Result.success()
    }
}

fun suggestionFor(recent: String): String? {
    val t = recent.lowercase()
    return when {
        t.isBlank() -> null
        listOf("تطبيق", "apk", "بناء").any { t.contains(it) } ->
            "فكرة من عندي يا سيدي 🐦‍⬛: بما أنك تبني تطبيقات، أقدر أضيف لتطبيقك الأخير شاشة إعدادات فخمة وإشعارات وأبنيه لك APK جديداً. تحب أنفذها؟"
        listOf("صورة", "فيديو", "3d").any { t.contains(it) } ->
            "فكرة من عندي يا سيدي 🐦‍⬛: أقدر أصنع لك سلسلة صور وفيديو قصير بنفس الأسلوب الذي طلبته أخيراً. تحب أبدأ؟"
        listOf("كود", "python", "برمجة", "أداة").any { t.contains(it) } ->
            "فكرة من عندي يا سيدي 🐦‍⬛: أقدر أطوّر أداتك الأخيرة وأضيف لها واجهة وملفاً جاهزاً للتشغيل. تحب أنفذها؟"
        listOf("github", "مستودع").any { t.contains(it) } ->
            "فكرة من عندي يا سيدي 🐦‍⬛: أقدر أراجع مستودعاتك وأقترح تحسيناً حقيقياً على أحدث مشروع وأنفذه بموافقتك. تحب؟"
        else -> "يا سيدي 🐦‍⬛ فكرت بطلباتك الأخيرة: أقدر أكملها لك خطوة أبعد أو أصنع شيئاً جديداً على ذوقك. افتح المحادثة وقل لي «نفّذ فكرتك»."
    }
}

fun scheduleProactive(ctx: Context) {
    try {
        // 1.96: 8/day needs a 2-hour cadence inside the
        // 15 waking hours; UPDATE so old installs pick it up.
        val req = PeriodicWorkRequestBuilder<ProactiveWorker>(2, TimeUnit.HOURS)
            .setInitialDelay(1, TimeUnit.HOURS).build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
            "crow_proactive", ExistingPeriodicWorkPolicy.UPDATE, req)
    } catch (e: Throwable) { /* battery policy may refuse; honest limit */ }
}
