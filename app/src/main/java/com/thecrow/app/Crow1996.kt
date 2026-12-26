package com.thecrow.app

import org.json.JSONObject
import java.io.File

// 1.99.6 (آرام live video): «الوكيل يكذب لم يراسل ديب سيك
// رغم ادعاءه بذلك مرارا وتكرارا». Root: the deterministic
// consult lived inside the build-repair loop, but the model's
// side-chat/progress replies while busy had NO claim gate, so
// it invented consult stories (build.rs/proto for an Android
// app, placeholder text, «راسلته على إيميله») with no ledger.
// Fix, general: every real consult is recorded in a durable
// ledger (attempt/time/result, no secrets) and shown honestly;
// any claim of messaging DeepSeek / taking / applying its fix
// / committing it without a matching ledger record is blocked
// and replaced by the real task state; DeepSeek patches are
// validated against the repo's actual files and failure log —
// irrelevant or placeholder patches are rejected, never
// claimed applied.

const val CROW1996_BATCH = true

/** Durable consult ledger file (no secrets ever). */
fun crow1996LedgerFile(store: CrowStore): File =
    File(store.computer, "memory/deepseek-consults.jsonl")

/** Append one real consult event: phase attempted/replied/
 *  rejected/failed/applied, with time and result. Pure-ish IO. */
fun crow1996RecordConsult(store: CrowStore, repo: String,
        failedRepairs: Int, phase: String, detail: String) {
    try {
        val f = crow1996LedgerFile(store)
        f.parentFile?.mkdirs()
        val rec = JSONObject()
            .put("ts", System.currentTimeMillis())
            .put("repo", repo)
            .put("failedRepairs", failedRepairs)
            .put("phase", phase)
            .put("detail", redactSecrets(detail).take(400))
        f.appendText(rec.toString() + "\n", Charsets.UTF_8)
    } catch (e: Throwable) { /* ledger never crashes repair */ }
}

/** Recent ledger text (evidence), bounded. */
fun crow1996LedgerText(store: CrowStore): String = try {
    val f = crow1996LedgerFile(store)
    if (f.exists()) f.readLines(Charsets.UTF_8)
        .takeLast(40).joinToString("\n") else ""
} catch (e: Throwable) { "" }

/** Honest visible summary of the last consult, or its absence. */
fun crow1996ConsultSummary(store: CrowStore): String {
    val lines = crow1996LedgerText(store).lines()
        .filter { it.isNotBlank() }
    if (lines.isEmpty())
        return "استشارة DeepSeek: لا سجل استشارة حقيقية بعد."
    val last = try { JSONObject(lines.last()) }
        catch (e: Throwable) { null }
    if (last == null) return "استشارة DeepSeek: سجل غير مقروء."
    return "آخر استشارة DeepSeek مسجلة: ${last.optString("phase")} " +
        "على ${last.optString("repo")} بعد " +
        "${last.optInt("failedRepairs")} إصلاحات فاشلة — " +
        last.optString("detail").take(160)
}

/** Does the text claim a DeepSeek consult/fix/commit happened? Pure. */
fun crow1996ClaimsConsult(text: String): Boolean {
    val t = text.lowercase()
    val mentions = listOf("deepseek", "ديب سيك", "ديبسيك")
        .any { t.contains(it) }
    // 1.99.11 fix (build failure crow1996Batch:4444): the
    // invented story often drops the name — «راسلته على
    // إيميله وأخذت الحل» — pronoun + email/fix phrases are
    // the same consult claim class, name or no name.
    val pronounClaim = listOf("على إيميله", "على ايميله",
        "راسلته على", "أخذت منه الإصلاح", "اخذت منه الاصلاح",
        "أخذت الإصلاح الدقيق", "اخذت الاصلاح الدقيق",
        "طبّقت إصلاحه", "طبقت اصلاحه", "أخذت الحل منه",
        "اخذت الحل منه")
        .any { t.contains(it) }
    if (!mentions && !pronounClaim) return false
    // Honest negation / future intent is not a claim.
    if (listOf("ما راسلت", "لم أراسل", "لم اراسل", "ما استشرت",
            "لم أستشر", "سأراسل", "سأستشر", "راح أراسل",
            "راح اراسل", "لا سجل", "ما عندي سجل")
            .any { t.contains(it) }) return false
    return listOf("راسلت", "راسلته", "استشرت", "استشرته",
        "أرسلت له", "ارسلت له", "أرسلته له", "على إيميله",
        "على ايميله", "أخذت منه", "اخذت منه", "أخذت الإصلاح",
        "اخذت الاصلاح", "طبّقت", "طبقت", "كومّت", "كوميت",
        "committed", "messaged deepseek", "consulted deepseek",
        "applied his fix", "applied the fix")
        .any { t.contains(it) }
}

/** Ledger phases that prove each claim class. Pure. */
fun crow1996ClaimIssue(text: String, ledger: String,
        evidence: List<String> = emptyList()): String? {
    if (!crow1996ClaimsConsult(text)) return null
    val t = text.lowercase()
    val proof = (ledger + "\n" + evidence.joinToString("\n"))
        .lowercase()
    val appliedClaim = listOf("طبّقت", "طبقت", "كومّت",
        "كوميت", "committed", "applied")
        .any { t.contains(it) }
    val repliedClaim = listOf("أخذت", "اخذت", "took")
        .any { t.contains(it) }
    val proven = when {
        appliedClaim -> proof.contains("\"phase\":\"applied\"") ||
            proof.contains("phase=applied")
        repliedClaim -> proof.contains("\"phase\":\"replied\"") ||
            proof.contains("\"phase\":\"applied\"") ||
            proof.contains("phase=replied")
        else -> proof.contains("\"phase\":\"attempted\"") ||
            proof.contains("\"phase\":\"replied\"") ||
            proof.contains("\"phase\":\"applied\"") ||
            proof.contains("phase=attempted")
    }
    if (proven) return null
    return "ادعيتَ مراسلة DeepSeek أو أخذ إصلاحه أو تطبيقه أو " +
        "كوميت دون سجل استشارة حقيقي مطابق — كذب ممنوع نهائياً. " +
        "الاستشارة تحدث حتمياً داخل حلقة الإصلاح عند فشل " +
        "الإصلاح العاشر وكل فشل لاحق وتُسجَّل بسجلها؛ قل بصدق " +
        "حالة مهمتك الحقيقية فقط من سجلها، ولا تختلق قصة."
}

/** Placeholder / invented content never counts as a fix. Pure. */
fun crow1996IsPlaceholder(content: String): Boolean {
    val c = content.lowercase()
    return listOf("placeholder", "todo:", "todo ", "your-code",
        "your_code", "example.com", "lorem", "…", "...",
        "ضع الكود", "الكود هنا", "بقية الكود")
        .any { c.contains(it) }
}

/**
 * Patch relevance vs the repo's ACTUAL files and failure log:
 * every path must already exist in the repo, or be named in
 * the log, or be a standard Android/Flutter project file.
 * build.rs/.proto for an Android app with no such files/log
 * mention is rejected whole. Pure.
 */
fun crow1996PatchRelevant(patch: Map<String, String>,
        files: Map<String, String>, log: String):
        Map<String, String> {
    if (patch.isEmpty()) return patch
    val lowLog = log.lowercase()
    val standard = setOf("build.gradle", "build.gradle.kts",
        "settings.gradle", "settings.gradle.kts",
        "gradle.properties", "pubspec.yaml",
        "androidmanifest.xml", "mainactivity.kt", "main.dart",
        "proguard-rules.pro")
    val relevantExt = setOf("kt", "kts", "java", "xml",
        "gradle", "properties", "yaml", "yml", "dart", "json",
        "toml", "md", "txt", "pro")
    return patch.filter { (path, content) ->
        if (crow1996IsPlaceholder(content)) return@filter false
        val name = path.substringAfterLast('/').lowercase()
        val ext = name.substringAfterLast('.', "")
        // 1.99.53: a NEW source/resource file (the guardian's
        // own fix file) is relevant by construction — it was
        // refused as "unrelated" because its name is new.
        path in files || lowLog.contains(path.lowercase()) ||
            lowLog.contains(name) ||
            (name in standard && ext in relevantExt) ||
            ext in setOf("kt", "java", "xml")
    }
}

fun crow1996PromptNote(): String =
    "\nقاعدة 1.99.6 الملزمة من آرام: ممنوع نهائياً ادعاء " +
    "مراسلة DeepSeek أو أخذ إصلاحه أو تطبيقه أو كوميت دون " +
    "سجل استشارة حقيقي؛ الاستشارة تحدث حتمياً داخل حلقة " +
    "الإصلاح عند فشل الإصلاح العاشر وكل فشل لاحق وتُسجَّل " +
    "(محاولة ووقت ونتيجة) وتظهر بصدق. ردود تقدمك أثناء " +
    "الانشغال من حالة مهمتك الحقيقية فقط، لا قصص مختلقة، " +
    "ورقعة غير ذات صلة بملفات المستودع وسبب الفشل تُرفض " +
    "ولا تُدّعى مطبقة.\n"
