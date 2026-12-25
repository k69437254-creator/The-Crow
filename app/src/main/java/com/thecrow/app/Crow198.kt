package com.thecrow.app

// 1.98 (آرام live, Somnia screenshot): the pinned plan said
// «لا قالب مرخّص مناسب بعد بحث واسع — بُني من القالب المثبت»
// and آرام asked why only licensed, why not any public repo.
// Explained honestly: a public repo without a licence is still
// protected and its code/assets must not be copied; the agreed
// alternative («نعم») is general for every app request:
//  1) Search licensed luxury templates MUCH wider: synonym and
//     near-category keyword variants (the old search ANDed
//     «dream interpretation journal diary android» into near
//     nothing), licence qualifiers, name/description and topic
//     shapes, lower star floors.
//  2) Recognise licences better: GitHub's SPDX metadata is
//     often NOASSERTION/blank even when the repo really ships
//     an MIT/Apache LICENSE — detect the licence from the
//     LICENSE file text itself (and explicit README SPDX/badge
//     claims, still requiring the licence file in the tree
//     before anything is copied).
//  3) Public unlicensed repos are used as IDEA/DESIGN
//     REFERENCE ONLY: design signals (topics, description
//     patterns) are learned and rewritten in our own template;
//     their code and assets are never copied, and no source is
//     claimed for them.
//  4) The proven template is reached only after documented
//     real exhaustion (queries run, results, licensed count,
//     reference count), never on the first empty search.
// Plus his additions the same day: Using Linux/VPN/Tor badges
// must actually show under his name during real use, a Using
// Computer badge likewise, and a generated app whose build
// fails is repaired in the same repo until it succeeds.

const val CROW198_BATCH = true

/** Synonym / near-category expansions per head token, so the
 *  licensed search speaks the words real repos use. Pure. */
val CROW198_SYNONYMS: Map<String, List<String>> = mapOf(
    "dream" to listOf("dream journal", "dream diary",
        "dream interpretation", "lucid dream", "dream log"),
    "dreams" to listOf("dream journal", "dream diary",
        "dream interpretation", "lucid dream"),
    "journal" to listOf("diary journal", "journal notes",
        "daily journal"),
    "diary" to listOf("diary journal", "personal diary",
        "daily diary"),
    "notes" to listOf("note taking", "notes app", "memo notes"),
    "store" to listOf("ecommerce shop", "online store",
        "shopping app", "marketplace"),
    "shop" to listOf("ecommerce store", "shopping app",
        "online shop"),
    "chat" to listOf("messenger chat", "chat app", "messaging"),
    "music" to listOf("music player", "audio player",
        "mp3 player"),
    "photo" to listOf("photo gallery", "image gallery",
        "photo editor"),
    "gallery" to listOf("photo gallery", "image viewer"),
    "maps" to listOf("maps navigation", "map viewer",
        "offline maps"),
    "fitness" to listOf("fitness workout", "workout tracker",
        "exercise app"),
    "recipes" to listOf("recipe book", "cooking recipes",
        "food recipes"),
    "weather" to listOf("weather forecast", "weather app"),
    "news" to listOf("news reader", "news app"),
    "wallet" to listOf("wallet finance", "expense wallet",
        "money manager"),
    "finance" to listOf("finance tracker", "money manager",
        "budget planner"),
    "health" to listOf("health tracker", "fitness health"),
    "calendar" to listOf("calendar planner", "calendar events"),
    "drawing" to listOf("drawing paint", "sketch drawing",
        "paint app"),
    "scanner" to listOf("document scanner", "pdf scanner"),
    "password" to listOf("password manager", "password vault"),
    "ebook" to listOf("ebook reader", "book reader"),
    "translator" to listOf("language translator", "translate app"),
    "todo" to listOf("todo list", "task manager", "task list"),
    "expense" to listOf("expense tracker", "budget tracker",
        "money tracker"),
    "prayer" to listOf("prayer times", "azan prayer"),
    "quran" to listOf("quran reader", "quran app"),
    "clock" to listOf("clock alarm", "alarm clock", "timer clock"),
    "calculator" to listOf("calculator app", "scientific calculator"),
    "video" to listOf("video player", "video downloader"),
    "image" to listOf("image analysis", "photo analysis",
        "image recognition"),
    "analysis" to listOf("image analysis", "data analysis"),
    "game" to listOf("android game", "puzzle game"),
    "education" to listOf("learning app", "education app"),
    "travel" to listOf("travel guide", "trip planner"),
    "food" to listOf("food delivery", "restaurant app",
        "recipes cooking"))

/** Keyword variants for the widened licensed search: the
 *  request's own words, synonym/near-category phrases, token
 *  pairs and the head token — never only the full ANDed phrase
 *  that starved the Somnia search. Pure. */
fun crow198KeywordVariants(keywords: String,
                           feature: String): List<String> {
    val base = keywords.trim().ifBlank {
        crow162SuggestKeywords(feature) }.ifBlank {
        crow161Tokens(feature).joinToString(" ") }
    val out = linkedSetOf<String>()
    if (base.isNotBlank()) out += base
    val tokens = crow161Tokens(base)
    for (t in tokens)
        CROW198_SYNONYMS[t]?.forEach { out += it }
    // Near categories from the Arabic feature itself.
    val suggested = crow162SuggestKeywords(feature)
    if (suggested.isNotBlank()) {
        out += suggested
        for (t in crow161Tokens(suggested))
            CROW198_SYNONYMS[t]?.forEach { out += it }
    }
    if (tokens.size >= 2) {
        out += "${tokens[0]} ${tokens[1]}"
        out += "${tokens[0]} ${tokens.last()}"
    }
    if (tokens.isNotEmpty()) out += tokens[0]
    return out.filter { it.isNotBlank() }.take(12)
}

/** Widened GitHub search shapes: every variant as an Android
 *  search, licence-qualified shapes that surface licensed
 *  luxury repos directly, language/topic/name shapes, and a
 *  low star floor instead of only stars:>20. Pure. */
fun crow198SearchQueries(keywords: String,
                         feature: String): List<String> {
    val variants = crow198KeywordVariants(keywords, feature)
    if (variants.isEmpty()) return emptyList()
    val out = linkedSetOf<String>()
    val head = variants.first()
    out += "$head android stars:>20"
    for (v in variants.take(6)) {
        out += "$v android"
        out += "$v android license:mit"
        out += "$v android license:apache-2.0"
    }
    for (v in variants.drop(6).take(4)) out += "$v android"
    out += "$head android language:Kotlin"
    out += "$head android language:Dart"
    out += "$head android language:Java"
    out += "$head topic:android"
    out += "$head in:name,description android"
    out += "$head android stars:>5"
    out += "$head flutter"
    return out.take(28)
}

/** Detect a real open licence from the LICENSE file text
 *  itself, falling back to an explicit README SPDX/badge
 *  claim. Returns an allowed SPDX id or "" — never a guess.
 *  Copying still requires the licence file in the tree. Pure. */
fun crow198DetectLicenseSpdx(licenseText: String,
                             readmeText: String = ""): String {
    val t = licenseText.lowercase()
    if (t.isNotBlank()) {
        when {
            t.contains("gnu affero general public license") ->
                return "AGPL-3.0"
            t.contains("gnu lesser general public license") ->
                return if (t.contains("version 3")) "LGPL-3.0"
                    else "LGPL-2.1"
            t.contains("gnu general public license") ->
                return if (t.contains("version 3")) "GPL-3.0"
                    else "GPL-2.0"
            t.contains("apache license") &&
                t.contains("version 2.0") -> return "Apache-2.0"
            t.contains("mozilla public license") &&
                t.contains("2.0") -> return "MPL-2.0"
            t.contains("eclipse public license") &&
                t.contains("2.0") -> return "EPL-2.0"
            t.contains("permission is hereby granted, free of " +
                "charge") -> return "MIT"
            t.contains("mit license") -> return "MIT"
            t.contains("redistribution and use in source and " +
                "binary forms") ->
                return if (t.contains("neither the name"))
                    "BSD-3-Clause" else "BSD-2-Clause"
            t.contains("permission to use, copy, modify, and/or " +
                "distribute this software") -> return "ISC"
            t.contains("this is free and unencumbered software " +
                "released into the public domain") ->
                return "Unlicense"
            t.contains("cc0 1.0 universal") ||
                t.contains("creative commons legal code") &&
                t.contains("cc0") -> return "CC0-1.0"
            t.contains("permission to use, copy, modify, and/or " +
                "distribute this software for any purpose with " +
                "or without fee") -> return "0BSD"
        }
        // SPDX-License-Identifier inside the licence file.
        Regex("""spdx-license-identifier:\s*([a-z0-9.\-]+)""")
            .find(t)?.groupValues?.get(1)?.let { id ->
                val spdx = crow198CanonicalSpdx(id)
                if (crow161LicenseAllowed(spdx)) return spdx
            }
    }
    val r = readmeText.lowercase()
    if (r.isNotBlank()) {
        Regex("""spdx-license-identifier:\s*([a-z0-9.\-]+)""")
            .find(r)?.groupValues?.get(1)?.let { id ->
                val spdx = crow198CanonicalSpdx(id)
                if (crow161LicenseAllowed(spdx)) return spdx
            }
        // Explicit badge / licence line claims only.
        val badge = Regex(
            """license[-_ ]?(mit|apache[-_ ]?2\.0|bsd|gpl[-_ ]?3|""" +
            """mpl[-_ ]?2\.0|isc|unlicense)""").find(r)
            ?.groupValues?.get(1)?.replace('_', '-')
            ?.replace(' ', '-')
        when (badge) {
            "mit" -> return "MIT"
            "apache-2.0" -> return "Apache-2.0"
            "bsd" -> return "BSD-3-Clause"
            "gpl-3" -> return "GPL-3.0"
            "mpl-2.0" -> return "MPL-2.0"
            "isc" -> return "ISC"
            "unlicense" -> return "Unlicense"
        }
    }
    return ""
}

fun crow198CanonicalSpdx(id: String): String =
    when (id.trim().lowercase()) {
        "mit" -> "MIT"
        "apache-2.0" -> "Apache-2.0"
        "bsd-2-clause" -> "BSD-2-Clause"
        "bsd-3-clause" -> "BSD-3-Clause"
        "mpl-2.0" -> "MPL-2.0"
        "gpl-2.0", "gpl-2.0-only" -> "GPL-2.0"
        "gpl-3.0", "gpl-3.0-only" -> "GPL-3.0"
        "lgpl-2.1", "lgpl-2.1-only" -> "LGPL-2.1"
        "lgpl-3.0", "lgpl-3.0-only" -> "LGPL-3.0"
        "agpl-3.0", "agpl-3.0-only" -> "AGPL-3.0"
        "unlicense" -> "Unlicense"
        "cc0-1.0" -> "CC0-1.0"
        "isc" -> "ISC"
        "epl-2.0" -> "EPL-2.0"
        "0bsd" -> "0BSD"
        else -> id.trim()
    }

/** A candidate GitHub metadata could not licence-classify
 *  (NOASSERTION/blank) — worth downloading to read its real
 *  LICENSE file before rejecting it. Pure. */
fun crow198MaybeLicensed(c: Crow161Candidate): Boolean =
    !crow161LicenseAllowed(c.licenseSpdx) &&
        c.licenseSpdx.trim().uppercase() in
            setOf("", "NOASSERTION", "NONE")

/** Public unlicensed repos usable as idea/design reference
 *  only: relevant, Android, loved — never copied. Pure. */
fun crow198ReferenceCandidates(
        candidates: List<Crow161Candidate>,
        keywords: String): List<Crow161Candidate> {
    val tokens = crow161Tokens(keywords)
    if (tokens.isEmpty()) return emptyList()
    return candidates.filter { c ->
        !crow161LicenseAllowed(c.licenseSpdx) && !c.archived &&
            c.sizeKb <= 150_000 &&
            run {
                val hay = (c.fullName + " " + c.description + " " +
                    c.topics.joinToString(" ")).lowercase()
                val androidish = c.language.lowercase() in
                    setOf("kotlin", "java", "dart") ||
                    c.topics.any { it.contains("android") ||
                        it.contains("flutter") } ||
                    hay.contains("android")
                androidish &&
                    tokens.any { hay.contains(it) }
            }
    }.sortedByDescending { it.stars + crow196LuxuryRepoBonus(it) }
        .take(10)
}

/** Design signals learned from reference repos (topics and
 *  description patterns only — no code, no assets). Pure. */
fun crow198DesignSignals(
        references: List<Crow161Candidate>): List<String> {
    val vocabulary = listOf(
        "material3" to "Material 3", "material-design" to
            "Material Design", "jetpack-compose" to
            "Jetpack Compose", "compose" to "Compose",
        "dark-theme" to "ثيم داكن", "dark" to "ثيم داكن",
        "animation" to "حركات انتقالية", "animations" to
            "حركات انتقالية", "mvvm" to "MVVM",
        "room" to "حفظ محلي", "navigation" to "تنقّل سفلي",
        "bottom-navigation" to "تنقّل سفلي",
        "search" to "بحث فوري", "favorites" to "مفضلة",
        "favourites" to "مفضلة", "calendar" to "تقويم",
        "charts" to "رسوم بيانية", "widgets" to "ودجت",
        "notifications" to "تنبيهات", "offline" to
            "عمل دون إنترنت", "backup" to "نسخ احتياطي",
        "export" to "تصدير", "tags" to "وسوم وتصنيفات",
        "categories" to "وسوم وتصنيفات", "statistics" to
            "إحصائيات", "history" to "سجل محفوظ")
    val hay = references.joinToString(" ") {
        (it.description + " " + it.topics.joinToString(" "))
            .lowercase() }
    return vocabulary.filter { (key, _) -> hay.contains(key) }
        .map { it.second }.distinct().take(8)
}

/** Honest reference brief: what was learned, rewritten by us,
 *  with the no-copy boundary stated. Pure. */
fun crow198ReferenceBrief(
        references: List<Crow161Candidate>): String {
    if (references.isEmpty()) return ""
    val signals = crow198DesignSignals(references)
    return "استفدت من ${references.size} مستودعاً عاماً " +
        "كمرجع فكرة وتصميم فقط دون نسخ كودها أو أصولها، " +
        "وأعدت كتابة ما تعلمته بهويتنا" +
        if (signals.isEmpty()) ""
        else ": " + signals.joinToString("، ")
}

/** Arabic design descriptors fed to our own template builder
 *  so reference learning really shapes the rewritten app. */
fun crow198TemplateFeature(feature: String,
                           references: List<Crow161Candidate>):
        String {
    val signals = crow198DesignSignals(references)
    if (signals.isEmpty()) return feature
    return feature + " — تصميم فخم مستوحى كفكرة فقط: " +
        signals.joinToString("، ")
}

/** Documented exhaustion: the proven template is reached only
 *  with these real counts, never a silent first-empty. Pure. */
data class Crow198SearchOutcome(
    val adapted: Crow161Adapted?,
    val queriesRun: Int,
    val resultsFound: Int,
    val licensedSuitable: Int,
    val referenceBrief: String,
    val references: List<Crow161Candidate>)

fun crow198ExhaustionText(outcome: Crow198SearchOutcome): String =
    "بحث موثق: ${outcome.queriesRun} استعلاماً موسعاً، " +
        "${outcome.resultsFound} نتيجة، " +
        "${outcome.licensedSuitable} مرخّصاً مناسباً" +
        if (outcome.referenceBrief.isBlank()) ""
        else "؛ " + outcome.referenceBrief

/** Using badges under his name (آرام live): Linux/VPN/Tor
 *  during verified real use, plus Using Computer while the
 *  computer is actually in use. Pure. */
fun crow198BadgeLabels(torActive: Boolean, torStatus: String,
                       vpnCountry: String, vpnStatus: String,
                       linuxActive: Boolean,
                       computerActive: Boolean): List<String> {
    val out = crow140BannerLabels(torActive, torStatus,
        vpnCountry, vpnStatus, linuxActive).toMutableList()
    if (computerActive && out.none { it.contains("كمبيوتر") })
        out += "الغراب يستعمل الكمبيوتر"
    return out
}

/** Computer is in use only while work actually runs on a
 *  real surface, a desktop app, or Linux. An open app or a
 *  lingering Linux session while idle/stopped is NOT use
 *  (1.99.4, آرام live: badge shown while not working). Pure. */
fun crow198ComputerInUse(working: Boolean, activeSurface: String,
                         desktopApp: String,
                         linuxActive: Boolean): Boolean =
    working && (linuxActive || desktopApp.isNotBlank() ||
        activeSurface.isNotBlank())

/** Generated-app build repair never exhausts its strategies:
 *  log patch with each new log, proven templates escalating,
 *  rich workspace, rerun of failed jobs — same repo until
 *  green. Pure. */
fun crow198RepairStrategies(): List<String> = listOf(
    "log-patch", "proven-template", "log-patch",
    "proven-template-plain", "workspace-rich", "log-patch",
    "proven-template", "rerun-failed", "workspace-rich",
    "log-patch", "proven-template-plain", "rerun-failed")

fun crow198PromptNote(): String =
    "\nقاعدة 1.98 الملزمة من آرام: بحث القوالب المرخّصة " +
    "الفخمة موسّع بمرادفات وفئات قريبة واستعلامات رخصة، " +
    "والرخصة تُكشف من ملف LICENSE نفسه إن عجزت بيانات " +
    "GitHub. المستودع العام بلا رخصة محمي: تستفيد منه " +
    "كمرجع فكرة وتصميم فقط وتعيد كتابة ما تعلمته بنفسك، " +
    "ممنوع نسخ كوده أو أصوله وممنوع ادعاء مصدر له. " +
    "القالب المثبت لا يُلجأ إليه إلا بعد استنفاد بحث موثق " +
    "بالأعداد الحقيقية. شارات Using Linux وUsing VPN و" +
    "Using Tor وUsing Computer تظهر أسفل الاسم عند " +
    "الاستعمال الفعلي المتحقق. بناء التطبيق المولّد إن فشل " +
    "يُصلح بنفس المستودع باستراتيجيات متصاعدة حتى ينجح، " +
    "لا توقف ولا سؤال استمرار.\n"
