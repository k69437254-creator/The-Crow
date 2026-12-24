package com.thecrow.app

/**
 * 1.63 — agreed batch:
 *  A) Deepen (not duplicate) the 1.42/1.52 core: lessons ranked for
 *     THIS task before it starts, a pre-delivery quality gate that
 *     combines reviewer + evidence + budget + addressing, and golden
 *     scenarios from آرام's real complaints. Contract, independent
 *     reviewer, structured results, budgets, idempotency, resume,
 *     invention guard, proactive initiative and «غلط» learning already
 *     exist and are reused as-is.
 *  B) Call every person by their own name: asked on first open, saved,
 *     editable in Settings; «آرام أويال» stays the developer only.
 *  C) Know what is in pictures: structured vision prompt (people
 *     left-to-right, candidate names + confidence, kits/logos,
 *     possible compositing), then automatic source-verification
 *     search before answering, honesty under doubt. No face
 *     templates, no identifying private people — public figures and
 *     general things only. There is no free keyless pixel reverse-
 *     image API, so verification is description/OCR/candidate based
 *     and is labelled as such, never faked as pixel matching.
 */

// ---------- B) user's own name ----------

/** Clean a typed name: one line, no punctuation spam, bounded. */
fun crow163CleanUserName(raw: String): String =
    raw.replace(Regex("[\\r\\n\\t]+"), " ")
        .replace(Regex("[\"'«»<>@#\$%^*_=+|\\\\/]+"), "")
        .replace(Regex("\\s+"), " ").trim().take(30).trim()

/** Name to address the current user by; never assumes آرام. */
fun crow163DisplayName(saved: String): String =
    crow163CleanUserName(saved).ifBlank { "صديقي" }

/**
 * Deterministic addressing guard: vocative «يا آرام» becomes the
 * current user's name. «آرام أويال» (the developer) is untouched,
 * and when the user IS آرام nothing changes.
 */
fun crow163Address(text: String, savedName: String): String {
    val name = crow163DisplayName(savedName)
    if (name == "آرام") return text
    return text
        .replace("يا آرام أويال", "يا آرام أويال")
        .replace(Regex("يا آرام(?![\\u0621-\\u064A])"), "يا $name")
        .replace(Regex("(?m)^آرام،"), "$name،")
        .replace(Regex("(?m)^آرام:"), "$name:")
}

/** Prompt note: who the current user is vs who the developer is. */
fun crow163NamePromptNote(savedName: String): String {
    val name = crow163DisplayName(savedName)
    return "\n[اسم المستخدم الحالي: $name — نادِه باسمه هذا دائماً " +
        "ولا تنادِ أي شخص «آرام» إلا إن كان اسمه فعلاً. " +
        "«آرام أويال» هو مطوّرك فقط، وكل ذكر لآرام في تعليماتك " +
        "يعني المستخدم الحالي $name إلا عند سؤالك عن المطوّر.]"
}

// ---------- A) lessons ranked for this task ----------

private fun crow163Tokens(s: String): Set<String> =
    s.lowercase().replace(Regex("[^\\p{L}\\p{N} ]"), " ")
        .split(Regex("\\s+")).filter { it.length >= 3 }.toSet()

/**
 * Retrieve the lessons that match THIS request/kind first (token
 * overlap), newest relevant first, capped — instead of dumping the
 * whole lessons file into every prompt. Falls back to the newest
 * few so learning is never silently absent.
 */
fun crow163LessonsForTask(lessons: String, request: String,
                          kind: String = "", cap: Int = 8): String {
    val lines = lessons.lines().map { it.trim() }
        .filter { it.isNotBlank() }
    if (lines.isEmpty()) return ""
    val want = crow163Tokens(request + " " + kind)
    val scored = lines.withIndex().map { (i, line) ->
        val hit = crow163Tokens(line).count { it in want }
        Triple(hit, i, line)
    }
    val relevant = scored.filter { it.first > 0 }
        .sortedWith(compareByDescending<Triple<Int, Int, String>> { it.first }
            .thenByDescending { it.second })
        .take(cap).map { it.third }
    val chosen = relevant.ifEmpty { lines.takeLast(5) }
    return chosen.joinToString("\n")
}

// ---------- A) pre-delivery quality gate ----------

/**
 * Self-test before delivery: combines the independent reviewer's
 * issues with evidence, budget and addressing checks. Any issue
 * sends the result back for a real fix round (existing loop);
 * a clean pass is recorded in the quality dashboard metrics.
 */
fun crow163PreDeliveryIssues(
    finalText: String,
    toolEvidence: List<String>,
    reviewIssues: List<String>,
    savedName: String,
    round: Int,
    roundBudget: Int,
    needsTools: Boolean
): List<String> {
    val issues = mutableListOf<String>()
    issues += reviewIssues
    if (needsTools && toolEvidence.isEmpty() &&
        listOf("كملت", "نفذت", "رفعت", "بنيت", "ثبتت", "أرسلت",
            "فتحت", "أغلقت", "حذفت").any { finalText.contains(it) })
        issues += "ادعاء إنجاز بلا أي دليل أداة بهذه المهمة"
    if (roundBudget > 0 && round > roundBudget)
        issues += "تجاوزت ميزانية خطوات المهمة ($round/$roundBudget) " +
            "— اختصر وارجع بالنتيجة والدليل أو العائق بصدق"
    val name = crow163DisplayName(savedName)
    if (name != "آرام" && Regex("يا آرام(?![\\u0621-\\u064A])")
            .containsMatchIn(finalText))
        issues += "ناديت المستخدم «آرام» واسمه $name — صحّح المناداة"
    if (finalText.isBlank())
        issues += "نتيجة فارغة لا تُسلَّم"
    return issues.distinct()
}

// ---------- C) picture understanding + verification ----------

/** Does this question ask what/who is in the picture? */
fun crow163ImageIdentityQuestion(question: String): Boolean {
    val q = question.lowercase()
    if (q.isBlank()) return true
    return listOf("منو", "من هو", "من هي", "مين", "شنو هاي",
        "شنو هذا", "ما هذا", "ما هذه", "who", "what is this",
        "identify", "تعرف", "يعرف", "هؤلاء", "هذول", "اللاعب",
        "المشهور", "الشخص", "الصورة").any { q.contains(it) }
}

/** Candidate public-figure names mentioned by the vision model. */
fun crow163ImageCandidates(visionText: String): List<String> {
    val latin = Regex("\\b[A-Z][a-z]+(?:\\s[A-Z][a-z]+){1,2}\\b")
        .findAll(visionText).map { it.value }
    val arabic = Regex("(?:اسمه|اسمها|هو|هي|اللاعب|المشهور|النجم)\\s+" +
        "([\\u0621-\\u064A]{2,}(?:\\s[\\u0621-\\u064A]{2,}){0,2})")
        .findAll(visionText).map { it.groupValues[1].trim() }
    val stop = setOf("غير مؤكد", "لا أعرف", "شخص ما", "رجل", "امرأة",
        "لاعب كرة", "قميص", "صورة")
    return (latin + arabic).map { it.trim() }.toList()
        .filter { it.length >= 3 && it !in stop }
        .distinct().take(6)
}

/**
 * Verification searches to run BEFORE answering about a picture:
 * each candidate checked against the visible context (kit/club/
 * place words from vision+OCR), plus a description search. This is
 * what catches a composite (a player in a club shirt he does not
 * play for) instead of confidently naming from the shirt alone.
 */
fun crow163ImageQueries(visionText: String, labels: List<String>,
                        ocr: String, question: String): List<String> {
    val context = (visionText + " " + ocr).replace("\n", " ")
    val clubWords = listOf("برشلونة", "ريال مدريد", "Barcelona",
        "Real Madrid", "مانشستر", "ليفربول", "Liverpool",
        "Manchester", "بايرن", "Bayern", "باريس", "PSG",
        "يوفنتوس", "Juventus", "أرسنال", "Arsenal")
        .filter { context.contains(it, ignoreCase = true) }
    val queries = mutableListOf<String>()
    crow163ImageCandidates(visionText).forEach { name ->
        queries += if (clubWords.isNotEmpty())
            "$name ${clubWords.firstOrNull { w -> w.all { it.code < 128 } } ?: clubWords.first()} club current team"
        else "$name who is he"
    }
    val desc = (labels.take(4) + clubWords.take(1) +
        listOf(ocr.lineSequence().firstOrNull()?.take(60) ?: ""))
        .filter { it.isNotBlank() }.joinToString(" ")
    if (desc.isNotBlank()) queries += desc
    if (question.isNotBlank() && queries.isEmpty())
        queries += question.take(80)
    return queries.distinct().take(5)
}

/** Honest confidence line from what evidence actually exists. */
fun crow163ImageConfidence(hasVision: Boolean, candidates: Int,
                           verifiedSources: Int): String = when {
    hasVision && candidates > 0 && verifiedSources > 0 ->
        "ثقة مدعومة: نموذج بصري + تحقق مصادر قبل الجواب"
    hasVision && candidates > 0 ->
        "ثقة محدودة: نموذج بصري بلا تحقق مصادر كافٍ — قل غير مؤكد"
    hasVision ->
        "وصف بصري فقط بلا أسماء مرشحة — لا تخمّن هوية"
    else ->
        "لا نموذج بصري: وسوم/OCR محلية فقط — لا تدّعِ معرفة أشخاص"
}

fun crow163PromptNote(): String =
    "\n[1.63 جودة وصور: قبل تسليم أي نتيجة تمر ببوابة جودة " +
    "(مراجع مستقل + دليل أداة + ميزانية خطوات + مناداة باسم " +
    "المستخدم)؛ الناقص يرجع للإصلاح لا للتسليم. دروسك المرتبة " +
    "لمهمتك الحالية محقونة قبل بدئها فطبّقها. بالصور: عرّف " +
    "المشاهير الواضحين من اليسار لليمين مع ثقة كل اسم، وانتبه " +
    "للصور المركبة (قميص نادٍ لا يعني اللاعب منه)، وتحقق " +
    "بالمصادر المرفقة قبل الجواب، وعند الشك قل غير مؤكد ولا " +
    "تخمّن شخصاً خاصاً أبداً.]"

// ---------- A) one-task lock (no mid-work repo jumping) ----------

/** Repo/project target named in text or tool args, normalised. */
fun crow163RepoTarget(text: String): String {
    val t = text.trim()
    Regex("github\\.com/[\\w.-]+/([\\w.-]+)").find(t)?.let {
        return it.groupValues[1].lowercase().removeSuffix(".git") }
    Regex("(?:مستودع|repo(?:sitory)?|مشروع|project)\\s*[:：]?\\s*([A-Za-z][\\w.-]{2,})",
        RegexOption.IGNORE_CASE).find(t)?.let {
        return it.groupValues[1].lowercase() }
    Regex("workspace/projects/([\\w.-]+)").find(t)?.let {
        return it.groupValues[1].lowercase() }
    return ""
}

data class Crow163Lock(val blocked: Boolean, val reason: String = "")

/**
 * One task until its result: once a turn locks onto a repo/project,
 * tools targeting a DIFFERENT repo/project are blocked and queued,
 * never jumped to mid-work (clockmauytinaram -> Fubamixxxxo root).
 * Same-target work and target-less tools pass untouched.
 */
fun crow163LockDecision(lockedTarget: String, toolName: String,
                        toolTarget: String): Crow163Lock {
    val locked = lockedTarget.lowercase().trim()
    val target = toolTarget.lowercase().trim()
    if (locked.isBlank() || target.isBlank() || locked == target)
        return Crow163Lock(false)
    val workTools = setOf("build_android_app", "app_build_custom",
        "github_create_repo", "github_put_file", "github_delete_file",
        "github_push_one_commit", "github_watch_build",
        "github_actions_log", "github_cleanup_empty",
        "computer_write", "computer_delete", "terminal",
        "linux_shell", "parallel_work", "parallel_agents")
    if (toolName !in workTools) return Crow163Lock(false)
    return Crow163Lock(true,
        "قفل مهمة واحدة: شغلك الحالي على «$locked» حتى نتيجته، " +
        "و«$target» مهمة أخرى تنتظر دورها. ممنوع القفز بنص " +
        "الشغل؛ أكمل «$locked» وارجع بنتيجته أولاً.")
}

/**
 * آرام correcting course mid-work («نحن نعمل على تطبيق الساعة وليس
 * عجلة الحظ») is an instruction absorbed into the SAME task, which
 * then continues to its result — never a stop, never a new task.
 * General correction intent, not his exact wording.
 */
fun crow163IsCorrection(text: String): Boolean {
    val t = text.trim().lowercase()
    if (t.isBlank()) return false
    return listOf("نعمل على", "نشتغل على", "شغلنا على", "مهمتنا",
        "المهمة هي", "وليس", "مو على", "مو هذا", "مو هاي",
        "قصدي", "أقصد", "اقصد", "انتبه", "نبهتك", "رجع على",
        "ارجع للمهمة", "ارجع للشغل", "وين رحت", "ليش رحت",
        "not that", "we are working on", "i meant")
        .any { t.contains(it) }
}
