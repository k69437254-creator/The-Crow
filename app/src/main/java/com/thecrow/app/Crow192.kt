package com.thecrow.app

import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

// Crow Agent 1.92.0 — آرام 2026-12-25, screenshot of his GitHub
// account: «لقد انشئ تطبيقا بالفعل .. لكن لماذا صنع أكثر من
// مستودع؟» — four repos for the same e-store (crow-store,
// crow-store-app, crow-app-54023146, crow-ecommerce-store-317531).
// Root: the repo name was re-invented on every attempt — a
// timestamp suffix in crow187Understand, a random crow-app-<time>
// fallback in buildAndroidApp, and a different model repo_name hint
// per retry — and nothing remembered which repo the task already
// owned, so each failed attempt created a fresh repo instead of
// continuing in the same one.
// Fix, general for every app request:
//  1) A durable task->repo registry (memory/app-repositories.json
//     in Crow's computer) keyed by the app's identity, reserved
//     BEFORE any repo creation; every retry of the same app reuses
//     that exact repo, whatever new name the model hints.
//  2) Deterministic canonical repo names — no timestamp/random
//     suffix ever — so even a lost registry re-derives the same
//     name for the same app.
//  3) Before creating anything, the account's existing repos are
//     checked for this same app (the four e-store repos already
//     there): the most recent match is adopted into the registry
//     and reused instead of creating a fifth.
//  4) A name آرام explicitly gave always wins exactly; a repo that
//     was deleted is re-created under the SAME name, never a new
//     invented one. Distinct apps keep distinct identities/repos.

const val CROW192_ONE_REPO_PER_APP = true

private val CROW192_GENERIC = setOf(
    "تطبيق", "ابلكيشن", "برنامج", "مشروع", "احترافي", "احترافيه",
    "فخم", "فخمه", "جديد", "جديده", "حلو", "زين", "اريد", "ريد",
    "هسه", "هسة", "سوي", "اصنع", "انشئ", "انشي", "ابني", "ابن",
    "صمم", "برمج", "جهز", "اعمل", "ابي", "بدي", "عايز", "ابغي",
    "احتاج", "تسوي", "لي", "لنا", "الغراب", "غراب", "اسمه", "اسمها",
    "باسم", "يسمى", "يدعى", "اسم", "مستودع", "ريبو", "كامل",
    "كاملة", "متكامل", "عربي", "عربيه", "الكتروني", "الكترونيه",
    "app", "application", "android", "apk", "repo", "repository",
    "professional", "new", "crow", "the", "for", "with", "and",
    // Build-instruction talk, not app identity: a retry phrased
    // «ابحث عن تطبيق متجر جاهز من غيتهوب وجيبه وعدّله» is the
    // same app as «تطبيق متجر الكتروني».
    "ابحث", "بحث", "جاهز", "جاهزه", "غيتهوب", "github", "جيبه",
    "اجلبه", "وجيبه", "عدله", "وعدله", "تعديل", "بهويتنا", "هويتنا", "كمل", "اكمل",
    "بناء", "ينجح", "نجح", "قالب", "قوالب", "مفتوح", "المصدر",
    "مرخص", "رخصه", "دون", "سؤال", "استمرار", "انتظار", "جواب",
    "وحده", "نفسه", "نفس", "مهمتي", "السابقه", "توقفت", "نتيجه",
    "اعاده", "صفر", "حتى", "من", "عن", "في", "على", "الى",
    "مع", "ما", "لا", "هو", "هي", "ان", "اذا", "ثم", "بعد",
    // Purpose-description words vary per phrasing of the SAME app
    // («تحليل صور» / «نظام ذكي يحلل الصور ويكشف معلوماتها بدقة»)
    // and must not split one task into two identities/repos.
    "تحليل", "يحلل", "صور", "الصوره", "صوره", "ذكي", "ذكاء",
    "معلوماتها", "معلومات", "بدقه", "دقه", "نظام", "واجهه",
    "فكره", "فكرته", "يكشف", "ويكشف", "يكشفها", "ويحلل", "ادمج", "فيه", "احترافيه", "فخمه",
    "جميله", "سريعه", "قوي", "متطور", "حديث", "شامل", "كاملا")

/** Distinctive identity tokens of an app request: normalized words
 *  that are neither generic build-talk nor the category's own keys.
 *  «تطبيق متجر الكتروني احترافي» -> [] (pure category);
 *  «تطبيق متجر ملابس» -> [ملابس]. Pure. */
fun crow192DistinctiveTokens(appName: String, feature: String): List<String> {
    val cat = crow187Category(appName + " " + feature)
    val catKeys = cat?.keys?.map { crow162Normalize(it) }?.toSet()
        ?: emptySet()
    // Only the first line of the feature is آرام's own words; the
    // expanded spec below it (screens/features) must not change the
    // identity between attempts.
    val source = appName + " " + feature.lineSequence()
        .firstOrNull().orEmpty()
    return crow162Normalize(source)
        .split(Regex("[^\\p{L}\\p{N}]+"))
        .map { it.trim() }
        .filter { token ->
            // «الإلكتروني»/«المتجر» carry the article; identity
            // compares the bare word too.
            val bare = token.removePrefix("ال")
            token.length >= 3 && token !in CROW192_GENERIC &&
                bare !in CROW192_GENERIC && token !in catKeys &&
                bare !in catKeys &&
                token !in CROW193_BRAND_TOKENS }
        .distinct().take(6)
}

/** Stable identity key for one app task. Same app, any phrasing or
 *  retry -> same key; a different app -> different key. Pure. */
fun crow192IdentityKey(appName: String, feature: String,
                       explicitRepo: String = ""): String {
    val explicit = explicitRepo.trim().lowercase()
    if (explicit.isNotBlank()) return "repo:$explicit"
    val cat = crow187Category(appName + " " + feature)
    val distinctive = crow192DistinctiveTokens(appName, feature)
    return when {
        cat != null -> "cat:" + cat.slug +
            if (distinctive.isEmpty()) ""
            else ":" + distinctive.joinToString("-")
        distinctive.isNotEmpty() ->
            "app:" + distinctive.joinToString("-")
        else -> "app:" + crow162Normalize(appName).trim()
            .replace(Regex("\\s+"), "-").ifBlank { "crow-app" }
    }
}

fun crow192Hash6(text: String): String =
    MessageDigest.getInstance("SHA-256")
        .digest(text.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }.take(6)

/** Deterministic repo name for an app — NEVER a timestamp/random
 *  suffix, so the same app always derives the same name. Pure. */
fun crow192CanonicalRepo(appName: String, feature: String,
                         searchKeywords: String = ""): String {
    val cat = crow187Category(appName + " " + feature)
    val distinctive = crow192DistinctiveTokens(appName, feature)
    val slug = (cat?.slug ?: crow161Tokens(searchKeywords)
        .take(2).joinToString("-").ifBlank { "app" })
        .lowercase().replace(Regex("[^a-z0-9-]"), "").trim('-')
        .ifBlank { "app" }
    val base = "crow-$slug"
    return if (distinctive.isEmpty()) base
        else base + "-" + crow192Hash6(
            crow192IdentityKey(appName, feature))
}

/** A model hint that is really a timestamp/random name from a
 *  previous attempt's naming scheme — never adopted. Pure. */
fun crow192IsRandomRepoName(name: String): Boolean {
    val n = name.trim().lowercase()
    return Regex("^crow-(app|archive-app)-\\d+$").matches(n) ||
        Regex("^crow-[a-z-]+-\\d{6,}$").matches(n)
}

fun crow192SanitizeRepoName(name: String): String = name.trim()
    .replace(Regex("[^A-Za-z0-9_.-]"), "-")
    .trim('-', '.', '_').take(100)

/** Resolution order for the ONE repo of this app task. Pure:
 *  آرام's explicit name > the task's registered repo > an existing
 *  same-app repo already in the account > a sane model hint (first
 *  attempt only, then registered) > the deterministic canonical. */
fun crow192ResolveRepo(explicitRepo: String, registeredRepo: String,
                       discoveredRepo: String, hintRepo: String,
                       canonicalRepo: String): String {
    val explicit = crow192SanitizeRepoName(explicitRepo)
    if (explicit.isNotBlank()) return explicit
    val registered = crow192SanitizeRepoName(registeredRepo)
    if (registered.isNotBlank()) return registered
    val discovered = crow192SanitizeRepoName(discoveredRepo)
    if (discovered.isNotBlank()) return discovered
    // 1.94 (آرام: «سوى مستودعين !!»): a model hint is NEVER
    // adopted — each retry hints a different name and that was
    // one root of two repos for one app. Deterministic canonical
    // only, so every attempt derives the same repo.
    @Suppress("UNUSED_VARIABLE") val hint =
        crow192SanitizeRepoName(hintRepo)
    return crow192SanitizeRepoName(canonicalRepo)
        .ifBlank { "crow-app" }
}

/** Score an existing account repo as THIS app's repo; 0 = not it.
 *  Matches آرام's screenshot class: several repos whose description
 *  names the same app («متجر الغراب الإلكتروني built by — الغراب»).
 *  Pure. */
fun crow192ExistingRepoScore(appName: String, feature: String,
                             repoName: String,
                             description: String): Int {
    val name = repoName.trim().lowercase()
    if (name.isBlank() || name == "the-crow") return 0
    val desc = crow162Normalize(description)
    val app = crow162Normalize(appName).trim()
    val cat = crow187Category(appName + " " + feature)
    var score = 0
    if (app.length >= 4 && desc.contains(app)) score += 50
    if (desc.contains("built by") && desc.contains("الغراب"))
        score += 20
    if (cat != null) {
        if (desc.contains(crow162Normalize(cat.arabicName)))
            score += 40
        val catWords = cat.keys.map { crow162Normalize(it) }
            .filter { it.length >= 3 }
        if (catWords.any { desc.contains(it) }) score += 15
        val slugTokens = cat.slug.split("-").filter {
            it.length >= 3 }
        if (slugTokens.any { name.contains(it) }) score += 10
        // A crow-built repo (crow- prefix) whose name carries the
        // category slug AND whose description carries the category
        // word is this app's repo (crow-store / «متجر الغراب…»).
        if (name.startsWith("crow") &&
            slugTokens.any { name.contains(it) } &&
            catWords.any { desc.contains(it) }) score += 20
        // A distinctive word (ملابس) must agree when present, so a
        // clothes store never adopts the generic e-store repo.
        val distinctive = crow192DistinctiveTokens(appName, feature)
        if (distinctive.isNotEmpty() &&
            distinctive.none { desc.contains(it) }) return 0
    }
    // Crow-built repos carry the crow- prefix or the built-by mark;
    // an unrelated repo with a coincidental word is never adopted.
    if (!name.startsWith("crow") && !desc.contains("الغراب"))
        return 0
    // 1.94: a crow-built repo whose name carries the category
    // slug is this app's repo even when its description was
    // written differently on the first attempt.
    if (cat != null && name.startsWith("crow") &&
        cat.slug.split("-").filter { it.length >= 3 }
            .any { name.contains(it) }) score += 35
    return if (score >= 35) score else 0
}

// ---------- durable registry (memory/app-repositories.json) ----------

private fun crow192RegistryFile(store: CrowStore): File =
    File(store.computer, "memory/app-repositories.json")

@Synchronized
private fun crow192LoadRegistry(store: CrowStore): JSONObject = try {
    val f = crow192RegistryFile(store)
    if (f.exists()) JSONObject(f.readText(Charsets.UTF_8))
    else JSONObject()
} catch (e: Throwable) { JSONObject() }

@Synchronized
private fun crow192SaveRegistry(store: CrowStore, reg: JSONObject) {
    try {
        val f = crow192RegistryFile(store)
        f.parentFile?.mkdirs()
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(reg.toString(), Charsets.UTF_8)
        if (!tmp.renameTo(f)) { f.writeText(reg.toString(),
            Charsets.UTF_8); tmp.delete() }
    } catch (e: Throwable) { /* registry must never crash a build */ }
}

/** The repo already reserved for this app identity, or "". */
fun crow192RegisteredRepo(store: CrowStore, identityKey: String): String =
    crow192LoadRegistry(store).optJSONObject(identityKey)
        ?.optString("repo").orEmpty()

/** Reserve (or re-confirm) THE repo for this app identity BEFORE
 *  any creation/push, so a failed attempt, a process death, or a
 *  later retry all continue in the same repo. Returns the repo. */
@Synchronized
fun crow192ReserveRepo(store: CrowStore, identityKey: String,
                       repo: String, appName: String): String {
    val reg = crow192LoadRegistry(store)
    val existing = reg.optJSONObject(identityKey)
    val pinned = existing?.optString("repo").orEmpty()
        .ifBlank { repo }
    val entry = existing ?: JSONObject()
    entry.put("repo", pinned)
        .put("appName", appName)
        .put("attempts", entry.optInt("attempts") + 1)
        .put("status", "in_progress")
        .put("updatedAt", System.currentTimeMillis())
    reg.put(identityKey, entry)
    crow192SaveRegistry(store, reg)
    return pinned
}

/** Record the outcome on the same registry entry (informational;
 *  the pin itself never changes). */
@Synchronized
fun crow192MarkRepo(store: CrowStore, identityKey: String,
                    status: String) {
    val reg = crow192LoadRegistry(store)
    val entry = reg.optJSONObject(identityKey) ?: return
    entry.put("status", status)
        .put("updatedAt", System.currentTimeMillis())
    reg.put(identityKey, entry)
    crow192SaveRegistry(store, reg)
}

/** Deterministic repo for an uploaded archive: same archive
 *  (name+size+kind) -> same repo on every retry; a different
 *  archive -> a different repo. Pure. */
fun crow192ArchiveRepo(archiveIdentity: String): String =
    "crow-archive-" + crow192Hash6(archiveIdentity)

fun crow192PromptNote(): String =
    "\nمستودع واحد لكل تطبيق 1.92 من آرام («لماذا صنع أكثر من " +
    "مستودع؟»): كل مهمة تطبيق لها مستودع واحد محفوظ بسجل " +
    "دائم قبل أي إنشاء؛ إعادة المحاولة بعد فشل أو انقطاع تكمل " +
    "بنفس المستودع نفسه مهما تغير اسم التلميح، ولا يُنشأ " +
    "مستودع ثانٍ لنفس التطبيق أبداً، واسم المستودع ثابت " +
    "حتمي بلا لاحقة زمنية أو عشوائية. إن سمّى آرام المستودع " +
    "صراحة فاسمه حرفياً هو المستودع.\n"
