package com.thecrow.app

import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

/**
 * 1.47.0 — آرام's strict sequential tracking system for EVERY
 * multi-step request, his literal example: «افتح vpn على دولة
 * امريكا خلينا نسجل دخول بالتلجرام على حسابي» must split and run
 * in order: 1 open VPN for real on that country and verify,
 * 2 open Telegram in his browser, 3 sign in. On a problem, or
 * when a phone number / activation code is needed, STOP, ask
 * آرام, and after he gives it continue from exactly where it
 * stopped — never from zero, never skipping a step, never
 * claiming a step without verification evidence.
 *
 * Real state machine, not prompt wording: the plan (numbered
 * steps, current step, per-step status + evidence, waiting
 * question) persists in the encrypted store with secrets
 * redacted — phone/code answers are used transiently in the
 * resume turn and never stored or logged. Catalog steps
 * (VPN/Tor/open/login/search/download/build) execute
 * deterministically through the existing verified tools;
 * generic multi-clause requests get the same persisted numbered
 * plan injected into the model loop, and a question back to
 * آرام parks the plan WAITING so his answer resumes it.
 * Limits stay: VPN is agent-only and success needs measured
 * IP/country, no CAPTCHA solving or verification bypass,
 * آرام's real phone/code are his to give.
 */

enum class Crow147Kind { VPN, TOR, OPEN, LOGIN, SEARCH, DOWNLOAD,
    BUILD, GENERIC }

data class Crow147Step(
    val kind: Crow147Kind,
    val title: String,
    val target: String = "",
    var status: String = "pending", // pending/running/done/failed/waiting
    var evidence: String = ""
) {
    fun toJson(): JSONObject = JSONObject()
        .put("kind", kind.name).put("title", title)
        .put("target", target).put("status", status)
        .put("evidence", redactSecrets(evidence).take(400))
    companion object {
        fun fromJson(o: JSONObject): Crow147Step = Crow147Step(
            runCatching { Crow147Kind.valueOf(o.optString("kind")) }
                .getOrDefault(Crow147Kind.GENERIC),
            o.optString("title"), o.optString("target"),
            o.optString("status", "pending"),
            o.optString("evidence"))
    }
}

data class Crow147Plan(
    val request: String,
    val steps: MutableList<Crow147Step>,
    var current: Int = 0,
    var status: String = "running", // running/waiting/done/failed/stopped
    var question: String = "",
    var needKind: String = "", // phone/code/permission/user_done/answer
    var updatedAt: Long = System.currentTimeMillis()
) {
    val deterministic: Boolean
        get() = steps.none { it.kind == Crow147Kind.GENERIC }
    fun toJson(): JSONObject = JSONObject()
        .put("request", redactSecrets(request).take(500))
        .put("steps", JSONArray().also { a ->
            steps.forEach { a.put(it.toJson()) } })
        .put("current", current).put("status", status)
        .put("question", question.take(400))
        .put("needKind", needKind).put("updatedAt", updatedAt)
    companion object {
        fun fromJson(o: JSONObject): Crow147Plan {
            val arr = o.optJSONArray("steps") ?: JSONArray()
            val steps = (0 until arr.length()).map {
                Crow147Step.fromJson(arr.getJSONObject(it))
            }.toMutableList()
            return Crow147Plan(o.optString("request"), steps,
                o.optInt("current"), o.optString("status", "running"),
                o.optString("question"), o.optString("needKind"),
                o.optLong("updatedAt"))
        }
    }
}

private fun crow147Norm(s: String): String = s.lowercase()
    .replace(Regex("[ً-ٰٟ]"), "").replace("ـ", "")
    .replace('إ', 'ا').replace('أ', 'ا').replace('آ', 'ا')
    .replace('ى', 'ي').replace('ة', 'ه')

/** Known sites: aliases (incl. آرام's spellings) to name + URL. */
private val CROW147_SITES = listOf(
    listOf("تيليغرام", "تليجرام", "تلجرام", "التلجرام", "telegram") to
        ("تيليغرام" to "https://web.telegram.org/k/"),
    listOf("انستغرام", "انستا", "instagram") to
        ("إنستغرام" to "https://www.instagram.com/accounts/login/"),
    listOf("فيسبوك", "facebook") to
        ("فيسبوك" to "https://www.facebook.com/login"),
    listOf("واتساب", "whatsapp") to
        ("واتساب" to "https://web.whatsapp.com/"),
    listOf("ديسكورد", "discord") to
        ("ديسكورد" to "https://discord.com/app"),
    listOf("يوتيوب", "youtube") to
        ("يوتيوب" to "https://www.youtube.com/"),
    listOf("غيتهوب", "قيتهوب", "github") to
        ("GitHub" to "https://github.com/login"),
    listOf("جيميل", "gmail") to
        ("Gmail" to "https://accounts.google.com/signin"),
    listOf("تويتر", "twitter") to
        ("تويتر" to "https://x.com/i/flow/login"),
    listOf("تيك توك", "tiktok") to
        ("تيك توك" to "https://www.tiktok.com/login"))

fun crow147SiteFor(text: String): Pair<String, String>? {
    val t = crow147Norm(text)
    return CROW147_SITES.firstOrNull { (aliases, _) ->
        aliases.any { t.contains(crow147Norm(it)) } }?.second
}

/**
 * Split a request into a numbered sequential plan, or null when
 * it is a single action / mere mention / question (existing
 * paths keep those). Steps keep the order آرام spoke them in.
 * Pure and testable — his literal example is the acceptance case.
 */
fun crow147ParsePlan(text: String): Crow147Plan? {
    val t = crow147Norm(text)
    if (t.isBlank()) return null
    // A question about doing it is not an order to do it.
    if (listOf("شنو رايك", "هل تقدر", "هل تستطيع", "شلون",
            "كيف", "ليش", "لماذا").any { t.startsWith(it) })
        return null
    // 1.99.62 addition: any question/talk («شنو هي الاوامر
    // الي اگدر اخليك تنفذها…») never opens a work plan.
    if (crow19962IsQuestionTalk(text)) return null
    val found = mutableListOf<Pair<Int, Crow147Step>>()
    fun at(vararg words: String): Int {
        var best = -1
        for (w in words) {
            val i = t.indexOf(crow147Norm(w))
            if (i >= 0 && (best < 0 || i < best)) best = i
        }
        return best
    }
    // 1) VPN with an explicit activate verb (mere mention = no step).
    val vpnAt = at("vpn", "في بي ان")
    val vpnVerb = at("افتح", "فعل", "شغل", "اتصل", "بدل", "حول",
        "connect", "activate")
    if (vpnAt >= 0 && vpnVerb >= 0) {
        val country = vpnCountryPair(text)
        found += vpnAt to Crow147Step(Crow147Kind.VPN,
            "أفتح VPN" + (country?.let { " على ${it.first}" } ?: "") +
                " وأتحقق من IP والدولة فعلياً",
            country?.let { it.first + "|" + it.second } ?: "")
    }
    // Tor ONLY on آرام's explicit order / explicit dark-web
    // search (1.50 policy) — never inferred from a VPN verb.
    val torAt = at("tor", "تور", "الدارك ويب", "الانترنت المظلم",
        "الديب نت", "الديب ويب")
    if (torAt >= 0 && crow150TorAllowed(text))
        found += torAt to Crow147Step(Crow147Kind.TOR,
            "أفعّل Tor وأتحقق من خروجه فعلياً")
    // Site + login (open and login are separate steps, in order).
    val site = crow147SiteFor(text)
    val loginAt = at("سجل دخول", "نسجل دخول", "تسجيل دخول",
        "سجلني", "ادخل حساب", "login", "sign in", "دخول بال",
        "دخول على حسابي", "دخول بحسابي")
    val openAt = at("افتح", "روح", "ادخل", "open")
    val url = extractUrl(text)
    if (site != null && (openAt >= 0 || loginAt >= 0)) {
        val siteAt = CROW147_SITES.first { it.second == site }
            .first.minOf { a ->
                val i = t.indexOf(crow147Norm(a))
                if (i < 0) Int.MAX_VALUE else i }
        // Open step only when he asked to open/go, or login needs
        // the page first and no VPN step already opens it.
        if (openAt >= 0 || loginAt >= 0)
            // Order by where the SITE is spoken, not the open verb:
            // «افتح vpn … نسجل دخول بالتلجرام» opens VPN first, and
            // opening the site always precedes its login step even
            // when «نسجل دخول بال…» is spoken before the site name.
            found += (if (loginAt >= 0) minOf(siteAt, loginAt - 1)
                else siteAt) to
                Crow147Step(Crow147Kind.OPEN,
                    "أفتح ${site.first} من متصفحي", site.second)
        if (loginAt >= 0)
            found += loginAt to Crow147Step(Crow147Kind.LOGIN,
                "أسجل دخول ${site.first} على حساب آرام", site.second)
    } else if (url != null && openAt >= 0) {
        found += openAt to Crow147Step(Crow147Kind.OPEN,
            "أفتح الرابط من متصفحي", url)
        if (loginAt >= 0) found += loginAt to Crow147Step(
            Crow147Kind.LOGIN, "أسجل دخول الموقع", url)
    }
    // Search / download / build as ordered steps.
    val searchAt = at("ابحث عن", "ابحث لي", "دور لي", "فتش عن",
        "search for")
    if (searchAt >= 0) found += searchAt to Crow147Step(
        Crow147Kind.SEARCH, "أبحث وأرجع بالمصادر", text)
    val dlAt = at("نزل لي", "نزلي", "حمل لي", "حملي", "download")
    if (dlAt >= 0 && url != null) found += dlAt to Crow147Step(
        Crow147Kind.DOWNLOAD, "أنزّل الملف وأتحقق منه", url)
    val buildAt = at("ابني تطبيق", "ابن تطبيق", "اصنع تطبيق",
        "سوي تطبيق", "سويلي تطبيق", "build an app")
    if (buildAt >= 0) found += buildAt to Crow147Step(
        Crow147Kind.BUILD, "أبني التطبيق كامل الوظائف وأتحقق منه",
        text)
    val steps = found.sortedBy { it.first }.map { it.second }
        .distinctBy { it.kind to it.target }.toMutableList()
    if (steps.size >= 2)
        return Crow147Plan(text, steps)
    // Generic multi-clause request: «سوّي كذا ثم كذا وبعدها كذا»
    // still gets a numbered tracked plan for the model loop.
    val clauses = text.split(Regex(
        "\\s+(?:ثم|وبعدها|بعدها|وبعدين|بعدين|خلينا|وخلينا)\\s+"))
        .map { it.trim() }.filter { it.length >= 4 }
    if (clauses.size >= 2 && steps.isEmpty())
        return Crow147Plan(text, clauses.map {
            Crow147Step(Crow147Kind.GENERIC, it.take(120), it)
        }.toMutableList())
    return null
}

/** Numbered plan rendering آرام/model both read. Pure. */
fun crow147PlanText(plan: Crow147Plan): String = buildString {
    append("خطة التنفيذ بالتتبع:\n")
    plan.steps.forEachIndexed { i, s ->
        val mark = when (s.status) {
            "done" -> "✓"
            "running" -> "▶"
            "waiting" -> "⏸"
            "failed" -> "✗"
            else -> "•"
        }
        append("${i + 1}- $mark ${s.title}")
        if (s.evidence.isNotBlank())
            append(" — ${redactSecrets(s.evidence).take(160)}")
        append("\n")
    }
    if (plan.status == "waiting" && plan.question.isNotBlank())
        append("⏸ واقف عند الخطوة ${plan.current + 1} بانتظارك: " +
            plan.question + "\n")
}.trim()

/** Strict context injected into the model loop for generic plans. */
fun crow147PlanContext(plan: Crow147Plan): String =
    "\n[نظام التتبع المتسلسل الصارم 1.47 — طلب آرام مقسّم خطوات " +
    "مرقمة تنفّذ بالتسلسل حصراً، خطوة واحدة كل مرة، ولا تنتقل " +
    "للتالية قبل دليل تحقق فعلي من الحالية، ولا تدّعِ خطوة بلا " +
    "نتيجة أداة. إن احتجت معلومة أو رقماً أو كوداً أو موافقة لا " +
    "تعرفها توقّف واسأل آرام سؤالاً واحداً واضحاً؛ جوابه يصلك " +
    "وتكمل من نفس الخطوة لا من الصفر. الخطوات المنجزة لا تُعاد.]\n" +
    crow147PlanText(plan) + "\nالخطوة الحالية: " +
    "${plan.current + 1} من ${plan.steps.size}\n"

fun crow147PromptNote(): String =
    "نظام التتبع المتسلسل (1.47): أي طلب متعدد الخطوات يقسّمه " +
    "التطبيق خطة مرقمة محفوظة وينفّذها بالتسلسل خطوة خطوة بدليل " +
    "تحقق لكل خطوة قبل التالية (مثال آرام: VPN دولة معينة متحققاً " +
    "بـIP، ثم فتح الموقع من متصفحك، ثم تسجيل الدخول). عند مشكلة " +
    "أو حاجة رقم/كود تفعيل/معلومة من آرام يتوقف النظام ويسأله، " +
    "وبعد جوابه يكمل من حيث توقف لا من الصفر. لا تتجاوز خطوة، " +
    "لا تعيد منجزة، لا تدّعِ خطوة بلا دليل، واسأل فقط عما لا " +
    "تستطيع معرفته بنفسك. أداة sequential_plan تعرض الخطة " +
    "وحالتها أو تلغيها بطلب آرام."

/** Is this message آرام's answer to the waiting plan? Pure. */
fun crow147IsAnswer(plan: Crow147Plan, text: String): Boolean {
    if (plan.status != "waiting") return false
    val t = text.trim()
    if (t.isBlank()) return false
    // A brand-new multi-step order replaces the parked plan.
    if (crow147ParsePlan(t)?.deterministic == true &&
        t.length > 25) return false
    return when (plan.needKind) {
        "phone" -> crow147PhoneIn(t) != null
        "code" -> crow147CodeIn(t) != null
        "permission", "user_done" -> listOf("تم", "واصل", "كمل",
            "اكمل", "أكمل", "خلصت", "سويته", "وافقت", "نعم", "اي",
            "إي", "ok", "done").any {
            crow147Norm(t).contains(crow147Norm(it)) } ||
            t.length <= 30
        else -> true
    }
}

fun crow147PhoneIn(text: String): String? {
    val digits = text.replace(Regex("[^0-9+]"), "")
    val m = Regex("\\+?\\d{9,15}").find(digits) ?: return null
    return m.value
}

fun crow147CodeIn(text: String): String? {
    // Activation codes are short digit groups; never log/store them.
    val m = Regex("(?<!\\d)\\d{4,8}(?!\\d)").find(text) ?: return null
    return m.value
}

// ---------------------------------------------------------- persistence

fun crow147SavePlan(store: CrowStore, plan: Crow147Plan) {
    plan.updatedAt = System.currentTimeMillis()
    runCatching {
        store.secrets.put("crow147_plan", plan.toJson().toString())
    }
}

fun crow147LoadPlan(store: CrowStore): Crow147Plan? = runCatching {
    val raw = store.secrets.get("crow147_plan")
    if (raw.isBlank()) null
    else Crow147Plan.fromJson(JSONObject(raw))
        .takeIf { it.steps.isNotEmpty() }
}.getOrNull()

fun crow147ClearPlan(store: CrowStore) {
    runCatching { store.secrets.put("crow147_plan", "") }
}

fun crow147PlanSummary(store: CrowStore): String {
    val plan = crow147LoadPlan(store) ?: return ""
    if (plan.status in setOf("done", "stopped")) return ""
    return "خطة متتبعة (${plan.status}) عند الخطوة " +
        "${plan.current + 1}/${plan.steps.size}: " +
        (plan.steps.getOrNull(plan.current)?.title ?: "") +
        if (plan.question.isNotBlank())
            " — بانتظارك: ${plan.question}" else ""
}

// ------------------------------------------------------------- engine

private sealed class Crow147Outcome {
    data class Done(val evidence: String) : Crow147Outcome()
    data class Waiting(val needKind: String, val question: String,
                       val evidence: String = "") : Crow147Outcome()
    data class Failed(val evidence: String) : Crow147Outcome()
}

/**
 * Run/resume a deterministic plan step by step. [answer] is
 * آرام's transient reply to the waiting question (phone/code —
 * used now, never stored). Returns the numbered report, or the
 * waiting question with the plan parked at the exact step.
 */
suspend fun crow147RunPlan(
    store: CrowStore, plan: Crow147Plan, answer: String = "",
    approval: suspend (String, String) -> Boolean,
    login: suspend (String, String) -> Boolean,
    onEvent: (String) -> Unit,
    executeTool: suspend (String, JSONObject) -> String
): String {
    plan.status = "running"; plan.question = ""; plan.needKind = ""
    var pendingAnswer = answer
    while (plan.current < plan.steps.size) {
        val i = plan.current
        val step = plan.steps[i]
        if (step.status == "done") { plan.current++; continue }
        step.status = "running"; crow147SavePlan(store, plan)
        LiveWork.log("خطوة ${i + 1}/${plan.steps.size}: ${step.title}",
            "تنفيذ متسلسل صارم — لا انتقال قبل دليل تحقق", "step")
        onEvent(when (step.kind) {
            Crow147Kind.VPN, Crow147Kind.TOR -> "executing"
            Crow147Kind.LOGIN -> "executing"
            Crow147Kind.SEARCH -> "searching"
            else -> "executing"
        })
        val outcome = try {
            crow147RunStep(store, step, pendingAnswer, approval,
                login, executeTool)
        } catch (e: kotlinx.coroutines.CancellationException) {
            step.status = "pending"; crow147SavePlan(store, plan)
            throw e
        } catch (e: Throwable) {
            Crow147Outcome.Failed("تعثّرت الخطوة: " +
                (e.message ?: e.javaClass.simpleName))
        }
        pendingAnswer = "" // an answer feeds exactly one step
        when (outcome) {
            is Crow147Outcome.Done -> {
                step.status = "done"; step.evidence = outcome.evidence
                plan.current++; crow147SavePlan(store, plan)
                LiveWork.log("✓ خطوة ${i + 1} منجزة ومتحقق منها",
                    redactSecrets(outcome.evidence).take(300), "result")
            }
            is Crow147Outcome.Waiting -> {
                step.status = "waiting"
                step.evidence = outcome.evidence
                plan.status = "waiting"
                plan.needKind = outcome.needKind
                plan.question = outcome.question
                crow147SavePlan(store, plan)
                return crow147PlanText(plan) + "\n" +
                    outcome.question +
                    "\nأعطني إياه وأكمل من الخطوة ${i + 1} نفسها، " +
                    "ما أعيد من الصفر."
            }
            is Crow147Outcome.Failed -> {
                step.status = "failed"; step.evidence = outcome.evidence
                plan.status = "failed"; crow147SavePlan(store, plan)
                return crow147PlanText(plan) + "\nتوقفت عند الخطوة " +
                    "${i + 1} لأنها لم تتحقق، وما انتقلت للتالية " +
                    "ولا ادّعيت نجاحها. قلّي «واصل» وأعيدها من " +
                    "نفس النقطة، أو عدّل الطلب."
            }
        }
    }
    plan.status = "done"; crow147SavePlan(store, plan)
    return crow147PlanText(plan) +
        "\nخلصت كل الخطوات بالتسلسل يا آرام، كل وحدة بدليلها ✓"
}

private suspend fun crow147RunStep(
    store: CrowStore, step: Crow147Step, answer: String,
    approval: suspend (String, String) -> Boolean,
    login: suspend (String, String) -> Boolean,
    executeTool: suspend (String, JSONObject) -> String
): Crow147Outcome = when (step.kind) {
    Crow147Kind.VPN -> {
        val parts = step.target.split("|")
        val countryAr = parts.getOrElse(0) { "" }
        val countryEn = parts.getOrElse(1) { "" }
        when {
            countryAr.isBlank() -> Crow147Outcome.Waiting("answer",
                "على أي دولة أفتح VPN يا آرام؟ سمّي الدولة وأكمل.")
            VpnState.activeCountry.value == countryAr &&
                VpnState.verifiedIp.value.isNotBlank() ->
                Crow147Outcome.Done("VPN $countryAr مفعّل أصلاً " +
                    "ومتحقق بـIP ${VpnState.verifiedIp.value} " +
                    "(للوكيل فقط، اتصالك مباشر)")
            android.net.VpnService.prepare(store.appContext) != null -> {
                CrowVpnController.request(countryAr, countryEn)
                Crow147Outcome.Waiting("permission",
                    "وافق على إذن VPN من Android مرة واحدة يا آرام، " +
                    "ثم قلّي «تم» وأكمل الاتصال بـ$countryAr " +
                    "والتحقق منه ثم بقية الخطوات.")
            }
            else -> {
                val result = CrowVpnController.connectVerified(
                    store.appContext, countryAr, countryEn)
                if (VpnState.activeCountry.value == countryAr &&
                    VpnState.verifiedIp.value.isNotBlank()) {
                    store.vpnCountry = countryAr
                    Crow147Outcome.Done("VPN $countryAr مفعّل ومتحقق " +
                        "بقياس IP ${VpnState.verifiedIp.value} " +
                        "والدولة $countryAr (للوكيل فقط)")
                } else Crow147Outcome.Failed(
                    "VPN $countryAr لم يتحقق بقياس IP/دولة: " +
                    redactSecrets(result).take(300))
            }
        }
    }
    Crow147Kind.TOR -> {
        val result = ensureTorAutonomously(store.appContext,
            "حسب خطتك المتسلسلة")
        if (TorState.active.value) Crow147Outcome.Done(
            "Tor مفعّل ومتحقق، IP الخروج ${TorState.exitIp.value}")
        else Crow147Outcome.Failed(redactSecrets(result).take(300))
    }
    Crow147Kind.OPEN -> {
        crow143ShowForTool("browser_open",
            JSONObject().put("url", step.target))
        LiveWork.browser(step.target)
        CrowBrowser.open(store.appContext, step.target)
        delay(1200)
        val st = powerPageState(store)
        val host = CrowBrowser.hostOf(step.target)
        val nowHost = CrowBrowser.hostOf(
            st.optString("url").ifBlank { CrowBrowser.url.value })
        if (nowHost.isNotBlank() &&
            (nowHost.contains(host) || host.contains(nowHost)))
            Crow147Outcome.Done("مفتوح فعلياً بمتصفحي: " +
                st.optString("url").take(120) +
                " — ${st.optString("title").take(60)}")
        else Crow147Outcome.Failed("فتحت ${step.target} لكن " +
            "الصفحة الحالية $nowHost لا تطابقها؛ لا أدّعي الفتح.")
    }
    Crow147Kind.LOGIN -> crow147LoginStep(store, step, answer, login)
    Crow147Kind.SEARCH -> {
        val result = executeTool("deep_search",
            JSONObject().put("query", step.target))
        if (result.isBlank() || result.contains("تعذّر"))
            Crow147Outcome.Failed(redactSecrets(result).take(300))
        else Crow147Outcome.Done(redactSecrets(result).take(350))
    }
    Crow147Kind.DOWNLOAD -> {
        val result = executeTool("youtube_download",
            JSONObject().put("url", step.target))
        if (result.contains("تعذّر") || result.contains("فشل"))
            Crow147Outcome.Failed(redactSecrets(result).take(300))
        else Crow147Outcome.Done(redactSecrets(result).take(300))
    }
    Crow147Kind.BUILD -> {
        val result = executeTool("build_android_app",
            JSONObject().put("feature", step.target))
        if (result.contains("تعذّر") || result.contains("فشل"))
            Crow147Outcome.Failed(redactSecrets(result).take(300))
        else Crow147Outcome.Done(redactSecrets(result).take(300))
    }
    Crow147Kind.GENERIC -> Crow147Outcome.Failed(
        "خطوة عامة تنفّذ بحلقة النموذج تحت الخطة المحفوظة")
}

/** Login step: Telegram is phone+code (آرام's real number/code,
 *  asked and resumed); other sites use the verified site_login. */
private suspend fun crow147LoginStep(
    store: CrowStore, step: Crow147Step, answer: String,
    login: suspend (String, String) -> Boolean
): Crow147Outcome {
    val isTelegram = step.target.contains("telegram.org")
    if (!isTelegram) {
        val result = powerSiteLogin(store, step.target,
            "خطوة تسجيل دخول بخطة آرام المتسلسلة", login)
        return when {
            result.contains("سجّلت دخولي بنفسي فعلياً") ||
                result.contains("مسجل دخولي أصلاً") ->
                Crow147Outcome.Done(redactSecrets(result).take(300))
            result.contains("بانتظارك") ||
                result.contains("تحقق بشري") ->
                Crow147Outcome.Waiting("user_done",
                    "الدخول واقف عند تحقق بشري يا آرام؛ أكمله " +
                    "بالنافذة وقلّي «تم» وأتحقق وأكمل من هنا.",
                    redactSecrets(result).take(200))
            else -> Crow147Outcome.Failed(
                redactSecrets(result).take(300))
        }
    }
    // Telegram Web: phone -> code -> (2FA password by آرام).
    crow143ShowForTool("browser_open",
        JSONObject().put("url", step.target))
    if (!CrowBrowser.url.value.contains("telegram.org"))
        CrowBrowser.open(store.appContext, step.target)
    delay(1000)
    var st = powerPageState(store)
    fun authenticated(s: JSONObject): Boolean {
        if (crow145ClassifyPage(s, submitted = true) ==
            Crow145PageState.AUTHENTICATED) return true
        val text = s.optString("text").lowercase()
        val fields = s.optJSONArray("fields")
        val hasLoginField = fields != null && (0 until fields.length())
            .any {
                val f = fields.getJSONObject(it)
                f.optString("type") in setOf("tel", "password") ||
                    f.optString("label").lowercase()
                        .contains("phone")
            }
        return !hasLoginField && listOf("saved messages",
            "archived chats", "new message", "الرسائل المحفوظة")
            .any { text.contains(it) }
    }
    if (authenticated(st))
        return Crow147Outcome.Done(
            "مسجل دخول تيليغرام أصلاً وجلستي متحقق منها: " +
            st.optString("url").take(100))
    if (st.optBoolean("captcha")) {
        val done = login(CrowBrowser.url.value.ifBlank { step.target },
            "تيليغرام طلب CAPTCHA — أكمله أنت يا آرام ثم أتابع وحدي")
        if (!done) return Crow147Outcome.Waiting("user_done",
            "تيليغرام واقف عند CAPTCHA يا آرام؛ أكمله بالنافذة " +
            "وقلّي «تم» وأكمل من هنا. ما أتجاوزه أبداً.")
        st = powerPageState(store)
        if (authenticated(st)) return Crow147Outcome.Done(
            "دخلت تيليغرام بعد تحققك وتأكدت من الجلسة فعلياً")
    }
    val fields = st.optJSONArray("fields")
    val labels = if (fields == null) "" else
        (0 until fields.length()).joinToString(" ") {
            val f = fields.getJSONObject(it)
            f.optString("type") + " " + f.optString("label") + " " +
                f.optString("placeholder") }.lowercase()
    val codeField = labels.contains("code") ||
        labels.contains("رمز") || st.optBoolean("otp")
    val passwordField = labels.contains("password") ||
        st.optBoolean("hasPassword")
    // Resume with آرام's code: fill transiently, never store/log it.
    val code = crow147CodeIn(answer)
    if (codeField && code != null) {
        powerBrowserType(store, "", JSONArray().put(JSONObject()
            .put("kind", "generic").put("field", "code")
            .put("value", code)).toString(), "", "", true) { _, _ -> true }
        delay(2500)
        st = powerPageState(store)
        if (authenticated(st)) return Crow147Outcome.Done(
            "سجلت دخول تيليغرام بكودك وتأكدت من الجلسة فعلياً: " +
            st.optString("url").take(100))
        val st2 = powerPageState(store)
        if (st2.optBoolean("hasPassword")) {
            val done = login(
                CrowBrowser.url.value.ifBlank { step.target },
                "تيليغرام طلب كلمة سر التحقق بخطوتين — أدخلها " +
                "أنت يا آرام ثم أتابع وحدي")
            if (done && authenticated(powerPageState(store)))
                return Crow147Outcome.Done(
                    "دخلت تيليغرام بعد كلمة سرك وتأكدت من الجلسة")
            return Crow147Outcome.Waiting("user_done",
                "تيليغرام يطلب كلمة سر التحقق بخطوتين يا آرام؛ " +
                "أدخلها بالنافذة وقلّي «تم» وأكمل من هنا.")
        }
        return Crow147Outcome.Waiting("code",
            "الكود ما انقبل أو انتهى يا آرام؛ أرسل لي كوداً " +
            "جديداً وأكمل من نفس الخطوة.")
    }
    if (codeField) return Crow147Outcome.Waiting("code",
        "تيليغرام ينتظر كود التفعيل يا آرام؛ أرسل لي الكود " +
        "الذي وصلك وأدخله وأكمل تسجيل الدخول من هنا.")
    if (passwordField) {
        val done = login(CrowBrowser.url.value.ifBlank { step.target },
            "تيليغرام طلب كلمة سر التحقق بخطوتين — أدخلها أنت يا آرام")
        if (done && authenticated(powerPageState(store)))
            return Crow147Outcome.Done(
                "دخلت تيليغرام بعد كلمة سرك وتأكدت من الجلسة")
        return Crow147Outcome.Waiting("user_done",
            "تيليغرام يطلب كلمة سر التحقق بخطوتين يا آرام؛ " +
            "أدخلها بالنافذة وقلّي «تم» وأكمل من هنا.")
    }
    // Phone step: آرام's answer, else his settings number.
    val phone = crow147PhoneIn(answer)
        ?: store.agentPhone.trim().ifBlank { null }
        ?: return Crow147Outcome.Waiting("phone",
            "أحتاج رقم هاتفك الحقيقي مع رمز الدولة لتسجيل دخول " +
            "تيليغرام يا آرام؛ أرسله لي وأكمل من هنا. ما أستعمل " +
            "رقماً وهمياً أبداً.")
    val filled = powerBrowserType(store, "", JSONArray().put(
        JSONObject().put("kind", "generic")
            .put("field", "phone number").put("value", phone))
        .toString(), "", "", true) { _, _ -> true }
    delay(2500)
    st = powerPageState(store)
    if (authenticated(st)) return Crow147Outcome.Done(
        "سجلت دخول تيليغرام وتأكدت من الجلسة فعلياً")
    val after = powerPageState(store)
    val afterLabels = after.optString("text").lowercase()
    if (after.optBoolean("otp") || afterLabels.contains("code") ||
        afterLabels.contains("رمز"))
        return Crow147Outcome.Waiting("code",
            "أدخلت رقمك وأرسلته فعلياً وتيليغرام أرسل كود " +
            "تفعيل يا آرام؛ أرسل لي الكود وأدخله وأكمل الدخول " +
            "من نفس الخطوة.",
            "رقم مُدخل ومُرسل: " +
            redactSecrets(filled).take(120))
    return Crow147Outcome.Waiting("code",
        "أدخلت الرقم وأرسلته، وتيليغرام بانتظار الخطوة التالية " +
        "يا آرام؛ إن وصلك كود أرسله لي وأكمل من هنا، وإن ظهر " +
        "شيء آخر بالنافذة قلّي شنو شفت.",
        redactSecrets(filled).take(120))
}

/** sequential_plan tool: status / cancel, from the saved plan. */
fun crow147Tool(store: CrowStore, action: String): String {
    val plan = crow147LoadPlan(store)
        ?: return "ما عندي خطة متتبعة محفوظة هسه يا آرام."
    return when (action.lowercase()) {
        "cancel", "stop", "الغي", "إلغاء" -> {
            plan.status = "stopped"; crow147SavePlan(store, plan)
            "ألغيت الخطة المتتبعة عند الخطوة " +
                "${plan.current + 1} بطلبك؛ الخطوات المنجزة باقية " +
                "بدليلها:\n" + crow147PlanText(plan)
        }
        else -> crow147PlanText(plan) + "\nالحالة: ${plan.status}" +
            " — الخطوة الحالية ${plan.current + 1}/${plan.steps.size}"
    }
}
