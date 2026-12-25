package com.thecrow.app

/**
 * 1.99.12 — آرام: «اجعل الوكيل بتفاعل بنسبة 60% على الرسائل
 * لكن بتفاعلات مناسبة».
 *
 * Deterministic quota, not randomness: exactly 3 of every 5
 * consecutive user messages get a reaction (60%), spread evenly
 * (react, react, skip, react, skip), persisted across reopening
 * via CrowStore.reactionSeq19912 so the rate holds long-term.
 * The emoji is chosen from the message's actual meaning/intent
 * (emotion first, then topic/intent), never a random pick.
 * Rendered by the existing local emoji engine (open Noto
 * fallback; no Apple artwork is embedded — licence limit).
 */

/** 60% gate: true for 3 of every 5 consecutive sequence numbers. */
fun crow19912ShouldReact(seq: Int): Boolean {
    val s = ((seq % 5) + 5) % 5
    return s == 0 || s == 1 || s == 3
}

/**
 * Suitable reaction for this message's meaning. Broad intent
 * classes so the 60% that react always fit what was said:
 * strong emotion, then question, then complaint/success, then
 * the actual topic (a generic praise adjective like فخم/حلو
 * must never override the topic), then praise, then an
 * order/acknowledgement, then attentive crow-black fallback.
 */
fun crow19912ReactionFor(text: String,
                         hasAttachment: Boolean = false): String {
    val t = text.lowercase().trim()
    fun any(vararg words: String) = words.any { t.contains(it) }
    // 1.99.14 (آرام live): «ابني تطبيق مذكرة ذكي» got ⚽
    // because «كرة» hides inside «مذكرة». Short topic words
    // match as WHOLE words only, never inside another word.
    fun wordAny(vararg words: String) = words.any { w ->
        Regex("(?<![\\p{L}])" + Regex.escape(w) +
            "(?![\\p{L}])").containsMatchIn(t) }
    return when {
        // Stop / refusal of work: a clear hand, never cheerful.
        t == "توقف" || t == "وقف" || t == "stop" ||
            any("لا تكمل", "اوقف", "أوقف") -> "✋"
        // Love / thanks / warmth.
        any("احبك", "أحبك", "حبيبي", "شكرا", "شكراً", "ممتن",
            "تسلم", "مشكور", "❤", "♥", "love", "thank") -> "❤️"
        // Laughter.
        any("😂", "🤣", "ههه", "ضحك", "يموت ضحك") -> "😂"
        // Sadness / tiredness: a hug, not a joke.
        any("حزين", "زعلان", "تعبان", "مقهور", "😢", "😭",
            "ابكي", "أبكي", "مللت", "ضايج") -> "🫂"
        // Anger.
        any("غاضب", "عصبي", "انقهر", "😡", "🤬") -> "🩸"
        // Question: thinking.
        t.contains("؟") || t.contains("?") ||
            listOf("ليش", "لماذا", "شنو", "شلون", "كيف", "متى",
                "وين", "هل ", "منو").any { t.startsWith(it) } -> "🤔"
        // Complaint / failure / bug: shared frustration.
        any("فشل", "خلل", "مشكلة", "مشكله", "يكذب", "يهلوس",
            "ما يشتغل", "لا يعمل", "خرب", "عطل", "خطأ") -> "😖"
        // Success / achievement.
        any("نجحت", "نجح", "اشتغل", "صار يشتغل", "مبروك",
            "فزت", "انتصار", "اكتمل", "خلصت", "🔥", "🎉") -> "🔥"
        // Greeting.
        listOf("مرحبا", "هلا", "سلام", "صباح الخير",
            "مساء الخير", "hello", "hi").any {
            t.startsWith(it) } -> "👋"
        // Agreement / approval.
        t in listOf("نعم", "تمام", "اي", "إي", "موافق", "اوك",
            "ok", "yes", "زين", "حسنا", "حسناً") ||
            any("وافق", "سماح", "نفذ", "نفّذ") -> "✅"
        // Idea / suggestion.
        any("فكرة", "فكره", "اقترح", "شنو رأيك", "ما رأيك",
            "idea") -> "💡"
        // Link shared.
        any("http://", "https://", "www.") -> "🔗"
        // Media / image / video topic.
        any("صورة", "صور", "فيديو", "مقطع", "لقطة", "سكرين") -> "👀"
        // Code / app / build work — before topic words, so
        // «تطبيق مذكرة/كرة قدم» is app work, not sport.
        any("تطبيق", "كود", "بناء", "مستودع", "github",
            "غيتهوب", "برمجة", "ملف", "لينكس", "كمبيوتر") -> "💻"
        // Music.
        any("اغنية", "أغنية", "اغاني", "موسيقى", "سبوتيفاي",
            "spotify") -> "🎵"
        // Sport.
        wordAny("مباراة", "كرة", "هدف", "ريال", "برشلونة",
            "football") || any("كرة القدم", "كرة قدم") -> "⚽"
        // Food.
        wordAny("اكل", "أكل", "جوعان", "مطعم", "قهوة") -> "🍽️"
        // Money / cost.
        wordAny("فلوس", "سعر", "كلفة", "دولار", "دينار",
            "money") -> "💰"
        // Time / schedule.
        any("باجر", "غدا", "غداً", "الساعة", "موعد", "تذكير") -> "⏳"
        // Praise / amazement.
        any("رائع", "مذهل", "عبقري", "اسطوري", "أسطوري",
            "فخم", "جميل", "حلو", "😍", "🤩") -> "😍"
        // Attachment with little/no text: seen it.
        hasAttachment -> "👀"
        // Short acknowledgement.
        t.length <= 12 -> "👍"
        // Any other order/task: on it.
        any("اجعل", "اصلح", "أصلح", "سوّي", "سوي", "اصنع",
            "ابحث", "ارسل", "أرسل", "غيّر", "غير", "اضف",
            "أضف", "احذف") -> "⚡"
        // Ordinary statement: attentive crow-black.
        else -> "🖤"
    }
}

/**
 * The full decision for one user message: a suitable emoji on
 * exactly 60% of messages, null on the other 40%.
 */
fun crow19912Decide(text: String, seq: Int,
                    hasAttachment: Boolean = false): String? =
    if (crow19912ShouldReact(seq))
        crow19912ReactionFor(text, hasAttachment) else null

/**
 * The model tool react_to_message must not break the 60% rate:
 * the automatic system above owns reactions; the tool only acts
 * when آرام explicitly asked for a reaction in this message.
 */
fun crow19912ToolReactionAllowed(userText: String): Boolean {
    val t = userText.lowercase()
    return listOf("تفاعل", "react", "حط قلب", "ضع قلب",
        "حط لايك", "ضع لايك").any { t.contains(it) }
}
