package com.thecrow.app

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

// Crow Agent 1.94.0 — آرام's batch of five (2026-12-25):
// luxurious settings descriptions with no instructions, no black
// band around the composer (chat backdrop flows to the bottom,
// composer's own dark belly kept, bar a little smaller), slimmer
// Settings/My Computer bars, app builds survive a DNS/network
// failure by retrying and resuming when the network returns
// instead of delivering a ZIP substitute, and chat bubble frames
// stay still (settings cards keep their travelling line).

const val CROW194_BATCH = true

/* -------- 1: luxurious descriptions, no instructions -------- */

/** One evocative line per settings slot — what it IS, never how
 *  to use it. No imperatives, no steps, no warnings. */
val CROW194_SETTINGS_DESCRIPTIONS = mapOf(
    "Identity" to "حضورك الثابت في ذاكرة الغراب وندائه",
    "Crow Mind" to "قلب الغراب النابض بالتفكير والتنفيذ",
    "Crow Power" to "قوة احتياطية صامتة لإنقاذ البناء العاثر",
    "Vision" to "عين الغراب التي تقرأ الصور وتفهمها",
    "GitHub Link" to "جسر الغراب إلى مستودعاتك وبنائها",
    "Consent" to "حدود ثقتك ومساحة مبادرة الغراب",
    "Agent Phone" to "رقمك المحفوظ بهدوء لعبور بوابات الدخول",
    "Crow Mail" to "بريد الغراب الخاص، مختوم ومشفر",
    "موصلات التطبيقات" to "كل تطبيقاتك مربوطة رسمياً، والوكيل يستعملها وينفذ أوامرك",
    "Device Files" to "ركن واحد من جهازك يراه الغراب وحده",
    "Model Keys" to "أصوات النماذج الأخرى في متناول الغراب",
    "Media Key" to "لمسة أسرع وأثبت لصناعة الصور والفيديو",
    "Local Log" to "أثر آخر عثرة محفوظ في صمت جهازك",
    "Crow Skills" to "حرفة الغراب المتراكمة وخبرته الحية")

fun crow194SettingsDescription(title: String): String =
    CROW194_SETTINGS_DESCRIPTIONS[title] ?: ""

/** Instruction words that must never appear in a description. */
val CROW194_INSTRUCTION_WORDS = listOf(
    "اضغط", "اربط", "اختر", "اترك", "ضع ", "الصق", "فعّل",
    "أدخل", "اكتب", "ثبّت", "افتح", "جرّب", "تأكد", "يجب",
    "لازم", "حتى ", "بنفسك", "يدك", "أبداً", "فقط")

fun crow194DescriptionIsLuxury(text: String): Boolean =
    text.isNotBlank() && text.length in 12..64 &&
        CROW194_INSTRUCTION_WORDS.none { text.contains(it) }

/* -------- 2+3: slimmer chrome, chat flows to the bottom -------- */

/** Composer outer padding (was 8 all round): a little smaller. */
const val CROW194_COMPOSER_OUTER_H_DP = 8
const val CROW194_COMPOSER_OUTER_V_DP = 4
const val CROW194_COMPOSER_INNER_DP = 4
const val CROW194_COMPOSER_FIELD_MIN_DP = 48
const val CROW194_SEND_BUTTON_DP = 46

/** Settings/My Computer bars: slim luxurious strip (was 11dp
 *  vertical padding, 34dp medallion, 14.5sp label). */
const val CROW194_HEADER_BAR_V_DP = 7
const val CROW194_HEADER_BAR_MEDALLION_DP = 28
const val CROW194_HEADER_BAR_ART_DP = 25
const val CROW194_HEADER_BAR_LABEL_SP = 13.5f

/** The chat backdrop flows behind the composer: no black band. */
const val CROW194_BACKDROP_BEHIND_COMPOSER = true
/** The composer's own dark belly stays exactly as آرام asked. */
const val CROW194_COMPOSER_BELLY_DARK = true

/* -------- 5: bubble frames stay still -------- */

/** Chat bubble frame: the same blood gradient, fixed — آرام:
 *  «لا تجعل قالب الرسائل يدور». Settings cards keep the
 *  travelling line of 1.93 untouched. */
const val CROW194_BUBBLE_BORDER_STATIC = true
const val CROW194_SETTINGS_BORDER_TRAVELLING = true

fun crow194StaticBubbleBorder(radiusDp: Int): Modifier =
    Modifier.drawWithContent {
        drawContent()
        drawRoundRect(
            brush = Brush.linearGradient(listOf(
                Blood.copy(alpha = 0.55f),
                Color(0xFFFF1F3D).copy(alpha = 0.80f),
                Color(0xFF8F0A24).copy(alpha = 0.55f))),
            cornerRadius = CornerRadius(
                radiusDp.dp.toPx(), radiusDp.dp.toPx()),
            style = Stroke(width = 1.2.dp.toPx()))
    }

/* -------- 4: builds survive DNS/network failure -------- */

/** آرام's live case: build_android_app died on «Unable to
 *  resolve host api.github.com» and a ZIP was delivered instead
 *  of a built app. A transient network failure is never a
 *  delivery: retry in the same build, then checkpoint and
 *  resume when the network returns. General for every app
 *  request and every transient cause, not only DNS. */
fun crow194IsTransientBuildError(e: Throwable): Boolean =
    isTransientNetworkError(e)

/** In-build retry waits before checkpointing (ms). */
val CROW194_BUILD_RETRY_DELAYS_MS =
    listOf(5_000L, 15_000L, 30_000L, 60_000L)

/** Durable pending-build checkpoint text: the exact request,
 *  resumed as the same task in the same repo, no substitute. */
fun crow194PendingBuildText(appName: String, feature: String): String =
    "بناء تطبيق «$appName»: $feature — انقطع الاتصال أثناء " +
        "البناء، استأنف build_android_app بنفس الطلب وبنفس " +
        "مستودع المهمة حتى ينجح البناء ويسلّم APK فعلياً؛ " +
        "ممنوع تسليم ZIP أو أي بديل عن التطبيق المبني."

/** Honest result while waiting for the network. Carries the
 *  auto-resume marker the task registry already honours, and
 *  never claims a substitute was delivered. */
fun crow194BuildWaitingText(appName: String): String =
    "انقطع الاتصال أثناء بناء تطبيق «$appName» يا آرام " +
        "(تعذّر الوصول إلى GitHub)، فحفظت البناء نقطةَ " +
        "استئناف وسأستأنفها تلقائياً عند رجوع الشبكة بنفس " +
        "المستودع حتى ينجح ويسلّم APK فعلياً. لم أسلّم ZIP " +
        "ولا أي بديل عن التطبيق."

/** Resume gate: network back, a pending build exists, agent
 *  idle, no stop latch, and this checkpoint not already tried. */
fun crow194ShouldResumeBuild(online: Boolean, pending: String,
                             busy: Boolean, stopLatched: Boolean,
                             checkpointAt: Long,
                             lastTriedAt: Long): Boolean =
    online && pending.isNotBlank() && !busy && !stopLatched &&
        checkpointAt > 0 && checkpointAt != lastTriedAt

/** A ZIP is a delivery only when GitHub was never linked —
 *  never as a substitute for a network failure. */
fun crow194ZipIsDelivery(githubLinked: Boolean,
                         transientFailure: Boolean): Boolean =
    !githubLinked && !transientFailure

/* -------- 6: purpose fidelity + real design (آرام live) -------- */

// «طلبت منه انشاء تطبيق تحليل صور .. صنع Prism Gallery قالباً
// عاماً بلا تحليل صور حقيقي» + «بدون ايقونات وبدون خطوط عربية
// حلوة وبدون تصاميم فخمة» + «سوى مستودعين !!». General gates:
// a built app must implement ITS OWN purpose (capability signals
// in code, not its name/screens text), carry real icons, a real
// Arabic font and a luxury design layer — or it falls back to
// the proven purpose template in the same build.

data class Crow194PurposeFamily(
    val label: String, val triggers: List<String>,
    val groups: List<List<String>>)

val CROW194_PURPOSE_FAMILIES = listOf(
    Crow194PurposeFamily("تحليل صور",
        listOf("تحليل صور", "تحليل الصور", "image analysis",
            "photo analysis", "image recognition"),
        listOf(
            listOf("ACTION_OPEN_DOCUMENT", "GetContent",
                "image/*", "ACTION_PICK", "MediaStore",
                "image_picker", "ImagePicker", "pickImage"),
            listOf("BitmapFactory", "ExifInterface", "exif",
                "decodeStream", "decodeFile", "Image.file",
                "readAsBytes", "dominantColor", "palette"),
            listOf("getPixel", "histogram", "brightness",
                "contrast", "ألوان مهيمنة", "dominant",
                "colorScheme", "quantize", "averageColor"))),
    Crow194PurposeFamily("متجر",
        listOf("متجر", "تسوق", "ecommerce", "store", "shop"),
        listOf(
            listOf("cart", "سلة", "checkout", "طلب"),
            listOf("price", "سعر", "product", "منتج"))),
    Crow194PurposeFamily("خرائط",
        listOf("خرائط", "خريطة", "maps", "navigation"),
        listOf(
            listOf("MapView", "GoogleMap", "FlutterMap",
                "osmdroid", "maplibre", "Leaflet", "خريطة"),
            listOf("marker", "route", "location", "موقع",
                "directions", "مسار"))),
    Crow194PurposeFamily("دردشة",
        listOf("دردشة", "محادثة", "chat", "messenger"),
        listOf(
            listOf("message", "رسالة", "messages"),
            listOf("send", "إرسال", "conversation", "محادثة"))),
    Crow194PurposeFamily("موسيقى",
        listOf("موسيقى", "أغاني", "music", "player"),
        listOf(
            listOf("MediaPlayer", "AudioPlayer", "just_audio",
                "ExoPlayer", "play(", "تشغيل"),
            listOf("playlist", "قائمة تشغيل", "track", "أغنية"))),
    Crow194PurposeFamily("طقس",
        listOf("طقس", "weather"),
        listOf(
            listOf("temperature", "حرارة", "forecast", "توقعات"),
            listOf("api.open-meteo", "openweathermap", "weather",
                "HttpURLConnection", "http.get", "dio"))),
    Crow194PurposeFamily("حاسبة",
        listOf("حاسبة", "calculator"),
        listOf(
            listOf("÷", "divide", "calculate", "عملية"),
            listOf("display", "شاشة", "keypad", "أزرار"))),
    Crow194PurposeFamily("ماسح",
        listOf("ماسح", "سكانر", "scanner"),
        listOf(
            listOf("camera", "كاميرا", "scan", "مسح"),
            listOf("pdf", "document", "مستند", "save"))),
    Crow194PurposeFamily("ترجمة",
        listOf("ترجمة", "translator", "dictionary"),
        listOf(
            listOf("translate", "ترجم", "translation"),
            listOf("language", "لغة", "source", "target"))),
    Crow194PurposeFamily("رسم",
        listOf("رسم", "drawing", "paint"),
        listOf(
            listOf("Canvas", "canvas", "drawPath", "لوحة"),
            listOf("color", "لون", "brush", "سماكة", "stroke"))),
    Crow194PurposeFamily("معرض صور",
        listOf("معرض", "gallery"),
        listOf(
            listOf("image/*", "MediaStore", "photo", "صورة",
                "Image.file", "AssetImage", "NetworkImage"),
            listOf("grid", "شبكة", "album", "ألبوم", "viewer",
                "عارض"))),
    Crow194PurposeFamily("فيديو",
        listOf("فيديو", "video"),
        listOf(
            listOf("VideoView", "ExoPlayer", "video_player",
                "MediaPlayer", "مشغل"),
            listOf("play", "تشغيل", "pause", "seek", "تقديم"))))

/** Purpose problems: every family the request names must show
 *  its real capability signals in code. Pure. */
fun crow194PurposeProblems(feature: String,
                           files: Map<String, String>): List<String> {
    val f = crow162Normalize(feature)
    val src = files.filterKeys {
        it.endsWith(".kt") || it.endsWith(".dart") ||
            it.endsWith(".java") || it.endsWith(".xml") }
        .values.joinToString("\n")
    val problems = mutableListOf<String>()
    for (fam in CROW194_PURPOSE_FAMILIES) {
        val named = fam.triggers.any {
            f.contains(crow162Normalize(it)) }
        if (!named) continue
        val missing = fam.groups.count { group ->
            group.none { src.contains(it, ignoreCase = true) } }
        if (missing > 0)
            problems += "التطبيق لا ينفّذ فكرته فعلياً: «" +
                fam.label + "» بلا وظائفها الحقيقية في الكود"
    }
    return problems
}

/** Design problems: real icons, real Arabic font, luxury layer.
 *  «بدون ايقونات وبدون خطوط عربية حلوة وبدون تصاميم فخمة». Pure. */
fun crow194DesignProblems(files: Map<String, String>): List<String> {
    val src = files.values.joinToString("\n")
    val paths = files.keys.joinToString("\n").lowercase()
    val problems = mutableListOf<String>()
    val hasIcon = paths.contains("ic_launcher") ||
        paths.contains("drawable") ||
        src.contains("Icons.") || src.contains("Icon(") ||
        src.contains("iconDrawable") || src.contains("vector")
    if (!hasIcon) problems += "بلا أيقونات حقيقية"
    val hasArabicFont = listOf("Cairo", "Tajawal", "arabicFont",
        "GoogleFonts", "google_fonts", "IBM Plex Sans Arabic",
        "Almarai", "Rubik").any { src.contains(it) }
    if (!hasArabicFont) problems += "بلا خط عربي مميز"
    val luxury = listOf("Gradient", "gradient", "hero()",
        "Luxury", "luxury", "gold", "ذهبي").count {
        src.contains(it) } >= 2
    if (!luxury) problems += "بلا تصميم فخم"
    return problems
}

/** One build at a time per app identity: parallel attempts of
 *  the same app can never race into two repos. */
val CROW194_BUILD_MUTEX = kotlinx.coroutines.sync.Mutex()

/** Real image-analysis app template: pick a photo, decode it,
 *  compute dominant colours / brightness / contrast from its
 *  pixels, read its EXIF, report + history. Luxury UI on the
 *  shared CrowDesign (icons + Cairo Arabic font). */
fun crow194ImageAnalysisActivity(name: String): String {
    val safe = name.replace("\"", " ")
    return """
    package com.crowbuilt.app

    import android.app.Activity
    import android.content.ClipData
    import android.content.ClipboardManager
    import android.content.Context
    import android.content.Intent
    import android.graphics.Bitmap
    import android.graphics.BitmapFactory
    import android.graphics.Color
    import android.media.ExifInterface
    import android.net.Uri
    import android.os.Bundle
    import android.provider.OpenableColumns
    import android.view.Gravity
    import android.view.View
    import android.widget.Button
    import android.widget.ImageView
    import android.widget.LinearLayout
    import android.widget.ScrollView
    import android.widget.TextView
    import android.widget.Toast
    import kotlin.math.sqrt

    class MainActivity : Activity() {
        private lateinit var content: LinearLayout
        private var report = ""
        private var screen = 0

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
            val bottom = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(16, 12, 16, 20)
                background = CrowDesign.card() }
            listOf("تحليل صورة" to "image", "السجل" to "history")
                .forEachIndexed { i, pair ->
                    bottom.addView(Button(this).apply {
                        text = pair.first; textSize = 16f
                        typeface = CrowDesign.arabicFontBold
                        setTextColor(CrowDesign.text)
                        background = CrowDesign.chip(i == screen)
                        setCompoundDrawablesWithIntrinsicBounds(
                            CrowDesign.iconDrawable(pair.second), null,
                            null, null)
                        layoutParams = LinearLayout.LayoutParams(0,
                            LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        setOnClickListener { screen = i; render() } }) }
            root.addView(bottom)
            setContentView(root); render()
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
                setImageDrawable(CrowDesign.iconDrawable("image", 120))
                layoutParams = LinearLayout.LayoutParams(120, 120) })
            hero.addView(label("$safe", 32f, CrowDesign.text, true))
            hero.addView(label(
                "تحليل حقيقي لصورتك: أبعاد وألوان مهيمنة وسطوع " +
                "وتباين وبيانات EXIF — من الصورة نفسها، على جهازك",
                16f, CrowDesign.text))
            content.addView(hero); animateIn(hero, 0)
            if (screen == 1) { renderHistory(); return }
            content.addView(Button(this).apply {
                text = "اختر صورة وحلّلها"; textSize = 19f
                typeface = CrowDesign.arabicFontBold
                setTextColor(CrowDesign.text)
                background = CrowDesign.primary(); minHeight = 150
                setCompoundDrawablesWithIntrinsicBounds(
                    CrowDesign.iconDrawable("image"), null, null, null)
                setOnClickListener { pickImage() } })
            if (report.isBlank())
                content.addView(label(
                    "لا تحليل بعد — اختر أول صورة وستظهر نتيجتها هنا",
                    17f, CrowDesign.gold, true))
        }

        private fun pickImage() {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "image/*" }
            startActivityForResult(intent, 41)
        }

        override fun onActivityResult(requestCode: Int,
                                      resultCode: Int,
                                      data: Intent?) {
            super.onActivityResult(requestCode, resultCode, data)
            if (requestCode != 41 || resultCode != RESULT_OK) return
            val uri = data?.data ?: return
            analyse(uri)
        }

        private fun fileInfo(uri: Uri): Pair<String, Long> {
            var name = "صورة"; var size = -1L
            contentResolver.query(uri, null, null, null, null)
                ?.use { c ->
                    if (c.moveToFirst()) {
                        val ni = c.getColumnIndex(
                            OpenableColumns.DISPLAY_NAME)
                        val si = c.getColumnIndex(
                            OpenableColumns.SIZE)
                        if (ni >= 0) name = c.getString(ni) ?: name
                        if (si >= 0) size = c.getLong(si) } }
            return name to size
        }

        private fun analyse(uri: Uri) {
            try {
                val (fileName, fileSize) = fileInfo(uri)
                val mime = contentResolver.getType(uri) ?: "image"
                val bounds = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true }
                contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds) }
                val sample = maxOf(1, maxOf(bounds.outWidth,
                    bounds.outHeight) / 256)
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample }
                val bmp = contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts) }
                    ?: throw IllegalStateException("تعذّر فتح الصورة")
                // Dominant colours + brightness/contrast from pixels
                val buckets = HashMap<Int, Int>()
                var lumSum = 0.0; var lumSq = 0.0; var count = 0
                val stepX = maxOf(1, bmp.width / 128)
                val stepY = maxOf(1, bmp.height / 128)
                var y = 0
                while (y < bmp.height) {
                    var x = 0
                    while (x < bmp.width) {
                        val px = bmp.getPixel(x, y)
                        val key = Color.rgb(
                            Color.red(px) / 32 * 32 + 16,
                            Color.green(px) / 32 * 32 + 16,
                            Color.blue(px) / 32 * 32 + 16)
                        buckets[key] = (buckets[key] ?: 0) + 1
                        val lum = 0.299 * Color.red(px) +
                            0.587 * Color.green(px) +
                            0.114 * Color.blue(px)
                        lumSum += lum; lumSq += lum * lum; count++
                        x += stepX }
                    y += stepY }
                val brightness = if (count > 0) lumSum / count else 0.0
                val variance = if (count > 0)
                    lumSq / count - brightness * brightness else 0.0
                val contrast = sqrt(maxOf(0.0, variance))
                val top = buckets.entries
                    .sortedByDescending { it.value }.take(6)
                // EXIF from the image itself
                val exifLines = mutableListOf<String>()
                try {
                    contentResolver.openInputStream(uri)?.use { input ->
                        val exif = ExifInterface(input)
                        listOf(
                            "الكاميرا" to listOf(
                                ExifInterface.TAG_MAKE,
                                ExifInterface.TAG_MODEL)
                                .mapNotNull { exif.getAttribute(it) }
                                .joinToString(" "),
                            "تاريخ الالتقاط" to (exif.getAttribute(
                                ExifInterface.TAG_DATETIME) ?: ""),
                            "فتحة العدسة" to (exif.getAttribute(
                                ExifInterface.TAG_F_NUMBER) ?: ""),
                            "ISO" to (exif.getAttribute(
                                ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)
                                ?: ""),
                            "البعد البؤري" to (exif.getAttribute(
                                ExifInterface.TAG_FOCAL_LENGTH) ?: ""))
                            .filter { it.second.isNotBlank() }
                            .forEach { exifLines += it.first +
                                ": " + it.second } }
                } catch (e: Exception) { }
                val sizeText = when {
                    fileSize < 0 -> "غير معروف"
                    fileSize < 1024 * 1024 ->
                        (fileSize / 1024).toString() + " KB"
                    else -> String.format("%.2f MB",
                        fileSize / 1048576.0) }
                val lines = mutableListOf(
                    "الملف: " + fileName,
                    "النوع: " + mime,
                    "الأبعاد: " + bounds.outWidth + " × " +
                        bounds.outHeight + " بكسل",
                    "الحجم: " + sizeText,
                    "السطوع المتوسط: " +
                        String.format("%.0f", brightness) + " / 255",
                    "التباين: " + String.format("%.0f", contrast),
                    "الألوان المهيمنة: " + top.joinToString("، ") {
                        String.format("#%06X", it.key and 0xFFFFFF) })
                if (exifLines.isEmpty())
                    lines += "بيانات EXIF: لا توجد في هذه الصورة"
                else lines += exifLines
                report = lines.joinToString("\n")
                saveHistory(fileName + " — " + bounds.outWidth +
                    "×" + bounds.outHeight)
                showResult(bmp, top.map { it.key }, lines)
            } catch (e: Exception) {
                Toast.makeText(this,
                    "تعذّر تحليل الصورة: " + (e.message ?: ""),
                    Toast.LENGTH_LONG).show()
            }
        }

        private fun showResult(bmp: Bitmap, colors: List<Int>,
                               lines: List<String>) {
            screen = 0; render()
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = CrowDesign.card()
                setPadding(28, 28, 28, 28) }
            card.addView(ImageView(this).apply {
                setImageBitmap(bmp)
                adjustViewBounds = true
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 640) })
            val swatches = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 18, 0, 6) }
            colors.forEach { c ->
                swatches.addView(View(this).apply {
                    setBackgroundColor(c)
                    layoutParams = LinearLayout.LayoutParams(0, 90, 1f)
                        .apply { setMargins(4, 0, 4, 0) } }) }
            card.addView(swatches)
            lines.forEach { card.addView(
                label(it, 17f, CrowDesign.text)) }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL }
            row.addView(Button(this).apply {
                text = "نسخ التقرير"; textSize = 16f
                typeface = CrowDesign.arabicFontBold
                setTextColor(CrowDesign.text)
                background = CrowDesign.primary()
                layoutParams = LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE)
                        as ClipboardManager
                    cm.setPrimaryClip(
                        ClipData.newPlainText("report", report))
                    Toast.makeText(this@MainActivity, "اننسخ ✓",
                        Toast.LENGTH_SHORT).show() } })
            row.addView(Button(this).apply {
                text = "مشاركة"; textSize = 16f
                typeface = CrowDesign.arabicFontBold
                setTextColor(CrowDesign.text)
                background = CrowDesign.ghost()
                layoutParams = LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    startActivity(Intent.createChooser(
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, report) },
                        "مشاركة التقرير")) } })
            card.addView(row)
            content.addView(card); animateIn(card, 1)
        }

        private fun history(): List<String> =
            getSharedPreferences("analysis", MODE_PRIVATE)
                .getString("items", "")!!.split("\n")
                .filter { it.isNotBlank() }

        private fun saveHistory(entry: String) {
            val items = (listOf(entry) + history()).take(50)
            getSharedPreferences("analysis", MODE_PRIVATE).edit()
                .putString("items", items.joinToString("\n")).apply()
        }

        private fun renderHistory() {
            val items = history()
            if (items.isEmpty()) {
                content.addView(label("لا تحليلات محفوظة بعد",
                    17f, CrowDesign.gold, true)); return }
            items.forEach { item ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    background = CrowDesign.card()
                    setPadding(24, 20, 24, 20) }
                card.addView(ImageView(this).apply {
                    setImageDrawable(
                        CrowDesign.iconDrawable("history", 72))
                    layoutParams = LinearLayout.LayoutParams(72, 72) })
                card.addView(label(item, 17f, CrowDesign.text, true))
                content.addView(card) }
            content.addView(Button(this).apply {
                text = "مسح السجل"; textSize = 16f
                typeface = CrowDesign.arabicFontBold
                setTextColor(CrowDesign.text)
                background = CrowDesign.ghost()
                setOnClickListener {
                    getSharedPreferences("analysis", MODE_PRIVATE)
                        .edit().remove("items").apply(); render() } })
        }
    }
    """.trimIndent() + "\n"
}

/** Luxury adaptive launcher icon shipped in every generated app:
 *  gold spark over deep blood gradient — a real icon, never the
 *  default Android robot. */
fun crow194LauncherForegroundXml(): String =
    "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
    "<vector xmlns:android=" +
    "\"http://schemas.android.com/apk/res/android\"\n" +
    "    android:width=\"108dp\" android:height=\"108dp\"\n" +
    "    android:viewportWidth=\"108\" " +
    "android:viewportHeight=\"108\">\n" +
    "    <path android:fillColor=\"#D4AF37\" " +
    "android:pathData=\"M54,18 L62,46 L90,54 L62,62 L54,90 " +
    "L46,62 L18,54 L46,46 Z\"/>\n" +
    "    <path android:fillColor=\"#E01B3C\" " +
    "android:pathData=\"M54,34 L58,50 L74,54 L58,58 L54,74 " +
    "L50,58 L34,54 L50,50 Z\"/>\n</vector>\n"

fun crow194AdaptiveIconXml(): String =
    "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
    "<adaptive-icon xmlns:android=" +
    "\"http://schemas.android.com/apk/res/android\">\n" +
    "    <background android:drawable=\"@color/ic_launcher_bg\"/>\n" +
    "    <foreground android:drawable=" +
    "\"@drawable/ic_launcher_foreground\"/>\n</adaptive-icon>\n"

/**
 * Background music (آرام live): «اجعل تشغيل الاغاني مستمر بدون
 * انقطاع في الخلفية حين استعمل تطبيق سبوتيفاي او غيره في سطح
 * مكتب الغراب» — music from Spotify or any desktop web app
 * keeps playing uninterrupted in the background while he uses
 * other apps/screens. Root: leaving the desktop app detaches
 * the shared WebView and Chromium pauses media + the page sees
 * document.hidden and stops itself. Fix: on detach and on
 * activity pause the WebView is resumed (onResume +
 * resumeTimers), and this script keeps the page "visible" and
 * re-plays any media element that was playing. The 1.91
 * foreground service keeps the process alive.
 */
fun crow194KeepMediaJs(): String =
    "(function(){try{" +
    "Object.defineProperty(document,'hidden'," +
    "{get:function(){return false;}});" +
    "Object.defineProperty(document,'visibilityState'," +
    "{get:function(){return 'visible';}});" +
    "document.dispatchEvent(new Event('visibilitychange'));" +
    "var els=document.querySelectorAll('audio,video');" +
    "els.forEach(function(e){if(e.dataset.crowWasPlaying" +
    "==='1'&&e.paused){e.play().catch(function(){});}});" +
    "}catch(_){}})();"

/** Remember which media was playing before backgrounding. */
fun crow194MarkMediaJs(): String =
    "(function(){try{document.querySelectorAll('audio,video')" +
    ".forEach(function(e){e.dataset.crowWasPlaying=" +
    "(!e.paused&&!e.ended)?'1':'0';});}catch(_){}})();"

/** Media hosts whose playback must never be interrupted. */
fun crow194IsMediaHost(url: String): Boolean {
    val u = url.lowercase()
    return listOf("spotify", "youtube", "music", "soundcloud",
        "anghami", "deezer", "tidal", "apple.com/music")
        .any { u.contains(it) }
}

/**
 * Plan lock (آرام live): «خطة بدماغه تثبت العمل والهدف الأصلي
 * حتى لا يهلوس ولا ينتقل لمستودع آخر، وتجبره يثبت عليها ولا
 * يغيّر مساره» — generalised to EVERY task, his app example
 * is the acceptance case: ١ one repo only, never a second,
 * never wandering ٢ build files from ready templates adapted
 * ٣ verify the app/features/technical quality ٤ conditions
 * met ٥ push ٦ verify build success, on failure report and
 * fix it himself. Each finished step ✓, never return to a
 * completed step, strict sequence only.
 */
fun crow194AppPlanSteps(): List<String> = listOf(
    "إنشاء مستودع واحد فقط — ممنوع أكثر، وممنوع العمل في مستودع ثانٍ أو التنقل بين المستودعات",
    "بناء ملفات التطبيق بجلب قوالب جاهزة وتعديلها بهويته",
    "التحقق من التطبيق ومزاياه وخصائصه وفنيته",
    "التأكد من استيفاء جميع الشروط",
    "رفع التطبيق إلى المستودع نفسه",
    "التحقق من نجاح البناء — وإن فشل يُخبر ويرجع يصلحه بنفسه حتى ينجح")

/** Locked-goal context injected for every explicit task. */
fun crow194PlanLockContext(goal: String,
                           isAppTask: Boolean): String {
    val steps = if (isAppTask) crow194AppPlanSteps()
        else listOf(
            "تثبيت الهدف الأصلي كما قاله آرام حرفياً",
            "تنفيذ الخطوة الحالية فقط بأداة حقيقية",
            "التحقق من نتيجة الخطوة بدليل قبل التالية",
            "إكمال بقية الخطوات بنفس التسلسل",
            "التحقق النهائي من استيفاء الهدف كاملاً")
    return "\n[خطة مقفلة في دماغك — الهدف الأصلي ثابت لا يتغير " +
        "ولا تهلوس ولا تنتقل لمستودع أو مهمة أخرى ولا تغيّر " +
        "مسارك: «${goal.take(300)}»\n" +
        steps.mapIndexed { i, s -> "${i + 1}- $s" }
            .joinToString("\n") +
        "\nكل خطوة منتهية بعلامة صح ✓ بدليلها، ممنوع الرجوع " +
        "لخطوة مكتملة أو إعادة تنفيذها، وممنوع القفز لخطوة " +
        "لاحقة قبل إتمام الحالية — مشي بتسلسل صحيح صارم " +
        "خطوة خطوة حتى الهدف.]\n"
}

/** Repo lock: once a task pins its repo, writes to any other
 *  repo are refused deterministically. Pure. */
fun crow194RepoLockViolation(lockedRepo: String,
                             toolName: String,
                             repoArg: String): String? {
    if (lockedRepo.isBlank() || repoArg.isBlank()) return null
    if (toolName !in setOf("github_put_file",
            "github_create_branch", "github_delete_file",
            "github_create_repo")) return null
    val locked = lockedRepo.substringAfterLast('/')
        .lowercase()
    val target = repoArg.substringAfterLast('/').lowercase()
    return if (target != locked)
        "قفل الخطة: مهمتك مثبتة على المستودع «$lockedRepo» " +
            "فقط — ممنوع العمل في مستودع آخر «$repoArg» أو " +
            "التنقل بين المستودعات. أكمل خطوتك الحالية في " +
            "مستودعك المثبت."
    else null
}

/** Steps advance forward only; a done step never reopens. */
fun crow194NextStep(current: Int, done: Set<Int>,
                     total: Int): Int {
    var i = current.coerceIn(0, total)
    while (i < total && i in done) i++
    return i
}
