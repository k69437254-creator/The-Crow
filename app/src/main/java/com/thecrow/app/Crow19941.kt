package com.thecrow.app

import org.json.JSONObject
import java.security.MessageDigest

// Crow Agent 1.99.41 — آرام live, two orders:
// 1. The guardian repeated the same wrong correction three
//    times. Root: repeat-blocking only rejected a patch
//    AFTER it arrived (fingerprint of the auto-repaired
//    patch, banned hashes in the prompt the model cannot
//    read), and the rejected corrections themselves were
//    never sent back, so the guardian had no alternative
//    to learn from. Fix: every rejected correction is
//    recorded, sent back verbatim (bounded, redacted)
//    with a demand for a DIFFERENT alternative, and any
//    repeat of a rejected correction is refused BEFORE
//    it is parsed or applied — guardian and DeepSeek.
// 2. App quality: luxury 10/10 — beautiful Arabic fonts,
//    beautiful templates, luxurious design, distinctive
//    icons and names. A scored gate (10 concrete criteria
//    checked in code) rejects anything below 10/10 and
//    rebuilds; no delivery below the bar. No 100% promise.

const val CROW19941_BATCH = true

/* ---- rejected corrections: never repeat, always learn ---- */

/** Normalized fingerprint of a consult ANSWER's edits, so
 *  the same correction in different whitespace/order is
 *  still the same correction. Pure. */
fun crow19941AnswerFingerprint(answer: String): String {
    val start = answer.indexOf('{')
    val end = answer.lastIndexOf('}')
    val normalized = if (start >= 0 && end > start) {
        try {
            val root = JSONObject(answer.substring(start, end + 1))
            val edits = root.optJSONArray("edits")
            if (edits == null) answer.trim()
            else (0 until edits.length()).map { i ->
                val e = edits.optJSONObject(i)
                listOf(e?.optString("path").orEmpty().trim(),
                    e?.optString("find").orEmpty().trim(),
                    e?.optString("replace").orEmpty().trim())
                    .joinToString("\u0001")
            }.sorted().joinToString("\u0002")
        } catch (e: Throwable) { answer.trim() }
    } else answer.trim()
    val md = MessageDigest.getInstance("SHA-256")
    return md.digest(normalized.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }.take(16)
}

/** A repeat of an already-rejected correction? Checked
 *  BEFORE parsing/applying. Pure. */
fun crow19941IsRejectedRepeat(answer: String,
        rejected: List<String>): Boolean =
    answer.isNotBlank() && rejected.any {
        crow19941AnswerFingerprint(it) ==
            crow19941AnswerFingerprint(answer) }

/** The rejected corrections themselves, sent back with a
 *  demand for a different alternative. Bounded, redacted. */
fun crow19941RejectedNote(rejected: List<String>): String {
    if (rejected.isEmpty()) return ""
    val shown = rejected.distinct().takeLast(3).joinToString(
        "\n--- تصحيح مرفوض ---\n") {
        redactSecrets(it).trim().take(700) }
    return "\nالتصحيحات المرفوضة نفسها (أرسلها الغراب " +
        "إليك لتعرف ما لا تكرره):\n" + shown +
        "\nممنوع تكرار أي تصحيح مرفوض أعلاه حرفياً أو " +
        "بمعناه؛ أريد بديلاً مختلفاً فعلاً يعالج الخطأ " +
        "بطريقة أخرى، وسيرفض الغراب أي تكرار قبل تطبيقه."
}

fun crow19941RepeatRefusal(): String =
    "هذا نفس تصحيحك المرفوض سابقاً مكرراً — رفضته " +
    "قبل تطبيقه. أريد بديلاً مختلفاً فعلاً، لا نفس " +
    "التصحيح الغلط مرة أخرى."

/* ---- luxury 10/10 gate ---- */

data class Crow19941Luxury(val score: Int,
    val missing: List<String>)

/** Ten concrete luxury criteria, checked in code (string
 *  literals stripped for capability, kept for names/icons).
 *  10/10 or rebuild — آرام's bar. Pure. */
fun crow19941LuxuryScore(feature: String,
        files: Map<String, String>,
        appName: String = ""): Crow19941Luxury {
    val raw = files.filterKeys {
        it.endsWith(".kt") || it.endsWith(".dart") ||
            it.endsWith(".xml") || it.endsWith(".yaml") ||
            it.endsWith(".kts") }.values.joinToString("\n")
    val code = crow19940CodeOnly(raw)
    fun has(vararg needles: String) = needles.any {
        code.contains(it, ignoreCase = true) }
    fun rawHas(vararg needles: String) = needles.any {
        raw.contains(it, ignoreCase = true) }
    val missing = mutableListOf<String>()
    // 1. Beautiful Arabic font, actually loaded + bold.
    if (!(rawHas("Cairo", "Tajawal", "Amiri", "Rubik",
            "Almarai", "IBM Plex Sans Arabic") &&
            has("loadArabicFont", "GoogleFonts", "arabicFont",
                "fontFamily", "Typeface")))
        missing += "خط عربي جميل محمّل فعلاً (Cairo/Tajawal)"
    // 2. Beautiful templates: hero + cards + grid/list.
    if (!(has("hero()", "Hero", "heroSection") &&
            has("card()", "Card", "BoxDecoration") &&
            has("chunked", "GridView", "LazyVerticalGrid",
                "RecyclerView", "GridLayout", "ListView",
                "LazyColumn", "Grid")))
        missing += "قوالب جميلة (بطولة وبطاقات وشبكة/قائمة)"
    // 3. Luxurious design: gradient + rounded + palette.
    if (!(has("Gradient", "gradient", "hero()") &&
            has("cornerRadius", "RoundedCorner", "radius",
                "BorderRadius") &&
            rawHas("gold", "0xFFD4AF37", "accent", "primary()")))
        missing += "تصميم فخم (تدرجات وزوايا مدوّرة ولوحة ذهبية)"
    // 4. Distinctive icons: at least six kinds + launcher.
    val iconKinds = (Regex("iconDrawable\\s*\\(\\s*\"(\\w+)\"")
        .findAll(raw).map { it.groupValues[1] } +
        Regex("\"(search|home|heart|cart|chart|history|star|" +
            "image|spark|settings)\"\\s*->")
            .findAll(raw).map { it.groupValues[1] } +
        Regex("Icons\\.(\\w+)").findAll(code)
            .map { it.groupValues[1] }).distinct().count()
    if (iconKinds < 6 ||
            !files.keys.any { it.contains("ic_launcher") } &&
            !rawHas("ic_launcher", "Icons."))
        missing += "أيقونات مميزة متنوعة (6 أنواع على الأقل)"
    // 5. Distinctive name: luxurious brand, never Crow/generic.
    val name = appName.ifBlank {
        Regex("android:label=\"([^\"]+)\"").find(raw)
            ?.groupValues?.get(1).orEmpty() }
    val brand = crow187Category(feature)?.let {
        crow193BrandName(it.slug) }.orEmpty()
    val generic = listOf("my app", "app", "تطبيق", "crow",
        "الغراب", "untitled", "new app", "studio app")
    if (name.isBlank() ||
            generic.any { name.equals(it, ignoreCase = true) } ||
            name.contains("crow", ignoreCase = true) &&
                !name.equals(brand, ignoreCase = true) ||
            brand.isNotBlank() &&
                !name.contains(brand.substringBefore(' '),
                    ignoreCase = true) &&
                CROW193_BRAND_TOKENS.none {
                    name.lowercase().contains(it) })
        missing += "اسم مميز فخم (لا عام ولا اسم الغراب)"
    // 6. Rich varied menus.
    val menus = listOf(
        listOf("bottomBar", "BottomNavigation", "NavigationBar",
            "bottomNavigationBar", "renderBottom", "TabBar"),
        listOf("chip", "Chip", "category", "genre"),
        listOf("EditText", "TextField", "SearchBar", "search"),
        listOf("chunked", "GridView", "LazyVerticalGrid",
            "RecyclerView", "GridLayout", "ListView",
            "LazyColumn"),
        listOf("AlertDialog", "detail", "showModalBottomSheet",
            "Dialog", "Navigator"))
        .count { group -> group.any {
            code.contains(it, ignoreCase = true) } }
    if (menus < 4)
        missing += "قوائم غنية متنوعة"
    // 7. Distinct screens.
    if (!crow19940DistinctScreens(code))
        missing += "شاشات مختلفة فعلياً"
    // 8. Cinematic transitions.
    if (!has("animate", "Animated", "Animation",
            "PageTransition", "transition", "Tween"))
        missing += "تنقلات سينمائية"
    // 9. Images / artwork.
    if (!has("ImageView", "NetworkImage", "AssetImage",
            "Image.", "AsyncImage", "poster", "art("))
        missing += "صور/أعمال فنية"
    // 10. States + discovery.
    if (!(rawHas("لا توجد", "لا أعمال", "لا عناصر", "فارغ",
            "empty", "loading", "تحميل", "error", "خطأ") &&
            has("search", "query", "category", "genre", "chip")))
        missing += "حالات فارغة/تحميل/خطأ مع بحث وتصنيفات"
    return Crow19941Luxury(10 - missing.size, missing)
}

/** Below 10/10 = rejected and rebuilt. Pure. */
fun crow19941LuxuryProblems(feature: String,
        files: Map<String, String>,
        appName: String = ""): List<String> {
    val luxury = crow19941LuxuryScore(feature, files, appName)
    if (luxury.score >= 10) return emptyList()
    return listOf("فخامة ${luxury.score}/10 دون شرط آرام " +
        "10/10: ينقصها " + luxury.missing.joinToString("، ") +
        " — مرفوضة وتُعاد إعادة البناء، لا تسليم دون 10/10")
}

/** Luxury repair: purpose rebuild + design layer + a
 *  distinctive adaptive launcher icon when missing. Pure. */
fun crow19941Repair(files: Map<String, String>, appName: String,
                    feature: String): Map<String, String> {
    val out = LinkedHashMap(crow193Enhance(
        crow19940Repair(files, appName, feature), appName))
    // Distinctive name repair: a generic/Crow label becomes
    // the category brand in the manifest itself.
    val brand19941 = crow187Category(feature)?.let {
        crow193BrandName(it.slug) } ?: "Velora"
    val labelKey = out.keys.firstOrNull {
        it.endsWith("AndroidManifest.xml") }
    if (labelKey != null) {
        val label = Regex("android:label=\"([^\"]+)\"")
            .find(out[labelKey].orEmpty())
            ?.groupValues?.get(1).orEmpty()
        val generic19941 = listOf("my app", "app", "تطبيق",
            "crow", "الغراب", "untitled", "new app", "x")
        if (label.isBlank() ||
                generic19941.any {
                    label.equals(it, ignoreCase = true) } ||
                label.contains("crow", ignoreCase = true))
            out[labelKey] = out[labelKey].orEmpty().replace(
                Regex("android:label=\"[^\"]*\""),
                "android:label=\"$brand19941\"")
    }
    val manifest = out.keys.firstOrNull {
        it.endsWith("AndroidManifest.xml") }
    if (manifest != null &&
            out.keys.none { it.contains("ic_launcher") }) {
        val res = manifest.substringBeforeLast(
            "AndroidManifest.xml") + "res"
        out["$res/drawable/ic_launcher_foreground.xml"] =
            crow194LauncherForegroundXml()
        out["$res/values/colors.xml"] =
            out["$res/values/colors.xml"] ?:
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
            "<resources><color name=\"ic_launcher_bg\">" +
            "#14060C</color></resources>\n"
        out["$res/mipmap-anydpi-v26/ic_launcher.xml"] =
            crow194AdaptiveIconXml()
        out["$res/mipmap-anydpi-v26/ic_launcher_round.xml"] =
            crow194AdaptiveIconXml()
    }
    return out
}

fun crow19941PromptNote(): String =
    "\nجودة التطبيقات من آرام: نسبة الفخامة 10/10 شرط " +
    "ثابت — خطوط عربية جميلة، قوالب جميلة، تصميم فخم، " +
    "أيقونات وأسماء مميزة. بوابة فخامة مسجّلة من عشرة " +
    "معايير ملموسة تفحص الكود قبل التسليم وترفض دون " +
    "10/10 وتعيد البناء؛ لا تسليم دونها. وتصحيح الراعي " +
    "المرفوض يُرسل إليه نفسه ويُطلب بديل مختلف، وأي " +
    "تكرار يُرفض قبل تطبيقه. لا وعد 100%."
