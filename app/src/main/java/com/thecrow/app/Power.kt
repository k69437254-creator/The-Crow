package com.thecrow.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Batch 1.7.0 power layer: strict intent routing, English prompt pipeline
 * with subject verification, YouTube download, public social browsing and
 * the "Android Studio in his mind" APK builder (project generation +
 * GitHub Actions build when linked). Everything here does real work or
 * says honestly why it cannot; nothing is faked.
 */

// ---------- strict intent (anti-hallucination routing) ----------

/** Explicit non-media intents that must never be answered with old media. */
fun strictIntent(text: String): String? {
    // 1.99.23: «لا تصنع تطبيق» is a refusal, not build_apk.
    if (crow19923IsNegationOrCancel(text)) return null
    if (crow19949IsGuardianMention(text)) return null
    val t = text.lowercase()
    return when {
        // 1.99.55: same intent door as the pinned plan —
        // mention/question never builds under an old plan.
        crow187IsAppOrder(text) &&
            (listOf("تطبيق", "ابلكيشن", "برنامج", "apk",
                "android studio", "اندرويد ستوديو")
                .any { t.contains(it) } ||
            Regex("\\bapp\\b").containsMatchIn(t)) ->
            "build_apk"
        // «شغّل أغنية/فيديو» = تشغيل حقيقي بالمحادثة يبقى مشتغلاً،
        // لا تصفح صفحة ثم مغادرتها ولا ادعاء تشغيل.
        isYoutubePlayRequest(text) -> "youtube_play"
        (t.contains("youtube.com") || t.contains("youtu.be")) -> "youtube"
        listOf("twitter.com", "x.com/", "facebook.com", "instagram.com", "t.me/", "tiktok.com")
            .any { t.contains(it) } -> "social"
        else -> null
    }
}

/** طلب تشغيل أغنية/فيديو صريح (رابط يوتيوب أو اسم أغنية/يوتيوب). */
fun isYoutubePlayRequest(text: String): Boolean {
    val t = text.lowercase()
    val play = listOf("شغل", "شغّل", "اسمع", "سمعني", "play")
        .any { t.contains(it) }
    val media = listOf("اغنية", "أغنية", "اغنيه", "فيديو", "مقطع",
        "يوتيوب", "youtube", "youtube.com", "youtu.be", "song", "music")
        .any { t.contains(it) }
    val stop = listOf("اوقف", "أوقف", "وقف", "طفي", "اطفي", "stop")
        .any { t.contains(it) }
    return play && media && !stop
}

fun isPlaybackStopRequest(text: String): Boolean {
    val t = text.lowercase()
    return listOf("اوقف", "أوقف", "وقف", "طفي", "اطفي", "stop")
        .any { t.contains(it) } &&
        listOf("اغنية", "أغنية", "فيديو", "مقطع", "تشغيل", "يوتيوب",
            "song", "music", "video").any { t.contains(it) }
}

/** اسم الأغنية/المقطع من طلب التشغيل بعد حذف كلمات الأمر والحشو. */
fun youtubePlayQuery(text: String): String {
    var q = text
    listOf("شغل لي", "شغّل لي", "شغللي", "شغل", "شغّل", "اسمعني",
        "سمعني", "اسمع", "من يوتيوب", "على يوتيوب", "بال يوتيوب",
        "باليوتيوب", "افتح اليوتيوب", "افتح يوتيوب", "يوتيوب",
        "youtube", "اغنية", "أغنية", "اغنيه", "فيديو", "مقطع",
        "وخليه مشتغل", "خليه مشتغل", "يبقى مشتغل", "play",
        // حشو كلام آرام الطبيعي لا يدخل البحث (سبب فشل «بين ما احدثك
        // شغلي اغنية على ذوقك بس اريدها حلوة»): قصد وسياق لا عنوان.
        "بين ما احدثك", "بين ما أحدثك", "بينما احدثك", "على ذوقك",
        "ع ذوقك", "ذوقك", "بس اريدها حلوة", "اريدها حلوة", "أريدها حلوة",
        "حلوة", "حلوه", "شي حلو", "شيء حلو", "اي شي", "أي شي",
        "اختار انت", "اختر انت", "انت اختار", "براحتك", "كيفك")
        .forEach { q = q.replace(it, " ", ignoreCase = true) }
    q = q.replace(Regex("https?://[^\\s]+"), " ")
    return q.replace(Regex("\\s+"), " ").trim(' ', '،', '.', '؟', '?')
        .removePrefix("و ").trim()
}

/** آرام فوّض الاختيار لذوق الغراب أو لم يسمِّ عنواناً أصلاً. */
fun youtubeDelegatedChoice(text: String): Boolean {
    val t = text.lowercase()
    return listOf("على ذوقك", "ع ذوقك", "ذوقك", "اختار انت", "اختر انت",
        "انت اختار", "براحتك", "اي اغنية", "أي أغنية", "اي شي حلو",
        "شي حلو").any { t.contains(it) } ||
        youtubePlayQuery(text).length < 3
}

/** أغانٍ حلوة يختار منها الغراب بذوقه حين يفوّضه آرام (تدوير باليوم). */
val CROW_TASTE_SONGS = listOf(
    "فيروز نسّم علينا الهوى", "أم كلثوم ألف ليلة وليلة",
    "كاظم الساهر قولي أحبك", "ماجدة الرومي كلمات",
    "عبد الحليم حافظ قارئة الفنجان", "فيروز كيفك إنت",
    "Fairuz Nassam Alayna El Hawa", "Kadim Al Sahir Qouli Ohibbuka")

fun crowTasteSong(nowMs: Long = System.currentTimeMillis()): String =
    CROW_TASTE_SONGS[((nowMs / 86_400_000L) % CROW_TASTE_SONGS.size).toInt()]

/** تصحيح أخطاء إملائية شائعة عربي/إنجليزي قبل البحث (ayes=eyes). */
fun correctSongSpelling(query: String): String {
    var q = " " + query.lowercase() + " "
    mapOf(" ayes " to " eyes ", " eys " to " eyes ", " cloes " to " close ",
        " clos " to " close ", " wen " to " when ", " whn " to " when ",
        " luv " to " love ", " hart " to " heart ", " nite " to " night ",
        " اغنيه " to " أغنية ", " فيروزز " to " فيروز ")
        .forEach { (a, b) -> q = q.replace(a, b) }
    return q.trim()
}

/**
 * صيغ بحث متعددة من طلب واحد: العنوان المصحح، الأصلي، ومع كلمات
 * مساعدة — لا تعذّر بصيغة منسوخة بعد محاولة واحدة. التفويض لذوق
 * الغراب يختار أغنية حلوة بنفسه دون طلب اسم دقيق.
 */
fun youtubeQueryVariants(text: String): List<String> {
    if (youtubeDelegatedChoice(text)) {
        val pick = crowTasteSong()
        return listOf(pick, "$pick official audio", "فيروز نسّم علينا الهوى")
            .distinct()
    }
    val raw = youtubePlayQuery(text)
    val fixed = correctSongSpelling(raw)
    return listOf(fixed, raw, "$fixed song", "$fixed official audio",
        "$fixed lyrics").map { it.trim() }
        .filter { it.length >= 2 }.distinct()
}

fun youtubeId(url: String): String? =
    Regex("(?:youtube\\.com/(?:watch\\?v=|shorts/|embed/|live/)|youtu\\.be/)([A-Za-z0-9_-]{6,20})")
        .find(url)?.groupValues?.get(1)

// ---------- English prompt pipeline ----------

/** Common Arabic subjects -> exact English, so generation never guesses. */
val SUBJECT_EN = mapOf(
    "بقرة" to "cow", "دجاجة" to "chicken", "ديك" to "rooster", "حصان" to "horse",
    "كلب" to "dog", "قطة" to "cat", "قط" to "cat", "غراب" to "black crow",
    "أسد" to "lion", "نمر" to "tiger", "فيل" to "elephant", "ذئب" to "wolf",
    "ثعلب" to "fox", "دب" to "bear", "غزال" to "deer", "جمل" to "camel",
    "خروف" to "sheep", "ماعز" to "goat", "أرنب" to "rabbit", "بطة" to "duck",
    "نسر" to "eagle", "صقر" to "falcon", "سمكة" to "fish", "قرش" to "shark",
    "حوت" to "whale", "دولفين" to "dolphin", "فراشة" to "butterfly",
    "شجرة" to "tree", "وردة" to "rose flower", "جبل" to "mountain",
    "بحر" to "sea", "نهر" to "river", "صحراء" to "desert", "قمر" to "moon",
    "شمس" to "sun", "نجوم" to "stars", "مدينة" to "city", "قرية" to "village",
    "بيت" to "house", "قلعة" to "castle", "جسر" to "bridge", "سيارة" to "car",
    "طائرة" to "airplane", "سفينة" to "ship", "قطار" to "train",
    "رجل" to "man", "امرأة" to "woman", "طفل" to "child", "فتاة" to "girl",
    "محارب" to "warrior", "فارس" to "knight", "تنين" to "dragon",
    "روبوت" to "robot", "وحش" to "monster", "شبح" to "ghost",
    "حاسبة" to "calculator", "هاتف" to "smartphone", "حاسوب" to "computer"
)

/** ML Kit label keywords that prove the subject is really in the image. */
val SUBJECT_LABELS = mapOf(
    "cow" to listOf("cow", "cattle", "bull", "livestock", "dairy"),
    "chicken" to listOf("chicken", "rooster", "hen", "poultry", "bird"),
    "horse" to listOf("horse", "stallion", "mare"),
    "dog" to listOf("dog", "puppy"),
    "cat" to listOf("cat", "kitten"),
    "lion" to listOf("lion"), "tiger" to listOf("tiger"),
    "elephant" to listOf("elephant"), "wolf" to listOf("wolf", "dog"),
    "fox" to listOf("fox"), "bear" to listOf("bear"),
    "camel" to listOf("camel"), "sheep" to listOf("sheep", "lamb"),
    "goat" to listOf("goat"), "rabbit" to listOf("rabbit", "bunny"),
    "duck" to listOf("duck", "bird"), "eagle" to listOf("eagle", "bird"),
    "falcon" to listOf("falcon", "bird", "hawk"),
    "fish" to listOf("fish"), "shark" to listOf("shark"),
    "whale" to listOf("whale"), "dolphin" to listOf("dolphin"),
    "butterfly" to listOf("butterfly", "insect"),
    "tree" to listOf("tree", "plant"), "mountain" to listOf("mountain"),
    "sea" to listOf("sea", "ocean", "water"), "desert" to listOf("desert", "sand"),
    "moon" to listOf("moon"), "city" to listOf("city", "building", "skyscraper"),
    "house" to listOf("house", "building"), "castle" to listOf("castle", "building"),
    "bridge" to listOf("bridge"), "car" to listOf("car", "vehicle"),
    "airplane" to listOf("airplane", "aircraft", "plane"),
    "ship" to listOf("ship", "boat"), "train" to listOf("train"),
    "man" to listOf("man", "person", "male"), "woman" to listOf("woman", "person", "female"),
    "child" to listOf("child", "person", "kid"), "girl" to listOf("girl", "person"),
    "dragon" to listOf("dragon"), "robot" to listOf("robot"),
    "black crow" to listOf("crow", "bird", "raven")
)

/** The known English subject inside a prompt, or null. Pure/testable. */
fun knownSubjectEn(prompt: String): String? {
    val t = prompt.lowercase()
    SUBJECT_EN.entries.firstOrNull { t.contains(it.key) }?.let { return it.value }
    return SUBJECT_LABELS.keys.firstOrNull { Regex("\\b${Regex.escape(it)}\\b").containsMatchIn(t) }
}

/** True when image labels prove the requested subject (or it is unknowable). */
fun labelsMatchSubject(labels: List<String>, promptEn: String): Boolean {
    val subject = knownSubjectEn(promptEn) ?: return true
    val keys = SUBJECT_LABELS[subject] ?: return true
    val joined = labels.joinToString(" ").lowercase()
    return keys.any { joined.contains(it) }
}

/**
 * Turn آرام's Arabic subject into a precise English generation prompt.
 * Dictionary first (exact), free translation second, never raw Arabic to
 * the image model (that is what produced a woman for "بقرة").
 */
suspend fun englishPrompt(raw: String): String {
    val subject = raw.trim().ifBlank { "black crow" }
    val known = knownSubjectEn(subject)
    val base = when {
        known != null && subject.length <= 40 -> "a single $known"
        subject.any { it in '\u0600'..'\u06FF' } -> {
            val translated = runCatching { ExtraNet.translate(subject.take(300), "ar|en") }
                .getOrDefault("")
                .takeIf { it.isNotBlank() && !it.contains("فشل") && it.any { c -> c in 'a'..'z' } }
            translated ?: known?.let { "a single $it" } ?: "a single black crow"
        }
        else -> subject
    }
    val people = listOf("man", "woman", "child", "girl", "person", "warrior", "knight",
        "رجل", "امرأة", "طفل", "فتاة", "محارب", "فارس").any { subject.lowercase().contains(it) }
    return base.trim().trimEnd('.') +
        ", main subject clearly visible in the center, full subject in frame, " +
        "photorealistic, sharp detail, natural lighting" +
        (if (people) "" else ", no people, no person, no woman, no man") +
        ", no text, no watermark, no logo"
}

// ---------- YouTube download (real streams, honest limits) ----------

data class YtFormat(val url: String, val mime: String, val quality: String, val audioOnly: Boolean)

/** Parse ANDROID_VR player response formats. Pure/testable. */
fun parseYoutubeFormats(json: String): Pair<String, List<YtFormat>> {
    val root = JSONObject(json)
    val title = root.optJSONObject("videoDetails")?.optString("title") ?: ""
    val sd = root.optJSONObject("streamingData") ?: return title to emptyList()
    val out = mutableListOf<YtFormat>()
    val muxed = sd.optJSONArray("formats")
    if (muxed != null) for (i in 0 until muxed.length()) {
        val f = muxed.getJSONObject(i); val url = f.optString("url")
        if (url.isNotBlank()) out.add(YtFormat(url, f.optString("mimeType"),
            f.optString("qualityLabel").ifBlank { "video" }, false))
    }
    val adaptive = sd.optJSONArray("adaptiveFormats")
    if (adaptive != null) for (i in 0 until adaptive.length()) {
        val f = adaptive.getJSONObject(i); val url = f.optString("url")
        val mime = f.optString("mimeType")
        if (url.isNotBlank() && mime.startsWith("audio/mp4"))
            out.add(YtFormat(url, mime, "audio ${f.optInt("bitrate") / 1000}kbps", true))
    }
    return title to out
}

/** Playability reason from a player response. Pure/testable. */
fun youtubePlayability(json: String): String = try {
    val ps = JSONObject(json).optJSONObject("playabilityStatus")
    listOf(ps?.optString("status").orEmpty(), ps?.optString("reason").orEmpty())
        .filter { it.isNotBlank() }.joinToString(": ")
} catch (e: Throwable) { "" }

suspend fun youtubeDownload(store: CrowStore, url: String, audioOnly: Boolean): CreatedMedia {
    val id = youtubeId(url) ?: throw IllegalStateException("رابط يوتيوب غير مفهوم: $url")
    // Public metadata first: proves public vs private without guessing.
    var publicTitle = ""
    try {
        val enc = URLEncoder.encode("https://www.youtube.com/watch?v=$id", "UTF-8")
        val (oc, ob) = Http.request("https://www.youtube.com/oembed?url=$enc&format=json", timeoutMs = 20000)
        if (oc in 200..299) publicTitle =
            runCatching { JSONObject(ob).optString("title") }.getOrDefault("")
    } catch (e: Throwable) { }
    val clients = listOf(
        Triple("ANDROID_VR", "1.56.21", "com.google.android.apps.youtube.vr.oculus/1.56.21"),
        Triple("ANDROID", "19.09.37", "com.google.android.youtube/19.09.37"),
        Triple("IOS", "19.09.3", "com.google.ios.youtube/19.09.3"),
        Triple("TVHTML5", "7.20240724.13.00", "Mozilla/5.0 (SMART-TV; Linux; Tizen 6.5)"),
        Triple("WEB", "2.20240726.00.00", "Mozilla/5.0 (Linux; Android 14) Chrome/131 Mobile Safari/537.36"))
    var title = publicTitle; var formats: List<YtFormat> = emptyList(); var reason = ""
    for ((client, version, ua) in clients) {
        try {
            val body = JSONObject().put("videoId", id).put("context", JSONObject().put("client",
                JSONObject().put("clientName", client).put("clientVersion", version)
                    .put("hl", "en").put("gl", "US"))).toString()
            val (code, resp) = Http.request(
                "https://www.youtube.com/youtubei/v1/player?prettyPrint=false",
                "POST", body, mapOf("Content-Type" to "application/json", "User-Agent" to ua), 30000)
            if (code !in 200..299) { reason = "HTTP $code ($client)"; continue }
            val (t, f) = parseYoutubeFormats(resp)
            if (t.isNotBlank()) title = t
            if (f.isNotEmpty()) { formats = f; break }
            val pr = youtubePlayability(resp)
            if (pr.isNotBlank()) reason = pr
        } catch (e: Throwable) { reason = e.message ?: e.javaClass.simpleName }
    }
    val chosen = formats.firstOrNull { it.audioOnly == audioOnly } ?: formats.firstOrNull()
        ?: throw IllegalStateException(
            if (publicTitle.isNotBlank())
                "الفيديو «$publicTitle» عام فعلاً، بس يوتيوب منع جلب البث من هذا الجهاز/الشبكة" +
                (if (reason.isNotBlank()) " ($reason)" else "") +
                " — غالباً تأكيد ضد الروبوت. جرّب من شبكة ثانية أو VPN بدولة ثانية، ولا أتجاوز حماية يوتيوب."
            else "تعذّر جلب بث هذا الفيديو" +
                (if (reason.isNotBlank()) " ($reason)" else "") +
                ". قد يكون خاصاً/محذوفاً/مقيداً. لم أنزّل شيئاً.")
    val dir = File(store.computer, "workspace/output").apply { mkdirs() }
    val ext = if (chosen.audioOnly) "m4a" else "mp4"
    val f = File(dir, "crow_youtube_${System.currentTimeMillis()}.$ext")
    withContext(Dispatchers.IO) {
        val conn = URL(chosen.url).openConnection() as HttpURLConnection
        conn.connectTimeout = 30000; conn.readTimeout = 120000
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) Chrome/131 Mobile Safari/537.36")
        try {
            val c = conn.responseCode
            if (c !in 200..299) throw IllegalStateException("فشل تنزيل البث (HTTP $c).")
            var total = 0L; val max = 300L * 1024 * 1024
            conn.inputStream.buffered().use { input ->
                f.outputStream().buffered().use { out ->
                    val buf = ByteArray(1024 * 1024); var r = input.read(buf)
                    while (r > 0) {
                        total += r
                        if (total > max) { f.delete()
                            throw IllegalStateException("الفيديو أكبر من 300MB فأُوقف التنزيل.") }
                        out.write(buf, 0, r); r = input.read(buf)
                    }
                }
            }
        } finally { conn.disconnect() }
    }
    if (!f.exists() || f.length() < 10_000) { f.delete()
        throw IllegalStateException("التنزيل لم يكتمل بملف صالح.") }
    store.rememberVisual("فيديو يوتيوب", title.ifBlank { id })
    return CreatedMedia(f, if (chosen.audioOnly) "audio" else "video",
        "نُزّل من يوتيوب فعلياً: ${title.ifBlank { id }} (${chosen.quality}، ${f.length() / 1024}KB). " +
            "استعمله بما يسمح به صاحب الحقوق وشروط المنصة.")
}

/** أول نتيجة بحث يوتيوب عامة لاسم أغنية/مقطع، أو null بصدق. */
/** أول نتائج بحث يوتيوب الحقيقية (حتى 5) بصيغة بحث واحدة. */
suspend fun youtubeSearchIds(query: String): List<String> =
    searchYouTubeReal(query).map { it.id }.take(5)

suspend fun youtubeSearchFirst(query: String): String? =
    youtubeSearchIds(query).firstOrNull()

/**
 * تشغيل حقيقي: يجلب بث الفيديو المدمج (صورة+صوت) ويرسله مشغّلاً
 * داخل المحادثة بصوت كامل ويبقى يعيد نفسه حتى يوقفه آرام بضغطة
 * عليه أو بقول «أوقف الأغنية». لا يفتح صفحة متصفح ولا يغادرها،
 * وحالة «يشتغل الآن» تظهر من المشغّل نفسه عند بدء العرض فعلياً.
 */
suspend fun youtubePlay(store: CrowStore, urlOrQuery: String): CreatedMedia {
    val direct = youtubeId(urlOrQuery)
    // فهم قصد وسياق وأخطاء إملائية وتفويض ذوق: صيغ بحث متعددة ونتائج
    // متعددة تُجرَّب فعلياً، ولا طلب اسم دقيق إلا بعد فشلها كلها بصدق.
    val variants = if (direct != null) listOf(urlOrQuery)
        else youtubeQueryVariants(urlOrQuery)
    val candidateIds = linkedSetOf<String>()
    if (direct != null) candidateIds += direct
    else for (variant in variants) {
        candidateIds += youtubeSearchIds(variant)
        if (candidateIds.size >= 5) break
    }
    var lastError = ""
    for (id in candidateIds.take(5)) {
        try {
            val made = youtubeDownload(store,
                "https://www.youtube.com/watch?v=$id", false)
            val chosen = if (youtubeDelegatedChoice(urlOrQuery))
                "اخترت لك على ذوقي يا آرام 🎵 " else ""
            return CreatedMedia(made.file, "video",
                "▶ $chosen${made.note} يشتغل هسه قدامك بالمحادثة بصوته " +
                    "ويبقى مشتغلاً ويعيد نفسه حتى توقفه: اضغط عليه " +
                    "للإيقاف/التشغيل أو قلّي «أوقف الأغنية». ما غادرت المقطع.")
        } catch (e: Throwable) {
            lastError = e.message ?: e.javaClass.simpleName
        }
    }
    throw IllegalStateException(
        "جرّبت فعلياً ${variants.size} صيغ بحث (${variants.joinToString("، ")}) " +
            "و${candidateIds.size} نتائج يوتيوب وما اشتغلت وحدة هسه" +
            (if (lastError.isNotBlank()) " — آخر سبب: $lastError" else "") +
            ". جرّب بعد شوية أو دزلي رابط المقطع وأشغّله فوراً.")
}

// ---------- public social browsing (open content only) ----------

fun socialPlatform(url: String): String = when {
    url.contains("t.me/") || url.contains("telegram.me/") -> "telegram"
    url.contains("tiktok.com") -> "tiktok"
    url.contains("instagram.com") -> "instagram"
    url.contains("facebook.com") || url.contains("fb.watch") -> "facebook"
    url.contains("twitter.com") || url.contains("x.com/") -> "x"
    else -> "web"
}

/** Read a public social link without any account. Honest when walled. */
suspend fun socialFetch(url: String): String {
    val platform = socialPlatform(url)
    val enc = URLEncoder.encode(url, "UTF-8")
    // Official public oEmbed first where it exists without a token.
    val oembed = when (platform) {
        "tiktok" -> "https://www.tiktok.com/oembed?url=$enc"
        "x" -> "https://publish.twitter.com/oembed?url=$enc"
        else -> null
    }
    if (oembed != null) {
        val (code, body) = Http.request(oembed, timeoutMs = 25000)
        if (code in 200..299 && body.isNotBlank()) {
            val o = runCatching { JSONObject(body) }.getOrNull()
            if (o != null) return buildString {
                append("محتوى عام من $platform (دون ربط حساب):\n")
                o.optString("title").ifBlank { null }?.let { append("العنوان: $it\n") }
                o.optString("author_name").ifBlank { null }?.let { append("الناشر: $it\n") }
                o.optString("author_url").ifBlank { null }?.let { append("حسابه: $it\n") }
                append("الرابط: $url")
            }
        }
    }
    if (platform == "telegram") {
        val channel = url.substringAfter("t.me/").substringBefore('/').substringBefore('?')
        if (channel.isNotBlank() && !channel.startsWith("+")) {
            val (code, html) = Http.request("https://t.me/s/$channel", timeoutMs = 25000)
            if (code in 200..299) {
                val posts = Regex("(?s)tgme_widget_message_text[^>]*>(.*?)</div>")
                    .findAll(html).map { stripHtml(it.groupValues[1]) }
                    .filter { it.isNotBlank() }.toList().takeLast(8)
                if (posts.isNotEmpty())
                    return "آخر منشورات قناة تيليغرام العامة @$channel (دون ربط):\n\n" +
                        posts.joinToString("\n\n—\n\n").take(12000) + "\n\nالمصدر: https://t.me/s/$channel"
            }
        }
    }
    // Generic public page read; login/CAPTCHA walls are reported, never bypassed.
    val page = WebTools.fetch(url)
    return if (page.contains("محمية بتسجيل دخول"))
        "هذا المحتوى في $platform خلف تسجيل دخول/حاجز، ولا أتجاوزه. " +
            "افتحه بنافذة تسجيل الدخول وسجّل بنفسك، أو أرسل رابطاً عاماً مفتوحاً.\nالرابط: $url"
    else page
}

// ---------- Android Studio in his mind: real APK project + build ----------

/** 1.45 acceptance (آرام's CrowTube screenshot): a built app must really
 *  DO its job. Recognised kinds get a real functional template; anything
 *  else is marked unsupported so the completeness gate refuses delivery
 *  instead of shipping an empty description+save-note shell. */
fun crow145AppKind(feature: String): String = crow150AppKind(feature)

/** Files of a complete, buildable Android project (plain Activity, no deps). */
fun androidProjectFiles(appName: String, feature: String,
                        forceWorkspace: Boolean = false):
        Map<String, String> {
    val safeName = appName.ifBlank { "CrowApp" }.take(40)
    val kind = if (forceWorkspace) "workspace"
        else crow145AppKind(feature)
    val spec = crow150SpecFromRequest(safeName, feature)
    val main = when (kind) {
        "calculator" -> calculatorActivity(safeName)
        "youtube_downloader" -> youtubeDownloaderActivity(safeName)
        "converter" -> crow150ConverterActivity(safeName)
        "image_analysis" -> crow194ImageAnalysisActivity(safeName)
        "cinema" -> crow19940CinemaActivity(safeName)
        // 1.99.53: known category = proven category engine
        // (music player, store cart, weather fetch, vault…)
        // from the FIRST build, never the generic workspace
        // template the purpose gate rejects (Echo Music).
        "workspace", "custom", "notes", "timer" -> {
            val cat = crow187Category(feature)
            if (cat != null && cat.slug != "cinema")
                crow19953CategoryActivity(safeName, cat.slug,
                    cat.screens)
            else crow150WorkspaceActivity(safeName, spec) }
        else -> crow150WorkspaceActivity(safeName, spec)
    }
    val files = linkedMapOf(
        "settings.gradle.kts" to """
            pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
            dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
                repositories { google(); mavenCentral() } }
            rootProject.name = "${safeName.filter { it.isLetterOrDigit() }.ifBlank { "LuxuryApp" }}"
            include(":app")
        """.trimIndent() + "\n",
        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.7.3" apply false
                id("org.jetbrains.kotlin.android") version "2.0.21" apply false
            }
        """.trimIndent() + "\n",
        "gradle.properties" to "org.gradle.jvmargs=-Xmx2g\nandroid.useAndroidX=true\nkotlin.code.style=official\n",
        "app/build.gradle.kts" to """
            plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
            android {
                namespace = "com.crowbuilt.app"
                compileSdk = 35
                defaultConfig {
                    applicationId = "com.crowbuilt.app"
                    minSdk = 26
                    targetSdk = 35
                    versionCode = 1
                    versionName = "1.0"
                }
                buildTypes { getByName("release") { isMinifyEnabled = false } }
                compileOptions { sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17 }
                kotlinOptions { jvmTarget = "17" }
            }
            dependencies { implementation("androidx.core:core-ktx:1.15.0")
                testImplementation("junit:junit:4.13.2") }
        """.trimIndent() + "\n",
        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                ${spec.permissions.joinToString("\n                ") {
                    "<uses-permission android:name=\"android.permission.$it\" />" }}
                <application android:label="$safeName" android:icon="@mipmap/ic_launcher" android:roundIcon="@mipmap/ic_launcher_round" android:theme="@android:style/Theme.Material.NoActionBar"
                    android:supportsRtl="true" android:usesCleartextTraffic="false">
                    <activity android:name=".MainActivity" android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",
        "app/src/main/res/drawable/ic_launcher_foreground.xml" to crow194LauncherForegroundXml(),
        "app/src/main/res/values/colors.xml" to "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources><color name=\"ic_launcher_bg\">#14060C</color></resources>\n",
        "app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml" to crow194AdaptiveIconXml(),
        "app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml" to crow194AdaptiveIconXml(),
        "app/src/main/java/com/crowbuilt/app/MainActivity.kt" to main,
        "app/src/main/java/com/crowbuilt/app/CrowDesign.kt" to crow145DesignTokensKt(),
        "app/src/main/java/com/crowbuilt/app/AppLogic.kt" to crow150AppLogicKt(kind),
        "app/src/test/java/com/crowbuilt/app/AppLogicTest.kt" to crow150AppLogicTestKt(),
        "SPEC.md" to crow150SpecMarkdown(spec),
        ".github/workflows/android.yml" to crow148WorkflowYaml(),
        "gradle/wrapper/gradle-wrapper.properties" to GRADLE_WRAPPER_PROPERTIES,
        "gradlew" to GRADLEW_SCRIPT,
        "README.md" to "# $safeName\n\nCrafted for آرام أويال.\nFeature: $feature\n"
    )
    // 1.97: single-purpose templates are one screen — wrap them
    // in the real multi-screen navigation shell by construction
    // so the proven template never rejects itself at the gate
    // (Somnia root). Workspace/YouTube already navigate.
    // 1.99.53: the category engine already navigates with
    // distinct screens — never wrap it in a second shell.
    val engineUsed19953 = kind in setOf("workspace", "custom",
        "notes", "timer") &&
        crow187Category(feature)?.let {
            it.slug != "cinema" } == true
    val baseFiles = if (!engineUsed19953 &&
            kind in setOf("calculator", "notes", "timer",
            "converter", "image_analysis"))
        crow197InjectNavigation(files, safeName)
    else files
    // 1.99.55: unique package per app — generated apps
    // coexist on the phone instead of replacing each other.
    return crow19955ApplyUniquePackage(baseFiles, safeName,
        feature)
}

private fun calculatorActivity(name: String): String = """
    package com.crowbuilt.app

    import android.app.Activity
    import android.graphics.Color
    import android.os.Bundle
    import android.view.Gravity
    import android.widget.Button
    import android.widget.GridLayout
    import android.widget.LinearLayout
    import android.widget.TextView

    class MainActivity : Activity() {
        private var display: TextView? = null
        private var current = ""
        private var stored = 0.0
        private var op = ""
        private var fresh = true

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            val root = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(CrowDesign.bg); setPadding(36, 48, 36, 36)
            }
            root.addView(TextView(this).apply {
                text = "$name"; textSize = 26f; setTextColor(CrowDesign.accent)
                gravity = Gravity.CENTER
            })
            display = TextView(this).apply {
                text = "0"; textSize = 44f; setTextColor(CrowDesign.text)
                gravity = Gravity.END; setPadding(16, 48, 16, 48)
            }
            root.addView(display)
            val grid = GridLayout(this).apply { columnCount = 4 }
            val keys = listOf("C", "÷", "×", "⌫", "7", "8", "9", "-",
                "4", "5", "6", "+", "1", "2", "3", "=", "0", ".", "%", "±")
            for (key in keys) {
                val b = Button(this).apply {
                    text = key; textSize = 22f
                    setTextColor(if (key in listOf("C", "÷", "×", "-", "+", "="))
                        CrowDesign.accent else CrowDesign.text)
                    background = CrowDesign.ghost()
                    setOnClickListener { press(key) }
                }
                grid.addView(b, GridLayout.LayoutParams().apply {
                    width = 0; height = 170
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(6, 6, 6, 6)
                })
            }
            root.addView(grid)
            setContentView(root)
        }

        private fun show(v: String) { display?.text = v }
        private fun fmt(v: Double): String =
            if (v == v.toLong().toDouble() && kotlin.math.abs(v) < 1e15) v.toLong().toString()
            else v.toString()

        private fun press(key: String) {
            when {
                key == "C" -> { current = ""; stored = 0.0; op = ""; fresh = true; show("0") }
                key == "⌫" -> { current = current.dropLast(1); show(current.ifBlank { "0" }) }
                key == "±" -> { val v = -(current.toDoubleOrNull() ?: 0.0); current = fmt(v); show(current) }
                key == "%" -> { val v = (current.toDoubleOrNull() ?: 0.0) / 100.0; current = fmt(v); show(current) }
                key in listOf("+", "-", "×", "÷") -> {
                    // 1.99.55: chain — 2+3+4=9, not 7.
                    val cur = current.toDoubleOrNull()
                    stored = if (op.isNotBlank() && cur != null &&
                        !fresh) when (op) {
                        "+" -> stored + cur
                        "-" -> stored - cur
                        "×" -> stored * cur
                        "÷" -> if (cur == 0.0) Double.NaN
                            else stored / cur
                        else -> cur }
                    else cur ?: stored
                    if (stored.isNaN()) { show("خطأ"); current = "" }
                    else { current = fmt(stored); show(current) }
                    op = key; fresh = true
                }
                key == "=" -> {
                    val rhs = current.toDoubleOrNull() ?: 0.0
                    val result = when (op) {
                        "+" -> stored + rhs; "-" -> stored - rhs
                        "×" -> stored * rhs; "÷" -> if (rhs == 0.0) Double.NaN else stored / rhs
                        else -> rhs
                    }
                    current = if (result.isNaN()) "" else fmt(result)
                    show(if (result.isNaN()) "خطأ" else current)
                    op = ""; fresh = true
                }
                else -> {
                    if (fresh) { current = ""; fresh = false }
                    if (key == "." && current.contains(".")) return
                    current += key; show(current)
                }
            }
        }
    }
""".trimIndent() + "\n"

private fun unsupportedActivity(name: String, feature: String): String = """
    package com.crowbuilt.app
    // CROW_UNSUPPORTED_TEMPLATE: no real functional template for this
    // request yet. The completeness gate must refuse delivery; the agent
    // writes the real implementation itself instead of shipping a shell.
    class MainActivity
""".trimIndent() + "\n"

/** Real notes app: add/list/delete persisted notes. */
private fun notesActivity(name: String): String = """
    package com.crowbuilt.app

    import android.app.Activity
    import android.graphics.Color
    import android.os.Bundle
    import android.view.Gravity
    import android.widget.Button
    import android.widget.EditText
    import android.widget.LinearLayout
    import android.widget.ScrollView
    import android.widget.TextView

    class MainActivity : Activity() {
        private lateinit var listBox: LinearLayout
        private lateinit var input: EditText

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            val root = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(CrowDesign.bg); setPadding(40, 56, 40, 40)
            }
            root.addView(TextView(this).apply {
                text = "$name"; textSize = 28f
                setTextColor(CrowDesign.accent); gravity = Gravity.CENTER
            })
            input = EditText(this).apply {
                hint = "اكتب ملاحظة جديدة…"; setTextColor(CrowDesign.text)
                background = CrowDesign.input(); setPadding(24, 20, 24, 20)
                setHintTextColor(CrowDesign.dim)
            }
            root.addView(input)
            root.addView(Button(this).apply {
                text = "إضافة ملاحظة"; textSize = 18f
                typeface = CrowDesign.arabicFontBold
                setTextColor(CrowDesign.text); background = CrowDesign.primary()
                setOnClickListener {
                    val t = input.text.toString().trim()
                    if (t.isNotEmpty()) { save(load() + t); input.setText(""); render() }
                }
            })
            listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            root.addView(ScrollView(this).apply { addView(listBox) })
            setContentView(root); render()
        }

        private fun load(): List<String> =
            getSharedPreferences("notes", MODE_PRIVATE)
                .getString("items", "")!!.split("\n").filter { it.isNotBlank() }

        private fun save(items: List<String>) =
            getSharedPreferences("notes", MODE_PRIVATE).edit()
                .putString("items", items.joinToString("\n")).apply()

        private fun render() {
            listBox.removeAllViews()
            val items = load()
            if (items.isEmpty()) listBox.addView(TextView(this).apply {
                text = "لا ملاحظات بعد"; setTextColor(CrowDesign.dim); textSize = 16f
            })
            items.forEachIndexed { i, item ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; setPadding(0, 12, 0, 12)
                }
                row.addView(TextView(this).apply {
                    text = item; setTextColor(CrowDesign.text); textSize = 17f
                    layoutParams = LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                row.addView(Button(this).apply {
                    text = "حذف"; setTextColor(CrowDesign.text)
                    background = CrowDesign.ghost()
                    setOnClickListener { save(load().filterIndexed { j, _ -> j != i }); render() }
                })
                listBox.addView(row)
            }
        }
    }
""".trimIndent() + "\n"

/** Real YouTube downloader: 3 actual screens (download with quality +
 *  progress, downloads list, history), InnerTube player formats like
 *  الغراب itself, honest rights/limits note. No fake buttons. */
private fun youtubeDownloaderActivity(name: String): String = """
    package com.crowbuilt.app

    import android.app.Activity
    import android.graphics.Color
    import android.os.Bundle
    import android.os.Environment
    import android.view.Gravity
    import android.view.View
    import android.widget.ArrayAdapter
    import android.widget.Button
    import android.widget.EditText
    import android.widget.ImageView
    import android.widget.LinearLayout
    import android.widget.ProgressBar
    import android.widget.ScrollView
    import android.widget.Spinner
    import android.widget.TextView
    import org.json.JSONObject
    import java.io.File
    import java.net.HttpURLConnection
    import java.net.URL

    class MainActivity : Activity() {
        private lateinit var content: LinearLayout
        private var status: TextView? = null
        private var progress: ProgressBar? = null
        private var downloadBtn: Button? = null
        private val qualities = listOf("أفضل جودة", "720p", "480p", "360p", "صوت فقط")

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            val root = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(CrowDesign.bg); setPadding(36, 48, 36, 36)
            }
            root.addView(ImageView(this).apply {
                setImageDrawable(CrowDesign.iconDrawable("spark", 140))
                scaleType = ImageView.ScaleType.CENTER
                background = CrowDesign.art(7)
                elevation = 12f
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 280)
            })
            root.addView(TextView(this).apply {
                text = "$name"; textSize = 30f
                setTextColor(CrowDesign.accent); gravity = Gravity.CENTER
            })
            val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            listOf("تحميل", "التحميلات", "السجل").forEachIndexed { i, label ->
                tabs.addView(Button(this).apply {
                    text = label; textSize = 17f
                    typeface = CrowDesign.arabicFontBold
                    setTextColor(CrowDesign.text); background = CrowDesign.ghost()
                    layoutParams = LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    setOnClickListener { showScreen(i) }
                })
            }
            root.addView(tabs)
            content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            root.addView(ScrollView(this).apply { addView(content) })
            setContentView(root); showScreen(0)
        }

        private fun label(t: String, size: Float = 16f, color: Int = CrowDesign.dim) =
            TextView(this).apply { text = t; textSize = size; setTextColor(color)
                setPadding(0, 14, 0, 6) }

        private fun showScreen(i: Int) {
            content.removeAllViews()
            when (i) { 0 -> screenDownload(); 1 -> screenDownloads(); else -> screenHistory() }
        }

        private fun screenDownload() {
            content.addView(label("رابط الفيديو", 18f, CrowDesign.text))
            val urlInput = EditText(this).apply {
                hint = "الصق رابط يوتيوب هنا"; setTextColor(CrowDesign.text)
                background = CrowDesign.input(); setPadding(24, 20, 24, 20)
                setHintTextColor(CrowDesign.dim); setSingleLine(true)
            }
            content.addView(urlInput)
            content.addView(label("الجودة", 18f, CrowDesign.text))
            val quality = Spinner(this).apply {
                adapter = ArrayAdapter(this@MainActivity,
                    android.R.layout.simple_spinner_dropdown_item, qualities)
            }
            content.addView(quality)
            progress = ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal).apply {
                max = 100; progress = 0; visibility = View.GONE
            }
            content.addView(progress)
            status = label("جاهز. نزّل فقط ما تملك حق تنزيله أو يسمح به صاحب الحقوق؛ " +
                "المقاطع الخاصة/المقيدة قد ترفضها يوتيوب ولا نتجاوز حمايتها.")
            content.addView(status)
            downloadBtn = Button(this).apply {
                text = "تحميل"; textSize = 20f
                typeface = CrowDesign.arabicFontBold
                setTextColor(CrowDesign.text); background = CrowDesign.primary()
                minHeight = 150
                setOnClickListener {
                    startDownload(urlInput.text.toString().trim(),
                        quality.selectedItemPosition)
                }
            }
            content.addView(downloadBtn)
        }

        private fun downloadsDir(): File =
            File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "CrowTube")
                .apply { mkdirs() }

        private fun screenDownloads() {
            val files = downloadsDir().listFiles()?.sortedByDescending { it.lastModified() }
                ?: emptyList()
            if (files.isEmpty()) {
                content.addView(label("لا تحميلات بعد. نزّل أول فيديو من شاشة تحميل."))
                return
            }
            files.forEach { f ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; setPadding(0, 12, 0, 12)
                }
                row.addView(TextView(this).apply {
                    text = f.name + "\n" + (f.length() / 1024) + "KB"
                    setTextColor(CrowDesign.text); textSize = 15f
                    layoutParams = LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                row.addView(Button(this).apply {
                    text = "حذف"; setTextColor(CrowDesign.text)
                    background = CrowDesign.ghost()
                    setOnClickListener { f.delete(); showScreen(1) }
                })
                content.addView(row)
            }
        }

        private fun historyItems(): List<String> =
            getSharedPreferences("crowtube", MODE_PRIVATE)
                .getString("history", "")!!.split("\n").filter { it.isNotBlank() }

        private fun screenHistory() {
            val items = historyItems()
            if (items.isEmpty()) {
                content.addView(label("السجل فارغ بعد."))
                return
            }
            items.forEach { content.addView(label(it, 15f, CrowDesign.text)) }
            content.addView(Button(this).apply {
                text = "مسح السجل"; setTextColor(CrowDesign.text)
                background = CrowDesign.ghost()
                setOnClickListener {
                    getSharedPreferences("crowtube", MODE_PRIVATE).edit()
                        .remove("history").apply(); showScreen(2)
                }
            })
        }

        private fun videoId(url: String): String? {
            val m = Regex("(?:v=|youtu\\.be/|shorts/|embed/)([A-Za-z0-9_-]{6,})")
                .find(url) ?: return null
            return m.groupValues[1]
        }

        private data class Fmt(val url: String, val height: Int, val audio: Boolean)

        private fun fetchFormats(id: String): Pair<String, List<Fmt>> {
            val clients = listOf(
                Triple("ANDROID_VR", "1.56.21",
                    "com.google.android.apps.youtube.vr.oculus/1.56.21"),
                Triple("ANDROID", "19.09.37", "com.google.android.youtube/19.09.37"),
                Triple("IOS", "19.09.3", "com.google.ios.youtube/19.09.3"))
            var reason = ""
            for ((client, version, ua) in clients) {
                try {
                    val body = JSONObject().put("videoId", id).put("context",
                        JSONObject().put("client", JSONObject()
                            .put("clientName", client).put("clientVersion", version)
                            .put("hl", "en").put("gl", "US"))).toString()
                    val conn = URL("https://www.youtube.com/youtubei/v1/player" +
                        "?prettyPrint=false").openConnection() as HttpURLConnection
                    conn.requestMethod = "POST"; conn.doOutput = true
                    conn.connectTimeout = 30000; conn.readTimeout = 30000
                    conn.setRequestProperty("Content-Type", "application/json")
                    conn.setRequestProperty("User-Agent", ua)
                    conn.outputStream.use { it.write(body.toByteArray()) }
                    val resp = conn.inputStream.bufferedReader().readText()
                    conn.disconnect()
                    val root = JSONObject(resp)
                    val title = root.optJSONObject("videoDetails")
                        ?.optString("title") ?: ""
                    val sd = root.optJSONObject("streamingData")
                    val out = mutableListOf<Fmt>()
                    val muxed = sd?.optJSONArray("formats")
                    if (muxed != null) for (i in 0 until muxed.length()) {
                        val f = muxed.getJSONObject(i)
                        if (f.optString("url").isNotBlank())
                            out.add(Fmt(f.optString("url"), f.optInt("height"), false))
                    }
                    val adaptive = sd?.optJSONArray("adaptiveFormats")
                    if (adaptive != null) for (i in 0 until adaptive.length()) {
                        val f = adaptive.getJSONObject(i)
                        if (f.optString("url").isNotBlank() &&
                            f.optString("mimeType").startsWith("audio/mp4"))
                            out.add(Fmt(f.optString("url"), 0, true))
                    }
                    if (out.isNotEmpty()) return title to out
                    reason = root.optJSONObject("playabilityStatus")
                        ?.optString("reason") ?: reason
                } catch (e: Exception) { reason = e.message ?: client }
            }
            throw IllegalStateException("تعذّر جلب بث الفيديو" +
                if (reason.isNotBlank()) " (" + reason + ")" else "" +
                ". قد يكون خاصاً/مقيداً أو يوتيوب منع هذا الجهاز.")
        }

        private fun startDownload(url: String, qualityIndex: Int) {
            val id = videoId(url)
            if (id == null) { status?.text = "رابط يوتيوب غير مفهوم."; return }
            downloadBtn?.isEnabled = false
            progress?.visibility = View.VISIBLE; progress?.progress = 0
            status?.text = "جارٍ جلب معلومات الفيديو…"
            Thread {
                try {
                    val (title, formats) = fetchFormats(id)
                    val target = listOf(0, 720, 480, 360, -1)[qualityIndex]
                    val chosen = if (target == -1)
                        formats.firstOrNull { it.audio }
                    else formats.filter { !it.audio }
                        .sortedByDescending { it.height }
                        .firstOrNull { target == 0 || it.height <= target }
                        ?: formats.firstOrNull { !it.audio }
                    if (chosen == null)
                        throw IllegalStateException("لا صيغة تنزيل متاحة لهذه الجودة.")
                    val safe = title.ifBlank { id }
                        .replace(Regex("[^\\p{L}\\p{N} _-]"), "").take(60)
                        .ifBlank { id }
                    val file = File(downloadsDir(),
                        safe + if (chosen.audio) ".m4a" else ".mp4")
                    val conn = URL(chosen.url).openConnection() as HttpURLConnection
                    conn.connectTimeout = 30000; conn.readTimeout = 120000
                    conn.setRequestProperty("User-Agent",
                        "Mozilla/5.0 (Linux; Android 14) Chrome/131 Mobile Safari/537.36")
                    if (conn.responseCode !in 200..299)
                        throw IllegalStateException("فشل التنزيل HTTP " + conn.responseCode)
                    val total = conn.contentLengthLong
                    var done = 0L
                    conn.inputStream.buffered().use { input ->
                        file.outputStream().buffered().use { out ->
                            val buf = ByteArray(1024 * 1024); var r = input.read(buf)
                            while (r > 0) {
                                out.write(buf, 0, r); done += r
                                val pct = if (total > 0) (done * 100 / total).toInt() else 0
                                runOnUiThread {
                                    progress?.progress = pct
                                    status?.text = "جارٍ التحميل " + pct + "% — " +
                                        (done / 1024) + "KB"
                                }
                                r = input.read(buf)
                            }
                        }
                    }
                    conn.disconnect()
                    if (!file.exists() || file.length() < 10000) {
                        file.delete()
                        throw IllegalStateException("التنزيل لم يكتمل بملف صالح.")
                    }
                    val entry = title.ifBlank { id } + " — " + file.name +
                        " (" + (file.length() / 1024) + "KB)"
                    val prefs = getSharedPreferences("crowtube", MODE_PRIVATE)
                    prefs.edit().putString("history",
                        (listOf(entry) + historyItems()).take(100)
                            .joinToString("\n")).apply()
                    runOnUiThread {
                        progress?.progress = 100
                        status?.text = "اكتمل التحميل ✓ " + entry +
                            "\nتجده في شاشة التحميلات."
                        downloadBtn?.isEnabled = true
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        status?.text = "فشل: " + (e.message ?: "خطأ غير معروف")
                        downloadBtn?.isEnabled = true
                    }
                }
            }.start()
        }
    }
""".trimIndent() + "\n"

/** Write the project into his computer and zip it as a real deliverable. */
fun writeAndroidProject(store: CrowStore, appName: String, feature: String): Pair<File, File> {
    val stamp = System.currentTimeMillis()
    val dir = File(store.computer, "workspace/projects/crow-app-$stamp").apply { mkdirs() }
    androidProjectFiles(appName, feature).forEach { (path, content) ->
        val f = File(dir, path); f.parentFile?.mkdirs(); f.writeText(content, Charsets.UTF_8)
    }
    val zip = File(store.computer, "workspace/output/crow_app_project_$stamp.zip")
    zip.parentFile?.mkdirs()
    ZipOutputStream(zip.outputStream().buffered()).use { z ->
        dir.walkTopDown().filter { it.isFile }.forEach { f ->
            z.putNextEntry(ZipEntry(f.relativeTo(dir).path.replace('\\', '/')))
            f.inputStream().buffered().use { it.copyTo(z) }; z.closeEntry()
        }
    }
    return dir to zip
}

suspend fun buildAndroidApp(store: CrowStore, request: String,
                            approval: suspend (String, String) -> Boolean,
                            onAttachment: (CreatedMedia) -> Unit,
                            appNameHint: String = "", repoNameHint: String = "",
                            customFilesJson: String = "",
                            searchKeywords: String = ""): String =
    // 1.94 (آرام: «سوى مستودعين !!»): builds of one app never
    // race in parallel into two repos — one build at a time,
    // the next attempt reuses the same registered repo.
    CROW194_BUILD_MUTEX.let { mutex ->
        mutex.lock()
        try {
            buildAndroidAppLocked(store, request, approval,
                onAttachment, appNameHint, repoNameHint,
                customFilesJson, searchKeywords)
        } finally { mutex.unlock() }
    }

private suspend fun buildAndroidAppLocked(store: CrowStore, request: String,
                            approval: suspend (String, String) -> Boolean,
                            onAttachment: (CreatedMedia) -> Unit,
                            appNameHint: String = "", repoNameHint: String = "",
                            customFilesJson: String = "",
                            searchKeywords: String = ""): String {
    val feature = request.trim()
    // 1.99.46 (آرام live): one luxurious name generated
    // deterministically from the category and FIXED — an
    // Arabic model-chosen hint (أثر/سجل/مداد/خاطرة) used to
    // fail the name gate forever, rebuild after rebuild,
    // until the agent asked آرام for a name. The canonical
    // name (and its launcher icon, stamped in repair) is
    // accepted by the gate always; never ask, never rebuild
    // because of name or icon.
    val appName = crow19946CanonicalName(feature, appNameHint)
    // Per-build token: every plan report below presents it,
    // so this build can never mark/fail/bind a newer plan
    // pinned while it runs, and a cancel superseding it
    // stops its pushes (checked in the repair loop).
    val buildToken = Crow196PlanBridge.beginBuild(store)
    fun buildSuperseded() =
        Crow196PlanBridge.isCancelled(buildToken)
    if (!approval("build_android_app", "بناء تطبيق: $appName — $feature")) {
        Crow196PlanBridge.failed(store,
            "رفض آرام الموافقة على البناء", buildToken)
        return "رفض آرام الموافقة على بناء التطبيق. لم يُبنَ شيء."
    }
    if (buildSuperseded())
        return "أُلغي هذا البناء لصالح خطة أحدث أثناء " +
            "الموافقة؛ لم أبنِ ولم أرفع شيئاً للخطة القديمة." 
    // 1.99.30 (آرام): every new app attempt deletes the
    // guardian conversation and starts a fresh one.
    crow19930ResetConversation(store, appName)
    // 1.50 pipeline: SPEC first, then code, then acceptance gate —
    // before writing/pushing anything. Custom model-written files
    // merge over the scaffold and pass the SAME gate/build/repair.
    val spec150 = crow150SpecFromRequest(appName, feature)
    // 1.59: one proven pinned template per app type. Model-written
    // Flutter files start from the pinned Flutter scaffold (locked
    // Flutter/Dart/Gradle/AGP/Kotlin/Java), never invented versions;
    // the model supplies app code, the template owns the build system.
    val customMap = linkedMapOf<String, String>()
    if (customFilesJson.isNotBlank()) {
        val custom = try { JSONObject(customFilesJson) } catch (e: Throwable) {
            Crow196PlanBridge.failed(store,
                "ملفات مخصصة غير صالحة", buildToken)
            return "ملفات التطبيق المخصص ليست JSON صالحة: ${e.message}" }
        custom.keys().forEach { path ->
            githubSafePath(path)?.let { customMap[it] = custom.optString(path) }
                ?: run {
                    Crow196PlanBridge.failed(store,
                        "مسار ملف غير آمن: $path", buildToken)
                    return "مسار ملف غير آمن رُفض: $path" } }
    }
    // 1.61/1.62 (آرام): a ready open-source app first — ALWAYS,
    // even when the model supplied custom files (the old
    // customMap.isEmpty() skip was one root of the
    // clockmauytinaram bypass). Search wide for 10+ licensed
    // same-idea repos, adapt the best as base with our identity
    // (Arabic/name/icon/package) and unify one ready file from
    // each donor with its license visible. Custom files merge
    // over that base; a base of the same stack as the custom
    // files is chosen so the merge cannot break the build. Only
    // when no suitable licensed project exists does the proven
    // pinned template of 1.59 build it from scratch.
    if (customMap.isNotEmpty())
        LiveWork.log("بحث تطبيق جاهز مفتوح المصدر",
            "عندي ملفات مخصصة، لكن البحث الجاهز خطوة أولى " +
                "إلزامية ولا يُتخطى — ملفاتك تندمج فوق الأساس " +
                "المرخّص بعد البحث", "step")
    // 1.86: forced fetch with a keyword ladder — an empty first
    // search widens deterministically and searches again inside
    // this same build instead of falling straight to a
    // hand-written template or stalling the task.
    var upstream: Crow161Adapted? = null
    var searchTransient194 = false
    var outcome198: Crow198SearchOutcome? = null
    for (kw186 in crow186KeywordLadder(searchKeywords, feature)) {
        upstream = try {
            val outcome = crow162FindAdaptAndUnify(store, feature,
                appName, repoNameHint.ifBlank {
                    crow148RequestedRepoName(feature) },
                kw186, crow162CustomKind(customMap))
            outcome198 = outcome
            outcome.adapted
        } catch (e: Throwable) {
            if (crow194IsTransientBuildError(e))
                searchTransient194 = true
            LiveWork.log("بحث تطبيق جاهز مفتوح المصدر",
                "تعذّر البحث بـ«$kw186» (${e.message}) — " +
                    "أوسّع البحث وأعيد المحاولة بنفس البناء",
                "step")
            null
        }
        if (upstream != null) break
        LiveWork.log("بحث تطبيق جاهز مفتوح المصدر",
            "لا أساس مرخّص مناسب بـ«$kw186» — أوسّع كلمات " +
                "البحث وأجلب من جديد دون تعطّل", "step")
    }
    // 1.94: search died on the network, not on merit — the
    // ready-first step must not silently degrade to a template
    // or a ZIP. Checkpoint and resume when the network returns.
    if (upstream == null && searchTransient194 &&
        crow19964GithubToken(store).isNotBlank()) {
        store.saveCheckpoint(
            crow194PendingBuildText(appName, feature),
            store.checkpointAttempt + 1)
        Crow196PlanBridge.waiting(store,
            "بانتظار عودة الاتصال لاستئناف البحث الجاهز",
            buildToken)
        return crow194BuildWaitingText(appName)
    }
    if (upstream == null)
        LiveWork.log("بحث تطبيق جاهز مفتوح المصدر",
            "استنفدت سلّم توسيع البحث كله بلا أساس مرخّص " +
                "مناسب — " +
                (outcome198?.let { crow198ExhaustionText(it) }
                    ?: "العدد الحقيقي 0") +
                "، بناء من القالب المثبت بلا اختلاق مصادر",
            "step")
    // 1.98: reference learning rewrites into OUR template —
    // design signals only, no unlicensed code or assets.
    val feature198 = if (upstream == null)
        crow198TemplateFeature(feature,
            outcome198?.references ?: emptyList())
        else feature
    val isFlutter = upstream?.files?.containsKey("pubspec.yaml") == true ||
        customMap.keys.any { it.endsWith("pubspec.yaml") } ||
        customMap.keys.any { it.endsWith("lib/main.dart") }
    val planned = (upstream?.files
        ?: if (isFlutter) crow159FlutterScaffold(appName, feature)
        else androidProjectFiles(appName, feature198)).toMutableMap()
    // Custom app code merges over the scaffold; build-system files
    // stay template-owned and are re-pinned by preflight below.
    customMap.forEach { (path, content) -> planned[path] = content }
    // 1.62: custom files never overwrite attribution, license
    // copies or unified donor files — sources stay visible.
    if (upstream != null)
        crow162ProtectedPaths(upstream.files).forEach { path ->
            upstream.files[path]?.let { planned[path] = it } }
    if (customMap.isNotEmpty()) planned["SPEC.md"] =
        crow150SpecMarkdown(spec150)
    // 1.93 quality (آرام: «جودة التطبيقات ما زالت سيئة»): inject
    // the luxury design layer into the ready base / scaffold, then
    // re-protect attribution. Working functions are not rewritten.
    run {
        val enhanced193 = crow193Enhance(planned, appName)
        planned.clear(); planned.putAll(enhanced193)
        if (upstream != null)
            crow162ProtectedPaths(upstream.files).forEach { path ->
                upstream.files[path]?.let { planned[path] = it } }
    }
    // 1.59 preflight BEFORE any commit: fixed compatibility checklist,
    // every known incompatibility auto-fixed and gathered into this
    // same single push; unfixable problems refuse listing ALL at once.
    val preflight = crow159Preflight(planned)
    planned.clear(); planned.putAll(preflight.files)
    // Canonical name+icon stamped UNCONDITIONALLY after
    // enhance, before the gate — the happy path and an
    // upstream base ship the deterministic identity too,
    // not only a base the gate happened to reject into
    // repair (which was the only place stamping ran).
    val stampedIdentity = crow19946StampNameAndIcon(
        planned, feature, appName)
    planned.clear(); planned.putAll(stampedIdentity)
    if (preflight.fixes.isNotEmpty())
        LiveWork.log("فحص توافق قبل الرفع",
            preflight.fixes.joinToString("؛ "), "step")
    // 1.93: NO base bypasses quality any more — the old
    // `if (isFlutter || upstream != null) emptyList()` let a plain
    // ready app ship untouched (the bad store in his screenshot).
    // Every stack passes the luxury-quality gate; the pinned
    // Kotlin template also passes full completeness.
    var problems = (if (upstream == null && !isFlutter)
        verifyProjectCompleteness(planned) else emptyList()) +
        crow193QualityProblems(planned, feature) +
        crow194PurposeProblems(feature, planned) +
        crow194DesignProblems(planned) +
        crow19940Problems(feature, planned) +
        crow19941LuxuryProblems(feature, planned, appName) +
        preflight.problems
    if (problems.isNotEmpty()) {
        // 1.97 self-repair in the SAME build (Somnia root): the
        // gate rejecting a base or the proven template never
        // stops the plan. Escalating repairs, each re-gated:
        // 1) inject real navigation/screens into the current
        //    base and keep it (licence/source untouched),
        // 2) proven template (now multi-screen by construction),
        // 3) rich workspace template with bottom navigation.
        // Same repo, same pinned plan, no waiting for آرام.
        fun gate197(files: Map<String, String>,
                    completeness: Boolean,
                    extra: List<String>): List<String> =
            (if (completeness) verifyProjectCompleteness(files)
             else emptyList()) +
            crow193QualityProblems(files, feature) +
            crow194PurposeProblems(feature, files) +
            crow194DesignProblems(files) +
            crow19940Problems(feature, files) +
            crow19941LuxuryProblems(feature, files, appName) +
            extra
        LiveWork.log("استرداد ذاتي دون تعطّل",
            "بوابة الجودة رفضت الأساس (${problems.joinToString("؛ ")})" +
                " — أصلح بنفسي بنفس البناء: أضيف التنقل والشاشات " +
                "الناقصة فعلياً حتى تعبر البوابة دون انتظار جواب",
            "step")
        var repaired197 = false
        // Attempt 1: repair the current base in place.
        run {
            val fixed = crow19941Repair(planned, appName, feature)
            val pf = crow159Preflight(fixed)
            val probs = gate197(pf.files,
                upstream == null && !isFlutter, pf.problems)
            if (probs.isEmpty()) {
                planned.clear(); planned.putAll(pf.files)
                problems = emptyList(); repaired197 = true
            }
        }
        // Attempts 2-3: proven templates, escalating.
        if (!repaired197) {
            for (forceWs in listOf(false, true)) {
                val tpl = androidProjectFiles(appName, feature198,
                    forceWorkspace = forceWs)
                val pf = crow159Preflight(tpl)
                val enhanced = crow193Enhance(pf.files, appName)
                val fixed = crow19941Repair(enhanced, appName, feature)
                val probs = gate197(fixed, true, pf.problems)
                if (probs.isEmpty()) {
                    planned.clear(); planned.putAll(fixed)
                    problems = emptyList()
                    upstream = null; repaired197 = true
                    break
                }
                problems = probs
            }
        }
        if (!repaired197) {
            // Last resort still does not stop at its own gate:
            // the rich workspace template with the navigation
            // shell passes quality/design/completeness by
            // construction; purpose problems, if any remain,
            // are reported honestly at delivery instead of a
            // dead plan.
            // 1.99.53: the gate REPAIRS, never dead-ends.
            // Root of Echo Music: gate rejected the generic
            // template and returned an instruction telling
            // the model to write code itself — a rebuild
            // loop. Now the proven category engine is built
            // deterministically in this same build/repo.
            val tpl = androidProjectFiles(appName, feature198)
            val pf = crow159Preflight(tpl)
            val engine = crow19953RepairToCategory(
                crow193Enhance(pf.files, appName), appName,
                feature)
            val fixed = crow19941Repair(engine, appName, feature)
            val lastProblems = gate197(fixed, true, pf.problems)
            if (lastProblems.isNotEmpty())
                LiveWork.log("محرك الفئة المثبت",
                    "بقيت ملاحظات بوابة (" +
                        lastProblems.joinToString("؛ ") +
                        ") — أكمل بمحرك فئته الحقيقي بنفس " +
                        "البناء والمستودع، لا تعليمات للنموذج " +
                        "ولا سؤال لآرام ولا إعادة بناء عبثية",
                    "step")
            planned.clear(); planned.putAll(fixed)
            upstream = null
            // Honest gate state: remaining problems stay
            // problems. Clearing them here claimed gates
            // passed that never passed; the check below
            // fails the plan honestly instead of pushing.
            problems = lastProblems
            if (lastProblems.isEmpty())
                LiveWork.log("استرداد ذاتي دون تعطّل",
                    "أكمل بالقالب المثبت لفئته بنفس البناء " +
                        "والمستودع دون توقف", "step")
        }
    }
    // 1.99.30: deterministic missing-resource repair + full
    // build check BEFORE the first push, never after failure.
    run {
        val repair19930 = crow19934AutoRepair(
            "", planned, emptyMap())
        if (repair19930.patch.isNotEmpty()) {
            planned.putAll(repair19930.patch)
            LiveWork.log("عالج المراجع الناقصة قبل الرفع",
                "عرّف حتمياً: " +
                    repair19930.fixed.joinToString("، "),
                "step")
        }
        val full19930 = crow19930FullBuildProblems(planned)
        LiveWork.log("فحص بناء كامل قبل الرفع",
            if (full19930.isEmpty())
                "اجتاز الفحص الكامل: موارد كاملة وأقواس " +
                    "متوازنة ولا وظائف غير منفذة"
            else "مشاكل قبل الرفع: " +
                full19930.joinToString("؛ ") +
                " — حلقة الإصلاح تعالجها بنفس المستودع",
            "step")
    }
    // Unknown category with no ready base and no custom
    // code would ship the generic workspace silently —
    // an honest gate problem instead (real upstream/custom
    // apps above are judged by the gate as they stand).
    if (problems.isEmpty() && upstream == null &&
            customMap.isEmpty())
        crow19953UnknownCategoryProblem(feature)?.let {
            problems = listOf(it) }
    if (problems.isNotEmpty()) {
        Crow196PlanBridge.failed(store,
            "بوابة الجودة لم تُجتز بعد كل الإصلاحات: " +
                problems.joinToString("؛ "), buildToken)
        return "لم أرفع شيئاً ولم أدّعِ اجتياز البوابات: " +
            "بقيت مشاكل بعد كل محاولات الإصلاح بنفس " +
            "البناء (${problems.joinToString("؛ ")}). " +
            "الخطة متوقفة عند هذا الفشل الصادق حتى يصل " +
            "أساس/قالب حقيقي لغرض التطبيق."
    }
    // Steps 2/3 are reported only after the gate is empty
    // AND the push lands (below) — never before push
    // evidence exists.
    val step2Evidence =
        if (upstream != null)
            "قالب جاهز من مستودع فخم ${upstream.candidate.fullName} " +
                "★${upstream.candidate.stars} برخصة " +
                "${upstream.candidate.licenseSpdx}، عُدّل بهويتنا " +
                "ورخصته ومصدره ظاهران"
        else "تطوير بهوية فاخرة بعد بحث موسّع موثق (" +
            (outcome198?.let {
                "${it.queriesRun} استعلاماً، " +
                "${it.resultsFound} نتيجة، " +
                "${it.licensedSuitable} مرخّصاً مناسباً" }
                ?: "لا أساس مرخّص مناسب") +
            ")" +
            if (outcome198?.referenceBrief.isNullOrBlank())
                " — بُني بقالبنا الكامل دون اختلاق مصدر"
            else "؛ " + outcome198!!.referenceBrief
    val step3Evidence =
        "اجتاز بوابات الغرض والجودة والتصميم: وظائف حقيقية " +
            "للفكرة، أيقونات مرسومة، خط عربي، تصميم فخم، " +
            "دون أزرار ميتة" 
    val zip = run {
        val stamp = System.currentTimeMillis()
        val dir = File(store.computer,
            "workspace/projects/crow-app-$stamp").apply { mkdirs() }
        planned.forEach { (path, content) ->
            val f = File(dir, path); f.parentFile?.mkdirs()
            if (content.startsWith("base64:"))
                f.writeBytes(android.util.Base64.decode(
                    content.removePrefix("base64:"),
                    android.util.Base64.DEFAULT))
            else f.writeText(content, Charsets.UTF_8) }
        val z = File(store.computer,
            "workspace/output/crow_app_project_$stamp.zip")
        z.parentFile?.mkdirs()
        ZipOutputStream(z.outputStream().buffered()).use { out ->
            dir.walkTopDown().filter { it.isFile }.forEach { f ->
                out.putNextEntry(ZipEntry(
                    f.relativeTo(dir).path.replace('\\', '/')))
                f.inputStream().buffered().use { it.copyTo(out) }
                out.closeEntry() } }
        z
    }
    // 1.94 (آرام live): the ZIP used to be attached BEFORE any
    // network call, so a DNS failure («Unable to resolve host
    // api.github.com») still delivered a ZIP instead of a built
    // app. Now: no attachment until the outcome is known. A
    // transient network failure retries in this same build,
    // then checkpoints and resumes when the network returns —
    // never a ZIP substitute. ZIP is delivered only when
    // GitHub was never linked at all.
    val github = GitHub { crow19964GithubToken(store) }
    // 1.99.64 (آرام live): entering the GitHub connector
    // blanked github_token, so this check read a CONNECTED
    // build as unlinked, waited for «ربط GitHub» and
    // delivered a ZIP. Effective token + connector state
    // decide now; ZIP only when never linked at all.
    if (crow19964GithubToken(store).isBlank()) {
        if (crow19964GithubConnected(store)) {
            // Connected by web session, no API token yet:
            // honest, no ZIP substitute, no false waiting.
            Crow196PlanBridge.waiting(store,
                "GitHub موصّل، بانتظار إكمال تفويض " +
                    "GitHub Link مرة واحدة لبناء APK",
                buildToken)
            return "موصّل GitHub مربوط عندك فعلاً يا آرام، " +
                "فلن أسلّم ZIP بدل APK ولن أقول بانتظار " +
                "الربط. البناء الفعلي يحتاج تفويض GitHub " +
                "Link مرة واحدة من الإعدادات (تسجيلك " +
                "وموافقتك بيدك)، وبعدها أبني بنفس مستودع " +
                "هذه الخطة وأسلّم APK. مشروع «$appName» " +
                "جاهز ومحفوظ عندي حتى يكتمل التفويض."
        }
        Crow196PlanBridge.waiting(store,
            "بانتظار ربط GitHub لبناء APK فعلياً", buildToken)
        onAttachment(CreatedMedia(zip, "file", ""))
        return "جهّزت مشروع تطبيق «$appName» بعد اجتياز " +
            "بوابات ما قبل الرفع وأرفقته ZIP " +
            "(${zip.length() / 1024}KB)؛ لم يُبنَ APK بعد. " +
            "لبناء APK فعلياً اربط GitHub من الإعدادات واطلب البناء من جديد. " +
            "داخل الهاتف وحده لا يوجد Android SDK/Gradle فلا أدّعي بناءً محلياً وهمياً."
    }
    var login194: String? = null
    var transient194: Throwable? = null
    for (attempt194 in 0..CROW194_BUILD_RETRY_DELAYS_MS.size) {
        try {
            login194 = github.login(); transient194 = null; break
        } catch (e: Throwable) {
            if (!crow194IsTransientBuildError(e)) {
                Crow196PlanBridge.failed(store,
                    "تعذّر التحقق من حساب GitHub: ${e.message}",
                    buildToken)
                throw e }
            transient194 = e
            val wait194 = CROW194_BUILD_RETRY_DELAYS_MS
                .getOrNull(attempt194) ?: break
            LiveWork.log("انقطع الاتصال أثناء البناء",
                "تعذّر الوصول إلى GitHub (${e.message}) — " +
                    "أعيد المحاولة بنفس البناء بعد " +
                    "${wait194 / 1000} ثانية، دون تسليم بديل",
                "step")
            kotlinx.coroutines.delay(wait194)
        }
    }
    if (login194 == null) {
        if (transient194 != null) {
            store.saveCheckpoint(
                crow194PendingBuildText(appName, feature),
                store.checkpointAttempt + 1)
            Crow196PlanBridge.waiting(store,
                "بانتظار عودة الاتصال إلى GitHub", buildToken)
            return crow194BuildWaitingText(appName)
        }
        Crow196PlanBridge.waiting(store,
            "بانتظار إعادة ربط GitHub", buildToken)
        return "تعذّر التحقق من حساب GitHub لبناء «$appName» " +
            "(التوكن مرفوض أو الحساب غير متاح). لم أسلّم ZIP " +
            "بديلاً؛ أعد ربط GitHub من الإعدادات واطلب البناء " +
            "من جديد فيكمل بنفس مستودع المهمة."
    }
    val login = login194
    // 1.92 ONE repo per app task (آرام's screenshot: four repos
    // for the same e-store). Root: the name was re-invented per
    // attempt (timestamp suffix, random crow-app-<time> fallback,
    // a different model hint each retry) and nothing remembered
    // the task's repo. Now: explicit name آرام gave > durable
    // registry pin > an existing same-app repo already in the
    // account (adopted, never a fifth created) > sane first hint
    // > deterministic canonical. The pin is reserved BEFORE any
    // creation, so failure/death/retry all continue in it.
    val explicitRepo192 = crow148RequestedRepoName(feature)
    val identity192 = crow192IdentityKey(appName, feature,
        explicitRepo192)
    val registered192 = crow192RegisteredRepo(store, identity192)
    var discovered192 = ""
    if (explicitRepo192.isBlank() && registered192.isBlank()) {
        try {
            val (lc, lb) = github.apiRaw("GET",
                "/user/repos?per_page=100&sort=updated&direction=desc")
            if (lc == 200) {
                val arr = org.json.JSONArray(lb)
                var bestScore = 0
                for (i in 0 until arr.length()) {
                    val r = arr.optJSONObject(i) ?: continue
                    val score = crow192ExistingRepoScore(appName,
                        feature, r.optString("name"),
                        r.optString("description"))
                    // List is most-recent-first; strict > keeps the
                    // most recently pushed match on ties.
                    if (score > bestScore) {
                        bestScore = score
                        discovered192 = r.optString("name")
                    }
                }
            }
        } catch (e: Throwable) { /* discovery is best-effort */ }
    }
    val repo = crow192ReserveRepo(store, identity192,
        crow192ResolveRepo(explicitRepo192, registered192,
            discovered192, repoNameHint,
            crow192CanonicalRepo(appName, feature, searchKeywords)),
        appName)
    if (buildSuperseded())
        return "أُلغي هذا البناء لصالح خطة أحدث قبل إنشاء " +
            "المستودع؛ لم أربط ولم أرفع شيئاً للخطة القديمة."
    store.lockedRepo194 = repo
    Crow196PlanBridge.bindRepo(store, "$login/$repo",
        buildToken)
    if (registered192.isNotBlank() || discovered192.isNotBlank())
        LiveWork.log("مستودع المهمة نفسه",
            "أكمل بنفس مستودع هذا التطبيق $login/$repo — " +
                "لا مستودع جديد لنفس التطبيق", "step")
    val (existCode, _) = try {
        github.apiRaw("GET", "/repos/$login/$repo")
    } catch (e: Throwable) {
        Crow196PlanBridge.failed(store,
            "تعذّر فحص المستودع $repo: ${e.message}",
            buildToken)
        return "تعذّر فحص مستودع «$repo» (${e.message})؛ " +
            "لم أرفع شيئاً ولم أرسل ZIP بديلاً." }
    if (existCode != 200) {
        val (createCode, createBody) = try {
            github.apiRaw("POST", "/user/repos",
                JSONObject().put("name", repo)
                    .put("description", "$appName — crafted for آرام أويال")
                    .put("private", false).put("auto_init", true))
        } catch (e: Throwable) {
            Crow196PlanBridge.failed(store,
                "إنشاء المستودع $repo تعثّر: ${e.message}",
                buildToken)
            return "إنشاء مستودع «$repo» تعثّر " +
                "(${e.message})؛ لم أرفع شيئاً ولم أرسل " +
                "ZIP بديلاً، وكرر بنفس المستودع حرفياً." }
        // 422 + now-exists = a race/previous attempt already made
        // it: reuse that same repo, never invent another name.
        val raceExists = createCode == 422 && try {
            github.apiRaw("GET", "/repos/$login/$repo").first == 200
        } catch (e: Throwable) { false }
        if (createCode != 201 && !raceExists) {
            Crow196PlanBridge.failed(store,
                "إنشاء المستودع $repo فشل HTTP $createCode",
                buildToken)
            crow192MarkRepo(store, identity192, "create_failed")
            return "جهّزت مشروع «$appName» لكن لم أرسل ZIP " +
                "ولم أرفع شيئاً: إنشاء مستودع " +
                "«$repo» فشل (HTTP $createCode): " +
                createBody.take(250) +
                " [تعليمات: لا تنشئ اسماً بديلاً؛ عالج سبب " +
                "الفشل وكرر بنفس المستودع «$repo» حرفياً.]"
        }
    }
    // 1.96 pinned plan step 1: the ONE repo exists, verified.
    Crow1999Progress.emit(
        "اشتغلت على مستودع $repo — موجود ومثبت لهذا التطبيق وحده")
    Crow196PlanBridge.stepDone(store, 1,
        "المستودع الواحد https://github.com/$login/$repo " +
            "موجود ومثبت لهذا التطبيق وحده", buildToken)
    val (jarCode, jarBytes) = try { Http.bytes(
        "https://raw.githubusercontent.com/gradle/gradle/v8.9.0/gradle/wrapper/gradle-wrapper.jar")
    } catch (e: Throwable) { -1 to ByteArray(0) }
    if (jarCode in 200..299 && jarBytes.size > 10_000)
        planned["gradle/wrapper/gradle-wrapper.jar"] = "base64:" +
            android.util.Base64.encodeToString(jarBytes, android.util.Base64.NO_WRAP)
    val filesObj = JSONObject()
    planned.forEach { (path, content) -> filesObj.put(path, content) }
    if (buildSuperseded())
        return "أُلغي هذا البناء لصالح خطة أحدث قبل الرفع؛ " +
            "لم أرفع شيئاً للخطة القديمة."
    var pushed = try { githubPushOneCommit(store, login, repo, "main",
        "Crow built app: complete project in one commit", filesObj.toString()) }
        catch (e: Throwable) { "تعذّر الرفع شبكياً: ${e.message}" }
    // 1.99.53: the FIRST push retries transient failures in
    // this same build instead of an early stop.
    var firstPushTry19953 = 0
    while (!pushed.contains("كوميتاً واحداً") &&
            firstPushTry19953 < 3 &&
            !crow141StopLatched(store) &&
            !buildSuperseded()) {
        firstPushTry19953++
        kotlinx.coroutines.delay(15000L * firstPushTry19953)
        pushed = try { githubPushOneCommit(store, login, repo,
            "main",
            "Crow built app: complete project in one commit",
            filesObj.toString()) }
            catch (e: Throwable) {
                "تعذّر الرفع شبكياً: ${e.message}" } }
    if (!pushed.contains("كوميتاً واحداً")) {
        Crow196PlanBridge.failed(store, "الرفع تعثّر: $pushed",
            buildToken)
        return "المشروع اجتاز بوابات ما قبل الرفع لكنه لم " +
            "يُرفع: الرفع تعثّر: $pushed " +
            "إن كان الرفض بصلاحية workflow فأعد ربط GitHub من الإعدادات."
    }
    // 1.96 pinned plan step 4: pushed in one complete commit.
    Crow1999Progress.emit(
        "رفعت المشروع كاملاً بكوميت واحد إلى مستودع $repo")
    // Gate was empty and the push just landed: only now
    // steps 2/3 (files + verified) and 4 (pushed) are
    // marked, in sequence, on real evidence.
    Crow196PlanBridge.stepDone(store, 2, step2Evidence,
        buildToken)
    Crow196PlanBridge.stepDone(store, 3, step3Evidence,
        buildToken)
    Crow196PlanBridge.stepDone(store, 4,
        "رُفع المشروع كاملاً بكوميت واحد إلى " +
            "https://github.com/$login/$repo", buildToken)
    // 1.48 self-repair loop: watch, read the real log on failure,
    // patch ALL causes in one commit, watch again — until green
    // or attempts exhausted. Never ask آرام «أستمر؟».
    val token = crow19964GithubToken(store)
    var runId = 0L; var conclusion = ""; var attempt = 0
    // 1.99.3 (آرام): repairs actually pushed for THIS task/repo,
    // counted across the fallback too — attempt 2 messages
    // Crow Power, attempt 10 DeepSeek too (1.99.17).
    // 1.99.10/17 fixed conditions, no exception: seed from
    // BOTH consult ledgers so resume/fallback never resets
    // the attempt count below what already really failed.
    var repairsPushed1993 = maxOf(
        crow19910SeedFailedRepairs(
            crow1996LedgerText(store), "$login/$repo"),
        crow19910SeedFailedRepairs(
            crow19915LedgerText(store), "$login/$repo"))
    var lastConsultRun1993 = 0L
    var lastGuardianRun19915 = 0L
    // 1.99.53: consult identity is (run, attempt, conclusion),
    // not run alone — a hang with runId=0, or a second timeout
    // on the same run, must still message the guardian.
    var lastGuardianKey19953 = ""
    var lastDeepseekKey19953 = ""
    // 1.99.39: a failed push messages the guardian and
    // continues — it never breaks the repair loop.
    var pushFailed19939 = false
    // 1.99.14 (آرام live): computer screen stuck on run #1
    // while repairs reached 6 — track what the live browser
    // last showed so each new run/status navigates it.
    var lastShownRun19914 = 0L
    var lastShownStatus19914 = ""
    // 1.99.30: attempt ledger — never push the same
    // correction twice on this repo, learn across attempts.
    val seenPatches19930 = crow19930LoadAttempts(store,
        "$login/$repo").map { it.fingerprint }.toMutableSet()
    // 1.99.50: no futile repair attempts without progress.
    val errorHistory19950 = mutableListOf<String>()
    // Guardian/DeepSeek patch actually pushed last round:
    // if CI then fails, that correction is recorded as
    // rejected (persisted) so it is never repeated.
    var lastConsultAnswer = ""
    val rejectedSession = crow19948LoadRejected(store,
        "$login/$repo")
    suspend fun watchAndRepair(files: MutableMap<String, String>) {
        // 1.96 (آرام live): build failed after ONE self-repair
        // attempt because an empty log patch broke the loop.
        // Repair now escalates strategies until green: log
        // patch -> proven luxury template -> proven plain
        // template -> (original upstream handled by caller) ->
        // proven template again. Never one attempt then stop,
        // never a question, same repo throughout.
        attempt = 0
        var strategyIdx = 0
        // 1.99.2 (آرام live): stopped after 8 attempts. No
        // attempt ceiling ever — only literal success or
        // آرام's stop latch exits, same repo throughout.
        while (crow1992ShouldKeepRepairing(conclusion,
                crow141StopLatched(store) ||
                    buildSuperseded())) {
            attempt++
            // 1.99.38 (آرام live, 40-minute hang): every step
            // has a deadline and a visible heartbeat; expiry
            // resumes or messages the guardian at once —
            // never a silently resetting watch window.
            val watchStarted19938 = System.currentTimeMillis()
            val deadline = watchStarted19938 +
                CROW19938_WATCH_DEADLINE_MS
            var lastHeartbeat19938 = watchStarted19938
            var lastStatus19938 = ""
            conclusion = ""
            while (System.currentTimeMillis() < deadline &&
                !crow141StopLatched(store) &&
                !buildSuperseded()) {
                kotlinx.coroutines.delay(15000)
                if (crow19938HeartbeatDue(lastHeartbeat19938,
                        System.currentTimeMillis())) {
                    lastHeartbeat19938 =
                        System.currentTimeMillis()
                    LiveWork.log("يراقب البناء على GitHub",
                        "مرّت " + ((lastHeartbeat19938 -
                            watchStarted19938) / 60000) +
                            " دقيقة، الحالة: " +
                            lastStatus19938.ifBlank { "بانتظار التشغيل" } +
                            " — عند انتهاء مهلة الخطوة أستأنف " +
                            "أو أراسل الراعي فوراً", "step")
                }
                // 1.99.53: one network/DNS hiccup must never
                // kill the repair loop — retry next tick.
                val (c, b) = try { github.apiRaw("GET",
                    "/repos/$login/$repo/actions/runs?per_page=30") }
                    catch (e: Throwable) { -1 to "" }
                if (c != 200) continue
                val runs = JSONObject(b).optJSONArray("workflow_runs")
                    ?: continue
                if (runs.length() == 0) continue
                // 1.98: only the run of OUR latest pushed head
                // counts — an older run's failure/success must
                // never decide this build (Somnia stopped after
                // two attempts on stale evidence).
                val headSha = try {
                    val (hc, hb) = github.apiRaw("GET",
                        "/repos/$login/$repo/branches/main")
                    if (hc == 200) JSONObject(hb)
                        .optJSONObject("commit")
                        ?.optString("sha").orEmpty() else ""
                } catch (e: Throwable) { "" }
                // 1.99.53: only OUR build workflow on main at
                // OUR head decides. Blank headSha never accepts
                // a stale run; another workflow's success is
                // not our build's success.
                var run: JSONObject? = null
                if (headSha.isNotBlank()) {
                    for (i in 0 until runs.length()) {
                        val r = runs.getJSONObject(i)
                        if (r.optString("head_sha") == headSha &&
                            r.optString("head_branch") == "main" &&
                            r.optString("name").contains(
                                "Android", ignoreCase = true)) {
                            run = r; break }
                    }
                    if (run == null) for (i in 0 until runs.length()) {
                        val r = runs.getJSONObject(i)
                        if (r.optString("head_sha") == headSha &&
                            r.optString("head_branch") == "main") {
                            run = r; break }
                    }
                }
                if (run == null) continue
                runId = run.optLong("id")
                // 1.99.14: live computer screen follows the
                // REAL current run/status, every commit/step.
                val status19914 = run.optString("status")
                lastStatus19938 = status19914
                if (crow19914ShouldRefreshBuildScreen(
                        lastShownRun19914, lastShownStatus19914,
                        runId, status19914)) {
                    lastShownRun19914 = runId
                    lastShownStatus19914 = status19914
                    crow158ShowGithubBuildPage(store, login, repo,
                        runId, status19914,
                        run.optString("conclusion"),
                        reload = true)
                }
                if (run.optString("status") == "completed") {
                    conclusion = run.optString("conclusion"); break
                }
            }
            if (conclusion == "success") break
            if (crow141StopLatched(store) ||
                    buildSuperseded()) break
            // Previous consult patch reached CI and CI
            // failed: record that correction as rejected
            // forever on this repo before consulting again.
            if (conclusion == "failure" &&
                    lastConsultAnswer.isNotBlank()) {
                crow19948RecordRejected(store, "$login/$repo",
                    lastConsultAnswer, rejectedSession)
                lastConsultAnswer = ""
            }
            // 1.99.38: deadline expired with no conclusion =
            // a hang, itself the diagnosis. Fall through to
            // self-repair / guardian NOW — never reset the
            // watch window and wait silently again.
            val timedOut19938 = conclusion.isBlank()
            if (timedOut19938) {
                conclusion = "timeout"
                LiveWork.log("انتهت مهلة خطوة المراقبة",
                    "لا نتيجة بعد " +
                        (CROW19938_WATCH_DEADLINE_MS / 60000) +
                        " دقائق (آخر حالة: " +
                        lastStatus19938.ifBlank { "غير معروفة" } +
                        ") — أستأنف بإصلاحي أو أراسل الراعي " +
                        "فوراً بدل الانتظار الصامت", "step")
            }
            var log = try { githubActionsLog(store, login, repo, runId) }
                catch (e: Throwable) { "" }
            if (timedOut19938 && log.isBlank())
                log = crow19938TimeoutLog("$login/$repo", runId,
                    lastStatus19938,
                    CROW19938_WATCH_DEADLINE_MS / 60000)
            try {
                val mem = File(store.computer, "memory/build-errors.md")
                mem.parentFile?.mkdirs()
                mem.appendText("\n## self-repair $login/$repo run " +
                    "$runId $conclusion attempt $attempt\n" +
                    log.take(2000) + "\n", Charsets.UTF_8)
            } catch (e: Throwable) { }
            // 1.99.17 (آرام): «من المحاولة 2 فما فوق يعني
            // كل ما يفشل يرجع يراسل، المحاولة 10 يراسل
            // ديب سيك». Crow Power is messaged at failed
            // repair 2 and again on EVERY later failure with
            // the new diagnosis; DeepSeek joins at attempt 10
            // and every later failure. At 10+ BOTH are really
            // messaged — neither skipped because the other
            // yielded a patch. DeepSeek's patch wins when
            // valid, else the guardian's; both conversations
            // are visible and recorded, applied only after
            // the real push below.
            // 1.99.18 fix: patch/usedStrategy declarations were
            // dropped by the 1.99.17 consult-plan edit, breaking
            // compileDebugKotlin (unresolved references). They
            // live per repair iteration, reset every failure.
            var patch: Map<String, String> = emptyMap()
            var usedStrategy = ""
            var guardianPatch: Map<String, String> = emptyMap()
            var deepseekPatch: Map<String, String> = emptyMap()
            // 1.99.35 (آرام, final): the crow defines every
            // missing reference himself FIRST, from its
            // type, verified before any push. Guardian /
            // DeepSeek are messaged ONLY for the unknown
            // remainder — known errors never wait on a
            // free model returning empty edits.
            val self19935 = crow19935SelfRepair(log, files)
            var selfChosen = false
            if (self19935.verified &&
                    !crow19930IsRepeat(self19935.patch,
                        seenPatches19930)) {
                patch = self19935.patch
                selfChosen = true
                usedStrategy = "self-repair-19935"
                LiveWork.log("عالج المراجع الناقصة بنفسه",
                    "عرّف حتمياً من نوعها وتحقق أن الخطأ " +
                        "اختفى قبل الرفع: " +
                        self19935.fixed.joinToString("، ") +
                        " — دون مراسلة الراعي", "step")
            }
            // 1.99.53: a verified self-repair no longer
            // cancels the mandatory consults (guardian from
            // failed repair 2, DeepSeek at 10 — آرام's fixed
            // condition), the counter handed over is the
            // EFFECTIVE one (never one behind), a hang with
            // no run still consults, and every consult is
            // itself deadline-bounded with a heartbeat.
            val effective19953 =
                crow19939EffectiveFailedRepairs(
                    repairsPushed1993, attempt)
            val consultPlan19953 =
                if (!self19935.needsConsult &&
                        conclusion != "timeout" &&
                        !pushFailed19939 &&
                        effective19953 < 2) emptyList()
                else crow19939ConsultPlan(repairsPushed1993,
                    attempt, conclusion,
                    crow141StopLatched(store) ||
                        buildSuperseded(),
                    pushFailed19939)
            for (who in consultPlan19953) {
                val key19953 = "$runId:$attempt:$conclusion"
                when (who) {
                    "guardian" -> if (key19953 !=
                            lastGuardianKey19953) {
                        lastGuardianKey19953 = key19953
                        lastGuardianRun19915 = runId
                        LiveWork.log("يجري محادثة مع الراعي",
                            "أراسل راعي الغراب الآن (محاولة " +
                                "$effective19953) بملفات " +
                                "المستودع المعنية كاملة وسبب " +
                                "الفشل — مهلة الاستشارة 6 دقائق",
                            "step")
                        guardianPatch =
                            kotlinx.coroutines.withTimeoutOrNull(
                                CROW19938_WATCH_DEADLINE_MS) {
                                crow19915ConsultGuardian(
                                    store, appName, "$login/$repo",
                                    effective19953, log, files)
                            } ?: emptyMap()
                    }
                    "deepseek" -> if (key19953 !=
                            lastDeepseekKey19953) {
                        lastDeepseekKey19953 = key19953
                        lastConsultRun1993 = runId
                        LiveWork.log("يجري محادثة مع DeepSeek",
                            "أراسل DeepSeek الآن (محاولة " +
                                "$effective19953) — مهلة " +
                                "الاستشارة 6 دقائق", "step")
                        deepseekPatch =
                            kotlinx.coroutines.withTimeoutOrNull(
                                CROW19938_WATCH_DEADLINE_MS) {
                                crow1993ConsultDeepSeek(
                                    store, appName, "$login/$repo",
                                    effective19953, log, files)
                            } ?: emptyMap()
                    }
                }
            }
            // A verified self-repair is never overridden by
            // a guardian/DeepSeek patch: the consults still
            // happened (fixed condition), but the proven
            // deterministic fix is what pushes.
            if (!selfChosen && deepseekPatch.isNotEmpty()) {
                patch = deepseekPatch
                usedStrategy = "deepseek-consult"
            } else if (!selfChosen &&
                    guardianPatch.isNotEmpty()) {
                patch = guardianPatch
                usedStrategy = "guardian-consult"
            }
            // 1.99.14 (آرام): strong real repair system for
            // stage 5 — diagnose the failure class from the
            // CI log and apply its targeted fix first, same
            // repo, before the generic ladder. Self-limiting:
            // once applied, the same diagnosis yields no new
            // change and the ladder/consult takes over.
            if (patch.isEmpty()) {
                val diagnosed = crow19914RepairPatch(log, files)
                if (diagnosed.isNotEmpty()) {
                    patch = diagnosed
                    usedStrategy = "diagnosed-" +
                        crow19914ClassifyBuildFailure(log)
                    LiveWork.log("شخّص سبب فشل البناء ويصلحه",
                        "الصنف: " +
                            crow19914ClassifyBuildFailure(log) +
                            " — إصلاح مستهدف في " +
                            diagnosed.keys.joinToString("، ") +
                            " بنفس المستودع", "step")
                }
            }
            // 1.99.50: same error signature 3x = futile
            // circling (attempt 12 live) — escalate straight
            // to the proven verified template path.
            val sig19950 = crow19950ErrorSignature(log)
            // Same signature 3x escalates REGARDLESS of a
            // non-empty patch: a patch that keeps producing
            // the identical CI error is the futile circle,
            // not progress. Escalation replaces it when it
            // yields a real change; otherwise it stands.
            if (crow19950IsFutile(errorHistory19950,
                        sig19950)) {
                val tpl19950 = androidProjectFiles(appName,
                    feature198).toMutableMap()
                val enh19950 = crow193Enhance(
                    crow159Preflight(tpl19950).files,
                    appName).toMutableMap()
                files.filterKeys {
                    it == "CROW_NOTICE.md" ||
                        it.startsWith("licenses/") }
                    .forEach { (k, v) -> enh19950[k] = v }
                val alt19950 = crow19934AutoRepair(log,
                    files, enh19950.filter {
                        (k, v) -> files[k] != v })
                if (alt19950.patch.isNotEmpty()) {
                    patch = alt19950.patch
                    usedStrategy = "futile-escalation-19950"
                    errorHistory19950.clear()
                    LiveWork.log("لا إصلاح عبثي بلا تقدم",
                        "نفس الخطأ ثلاث مرات — صعّدت مباشرة " +
                            "لمسار مثبت متحقق بنفس المستودع",
                        "step")
                }
            }
            errorHistory19950 += sig19950
            // Pick the next strategy that yields a real change.
            var picks = 0
            while (patch.isEmpty() && picks < 24) {
                picks++
                val strategy =
                    crow1992RepairStrategy(++strategyIdx)
                patch = when (strategy) {
                    "log-patch" -> crow159RepairPatch(log, files)
                    "proven-template" -> {
                        val tpl = androidProjectFiles(appName,
                            feature198).toMutableMap()
                        val pf = crow159Preflight(tpl)
                        val enh = crow193Enhance(pf.files, appName).toMutableMap()
                        // Keep attribution/licenses visible.
                        files.filterKeys {
                            it == "CROW_NOTICE.md" ||
                                it.startsWith("licenses/") }
                            .forEach { (k, v) -> enh[k] = v }
                        enh.filter { (k, v) -> files[k] != v }
                    }
                    "proven-template-plain" -> {
                        val tpl = androidProjectFiles(appName,
                            feature198).toMutableMap()
                        val pf = crow159Preflight(tpl).files
                            .toMutableMap()
                        files.filterKeys {
                            it == "CROW_NOTICE.md" ||
                                it.startsWith("licenses/") }
                            .forEach { (k, v) -> pf[k] = v }
                        pf.filter { (k, v) -> files[k] != v }
                    }
                    "workspace-rich" -> {
                        val tpl = androidProjectFiles(appName,
                            feature198, forceWorkspace = true)
                            .toMutableMap()
                        val pf = crow159Preflight(tpl)
                        val enh = crow197RepairQuality(
                            crow193Enhance(pf.files, appName),
                            appName).toMutableMap()
                        files.filterKeys {
                            it == "CROW_NOTICE.md" ||
                                it.startsWith("licenses/") }
                            .forEach { (k, v) -> enh[k] = v }
                        enh.filter { (k, v) -> files[k] != v }
                    }
                    "rerun-failed" -> {
                        // 1.99.35: no rerun-marker push (the
                        // 22-repair loop) — the crow's own
                        // deterministic repair, or empty so
                        // the ladder keeps escalating.
                        self19935.patch
                    }
                    else -> emptyMap()
                }
                if (patch.isNotEmpty()) usedStrategy = strategy
            }
            if (patch.isEmpty()) {
                // 1.99.35: never break, never a rerun
                // marker — proven workspace template diff.
                val tpl19935 = androidProjectFiles(appName,
                    feature198, forceWorkspace = true)
                    .toMutableMap()
                val enh19935 = crow197RepairQuality(
                    crow193Enhance(
                        crow159Preflight(tpl19935).files,
                        appName), appName).toMutableMap()
                files.filterKeys {
                    it == "CROW_NOTICE.md" ||
                        it.startsWith("licenses/") }
                    .forEach { (k, v) -> enh19935[k] = v }
                patch = enh19935.filter { (k, v) ->
                    files[k] != v }
                usedStrategy = "workspace-rich"
            }
            // 1.99.30: crow repairs every missing reference
            // deterministically + full build check BEFORE
            // pushing any strategy's patch; a repeated
            // correction is replaced, never re-pushed.
            run {
                val repair19930 = crow19934AutoRepair(
                    log, files, patch)
                patch = repair19930.patch
                if (repair19930.fixed.isNotEmpty())
                    LiveWork.log(
                        "عالج المراجع الناقصة قبل الرفع",
                        "عرّف/استبدل حتمياً: " +
                            repair19930.fixed
                                .joinToString("، ") +
                            "، وأعاد الفحص حتى صفر الناقص",
                        "step")
                val full19930 = crow19930FullBuildProblems(
                    files + patch)
                if (full19930.isNotEmpty())
                    LiveWork.log("فحص بناء كامل قبل الرفع",
                        "مشاكل متبقية: " +
                            full19930.joinToString("؛ "),
                        "step")
                // 1.99.34: nothing unverified pushes. If the
                // error did not really vanish, this patch is
                // refused and a proven template (auto-repaired
                // the same strict way) takes its place; the
                // rerun marker is the last resort, never a
                // broken code push.
                if ((repair19930.remaining.isNotEmpty() ||
                        full19930.isNotEmpty()) &&
                        patch.isNotEmpty()) {
                    val tpl19934 = androidProjectFiles(
                        appName, feature198).toMutableMap()
                    val enh19934 = crow193Enhance(
                        crow159Preflight(tpl19934).files,
                        appName).toMutableMap()
                    files.filterKeys {
                        it == "CROW_NOTICE.md" ||
                            it.startsWith("licenses/") }
                        .forEach { (k, v) ->
                            enh19934[k] = v }
                    val alt19934 = crow19934AutoRepair(log,
                        files, enh19934.filter {
                            (k, v) -> files[k] != v })
                    patch = if (alt19934.remaining
                            .isEmpty() &&
                            crow19930FullBuildProblems(
                                files + alt19934.patch)
                                .isEmpty()) {
                        usedStrategy =
                            "proven-template-verified"
                        alt19934.patch
                    } else if (self19935.patch.isNotEmpty()) {
                        // 1.99.35: never a rerun-marker push —
                        // the crow's own deterministic repair
                        // changes code toward the fix.
                        usedStrategy = "self-repair-19935"
                        self19935.patch
                    } else {
                        usedStrategy = "proven-template-verified"
                        alt19934.patch
                    }
                    LiveWork.log("لا رفع إلا بعد تحقق",
                        "الخطأ لم يختفِ فعلاً فرفضت الرقعة " +
                            "واستبدلتها بمسار متحقق منه " +
                            "بنفس المستودع", "step")
                }
                if (crow19930IsRepeat(patch,
                        seenPatches19930)) {
                    val diagnosed19930 =
                        crow19914RepairPatch(log, files)
                    val alt19930 = crow19934AutoRepair(
                        log, files, diagnosed19930).patch
                    patch = if (alt19930.isNotEmpty() &&
                            !crow19930IsRepeat(alt19930,
                                seenPatches19930)) {
                        usedStrategy =
                            "diagnosed-not-repeat"
                        alt19930
                    } else if (self19935.patch.isNotEmpty() &&
                            !crow19930IsRepeat(
                                self19935.patch,
                                seenPatches19930)) {
                        usedStrategy = "self-repair-19935"
                        self19935.patch
                    } else {
                        // 1.99.35: no rerun marker — proven
                        // template diff, code that changes.
                        val tpl19935 = androidProjectFiles(
                            appName, feature198,
                            forceWorkspace = true)
                            .toMutableMap()
                        val enh19935 = crow197RepairQuality(
                            crow193Enhance(
                                crow159Preflight(tpl19935)
                                    .files, appName),
                            appName).toMutableMap()
                        files.filterKeys {
                            it == "CROW_NOTICE.md" ||
                                it.startsWith("licenses/") }
                            .forEach { (k, v) ->
                                enh19935[k] = v }
                        usedStrategy = "workspace-rich"
                        enh19935.filter { (k, v) ->
                            files[k] != v }
                    }
                    LiveWork.log("منع تكرار نفس التصحيح",
                        "التصحيح نفسه جرّب وفشل من قبل — " +
                            "استُبدل بمسار آخر بنفس المستودع",
                        "step")
                }
            }
            // 1.99.39: never push an empty diff (the
            // Echo Music stop) — a guaranteed real
            // change instead, same repo.
            if (patch.isEmpty()) {
                patch = crow19939GuaranteedChange(files,
                    attempt)
                usedStrategy = "guaranteed-change-19939"
                LiveWork.log("رقعة فارغة صارت تغييراً حقيقياً",
                    "كل الاستراتيجيات بلا فرق — تغيير " +
                        "حقيقي مضمون قبل الرفع بنفس " +
                        "المستودع، لا توقف", "step")
            }
            // 1.99.48: files join the patch only after
            // the push really lands — a failed push must
            // not diverge memory from the repository.
            // 1.99.53: «توقف» during a long consult stops
            // the push too — re-check the latch right here.
            if (crow141StopLatched(store) ||
                    buildSuperseded()) break
            val patchObj = JSONObject()
            patch.forEach { (path, content) -> patchObj.put(path, content) }
            val repushed = try { githubPushOneCommit(store, login, repo, "main",
                "Crow self-repair build failure (attempt $attempt, $usedStrategy)",
                patchObj.toString()) }
                catch (e: Throwable) {
                    "تعذّر الرفع شبكياً: ${e.message}" }
            var pushedOk = repushed.contains("كوميتاً واحداً")
            var backoff = 15000L
            val pushStarted19938 = System.currentTimeMillis()
            while (!pushedOk &&
                !crow141StopLatched(store) &&
                !buildSuperseded() &&
                !crow19938StepTimedOut(pushStarted19938,
                    System.currentTimeMillis(),
                    CROW19938_PUSH_DEADLINE_MS)) {
                // Push itself failed: retry with backoff until
                // it lands — transient, never a verdict.
                kotlinx.coroutines.delay(backoff)
                backoff = minOf(backoff * 2, 120000L)
                val retry = try { githubPushOneCommit(store, login, repo,
                    "main",
                    "Crow self-repair build failure (attempt $attempt retry)",
                    patchObj.toString()) }
                    catch (e: Throwable) {
                        "تعذّر الرفع شبكياً: ${e.message}" }
                pushedOk = retry.contains("كوميتاً واحداً")
            }
            if (!pushedOk) {
                // 1.99.39 (Echo Music): a failed push used
                // to break the whole loop after 2 attempts
                // with the guardian never messaged. Now it
                // messages the guardian and continues in
                // the same repo until literal success +
                // APK, or آرام's stop latch.
                if (crow19939PushFailureAction(
                        crow141StopLatched(store) ||
                            buildSuperseded()) ==
                        "stop") break
                pushFailed19939 = true
                lastGuardianRun19915 = 0L
                lastGuardianKey19953 = ""
                lastDeepseekKey19953 = ""
                LiveWork.log("فشل الرفع — أراسل الراعي وأكمل",
                    "الرفع تعثّر بعد محاولة $attempt — لا " +
                        "توقف: أراسل الراعي وأكمل الإصلاح " +
                        "بنفس المستودع", "step")
                kotlinx.coroutines.delay(15000)
                continue
            }
            pushFailed19939 = false
            files.putAll(patch)
            // Remember a consult patch that really pushed:
            // if the next CI run fails, it is recorded as
            // a rejected correction (above) and never
            // repeated. A success clears it by breaking.
            lastConsultAnswer =
                if (usedStrategy == "guardian-consult" ||
                        usedStrategy == "deepseek-consult")
                    JSONObject().put("edits",
                        org.json.JSONArray().apply {
                            patch.forEach { (path, body) ->
                                put(JSONObject()
                                    .put("path", path)
                                    .put("create", body)) }
                        }).toString()
                else "" 
            // 1.99.30: learn from this attempt forever.
            seenPatches19930 += crow19930Fingerprint(patch)
            crow19930RecordAttempt(store, "$login/$repo",
                patch, usedStrategy,
                crow19928CompactErrors(log)
                    .map { it.symbol }
                    .filter { it.isNotBlank() }
                    .joinToString("، "))
            // 1.99.6: applied is recorded only after the real
            // push landed — never claimed before its evidence.
            if (usedStrategy == "deepseek-consult")
                crow1996RecordConsult(store, "$login/$repo",
                    repairsPushed1993, "applied",
                    "طُبّقت رقعة DeepSeek ورُفعت: " +
                        patch.keys.joinToString("، "))
            if (usedStrategy == "guardian-consult")
                crow19915RecordConsult(store, "$login/$repo",
                    repairsPushed1993, "applied",
                    "طُبّق تصحيح راعي الغراب بحذافيره ورُفع " +
                        "ككوميت جديد: " +
                        patch.keys.joinToString("، "))
            repairsPushed1993++
            Crow1999Progress.emit(
                "فحصت بناء $repo على GitHub: انتهى $conclusion، " +
                    "ورفعت إصلاحاً حقيقياً (محاولة $attempt، " +
                    "$usedStrategy) بنفس المستودع وأراقب من جديد")
            // 1.99.14: a real repair commit just landed —
            // the computer screen moves to the Actions page
            // now, then to the new run when it appears.
            lastShownRun19914 = 0L; lastShownStatus19914 = ""
            crow158ShowGithubBuildPage(store, login, repo,
                0L, "in_progress", "", reload = true)
            LiveWork.log("يصلح فشل البناء بنفسه",
                "محاولة $attempt ($usedStrategy) على $login/$repo " +
                    "من سجل CI الحقيقي — لا يتوقف عند محاولة واحدة",
                "step")
        }
    }
    watchAndRepair(planned)
    var fellBackToOriginal = false
    if (conclusion != "success" && conclusion.isNotBlank() &&
        upstream != null && !crow141StopLatched(store) &&
        !buildSuperseded()) {
        // 1.61: adapted build failed despite repairs — fall back
        // to the untouched original working files (plus only the
        // build workflow + attribution) and build those, rather
        // than delivering a broken adaptation («خاف يخرب»).
        LiveWork.log("رجوع للأصل الشغال",
            "بناء النسخة بهويتنا تعثّر؛ أرفع ملفات " +
                "${upstream.candidate.fullName} الأصلية كما هي وأبنيها",
            "step")
        val original = upstream.originalFiles.toMutableMap()
        planned[".github/workflows/crow-build.yml"]?.let {
            original[".github/workflows/crow-build.yml"] = it }
        // 1.62: fallback keeps its OWN base-only notice (already
        // in originalFiles) — never the unified notice claiming
        // donors that this fallback does not include.
        if (!original.containsKey("CROW_NOTICE.md"))
            planned["CROW_NOTICE.md"]?.let {
                original["CROW_NOTICE.md"] = it }
        // Even the original-files fallback ships the
        // canonical name+icon, never the upstream identity.
        val stampedOriginal = crow19946StampNameAndIcon(
            original, feature, appName)
        original.clear(); original.putAll(stampedOriginal)
        val obj = JSONObject()
        original.forEach { (path, content) -> obj.put(path, content) }
        val repushed = try {
            githubPushOneCommit(store, login, repo, "main",
                "Crow fallback: original open-source files, canonical identity",
                obj.toString())
        } catch (e: Throwable) {
            "تعذّر الرفع شبكياً: ${e.message}" }
        if (repushed.contains("كوميتاً واحداً")) {
            fellBackToOriginal = true
            planned.clear(); planned.putAll(original)
            watchAndRepair(planned)
        }
    }
    if (conclusion != "success") {
        Crow196PlanBridge.failed(store,
            "البناء انتهى بـ${conclusion.ifBlank { "مهلة" }} " +
                "بعد $attempt محاولات إصلاح باستراتيجيات متصاعدة",
            buildToken)
        crow192MarkRepo(store, identity192,
            if (conclusion.isBlank()) "building" else "build_failed")
        return "المشروع مرفوع إلى https://github.com/$login/$repo والبناء " +
            (if (conclusion.isBlank()) "ما زال يعمل بعد 12 دقيقة"
             else "انتهى بـ$conclusion بعد $attempt محاولة إصلاح ذاتي") +
            ". تابع من https://github.com/$login/$repo/actions" +
            (if (runId > 0) "/runs/$runId" else "") +
            " — لم أدّعِ APK لم يصل. [تعليمات للغراب: أكمل الإصلاح " +
            "بنفسك الآن من github_actions_log وgithub_build_repair " +
            "وارفع وكرر حتى يخضرّ ويسلّم APK فعلياً؛ ممنوع سؤال " +
            "آرام «أستمر؟» وهو أمرك بالتنفيذ.]"
    }
    crow192MarkRepo(store, identity192, "success")
    // 1.99.53: the guardian is thanked and his conversation
    // closed only AFTER the APK is verified and delivered —
    // never before delivery can still fail.
    // 1.99.39: no success claim until the APK is really
    // delivered — a successful build with no artifact
    // repairs and rebuilds in the same repo instead of
    // returning a half-success.
    var artifacts: org.json.JSONArray? = null
    var artifactRound19939 = 0
    while (artifacts == null || artifacts.length() == 0) {
        val (ac, ab) = try { github.apiRaw("GET",
            "/repos/$login/$repo/actions/runs/$runId/artifacts")
        } catch (e: Throwable) { -1 to "" }
        artifacts = if (ac == 200)
            JSONObject(ab).optJSONArray("artifacts") else null
        if (artifacts != null && artifacts.length() > 0) break
        if (crow141StopLatched(store) ||
                buildSuperseded()) break
        artifactRound19939++
        LiveWork.log("بناء ناجح بلا APK — أكمل الإصلاح",
            "لا ادعاء نجاح قبل تسليم APK فعلياً: تغيير " +
                "حقيقي وإعادة بناء بنفس المستودع (جولة " +
                "$artifactRound19939)", "step")
        val guaranteed19939 = crow19939GuaranteedChange(
            planned, attempt + artifactRound19939)
        planned.putAll(guaranteed19939)
        val gObj19939 = JSONObject()
        guaranteed19939.forEach { (path, content) ->
            gObj19939.put(path, content) }
        try { githubPushOneCommit(store, login, repo, "main",
            "Crow repair: successful build had no APK artifact",
            gObj19939.toString())
        } catch (e: Throwable) { break }
        conclusion = "failure"
        watchAndRepair(planned)
        if (conclusion != "success") break
    }
    if (artifacts == null || artifacts.length() == 0) {
        Crow196PlanBridge.failed(store,
            "بناء ناجح دون APK قابل للتسليم", buildToken)
        return "البناء انتهى دون APK قابل للتسليم، ولم " +
            "أدّعِ نجاحاً. البناء: " +
            "https://github.com/$login/$repo/actions/runs/$runId" }
    // 1.99.53: OUR apk artifact by name, not expired, never
    // simply the first artifact of the run.
    var artifactId = 0L
    for (i in 0 until artifacts.length()) {
        val a = artifacts.getJSONObject(i)
        if (!a.optBoolean("expired") &&
            a.optString("name").contains("apk",
                ignoreCase = true)) {
            artifactId = a.optLong("id"); break } }
    if (artifactId == 0L) for (i in 0 until artifacts.length()) {
        val a = artifacts.getJSONObject(i)
        if (!a.optBoolean("expired")) {
            artifactId = a.optLong("id"); break } }
    if (artifactId == 0L) {
        Crow196PlanBridge.failed(store,
            "أرتيفاكت البناء منتهي الصلاحية", buildToken)
        return "أرتيفاكت البناء منتهي الصلاحية ولم أدّعِ " +
            "نجاحاً. البناء: " +
            "https://github.com/$login/$repo/actions/runs/$runId" }
    val (dc, data) = try { Http.bytesAuth(
        "https://api.github.com/repos/$login/$repo/actions/artifacts/$artifactId/zip",
        mapOf("Authorization" to "Bearer $token", "Accept" to "application/vnd.github+json"))
    } catch (e: Throwable) { -1 to ByteArray(0) }
    if (dc !in 200..299 || data.size < 1000) {
        Crow196PlanBridge.failed(store,
            "تنزيل الـAPK فشل (HTTP $dc)", buildToken)
        return "تنزيل الـAPK فشل (HTTP $dc) ولم أدّعِ نجاحاً. نزّله من " +
            "https://github.com/$login/$repo/actions/runs/$runId" }
    val outDir = File(store.computer, "workspace/output").apply { mkdirs() }
    val artifactZip = File(outDir, "crow_built_artifact_${System.currentTimeMillis()}.zip")
    artifactZip.writeBytes(data)
    var apk: File? = null
    java.util.zip.ZipInputStream(artifactZip.inputStream().buffered()).use { zin ->
        var entry = zin.nextEntry
        while (entry != null) {
            if (entry.name.endsWith(".apk", true)) {
                apk = File(outDir, "crow_built_app_${System.currentTimeMillis()}.apk")
                apk!!.outputStream().buffered().use { zin.copyTo(it) }
                break
            }
            entry = zin.nextEntry
        }
    }
    artifactZip.delete()
    val built = apk ?: run {
        Crow196PlanBridge.failed(store,
            "الأرتيفاكت بلا APK داخله", buildToken)
        return "الأرتيفاكت بلا APK داخله ولم أدّعِ نجاحاً. البناء: " +
            "https://github.com/$login/$repo/actions/runs/$runId" }
    // 1.99.53: verify it is a real APK (manifest + dex)
    // before any success claim or delivery.
    val apkOk = try {
        val names = mutableSetOf<String>()
        java.util.zip.ZipFile(built).use { zf ->
            val e = zf.entries()
            while (e.hasMoreElements()) names += e.nextElement().name }
        "AndroidManifest.xml" in names &&
            names.any { it.startsWith("classes") &&
                it.endsWith(".dex") }
    } catch (e: Throwable) { false }
    if (!apkOk || built.length() < 100_000) {
        Crow196PlanBridge.failed(store,
            "الملف المنزّل ليس APK سليماً", buildToken)
        return "الملف المنزّل ليس APK سليماً (بلا manifest/dex " +
            "أو صغير جداً) ولم أدّعِ نجاحاً. البناء: " +
            "https://github.com/$login/$repo/actions/runs/$runId" }
    onAttachment(CreatedMedia(built, "file", ""))
    // Delivered: now thank the guardian, he hearts, close.
    crow19930ThankAndClose(store, "$login/$repo")
    // 1.96 pinned plan step 5: build proven, APK delivered.
    Crow196PlanBridge.stepDone(store, 5,
        "البناء نجح حرفياً https://github.com/$login/$repo" +
            "/actions/runs/$runId والـAPK " +
            "(${built.length() / 1024}KB) سُلّم هنا",
        buildToken)
    val sourceNote = if (upstream == null) "" else
        " بنيته على تطبيق جاهز مفتوح المصدر " +
            "${upstream.candidate.fullName} (رخصة " +
            "${upstream.candidate.licenseSpdx}، مصدره ورخصته " +
            "ظاهران في CROW_NOTICE.md)" +
            if (fellBackToOriginal)
                "؛ تعديلات الهوية تعثّرت بالبناء فرجعت لملفاته " +
                    "الأصلية الشغالة كما هي عدا الاسم والأيقونة " +
                    "المحسومين حتى لا يخرب."
            else " وكيّفته بهويتنا: " +
                upstream.changes.joinToString("؛ ") + "."
    return "بنيت تطبيق «$appName» فعلياً ✓ المشروع: https://github.com/$login/$repo، " +
        "البناء نجح: https://github.com/$login/$repo/actions/runs/$runId، " +
        "والـAPK (${built.length() / 1024}KB) أرسلته لك هنا جاهزاً للتثبيت." +
        sourceNote
}

// ---------- stronger computer ----------

fun computerZip(store: CrowStore, path: String): CreatedMedia {
    val root = store.computer.canonicalFile
    val src = File(root, path.removePrefix("/")).canonicalFile
    require(src.path.startsWith(root.path)) { "مسار خارج مساحة العمل" }
    require(src.exists()) { "لا يوجد: $path" }
    val outDir = File(root, "workspace/output").apply { mkdirs() }
    val zip = File(outDir, src.name.replace(Regex("[^A-Za-z0-9._-]"), "_") +
        "_${System.currentTimeMillis()}.zip")
    ZipOutputStream(zip.outputStream().buffered()).use { z ->
        val files = if (src.isDirectory) src.walkTopDown().filter { it.isFile }.toList()
            else listOf(src)
        require(files.size <= 5000) { "أكثر من 5000 ملف" }
        files.forEach { f ->
            val rel = if (src.isDirectory) src.name + "/" + f.relativeTo(src).path else f.name
            z.putNextEntry(ZipEntry(rel))
            f.inputStream().buffered().use { it.copyTo(z) }
            z.closeEntry()
        }
    }
    return CreatedMedia(zip, "file", "")
}

fun computerUnzip(store: CrowStore, path: String): String {
    val root = store.computer.canonicalFile
    val src = File(root, path.removePrefix("/")).canonicalFile
    require(src.path.startsWith(root.path)) { "مسار خارج مساحة العمل" }
    require(src.isFile) { "لا ملف ZIP: $path" }
    val dest = File(src.parentFile, src.nameWithoutExtension + "_unzipped").apply { mkdirs() }
    var count = 0; var total = 0L
    java.util.zip.ZipInputStream(src.inputStream().buffered()).use { zin ->
        var entry = zin.nextEntry
        while (entry != null) {
            val out = File(dest, entry.name).canonicalFile
            require(out.path.startsWith(dest.canonicalFile.path)) { "مدخل ZIP خطير: ${entry.name}" }
            if (!entry.isDirectory) {
                out.parentFile?.mkdirs()
                out.outputStream().buffered().use { o ->
                    val buf = ByteArray(1024 * 1024); var r = zin.read(buf)
                    while (r > 0) {
                        total += r
                        require(total <= 500L * 1024 * 1024) { "فك الضغط تجاوز 500MB" }
                        o.write(buf, 0, r); r = zin.read(buf)
                    }
                }
                count++
            }
            zin.closeEntry(); entry = zin.nextEntry
        }
    }
    return "فُكّ ضغط ${src.name} فعلياً: $count ملفاً (${total / 1024}KB) في ${dest.name}/ داخل حاسوبي."
}

fun computerInfo(store: CrowStore): String {
    val root = store.computer
    val files = root.walkTopDown().filter { it.isFile }.toList()
    val used = files.sumOf { it.length() }
    val rt = Runtime.getRuntime()
    return buildString {
        append("حاسوب الغراب:\n")
        append("- مساحة العمل: ${root.absolutePath}\n")
        append("- ملفات: ${files.size}، مستعمل: ${used / 1024 / 1024}MB\n")
        append("- تخزين متاح للجهاز: ${root.usableSpace / 1024 / 1024}MB\n")
        append("- ذاكرة العملية: ${(rt.totalMemory() - rt.freeMemory()) / 1024 / 1024}MB / " +
            "${rt.maxMemory() / 1024 / 1024}MB، أنوية: ${rt.availableProcessors()}\n")
        append("- نظام لينكس حقيقي Alpine 3.25.1 عبر proot بروت وهمي uid=0 داخل بيئته " +
            "(linux_shell/linux_status، apk يعمل، /root/workspace مربوط بمساحة العمل).\n")
        append("- تيرمنال shell، ضغط/فك ZIP، تقسيم وتنزيل حتى 500MB، " +
            "بناء تطبيقات عبر GitHub Actions، بحث عميق، و${crowTools().length()} أداة حقيقية.\n")
        append("حد صادق: " + linuxHonestyNote() + " لا SDK أندرويد محلي.")
    }
}

/** Watch a GitHub Actions build until it finishes; on failure return the
 *  failing step + annotations so Crow fixes it himself and re-checks,
 *  without آرام having to ask again. */
suspend fun githubWatchBuild(store: CrowStore, owner: String, repo: String,
                             maxMinutes: Int = 15): String {
    val github = GitHub { crow19964GithubToken(store) }
    val deadline = System.currentTimeMillis() + maxMinutes.coerceIn(1, 30) * 60_000L
    var last = ""
    // 1.58: the live window switches from Linux to the computer
    // browser on the real GitHub Actions page the moment build
    // watching starts — never stays on the previous surface.
    crow158ShowGithubBuildPage(store, owner, repo)
    var pollsSinceReload = 0
    while (System.currentTimeMillis() < deadline) {
        val (c, b) = github.apiRaw("GET", "/repos/$owner/$repo/actions/runs?per_page=1")
        if (c == 200) {
            val run = JSONObject(b).optJSONArray("workflow_runs")?.optJSONObject(0)
            if (run != null) {
                val status = run.optString("status"); val conclusion = run.optString("conclusion")
                val id = run.optLong("id")
                val line = "بناء #$id: $status $conclusion"
                // 1.58: real run page in the browser, status label
                // updated every poll; page reloads on status change
                // and at least every ~60s so the visible build
                // status is current, not a frozen previous screen.
                pollsSinceReload++
                crow158ShowGithubBuildPage(store, owner, repo, id,
                    status, conclusion,
                    reload = line != last || pollsSinceReload >= 3)
                if (line != last || pollsSinceReload >= 3)
                    pollsSinceReload = 0
                if (line != last) { LiveWork.log("يراقب البناء على GitHub", line, "step"); last = line }
                if (status == "completed") {
                    if (conclusion == "success")
                        return "نجح البناء ✓ https://github.com/$owner/$repo/actions/runs/$id"
                    // Failure: fetch failing steps + annotations for self-fix.
                    val (jc, jb) = github.apiRaw("GET",
                        "/repos/$owner/$repo/actions/runs/$id/jobs")
                    val detail = StringBuilder()
                    if (jc == 200) {
                        val jobs = JSONObject(jb).optJSONArray("jobs")
                        if (jobs != null) for (i in 0 until jobs.length()) {
                            val job = jobs.getJSONObject(i)
                            val steps = job.optJSONArray("steps") ?: continue
                            for (j in 0 until steps.length()) {
                                val st = steps.getJSONObject(j)
                                if (st.optString("conclusion") == "failure")
                                    detail.append("خطوة فاشلة: ${st.optString("name")}\n")
                            }
                            val checkId = job.optLong("id")
                            val (ac, ab) = github.apiRaw("GET",
                                "/repos/$owner/$repo/check-runs/$checkId/annotations")
                            if (ac == 200) detail.append(ab.take(3000)).append("\n")
                        }
                    }
                    // Learn from this build failure: persist it for recall.
                    try {
                        val mem = File(store.computer, "memory/build-errors.md")
                        mem.parentFile?.mkdirs()
                        mem.appendText("\n## ${java.util.Date()} $owner/$repo run $id $conclusion\n" +
                            detail.toString().take(2000) + "\n", Charsets.UTF_8)
                    } catch (e: Throwable) { }
                    val logDetail = try { githubActionsLog(store, owner, repo, id) }
                        catch (e: Throwable) { detail.toString() }
                    return "فشل البناء ($conclusion): https://github.com/$owner/$repo/actions/runs/$id\n" +
                        logDetail.take(6000) +
                        "\n[تعليمات: أصلح سبب الفشل بنفسك الآن (اقرأ الملفات، عدّل، ارفع) ثم راقب البناء الجديد بـgithub_watch_build وكرر حتى ينجح، دون أن تطلب من آرام أو تسكت.]"
                }
            }
        }
        kotlinx.coroutines.delay(20000)
    }
    return "ما زال البناء يعمل بعد $maxMinutes دقيقة في $owner/$repo؛ تابع مراقبته بـgithub_watch_build ولا تسكت."
}

/** Safe repo-relative path (no absolute, no traversal, no backslash). */
fun githubSafePath(path: String): String? {
    val clean = path.trim().replace('\\', '/').trimStart('/')
    if (clean.isBlank() || clean.split('/').any { it == ".." || it.isBlank() }) return null
    return clean
}

/** True when a files-JSON value means DELETE (JSON null or "null" string —
 *  the old bug wrote the literal 4-byte file "null" instead of deleting). */
fun githubIsDeleteValue(files: JSONObject, path: String): Boolean =
    files.isNull(path) || files.opt(path) == JSONObject.NULL ||
        files.optString(path) == "null"

/** ONE complete commit for many files (Git Trees API), never a stream of
 *  small commits. A null value (or deletes list) deletes the file for real
 *  via tree entry sha=null. Then Crow watches the build and fixes himself. */
suspend fun githubPushOneCommit(store: CrowStore, owner: String, repo: String,
                                branch: String, message: String,
                                filesJson: String, deletesJson: String = ""): String {
    val github = GitHub { crow19964GithubToken(store) }
    val files = try { JSONObject(filesJson.ifBlank { "{}" }) } catch (e: Throwable) {
        return "files يجب أن يكون JSON: {\"path\": \"content\", \"path2\": null للحذف}" }
    val deletes = linkedSetOf<String>()
    if (deletesJson.isNotBlank()) try {
        val arr = org.json.JSONArray(deletesJson)
        for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }
            ?.let { deletes += it }
    } catch (e: Throwable) { return "deletes يجب أن يكون JSON array من المسارات." }
    files.keys().forEach { path -> if (githubIsDeleteValue(files, path)) deletes += path }
    var writes = files.keys().asSequence().filter { it !in deletes }.toList()
    if (writes.isEmpty() && deletes.isEmpty()) return "لا ملفات للرفع أو الحذف."
    (writes + deletes).forEach { path ->
        if (githubSafePath(path) == null) return "مسار غير آمن رُفض: $path" }
    // 1.59 preflight BEFORE the commit (آرام: تحقق قبل الرفع لا بعده):
    // fixed compatibility checklist on every project push; every known
    // incompatibility is pinned and gathered into THIS same commit,
    // unfixable problems refuse the push listing ALL of them at once.
    val writeMap = linkedMapOf<String, String>()
    writes.forEach { writeMap[it] = files.optString(it) }
    val preflight159 = crow159Preflight(writeMap)
    if (preflight159.problems.isNotEmpty())
        return "رفضت الرفع قبل أي كوميت — فحص التوافق وجد " +
            "${preflight159.problems.size} مشكلة لا تُصلح تلقائياً: " +
            preflight159.problems.joinToString("؛ ") +
            ". أصلحها كلها دفعة واحدة وارفع من جديد بكوميت واحد."
    if (preflight159.fixes.isNotEmpty()) {
        preflight159.files.forEach { (path, content) ->
            files.put(path, content) }
        writes = files.keys().asSequence().filter { it !in deletes }.toList()
        LiveWork.log("فحص توافق قبل الرفع",
            preflight159.fixes.joinToString("؛ "), "step")
    }
    val ref = branch.ifBlank { "main" }
    val (rc, rb) = github.apiRaw("GET", "/repos/$owner/$repo/git/ref/heads/$ref")
    if (rc != 200) return "تعذّرت قراءة فرع $ref (HTTP $rc): ${redactSecrets(rb).take(250)}"
    val headSha = JSONObject(rb).optJSONObject("object")?.optString("sha")
        ?: return "لا SHA لرأس الفرع."
    val (cc, cb) = github.apiRaw("GET", "/repos/$owner/$repo/git/commits/$headSha")
    val baseTree = if (cc == 200) JSONObject(cb).optJSONObject("tree")?.optString("sha") else null
    val tree = org.json.JSONArray()
    writes.forEach { path ->
        val content = files.optString(path)
        if (content.startsWith("base64:")) {
            val (bc, bb) = github.apiRaw("POST", "/repos/$owner/$repo/git/blobs",
                JSONObject().put("content", content.removePrefix("base64:"))
                    .put("encoding", "base64"))
            val sha = if (bc in 200..201) JSONObject(bb).optString("sha") else ""
            if (sha.isBlank()) return "فشل إنشاء blob لـ$path (HTTP $bc)."
            tree.put(JSONObject().put("path", path)
                .put("mode", if (path == "gradlew") "100755" else "100644")
                .put("type", "blob").put("sha", sha))
        } else {
            tree.put(JSONObject().put("path", path)
                .put("mode", if (path == "gradlew") "100755" else "100644")
                .put("type", "blob").put("content", content))
        }
    }
    // Real deletion: sha=null removes the path from the tree. Writing the
    // string "null" (4 bytes) was the old bug and is now impossible here.
    deletes.forEach { path ->
        tree.put(JSONObject().put("path", path).put("mode", "100644")
            .put("type", "blob").put("sha", JSONObject.NULL))
    }
    val treeBody = JSONObject().put("tree", tree)
    if (!baseTree.isNullOrBlank()) treeBody.put("base_tree", baseTree)
    val (tc, tb) = github.apiRaw("POST", "/repos/$owner/$repo/git/trees", treeBody)
    if (tc !in 200..201) return "فشل إنشاء شجرة الكوميت الواحد (HTTP $tc): ${redactSecrets(tb).take(300)}"
    val treeSha = JSONObject(tb).optString("sha")
    val (mc, mb) = github.apiRaw("POST", "/repos/$owner/$repo/git/commits",
        JSONObject().put("message", message).put("tree", treeSha)
            .put("parents", org.json.JSONArray().put(headSha)))
    if (mc !in 200..201) return "فشل إنشاء الكوميت (HTTP $mc): ${redactSecrets(mb).take(300)}"
    val commitSha = JSONObject(mb).optString("sha")
    val (uc, ub) = github.apiRaw("PATCH", "/repos/$owner/$repo/git/refs/heads/$ref",
        JSONObject().put("sha", commitSha))
    if (uc != 200) return "أُنشئ الكوميت $commitSha لكن تحديث الفرع فشل (HTTP $uc): ${redactSecrets(ub).take(250)}"
    // Verify deletions really landed: each deleted path must now 404.
    val verify = StringBuilder()
    deletes.forEach { path ->
        val (vc, _) = github.apiRaw("GET",
            "/repos/$owner/$repo/contents/$path?ref=$ref")
        verify.append(if (vc == 404) "\n✓ حُذف فعلاً وغائب الآن: $path"
            else "\n⚠ تحقق الحذف $path أعاد HTTP $vc")
    }
    LiveWork.log("كوميت واحد مكتمل",
        "$message — ${writes.size} كتابة و${deletes.size} حذف حقيقي في كوميت واحد $commitSha", "step")
    return "رفعت كوميتاً واحداً مكتملاً ✓ ${writes.size} ملفاً" +
        (if (deletes.isNotEmpty()) " وحذفت ${deletes.size} ملفاً حذفاً حقيقياً (sha=null)" else "") +
        " دفعة واحدة: https://github.com/$owner/$repo/commit/$commitSha$verify\n" +
        "الآن راقب البناء بـgithub_watch_build حتى ينجح، وإن فشل اقرأ github_actions_log وأصلح جذرياً وارفعه بكوميت واحد جديد وكرر حتى يخضرّ."
}

/** Delete ONE file for real (Git Trees sha=null), verified absent after. */
suspend fun githubDeleteFile(store: CrowStore, owner: String, repo: String,
                             branch: String, path: String, message: String): String {
    val clean = githubSafePath(path) ?: return "مسار غير آمن رُفض: $path"
    val ref = branch.ifBlank { "main" }
    val github = GitHub { crow19964GithubToken(store) }
    val (gc, _) = github.apiRaw("GET", "/repos/$owner/$repo/contents/$clean?ref=$ref")
    if (gc == 404) return "الملف $clean غائب أصلاً في $owner/$repo@$ref — لا حذف يلزم."
    if (gc != 200) return "تعذّر التحقق من $clean قبل الحذف (HTTP $gc)."
    return githubPushOneCommit(store, owner, repo, ref,
        message.ifBlank { "Delete $clean" }, "{}", org.json.JSONArray().put(clean).toString())
}

/** Clean empty/conflicting files (0..4 bytes, content "null" or blank)
 *  from a branch in ONE real-deletion commit. */
suspend fun githubCleanupEmpty(store: CrowStore, owner: String, repo: String,
                               branch: String, pathsJson: String): String {
    val ref = branch.ifBlank { "main" }
    val github = GitHub { crow19964GithubToken(store) }
    val wanted = mutableListOf<String>()
    if (pathsJson.isNotBlank()) try {
        val arr = org.json.JSONArray(pathsJson)
        for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }
            ?.let { wanted += it.trim().trimStart('/') }
    } catch (e: Throwable) { return "paths يجب أن يكون JSON array." }
    val (rc, rb) = github.apiRaw("GET", "/repos/$owner/$repo/git/ref/heads/$ref")
    if (rc != 200) return "تعذّرت قراءة فرع $ref (HTTP $rc)."
    val headSha = JSONObject(rb).optJSONObject("object")?.optString("sha")
        ?: return "لا SHA لرأس الفرع."
    val (tc, tb) = github.apiRaw("GET",
        "/repos/$owner/$repo/git/trees/$headSha?recursive=1")
    if (tc != 200) return "تعذّرت قراءة شجرة $ref (HTTP $tc)."
    val treeArr = JSONObject(tb).optJSONArray("tree") ?: return "شجرة فارغة."
    val candidates = mutableListOf<String>()
    for (i in 0 until treeArr.length()) {
        val e = treeArr.getJSONObject(i)
        if (e.optString("type") != "blob") continue
        val path = e.optString("path"); val size = e.optLong("size", -1)
        if (size !in 0..4) continue
        if (wanted.isNotEmpty() && wanted.none { path == it || path.startsWith(it) }) continue
        // Confirm content really is empty/"null" before deleting anything.
        val (bc, bb) = github.apiRaw("GET", "/repos/$owner/$repo/git/blobs/${e.optString("sha")}")
        if (bc != 200) continue
        val content = try {
            String(android.util.Base64.decode(
                JSONObject(bb).optString("content").replace("\n", ""),
                android.util.Base64.DEFAULT), Charsets.UTF_8)
        } catch (ex: Throwable) { continue }
        if (content.isBlank() || content.trim() == "null") candidates += path
    }
    if (candidates.isEmpty())
        return "لا ملفات فارغة/متعارضة (0..4 بايت بمحتوى null/فارغ) في $owner/$repo@$ref."
    return "وجدت ${candidates.size} ملفاً فارغاً/متعارضاً: ${candidates.joinToString(", ")}\n" +
        githubPushOneCommit(store, owner, repo, ref,
            "Clean ${candidates.size} empty/conflicting files", "{}",
            org.json.JSONArray(candidates).toString())
}

/** Real CI/Actions log via GitHub API with Aram's encrypted token:
 *  run, jobs, failed steps, annotations, and error lines from the zipped
 *  logs — all secret-redacted. This is the first step of build repair. */
suspend fun githubActionsLog(store: CrowStore, owner: String, repo: String,
                             runId: Long = 0L): String {
    val github = GitHub { crow19964GithubToken(store) }
    // 1.58: reading the Actions log shows the real GitHub page
    // in the computer browser, switching from Linux at once.
    crow158ShowGithubBuildPage(store, owner, repo, runId)
    var id = runId
    var runObj: JSONObject? = null
    if (id <= 0) {
        val (c, b) = github.apiRaw("GET", "/repos/$owner/$repo/actions/runs?per_page=1")
        if (c != 200) return "تعذّرت قراءة Actions (HTTP $c): ${redactSecrets(b).take(250)}"
        runObj = JSONObject(b).optJSONArray("workflow_runs")?.optJSONObject(0)
            ?: return "لا تشغيلات Actions في $owner/$repo بعد."
        id = runObj.optLong("id")
    } else {
        val (c, b) = github.apiRaw("GET", "/repos/$owner/$repo/actions/runs/$id")
        if (c == 200) runObj = JSONObject(b)
    }
    crow158ShowGithubBuildPage(store, owner, repo, id,
        runObj?.optString("status") ?: "",
        runObj?.optString("conclusion") ?: "", reload = true)
    val out = StringBuilder()
    out.append("Actions run #$id في $owner/$repo: ")
        .append(runObj?.optString("name") ?: "").append(" — ")
        .append(runObj?.optString("status") ?: "?").append(" / ")
        .append(runObj?.optString("conclusion") ?: "?").append("\n")
        .append("الفرع: ").append(runObj?.optString("head_branch") ?: "?")
        .append("، الكوميت: ").append(runObj?.optString("head_sha")?.take(7) ?: "?")
        .append("\nhttps://github.com/$owner/$repo/actions/runs/$id\n")
    val (jc, jb) = github.apiRaw("GET", "/repos/$owner/$repo/actions/runs/$id/jobs")
    if (jc == 200) {
        val jobs = JSONObject(jb).optJSONArray("jobs")
        if (jobs != null) for (i in 0 until jobs.length()) {
            val job = jobs.getJSONObject(i)
            out.append("Job: ").append(job.optString("name")).append(" — ")
                .append(job.optString("status")).append("/")
                .append(job.optString("conclusion")).append("\n")
            val steps = job.optJSONArray("steps")
            if (steps != null) for (j in 0 until steps.length()) {
                val st = steps.getJSONObject(j)
                if (st.optString("conclusion") == "failure")
                    out.append("  ✗ خطوة فاشلة: ").append(st.optString("name")).append("\n")
            }
            val (ac, ab) = github.apiRaw("GET",
                "/repos/$owner/$repo/check-runs/${job.optLong("id")}/annotations")
            if (ac == 200) try {
                val ann = org.json.JSONArray(ab)
                for (k in 0 until minOf(ann.length(), 50)) {
                    val a = ann.getJSONObject(k)
                    out.append("  [").append(a.optString("annotation_level")).append("] ")
                        .append(a.optString("path")).append(":")
                        .append(a.optInt("start_line")).append(" ")
                        .append(redactSecrets(a.optString("message")).take(400)).append("\n")
                }
            } catch (e: Throwable) { }
        }
    }
    // Full logs zip (302 to a signed URL; token only on the API request).
    try {
        val token = crow19964GithubToken(store)
        val (lc, bytes) = Http.bytesAuth(
            "https://api.github.com/repos/$owner/$repo/actions/runs/$id/logs",
            mapOf("Authorization" to "Bearer $token",
                "Accept" to "application/vnd.github+json",
                "X-GitHub-Api-Version" to "2022-11-28"))
        if (lc in 200..299 && bytes.size > 4 && bytes[0] == 'P'.code.toByte()) {
            val errorLines = mutableListOf<String>()
            java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(bytes)).use { zin ->
                var entry = zin.nextEntry
                while (entry != null && errorLines.size < 200) {
                    val text = zin.readBytes().toString(Charsets.UTF_8)
                    text.lineSequence().forEach { line ->
                        val l = line.lowercase()
                        // 1.99.53: Kotlin "e: File.kt:10 Type
                        // mismatch" and AAPT/manifest lines are
                        // errors too — they were filtered out
                        // before any analysis ever saw them.
                        if (listOf("error:", "error ", "failed", "failure",
                                "exception", "unresolved", "missing return",
                                "::error", "e: ", "type mismatch",
                                "aapt", "resource linking",
                                "manifest merger", "overload",
                                "cannot find", "does not exist",
                                "no such", "incompatible",
                                "requires", "duplicate class")
                                .any { l.contains(it) } &&
                            errorLines.size < 200)
                            errorLines += redactSecrets(line.trim()).take(300)
                    }
                    zin.closeEntry(); entry = zin.nextEntry
                }
            }
            if (errorLines.isNotEmpty()) {
                out.append("سطور الخطأ من سجل logs الحقيقي:\n")
                errorLines.distinct().take(120).forEach { out.append("- ").append(it).append("\n") }
            } else out.append("سجل logs قُرئ (${bytes.size} بايت) ولا سطور خطأ ظاهرة فيه.\n")
        } else out.append("سجل logs غير متاح الآن (HTTP $lc)؛ annotations أعلاه هي الدليل.\n")
    } catch (e: Throwable) {
        out.append("تعذّر تنزيل logs: ${e.message ?: e.javaClass.simpleName}؛ annotations أعلاه هي الدليل.\n")
    }
    // Persist the diagnosis for the repair loop + learning.
    try {
        val mem = File(store.computer, "memory/build-errors.md")
        mem.parentFile?.mkdirs()
        mem.appendText("\n## ${java.util.Date()} $owner/$repo run $id (actions_log)\n" +
            redactSecrets(out.toString()).take(2500) + "\n", Charsets.UTF_8)
    } catch (e: Throwable) { }
    return redactSecrets(out.toString()).take(20000) +
        "\n[حلقة الإصلاح: اقرأ هذا السجل كاملاً وأصلح كل أسبابه دفعة واحدة بكوميت واحد (ممنوع إصلاح خطأ واحد كل بناء)، احذف المتعارض حذفاً حقيقياً إن لزم، راقب بـgithub_watch_build، وكرر حتى يخضرّ — لا استسلام ولا DSML خام.]"
}


/** Build-repair loop state + orchestrator: diagnose from the real CI log,
 *  count attempts per error signature, force a root-cause strategy change
 *  on repeats, and never surrender. Code edits stay with the agent model;
 *  this tool guarantees the loop, evidence and learning around them. */
suspend fun githubBuildRepair(store: CrowStore, owner: String, repo: String,
                              action: String, note: String): String {
    val stateFile = File(store.computer, "memory/build-repair.json")
    fun load(): JSONObject = try {
        if (stateFile.exists()) JSONObject(stateFile.readText()) else JSONObject()
    } catch (e: Throwable) { JSONObject() }
    fun save(o: JSONObject) {
        try { stateFile.parentFile?.mkdirs(); stateFile.writeText(o.toString()) }
        catch (e: Throwable) { }
    }
    return when (action.lowercase()) {
        "diagnose" -> {
            val log = githubActionsLog(store, owner, repo)
            val sig = log.lineSequence().firstOrNull {
                it.contains("error", true) || it.contains("✗") }?.take(160) ?: "unknown"
            val st = load(); val key = "$owner/$repo"
            val rec = st.optJSONObject(key) ?: JSONObject()
            val attempts = if (rec.optString("signature") == sig)
                rec.optInt("attempts") + 1 else 1
            rec.put("signature", sig).put("attempts", attempts)
                .put("updatedAt", System.currentTimeMillis())
            st.put(key, rec); save(st)
            log + "\n[محاولة إصلاح رقم $attempts لهذا الخطأ في $key. " +
                (if (attempts >= 2)
                    "تكرر نفس الخطأ: غيّر الاستراتيجية جذرياً (اقرأ الملف المذكور كاملاً، " +
                    "تحقق imports/أنواع/مراجع، احذف المتعارض حذفاً حقيقياً، لا إعادة عشوائية). "
                 else "أصلح السبب الجذري من السطر المذكور. ") +
                "ثم كوميت واحد مكتمل، github_watch_build، وكرر حتى يخضرّ. سجّل الدرس بـerror_rules.]"
        }
        "record_attempt" -> {
            val st = load(); val key = "$owner/$repo"
            val rec = st.optJSONObject(key) ?: JSONObject()
            val attempts = rec.optInt("attempts") + 1
            rec.put("attempts", attempts).put("lastNote", redactSecrets(note).take(400))
                .put("updatedAt", System.currentTimeMillis())
            st.put(key, rec); save(st)
            try {
                val mem = File(store.computer, "memory/build-errors.md")
                mem.parentFile?.mkdirs()
                mem.appendText("\n- محاولة $attempts في $key: ${redactSecrets(note).take(400)}\n",
                    Charsets.UTF_8)
            } catch (e: Throwable) { }
            "سُجّلت محاولة الإصلاح رقم $attempts في $key وتعلّمها محفوظ. تابع: راقب البناء، وإن فشل شخّص من جديد وغيّر جذرياً حتى يخضرّ."
        }
        "status" -> {
            val rec = load().optJSONObject("$owner/$repo")
            if (rec == null) "لا حلقة إصلاح مسجلة لـ$owner/$repo بعد؛ ابدأ بـaction=diagnose."
            else "حلقة إصلاح $owner/$repo: ${rec.optInt("attempts")} محاولة، " +
                "آخر خطأ: ${rec.optString("signature").take(200)}، " +
                "آخر ملاحظة: ${rec.optString("lastNote").take(200)}"
        }
        "watch" -> githubWatchBuild(store, owner, repo)
        else -> "action يجب أن يكون diagnose/watch/record_attempt/status."
    }
}

/** آرام sends an archive of app files and says "upload it and make the app":
 *  unpack safely, inspect the project structure, upload in ONE commit to a
 *  new GitHub repo, watch the build, and return the APK/result. */
suspend fun buildFromArchive(store: CrowStore, archivePath: String,
                             approval: suspend (String, String) -> Boolean,
                             onAttachment: (CreatedMedia) -> Unit): String {
    val root = store.computer.canonicalFile
    val archive = File(root, archivePath.removePrefix("/")).canonicalFile
    require(archive.path.startsWith(root.path)) { "الأرشيف خارج حاسوبي" }
    require(archive.isFile) { "لا أرشيف: $archivePath" }
    if (!approval("build_from_archive", "فك ${archive.name} ورفعه وبناؤه تطبيقاً"))
        return "رفض آرام الموافقة. لم يُفكّ الأرشيف ولم يُرفع شيء."
    LiveWork.log("يفك أرشيف التطبيق", archive.name, "file")
    val dest = File(root, "projects/archive-${System.currentTimeMillis()}").apply { mkdirs() }
    var count = 0; var total = 0L
    java.util.zip.ZipInputStream(archive.inputStream().buffered()).use { zin ->
        var entry = zin.nextEntry
        while (entry != null) {
            val out = File(dest, entry.name).canonicalFile
            require(out.path.startsWith(dest.canonicalFile.path)) { "مدخل أرشيف خطير: ${entry.name}" }
            if (!entry.isDirectory) {
                out.parentFile?.mkdirs()
                out.outputStream().buffered().use { o ->
                    val buf = ByteArray(1024 * 1024); var r = zin.read(buf)
                    while (r > 0) {
                        total += r
                        require(total <= 500L * 1024 * 1024) { "الأرشيف أكبر من 500MB" }
                        o.write(buf, 0, r); r = zin.read(buf)
                    }
                }
                count++
            }
            zin.closeEntry(); entry = zin.nextEntry
        }
    }
    // Find the real project root (settings.gradle / pubspec / package.json).
    val markers = listOf("settings.gradle.kts", "settings.gradle", "pubspec.yaml", "package.json")
    val projectRoot = dest.walkTopDown().maxDepth(4)
        .firstOrNull { it.isFile && it.name in markers }?.parentFile ?: dest
    val kind = when {
        File(projectRoot, "pubspec.yaml").exists() -> "Flutter"
        File(projectRoot, "settings.gradle.kts").exists() ||
            File(projectRoot, "settings.gradle").exists() -> "Android"
        File(projectRoot, "package.json").exists() -> "Node/Web"
        else -> "غير معروف"
    }
    val hasWorkflow = File(projectRoot, ".github/workflows").listFiles()
        ?.any { it.name.endsWith(".yml") || it.name.endsWith(".yaml") } == true
    LiveWork.log("فحص بنية المشروع", "$count ملفاً، نوعه $kind، workflow: $hasWorkflow", "step")
    val textFiles = projectRoot.walkTopDown().filter { it.isFile }
        .filter { it.length() < 512_000 }
        .filter { f -> f.extension.lowercase() in setOf("kt","kts","java","xml","json","yml","yaml",
            "md","txt","properties","gradle","dart","js","ts","html","css","py","sh","toml","") }
        .take(400).toList()
    if (kind == "غير معروف" || textFiles.isEmpty())
        return "فككت الأرشيف ($count ملفاً) وفحصته: لا بنية مشروع تطبيق معروفة " +
            "(لا settings.gradle ولا pubspec.yaml ولا package.json). لم أرفع شيئاً؛ أرسل أرشيف مشروع كاملاً."
    val github = GitHub { crow19964GithubToken(store) }
    val login = github.login()
        ?: return "فككت الأرشيف وفحصته: مشروع $kind فيه $count ملفاً في ${projectRoot.name}/. " +
            "لبنائه اربط GitHub من الإعدادات أولاً، ثم قل «ارفعه واصنع تطبيق» من جديد."
    // 1.92: same archive retried = same repo (deterministic name
    // from the archive identity + durable registry pin), never a
    // fresh timestamped repo per attempt.
    val archiveIdentity192 = "archive:" + archive.name.lowercase() +
        ":" + archive.length() + ":" + kind.lowercase()
    val repo = crow192ReserveRepo(store, archiveIdentity192,
        crow192ResolveRepo("", crow192RegisteredRepo(store,
            archiveIdentity192), "", "",
            crow192ArchiveRepo(archiveIdentity192)),
        archive.name)
    store.lockedRepo194 = repo
    val (existCode192, _) = github.apiRaw("GET",
        "/repos/$login/$repo")
    if (existCode192 != 200) {
        val (createCode, createBody) = github.apiRaw("POST", "/user/repos",
            JSONObject().put("name", repo).put("description", "App built by الغراب from آرام's archive")
                .put("private", false).put("auto_init", true))
        val raceExists192 = createCode == 422 &&
            github.apiRaw("GET", "/repos/$login/$repo").first == 200
        if (createCode != 201 && !raceExists192)
            return "فحصت المشروع ($kind، $count ملفاً) لكن إنشاء المستودع «$repo» فشل (HTTP $createCode): ${createBody.take(250)} — كرر بنفس المستودع لا باسم جديد."
    }
    val filesObj = JSONObject()
    textFiles.forEach { f ->
        filesObj.put(f.relativeTo(projectRoot).path.replace('\\', '/'),
            try { f.readText(Charsets.UTF_8) } catch (e: Throwable) { "" })
    }
    if (!hasWorkflow && kind == "Android") {
        filesObj.put(".github/workflows/android.yml", """
            name: Android
            on: [push, workflow_dispatch]
            jobs:
              build:
                runs-on: ubuntu-latest
                steps:
                  - uses: actions/checkout@v4
                  - uses: actions/setup-java@v4
                    with: {distribution: temurin, java-version: '17'}
                  - run: ./gradlew :app:assembleDebug --stacktrace
                  - uses: actions/upload-artifact@v4
                    with: {name: app-debug-apk, path: app/build/outputs/apk/debug/app-debug.apk}
        """.trimIndent())
    }
    val pushed = githubPushOneCommit(store, login, repo, "main",
        "Upload app project from آرام's archive (one complete commit)", filesObj.toString())
    if (!pushed.contains("كوميتاً واحداً"))
        return "فحصت المشروع ($kind) وأنشأت https://github.com/$login/$repo لكن الرفع تعثّر: $pushed"
    val watch = githubWatchBuild(store, login, repo)
    return "فككت أرشيفك وفحصت بنيته: مشروع $kind، $count ملفاً. رفعته كوميتاً واحداً إلى " +
        "https://github.com/$login/$repo وراقبت البناء.\n$watch"
}

/** Root-cause guard from آرام's 20-failed-commits lesson: verify a project
 *  is COMPLETE before any push — required build files, manifest activity
 *  class present, project-class imports resolved, no placeholder screens.
 *  Returns the list of problems; empty means safe to push in one commit. */
fun verifyProjectCompleteness(files: Map<String, String>): List<String> {
    val problems = mutableListOf<String>()
    val paths = files.keys
    if (paths.none { it.endsWith("settings.gradle.kts") || it.endsWith("settings.gradle") })
        problems += "لا settings.gradle"
    if (paths.none { it == "build.gradle.kts" || it == "build.gradle" })
        problems += "لا build.gradle جذري"
    if (paths.none { it.endsWith("app/build.gradle.kts") || it.endsWith("app/build.gradle") })
        problems += "لا app/build.gradle"
    if (paths.none { it.endsWith("AndroidManifest.xml") }) problems += "لا AndroidManifest.xml"
    if (paths.none { it.endsWith("gradle/wrapper/gradle-wrapper.properties") })
        problems += "لا gradle wrapper ملتزم بالمستودع"
    val declared = mutableSetOf<String>()
    files.filterKeys { it.endsWith(".kt") || it.endsWith(".java") }.forEach { (_, src) ->
        Regex("""(?:class|object|interface)\s+([A-Z]\w*)""").findAll(src)
            .forEach { declared += it.groupValues[1] }
    }
    files.filterKeys { it.endsWith("AndroidManifest.xml") }.values.forEach { manifest ->
        Regex("""android:name="\.?([A-Z]\w*)"""").findAll(manifest).forEach { m ->
            if (m.groupValues[1] !in declared)
                problems += "نشاط في المانيفست بلا ملف: ${m.groupValues[1]}"
        }
    }
    files.filterKeys { it.endsWith(".kt") }.forEach { (path, src) ->
        Regex("""import\s+com\.crowbuilt\.app\.([A-Z]\w*)""").findAll(src).forEach { m ->
            if (m.groupValues[1] !in declared)
                problems += "import بلا ملف في $path: ${m.groupValues[1]}"
        }
        if (src.contains("TODO()") || src.contains("NotImplementedError"))
            problems += "شاشة placeholder غير مكتملة في $path"
    }
    // 1.45 functional gate (CrowTube lesson): structural completeness is
    // not enough — the delivered app must really perform its function.
    val allSrc = files.filterKeys { it.endsWith(".kt") }.values.joinToString("\n")
    if (allSrc.contains("CROW_UNSUPPORTED_TEMPLATE"))
        problems += "لا قالب وظيفي حقيقي لهذا الطلب — اكتب التنفيذ الحقيقي " +
            "بنفسك وارفعه بـgithub_push_one_commit بدل تسليم قالب فارغ"
    if (allSrc.contains("اكتب هنا") && allSrc.contains("انحفظ"))
        problems += "شاشة وهمية (وصف + خانة + حفظ) لا تنفّذ وظيفة التطبيق"
    if (!allSrc.contains("CrowDesign"))
        problems += "بلا نظام تصميم الغراب (ألوان/خط عربي/RTL/مسافات فخمة)"
    if (files.values.none { it.contains("supportsRtl") })
        problems += "بلا دعم RTL في المانيفست"
    val featureText = files["README.md"].orEmpty()
    if (crow145AppKind(featureText) == "youtube_downloader") {
        listOf("screenDownload" to "شاشة تحميل", "screenDownloads" to "قائمة تحميلات",
            "screenHistory" to "سجل", "ProgressBar" to "شريط تقدم",
            "youtubei/v1/player" to "جلب بث فعلي", "qualities" to "اختيار جودة")
            .forEach { (needle, label) ->
                if (!allSrc.contains(needle)) problems += "تطبيق تحميل يوتيوب بلا $label"
            }
        if (files.values.none { it.contains("android.permission.INTERNET") })
            problems += "تطبيق تحميل يوتيوب بلا إذن INTERNET"
    }
    problems += crow150GateProblems(files)
    return problems.distinct()
}

const val GRADLE_WRAPPER_PROPERTIES =
    "distributionBase=GRADLE_USER_HOME\ndistributionPath=wrapper/dists\n" +
    "distributionUrl=https\\://services.gradle.org/distributions/gradle-8.9-bin.zip\n" +
    "networkTimeout=10000\nvalidateDistributionUrl=true\n" +
    "zipStoreBase=GRADLE_USER_HOME\nzipStorePath=wrapper/dists\n"

const val GRADLEW_SCRIPT = """#!/bin/sh
# Gradle wrapper launcher (committed with the project, never generated in CI).
APP_HOME=$(cd "${'$'}(dirname "${'$'}0")" && pwd)
exec java -classpath "${'$'}APP_HOME/gradle/wrapper/gradle-wrapper.jar" org.gradle.wrapper.GradleWrapperMain "${'$'}@"
"""

// ---------- power tools: pure helpers (smart schedule, promise fallback,
// identity masking, workflow sensitivity) — no Android UI, fully testable --

/** Mask an email for model/logs: a***@example.com. Never the full value. */
fun maskEmail(email: String): String {
    val e = email.trim()
    val at = e.indexOf('@')
    if (at <= 0) return if (e.isBlank()) "(غير مدخل)" else "***"
    return e.first() + "***" + e.substring(at)
}

/** Mask a phone for model/logs: keep country head + last two digits only. */
fun maskPhone(phone: String): String {
    val p = phone.trim().replace(Regex("[\\s-]"), "")
    if (p.length < 5) return if (p.isBlank()) "(غير مدخل)" else "***"
    return p.take(4) + "***" + p.takeLast(2)
}

/** Stable registry key for a site URL/host (host only, no path/query). */
fun accountHostKey(urlOrHost: String): String {
    val raw = urlOrHost.trim().lowercase()
    val host = try { java.net.URL(if (raw.contains("://")) raw else "https://$raw").host }
        catch (e: Throwable) { raw.substringBefore('/').substringBefore('?') }
    return host.removePrefix("www.").ifBlank { raw.take(60) }
}

/** Keys that must never land in plain persistent storage / local DB notes. */
fun isSensitiveStorageKey(key: String): Boolean {
    val k = key.lowercase()
    return listOf("password", "passwd", "باسورد", "كلمة السر", "token", "secret",
        "api_key", "apikey", "private_key", "otp", "pin_code").any { k.contains(it) }
}

/**
 * Which real verification tool answers a promise like «خليني أتأكد» when the
 * model still refuses to call one: the loop executes this itself and returns
 * the result, so a promise always ends in execution, never silence.
 */
fun verificationToolFor(text: String): String {
    val t = text.lowercase()
    return when {
        listOf("github", "غيتهوب", "قيتهوب", "مستودع", "حساب مربوط", "الربط")
            .any { t.contains(it) } -> "github_me"
        listOf("إيميل", "ايميل", "باسورد", "حساب الغراب", "تسجيل دخول", "دخول الموقع")
            .any { t.contains(it) } -> "account_status"
        listOf("vpn", "في بي ان", "ip", "الأي بي", "الاي بي").any { t.contains(it) } -> "vpn_check"
        listOf("tor", "تور").any { t.contains(it) } -> "tor_check"
        listOf("وقت", "ساعة", "تاريخ", "اليوم").any { t.contains(it) } -> "current_time"
        listOf("مجدول", "جدولة", "موعد").any { t.contains(it) } -> "schedule_list"
        listOf("ملفات", "حاسوب", "مساحة", "تخزين").any { t.contains(it) } -> "computer_info"
        else -> "computer_info"
    }
}

/** Workflow steps that change the outside world / run code: one approval. */
fun workflowSensitiveSteps(stepsJson: String): List<String> {
    val sensitive = setOf("submit", "account_create", "site_login", "outreach",
        "download", "run_file", "download_and_run", "tunnel", "web_server", "type_submit")
    val out = mutableListOf<String>()
    try {
        val arr = org.json.JSONArray(stepsJson)
        for (i in 0 until arr.length()) {
            val step = arr.optJSONObject(i) ?: continue
            val action = step.optString("action").lowercase()
            if (action in sensitive) out += "${i + 1}:$action"
            if (action == "type" && step.optBoolean("submit", false)) out += "${i + 1}:type+submit"
        }
    } catch (e: Throwable) { /* malformed JSON is reported by the runner */ }
    return out
}

/** Outreach guard: one real recipient, real message, no bulk/spam shape. */
fun outreachProblem(channel: String, to: String, message: String): String? {
    if (message.isBlank()) return "الرسالة فارغة؛ اكتب نصاً حقيقياً قبل الإرسال."
    if (message.length > 4000) return "الرسالة أطول من 4000 حرف؛ اختصرها."
    val recipients = to.split(',', ';', '\n').map { it.trim() }.filter { it.isNotBlank() }
    return when (channel.lowercase()) {
        "email", "mail" -> when {
            recipients.size != 1 -> "التواصل بالإيميل لمستلم واحد فقط بكل مرة (لا إرسال جماعي/سبام)."
            !Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(recipients[0]) ->
                "عنوان الإيميل غير صالح: ${recipients[0]}"
            else -> null
        }
        "whatsapp" -> if (to.replace(Regex("[^0-9+]"), "").length < 8)
            "رقم واتساب غير مكتمل؛ يحتاج رقماً حقيقياً مع رمز الدولة." else null
        "telegram" -> if (to.isBlank()) "حدّد مستخدم/قناة تيليغرام." else null
        "form", "web_form", "website" ->
            if (!to.startsWith("http")) "تواصل النموذج يحتاج رابط صفحة التواصل الكامل." else null
        else -> "قناة غير معروفة: $channel (email/whatsapp/telegram/form)."
    }
}

data class SmartSchedule(val schedule: CrowSchedule, val repeat: String)

/**
 * Smarter Arabic scheduling on top of parseSchedule: «بعد ٣ أيام»، «باجر الصبح/
 * المسا/الليل»، تاريخ صريح YYYY-MM-DD HH:mm، وتكرار «كل يوم/أسبوعياً/كل ساعة»
 * (التكرار يُكتب داخل نص المهمة حتى يعيد الغراب جدولة نفسه عند التنفيذ).
 */
fun parseSmartSchedule(text: String, now: Long = System.currentTimeMillis()): SmartSchedule? {
    val t = arabicDigits(text)
    val lower = t.lowercase()
    val repeat = when {
        listOf("كل ساعة", "كل ساعه", "hourly").any { lower.contains(it) } -> "كل ساعة"
        listOf("كل يوم", "يومياً", "يوميا", "daily").any { lower.contains(it) } -> "كل يوم"
        listOf("كل أسبوع", "كل اسبوع", "أسبوعياً", "اسبوعيا", "weekly")
            .any { lower.contains(it) } -> "كل أسبوع"
        else -> ""
    }
    var at: Long? = null
    // Explicit date: 2026-12-25 or 2026-12-25 18:30
    Regex("(\\d{4})-(\\d{1,2})-(\\d{1,2})(?:[ T](\\d{1,2}):(\\d{2}))?").find(t)?.let { m ->
        val cal = java.util.Calendar.getInstance().apply {
            timeInMillis = now
            set(java.util.Calendar.YEAR, m.groupValues[1].toInt())
            set(java.util.Calendar.MONTH, m.groupValues[2].toInt() - 1)
            set(java.util.Calendar.DAY_OF_MONTH, m.groupValues[3].toInt())
            set(java.util.Calendar.HOUR_OF_DAY, m.groupValues[4].toIntOrNull() ?: 9)
            set(java.util.Calendar.MINUTE, m.groupValues[5].toIntOrNull() ?: 0)
            set(java.util.Calendar.SECOND, 0)
        }
        if (cal.timeInMillis > now) at = cal.timeInMillis
    }
    // Relative days: بعد 3 أيام / بعد يومين / بعد أسبوع
    if (at == null) {
        Regex("بعد\\s*(\\d+)\\s*(يوم|أيام|ايام)").find(lower)?.let { m ->
            val days = m.groupValues[1].toLongOrNull() ?: 0
            if (days in 1..365) at = now + days * 86_400_000L
        }
        if (at == null && listOf("بعد يومين").any { lower.contains(it) }) at = now + 2 * 86_400_000L
        if (at == null && listOf("بعد أسبوع", "بعد اسبوع").any { lower.contains(it) })
            at = now + 7 * 86_400_000L
        if (at == null) Regex("بعد\\s*(\\d+)\\s*(ساعة|ساعات)").find(lower)?.let { m ->
            val h = m.groupValues[1].toLongOrNull() ?: 0
            if (h in 1..720) at = now + h * 3_600_000L
        }
    }
    // «باجر الصبح/المسا/الليل» and bare repeat anchors fall back to parseSchedule
    // with an explicit hour injected when only a daypart was said.
    if (at == null) {
        val daypartHour = when {
            listOf("الصبح", "صباحاً", "صباحا").any { lower.contains(it) } -> 9
            listOf("الظهر", "ظهراً", "ظهرا").any { lower.contains(it) } -> 13
            listOf("المسا", "المساء", "مساءً", "مساءا").any { lower.contains(it) } -> 19
            listOf("الليل", "ليلاً", "ليلا").any { lower.contains(it) } -> 22
            else -> null
        }
        val base = if (daypartHour != null && !lower.contains("الساعة"))
            parseSchedule("$t الساعة $daypartHour", now)
        else parseSchedule(t, now)
        if (base != null) at = base.atMillis
        if (at == null && repeat.isNotBlank()) {
            // «كل يوم» with no time: first run tomorrow 09:00, then it chains.
            val cal = java.util.Calendar.getInstance().apply {
                timeInMillis = now
                add(java.util.Calendar.DAY_OF_YEAR, 1)
                set(java.util.Calendar.HOUR_OF_DAY, daypartHour ?: 9)
                set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0)
            }
            at = cal.timeInMillis
        }
    }
    val whenMillis = at ?: return null
    var task = t.replace(Regex("(?i)جدول|جدولة|ذكّرني|ذكرني|تذكير"), " ")
        .replace(Regex("\\s+"), " ").trim(' ', ':', '،', '.')
        .ifBlank { t }
    if (repeat.isNotBlank() && !task.contains("أعد جدولة"))
        task += " (تكرار $repeat: بعد التنفيذ أعد جدولة نفس المهمة بنفس التكرار بـsmart_scheduler)"
    return SmartSchedule(CrowSchedule("sched_${now}_${whenMillis}", task.take(500), whenMillis), repeat)
}
