package com.thecrow.app

import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

// 1.62 — آرام (لقطات clockmauytinaram): الموديل تجاوز نظام 1.61
// وكتب ملفات تطبيق ساعة بنفسه عبر computer_write، وPower كان
// يتخطى البحث الجاهز أصلاً إن وُجدت ملفات مخصصة. الجذران:
//  1) لا بوابة حتمية: البحث الجاهز كان تعليمات prompt فقط، فأي
//     كتابة يدوية لملفات مشروع تطبيق جديد تمر قبل build_android_app.
//     الآن بوابة في execute() تمنع الكتابة/الرفع/إنشاء المستودع
//     لملفات مشروع تطبيق قبل أداة البناء في نفس الدور، وتعيد
//     توجيهاً صريحاً مع search_keywords. إصلاح تطبيق موجود لا
//     يُحجب أبداً، والكتابة العادية (تقارير/أمثلة) لا تُحجب.
//  2) مصدر واحد لا يكفي: آرام يريد جمع 10 مستودعات على الأقل
//     بنفس فكرة التطبيق. البحث موسّع (استعلامات متعددة و
//     per_page=100)، الأساس أفضل مرشح مرخّص مكيّف بهويتنا
//     (بوابة رخصة Crow161 كما هي)، ومن كل مستودع مانح آخر ملف
//     جاهز واحد مكتفٍ ذاتياً يُعدّل (حزمة موحدة/ترويسة مصدر)
//     ويُوحّد داخل تطبيقنا مع سجلّ يربطه فعلياً، ونسخ رخص كل
//     المصادر وإشعار CROW_NOTICE.md يسردها كلها ظاهرة. إن وُجد
//     أقل من 10 مرخّصين مناسبين يُذكر العدد الحقيقي بصدق في
//     السجل والإشعار — لا اختلاق مصادر، لا كود مغلق، لا أسرار
//     من upstream (مسارات محظورة + فحص أسرار في ملف المانح).

// ------------------------------------------------------------------
// 1) كشف طلب إنشاء تطبيق جديد مقابل إصلاح موجود (نقي قابل للاختبار)
// ------------------------------------------------------------------

fun crow162Normalize(text: String): String = text.lowercase()
    .replace(Regex("[\\u064B-\\u0652\\u0670\\u0640]"), "")
    .replace('إ', 'ا').replace('أ', 'ا').replace('آ', 'ا')
    .replace('ة', 'ه').replace('ى', 'ي').replace('ئ', 'ي')
    .replace('ؤ', 'و')

private fun c162Has(t: String, vararg phrases: String): Boolean =
    phrases.any { t.contains(it) }

/** Score for "create a NEW app/repo" intent. Pure. */
fun crow162NewAppScore(text: String): Int {
    // 1.99.23: negated/cancelled work scores zero, always.
    if (crow19923IsNegationOrCancel(text)) return 0
    val t = crow162Normalize(text)
    var score = 0
    val appNoun = c162Has(t, "تطبيق", "ابلكيشن", "مشروع اندرويد",
        "برنامج اندرويد") ||
        Regex("""\b(app|application|apk)\b""").containsMatchIn(t)
    val creation = c162Has(t, "انشي", "انشاء", "اصنع", "ابني",
        "ابن ", "سوي", "اعمل", "صمم", "برمج", "جهز", "حول",
        "اريد", "ريد ", "بدي", "عايز", "ابغي")
    if (c162Has(t, "تطبيق جديد", "مستودع جديد", "مشروع جديد",
            "ابلكيشن جديد")) score += 3
    if (creation && appNoun) score += 3
    if (Regex("""\b(create|build|make|develop|new)\b[^.]{0,40}\b(app|application|repo|repository)\b""")
            .containsMatchIn(t)) score += 3
    if (c162Has(t, "انشي مستودع", "اصنع مستودع", "سوي مستودع",
            "create repo", "create repository", "new repo",
            "new repository")) score += 2
    if (c162Has(t, "ارفع", "انشر", "ارفعه") && appNoun) score += 2
    return score
}

/** Score for "fix/modify an EXISTING app" intent. Pure. */
fun crow162ExistingAppScore(text: String): Int {
    val t = crow162Normalize(text)
    var score = 0
    if (c162Has(t, "اصلاح", "اصلح", "صلح", "عدل", "تعديل",
            "تحديث", "حدث التطبيق", "حسن", "تحسين", "غير اسم",
            "غير لون", "اضف", "اضافه", "طور التطبيق")) score += 2
    if (c162Has(t, "ينهار", "انهيار", "خطا", "مشكله",
            "ما يشتغل", "لا يعمل", "عطل", "فشل البناء",
            "ما يفتح", "يعلق")) score += 2
    if (c162Has(t, "التطبيق الحالي", "المستودع الحالي",
            "التطبيق الموجود", "المستودع الموجود", "تطبيقي",
            "تطبيقنا", "نفس التطبيق", "هذا التطبيق",
            "اللي عندي", "الي عندي", "التطبيق السابق",
            "التطبيق القديم", "existing app", "current app",
            "my app", "our app")) score += 2
    if (Regex("""\b(fix|repair|update|modify|improve|refactor|debug)\b""")
            .containsMatchIn(t)) score += 2
    if (Regex("""\b(bug|crash|broken|failing)\b""")
            .containsMatchIn(t)) score += 2
    return score
}

/** Fixing/modifying an existing app is never gated. Pure. */
fun crow162IsExistingAppFix(text: String): Boolean {
    val existing = crow162ExistingAppScore(text)
    return existing > 0 && existing >= crow162NewAppScore(text)
}

/** Recent context already shows a built app project exists, so a
 *  bare «واصل» is continuation/repair of that project, not a new
 *  creation that still owes the ready-app search. Pure. */
fun crow162RecentShowsBuiltApp(recentContext: String): Boolean =
    c162Has(crow162Normalize(recentContext),
        "بنيت تطبيق", "المشروع مرفوع", "نجح البناء", "crow_notice",
        "com.crowbuilt", "بناء تطبيق:", "الـapk", "apk جاهز")

/** New-app creation request, including a bare execute/continue
 *  order («يلا نفذ» / «ارفعه بمستودع») that refers back to a
 *  new-app request in recent context not yet built. Pure. */
fun crow162IsNewAppRequest(userText: String,
                           recentContext: String = ""): Boolean {
    if (crow19923IsNegationOrCancel(userText)) return false
    if (crow19949IsGuardianMention(userText)) return false
    if (crow162IsExistingAppFix(userText)) return false
    if (crow162NewAppScore(userText) > 0) return true
    val t = crow162Normalize(userText).trim()
    // 1.99.71 (آرام live): «استمر بالحديث دون انقطاع»
    // and bare «استمر» after «توقف» opened GitHub + an
    // app build because continue words counted as a
    // generic build go-ahead. Continue words are
    // conversation orders, NEVER build orders; only an
    // explicit execute/push reference remains.
    if (crow19971ContinueConversationIntent(userText) ||
        crow19971BareContinue(userText)) return false
    val genericGo = t.length <= 60 && c162Has(t, "يلا نفذ", "نفذ",
        "ارفعه", "ارفعها", "اي ارفع",
        "go ahead", "execute", "build it")
    val refersToApp = c162Has(t, "التطبيق", "المستودع", "ارفعه",
        "ارفعها", "ابنيه", "اصنعه")
    if (!genericGo && !refersToApp) return false
    if (crow162RecentShowsBuiltApp(recentContext)) return false
    return crow162NewAppScore(recentContext) > 0 &&
        !crow162IsExistingAppFix(recentContext)
}

/** English search keywords suggested from آرام's Arabic request,
 *  so the ready-app search runs even when the model (or the
 *  deterministic path) passes no search_keywords. Pure. */
fun crow162SuggestKeywords(text: String): String {
    val t = crow162Normalize(text)
    val mapped = listOf(
        listOf("مواقيت", "صلاه", "اذان") to "prayer times azan",
        listOf("قران") to "quran reader",
        listOf("اذكار") to "adhkar azkar",
        listOf("تحميل يوتيوب", "تنزيل يوتيوب", "يوتيوب") to
            "youtube downloader",
        listOf("تحميل فيديو", "تنزيل فيديو") to "video downloader",
        listOf("ساعه", "منبه", "موقت", "clock", "alarm") to
            "clock alarm timer",
        listOf("حاسبه", "calculator") to "calculator",
        listOf("ملاحظات", "notes") to "notes",
        listOf("طقس", "weather") to "weather forecast",
        listOf("مهام", "todo") to "todo task list",
        listOf("مصروفات", "ميزانيه", "expense") to
            "expense tracker budget",
        listOf("لياقه", "تمارين", "fitness") to "fitness workout",
        listOf("موسيقي", "اغاني", "music") to "music player",
        listOf("معرض صور", "صور", "photo", "gallery") to
            "photo gallery",
        listOf("ترجمه", "translator") to "translator",
        listOf("دردشه", "محادثه", "chat") to "chat messenger",
        listOf("متجر", "تسوق", "store", "shop") to "ecommerce store",
        listOf("اخبار", "news") to "news reader",
        listOf("كتب", "قراءه كتب", "ebook") to "ebook reader",
        listOf("pdf") to "pdf reader",
        listOf("ماسح", "سكانر", "scanner") to "document scanner",
        listOf("كلمات سر", "password") to "password manager",
        listOf("خرائط", "maps") to "maps navigation",
        listOf("تقويم", "calendar") to "calendar",
        listOf("مذكره", "يوميات", "diary") to "diary journal",
        listOf("رسم", "drawing") to "drawing paint",
        listOf("محول عملات", "currency") to "currency converter",
        listOf("صحه", "health") to "health tracker",
        listOf("وصفات", "طبخ", "recipes") to "recipes cooking",
        listOf("محفظه", "wallet") to "wallet finance",
        listOf("فيديو", "video") to "video player")
    for ((keys, english) in mapped)
        if (keys.any { t.contains(it) }) return english
    val stop = setOf("create", "build", "make", "new", "android",
        "repo", "repository", "please", "named", "called")
    return crow161Tokens(text)
        .filter { it.length <= 12 && it !in stop }
        .take(4).joinToString(" ")
}

/** Expanded GitHub search: several query shapes so at least 10
 *  licensed same-idea repos can really be gathered. Pure. */
fun crow162SearchQueries(keywords: String): List<String> {
    val kw = keywords.trim().replace(Regex("\\s+"), " ")
    if (kw.isBlank()) return emptyList()
    val tokens = crow161Tokens(kw)
    val out = linkedSetOf(
        // 1.96: luxurious repos first (stars), then widen.
        "$kw android stars:>20",
        "$kw android language:Kotlin",
        "$kw android language:Dart",
        "$kw android language:Java",
        "$kw android",
        "$kw topic:android",
        "$kw in:name,description android",
        "$kw android app")
    if (tokens.size >= 2)
        out += "${tokens[0]} ${tokens[1]} android"
    if (tokens.isNotEmpty())
        out += "${tokens[0]} android"
    return out.take(8)
}

fun crow162PromptNote(): String =
    "\nبوابة 1.62 الحتمية من آرام: عند طلب إنشاء تطبيق أو مستودع " +
    "تطبيق جديد، أول خطوة إلزامية هي build_android_app (أو " +
    "app_build_custom بملفاتك المخصصة) مع search_keywords " +
    "إنجليزية دقيقة — النظام يبحث عن 10 مستودعات مرخّصة على " +
    "الأقل بنفس الفكرة، يكيّف أفضلها بهويتنا ويوحّد ملفاً " +
    "جاهزاً من كل مانح مع رخصه ظاهرة. ممنوع كتابة أو رفع ملفات " +
    "مشروع التطبيق بنفسك عبر computer_write أو create_file أو " +
    "github_put_file أو github_push_one_commit أو " +
    "github_create_repo قبل أداة البناء في نفس الدور؛ البوابة " +
    "ستمنعها وتعيدك لأداة البناء. إصلاح أو تعديل تطبيق موجود " +
    "لا يُحجب.\n"

// ------------------------------------------------------------------
// 2) بوابة الكتابة قبل البحث الجاهز (قرار نقي)
// ------------------------------------------------------------------

data class Crow162GateDecision(
    val blocked: Boolean, val reason: String,
    val redirect: String = "")

val CROW162_BUILD_TOOLS = setOf(
    "build_android_app", "app_build_custom", "build_from_archive")

val CROW162_WRITE_TOOLS = setOf(
    "computer_write", "create_file", "github_put_file",
    "github_push_one_commit", "github_create_repo",
    "github_create_branch", "terminal", "linux_shell",
    "run_python", "run_code", "parallel_work", "workflow")

/** A build-tool run satisfies the gate for the rest of the turn
 *  (repairs/pushes after it are legitimate), unless آرام refused
 *  the approval — a refusal must not be bypassed manually. Pure. */
fun crow162BuildResultSatisfiesGate(result: String): Boolean =
    !result.contains("رفض آرام الموافقة")

/** 0 = not an app project, 1 = weak signal, 2 = strong signal. */
fun crow162AppProjectSignal(toolName: String, paths: List<String>,
                            repoName: String, contentHint: String,
                            userText: String, recentContext: String,
                            newAppRequest: Boolean): Int {
    val ps = paths.map { it.lowercase().replace('\\', '/') }
    val content = contentHint.lowercase().take(12000)
    val repo = repoName.lowercase()
    val slugs = (crow161Tokens(userText) +
        crow161Tokens(recentContext))
        .filter { it.length >= 6 }.toSet()
    if (toolName == "github_create_repo") {
        val appish = newAppRequest || c162Has(
            crow162Normalize(contentHint + " " + repoName),
            "تطبيق", "android", "clock", "alarm", "app")
        return when {
            appish -> 2
            repo in slugs -> 1
            else -> 0
        }
    }
    if (toolName == "github_create_branch")
        return if (newAppRequest) 1 else 0
    if (toolName in setOf("terminal", "linux_shell",
            "run_python", "run_code", "parallel_work",
            "workflow")) {
        val writes = c162Has(content, "cat >", "tee ", "mkdir",
            "git push", "git commit", "gh repo create",
            "write_text", "open(", "> ", ">>", "cp ", "mv ",
            "computer_write", "github_put_file", "create_file",
            "github_push_one_commit", "github_create_repo")
        if (!writes) return 0
        val strong = c162Has(content, "androidmanifest.xml",
            "build.gradle", "settings.gradle", "pubspec.yaml",
            "mainactivity", "src/main", "lib/main.dart")
        if (strong) return 2
        return if (slugs.any { content.contains(it) }) 1 else 0
    }
    val strongPath = ps.any { p ->
        p.endsWith("androidmanifest.xml") ||
            p.endsWith("pubspec.yaml") ||
            p.contains("settings.gradle") ||
            p.endsWith("build.gradle") ||
            p.endsWith("build.gradle.kts") ||
            p.contains("src/main/java/") ||
            p.contains("src/main/kotlin/") ||
            p.endsWith("lib/main.dart") ||
            p.endsWith("mainactivity.kt") ||
            p.endsWith("mainactivity.java") ||
            (p.contains("res/values") && p.endsWith("strings.xml")) ||
            (p.contains(".github/workflows/") &&
                (content.contains("apk") ||
                    content.contains("android") ||
                    content.contains("flutter")))
    }
    val strongContent = c162Has(content, "com.android.application",
        "appcompatactivity", "componentactivity",
        "flutteractivity", "androidmanifest") ||
        (content.contains("materialapp") &&
            content.contains("runapp"))
    if (strongPath || strongContent) return 2
    val sourceFiles = ps.count {
        it.endsWith(".kt") || it.endsWith(".java") ||
            it.endsWith(".dart") }
    val weak = ps.any { p ->
        slugs.any { p.contains(it) } ||
            (p.contains("/projects/") &&
                (p.endsWith(".kt") || p.endsWith(".dart") ||
                    p.endsWith(".java"))) ||
            p.contains("app/src/")
    } || (ps.size >= 3 && sourceFiles >= 2) ||
        (repo.isNotBlank() && repo in slugs && sourceFiles >= 1)
    return if (weak) 1 else 0
}

/** Deterministic gate: no manual app-project write/push/repo
 *  creation before the ready-app search (build tool) in the same
 *  turn. Existing-app fixes and ordinary files pass. Pure. */
fun crow162GateDecision(userText: String, recentContext: String,
                        toolName: String, paths: List<String>,
                        repoName: String = "",
                        contentHint: String = "",
                        buildToolRanThisTurn: Boolean = false):
        Crow162GateDecision {
    if (toolName in CROW162_BUILD_TOOLS)
        return Crow162GateDecision(false, "أداة بناء")
    // آرام 1.62 إضافة: «ليش رفع اكثر من كوميت؟» — 7 كوميتات
    // ملفاً ملفاً وبناء لكل ملف. رفع تطبيق جديد واحد مكتمل فقط
    // بكوميت واحد عبر Git Trees؛ github_put_file لملفات مشروع
    // التطبيق ممنوع حتى بعد أداة البناء، والإصلاحات تُجمع كلها
    // وتُرفع github_push_one_commit واحداً لا ملفاً ملفاً.
    if (toolName == "github_put_file" &&
        !crow162IsExistingAppFix(userText)) {
        val newReq0 = crow162IsNewAppRequest(userText, recentContext)
        val signal0 = crow162AppProjectSignal(toolName, paths,
            repoName, contentHint, userText, recentContext, newReq0)
        if (newReq0 && signal0 >= 1)
            return Crow162GateDecision(true,
                "رفع ملف-ملف لمشروع تطبيق جديد",
                "⛔ بوابة الكوميت الواحد: ممنوع github_put_file " +
                "لملفات تطبيق جديد — لا كوميت لكل ملف ولا بناء " +
                "لكل ملف. اجمع المشروع كاملاً وارفعه مرة واحدة " +
                "بأداة build_android_app/app_build_custom، أو " +
                "إصلاحاتك كلها دفعة واحدة بـgithub_push_one_commit " +
                "(Git Trees، كوميت واحد مكتمل).")
    }
    if (buildToolRanThisTurn)
        return Crow162GateDecision(false, "أداة البناء اشتغلت")
    if (toolName !in CROW162_WRITE_TOOLS)
        return Crow162GateDecision(false, "ليست أداة كتابة مشروع")
    if (crow162IsExistingAppFix(userText))
        return Crow162GateDecision(false, "إصلاح تطبيق موجود")
    val newReq = crow162IsNewAppRequest(userText, recentContext)
    val signal = crow162AppProjectSignal(toolName, paths, repoName,
        contentHint, userText, recentContext, newReq)
    if (signal == 0)
        return Crow162GateDecision(false, "ليست ملفات مشروع تطبيق")
    if (!newReq && signal < 2)
        return Crow162GateDecision(false, "إشارة ضعيفة بلا طلب جديد")
    val suggested = crow162SuggestKeywords(userText)
        .ifBlank { crow162SuggestKeywords(recentContext) }
    val keywordsNote = if (suggested.isNotBlank())
        "search_keywords=\"$suggested\""
    else "search_keywords بكلمات إنجليزية دقيقة تشتقها من وصف آرام"
    val redirect = "⛔ بوابة 1.62: ممنوع تنفيذ $toolName لملفات " +
        "مشروع تطبيق جديد قبل البحث الجاهز في نفس الدور. استدعِ " +
        "الآن build_android_app مع app_name وfeature (وصف آرام " +
        "حرفياً) وrepo_name إن سمّاه آرام و$keywordsNote؛ أو " +
        "app_build_custom إن عندك ملفات مخصصة جاهزة مع نفس " +
        "$keywordsNote. النظام يبحث أولاً عن 10 مستودعات مرخّصة " +
        "على الأقل بنفس الفكرة، يكيّف أفضلها بهويتنا ويوحّد " +
        "ملفاً جاهزاً من كل مانح مع رخصه ظاهرة، ثم يبني ويرفع " +
        "بنفسه. لا تكتب ملفات التطبيق بنفسك ولا تنشئ المستودع " +
        "يدوياً قبل ذلك، والرفع كوميت واحد مكتمل فقط لا ملفاً " +
        "ملفاً. إصلاح تطبيق موجود لا يُحجب بهذه البوابة."
    return Crow162GateDecision(true,
        "كتابة مشروع تطبيق جديد قبل البحث الجاهز", redirect)
}

// ------------------------------------------------------------------
// 3) ملف مانح واحد من كل مستودع: اختيار آمن وتكييف وتوحيد (نقي)
// ------------------------------------------------------------------

data class Crow162DonorSource(
    val candidate: Crow161Candidate,
    val licensePath: String, val licenseText: String,
    val files: Map<String, String>)

data class Crow162DonorPick(
    val candidate: Crow161Candidate,
    val originalPath: String, val targetPath: String,
    val content: String, val typeNames: List<String>,
    val licenseTargetPath: String, val licenseText: String)

data class Crow162Unified(
    val files: Map<String, String>,
    val donors: List<Crow162DonorPick>,
    val notice: String, val changes: List<String>,
    val requestedDonors: Int)

data class Crow162BaseLayout(
    val kind: String, val packageName: String,
    val sourceRoot: String, val modulePrefix: String,
    val libPrefix: String, val pubspecPackages: Set<String>,
    val baseImports: Set<String>)

/** Kind of model-supplied custom files, so the always-on search
 *  picks a base of the SAME stack instead of breaking the merge. */
fun crow162CustomKind(customFiles: Map<String, String>): String =
    when {
        customFiles.isEmpty() -> ""
        customFiles.keys.any {
            it.endsWith("pubspec.yaml") || it.endsWith(".dart") } ->
            "flutter"
        customFiles.keys.any {
            it.endsWith(".kt") || it.endsWith(".java") } -> "kotlin"
        else -> ""
    }

fun crow162BaseLayout(files: Map<String, String>): Crow162BaseLayout? {
    val pubspecPath = files.keys.firstOrNull {
        it == "pubspec.yaml" || it.endsWith("/pubspec.yaml") }
    if (pubspecPath != null) {
        val prefix = pubspecPath.removeSuffix("pubspec.yaml")
        val pub = files[pubspecPath].orEmpty()
        val pkgName = Regex("""(?m)^name:\s*(\S+)""")
            .find(pub)?.groupValues?.get(1).orEmpty()
        val deps = Regex("""(?m)^  ([a-z0-9_]+):""")
            .findAll(pub).map { it.groupValues[1] }.toSet()
        val imports = files.filterKeys { it.endsWith(".dart") }
            .values.flatMap { content ->
                Regex("""import\s+'([^']+)'""").findAll(content)
                    .map { it.groupValues[1] } }.toSet()
        return Crow162BaseLayout("flutter", pkgName, "",
            prefix.trimEnd('/'), prefix + "lib", deps, imports)
    }
    val sources = files.entries.filter {
        (it.key.endsWith(".kt") || it.key.endsWith(".java")) &&
            it.key.contains("src/main") &&
            Regex("""(?m)^package\s+[\w.]+""")
                .containsMatchIn(it.value) }
    if (sources.isEmpty()) return null
    val main = sources.firstOrNull {
        it.key.substringAfterLast('/').startsWith("MainActivity") }
        ?: sources.maxByOrNull { e ->
            sources.count {
                Regex("""(?m)^package\s+([\w.]+)""")
                    .find(it.value)?.groupValues?.get(1) ==
                    Regex("""(?m)^package\s+([\w.]+)""")
                        .find(e.value)?.groupValues?.get(1) } }
        ?: return null
    val pkg = Regex("""(?m)^package\s+([\w.]+)""")
        .find(main.value)?.groupValues?.get(1) ?: return null
    val dir = main.key.substringBeforeLast('/', "")
    val pkgPath = pkg.replace('.', '/')
    val root = when {
        dir.endsWith(pkgPath) ->
            dir.removeSuffix(pkgPath).trimEnd('/')
        dir.contains("src/main/java") ->
            dir.substringBefore("src/main/java") + "src/main/java"
        dir.contains("src/main/kotlin") ->
            dir.substringBefore("src/main/kotlin") +
                "src/main/kotlin"
        else -> dir
    }
    val module = root.substringBefore("src/main").trimEnd('/')
    val kind = if (files.keys.any { it.endsWith(".kt") } ||
        files.values.any {
            it.contains("org.jetbrains.kotlin") }) "kotlin"
        else "java"
    val imports = files.entries.filter {
        (it.key.endsWith(".kt") || it.key.endsWith(".java")) &&
            (module.isBlank() || it.key.startsWith("$module/") ||
                it.key == main.key) }
        .flatMap { e ->
            e.value.lineSequence()
                .map { it.trim() }
                .filter { it.startsWith("import ") }
                .map {
                    it.removePrefix("import ").trim()
                        .removePrefix("static ").trim()
                        .substringBefore(" as ").trim()
                        .removeSuffix(";").trim() } }
        .toSet()
    return Crow162BaseLayout(kind, pkg, root, module, "",
        emptySet(), imports)
}

private fun c162SecretIn(content: String): Boolean {
    if (content.contains("-----BEGIN") &&
        content.contains("PRIVATE KEY")) return true
    if (Regex("""\b(ghp_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|AKIA[A-Z0-9]{16}|sk-[A-Za-z0-9]{20,})\b""")
            .containsMatchIn(content)) return true
    val assigned = Regex(
        """(?i)(api[_-]?key|secret|token|password|passwd)\s*[:=]\s*["']([^"']{8,})["']""")
        .findAll(content)
    return assigned.any { m ->
        val v = m.groupValues[2].lowercase()
        !c162Has(v, "your_", "your-", "example", "placeholder",
            "xxxx", "changeme", "insert", "todo") }
}

private fun c162TypeDecls(path: String,
                          content: String): List<Pair<String, Boolean>> {
    // (type name, registerable from the registry)
    val out = mutableListOf<Pair<String, Boolean>>()
    if (path.endsWith(".dart")) {
        Regex("""(?m)^[ \t]*(?:abstract[ \t]+|sealed[ \t]+|final[ \t]+|base[ \t]+|interface[ \t]+)*(?:class|mixin|enum|extension|typedef)[ \t]+([A-Za-z_]\w*)""")
            .findAll(content).forEach { m ->
                val name = m.groupValues[1]
                out += name to !name.startsWith("_") }
        return out
    }
    Regex("""(?m)^[ \t]*((?:(?:public|private|internal|protected|open|final|abstract|sealed|data|value|inner|static)[ \t]+)*)(?:class|interface|object|enum[ \t]+class|annotation[ \t]+class|sealed[ \t]+(?:class|interface)|data[ \t]+class|enum(?![ \t]+class))[ \t]+([A-Za-z_]\w*)""")
        .findAll(content).forEach { m ->
            val modifiers = m.groupValues[1]
            val name = m.groupValues[2]
            val registerable = when {
                modifiers.contains("private") -> false
                path.endsWith(".java") ->
                    modifiers.contains("public")
                else -> true
            }
            out += name to registerable }
    return out
}

private fun c162HasDeclaration(path: String,
                               content: String): Boolean {
    if (c162TypeDecls(path, content).isNotEmpty()) return true
    return when {
        path.endsWith(".kt") -> Regex(
            """(?m)^[ \t]*(?:public[ \t]+|internal[ \t]+|private[ \t]+)?(?:suspend[ \t]+)?fun[ \t]+(?:<[^>]+>[ \t]*)?(?:[\w.]+\.)?[A-Za-z_]\w*[ \t]*\(""")
            .containsMatchIn(content)
        path.endsWith(".dart") -> Regex(
            """(?m)^[A-Za-z_][\w<>?,\[\] ]*[ \t]+[A-Za-z_]\w*[ \t]*\([^)]*\)[ \t]*(\{|=>)""")
            .containsMatchIn(content)
        else -> false
    }
}

/** Why a donor file is unsafe to unify, or null when it is a
 *  self-contained ready file that will not break the build:
 *  same stack as the base, only stdlib/Android/existing-dependency
 *  imports, no generated/resource/binding references, no secrets,
 *  no stubs. Pure. */
fun crow162DonorRejectReason(path: String, content: String,
                             layout: Crow162BaseLayout): String? {
    val p = path.lowercase()
    if (crow161ForbiddenPath(path)) return "مسار محظور"
    if (content.startsWith("base64:")) return "ثنائي لا نص"
    if (content.length < 120) return "صغير جداً"
    if (content.length > 45000) return "كبير جداً"
    if (p.contains("/test/") || p.contains("androidtest") ||
        p.contains("/generated/") || p.contains("/build/") ||
        p.endsWith(".g.dart") || p.endsWith("test.kt") ||
        p.endsWith("test.java") || p.endsWith("_test.dart"))
        return "اختبار أو مولّد"
    val extOk = when (layout.kind) {
        "flutter" -> p.endsWith(".dart") &&
            (p.startsWith("lib/") || p.contains("/lib/"))
        "kotlin" -> (p.endsWith(".kt") || p.endsWith(".java")) &&
            p.contains("src/main")
        else -> p.endsWith(".java") && p.contains("src/main")
    }
    if (!extOk) return "لا يطابق مكدس الأساس (${layout.kind})"
    if (c162SecretIn(content)) return "سر محتمل في الملف"
    if (c162Has(content, "TODO()", "NotImplementedError",
            "UnimplementedError", "throw UnsupportedOperation"))
        return "وظيفة غير منفذة"
    if (Regex("""(?m)^\s*part\s+of\s""").containsMatchIn(content) ||
        Regex("""(?m)^\s*part\s+'""").containsMatchIn(content))
        return "جزء من مكتبة Dart"
    if (c162Has(content, "BuildConfig", "databinding",
            "Class.forName", "System.loadLibrary",
            "external fun", "@Generated"))
        return "مرجع مولّد أو أصلي"
    if (Regex("""(?<![\w.])R\.(string|layout|id|drawable|color|dimen|style|mipmap|raw|menu|array|bool|integer|plurals|xml|anim|attr)\.""")
            .containsMatchIn(content))
        return "مرجع موارد R"
    if (content.contains("Experimental") &&
        !content.contains("@OptIn"))
        return "واجهة تجريبية بلا OptIn"
    if (layout.kind == "flutter") {
        val imports = Regex("""import\s+'([^']+)'""")
            .findAll(content).map { it.groupValues[1] }.toList()
        for (imp in imports) {
            val ok = when {
                imp.startsWith("dart:") -> imp.removePrefix("dart:")
                    .substringBefore('/') in setOf("async", "math",
                        "convert", "collection", "typed_data", "ui")
                imp.startsWith("package:flutter/") -> true
                imp.startsWith("package:") -> {
                    val dep = imp.removePrefix("package:")
                        .substringBefore('/')
                    dep != layout.packageName &&
                        dep in layout.pubspecPackages }
                else -> false
            }
            if (!ok) return "استيراد غير آمن: $imp"
        }
    } else {
        val imports = content.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("import ") }
            .map {
                it.removePrefix("import ").trim()
                    .removePrefix("static ").trim()
                    .substringBefore(" as ").trim()
                    .removeSuffix(";").trim() }
            .toList()
        for (imp in imports) {
            if (imp in layout.baseImports) continue
            val basePackage = imp.substringBeforeLast('.', "")
            val samePackageAsBase = layout.baseImports.any {
                it.substringBeforeLast('.', "") == basePackage &&
                    basePackage.isNotBlank() }
            val wildcardOfBase = imp.endsWith(".*") &&
                layout.baseImports.any {
                    it.startsWith(imp.removeSuffix("*")) }
            val stdlib = (imp.startsWith("java.") ||
                imp.startsWith("javax.") ||
                imp.startsWith("kotlin.") ||
                imp.startsWith("android.")) &&
                !imp.startsWith("android.support.") &&
                !imp.startsWith("android.databinding.")
            if (!stdlib && !samePackageAsBase && !wildcardOfBase)
                return "استيراد غير آمن: $imp"
        }
    }
    if (!c162HasDeclaration(path, content))
        return "بلا تعريف قابل للتوحيد"
    return null
}

private fun c162DonorFileScore(path: String, content: String,
                               keywords: String): Int {
    val tokens = crow161Tokens(keywords)
    val name = path.substringAfterLast('/').lowercase()
    val lower = content.lowercase()
    var score = 0
    for (token in tokens) {
        if (name.contains(token)) score += 15
        if (lower.contains(token)) score += 5
        if (path.lowercase().contains(token)) score += 5
    }
    if (c162Has(name, "util", "helper", "model", "data", "domain",
            "core", "common", "extension", "format", "parse",
            "convert", "calculator", "time", "date", "manager",
            "repository", "service")) score += 10
    if (c162Has(name, "activity", "fragment", "screen", "page",
            "widget", "view")) score -= 20
    score += when {
        content.length in 800..20000 -> 10
        content.length in 300..45000 -> 4
        else -> 0
    }
    return score
}

fun crow162LicenseTargetPath(candidate: Crow161Candidate): String {
    val slug = candidate.fullName.lowercase()
        .replace(Regex("[^a-z0-9._-]"), "-")
        .trim('-').ifBlank { "source" }
    return "licenses/$slug-LICENSE.txt"
}

private fun c162AdaptDonorContent(source: Crow162DonorSource,
                                  originalPath: String,
                                  content: String,
                                  layout: Crow162BaseLayout,
                                  donorIndex: Int): String {
    val c = source.candidate
    if (layout.kind == "flutter") {
        val header = "// ملف جاهز موحّد بواسطة الغراب من مشروع " +
            "مفتوح المصدر: ${c.htmlUrl}\n" +
            "// الرخصة: ${c.licenseSpdx} (نسختها في " +
            "${crow162LicenseTargetPath(c)})\n" +
            "// الملف الأصلي: $originalPath — عُدّل بترويسة " +
            "المصدر والربط في سجلّ المانحين فقط.\n"
        return header + content
    }
    val donorPackage = layout.packageName +
        ".crowdonors.donor$donorIndex"
    val header = "/*\n * ملف جاهز موحّد بواسطة الغراب من مشروع " +
        "مفتوح المصدر: ${c.htmlUrl}\n" +
        " * الرخصة: ${c.licenseSpdx} (نسختها في " +
        "${crow162LicenseTargetPath(c)})\n" +
        " * الملف الأصلي: $originalPath — عُدّل بتوحيد الحزمة " +
        "إلى $donorPackage وترويسة المصدر والربط في سجلّ " +
        "المانحين فقط.\n */\n"
    val packageRegex = Regex("""(?m)^package\s+[\w.]+\s*;?""")
    val semicolon = if (originalPath.endsWith(".java")) ";" else ""
    val adapted = if (packageRegex.containsMatchIn(content)) {
        packageRegex.replace(content,
            "package $donorPackage$semicolon")
    } else {
        val lines = content.lines().toMutableList()
        var insertAt = 0
        while (insertAt < lines.size &&
            (lines[insertAt].trim().startsWith("@file:") ||
                lines[insertAt].isBlank())) insertAt++
        lines.add(insertAt, "package $donorPackage$semicolon")
        lines.joinToString("\n")
    }
    return header + adapted
}

/** Pick the one best safe ready file from a donor repo and adapt
 *  it into our app. License gate first: no open SPDX license or
 *  no LICENSE file in the tree = no donor, ever. Pure. */
fun crow162PickDonor(source: Crow162DonorSource,
                     baseFiles: Map<String, String>,
                     keywords: String, donorIndex: Int):
        Crow162DonorPick? {
    val candidate = source.candidate
    if (!crow161LicenseAllowed(candidate.licenseSpdx)) return null
    if (candidate.archived) return null
    if (source.licensePath.isBlank() ||
        source.licenseText.isBlank()) return null
    val layout = crow162BaseLayout(baseFiles) ?: return null
    val safe = source.files.entries
        .filter {
            crow162DonorRejectReason(it.key, it.value, layout) ==
                null }
        .sortedByDescending {
            c162DonorFileScore(it.key, it.value, keywords) }
    val chosen = safe.firstOrNull() ?: return null
    val fileName = chosen.key.substringAfterLast('/')
    var target = if (layout.kind == "flutter")
        "${layout.libPrefix}/crow_donors/donor$donorIndex/$fileName"
    else layout.sourceRoot + "/" +
        layout.packageName.replace('.', '/') +
        "/crowdonors/donor$donorIndex/$fileName"
    if (target in baseFiles) {
        val dot = fileName.lastIndexOf('.')
        val renamed = if (dot > 0)
            fileName.substring(0, dot) + "CrowDonor$donorIndex" +
                fileName.substring(dot)
        else fileName + "CrowDonor$donorIndex"
        target = target.substringBeforeLast('/') + "/" + renamed
    }
    val types = c162TypeDecls(chosen.key, chosen.value)
        .filter { it.second }.map { it.first }.distinct()
    return Crow162DonorPick(
        candidate = candidate,
        originalPath = chosen.key,
        targetPath = target,
        content = c162AdaptDonorContent(source, chosen.key,
            chosen.value, layout, donorIndex),
        typeNames = types,
        licenseTargetPath = crow162LicenseTargetPath(candidate),
        licenseText = source.licenseText)
}

private fun c162EscapeString(s: String): String = s
    .replace("\\", "\\\\").replace("\"", "\\\"")
    .replace("\n", " ")

private fun c162Registry(layout: Crow162BaseLayout,
                         picks: List<Crow162DonorPick>,
                         baseFiles: Map<String, String>):
        Pair<String, String>? {
    if (picks.isEmpty()) return null
    val sources = picks.map {
        "${it.candidate.fullName} (${it.candidate.licenseSpdx}) " +
            "— ${it.originalPath} ← ${it.targetPath}" }
    if (layout.kind == "flutter") {
        var path = "${layout.libPrefix}/crow_donors/" +
            "crow_donor_registry.dart"
        if (path in baseFiles) path =
            "${layout.libPrefix}/crow_donors/" +
                "crow_donor_registry162.dart"
        val imports = picks.mapIndexed { i, pick ->
            val rel = pick.targetPath
                .substringAfter("/crow_donors/")
            "import '$rel' as crow_donor_${i + 1};" }
            .joinToString("\n")
        val types = picks.flatMapIndexed { i, pick ->
            pick.typeNames.map { "crow_donor_${i + 1}.$it" } }
        val content = "// سجلّ مانحي الغراب: ملفات جاهزة من " +
            "مشاريع مرخّصة موحّدة داخل التطبيق.\n" +
            imports + "\n\n" +
            "const List<Type> crowDonorTypes = <Type>[" +
            types.joinToString(", ") + "];\n" +
            "const List<String> crowDonorSources = <String>[" +
            sources.joinToString(", ") {
                "\"${c162EscapeString(it)}\"" } + "];\n"
        return path to content
    }
    val baseDir = layout.sourceRoot + "/" +
        layout.packageName.replace('.', '/')
    if (layout.kind == "java") {
        var name = "CrowDonorRegistry"
        if ("$baseDir/$name.java" in baseFiles) name += "162"
        val types = picks.flatMapIndexed { i, pick ->
            pick.typeNames.map {
                "${layout.packageName}.crowdonors.donor${i + 1}" +
                    ".$it.class" } }
        val content = "package ${layout.packageName};\n\n" +
            "/** سجلّ مانحي الغراب: ملفات جاهزة من مشاريع " +
            "مرخّصة موحّدة داخل التطبيق. */\n" +
            "public final class $name {\n" +
            "    public static final Class<?>[] DONOR_TYPES = {" +
            types.joinToString(", ") + "};\n" +
            "    public static final String[] DONOR_SOURCES = {" +
            sources.joinToString(", ") {
                "\"${c162EscapeString(it)}\"" } + "};\n" +
            "    private $name() {}\n}\n"
        return "$baseDir/$name.java" to content
    }
    var name = "CrowDonorRegistry"
    if ("$baseDir/$name.kt" in baseFiles) name += "162"
    val types = picks.flatMapIndexed { i, pick ->
        pick.typeNames.map {
            "${layout.packageName}.crowdonors.donor${i + 1}" +
                ".$it::class.java" } }
    val typesExpr = if (types.isEmpty()) "emptyList()"
        else "listOf(\n        " +
            types.joinToString(",\n        ") + ")"
    val content = "package ${layout.packageName}\n\n" +
        "/** سجلّ مانحي الغراب: ملفات جاهزة من مشاريع مرخّصة " +
        "موحّدة داخل التطبيق. */\n" +
        "object $name {\n" +
        "    val donorTypes: List<Class<*>> = $typesExpr\n" +
        "    val donorSources: List<String> = listOf(\n        " +
        sources.joinToString(",\n        ") {
            "\"${c162EscapeString(it)}\"" } + ")\n}\n"
    return "$baseDir/$name.kt" to content
}

/** Visible attribution for every source, honest donor count. Pure. */
fun crow162Notice(appName: String, base: Crow161Adapted,
                  picks: List<Crow162DonorPick>,
                  requestedDonors: Int,
                  baseLicenseTargetPath: String,
                  includeDonorGoal: Boolean = true,
                  note: String = ""): String {
    val b = base.candidate
    val sb = StringBuilder()
    sb.append("# $appName\n\n")
    sb.append("تطبيق بهوية عربية فخمة صُنع لآرام أويال، " +
        "مبني على مشاريع مفتوحة المصدر مرخّصة. كل المصادر " +
        "والرخص ظاهرة هنا ولا تُخفى أبداً.\n\n")
    sb.append("## الأساس\n\n")
    sb.append("- المصدر الأصلي: ${b.htmlUrl}\n")
    sb.append("- الرخصة: ${b.licenseSpdx} (ملف الرخصة الأصلي " +
        "في المشروع كما هو، ونسخة في `$baseLicenseTargetPath`)\n")
    sb.append("- التعديلات: تعريب الاسم ودعم RTL، أيقونة " +
        "جديدة، حزمة تطبيق جديدة، وworkflow بناء. وظائف " +
        "المشروع الأصلي وكوده كما هي.\n")
    if (includeDonorGoal) {
        sb.append("\n## المانحون (${picks.size} من " +
            "$requestedDonors)\n\n")
        if (picks.size < requestedDonors)
            sb.append("لم أجد $requestedDonors مانحين مرخّصين " +
                "مناسبين بنفس الفكرة وملف آمن للتوحيد؛ العدد " +
                "الحقيقي ${picks.size} ولم أختلق مصادر.\n\n")
        if (picks.isEmpty())
            sb.append("- لا مانحين في هذه النسخة.\n")
        picks.forEachIndexed { i, pick ->
            val c = pick.candidate
            sb.append("${i + 1}. ${c.htmlUrl} — رخصة " +
                "${c.licenseSpdx} (نسختها في " +
                "`${pick.licenseTargetPath}`) — ملف جاهز " +
                "`${pick.originalPath}` عُدّل ووُحّد في " +
                "`${pick.targetPath}` (حزمة موحدة وترويسة " +
                "مصدر وربط في سجلّ المانحين).\n")
        }
    }
    if (note.isNotBlank()) sb.append("\n$note\n")
    return sb.toString()
}

/** Paths model custom files must never overwrite after the
 *  search: attribution, license copies, unified donor files. */
fun crow162ProtectedPaths(files: Map<String, String>): Set<String> =
    files.keys.filter {
        it == "CROW_NOTICE.md" || it.startsWith("licenses/") ||
            it.contains("/crowdonors/") ||
            it.contains("/crow_donors/") ||
            it.substringAfterLast('/')
                .startsWith("CrowDonorRegistry") }
        .toSet()

/** Unify one ready file from each licensed donor repo into the
 *  adapted base, copy every license, rewrite the notice with
 *  the honest count. Pure. */
fun crow162UnifyDonors(base: Crow161Adapted,
                       donors: List<Crow162DonorSource>,
                       appName: String, keywords: String,
                       requestedDonors: Int = 10): Crow162Unified {
    val files = LinkedHashMap(base.files)
    val picks = mutableListOf<Crow162DonorPick>()
    val seen = mutableSetOf(base.candidate.fullName.lowercase())
    for (donor in donors) {
        if (picks.size >= requestedDonors) break
        val key = donor.candidate.fullName.lowercase()
        if (key in seen) continue
        val pick = crow162PickDonor(donor, base.files, keywords,
            picks.size + 1) ?: continue
        seen += key
        var licenseTarget = pick.licenseTargetPath
        if (licenseTarget in files &&
            files[licenseTarget] != pick.licenseText)
            licenseTarget = licenseTarget.removeSuffix(".txt") +
                "-${picks.size + 1}.txt"
        val finalPick = pick.copy(licenseTargetPath = licenseTarget)
        picks += finalPick
        files[finalPick.targetPath] = finalPick.content
        files[licenseTarget] = finalPick.licenseText
    }
    val baseLicensePath = base.files.keys.firstOrNull {
        val n = it.substringAfterLast('/').lowercase()
        n == "license" || n.startsWith("license.") ||
            n == "licence" || n.startsWith("licence.") ||
            n == "copying" || n.startsWith("copying.") }
    val baseLicenseTarget =
        crow162LicenseTargetPath(base.candidate)
    if (baseLicensePath != null)
        files[baseLicenseTarget] = base.files[baseLicensePath] ?: ""
    val layout = crow162BaseLayout(base.files)
    if (layout != null) c162Registry(layout, picks, base.files)
        ?.let { (path, content) ->
            files[path] = content
            // Dart files that nothing imports are not compiled
            // into the app at all, so link the donor registry
            // from the base entrypoint itself (import + a const
            // reference). Native sources compile from the tree.
            if (layout.kind == "flutter" && picks.isNotEmpty()) {
                val mainPath = "${layout.libPrefix}/main.dart"
                val main = files[mainPath]
                if (main != null &&
                    !main.contains("crow_donor_registry") &&
                    !Regex("""(?m)^part\s""")
                        .containsMatchIn(main)) {
                    val rel = path.removePrefix(
                        layout.libPrefix + "/")
                    val lines = main.lines().toMutableList()
                    var insertAt = 0
                    while (insertAt < lines.size &&
                        (lines[insertAt].trim()
                            .startsWith("library ") ||
                            lines[insertAt].trim()
                                .startsWith("import ") ||
                            lines[insertAt].trim()
                                .startsWith("export ") ||
                            lines[insertAt].isBlank()))
                        insertAt++
                    lines.add(insertAt,
                        "import '$rel';")
                    lines.add(insertAt + 1,
                        "const crowDonorRegistryTouch = " +
                            "crowDonorTypes;")
                    files[mainPath] = lines.joinToString("\n")
                }
            }
        }
    val notice = crow162Notice(appName, base, picks,
        requestedDonors, baseLicenseTarget)
    files["CROW_NOTICE.md"] = notice
    val changes = mutableListOf(
        "جمعت ${picks.size} مانحاً مرخّصاً من هدف " +
            "$requestedDonors (العدد الحقيقي، بلا اختلاق)")
    picks.forEach { pick ->
        changes += "مانح ${pick.candidate.fullName} " +
            "(${pick.candidate.licenseSpdx}): " +
            "${pick.originalPath} ← ${pick.targetPath}" }
    changes += "نسخ رخص كل المصادر في licenses/ وإشعار " +
        "CROW_NOTICE.md يسردها كلها"
    return Crow162Unified(files, picks, notice, changes,
        requestedDonors)
}

// ------------------------------------------------------------------
// 4) بحث موسّع وتنزيل مانحين (التنفيذ الفعلي)
// ------------------------------------------------------------------

private fun c162LicenseEntry(files: Map<String, String>):
        Pair<String, String>? {
    val path = files.keys.firstOrNull {
        val n = it.substringAfterLast('/').lowercase()
        (n == "license" || n.startsWith("license.") ||
            n == "licence" || n.startsWith("licence.") ||
            n == "copying" || n.startsWith("copying.")) &&
            !files[it].orEmpty().startsWith("base64:") }
        ?: return null
    return path to files[path].orEmpty()
}

/** Donor bundle from an already-extracted repo tree. Pure. */
fun crow162DonorSourceFromFiles(candidate: Crow161Candidate,
                                files: Map<String, String>):
        Crow162DonorSource? {
    val license = c162LicenseEntry(files) ?: return null
    val sources = files.filterKeys { path ->
        val p = path.lowercase()
        (p.endsWith(".kt") || p.endsWith(".java") ||
            p.endsWith(".dart")) &&
            (p.contains("src/main") || p.startsWith("lib/") ||
                p.contains("/lib/")) &&
            !crow161ForbiddenPath(path) }
        .filterValues { !it.startsWith("base64:") }
    if (sources.isEmpty()) return null
    return Crow162DonorSource(candidate, license.first,
        license.second, sources)
}

private fun c162ReadBounded(zin: ZipInputStream,
                            limit: Int): ByteArray? {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val read = zin.read(buffer)
        if (read < 0) break
        if (out.size() + read > limit) return null
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}

/** Stream a donor zipball keeping only its LICENSE and bounded
 *  candidate source files — never secrets, never the whole repo
 *  in memory. Null when no license file is in the tree. */
fun crow162ExtractDonorZipball(data: ByteArray,
                               candidate: Crow161Candidate):
        Crow162DonorSource? {
    var licensePath = ""
    var licenseText = ""
    val sources = LinkedHashMap<String, String>()
    var totalKept = 0L
    var scanned = 0
    try {
        ZipInputStream(ByteArrayInputStream(data)).use { zin ->
            var entry = zin.nextEntry
            while (entry != null && scanned < 6000) {
                scanned++
                val raw = entry.name.replace('\\', '/')
                val path = raw.substringAfter('/', "")
                val name = path.substringAfterLast('/').lowercase()
                val isLicense = name == "license" ||
                    name.startsWith("license.") ||
                    name == "licence" || name.startsWith("licence.") ||
                    name == "copying" || name.startsWith("copying.")
                val p = path.lowercase()
                val isSource = (p.endsWith(".kt") ||
                    p.endsWith(".java") || p.endsWith(".dart")) &&
                    (p.contains("src/main") || p.startsWith("lib/") ||
                        p.contains("/lib/"))
                if (!entry.isDirectory && path.isNotBlank() &&
                    !crow161ForbiddenPath(path) &&
                    githubSafePath(path) != null &&
                    (isLicense || (isSource &&
                        sources.size < 250 &&
                        totalKept < 8L * 1024 * 1024))) {
                    val bytes = c162ReadBounded(zin,
                        if (isLicense) 200_000 else 60_000)
                    if (bytes != null &&
                        bytes.none { it == 0.toByte() }) {
                        val text = String(bytes, Charsets.UTF_8)
                        if (isLicense && licenseText.isBlank()) {
                            licensePath = path
                            licenseText = text
                        } else if (isSource) {
                            sources[path] = text
                            totalKept += bytes.size
                        }
                    }
                }
                zin.closeEntry(); entry = zin.nextEntry
            }
        }
    } catch (e: Throwable) { return null }
    if (licenseText.isBlank() || sources.isEmpty()) return null
    return Crow162DonorSource(candidate, licensePath, licenseText,
        sources)
}


/** 1.98: resolve a candidate GitHub metadata could not
 *  licence-classify by reading its real LICENSE file (and an
 *  explicit README claim). Null = still unlicensed, reference
 *  only, never copied. Pure. */
fun crow162ResolveLicense(candidate: Crow161Candidate,
                          files: Map<String, String>):
        Crow161Candidate? {
    if (crow161LicenseAllowed(candidate.licenseSpdx))
        return candidate
    val license = c162LicenseEntry(files) ?: return null
    val readme = files.entries.firstOrNull {
        it.key.substringAfterLast('/').lowercase()
            .startsWith("readme") &&
            !it.value.startsWith("base64:") }?.value.orEmpty()
    val spdx = crow198DetectLicenseSpdx(license.second, readme)
    if (!crow161LicenseAllowed(spdx)) return null
    return candidate.copy(licenseSpdx = spdx)
}

/** Search wide, adapt the best licensed base with our identity,
 *  then gather up to 10 licensed donor repos of the same idea
 *  and unify one ready file from each. Null = no suitable
 *  licensed base (caller falls back to the pinned template,
 *  with the honest counts logged). The search ALWAYS runs when
 *  keywords can be derived — custom files never skip it. */
suspend fun crow162FindAdaptAndUnify(store: CrowStore,
                                     feature: String,
                                     appName: String,
                                     repoName: String,
                                     englishKeywords: String,
                                     customKind: String = ""):
        Crow198SearchOutcome {
    val keywords = englishKeywords.ifBlank {
        crow162SuggestKeywords(feature) }.ifBlank {
        crow161Tokens(feature).joinToString(" ") }
    if (keywords.isBlank()) {
        LiveWork.log("بحث تطبيق جاهز مفتوح المصدر",
            "لا كلمات بحث قابلة للاشتقاق من الطلب — بناء من " +
                "القالب المثبت", "step")
        return Crow198SearchOutcome(null, 0, 0, 0, "",
            emptyList())
    }
    val token = store.secrets.get("github_token")
    val headers = mutableMapOf(
        "Accept" to "application/vnd.github+json",
        "X-GitHub-Api-Version" to "2022-11-28")
    if (token.isNotBlank())
        headers["Authorization"] = "Bearer $token"
    val queries = crow198SearchQueries(keywords, feature)
    val found = LinkedHashMap<String, Crow161Candidate>()
    for ((index, q) in queries.withIndex()) {
        val enc = java.net.URLEncoder.encode(q, "UTF-8")
        val sort = if (index == queries.lastIndex) "updated"
            else "stars"
        val (code, body) = Http.request(
            "https://api.github.com/search/repositories?q=$enc" +
                "&sort=$sort&order=desc&per_page=100",
            headers = headers, timeoutMs = 30000)
        if (code == 403 || code == 429) {
            // 1.99.55: rate limit is NOT documented
            // exhaustion — checkpoint/resume, never a false
            // «لا نتائج» template fallback.
            if (found.isEmpty()) throw java.io.IOException(
                "Unable to resolve host api.github.com " +
                "rate limit HTTP $code")
            break
        }
        if (code != 200) continue
        val items = JSONObject(body).optJSONArray("items")
            ?: continue
        for (i in 0 until items.length()) {
            val c = crow161CandidateFromJson(items.getJSONObject(i))
            if (c.fullName.isNotBlank()) found[c.fullName] = c
        }
        val scoredSoFar = found.values.count {
            crow161Score(it, keywords) >= 0 }
        if (scoredSoFar >= 80) break
    }
    val ranked = found.values
        .map { it to crow161Score(it, keywords) }
        .filter { it.second >= 0 }
        .sortedByDescending { it.second }
        .map { it.first }
    LiveWork.log("بحث تطبيق جاهز مفتوح المصدر",
        "بحثت بـ${queries.size} استعلامات عن «$keywords»: " +
            "${found.size} نتيجة، منها ${ranked.size} مرخّصة " +
            "مناسبة بنفس الفكرة (هدف 10 مانحين + أساس)", "step")
    // 1.98: unlicensed public repos are idea/design reference
    // only; NOASSERTION candidates get their real LICENSE read.
    val references = crow198ReferenceCandidates(
        found.values.toList(), keywords)
    val referenceBrief = crow198ReferenceBrief(references)
    val maybeLicensed = found.values.filter {
        crow198MaybeLicensed(it) &&
            crow198ReferenceCandidates(listOf(it), keywords)
                .isNotEmpty() }
        .sortedByDescending { it.stars }.take(8)
    if (ranked.isEmpty() && maybeLicensed.isEmpty()) {
        val outcome = Crow198SearchOutcome(null, queries.size,
            found.size, 0, referenceBrief, references)
        LiveWork.log("بحث تطبيق جاهز مفتوح المصدر",
            "لا مشروع مرخّص مناسب لـ«$keywords» بعد " +
                crow198ExhaustionText(outcome) +
                " — بناء من القالب المثبت بلا اختلاق مصادر",
            "step")
        return outcome
    }
    fun kindMatches(c: Crow161Candidate): Boolean = when {
        customKind == "flutter" ->
            c.language.equals("Dart", true) ||
                c.topics.any { it.contains("flutter") }
        customKind == "kotlin" ->
            !c.language.equals("Dart", true)
        else -> true
    }
    var base: Crow161Adapted? = null
    val donorCache = mutableMapOf<String, Crow162DonorSource>()
    for (rawCandidate in (ranked + maybeLicensed)
            .filter { kindMatches(it) }.take(10)) {
        var candidate = rawCandidate
        LiveWork.log("وجدت تطبيقاً جاهزاً مفتوح المصدر",
            "${candidate.fullName} ★${candidate.stars} رخصة " +
                "${candidate.licenseSpdx} — أفحص ملفاته", "step")
        val (code, data) = Http.bytesAuth(
            "https://api.github.com/repos/${candidate.fullName}" +
                "/zipball/${candidate.defaultBranch}",
            headers, timeoutMs = 180000)
        if (code !in 200..299 || data.size < 1000) continue
        val extracted = crow161ExtractZipball(data) ?: continue
        candidate = crow162ResolveLicense(candidate, extracted)
            ?: continue
        crow162DonorSourceFromFiles(candidate, extracted)
            ?.let { donorCache[candidate.fullName] = it }
        val adapted = crow161Adapt(candidate, extracted,
            appName, repoName) ?: continue
        val adaptedKind = if (adapted.files
                .containsKey("pubspec.yaml")) "flutter"
            else "kotlin"
        if (customKind.isNotBlank() &&
            adaptedKind != customKind) continue
        base = adapted
        break
    }
    val chosenBase = base ?: run {
        val outcome = Crow198SearchOutcome(null, queries.size,
            found.size, ranked.size, referenceBrief, references)
        LiveWork.log("بحث تطبيق جاهز مفتوح المصدر",
            "المرشحون (${ranked.size} مرخّصاً + " +
                "${maybeLicensed.size} بفحص رخصة) لم يكونوا " +
                "مشاريع أندرويد قابلة للنسخ كأساس بعد " +
                crow198ExhaustionText(outcome) +
                " — بناء من القالب المثبت، بلا اختلاق مصادر",
            "step")
        return outcome
    }
    LiveWork.log("كيّفت التطبيق بهويتنا",
        chosenBase.changes.joinToString("؛ "), "step")
    // Gather donors: one safe ready file from each other licensed
    // repo of the same idea, until 10 or candidates run out.
    val donorSources = mutableListOf<Crow162DonorSource>()
    var attempts = 0
    for (rawDonor in ranked + maybeLicensed) {
        var candidate = rawDonor
        if (donorSources.size >= 10 || attempts >= CROW186_DONOR_ATTEMPTS) break
        if (candidate.fullName == chosenBase.candidate.fullName)
            continue
        if (candidate.sizeKb > 60_000) continue
        attempts++
        val source = donorCache[candidate.fullName] ?: run {
            val (code, data) = Http.bytesAuth(
                "https://api.github.com/repos/" +
                    "${candidate.fullName}/zipball/" +
                    candidate.defaultBranch,
                headers, timeoutMs = 90000)
            if (code !in 200..299 || data.size < 1000) null
            else crow162ExtractDonorZipball(data, candidate)
        } ?: continue
        candidate = crow162ResolveLicense(candidate,
            mapOf(source.licensePath to source.licenseText))
            ?: continue
        val resolvedSource = source.copy(candidate = candidate)
        val pick = crow162PickDonor(resolvedSource,
            chosenBase.files,
            keywords, donorSources.size + 1) ?: continue
        donorSources += resolvedSource
        LiveWork.log("مانح مرخّص ${donorSources.size}/10",
            "${candidate.fullName} رخصة " +
                "${candidate.licenseSpdx} — ملف جاهز " +
                "${pick.originalPath} يُوحّد في ${pick.targetPath}",
            "step")
    }
    val unified = crow162UnifyDonors(chosenBase, donorSources,
        appName, keywords, requestedDonors = 10)
    if (unified.donors.size < 10)
        LiveWork.log("جمع المانحين المرخّصين",
            "العدد الحقيقي ${unified.donors.size} من 10 " +
                "مانحين مرخّصين مناسبين بملف آمن للتوحيد " +
                "(محاولات $attempts) — لم أختلق مصادر، " +
                "والعدد مذكور في CROW_NOTICE.md", "step")
    else
        LiveWork.log("جمع المانحين المرخّصين",
            "اكتمل 10 مانحين مرخّصين + الأساس " +
                chosenBase.candidate.fullName, "step")
    // Fallback originals: untouched base files plus a base-only
    // notice and license copy, so a failed unified build falls
    // back honestly without claiming donors are included.
    val original = LinkedHashMap(chosenBase.originalFiles)
    val baseLicenseTarget =
        crow162LicenseTargetPath(chosenBase.candidate)
    unified.files[baseLicenseTarget]?.let {
        original[baseLicenseTarget] = it }
    original["CROW_NOTICE.md"] = crow162Notice(appName,
        chosenBase, emptyList(), 10, baseLicenseTarget,
        includeDonorGoal = false,
        note = "هذه نسخة الرجوع لملفات الأساس الأصلية بعد " +
            "تعثّر بناء النسخة الموحدة؛ المانحون غير مضمّنين " +
            "في هذه النسخة.")
    return Crow198SearchOutcome(
        Crow161Adapted(chosenBase.candidate, unified.files,
            original, chosenBase.changes + unified.changes),
        queries.size, found.size, ranked.size,
        referenceBrief, references)
}
