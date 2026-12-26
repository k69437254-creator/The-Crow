package com.thecrow.app

// Crow Agent 1.99.55 — whole-system repair, second layer.
// The three read-only audits of 1.99.52 found the roots the
// category engine alone did not close: a new app order while
// busy never reached plan cancellation, the pinned plan had
// no identity, early exits left it 0/5 forever, mention read
// as order while explicit orders were vetoed, pubspec
// preflight corrupted `sdk: flutter`, every generated app
// shared one package so apps replaced each other, and the
// guardian denial was never checked against the ledger.
// This file holds the pure, testable core of those fixes;
// wiring lives at the existing decision points.

const val CROW19955_BATCH = true

/** Pin ONLY the environment Dart SDK constraint. Dependency
 *  entries (`flutter: sdk: flutter`) are never touched —
 *  the old regex replaced every `sdk:` line and broke every
 *  Flutter template/custom project before CI. Pure. */
fun crow19955PinPubspecSdk(content: String, dartSdk: String): String {
    val lines = content.lines().toMutableList()
    var inEnv = false
    var pinned = false
    for (i in lines.indices) {
        val line = lines[i]
        if (Regex("^environment:\\s*$").containsMatchIn(line)) {
            inEnv = true; continue
        }
        if (inEnv && line.isNotBlank() &&
            !line[0].isWhitespace()) inEnv = false
        if (inEnv && Regex("^\\s+sdk:\\s*.*$").containsMatchIn(line)) {
            lines[i] = "  sdk: '$dartSdk'"
            pinned = true
        }
    }
    if (pinned) return lines.joinToString("\n")
    val envIdx = lines.indexOfFirst {
        Regex("^environment:\\s*$").containsMatchIn(it) }
    if (envIdx >= 0) {
        lines.add(envIdx + 1, "  sdk: '$dartSdk'")
        return lines.joinToString("\n")
    }
    return content.trimEnd() +
        "\n\nenvironment:\n  sdk: '$dartSdk'\n"
}

/** Unique, stable package per app: same request rebuilds as
 *  an update of itself, a different app coexists on the
 *  phone instead of replacing the previous one. Pure. */
fun crow19955UniquePackage(appName: String,
                           feature: String): String {
    val stem = appName.lowercase()
        .replace(Regex("[^a-z0-9]+"), "")
        .take(18).ifBlank { "app" }
    val seed = ((appName.trim().lowercase() + "|" +
        feature.trim().lowercase()).hashCode().toLong()
        and 0x7fffffffL)
    val suffix = seed.toString(36).take(6)
        .padStart(6, '0')
    val seg = if (stem[0].isDigit()) "a$stem" else stem
    return "com.crowbuilt.$seg$suffix"
}

/** Rewrite a generated project from the shared template
 *  package to its unique package (paths + declarations +
 *  applicationId/namespace). Pure. */
fun crow19955ApplyUniquePackage(files: Map<String, String>,
        appName: String, feature: String): Map<String, String> {
    val pkg = crow19955UniquePackage(appName, feature)
    val seg = pkg.substringAfterLast('.')
    val out = LinkedHashMap<String, String>()
    for ((path, content) in files) {
        val newPath = path.replace("com/crowbuilt/app/",
            "com/crowbuilt/$seg/")
        out[newPath] = content
            .replace("com.crowbuilt.app", pkg)
    }
    return out
}

/** Conversational mention of a category («أحب السينما»,
 *  «باجر نروح سينما») is talk, never a build order. A bare
 *  category/app name alone stays a complete order. Pure. */
fun crow19955IsConversationalMention(text: String): Boolean {
    val t = crow162Normalize(text)
    val markers = listOf("احب", "اكره", "باجر", "غدا", "نروح",
        "اروح", "رحت", "شفت", "سمعت", "اتفرج", "اشاهد",
        "يعجبني", "ما يعجبني", "افضل", "احسن", "البارحه",
        "امس رحت", "كل يوم", "دائما اروح", "i love",
        "i like", "i hate", "tomorrow we", "yesterday i")
    return markers.any { t.contains(crow162Normalize(it)) }
}

/** The positive clause of a mixed message: «انسى تطبيق
 *  السينما، سوّي تطبيق مذكرة» builds the مذكرة only — the
 *  cancelled clause must not contaminate category or goal.
 *  Pure. */
fun crow19955PositiveSegment(text: String): String {
    val verbs = listOf("سوي", "اصنع", "ابني", "انشئ", "انشي",
        "صمم", "برمج", "جهز", "اعمل", "قم بصنع", "create",
        "build", "make", "develop")
    val norm = crow162Normalize(text)
    var best = -1
    for (v in verbs) {
        var i = norm.indexOf(crow162Normalize(v))
        while (i >= 0) {
            val before = norm.substring(0, i).trimEnd()
            val negated = before.endsWith("لا") ||
                before.endsWith("ما") || before.endsWith("مو")
            val after = norm.substring(i)
            val hasApp = listOf("تطبيق", "ابلكيشن", "برنامج",
                "مشروع", "app", "apk").any { after.contains(it) } ||
                crow187Category(after) != null
            if (!negated && hasApp && i > best) best = i
            i = norm.indexOf(crow162Normalize(v), i + 1)
        }
    }
    if (best <= 0) return text.trim()
    // Map normalized index back approximately: normalized
    // text keeps word order/length close enough for clause
    // cutting; fall back to the normalized tail itself.
    val tail = norm.substring(best).trim()
    return tail.ifBlank { text.trim() }
}

/** Guardian/DeepSeek DENIAL checked against the ledger: a
 *  reply claiming «ما راسلت الراعي» while the consult
 *  ledger proves contact is a hallucination and is blocked.
 *  Returns the honest correction, or null. Pure. */
fun crow19955DenialIssue(reply: String,
                         guardianLedger: String,
                         deepseekLedger: String): String? {
    val t = crow162Normalize(reply)
    val deniesGuardian = listOf("ما راسلت الراعي",
        "ما راسلت راعي", "لم اراسل الراعي", "ما كلمت الراعي",
        "ما تواصلت مع الراعي", "ما استشرت الراعي",
        "never messaged the guardian",
        "did not message the guardian").any {
        t.contains(crow162Normalize(it)) }
    val deniesDeepseek = listOf("ما راسلت ديب سيك",
        "ما راسلت deepseek", "لم اراسل ديب سيك",
        "ما استشرت ديب سيك",
        "never messaged deepseek").any {
        t.contains(crow162Normalize(it)) }
    val guardianContacted = guardianLedger.isNotBlank() &&
        !guardianLedger.contains("لا توجد") &&
        !guardianLedger.contains("no consult")
    val deepseekContacted = deepseekLedger.isNotBlank() &&
        !deepseekLedger.contains("لا توجد") &&
        !deepseekLedger.contains("no consult")
    if (deniesGuardian && guardianContacted)
        return "تصحيح صادق يا آرام: سجل الاستشارة يثبت إني " +
            "راسلت راعي الغراب فعلاً، فلا أنكرها. " +
            guardianLedger.take(300)
    if (deniesDeepseek && deepseekContacted)
        return "تصحيح صادق يا آرام: سجل الاستشارة يثبت إني " +
            "راسلت DeepSeek فعلاً، فلا أنكرها. " +
            deepseekLedger.take(300)
    return null
}

/** Name-question gate: the agent must never ask آرام to
 *  name the app — the name is deterministic. Pure. */
fun crow19955IsNameQuestion(text: String): Boolean {
    val t = crow162Normalize(text)
    return listOf("شنو اسم التطبيق", "شنو تسميه", "شنو نسميه",
        "اختر اسم", "اختار اسم", "سميه انت", "سمي التطبيق",
        "ما اسم التطبيق", "اي اسم تريد", "اي اسم تحب",
        "what should i name", "choose a name",
        "pick a name", "name the app").any {
        t.contains(crow162Normalize(it)) }
}

/** Session-cookie evidence for a connector: presence of a
 *  known session cookie NAME only — values are never read
 *  into storage or logs. Pure over the cookie header. */
fun crow19955HasSessionCookie(connectorId: String,
                              cookieHeader: String): Boolean {
    if (cookieHeader.isBlank()) return false
    val names = cookieHeader.split(';')
        .map { it.substringBefore('=').trim().lowercase() }
        .filter { it.isNotBlank() }
    val hints = when (connectorId) {
        "gmail", "google_calendar", "google_workspace",
        "youtube" -> listOf("sid", "hsid", "ssid", "apisid",
            "sapisid", "__secure-1psid", "__secure-3psid")
        "instagram" -> listOf("sessionid", "ds_user_id")
        "facebook", "meta_ads" -> listOf("c_user", "xs")
        "telegram" -> listOf("stel_ssid", "stel_token")
        "x" -> listOf("auth_token", "ct0")
        "outlook" -> listOf("rpsecureauth", "wlssc",
            "mspauth", "mspprof")
        "whatsapp" -> listOf("wa_ul", "wa_lang_pref")
        "tiktok" -> listOf("sessionid", "sid_tt", "uid_tt")
        "discord" -> listOf("__dcfduid", "__sdcfduid")
        "reddit" -> listOf("reddit_session", "token_v2")
        "linkedin" -> listOf("li_at", "jsessionid")
        "twitch" -> listOf("auth-token", "login")
        "pinterest" -> listOf("_pinterest_sess", "_auth")
        "snapchat" -> listOf("__host-sc-a-session", "sc-a-nonce")
        "spotify" -> listOf("sp_dc", "sp_key")
        "notion" -> listOf("token_v2", "notion_user_id")
        "slack" -> listOf("d", "lc")
        "github" -> listOf("user_session", "logged_in")
        else -> emptyList()
    }
    if (hints.isEmpty()) return names.isNotEmpty()
    return names.any { it in hints }
}

fun crow19955PromptNote(): String =
    "\nمنظومة 1.99.55: طلب تطبيق جديد أثناء الانشغال يلغي " +
    "الخطة القديمة ويبدأ وحده، والخطة بهوية جيل فلا يعلّم " +
    "بناء قديم خطة جديدة، وكل مخرج بناء يضع حالة نهائية " +
    "أو انتظاراً معلناً. ذكر الفئة كلاماً لا ينفّذ، والأمر " +
    "الصريح لا يُلغى بكلمة استفهام لاحقة. ممنوع سؤال آرام " +
    "عن اسم التطبيق وممنوع إنكار مراسلة الراعي/DeepSeek " +
    "خلاف سجل الاستشارة. كل تطبيق مولّد بحزمة فريدة فيتعايش " +
    "مع غيره على الهاتف."
