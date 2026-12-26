package com.thecrow.app

// Crow Agent 1.99.40 — آرام live: cinema request delivered
// Velora Studio, a generic task template: bottom tabs changed
// selection only, same content, no movies/player/posters; and
// «ترا حتى القوائم والتصميم يخزي». Root: purpose gate had no
// cinema family and accepted words; quality gate counted
// signal words. Fix, general: strict per-category acceptance
// checked in CODE (string literals/comments stripped, so seed
// words never pass), distinct screen content, dead buttons
// reject the whole app, rich menus + luxury design required,
// generic task template rejected for non-task purposes, and a
// proven real cinema template rebuilds in the same build.
// No delivery otherwise. No 100% promise.

const val CROW19940_BATCH = true

/** Code with string literals and comments removed: capability
 *  must exist as code, never as seed/label words. Pure. */
fun crow19940CodeOnly(src: String): String {
    // Linear scanner, never regex: the old regex version
    // stack-overflowed (message null) on a large template
    // source and the gate mislabelled it invalid JSON.
    val out = StringBuilder(src.length)
    var i = 0
    val n = src.length
    while (i < n) {
        val c = src[i]
        when {
            src.startsWith("\"\"\"", i) -> {
                val end = src.indexOf("\"\"\"", i + 3)
                out.append("\"\"")
                i = if (end < 0) n else end + 3
            }
            c == '"' || c == '\'' -> {
                out.append(c).append(c)
                i++
                while (i < n && src[i] != c && src[i] != '\n') {
                    if (src[i] == '\\' && i + 1 < n) i++
                    i++
                }
                if (i < n && src[i] == c) i++
            }
            c == '/' && i + 1 < n && src[i + 1] == '/' -> {
                while (i < n && src[i] != '\n') i++
            }
            c == '/' && i + 1 < n && src[i + 1] == '*' -> {
                val end = src.indexOf("*/", i + 2)
                i = if (end < 0) n else end + 2
            }
            else -> { out.append(c); i++ }
        }
    }
    return out.toString()
}

private fun c19940Src(files: Map<String, String>): String =
    files.filterKeys {
        it.endsWith(".kt") || it.endsWith(".dart") ||
            it.endsWith(".java") || it.endsWith(".xml") }
        .values.joinToString("\n")

/** Strict acceptance per category slug: every group must show
 *  a real code signal. General for every category آرام names. */
val CROW19940_ACCEPTANCE: Map<String, List<Pair<String, List<String>>>> =
    mapOf(
    "cinema" to listOf(
        "كتالوج أفلام حقيقي" to listOf("Movie(", "movies",
            "catalog", "Film("),
        "صور أعمال/بوسترات" to listOf("poster", "ImageView",
            "NetworkImage", "CachedNetworkImage", "AsyncImage"),
        "بحث أفلام" to listOf("EditText", "TextField",
            "SearchBar", "searchQuery", "query"),
        "تصنيفات/أنواع" to listOf("genre", "category",
            "chip", "Chip"),
        "تفاصيل عمل" to listOf("detail", "AlertDialog",
            "showModalBottomSheet", "Dialog"),
        "مشغّل فيديو حقيقي" to listOf("VideoView",
            "ExoPlayer", "video_player", "MediaPlayer"),
        "تحكم تشغيل" to listOf("start()", "pause()",
            "seekTo", "MediaController", "play()"),
        "مفضلة محفوظة" to listOf("getSharedPreferences",
            "SharedPreferences", "favourite", "favorite")),
    "image-analysis" to listOf(
        "اختيار صورة" to listOf("ACTION_OPEN_DOCUMENT",
            "GetContent", "image_picker"),
        "تحليل بكسلات" to listOf("getPixel", "BitmapFactory"),
        "بيانات صورة" to listOf("ExifInterface", "exif")),
    "ecommerce-store" to listOf(
        "منتجات" to listOf("Product", "products", "items"),
        "سلة" to listOf("cart", "Cart", "toggleFav"),
        "سعر/مجموع" to listOf("price", "total", "sum")),
    "maps" to listOf(
        "خريطة" to listOf("MapView", "GoogleMap", "FlutterMap",
            "osmdroid", "maplibre", "isMaps"),
        "علامات/مسار" to listOf("marker", "route", "location")),
    "smart-clock" to listOf(
        "وقت حي" to listOf("Handler", "Timer", "postDelayed",
            "LocalTime"),
        "منبه/مؤقت" to listOf("AlarmManager", "seconds",
            "countdown", "timer")),
    "notes" to listOf(
        "إضافة/حذف" to listOf("save(", "remove", "delete"),
        "حفظ محلي" to listOf("getSharedPreferences",
            "SharedPreferences", "Hive", "sqflite")),
    "chat" to listOf(
        "رسائل" to listOf("message", "Message", "messages"),
        "إرسال" to listOf("send", "onSend", "addMessage")),
    "fitness" to listOf(
        "تمارين" to listOf("workout", "exercise", "items"),
        "تقدم محفوظ" to listOf("getSharedPreferences",
            "progress", "save(")),
    "recipes" to listOf(
        "وصفات" to listOf("recipe", "items", "ingredients"),
        "بحث/تصنيف" to listOf("search", "query", "category")),
    "wallet" to listOf(
        "معاملات" to listOf("transaction", "items", "amount"),
        "مجموع/رصيد" to listOf("total", "sum", "balance")),
    "education" to listOf(
        "دروس" to listOf("lesson", "course", "items"),
        "تقدم" to listOf("progress", "getSharedPreferences")),
    "health" to listOf(
        "قياسات/أدوية" to listOf("medicine", "items",
            "measurement"),
        "تذكير/حفظ" to listOf("getSharedPreferences",
            "reminder", "save(")),
    "music" to listOf(
        "مشغّل صوت" to listOf("MediaPlayer", "AudioPlayer",
            "just_audio", "ExoPlayer"),
        "قائمة/مفضلة" to listOf("playlist", "track",
            "favourite", "favorite", "items")),
    "dreams" to listOf(
        "مذكرة أحلام" to listOf("isDreams", "dream", "items"),
        "حفظ/بحث" to listOf("getSharedPreferences", "query",
            "matches")),
    "gallery" to listOf(
        "صور" to listOf("ImageView", "NetworkImage",
            "MediaStore", "photo"),
        "شبكة/عارض" to listOf("Grid", "grid", "viewer",
            "chunked")),
    "news" to listOf(
        "عناوين/مقالات" to listOf("article", "headline",
            "items", "news"),
        "قراءة/حفظ" to listOf("detail", "save(",
            "getSharedPreferences")),
    "tasks" to listOf(
        "مهام" to listOf("task", "items", "todo"),
        "إنجاز/حفظ" to listOf("done", "toggle", "save(",
            "getSharedPreferences")),
    "weather" to listOf(
        "حرارة/توقعات" to listOf("temperature", "forecast",
            "weather"),
        "مصدر بيانات" to listOf("HttpURLConnection", "http",
            "api", "open-meteo")),
    "prayer-times" to listOf(
        "مواقيت" to listOf("prayer", "times", "adhan"),
        "عد تنازلي/تنبيه" to listOf("countdown", "Handler",
            "AlarmManager", "notification")),
    "quran" to listOf(
        "سور/قراءة" to listOf("surah", "ayah", "quran",
            "items"),
        "علامة محفوظة" to listOf("getSharedPreferences",
            "bookmark", "save(")),
    "calculator" to listOf(
        "عمليات" to listOf("divide", "calculate", "press(",
            "stored"),
        "شاشة عرض" to listOf("display", "TextView")),
    "translator" to listOf(
        "ترجمة" to listOf("translate", "translation",
            "dictionary"),
        "لغات" to listOf("language", "source", "target")),
    "scanner" to listOf(
        "مسح/كاميرا" to listOf("camera", "scan", "CameraX",
            "image_picker"),
        "مستندات" to listOf("pdf", "document", "save(")),
    "password-vault" to listOf(
        "خزنة" to listOf("vault", "password", "account"),
        "حفظ آمن" to listOf("EncryptedSharedPreferences",
            "getSharedPreferences", "cipher")),
    "calendar" to listOf(
        "تقويم/مواعيد" to listOf("calendar", "appointment",
            "event", "items"),
        "حفظ/تذكير" to listOf("getSharedPreferences",
            "reminder", "save(")),
    "drawing" to listOf(
        "لوحة رسم" to listOf("Canvas", "drawPath", "onDraw"),
        "ألوان/فرشاة" to listOf("color", "brush", "stroke",
            "Paint")),
    "real-estate" to listOf(
        "عقارات" to listOf("property", "listing", "items"),
        "سعر/فلترة" to listOf("price", "filter", "query")),
    "jobs" to listOf(
        "وظائف" to listOf("job", "listing", "items"),
        "حفظ/بحث" to listOf("save(", "query", "filter")),
    "travel" to listOf(
        "وجهات/رحلات" to listOf("trip", "destination",
            "items", "booking"),
        "حجز محفوظ" to listOf("save(", "getSharedPreferences")),
    "food-delivery" to listOf(
        "قائمة طعام" to listOf("menu", "items", "restaurant",
            "isStore"),
        "سلة/طلب" to listOf("cart", "order", "toggleFav",
            "total")),
    "kids" to listOf(
        "أنشطة" to listOf("activity", "game", "items",
            "story"),
        "تقدم" to listOf("progress", "stars",
            "getSharedPreferences")),
    "game" to listOf(
        "لعب حقيقي" to listOf("score", "level", "onTouch",
            "Canvas", "game"),
        "نقاط محفوظة" to listOf("getSharedPreferences",
            "highScore", "save(")),
    "video" to listOf(
        "مشغّل فيديو" to listOf("VideoView", "ExoPlayer",
            "video_player"),
        "تحكم" to listOf("start()", "pause()", "seekTo",
            "MediaController")))

/** Distinct screen content: navigation must change WHAT shows,
 *  not only the selected tab. Pure. */
fun crow19940DistinctScreens(code: String): Boolean {
    val branches = Regex(
        "(screen|tab|page|selectedIndex|currentIndex|" +
            "_selectedIndex|selectedTab)\\s*==\\s*\\d")
        .findAll(code).count()
    val whenBranches = Regex(
        "when\\s*\\(\\s*(screen|tab|page|selectedIndex|" +
            "currentIndex|_selectedIndex|selectedTab)\\s*\\)")
        .findAll(code).count()
    val renderFns = Regex(
        "fun\\s+(render|show|build)\\w*\\s*\\(")
        .findAll(code).map { it.value }.distinct().count()
    val composables = Regex("@Composable")
        .findAll(code).count()
    val routes = Regex("composable\\s*\\(|GoRoute|routes\\s*=")
        .findAll(code).count()
    val dartScreens = Regex(
        "class\\s+\\w*(Screen|Page)\\s+extends")
        .findAll(code).count()
    return branches >= 2 || whenBranches >= 1 && branches >= 1 ||
        renderFns >= 4 || composables >= 5 || routes >= 3 ||
        dartScreens >= 3
}

/** Dead buttons reject the whole app. Pure. */
fun crow19940DeadButtons(raw: String, code: String): Boolean {
    if (listOf("onPressed: () {}", "onPressed: null",
            "onClick = {}", "onClick={}", "TODO()",
            "NotImplementedError", "throw UnimplementedError",
            "setOnClickListener { }", "setOnClickListener{}")
        .any { raw.contains(it) }) return true
    val buttons = Regex(
        "\\b(Button|ElevatedButton|TextButton|OutlinedButton|" +
            "IconButton|FloatingActionButton)\\s*\\(")
        .findAll(code).count()
    val listeners = Regex(
        "setOnClickListener|onClick\\s*=|onPressed\\s*:")
        .findAll(code).count()
    // Buttons built in loops share one listener site; only a
    // clear surplus of button sites over listener sites is dead.
    return buttons >= 3 && listeners == 0 ||
        buttons > listeners + 4
}

/** Professional purpose + menus + design gate. Pure. */
fun crow19940Problems(feature: String,
                      files: Map<String, String>): List<String> {
    val raw = c19940Src(files)
    val code = crow19940CodeOnly(raw)
    val problems = mutableListOf<String>()
    val cat = crow187Category(feature)
    // Strict per-category acceptance in code.
    if (cat != null) {
        val reqs = CROW19940_ACCEPTANCE[cat.slug]
        if (reqs != null) {
            val missing = reqs.filter { (_, tokens) ->
                tokens.none { code.contains(it, ignoreCase = true) } }
                .map { it.first }
            if (missing.isNotEmpty())
                problems += "بوابة غرض صارمة: «${cat.arabicName}» " +
                    "ينقصها فعلياً في الكود: " +
                    missing.joinToString("، ")
        }
        // Generic task template for a non-task purpose.
        if (cat.slug != "tasks" &&
            listOf("البدء بالمهمة الأولى", "هدف هذا الشهر",
                "مراجعة التقدم الأسبوعي")
                .any { raw.contains(it) })
            problems += "قالب مهام عام لا ينفّذ غرض «" +
                cat.arabicName + "»"
    }
    // Cinema catalog must be a real catalog, not two words.
    if (cat?.slug == "cinema" &&
        Regex("Movie\\s*\\(").findAll(code).count() < 6 &&
        !code.contains("api", ignoreCase = true))
        problems += "كتالوج سينما غير حقيقي: أعمال قليلة بلا مصدر"
    // Distinct screens.
    if (!crow19940DistinctScreens(code))
        problems += "الشاشات لا تختلف فعلياً: التنقل يغيّر " +
            "التحديد فقط والمحتوى نفسه"
    // Dead buttons.
    if (crow19940DeadButtons(raw, code))
        problems += "زر ميت: التطبيق كله مرفوض حتى يُربط كل زر"
    // Rich varied menus.
    val menus = listOf(
        listOf("bottomBar", "BottomNavigation", "NavigationBar",
            "bottomNavigationBar", "renderBottom", "TabBar"),
        listOf("chip", "Chip", "category", "genre", "تصنيف"),
        listOf("EditText", "TextField", "SearchBar", "search"),
        listOf("chunked", "GridView", "LazyVerticalGrid",
            "RecyclerView", "GridLayout", "ListView",
            "LazyColumn"),
        listOf("AlertDialog", "detail", "showModalBottomSheet",
            "Dialog", "Navigator"))
        .count { group -> group.any {
            code.contains(it, ignoreCase = true) } }
    if (menus < 4)
        problems += "قوائم فقيرة/رديئة: لازم قوائم حقيقية " +
            "متنوعة (تنقل وتصنيفات وبحث وبطاقات وتفاصيل)"
    // Luxury professional design.
    val design = listOf(
        listOf("Gradient", "gradient", "hero()"),
        listOf("cornerRadius", "RoundedCorner", "radius",
            "BorderRadius"),
        listOf("shadow", "elevation", "Elevation"),
        listOf("loadArabicFont", "GoogleFonts.cairo",
            "cairoTextTheme", "arabicFont"),
        listOf("iconDrawable", "Icons.", "Icon("),
        listOf("ImageView", "NetworkImage", "AssetImage",
            "Image.", "AsyncImage"),
        listOf("animate", "Animated", "Animation",
            "PageTransition", "transition"),
        listOf("gold", "accent", "primary()", "card()"))
        .count { group -> group.any {
            code.contains(it, ignoreCase = true) } }
    if (design < 6)
        problems += "تصميم رديء: لازم تصميم فخم احترافي " +
            "(تدرجات وبطاقات وخط عربي وأيقونات وصور " +
            "وتنقلات سينمائية)"
    val iconKinds = Regex("iconDrawable\\s*\\(\\s*\"")
        .findAll(raw).count() +
        Regex("Icons\\.(\\w+)").findAll(code)
            .map { it.groupValues[1] }.distinct().count()
    if (iconKinds < 3 && !code.contains("Icons."))
        problems += "أيقونات قليلة/رديئة"
    return problems.distinct()
}

/** Proven real cinema template: catalog with poster art,
 *  search, genre chips, detail, VideoView player (open a
 *  video file/URL the user chooses — no pirated streams),
 *  favourites persisted, truly distinct screens. */
fun crow19940CinemaActivity(name: String,
                            pkg: String = "com.crowbuilt.app"): String {
    val safe = name.replace("\"", " ").ifBlank { "Velora Cinema" }
    return """
package $pkg

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.MediaController
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView

data class Movie(val title: String, val genre: String,
    val year: Int, val rating: Double, val synopsis: String,
    val duration: String)

class MainActivity : Activity() {
    private lateinit var content: LinearLayout
    private lateinit var bottomBar: LinearLayout
    private var screen = 0
    private val screens = listOf("أفلام مختارة وبوسترات " +
        "وتفاصيل ومشغّل", "ابحث عن فيلمك",
        "أعمالك المفضلة محفوظة", "المشغّل")
    private var genre = "الكل"
    private var query = ""
    private var playing: Movie? = null
    private val movies = listOf(
        Movie("ليلة المدينة الذهبية", "دراما", 2024, 8.7,
            "حارس ليلي يكتشف سراً يغيّر حياة المدينة كلها.", "ساعتان"),
        Movie("مطاردة فوق السحاب", "أكشن", 2025, 8.4,
            "طيّار شاب في سباق مع الزمن لإنقاذ رحلة كاملة.", "ساعة و50 دقيقة"),
        Movie("ضحكة على ضفاف النهر", "كوميديا", 2023, 7.9,
            "عائلة كبيرة ورحلة نهرية لا تُنسى.", "ساعة و40 دقيقة"),
        Movie("القلعة الأخيرة", "تاريخي", 2022, 9.0,
            "ملحمة صمود مدينة أمام حصار طويل.", "ساعتان و20 دقيقة"),
        Movie("إشارة من النجوم", "خيال علمي", 2025, 8.8,
            "رسالة غامضة تصل من أعماق الفضاء.", "ساعتان و5 دقائق"),
        Movie("قلب لا ينام", "رومانسي", 2024, 8.1,
            "قصتان تتقاطعان في مدينة لا تنام.", "ساعة و45 دقيقة"),
        Movie("ظل الغراب", "غموض", 2023, 8.6,
            "محقق يطارد لغزاً يبدأ برسالة بلا توقيع.", "ساعة و55 دقيقة"),
        Movie("أبطال الحي الصغير", "عائلي", 2024, 8.2,
            "أطفال الحي يصنعون فيلمهم الأول.", "ساعة و30 دقيقة"))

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
        render()
    }

    private fun favourites(): Set<String> =
        getSharedPreferences("cinema", MODE_PRIVATE)
            .getStringSet("favourites", emptySet()) ?: emptySet()

    private fun toggleFavourite(movie: Movie) {
        val favs = favourites().toMutableSet()
        if (!favs.add(movie.title)) favs.remove(movie.title)
        getSharedPreferences("cinema", MODE_PRIVATE).edit()
            .putStringSet("favourites", favs).apply()
        render()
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
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = CrowDesign.hero()
            setPadding(40, 44, 40, 44) }
        hero.addView(ImageView(this).apply {
            setImageDrawable(CrowDesign.iconDrawable("spark", 110))
            layoutParams = LinearLayout.LayoutParams(110, 110) })
        hero.addView(label("$safe", 32f, CrowDesign.text, true))
        hero.addView(label(screens[screen],
            16f, CrowDesign.text))
        content.addView(hero); animateIn(hero, 0)
        when {
            screen == 0 -> renderHome()
            screen == 1 -> renderSearch()
            screen == 2 -> renderFavourites()
            else -> renderPlayer()
        }
        renderBottom()
    }

    private fun movieCard(movie: Movie): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = CrowDesign.card()
            setPadding(18, 18, 18, 18)
            layoutParams = LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { setMargins(8, 8, 8, 8) }
            setOnClickListener { detail(movie) } }
        val poster = ImageView(this).apply {
            setImageDrawable(CrowDesign.iconDrawable("star", 140))
            scaleType = ImageView.ScaleType.CENTER
            background = CrowDesign.art(movie.title.hashCode())
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 300) }
        card.addView(poster)
        card.addView(label(movie.title, 18f, CrowDesign.text, true))
        card.addView(label(movie.genre + " • " + movie.year +
            " • ★ " + movie.rating, 14f, CrowDesign.gold))
        card.addView(Button(this).apply {
            text = if (movie.title in favourites())
                "✓ في المفضلة" else "أضف إلى المفضلة"
            textSize = 15f
            typeface = CrowDesign.arabicFontBold
            setTextColor(CrowDesign.text)
            background = CrowDesign.ghost()
            setCompoundDrawablesWithIntrinsicBounds(
                CrowDesign.iconDrawable("heart"), null, null, null)
            setOnClickListener { toggleFavourite(movie) } })
        return card
    }

    private fun grid(list: List<Movie>) {
        if (list.isEmpty()) {
            content.addView(label("لا أعمال مطابقة — جرّب بحثاً آخر",
                17f, CrowDesign.gold, true)); return }
        list.chunked(2).forEachIndexed { rowIndex, pair ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL }
            pair.forEach { row.addView(movieCard(it)) }
            if (pair.size == 1) row.addView(View(this),
                LinearLayout.LayoutParams(0, 1, 1f))
            content.addView(row); animateIn(row, rowIndex + 1) }
    }

    private fun renderHome() {
        val genres = listOf("الكل") +
            movies.map { it.genre }.distinct()
        val chipRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL }
        genres.forEach { g ->
            chipRow.addView(Button(this).apply {
                text = g; textSize = 15f
                typeface = CrowDesign.arabicFontBold
                setTextColor(CrowDesign.text)
                background = CrowDesign.chip(g == genre)
                setOnClickListener { genre = g; render() } }) }
        content.addView(HorizontalScrollView(this).apply {
            addView(chipRow); setPadding(0, 16, 0, 8) })
        grid(movies.filter { genre == "الكل" || it.genre == genre })
    }

    private fun renderSearch() {
        val search = EditText(this).apply {
            hint = "ابحث عن فيلم…"; setText(query)
            setTextColor(CrowDesign.text)
            setHintTextColor(CrowDesign.dim)
            background = CrowDesign.input()
            typeface = CrowDesign.arabicFont
            setPadding(28, 24, 28, 24) }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 22, 0, 6) }
        row.addView(search, LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(Button(this).apply {
            text = "بحث"; textSize = 17f
            typeface = CrowDesign.arabicFontBold
            setTextColor(CrowDesign.text)
            background = CrowDesign.primary()
            setCompoundDrawablesWithIntrinsicBounds(
                CrowDesign.iconDrawable("search"), null, null, null)
            setOnClickListener {
                query = search.text.toString().trim(); render() } })
        content.addView(row)
        grid(movies.filter {
            query.isBlank() || it.title.contains(query, true) ||
                it.genre.contains(query, true) })
    }

    private fun renderFavourites() {
        val favs = movies.filter { it.title in favourites() }
        if (favs.isEmpty())
            content.addView(label(
                "لا مفضلة بعد — أضف عملاً من الرئيسية",
                17f, CrowDesign.gold, true))
        else grid(favs)
    }

    private fun renderPlayer() {
        val movie = playing
        content.addView(label(
            movie?.title ?: "اختر عملاً من الرئيسية ثم شغّله",
            22f, CrowDesign.text, true))
        val video = VideoView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 620)
            background = CrowDesign.card() }
        val controller = MediaController(this)
        controller.setAnchorView(video)
        video.setMediaController(controller)
        content.addView(video)
        val url = EditText(this).apply {
            hint = "رابط فيديو تملكه أو مسموح لك بتشغيله…"
            setTextColor(CrowDesign.text)
            setHintTextColor(CrowDesign.dim)
            background = CrowDesign.input()
            typeface = CrowDesign.arabicFont
            setPadding(28, 22, 28, 22) }
        content.addView(url)
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL }
        controls.addView(Button(this).apply {
            text = "تشغيل الرابط"; textSize = 16f
            typeface = CrowDesign.arabicFontBold
            setTextColor(CrowDesign.text)
            background = CrowDesign.primary()
            layoutParams = LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                val u = url.text.toString().trim()
                if (u.startsWith("http")) {
                    video.setVideoURI(Uri.parse(u)); video.start()
                } else Toast.makeText(this@MainActivity,
                    "أدخل رابط فيديو صحيحاً",
                    Toast.LENGTH_SHORT).show() } })
        controls.addView(Button(this).apply {
            text = "فتح ملف فيديو"; textSize = 16f
            typeface = CrowDesign.arabicFontBold
            setTextColor(CrowDesign.text)
            background = CrowDesign.ghost()
            layoutParams = LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .apply { addCategory(Intent.CATEGORY_OPENABLE)
                        type = "video/*" }
                startActivityForResult(intent, 77) } })
        controls.addView(Button(this).apply {
            text = "إيقاف مؤقت"; textSize = 16f
            typeface = CrowDesign.arabicFontBold
            setTextColor(CrowDesign.text)
            background = CrowDesign.ghost()
            layoutParams = LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                if (video.isPlaying) video.pause()
                else { video.seekTo(video.currentPosition)
                    video.start() } } })
        content.addView(controls)
        content.addView(label(
            "المشغّل يشغّل ملفاً أو رابطاً تختاره أنت؛ " +
            "لا بث مقرصن داخل التطبيق.",
            14f, CrowDesign.dim))
        pendingVideo = video
    }

    private var pendingVideo: VideoView? = null

    override fun onActivityResult(requestCode: Int,
                                  resultCode: Int,
                                  data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 77 || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        pendingVideo?.setVideoURI(uri)
        pendingVideo?.start()
    }

    private fun detail(movie: Movie) {
        AlertDialog.Builder(this)
            .setTitle(movie.title)
            .setMessage(movie.genre + " • " + movie.year +
                " • ★ " + movie.rating + "\nالمدة: " +
                movie.duration + "\n\n" + movie.synopsis)
            .setPositiveButton("تشغيل") { _, _ ->
                playing = movie; screen = 3; render() }
            .setNeutralButton(
                if (movie.title in favourites())
                    "إزالة من المفضلة" else "أضف إلى المفضلة")
                { _, _ -> toggleFavourite(movie) }
            .setNegativeButton("إغلاق", null)
            .show()
    }

    private fun renderBottom() {
        bottomBar.removeAllViews()
        listOf("الرئيسية" to "home", "بحث" to "search",
            "المفضلة" to "heart", "المشغّل" to "star")
            .forEachIndexed { i, pair ->
                bottomBar.addView(Button(this).apply {
                    text = pair.first; textSize = 15f
                    typeface = CrowDesign.arabicFontBold
                    setTextColor(CrowDesign.text)
                    background = CrowDesign.chip(i == screen)
                    setCompoundDrawablesWithIntrinsicBounds(
                        CrowDesign.iconDrawable(pair.second),
                        null, null, null)
                    layoutParams = LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    setOnClickListener { screen = i; render() } }) }
    }
}
""".trimIndent() + "\n"
}

/** Rebuild repair: cinema gets the proven cinema template in
 *  the same package; other bases get the navigation shell.
 *  Pure. */
fun crow19940Repair(files: Map<String, String>, appName: String,
                    feature: String): Map<String, String> {
    // 1.99.53: every category has a proven engine now —
    // music/store/maps/… no longer fall into the generic
    // shell the purpose gate then rejects forever.
    if (crow187Category(feature)?.slug != "cinema") {
        val engine = crow19953RepairToCategory(files, appName,
            feature)
        return if (engine != files) engine
            else crow197RepairQuality(files, appName) }
    val entry = files.entries.firstOrNull {
        it.key.endsWith("MainActivity.kt") } ?: return files
    val pkg = Regex("(?m)^\\s*package\\s+([\\w.]+)")
        .find(entry.value)?.groupValues?.get(1)
        ?: "com.crowbuilt.app"
    val out = LinkedHashMap(files)
    out[entry.key] = crow19940CinemaActivity(appName, pkg)
    return out
}

fun crow19940PromptNote(): String =
    "بوابة غرض احترافية صارمة قبل التسليم: قائمة قبول لكل " +
    "فئة تُفحص بالكود لا بالكلمات، سينما لازم كتالوج أفلام " +
    "وبوسترات وبحث وتصنيفات وتفاصيل ومشغّل حقيقي، كل شاشة " +
    "محتوى مختلف فعلياً لا تحديد فقط، زر ميت يرفض التطبيق " +
    "كله، قوائم حقيقية متنوعة وتصميم فخم احترافي بخط عربي " +
    "وأيقونات وصور وتنقلات سينمائية، وإلا إعادة بناء بنفس " +
    "المستودع ولا تسليم قالب عام."
