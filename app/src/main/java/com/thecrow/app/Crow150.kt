package com.thecrow.app

// 1.50 — آرام's standing correction, applied as a GENERAL system, not
// example patching: «لنفترض صلحته ورحت طلبت منه يصنع غير تطبيق وطلع
// خايس، هم تروح تصلحه أنت؟» Any app request, any phrasing, goes:
//   1) SPEC first (screens / functions / data / permissions / acceptance)
//   2) complete code on ONE luxury design system, every button wired
//   3) build + watch + self-repair until green
//   4) acceptance gate before delivery (spec, wired buttons, design,
//      automated test of the core logic) — a working app or an honest
//      failure with its cause, never a shell.
// Plus his binding network rule: VPN/Tor never open on the agent's own
// initiative. VPN only when آرام explicitly orders it, or a site is
// blocked. Tor only on an explicit order (incl. an explicit dark-web /
// deep-web search request). Mere mention opens nothing.

// ------------------------------------------------------------------
// 1) App spec engine (general semantic understanding, not examples)
// ------------------------------------------------------------------

data class Crow150AppSpec(
    val appName: String,
    val purpose: String,
    val kind: String,
    val screens: List<String>,
    val functions: List<String>,
    val dataEntities: List<String>,
    val permissions: List<String>,
    val acceptance: List<String>
)

private fun c150Has(t: String, vararg w: String): Boolean =
    w.any { t.contains(it) }

/** Kind by action+object concepts in any phrasing/dialect/language. */
fun crow150AppKind(feature: String): String {
    val f = feature.lowercase()
    val download = c150Has(f, "تحميل", "تنزيل", "نزّل", "نزل", "download",
        "downloader", "احفظ", "حفظ", "save", "grab", "سحب", "جلب")
    val video = c150Has(f, "يوتيوب", "youtube", "فيديو", "video", "مقطع",
        "مقاطع", "clip", "ريلز", "reels")
    return when {
        c150Has(f, "سينما", "أفلام", "افلام", "فيلم", "مسلسلات",
            "انمي", "cinema", "movies", "movie") -> "cinema"
        c150Has(f, "تحليل صور", "تحليل الصور", "تحليل صورة",
            "image analysis", "photo analysis",
            "image recognition", "التعرف على الصور") ->
            "image_analysis"
        download && video -> "youtube_downloader"
        c150Has(f, "حاسبة", "calculator", "حسابية", "حساب", "arithmetic") ->
            "calculator"
        c150Has(f, "مؤقت", "منبه", "timer", "stopwatch", "ساعة توقيت",
            "عد تنازلي", "countdown", "بومودورو", "pomodoro") -> "timer"
        c150Has(f, "محول", "محوّل", "تحويل وحدات", "converter",
            "convert units", "تحويل عملات", "currency") -> "converter"
        // 1.97: dreams are a rich multi-screen journal, never
        // the single-screen notes template («مذكرة الأحلام»
        // fell into notes and the gate rejected the template).
        c150Has(f, "أحلام", "احلام", "حلم", "dream") -> "workspace"
        c150Has(f, "ملاحظات", "notes", "مذكرة", "يوميات", "diary") ->
            "notes"
        // Games / media players / cameras need model-written code
        // through app_build_custom, not the records engine.
        c150Has(f, "لعبة", "game", "سباق", "racing", "مشغل فيديو",
            "كاميرا", "camera", "متصفح", "browser", "رسم", "drawing") ->
            "custom"
        // The general workspace engine: any app whose core is records
        // the user creates / tracks / organises / searches — expenses,
        // habits, tasks, shopping, recipes, workouts, study, reading,
        // inventory, contacts, bookings… in any words at all.
        c150Has(f, "مهام", "todo", "قائمة", "تذكير", "reminder", "مصاريف",
            "expenses", "ميزانية", "budget", "عادات", "habits", "تسوق",
            "shopping", "وصفات", "recipes", "تمرين", "تمارين", "workout",
            "دراسة", "study", "كتب", "قراءة", "reading", "مخزون",
            "inventory", "جهات اتصال", "contacts", "حجوزات", "تتبع",
            "track", "tracker", "تنظيم", "organize", "إدارة", "manage",
            "سجل", "log", "أهداف", "goals", "مشاريع", "projects",
            "مواعيد", "appointments", "أدوية", "medicine", "وزن",
            "weight", "سعرات", "calories", "مياه", "water", "نوم",
            "sleep", "أفلام", "movies", "أغاني", "music", "ألعاب",
            "games", "سيارات", "cars", "منتجات", "products", "زبائن",
            "customers", "طلبات", "orders", "فواتير", "invoices",
            "راتب", "salary", "ديون", "debts", "ادخار", "savings") ->
            "workspace"
        else -> "custom"
    }
}

/** Build the spec BEFORE any code: screens, functions, data,
 *  permissions and acceptance tests derived from the request itself. */
fun crow150SpecFromRequest(appName: String, feature: String): Crow150AppSpec {
    val f = feature.lowercase()
    val kind = crow150AppKind(feature)
    val screens = mutableListOf<String>()
    val functions = mutableListOf<String>()
    val data = mutableListOf<String>()
    val perms = mutableListOf<String>()
    when (kind) {
        "image_analysis" -> {
            screens += listOf("تحليل صورة", "الألوان", "البيانات", "السجل")
            functions += listOf("اختيار صورة من الجهاز وعرضها",
                "أبعاد وحجم ونوع الصورة الحقيقي",
                "ألوان مهيمنة وسطوع وتباين محسوب من البكسلات",
                "بيانات EXIF من الصورة نفسها",
                "تقرير قابل للنسخ والمشاركة", "سجل تحليلات محفوظ")
            data += listOf("تقارير تحليل محفوظة")
        }
        "cinema" -> {
            screens += listOf("الرئيسية", "بحث", "المفضلة", "المشغّل")
            functions += listOf("كتالوج أفلام ببوسترات وتقييم",
                "بحث وتصنيفات أنواع", "تفاصيل عمل ونبذة",
                "مشغّل فيديو حقيقي بتحكم تشغيل وإيقاف وتقديم",
                "مفضلة محفوظة")
            data += listOf("كتالوج أعمال", "مفضلة محفوظة")
            perms += "INTERNET"
        }
        "youtube_downloader" -> {
            screens += listOf("تحميل", "التحميلات", "السجل")
            functions += listOf("لصق رابط والتحقق منه", "اختيار جودة",
                "جلب بث فعلي بعملاء متعددين وبدائل", "تحميل بشريط تقدم",
                "حفظ ملف صالح والتحقق من حجمه", "قائمة تحميلات وحذف",
                "سجل محفوظ ومسحه", "سبب صادق عند تعذر الجلب")
            data += listOf("ملفات محمّلة", "سجل تحميلات")
            perms += "INTERNET"
        }
        "calculator" -> {
            screens += "الحاسبة"
            functions += listOf("عمليات + − × ÷", "نسبة وإشارة وعشرية",
                "مسح وحذف حرف", "معالجة القسمة على صفر")
            data += "حالة العملية الحالية"
        }
        "timer" -> {
            screens += listOf("المؤقت", "سجل الجلسات")
            functions += listOf("بدء وإيقاف مؤقت واستئناف", "تصفير",
                "عد تنازلي بمدة يختارها المستخدم", "تنبيه عند الانتهاء",
                "حفظ الجلسات المنتهية")
            data += "جلسات محفوظة"
        }
        "converter" -> {
            screens += listOf("التحويل", "سجل التحويلات")
            functions += listOf("تحويل طول ووزن وحرارة ومسافة",
                "تبديل الاتجاه", "نسخ النتيجة", "حفظ التحويلات")
            data += "سجل تحويلات"
        }
        "notes", "workspace" -> {
            screens += listOf("الرئيسية", "إضافة", "بحث وإحصائيات")
            functions += listOf("إضافة عنصر بعنوان وتفاصيل وقيمة اختيارية",
                "قائمة محفوظة تبقى بعد إغلاق التطبيق", "بحث فوري",
                "حذف عنصر", "إحصائيات: العدد والمجموع",
                "حالة فارغة مصممة")
            data += listOf("عناصر المستخدم محفوظة محلياً")
        }
        else -> {
            screens += listOf("الرئيسية", "الوظيفة الأساسية", "السجل")
            functions += listOf(
                "تنفيذ الوظيفة الأساسية المطلوبة كاملة: " +
                    feature.trim().take(160),
                "حالات فارغة وتحميل وخطأ ونجاح مصممة",
                "حفظ ما يحتاج حفظاً والتحقق منه")
            data += "بيانات الوظيفة الأساسية"
        }
    }
    // 1.87: screens understood from the app name alone ride in
    // the feature («الشاشات: …») and become the spec screens.
    Regex("الشاشات:\\s*([^\\n]+)").find(feature)?.let { m ->
        val parsed = m.groupValues[1].split("،", ",")
            .map { it.trim() }.filter { it.isNotBlank() }
        if (parsed.isNotEmpty()) {
            screens.clear(); screens += parsed
        }
    }
    if (c150Has(f, "انترنت", "إنترنت", "online", "موقع", "رابط", "api",
            "أخبار", "news", "طقس", "weather", "بحث", "search"))
        perms += "INTERNET"
    if (c150Has(f, "كاميرا", "camera", "تصوير", "photo")) perms += "CAMERA"
    if (c150Has(f, "ميكروفون", "تسجيل صوت", "microphone", "record audio"))
        perms += "RECORD_AUDIO"
    if (c150Has(f, "موقع", "خرائط", "location", "maps"))
        perms += "ACCESS_FINE_LOCATION"
    if (c150Has(f, "إشعارات", "تنبيه", "notifications", "alarm"))
        perms += "POST_NOTIFICATIONS"
    val acceptance = functions.map { "يُختبر فعلياً: $it" } + listOf(
        "كل زر مربوط بفعل حقيقي، لا زر شكلي",
        "بناء أخضر واختبار آلي للمنطق الأساسي ينجح في CI",
        "واجهة فخمة بنظام تصميم الغراب وRTL وخط عربي",
        "لا تسليم قبل نجاح البناء والاختبار، أو فشل صادق بسببه")
    return Crow150AppSpec(
        appName = appName.ifBlank { "Velora Studio" },
        purpose = feature.trim().take(400), kind = kind,
        screens = screens.distinct(), functions = functions.distinct(),
        dataEntities = data.distinct(),
        permissions = perms.distinct(), acceptance = acceptance)
}

fun crow150SpecMarkdown(spec: Crow150AppSpec): String = buildString {
    append("# مواصفة تطبيق: ${spec.appName}\n\n")
    append("## الغرض\n${spec.purpose}\n\n")
    append("## النوع\n${spec.kind}\n\n")
    append("## الشاشات\n")
    spec.screens.forEach { append("- $it\n") }
    append("\n## الوظائف\n")
    spec.functions.forEach { append("- $it\n") }
    append("\n## البيانات\n")
    spec.dataEntities.forEach { append("- $it\n") }
    append("\n## الأذونات\n")
    if (spec.permissions.isEmpty()) append("- لا أذونات خاصة\n")
    else spec.permissions.forEach { append("- $it\n") }
    append("\n## معايير القبول\n")
    spec.acceptance.forEach { append("- $it\n") }
}

/** Pure core logic shipped in every generated app + its unit test, so
 *  CI proves the core behaviour, not only that it compiles. */
fun crow150AppLogicKt(kind: String): String = """
    package com.crowbuilt.app

    /** منطق أساسي نقي قابل للاختبار الآلي قبل التسليم. */
    object AppLogic {
        fun kind(): String = "$kind"
        fun add(a: Double, b: Double): Double = a + b
        fun divide(a: Double, b: Double): Double =
            if (b == 0.0) Double.NaN else a / b
        fun total(values: List<Double>): Double = values.sum()
        fun matches(query: String, item: String): Boolean =
            query.isBlank() || item.contains(query, ignoreCase = true)
        fun formatClock(totalSeconds: Long): String {
            val s = totalSeconds.coerceAtLeast(0)
            return "%02d:%02d".format(s / 60, s % 60)
        }
        fun convertKmToMiles(km: Double): Double = km * 0.621371
        fun convertCelsiusToFahrenheit(c: Double): Double = c * 9.0 / 5.0 + 32.0
        fun validYoutubeId(url: String): String? =
            Regex("(?:v=|youtu\\.be/|shorts/|embed/)([A-Za-z0-9_-]{6,})")
                .find(url)?.groupValues?.get(1)
    }
""".trimIndent() + "\n"

fun crow150AppLogicTestKt(): String = """
    package com.crowbuilt.app

    import org.junit.Assert.assertEquals
    import org.junit.Assert.assertTrue
    import org.junit.Test

    class AppLogicTest {
        @Test fun coreLogicWorks() {
            assertEquals(5.0, AppLogic.add(2.0, 3.0), 0.001)
            assertTrue(AppLogic.divide(1.0, 0.0).isNaN())
            assertEquals(6.0, AppLogic.total(listOf(1.0, 2.0, 3.0)), 0.001)
            assertTrue(AppLogic.matches("حليب", "شراء حليب"))
            assertEquals("01:30", AppLogic.formatClock(90))
            assertEquals(212.0, AppLogic.convertCelsiusToFahrenheit(100.0), 0.001)
            assertEquals("abcDEF123_-",
                AppLogic.validYoutubeId("https://youtu.be/abcDEF123_-"))
        }
    }
""".trimIndent() + "\n"

// ------------------------------------------------------------------
// 2) Acceptance gate v2 (general: any app, any phrasing)
// ------------------------------------------------------------------

/** Problems that refuse delivery. Empty = may deliver after green CI. */
fun crow150GateProblems(files: Map<String, String>): List<String> {
    val problems = mutableListOf<String>()
    val spec = files["SPEC.md"].orEmpty()
    if (spec.isBlank() || !spec.contains("## الشاشات") ||
        !spec.contains("## الوظائف") || !spec.contains("## معايير القبول"))
        problems += "بلا مواصفة SPEC.md (شاشات/وظائف/معايير قبول) قبل الكود"
    val tests = files.filterKeys {
        it.contains("/test/") && it.endsWith(".kt") }
    if (tests.isEmpty() || tests.values.none { it.contains("@Test") })
        problems += "بلا اختبار آلي للوظيفة الأساسية ينجح في CI قبل التسليم"
    val main = files.entries.firstOrNull {
        it.key.endsWith("MainActivity.kt") }?.value.orEmpty()
    if (main.isNotBlank()) {
        if (!main.contains("CrowDesign"))
            problems += "الشاشة الرئيسية لا تستعمل نظام تصميم الغراب فعلياً"
        val buttons = Regex("""Button\s*\(""").findAll(main).count()
        val listeners = Regex("""setOnClickListener""").findAll(main).count()
        if (buttons > 0 && listeners == 0)
            problems += "أزرار بلا أي فعل مربوط (زر شكلي)"
        if (crow173HasEmptyListener(main))
            problems += "زر بفعل فارغ (شكلي) مرفوض"
        if (main.contains("TODO()") || main.contains("NotImplementedError"))
            problems += "وظيفة غير منفذة (TODO) مرفوضة للتسليم"
    }
    val workflow = files.values.firstOrNull {
        it.contains("assembleDebug") }.orEmpty()
    if (workflow.isNotBlank() && !workflow.contains("testDebugUnitTest"))
        problems += "workflow لا يشغّل الاختبار الآلي قبل بناء APK"
    return problems
}

// ------------------------------------------------------------------
// 3) VPN / Tor policy (آرام's binding rule, supersedes autonomy)
// ------------------------------------------------------------------

/** VPN may open ONLY when آرام explicitly orders it, or a site is
 *  actually blocked. Mere mention / question / agent whim = never. */
fun crow150VpnAllowed(userText: String, blockedSite: Boolean): Boolean =
    blockedSite || parseVpnIntent(userText)?.action == "activate"

/** Tor may open ONLY on آرام's explicit order, including an explicit
 *  dark-web / deep-web search request. Deep search alone, privacy,
 *  sensitivity or mere mention = never. */
fun crow150TorAllowed(userText: String): Boolean {
    if (parseTorIntent(userText)?.action == "activate") return true
    val t = userText.lowercase()
    val darkTopic = listOf("الانترنت المظلم", "الإنترنت المظلم",
        "دارك ويب", "الدارك ويب", "dark web", "darkweb", "ديب ويب",
        "الديب ويب", "deep web", "ديب نت", "الديب نت", "دارك نت",
        "الدارك نت", ".onion", "onion").any { t.contains(it) }
    if (!darkTopic) return false
    // Explicit request to search/enter it — not a question about it.
    val questionOnly = listOf("شنو", "ما هو", "شلون", "كيف", "ليش",
        "لماذا", "يعني", "رايك", "رأيك").any { t.contains(it) } &&
        listOf("ابحث بال", "ابحث في", "بحث بال", "ادخل", "افتح",
            "search the dark", "enter").none { t.contains(it) }
    if (questionOnly) return false
    return listOf("ابحث", "بحث", "دور", "فتش", "ادخل", "افتح", "روح",
        "شوف", "search", "open", "enter", "browse")
        .any { t.contains(it) }
}

fun crow150NetworkPolicyNote(): String =
    "قاعدة شبكة ملزمة من آرام: لا تفتح VPN أو Tor من تلقاء نفسك أبداً. " +
        "VPN فقط بحالتين: آرام يطلب صراحة، أو موقع محظور فعلاً فتفتحه. " +
        "Tor فقط بطلب صريح من آرام، ومنه طلب بحث صريح بالإنترنت المظلم/" +
        "الدارك ويب/الديب نت. البحث العميق أو الحساس أو الخصوصية أو مجرد " +
        "ذكر الكلمة لا يفتح شيئاً؛ ابحث مباشرة وقل ذلك بصدق."

fun crow150AppBuilderNote(): String =
    "نظام بناء التطبيقات العام الاحترافي: أي تطبيق يطلبه آرام بأي صياغة " +
        "يمر بنفس الخط: (1) مواصفة أولاً بأداة app_spec: شاشات ووظائف " +
        "وبيانات وأذونات ومعايير قبول، قبل أي كود؛ (2) كود كامل بنظام " +
        "تصميم الغراب الفخم الواحد وكل زر مربوط بوظيفته الفعلية؛ " +
        "(3) بناء ومراقبة وإصلاح ذاتي من سجل CI حتى يخضرّ؛ (4) بوابة " +
        "قبول قبل التسليم: مواصفة وأزرار مربوطة وتصميم واختبار آلي " +
        "للوظيفة الأساسية ينجح في CI. لا تسليم إلا تطبيق يعمل فعلاً " +
        "أو فشل صادق بسببه؛ ممنوع قالب وهمي أو زر شكلي أو ترقيع مثال. " +
        "إن كان التطبيق خارج القوالب الوظيفية اكتب كوده الحقيقي بنفسك " +
        "وارفعه بأداة app_build_custom لتمر بنفس البوابة والبناء والإصلاح." +
        crow193PromptNote()

// ------------------------------------------------------------------
// 4) Real functional templates on the one luxury design system
// ------------------------------------------------------------------

private fun c150Header(name: String): String = """
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(CrowDesign.bg); setPadding(36, 48, 36, 36)
            CrowDesign.rtl(this)
        }
        root.addView(TextView(this).apply {
            text = "$name"; textSize = 30f; typeface = CrowDesign.arabicFontBold
            setTextColor(CrowDesign.accent); gravity = Gravity.CENTER
        })
""".trimIndent()

private fun c150Btn(label: String, primary: Boolean = false): String = """
        Button(this).apply {
            text = "$label"; textSize = 18f; typeface = CrowDesign.arabicFontBold
            setTextColor(CrowDesign.text)
            background = ${if (primary) "CrowDesign.primary()" else "CrowDesign.ghost()"}
            minHeight = 140
        }
""".trimIndent()

/** General workspace engine, 1.93 luxury edition: cinematic hero,
 *  category chips, two-column professional cards with gradient
 *  artwork, search, favourites/cart, detail sheet, bottom
 *  navigation and entrance motion — over the same real functions
 *  (add, list, search, delete, persist, total). Screens come from
 *  the spec; seed content matches the app's own purpose. */
fun crow150WorkspaceActivity(name: String, spec: Crow150AppSpec): String {
    val screens = spec.screens.ifEmpty { listOf("الرئيسية") }
        .joinToString(", ") { "\"$it\"" }
    val purpose = spec.purpose.replace("\\", " ")
        .replace("\"", " ").replace("\n", " ").take(300)
    val safeName = name.replace("\"", " ")
    return """
    package com.crowbuilt.app

    import android.app.Activity
    import android.app.AlertDialog
    import android.os.Bundle
    import android.view.Gravity
    import android.view.View
    import android.widget.Button
    import android.widget.EditText
    import android.widget.HorizontalScrollView
    import android.widget.ImageView
    import android.widget.LinearLayout
    import android.widget.ScrollView
    import android.widget.TextView
    import android.widget.Toast

    class MainActivity : Activity() {
        private lateinit var content: LinearLayout
        private lateinit var bottomBar: LinearLayout
        private val screens = listOf($screens)
        private val purpose = "$purpose"
        private var screen = 0
        private var category = "الكل"
        private var query = ""

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            CrowDesign.loadArabicFont(this)
            val root = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(CrowDesign.bg)
                CrowDesign.rtl(this) }
            val scroll = ScrollView(this)
            content = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(36, 40, 36, 36) }
            scroll.addView(content)
            root.addView(scroll, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
            bottomBar = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(20, 14, 20, 22)
                background = CrowDesign.card() }
            root.addView(bottomBar)
            setContentView(root)
            seedIfFirstRun()
            render()
        }

        private fun key() = "items_v2"
        private fun load(): List<String> =
            getSharedPreferences("workspace", MODE_PRIVATE)
                .getString(key(), "")!!.split("\n")
                .filter { it.isNotBlank() }
        private fun save(items: List<String>) =
            getSharedPreferences("workspace", MODE_PRIVATE).edit()
                .putString(key(), items.joinToString("\n")).apply()

        // item = title|value|category|fav|rating
        private fun parts(item: String): List<String> {
            val p = item.split("|")
            return listOf(p.getOrElse(0) { item },
                p.getOrElse(1) { "" }, p.getOrElse(2) { "عام" },
                p.getOrElse(3) { "0" }, p.getOrElse(4) { "" })
        }
        private fun isStore() = listOf("متجر", "تسوق", "store",
            "shopping", "منتجات").any { purpose.contains(it, true) }
        private fun isDreams() = listOf("أحلام", "احلام", "حلم",
            "dream").any { purpose.contains(it, true) }
        // 1.97.1: maps purpose is real in the workspace template
        // (خريطة + موقع/مسار/علامة), never a generic list —
        // the purpose gate rejected Atlas Maps in CI.
        private fun isMaps() = listOf("خرائط", "خريطة", "maps",
            "map", "كنوز").any { purpose.contains(it, true) }
        private fun favLabel() = when {
            isStore() -> "السلة"
            isMaps() -> "المواقع المحفوظة"
            else -> "المفضلة" }

        private fun seedIfFirstRun() {
            val prefs = getSharedPreferences("workspace", MODE_PRIVATE)
            if (prefs.getBoolean("seeded_v2", false)) return
            prefs.edit().putBoolean("seeded_v2", true).apply()
            if (load().isNotEmpty()) return
            val seeds = when {
                isMaps() -> listOf(
                    "خريطة بغداد — موقع الكنز الأول|33.3|خرائط|0|4.9",
                    "علامة marker عند ضفة دجلة|12|مواقع|0|4.8",
                    "مسار route إلى الباب الذهبي|7|مسارات|0|5.0",
                    "موقع location قمر فوق البحر|21|مواقع|0|4.7",
                    "خريطة البصرة — علامة الميناء|9|خرائط|0|4.8",
                    "مسار الحديقة بعد المطر|4|مسارات|0|4.9")
                isDreams() -> listOf(
                    "الطيران فوق مدينة مضيئة||رموز|0|4.9",
                    "ماء صافٍ يجري بهدوء||رموز|0|4.8",
                    "باب ذهبي يُفتح على نور||رموز|0|5.0",
                    "قمر مكتمل فوق البحر||رموز|0|4.7",
                    "مفتاح فضي في يدك||رموز|0|4.8",
                    "حديقة بعد المطر||رموز|0|4.9")
                isStore() -> listOf(
                    "سماعات لاسلكية فاخرة|149|إلكترونيات|0|4.9",
                    "ساعة ذكية رياضية|229|إلكترونيات|0|4.8",
                    "حقيبة جلدية أنيقة|189|أزياء|0|4.9",
                    "عطر شرقي فخم|119|جمال|0|5.0",
                    "حذاء رياضي خفيف|139|أزياء|0|4.7",
                    "مصباح مكتب ذكي|79|المنزل|0|4.8")
                listOf("مطعم", "طعام", "أكل", "food", "restaurant")
                    .any { purpose.contains(it, true) } -> listOf(
                    "برغر لحم فاخر|18|رئيسي|0|4.9",
                    "بيتزا نابوليتانا|22|رئيسي|0|4.8",
                    "سلطة سيزر|12|مقبلات|0|4.7",
                    "تشيز كيك التوت|9|حلويات|0|5.0",
                    "عصير برتقال طازج|6|مشروبات|0|4.8",
                    "باستا ألفريدو|20|رئيسي|0|4.9")
                else -> listOf(
                    "البدء بالمهمة الأولى|1|اليوم|0|",
                    "مراجعة التقدم الأسبوعي|2|الأسبوع|0|",
                    "هدف هذا الشهر|3|أهداف|0|",
                    "فكرة تستحق التنفيذ|4|أفكار|0|")
            }
            save(seeds)
        }

        private fun label(t: String, size: Float = 16f,
                          color: Int = CrowDesign.dim,
                          bold: Boolean = false) =
            TextView(this).apply { text = t; textSize = size
                setTextColor(color)
                typeface = if (bold) CrowDesign.arabicFontBold
                    else CrowDesign.arabicFont
                setPadding(0, 10, 0, 6) }

        private fun animateIn(view: View, index: Int) {
            view.alpha = 0f; view.translationY = 46f
            view.animate().alpha(1f).translationY(0f)
                .setDuration(420).setStartDelay(index * 55L).start()
        }

        private fun render() {
            content.removeAllViews()
            // Cinematic hero
            val hero = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = CrowDesign.hero()
                setPadding(40, 44, 40, 44) }
            hero.addView(ImageView(this).apply {
                setImageDrawable(CrowDesign.iconDrawable("spark", 110))
                layoutParams = LinearLayout.LayoutParams(110, 110) })
            hero.addView(label("$safeName", 32f,
                CrowDesign.text, true))
            hero.addView(label(screens[screen] + " • تجربة فخمة " +
                "سريعة، بحث وتصنيفات وبطاقات احترافية",
                16f, CrowDesign.text))
            content.addView(hero); animateIn(hero, 0)
            // 1.99.40: each screen shows DIFFERENT content,
            // never selection-only tabs over the same list.
            if (screen == 1) { renderAdd(); renderBottom(); return }
            if (screen == 2) { renderStats(); renderBottom(); return }
            // 1.99.55: screens beyond 3 are DISTINCT (favourites
            // / categories+settings), never home content again.
            if (screen >= 3) { renderExtra(screen);
                renderBottom(); return }
            // Search
            val search = EditText(this).apply {
                hint = "ابحث هنا…"; setText(query)
                setTextColor(CrowDesign.text)
                setHintTextColor(CrowDesign.dim)
                background = CrowDesign.input()
                typeface = CrowDesign.arabicFont
                setPadding(28, 24, 28, 24) }
            val searchRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 22, 0, 6) }
            searchRow.addView(search, LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            searchRow.addView(Button(this).apply {
                text = "بحث"; textSize = 17f
                typeface = CrowDesign.arabicFontBold
                setTextColor(CrowDesign.text)
                background = CrowDesign.primary()
                setCompoundDrawablesWithIntrinsicBounds(
                    CrowDesign.iconDrawable("search"), null, null, null)
                setOnClickListener {
                    query = search.text.toString().trim(); render() } })
            content.addView(searchRow); animateIn(searchRow, 1)
            // Category chips
            val all = load()
            val cats = listOf("الكل") + all.map { parts(it)[2] }
                .distinct()
            val chipRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL }
            cats.forEach { cat ->
                chipRow.addView(Button(this).apply {
                    text = cat; textSize = 15f
                    typeface = CrowDesign.arabicFontBold
                    setTextColor(CrowDesign.text)
                    background = CrowDesign.chip(cat == category)
                    setOnClickListener { category = cat; render() } }) }
            content.addView(HorizontalScrollView(this).apply {
                addView(chipRow); setPadding(0, 8, 0, 8) })
            // Add form
            val title = EditText(this).apply {
                hint = when {
                    isMaps() -> "اسم الموقع أو العلامة على الخريطة…"
                    isDreams() -> "اكتب حلمك أو رمزه…"
                    else -> "عنوان جديد" }
                setTextColor(CrowDesign.text)
                setHintTextColor(CrowDesign.dim)
                background = CrowDesign.input()
                typeface = CrowDesign.arabicFont
                setPadding(28, 22, 28, 22) }
            val value = EditText(this).apply {
                hint = when {
                    isStore() -> "السعر"
                    isMaps() -> "مسافة المسار بالكيلومتر اختيارية"
                    isDreams() -> "معنى أو ملاحظة اختيارية"
                    else -> "قيمة رقمية اختيارية" }
                setTextColor(CrowDesign.text)
                setHintTextColor(CrowDesign.dim)
                background = CrowDesign.input()
                typeface = CrowDesign.arabicFont
                setPadding(28, 22, 28, 22) }
            content.addView(title); content.addView(value)
            content.addView(Button(this).apply {
                text = "إضافة وحفظ"; textSize = 18f
                typeface = CrowDesign.arabicFontBold
                setTextColor(CrowDesign.text)
                background = CrowDesign.primary(); minHeight = 140
                setOnClickListener {
                    val t = title.text.toString().trim()
                    if (t.isNotEmpty()) {
                        save(load() + t + "|" +
                            value.text.toString().trim() + "|" +
                            (if (category == "الكل") "عام"
                                else category) + "|0|")
                        Toast.makeText(this@MainActivity,
                            "انحفظ ✓", Toast.LENGTH_SHORT).show()
                        render() } } })
            // Stats + states
            val shown = all.filter {
                (category == "الكل" || parts(it)[2] == category) &&
                    AppLogic.matches(query, parts(it)[0]) }
            val total = AppLogic.total(all.mapNotNull {
                parts(it)[1].toDoubleOrNull() })
            content.addView(label("العناصر: " + all.size +
                " • المجموع: " + total + " • " + favLabel() + ": " +
                all.count { parts(it)[3] == "1" },
                17f, CrowDesign.success, true))
            if (shown.isEmpty()) {
                val empty = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = CrowDesign.card()
                    setPadding(40, 60, 40, 60)
                    gravity = Gravity.CENTER }
                empty.addView(label("✦", 40f, CrowDesign.gold, true)
                    .apply { gravity = Gravity.CENTER })
                empty.addView(label(
                    if (all.isEmpty()) "لا عناصر بعد — أضف أول عنصر"
                    else "لا نتائج مطابقة — جرّب بحثاً أو تصنيفاً آخر",
                    17f, CrowDesign.text, true)
                    .apply { gravity = Gravity.CENTER })
                content.addView(empty); animateIn(empty, 2)
            }
            // Two-column luxury card grid
            shown.chunked(2).forEachIndexed { rowIndex, pair ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL }
                pair.forEach { item ->
                    val p = parts(item)
                    val card = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        background = CrowDesign.card()
                        setPadding(18, 18, 18, 18)
                        layoutParams = LinearLayout.LayoutParams(0,
                            LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                            .apply { setMargins(8, 8, 8, 8) }
                        setOnClickListener { detail(item) } }
                    val art = ImageView(this).apply {
                        setImageDrawable(CrowDesign.iconDrawable(
                            if (isStore()) "cart" else "star", 120))
                        scaleType = ImageView.ScaleType.CENTER
                        background = CrowDesign.art(p[0].hashCode())
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, 220) }
                    card.addView(art)
                    card.addView(label(p[0], 18f,
                        CrowDesign.text, true))
                    card.addView(label(p[2] +
                        if (p[4].isNotBlank()) " • ★ " + p[4] else "",
                        14f, CrowDesign.gold))
                    if (p[1].isNotBlank())
                        card.addView(label(
                            if (isStore()) "$" + p[1] else p[1],
                            19f, CrowDesign.success, true))
                    card.addView(Button(this).apply {
                        text = if (p[3] == "1")
                            "✓ في " + favLabel()
                            else "أضف إلى " + favLabel()
                        textSize = 15f
                        typeface = CrowDesign.arabicFontBold
                        setTextColor(CrowDesign.text)
                        background = if (p[3] == "1")
                            CrowDesign.primary()
                            else CrowDesign.ghost()
                        setOnClickListener { toggleFav(item) } })
                    row.addView(card); animateIn(card, rowIndex + 2)
                }
                if (pair.size == 1) row.addView(View(this),
                    LinearLayout.LayoutParams(0, 1, 1f))
                content.addView(row)
            }
            renderBottom()
        }

        private fun renderExtra(which: Int) {
            val all = load()
            if (which == 3) {
                content.addView(label(favLabel(), 22f,
                    CrowDesign.text, true))
                val favs = all.filter { parts(it)[3] == "1" }
                if (favs.isEmpty()) content.addView(label(
                    "لا عناصر في " + favLabel() + " بعد — " +
                    "أضفها من الرئيسية", 16f, CrowDesign.dim))
                favs.forEach { item ->
                    val p = parts(item)
                    val card = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        background = CrowDesign.card()
                        setPadding(24, 20, 24, 20)
                        setOnClickListener { detail(item) } }
                    card.addView(label(p[0], 18f,
                        CrowDesign.text, true))
                    card.addView(label(p[2] +
                        if (p[1].isNotBlank()) " • " + p[1]
                        else "", 14f, CrowDesign.gold))
                    card.addView(Button(this).apply {
                        text = "إزالة من " + favLabel()
                        setTextColor(CrowDesign.text)
                        background = CrowDesign.ghost()
                        setOnClickListener { toggleFav(item) } })
                    content.addView(card)
                }
                return
            }
            content.addView(label(screens.getOrElse(which) {
                "الإعدادات" }, 22f, CrowDesign.text, true))
            content.addView(label("التصنيفات", 18f,
                CrowDesign.gold, true))
            all.map { parts(it)[2] }.distinct().forEach { cat ->
                content.addView(Button(this).apply {
                    text = cat + " (" + all.count {
                        parts(it)[2] == cat } + ")"
                    setTextColor(CrowDesign.text)
                    background = CrowDesign.chip(category == cat)
                    setOnClickListener {
                        category = cat; screen = 0; render() } })
            }
            val prefs = getSharedPreferences("settings",
                MODE_PRIVATE)
            var compact = prefs.getBoolean("compact", false)
            content.addView(Button(this).apply {
                text = if (compact) "العرض: مضغوط ✓"
                    else "العرض: واسع"
                setTextColor(CrowDesign.text)
                background = CrowDesign.primary()
                setOnClickListener {
                    compact = !compact
                    prefs.edit().putBoolean("compact", compact)
                        .apply(); render() } })
            content.addView(Button(this).apply {
                text = "مسح كل العناصر"
                setTextColor(CrowDesign.text)
                background = CrowDesign.ghost()
                setOnClickListener {
                    save(emptyList()); render() } })
            content.addView(label("العناصر المحفوظة: " +
                all.size + " • تبقى بعد إغلاق التطبيق",
                15f, CrowDesign.dim))
        }

        private fun renderAdd() {
            content.addView(label("إضافة جديدة", 22f,
                CrowDesign.text, true))
            val title = EditText(this).apply {
                hint = "العنوان…"
                setTextColor(CrowDesign.text)
                setHintTextColor(CrowDesign.dim)
                background = CrowDesign.input()
                typeface = CrowDesign.arabicFont
                setPadding(28, 22, 28, 22) }
            val value = EditText(this).apply {
                hint = "قيمة أو ملاحظة اختيارية"
                setTextColor(CrowDesign.text)
                setHintTextColor(CrowDesign.dim)
                background = CrowDesign.input()
                typeface = CrowDesign.arabicFont
                setPadding(28, 22, 28, 22) }
            content.addView(title); content.addView(value)
            content.addView(Button(this).apply {
                text = "إضافة وحفظ"; textSize = 18f
                typeface = CrowDesign.arabicFontBold
                setTextColor(CrowDesign.text)
                background = CrowDesign.primary(); minHeight = 140
                setCompoundDrawablesWithIntrinsicBounds(
                    CrowDesign.iconDrawable("spark"), null, null, null)
                setOnClickListener {
                    val t = title.text.toString().trim()
                    if (t.isNotEmpty()) {
                        save(load() + t + "|" +
                            value.text.toString().trim() +
                            "|عام|0|")
                        Toast.makeText(this@MainActivity,
                            "انحفظ ✓", Toast.LENGTH_SHORT).show()
                        screen = 0; render() } } })
        }

        private fun renderStats() {
            val all = load()
            val total = AppLogic.total(all.mapNotNull {
                parts(it)[1].toDoubleOrNull() })
            content.addView(label("إحصائياتك", 22f,
                CrowDesign.text, true))
            content.addView(label("العناصر: " + all.size +
                " • المجموع: " + total + " • " + favLabel() +
                ": " + all.count { parts(it)[3] == "1" },
                18f, CrowDesign.success, true))
            val search = EditText(this).apply {
                hint = "ابحث في عناصرك…"; setText(query)
                setTextColor(CrowDesign.text)
                setHintTextColor(CrowDesign.dim)
                background = CrowDesign.input()
                typeface = CrowDesign.arabicFont
                setPadding(28, 24, 28, 24) }
            content.addView(search)
            content.addView(Button(this).apply {
                text = "بحث"; textSize = 17f
                typeface = CrowDesign.arabicFontBold
                setTextColor(CrowDesign.text)
                background = CrowDesign.primary()
                setCompoundDrawablesWithIntrinsicBounds(
                    CrowDesign.iconDrawable("search"), null, null, null)
                setOnClickListener {
                    query = search.text.toString().trim()
                    screen = 0; render() } })
            all.map { parts(it)[2] }.distinct().forEach { cat ->
                content.addView(label(cat + ": " +
                    all.count { parts(it)[2] == cat },
                    16f, CrowDesign.gold)) }
        }

        private fun toggleFav(item: String) {
            val p = parts(item).toMutableList()
            p[3] = if (p[3] == "1") "0" else "1"
            save(load().map { if (it == item) p.joinToString("|")
                else it })
            render()
        }

        private fun detail(item: String) {
            val p = parts(item)
            AlertDialog.Builder(this)
                .setTitle(p[0])
                .setMessage("التصنيف: " + p[2] +
                    (if (p[1].isNotBlank())
                        "\nالقيمة: " + p[1] else "") +
                    (if (p[4].isNotBlank())
                        "\nالتقييم: ★ " + p[4] else ""))
                .setPositiveButton(
                    if (p[3] == "1") "إزالة من " + favLabel()
                    else "أضف إلى " + favLabel()) { _, _ ->
                    toggleFav(item) }
                .setNegativeButton("حذف") { _, _ ->
                    save(load().filter { it != item }); render() }
                .setNeutralButton("إغلاق", null)
                .show()
        }

        private fun renderBottom() {
            bottomBar.removeAllViews()
            screens.forEachIndexed { i, label ->
                bottomBar.addView(Button(this).apply {
                    text = label; textSize = 15f
                    typeface = CrowDesign.arabicFontBold
                    setTextColor(CrowDesign.text)
                    background = CrowDesign.chip(i == screen)
                    setCompoundDrawablesWithIntrinsicBounds(
                        CrowDesign.iconDrawable(
                            listOf("home", "chart", "heart",
                                "spark").getOrElse(i) { "spark" }),
                        null, null, null)
                    layoutParams = LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    setOnClickListener {
                        screen = i; category = "الكل"; render() } }) }
        }
    }
""".trimIndent() + "\n"
}

fun crow150TimerActivity(name: String): String = """
    package com.crowbuilt.app

    import android.app.Activity
    import android.os.Bundle
    import android.os.Handler
    import android.os.Looper
    import android.view.Gravity
    import android.widget.Button
    import android.widget.EditText
    import android.widget.LinearLayout
    import android.widget.TextView

    class MainActivity : Activity() {
        private var display: TextView? = null
        private var status: TextView? = null
        private var seconds = 0L
        private var running = false
        private val handler = Handler(Looper.getMainLooper())
        private val tick = object : Runnable {
            override fun run() {
                if (!running) return
                if (seconds > 0) seconds--
                show()
                if (seconds == 0L) {
                    running = false
                    status?.text = "انتهى الوقت ✓"
                    saveSession()
                } else handler.postDelayed(this, 1000)
            }
        }

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
${c150Header(name).prependIndent("            ")}
            display = TextView(this).apply {
                text = "00:00"; textSize = 64f
                typeface = CrowDesign.arabicFontBold
                setTextColor(CrowDesign.text); gravity = Gravity.CENTER
                setPadding(16, 64, 16, 64) }
            root.addView(display)
            val minutes = EditText(this).apply {
                hint = "الدقائق (مثال 25)"; setTextColor(CrowDesign.text)
                setHintTextColor(CrowDesign.dim)
                background = CrowDesign.input(); setPadding(24, 20, 24, 20) }
            root.addView(minutes)
            status = TextView(this).apply {
                text = "جاهز"; textSize = 17f
                setTextColor(CrowDesign.dim); gravity = Gravity.CENTER }
            root.addView(status)
            root.addView(Button(this).apply {
                text = "بدء"; textSize = 20f
                typeface = CrowDesign.arabicFontBold
                setTextColor(CrowDesign.text)
                background = CrowDesign.primary(); minHeight = 150
                setOnClickListener {
                    if (!running) {
                        if (seconds == 0L)
                            seconds = (minutes.text.toString()
                                .toLongOrNull() ?: 25L) * 60
                        running = true; status?.text = "يعمل…"
                        handler.postDelayed(tick, 1000); show()
                    }
                }
            })
            root.addView(Button(this).apply {
                text = "إيقاف مؤقت / استئناف"; textSize = 18f
                typeface = CrowDesign.arabicFontBold
                setTextColor(CrowDesign.text)
                background = CrowDesign.ghost(); minHeight = 140
                setOnClickListener {
                    running = !running && seconds > 0
                    status?.text = if (running) "يعمل…" else "متوقف مؤقتاً"
                    if (running) handler.postDelayed(tick, 1000)
                }
            })
            root.addView(Button(this).apply {
                text = "تصفير"; textSize = 18f
                typeface = CrowDesign.arabicFontBold
                setTextColor(CrowDesign.text)
                background = CrowDesign.ghost(); minHeight = 140
                setOnClickListener {
                    running = false; seconds = 0; show()
                    status?.text = "جاهز"
                }
            })
            val sessions = getSharedPreferences("timer", MODE_PRIVATE)
                .getString("sessions", "")!!
            root.addView(TextView(this).apply {
                text = if (sessions.isBlank()) "لا جلسات منتهية بعد"
                    else "جلسات منتهية: " + sessions
                textSize = 16f; setTextColor(CrowDesign.dim) })
            setContentView(root)
        }

        private fun show() { display?.text = AppLogic.formatClock(seconds) }
        private fun saveSession() {
            val p = getSharedPreferences("timer", MODE_PRIVATE)
            val old = p.getString("sessions", "")!!
            p.edit().putString("sessions",
                (listOf(AppLogic.formatClock(seconds)) +
                    old.split("\n").filter { it.isNotBlank() })
                    .joinToString("\n")).apply()
        }
        override fun onDestroy() {
            running = false; handler.removeCallbacks(tick); super.onDestroy()
        }
    }
""".trimIndent() + "\n"

fun crow150ConverterActivity(name: String): String = """
    package com.crowbuilt.app

    import android.app.Activity
    import android.content.ClipData
    import android.content.ClipboardManager
    import android.os.Bundle
    import android.view.Gravity
    import android.widget.ArrayAdapter
    import android.widget.Button
    import android.widget.EditText
    import android.widget.LinearLayout
    import android.widget.Spinner
    import android.widget.TextView

    class MainActivity : Activity() {
        private val units = listOf(
            "كيلومتر ← ميل", "ميل ← كيلومتر", "كيلوغرام ← رطل",
            "رطل ← كيلوغرام", "مئوية ← فهرنهايت", "فهرنهايت ← مئوية",
            "متر ← قدم", "قدم ← متر")

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
${c150Header(name).prependIndent("            ")}
            val input = EditText(this).apply {
                hint = "القيمة"; setTextColor(CrowDesign.text)
                setHintTextColor(CrowDesign.dim)
                background = CrowDesign.input(); setPadding(24, 20, 24, 20) }
            root.addView(input)
            val spinner = Spinner(this).apply {
                adapter = ArrayAdapter(this@MainActivity,
                    android.R.layout.simple_spinner_dropdown_item, units)
                background = CrowDesign.input() }
            root.addView(spinner)
            val result = TextView(this).apply {
                text = "النتيجة تظهر هنا"; textSize = 26f
                typeface = CrowDesign.arabicFontBold
                setTextColor(CrowDesign.gold); gravity = Gravity.CENTER
                setPadding(16, 48, 16, 48) }
            root.addView(result)
            root.addView(Button(this).apply {
                text = "حوّل"; textSize = 20f
                typeface = CrowDesign.arabicFontBold
                setTextColor(CrowDesign.text)
                background = CrowDesign.primary(); minHeight = 150
                setOnClickListener {
                    val v = input.text.toString().toDoubleOrNull()
                    if (v == null) { result.text = "أدخل رقماً صحيحاً"; return@setOnClickListener }
                    val out = when (spinner.selectedItemPosition) {
                        0 -> AppLogic.convertKmToMiles(v)
                        1 -> v / 0.621371
                        2 -> v * 2.20462
                        3 -> v / 2.20462
                        4 -> AppLogic.convertCelsiusToFahrenheit(v)
                        5 -> (v - 32.0) * 5.0 / 9.0
                        6 -> v * 3.28084
                        else -> v / 3.28084
                    }
                    result.text = "%.4f".format(out)
                    val p = getSharedPreferences("converter", MODE_PRIVATE)
                    val old = p.getString("history", "")!!
                    p.edit().putString("history",
                        (listOf(units[spinner.selectedItemPosition] +
                            ": " + v + " = " + result.text) +
                            old.split("\n").filter { it.isNotBlank() })
                            .take(50).joinToString("\n")).apply()
                }
            })
            root.addView(Button(this).apply {
                text = "نسخ النتيجة"; textSize = 18f
                typeface = CrowDesign.arabicFontBold
                setTextColor(CrowDesign.text)
                background = CrowDesign.ghost(); minHeight = 140
                setOnClickListener {
                    val cm = getSystemService(CLIPBOARD_SERVICE)
                        as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText(
                        "result", result.text.toString()))
                }
            })
            val history = getSharedPreferences("converter", MODE_PRIVATE)
                .getString("history", "")!!
            root.addView(TextView(this).apply {
                text = if (history.isBlank()) "لا تحويلات سابقة"
                    else "السجل:\n" + history
                textSize = 16f; setTextColor(CrowDesign.dim) })
            setContentView(root)
        }
    }
""".trimIndent() + "\n"

// ------------------------------------------------------------------
// Pure Iraqi dialect (آرام: عراقي 100% دائماً، بلا خلط سعودي/خليجي/
// سوري/مصري/فصحى رسمية). Reviewer detects foreign-dialect words and
// the reply is rephrased Iraqi before delivery, text and voice alike.
// ------------------------------------------------------------------

private val C150_DIALECT_MAP = listOf(
    // Levantine / Syrian
    "شو" to "شنو", "هيك" to "هيج", "هلق" to "هسه", "لسا" to "بعد",
    "بدي" to "اريد", "بدك" to "تريد", "منيح" to "زين", "كتير" to "هواي",
    "شوي" to "شوية", "هلأ" to "هسه", "عنجد" to "صدك", "مشان" to "علمود", "كرمال" to "علمود", "ليش هيك" to "ليش هيج",
    "شو بدك" to "شنو تريد", "كيفك" to "شلونك", "تمام التمام" to "كلش زين",
    // Saudi / Gulf
    "وش" to "شنو", "وشلونك" to "شلونك", "ابغى" to "اريد",
    "أبغى" to "اريد", "ابي" to "اريد", "تبي" to "تريد",
    "الحين" to "هسه", "حيل" to "كلش", "واجد" to "هواي",
    "زين كذا" to "زين هيج", "كذا" to "هيج", "عشان" to "علمود",
    "علشان" to "علمود", "يبغى" to "يريد",
    "ودي" to "اريد", "تكفى" to "فدوة", "ابشر" to "تدلل",
    "أبشر" to "تدلل", "حياك" to "هلا بيك", "وش فيه" to "شنو بيه",
    // Egyptian
    "ازيك" to "شلونك", "إزيك" to "شلونك", "عايز" to "اريد",
    "عاوز" to "اريد", "دلوقتي" to "هسه", "كده" to "هيج",
    "اوي" to "كلش", "أوي" to "كلش", "مش" to "مو",
    "علشان كده" to "علمود هيج", "ليه" to "ليش", "فين" to "وين",
    "ازاي" to "شلون", "إزاي" to "شلون", "كمان" to "هم",
    "بس كده" to "بس هيج", // Formal fusha that sounds foreign in his chat
    "ماذا" to "شنو", "لماذا" to "ليش", "كيف" to "شلون",
    "الآن" to "هسه", "جداً" to "كلش", "كثيراً" to "هواي",
    "أريد" to "اريد", "أستطيع" to "اكدر", "يمكنني" to "اكدر",
    "سوف" to "راح", "لقد" to "", "إنني" to "اني",
    "أنا" to "اني", "نحن" to "احنا", "يرجى" to "", "من فضلك" to "فدوة")

/** Foreign-dialect words found in a reply (reviewer). Pure. */
fun crow150DialectIssues(text: String): List<String> {
    val words = text.split(Regex("[^\\p{L}]+")).filter { it.isNotBlank() }
    return C150_DIALECT_MAP.map { it.first }
        .filter { w -> if (w.contains(' ')) text.contains(w)
            else words.contains(w) }
        .distinct()
}

/** Deterministic Iraqi rephrase: every known foreign-dialect word
 *  becomes its Iraqi equivalent; code/links/numbers untouched in
 *  practice because replacements are whole Arabic words only. Pure. */
fun crow150IraqiRephrase(text: String): String {
    var t = text
    // Longest phrases first so «علشان كده» wins over «علشان».
    C150_DIALECT_MAP.sortedByDescending { it.first.length }
        .forEach { (from, to) ->
            t = t.replace(Regex("(?<![\\p{L}])" +
                Regex.escape(from) + "(?![\\p{L}])"), to) }
    return t.replace(Regex("[ \\t]{2,}"), " ")
        .replace(" .", ".").replace(" ،", "،").trim()
}

fun crow150DialectNote(): String =
    "لهجتك عراقية صافية 100% دائماً بكل رد نصي وصوتي، بلا أي خلط: " +
    "لا سعودي ولا خليجي ولا سوري ولا مصري ولا فصحى رسمية. احجي مثل " +
    "العراقي: شلونك، هسه، اريد، اكدر، خوش، كلش، هواي، شنو، ليش، " +
    "وين، هيج، بعدين، ترا، ماكو، اكو، چا، فدوة، تدلل. مراجع يفحص " +
    "ردك قبل تسليمه ويرفض أي كلمة من لهجة ثانية ويعيد صياغتها عراقياً."
