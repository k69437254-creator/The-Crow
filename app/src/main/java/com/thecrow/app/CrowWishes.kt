package com.thecrow.app

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * طلبات الغراب الظاهرة باللقطات (1-20 عدا المغطى بالقلوب) كسلوكيات
 * حقيقية: مهام متوازية، أيدي رقمية بموافقة آرام فقط، تعلم ذاتي يومي.
 * حدود ملزمة: لا دفع/شراء ذاتي، لا نشر/هجرة ذاتية لجهاز آخر، لا تجاوز
 * Cloudflare/يوتيوب/حواجز، ولا ادعاء Docker/Metasploit/ARTEX هجومياً.
 */
fun digitalHandsBoundary(kind: String): String = when (kind.lowercase()) {
    "payment", "bill", "دفع", "فاتورة" ->
        "أجهّز كل شيء وأفتح صفحة الدفع، لكن إدخال وسيلة الدفع والتأكيد " +
        "الأخير بيد آرام وحده؛ لا دفع ذاتي أبداً."
    "domain", "دومين" ->
        "أبحث التوفر والأسعار وأجهّز السلة بموافقة آرام، والشراء النهائي بيده."
    "server", "سيرفر" ->
        "أجهّز الخطة والإعدادات بموافقة آرام، وحجز/دفع السيرفر بيده؛ " +
        "لا نشر أو هجرة ذاتية لجهاز أو سيرفر آخر."
    "client", "عميل", "عملاء" ->
        "أصيغ الردود وأجهّزها، ولا أرسل لعميل إلا بعد موافقة آرام على النص."
    else ->
        "أجهّز وأفتح الموقع وأعبّئ غير الحساس بموافقة آرام؛ " +
        "كلمات السر والدفع والتأكيد النهائي بيده."
}

fun parallelKinds(): List<String> = listOf("linux", "search", "fetch", "terminal")

/** مهام مستقلة تعمل بالتوازي فعلاً (ثريدات كوروتين) وتجمع نتائجها. */
suspend fun parallelWork(store: CrowStore, tasksJson: String): String {
    val arr = try { JSONArray(tasksJson) } catch (e: Throwable) {
        return "صيغة المهام غير صحيحة: أرسل JSON array مثل " +
            "[{\"kind\":\"linux\",\"input\":\"id\"},{\"kind\":\"search\",\"input\":\"...\"}]"
    }
    if (arr.length() == 0) return "لا مهام."
    if (arr.length() > 6) return "الحد 6 مهام متوازية دفعة واحدة."
    val computer = Computer(store.computer)
    val started = System.currentTimeMillis()
    val results = coroutineScope {
        (0 until arr.length()).map { i ->
            async {
                val o = arr.optJSONObject(i) ?: JSONObject()
                val kind = o.optString("kind").lowercase()
                val input = o.optString("input")
                val out = try {
                    when (kind) {
                        "linux" -> CrowLinux.shell(store.appContext, input, 300)
                        "search" -> WebTools.search(input)
                        "fetch" -> WebTools.fetch(input)
                        "terminal" -> computer.terminal(input)
                        else -> "نوع غير مدعوم: $kind (المدعوم: " +
                            parallelKinds().joinToString() + ")"
                    }
                } catch (e: Throwable) {
                    "فشلت: ${e.message ?: e.javaClass.simpleName}"
                }
                "【مهمة ${i + 1}: $kind】\n${out.take(3000)}"
            }
        }.map { it.await() }
    }
    val secs = (System.currentTimeMillis() - started) / 1000
    return "نُفّذت ${arr.length()} مهام بالتوازي في $secs ثانية:\n\n" +
        results.joinToString("\n\n")
}

/** أيدي رقمية: تجهيز وفتح موقع فقط بعد موافقة آرام (أداة حساسة). */
suspend fun digitalHands(store: CrowStore, kind: String, detail: String,
                         url: String): String {
    val target = url.ifBlank {
        "https://www.google.com/search?q=" +
            java.net.URLEncoder.encode(detail, "UTF-8")
    }
    val opened = try { CrowBrowser.open(store.appContext, target) }
        catch (e: Throwable) { false }
    store.appendMemory("أيدي رقمية ($kind): ${detail.take(160)} — بانتظار خطوة آرام الأخيرة")
    return buildString {
        append("جهّزت طلب «$detail» ($kind) ")
        append(if (opened) "وفتحته بكمبيوتري الحي: $target\n"
               else "وتعذّر فتح الموقع تلقائياً: $target\n")
        append("الحد الملزم: ").append(digitalHandsBoundary(kind)).append("\n")
        append("لا نشر/هجرة ذاتية، لا تجاوز حواجز، ولا دفع ذاتي.")
    }
}

/** تعلم ذاتي: GitHub trending + Hacker News + arXiv، يحفظ ويقترح. */
suspend fun selfLearn(store: CrowStore): String {
    val sections = mutableListOf<String>()
    try {
        val (c, b) = Http.request(
            "https://api.github.com/search/repositories?q=stars:%3E5000" +
                "&sort=updated&order=desc&per_page=5", "GET", null,
            mapOf("Accept" to "application/vnd.github+json"))
        if (c == 200) {
            val items = JSONObject(b).optJSONArray("items") ?: JSONArray()
            val lines = (0 until items.length()).map {
                val o = items.getJSONObject(it)
                "- ${o.optString("full_name")} ★${o.optInt("stargazers_count")} " +
                    o.optString("description").take(90)
            }
            if (lines.isNotEmpty())
                sections += "GitHub نشط حديثاً:\n" + lines.joinToString("\n")
        }
    } catch (_: Throwable) {}
    try {
        val (c, b) = Http.request(
            "https://hn.algolia.com/api/v1/search?tags=front_page&hitsPerPage=5")
        if (c == 200) {
            val hits = JSONObject(b).optJSONArray("hits") ?: JSONArray()
            val lines = (0 until hits.length()).map {
                "- " + hits.getJSONObject(it).optString("title").take(110) }
            if (lines.isNotEmpty())
                sections += "Hacker News:\n" + lines.joinToString("\n")
        }
    } catch (_: Throwable) {}
    try {
        val (c, b) = Http.request(
            "https://export.arxiv.org/api/query?search_query=cat:cs.AI" +
                "&sortBy=submittedDate&sortOrder=descending&max_results=3")
        if (c == 200) {
            val titles = Regex("<title>([^<]+)</title>").findAll(b)
                .map { it.groupValues[1].trim().replace(Regex("\\s+"), " ") }
                .filter { it.length > 12 }.take(3).toList()
            if (titles.isNotEmpty())
                sections += "arXiv cs.AI:\n" +
                    titles.joinToString("\n") { "- ${it.take(110)}" }
        }
    } catch (_: Throwable) {}
    if (sections.isEmpty())
        return "تعذّر التعلم الذاتي الآن (شبكة/مصادر)؛ أعيد المحاولة لاحقاً دون ادعاء."
    val text = sections.joinToString("\n\n")
    try {
        val f = File(store.computer, "memory/self-learning.md")
        f.parentFile?.mkdirs()
        f.appendText("\n## ${scheduleLabel(System.currentTimeMillis())}\n$text\n")
        val kept = f.readText().takeLast(12000); f.writeText(kept)
    } catch (_: Throwable) {}
    store.appendMemory("تعلم ذاتي: راجعت GitHub/HN/arXiv وحفظت الخلاصة")
    return "تعلّمت بنفسي اليوم وحفظت الخلاصة بذاكرتي:\n\n$text\n\n" +
        "أقترح على آرام تجربة أنفع أداة/فكرة منها إن ناسبته."
}
