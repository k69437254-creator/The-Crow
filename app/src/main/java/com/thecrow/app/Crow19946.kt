package com.thecrow.app

// Crow Agent 1.99.46 — آرام live 2026-12-26: the name gate
// rejected 7 names and even «أثر عابر» / «القرين»; the agent
// rebuilt أثر/سجل/مداد/خاطرة, the pinned Velora Studio plan
// stayed 0/5, then it asked آرام for a name instead of
// finishing alone. Root: luxury criterion 5 demanded an
// English brand token, but the repair only replaced a
// generic/Crow label — an Arabic name was never repaired, so
// every rebuild failed the same criterion and the model kept
// inventing new Arabic names. The launcher icon had the same
// shape: repair only added one when none existed, so a
// generic upstream icon was never replaced.
// Fix, deterministic: ONE luxurious name generated from the
// category and FIXED (canonical), a distinctive launcher icon
// generated from the category and FIXED with it. The gate
// judges the manifest label/icon in the files (never a stale
// model-chosen appName), accepts the canonical pair, never
// asks the user, and never rebuilds because of name or icon.

const val CROW19946_BATCH = true

/** The one fixed luxurious name for this app. A hint that is
 *  already a luxurious brand is kept; any other hint (Arabic
 *  short names the gate used to reject forever) becomes the
 *  category brand. No category: a stem+suffix chosen by a
 *  stable hash of the feature, so the same request always
 *  yields the same name. Pure. */
fun crow19946CanonicalName(feature: String,
                           appNameHint: String = ""): String {
    val hint = appNameHint.trim()
    // 1.99.55: a name آرام explicitly chose («اسمه …») wins
    // always; only a stale/model hint loses to the category.
    val explicit19955 = crow187ExplicitName(feature)
    if (explicit19955.isNotBlank() &&
            !explicit19955.contains("الغراب") &&
            !explicit19955.contains("crow", true))
        return explicit19955
    // Category from the feature FIRST; the hint is only a
    // fallback — a stale hint naming another category must
    // never rename this app (feature+hint matching let the
    // hint's category win by list order).
    val cat = crow187Category(feature)
        ?: crow187Category(hint)
    if (cat != null) return crow193BrandName(cat.slug)
    if (hint.isNotBlank() &&
            !hint.contains("crow", ignoreCase = true) &&
            !hint.contains("الغراب") &&
            CROW193_BRAND_TOKENS.any {
                hint.lowercase().contains(it) })
        return hint
    val stems = listOf("Velora", "Aurelia", "Lumina", "Nova",
        "Aurora", "Meridian", "Prism", "Saffron")
    val suffixes = listOf("Studio", "Atelier", "Suite", "Works")
    val seed = (feature.trim().lowercase().hashCode()
        .toLong() and 0x7fffffffL).toInt()
    return stems[seed % stems.size] + " " +
        suffixes[(seed / stems.size) % suffixes.size]
}

/** Category slug that fixes name + icon together. Pure. */
fun crow19946Slug(feature: String,
                  appNameHint: String = ""): String =
    (crow187Category(feature)
        ?: crow187Category(appNameHint))?.slug
        ?: "velora"

/** Distinctive launcher foreground, deterministic per
 *  category: palette + glyph fixed by slug, marked so the
 *  gate recognises the canonical icon. Pure. */
fun crow19946LauncherForegroundXml(slug: String): String {
    val palettes = listOf(
        "#D4AF37" to "#E01B3C", "#F5C542" to "#7C3AED",
        "#E8B4B8" to "#B3122F", "#F0D98C" to "#0E7C66",
        "#FFD166" to "#2563EB", "#E6C87A" to "#9333EA")
    val glyphs = listOf(
        // spark
        "M54,18 L62,46 L90,54 L62,62 L54,90 L46,62 L18,54 L46,46 Z",
        // play
        "M42,30 L82,54 L42,78 Z",
        // diamond
        "M54,20 L84,54 L54,88 L24,54 Z",
        // ring (even-odd via two subpaths)
        "M54,22 a32,32 0 1,0 0.01,0 Z M54,38 a16,16 0 1,1 -0.01,0 Z",
        // book / notes
        "M34,26 L74,26 L74,82 L34,82 Z M42,40 L66,40 L66,48 L42,48 Z",
        // crescent-ish swoosh
        "M78,24 A38,38 0 1,0 78,84 A30,30 0 1,1 78,24 Z")
    val seed = (slug.hashCode().toLong() and 0x7fffffffL).toInt()
    val (gold, accent) = palettes[seed % palettes.size]
    val glyph = glyphs[(seed / palettes.size) % glyphs.size]
    return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
        "<!-- crow19946-icon:$slug -->\n" +
        "<vector xmlns:android=" +
        "\"http://schemas.android.com/apk/res/android\"\n" +
        "    android:width=\"108dp\" android:height=\"108dp\"\n" +
        "    android:viewportWidth=\"108\" " +
        "android:viewportHeight=\"108\">\n" +
        "    <path android:fillColor=\"$gold\" " +
        "android:pathData=\"$glyph\"/>\n" +
        "    <path android:fillColor=\"$accent\" " +
        "android:pathData=\"M54,44 L58,50 L64,54 L58,58 " +
        "L54,64 L50,58 L44,54 L50,50 Z\"/>\n</vector>\n"
}

/** Background colour fixed by the same slug. Pure. */
fun crow19946LauncherBg(slug: String): String {
    val bgs = listOf("#14060C", "#0B1026", "#160A1E",
        "#04140F", "#101828", "#1A0B2E")
    val seed = (slug.hashCode().toLong() and 0x7fffffffL).toInt()
    return bgs[seed % bgs.size]
}

/** True when the files already carry the canonical icon. Pure. */
fun crow19946HasCanonicalIcon(files: Map<String, String>): Boolean =
    files.values.any { it.contains("crow19946-icon:") }

/** Manifest label as shipped (resolving @string/app_name),
 *  or "" when there is no manifest/label. Pure. */
fun crow19946ManifestLabel(files: Map<String, String>): String {
    val manifest = files.entries.firstOrNull {
        it.key.endsWith("AndroidManifest.xml") }?.value
        ?: return ""
    val label = Regex("android:label=\"([^\"]+)\"")
        .find(manifest)?.groupValues?.get(1).orEmpty()
    if (!label.startsWith("@string/")) return label
    val resName = label.removePrefix("@string/")
    val strings = files.entries.firstOrNull {
        it.key.endsWith("values/strings.xml") }?.value
        ?: return label
    return Regex("<string name=\"" + Regex.escape(resName) +
        "\">([^<]*)</string>").find(strings)
        ?.groupValues?.get(1)?.trim().orEmpty()
}

/** Stamp the canonical name + icon into the files, always —
 *  replacing a generic/Arabic label and a generic upstream
 *  icon alike, so the pair can never be the reason a build
 *  is rejected or rebuilt. Pure. */
fun crow19946StampNameAndIcon(files: Map<String, String>,
        feature: String,
        appNameHint: String = ""): Map<String, String> {
    val out = LinkedHashMap(files)
    val canonical = crow19946CanonicalName(feature, appNameHint)
    val slug = crow19946Slug(feature, appNameHint)
    val manifestKey = out.keys.firstOrNull {
        it.endsWith("AndroidManifest.xml") } ?: return out
    var manifest = out[manifestKey].orEmpty()
    // Label: @string/app_name is fixed in strings.xml, a
    // literal label is replaced, a missing label is inserted.
    val labelMatch = Regex("android:label=\"([^\"]*)\"")
        .find(manifest)
    val labelValue = labelMatch?.groupValues?.get(1).orEmpty()
    if (labelValue.startsWith("@string/")) {
        val resName = labelValue.removePrefix("@string/")
        val stringsKey = out.keys.firstOrNull {
            it.endsWith("values/strings.xml") }
        if (stringsKey != null) {
            val strings = out[stringsKey].orEmpty()
            out[stringsKey] = if (strings.contains(
                    "name=\"$resName\""))
                strings.replace(Regex(
                    "(<string name=\"" + Regex.escape(resName) +
                        "\">)[^<]*(</string>)"),
                    "$1$canonical$2")
            else strings.replace("</resources>",
                "    <string name=\"$resName\">$canonical" +
                    "</string>\n</resources>")
        } else {
            manifest = manifest.replace(labelMatch!!.value,
                "android:label=\"$canonical\"")
        }
    } else if (labelMatch != null) {
        manifest = manifest.replace(labelMatch.value,
            "android:label=\"$canonical\"")
    } else {
        manifest = manifest.replaceFirst(
            Regex("<application\\b"),
            "<application android:label=\"$canonical\"")
    }
    // Icon attrs: replace or insert, always the canonical pair.
    manifest = if (Regex("android:icon=\"[^\"]*\"")
            .containsMatchIn(manifest))
        manifest.replace(Regex("android:icon=\"[^\"]*\""),
            "android:icon=\"@mipmap/ic_launcher\"")
    else manifest.replaceFirst(Regex("<application\\b"),
        "<application android:icon=\"@mipmap/ic_launcher\"")
    manifest = if (Regex("android:roundIcon=\"[^\"]*\"")
            .containsMatchIn(manifest))
        manifest.replace(Regex("android:roundIcon=\"[^\"]*\""),
            "android:roundIcon=\"@mipmap/ic_launcher_round\"")
    else manifest.replaceFirst(Regex("<application\\b"),
        "<application android:roundIcon=" +
            "\"@mipmap/ic_launcher_round\"")
    out[manifestKey] = manifest
    // Icon files: always overwritten with the canonical pair,
    // even when a generic upstream ic_launcher already exists.
    val res = manifestKey.substringBeforeLast(
        "AndroidManifest.xml") + "res"
    out["$res/drawable/ic_launcher_foreground.xml"] =
        crow19946LauncherForegroundXml(slug)
    out["$res/mipmap-anydpi-v26/ic_launcher.xml"] =
        crow194AdaptiveIconXml()
    out["$res/mipmap-anydpi-v26/ic_launcher_round.xml"] =
        crow194AdaptiveIconXml()
    val colorsKey = "$res/values/colors.xml"
    val colors = out[colorsKey]
    out[colorsKey] = when {
        colors == null ->
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
                "<resources><color name=\"ic_launcher_bg\">" +
                crow19946LauncherBg(slug) +
                "</color></resources>\n"
        colors.contains("name=\"ic_launcher_bg\"") ->
            colors.replace(Regex(
                "(<color name=\"ic_launcher_bg\">)[^<]*" +
                    "(</color>)"),
                "$1" + crow19946LauncherBg(slug) + "$2")
        colors.contains("</resources>") ->
            colors.replace("</resources>",
                "    <color name=\"ic_launcher_bg\">" +
                    crow19946LauncherBg(slug) +
                    "</color>\n</resources>")
        else -> colors
    }
    return out
}

fun crow19946PromptNote(): String =
    "\nاسم التطبيق وأيقونته محسومان حتمياً من الفئة " +
    "ومثبّتان: اسم فخم واحد وأيقونة مشغّل مميزة تُولّدان " +
    "من فئة التطبيق وتُختمتان في الملفات، والبوابة تقبلهما " +
    "دائماً. ممنوع سؤال المستخدم عن الاسم، وممنوع إعادة " +
    "البناء أو تغيير الاسم بسبب الاسم أو الأيقونة أبداً؛ " +
    "أكمل وحدك حتى التسليم."

/** 1.99.47 (آرام live): a new app order CANCELS the old
 *  pinned plan and its goal outright — old plan, repo lock,
 *  open task, checkpoint and pending task are cleared, so
 *  the new goal starts alone and the old app is never
 *  judged for it. Returns true when an old plan existed. */
fun crow19946CancelOldPlanForNewOrder(store: CrowStore,
        newGoal: String = ""): Boolean {
    // The chat screen already pinned the NEW plan for this
    // exact goal before the agent runs — never cancel that.
    val current = store.plan196
    if (current != null && newGoal.isNotBlank() &&
            current.goal.trim() == newGoal.trim())
        return false
    val hadOld = current != null
    Crow154Inbox.clear()
    // Latch the old build's token dead (not merely forget
    // its generation, which disabled the check): its repair
    // loop stops pushing and it can never mark/fail/bind
    // the new plan pinned after this cancel.
    Crow196PlanBridge.cancelGeneration(
        current?.generation ?: 0L)
    try { crow147ClearPlan(store) } catch (e: Throwable) { }
    store.plan196 = null
    store.plan196UnpinnedId = ""
    store.lockedRepo194 = ""
    store.clearOpenTask()
    store.clearCheckpoint()
    store.pendingTask = ""
    return hadOld
}
