package com.thecrow.app

// Crow Agent 1.87.0 — آرام 2026-12-25: «بس شلون نخليه يشتغل
// بدون اجاوبه فقط اطلب منه اسم التطبيق وهو يسوي» + «بس لازم
// يسويه فهم واحترافي ويجيب قالب جاهز يعدله» + «كلمة كملت لا
// يجب ان تظهر» برسائل تقدم الشغل.
// Root of the e-store episode: «هسه اريد تسوي تطبيق متجر
// الكتروني احترافي» reached buildAndroidApp, a ready Flutter
// base WAS fetched, but the preflight gate demanded MaterialApp
// inside lib/main.dart itself — real Flutter apps delegate it to
// app.dart — so the whole build aborted and the SPEC plus the
// internal «[تعليمات للغراب…]» block were returned as the final
// chat reply, waiting for آرام to answer. Fixes, general:
//  1) Deterministic app-order routing at the agent door: an app
//     name alone («تطبيق متجر الكتروني» / «خرائط العراق») or any
//     creation order runs build_android_app ITSELF in the same
//     turn — fetch ready template, adapt to our identity, build,
//     self-repair, deliver — no model narration, no continuation
//     question, no waiting for an answer. Questions/mentions/
//     existing-app fixes/installs are never hijacked.
//  2) Professional understanding: the name alone expands into a
//     category spec (screens/features/data) + English search
//     keywords + Arabic identity name + repo slug.
//  3) Flutter entry gate accepts the app widget anywhere in lib/
//     (MaterialApp/CupertinoApp/GetMaterialApp/WidgetsApp/runApp),
//     and a gate failure self-recovers into the proven complete
//     template inside the same build — internal instructions and
//     the spec never leak into chat, and nothing waits on آرام.
//  4) Progress lines never say «كملت» (Crow157/Agent live label).

const val CROW187_NAME_ONLY_BUILD = true

data class Crow187Category(
    val keys: List<String>, val arabicName: String,
    val keywords: String, val slug: String,
    val screens: List<String>, val features: List<String>)

private fun c187Cat(keys: String, name: String, kw: String,
                    slug: String, screens: String,
                    features: String) = Crow187Category(
    keys.split("|"), name, kw, slug,
    screens.split("،").map { it.trim() },
    features.split("،").map { it.trim() })

// Keys are crow162Normalize()d forms (ة->ه، إ/أ/آ->ا، ى->ي).
val CROW187_CATEGORIES = listOf(
    // 1.94 (آرام live): «تطبيق تحليل صور» matched the gallery
    // category on «صور» and shipped Prism Gallery with no image
    // analysis at all. Purpose categories that contain another
    // category's word come FIRST, general for every such request.
    c187Cat("تحليل صور|تحليل الصور|تحليل صوره|التعرف على الصور|image analysis|photo analysis|image recognition",
        "تحليل الصور", "image analysis photo analyzer exif colors",
        "image-analysis",
        "تحليل صورة،الألوان،البيانات،السجل",
        "اختيار صورة من الجهاز أو الكاميرا،أبعاد وحجم ونوع الصورة،ألوان مهيمنة وسطوع وتباين،بيانات EXIF الحقيقية،تقرير قابل للنسخ والمشاركة،سجل تحليلات محفوظ"),
    c187Cat("سينما|افلام|فيلم|مسلسلات|انمي|cinema|movies|movie|films",
        "سينما الغراب", "cinema movies films streaming player",
        "cinema",
        "الرئيسية،بحث،المفضلة،المشغّل",
        "كتالوج أفلام ببوسترات،بحث وتصنيفات أنواع،تفاصيل عمل وتقييم،مشغّل فيديو حقيقي بتحكم،مفضلة محفوظة"),
    c187Cat("متجر|تسوق|ecommerce|e-commerce|store|shop",
        "متجر الغراب الإلكتروني", "ecommerce store shopping",
        "ecommerce-store",
        "الرئيسية،المنتجات،تفاصيل المنتج،السلة،الطلبات،المفضلة،حسابي",
        "عرض منتجات بتصنيفات وبحث فوري،تفاصيل منتج وسعر وخصم،سلة شراء بكميات ومجموع،إتمام طلب وحفظه،مفضلة محفوظة،حالات فارغة ونجاح مصممة"),
    c187Cat("خرائط|خريطه|maps|navigation|ملاحه",
        "خرائط الغراب", "maps navigation offline", "maps",
        "الخريطة،بحث الأماكن،المفضلة،المسارات",
        "خريطة تفاعلية وبحث أماكن،حفظ أماكن مفضلة،مسار واتجاهات،عمل دون اتصال قدر الإمكان"),
    c187Cat("ساعه ذكيه|ساعه|منبه|موقت|clock|alarm|timer",
        "ساعة الغراب الذكية", "clock alarm timer smart",
        "smart-clock",
        "الساعة،المنبهات،المؤقت،ساعة الإيقاف،الإعدادات",
        "ساعة حية بتاريخ،منبهات متعددة محفوظة،مؤقت عد تنازلي،ساعة إيقاف بلفات،تنبيه عند الانتهاء"),
    c187Cat("ملاحظات|مذكره|مذكرات|مفكره|دفتر|خواطر|يوميات|notes|diary|notebook|journal",
        "ملاحظات الغراب", "notes diary", "notes",
        "ملاحظاتي،إضافة ملاحظة،البحث،المفضلة",
        "إضافة وتعديل وحذف ملاحظة،بحث فوري،تثبيت ومفضلة،حفظ محلي يبقى بعد الإغلاق"),
    c187Cat("دردشه|محادثه|chat|messenger",
        "دردشة الغراب", "chat messenger", "chat",
        "المحادثات،محادثة،جهات الاتصال،الإعدادات",
        "قائمة محادثات،رسائل محفوظة،بحث،حالة اتصال صادقة"),
    c187Cat("لياقه|تمارين|رياضه|fitness|workout",
        "لياقة الغراب", "fitness workout tracker", "fitness",
        "اليوم،التمارين،التقدم،الإعدادات",
        "خطة تمارين يومية،تسجيل جلسة،إحصائيات تقدم محفوظة،تذكير"),
    c187Cat("وصفات|طبخ|recipes|cooking",
        "وصفات الغراب", "recipes cooking", "recipes",
        "الوصفات،تفاصيل الوصفة،المفضلة،قائمة التسوق",
        "وصفات بمكونات وخطوات،بحث وتصنيفات،مفضلة،قائمة تسوق محفوظة"),
    c187Cat("مصاريف|مصروفات|ميزانيه|expense|budget|محفظه|wallet",
        "محفظة الغراب", "expense tracker budget wallet", "wallet",
        "الرئيسية،المعاملات،الإحصائيات،الإعدادات",
        "تسجيل دخل ومصروف بتصنيف،مجموع ورصيد،إحصائيات شهرية،حفظ محلي"),
    c187Cat("تعليم|دراسه|دروس|education|learning|courses",
        "تعليم الغراب", "education learning courses", "education",
        "الدروس،تفاصيل الدرس،تقدمي،الاختبارات",
        "دروس مرتبة بمستويات،تتبع تقدم محفوظ،اختبار قصير بنتيجة،بحث"),
    c187Cat("صحه|ادويه|health|medicine",
        "صحة الغراب", "health tracker medicine reminder", "health",
        "اليوم،الأدوية،القياسات،التقارير",
        "تذكير أدوية بمواعيد،تسجيل قياسات،تقرير محفوظ،تنبيهات"),
    c187Cat("موسيقي|اغاني|music|player",
        "موسيقى الغراب", "music player", "music",
        "المكتبة،المشغل،قوائم التشغيل،المفضلة",
        "تشغيل وإيقاف وتقديم،قوائم تشغيل محفوظة،بحث،مفضلة"),
    c187Cat("احلام|حلم|تفسير الاحلام|dream|dreams",
        "أحلام الغراب", "dream interpretation journal diary",
        "dreams",
        "حلم الليلة،تفسير الحلم،مذكرة الأحلام،الرموز،الإعدادات",
        "كتابة الحلم وحفظه،تفسير بالرموز والمعاني،بحث في الأحلام السابقة،مفضلة محفوظة،حالات فارغة مصممة"),
    c187Cat("صور|معرض|gallery|photo",
        "معرض الغراب", "photo gallery", "gallery",
        "الصور،الألبومات،المفضلة",
        "عرض صور بشبكة،عارض ملء الشاشة،ألبومات ومفضلة محفوظة"),
    c187Cat("اخبار|news",
        "أخبار الغراب", "news reader", "news",
        "آخر الأخبار،التصنيفات،المحفوظة",
        "عناوين بصور،قراءة داخل التطبيق،تصنيفات،حفظ مقال"),
    c187Cat("مهام|todo|قائمه مهام",
        "مهام الغراب", "todo task list", "tasks",
        "مهامي،إضافة مهمة،المنجزة،الإحصائيات",
        "إضافة مهمة بأولوية وموعد،إنجاز وحذف،بحث وفلترة،حفظ محلي"),
    c187Cat("طقس|weather",
        "طقس الغراب", "weather forecast", "weather",
        "اليوم،الأيام القادمة،المدن",
        "حرارة وحالة حالية،توقعات أيام،مدن محفوظة،تحديث صادق عند التعذر"),
    c187Cat("مواقيت|صلاه|اذان|prayer",
        "مواقيت الغراب", "prayer times azan", "prayer-times",
        "مواقيت اليوم،الأذكار،الإعدادات",
        "مواقيت صلاة بعد تنازلي،تنبيه أذان،أذكار،مدينة محفوظة"),
    c187Cat("قران|quran",
        "قرآن الغراب", "quran reader", "quran",
        "السور،القراءة،العلامات،البحث",
        "قائمة سور،قراءة بخط واضح،علامة آخر موضع محفوظة،بحث"),
    c187Cat("حاسبه|calculator",
        "حاسبة الغراب", "calculator", "calculator",
        "الحاسبة،السجل",
        "عمليات كاملة ونسبة وعشرية،سجل محفوظ،معالجة قسمة على صفر"),
    c187Cat("ترجمه|translator",
        "ترجمة الغراب", "translator dictionary", "translator",
        "الترجمة،السجل،المفضلة",
        "ترجمة فورية باتجاهين،سجل ومفضلة محفوظة،نسخ النتيجة"),
    c187Cat("ماسح|سكانر|scanner|pdf",
        "ماسح الغراب", "document scanner pdf", "scanner",
        "المسح،مستنداتي،الإعدادات",
        "مسح مستند وحفظه،قائمة مستندات،مشاركة وحذف"),
    c187Cat("كلمات سر|password",
        "خزنة الغراب", "password manager vault", "password-vault",
        "الخزنة،إضافة حساب،البحث",
        "حفظ حسابات مشفراً محلياً،بحث،نسخ بضغطة،قفل"),
    c187Cat("تقويم|calendar|مواعيد",
        "تقويم الغراب", "calendar appointments", "calendar",
        "التقويم،مواعيدي،إضافة موعد",
        "تقويم شهري،مواعيد محفوظة بتذكير،بحث"),
    c187Cat("رسم|drawing|paint",
        "رسم الغراب", "drawing paint canvas", "drawing",
        "لوحة الرسم،رسوماتي",
        "رسم بألوان وسماكات،تراجع ومسح،حفظ رسمة"),
    c187Cat("عقارات|real estate|شقق",
        "عقارات الغراب", "real estate listings", "real-estate",
        "العقارات،تفاصيل العقار،المفضلة،بحث",
        "قوائم عقارات بسعر ومدينة،فلترة وبحث،مفضلة محفوظة"),
    c187Cat("وظائف|jobs|توظيف",
        "وظائف الغراب", "jobs listings", "jobs",
        "الوظائف،تفاصيل الوظيفة،المحفوظة",
        "وظائف بتصنيفات وبحث،حفظ وظيفة،تقديم واضح"),
    c187Cat("سفر|رحلات|travel|حجوزات",
        "سفر الغراب", "travel booking trips", "travel",
        "الوجهات،رحلاتي،الحجوزات",
        "وجهات ورحلات،حجز محفوظ،بحث وفلترة"),
    c187Cat("توصيل|مطعم|طعام|delivery|restaurant|food",
        "توصيل الغراب", "food delivery restaurant", "food-delivery",
        "المطاعم،القائمة،السلة،طلباتي",
        "مطاعم وقوائم بأسعار،سلة وطلب محفوظ،تتبع حالة الطلب"),
    c187Cat("اطفال|kids|children",
        "أطفال الغراب", "kids learning games", "kids",
        "العب وتعلم،القصص،تقدمي",
        "أنشطة تعليمية آمنة،قصص،نجوم تقدم محفوظة"),
    c187Cat("لعبه|game",
        "لعبة الغراب", "android game", "game",
        "العب،النقاط،الإعدادات",
        "لعب حقيقي بنقاط،أعلى نتيجة محفوظة،مستويات"),
    c187Cat("فيديو|video",
        "فيديو الغراب", "video player", "video",
        "المكتبة،المشغل،المفضلة",
        "تشغيل فيديو بتحكم كامل،قائمة ومفضلة محفوظة"))

fun crow187Category(text: String): Crow187Category? {
    val t = crow162Normalize(text)
    return CROW187_CATEGORIES.firstOrNull { cat ->
        cat.keys.any { rawKey ->
            val k = crow162Normalize(rawKey)
            if (k.all { it.code < 128 })
                Regex("\\b" + Regex.escape(k) + "\\b")
                    .containsMatchIn(t)
            else t.contains(k)
        }
    }
}

private fun c187Has(t: String, vararg p: String) =
    p.any { t.contains(it) }

/** App order by name alone or creation order — never a question,
 *  mention, discussion, install, or existing-app fix. Pure. */
fun crow187IsAppOrder(text: String,
                      recentContext: String = ""): Boolean {
    val raw = text.trim()
    if (raw.isBlank() || raw.length > 2000) return false
    val t = crow162Normalize(raw)
    // 1.99.66 (آرام live): a connector order or a
    // messaging order is NEVER an app-build order —
    // «افتح تطبيق تلجرام» opens Telegram, «قم بمراسلة
    // maAr» / «راسل @ro_gy» messages the person. These
    // outrank every build reading, context included.
    if (crow19963MessagingIntent(raw)) return false
    if (crow19957UseOrder(raw) != null) return false
    // 1.99.23: negation/cancel («انسى التطبيق لا تصنع») is
    // NEVER a build order — mention alone executes nothing.
    if (crow19923IsNegationOrCancel(raw)) return false
    // 1.99.49: mentioning/questioning the guardian is
    // talk, never a build order or a plan.
    if (crow19949IsGuardianMention(raw)) return false
    // Operating on / judging an existing app is never a
    // build order, however short: «اخرج من التطبيق»,
    // «اغلق/احذف/شغل التطبيق», «الغي غيتهوب» are operations
    // on what exists; «التطبيق فاشل» / «هذا تطبيق حلو» are
    // complaint/praise. A creation verb still builds
    // («سوي تطبيق حلو»), and a bare category still builds.
    run {
        val toks = t.split(Regex("\\s+"))
            .map { it.trim('،', '.', '؟', '?', ':', '؛') }
        val creation187 = toks.any { it in setOf("سوي",
            "اصنع", "ابني", "انشئ", "انشي", "صمم", "برمج",
            "جهز", "اعمل", "طور", "create", "build", "make",
            "develop") } || c187Has(t, "قم بصنع", "قوم بصنع")
        val operation187 = toks.any { it in setOf("اخرج",
            "اطلع", "اغلق", "اقفل", "احذف", "شغل", "افتح",
            "وقف", "اوقف", "طفي", "اشغل", "close", "exit", "delete",
            "uninstall", "open", "launch") } &&
            (c187Has(t, "تطبيق", "ابلكيشن", "برنامج") ||
                crow187Category(raw) != null)
        val cancelGithub187 = c187Has(t, "غيتهوب",
            "قيتهوب", "جيت هب", "github") &&
            toks.any { it in setOf("الغي", "الغاء", "افصل",
                "احذف", "اقطع", "cancel", "disconnect",
                "unlink", "remove") }
        if (operation187 || cancelGithub187) return false
        val judgement187 = c187Has(t, "التطبيق فاشل",
            "تطبيق فاشل", "التطبيق خايس", "التطبيق حلو",
            "هذا تطبيق حلو", "هاي تطبيق حلو", "تطبيق حلو",
            "التطبيق زين", "التطبيق رائع", "التطبيق تعبان",
            "التطبيق بطيء", "التطبيق يعلق",
            "app is bad", "app is great", "app is nice")
        if (judgement187 && !creation187) return false
    }
    // 1.99.23: talking ABOUT an app already made («التطبيق
    // اللي سويته امس») is mention, never a new build order.
    if (c187Has(t, "سويته", "بنيته", "صنعته", "اللي سويت",
            "الي سويت", "اللي بنيت", "الي بنيت", "امس",
            "قبل شويه سويت", "سويته قبل")) return false
    if (crow162IsExistingAppFix(raw)) return false
    // 1.99.55: conversational mention («أحب السينما»,
    // «باجر نروح سينما») is talk, never a build.
    if (crow19955IsConversationalMention(raw) &&
        !c187Has(t, "سوي", "اصنع", "ابني", "انشئ", "انشي",
            "صمم", "برمج", "create", "build", "make"))
        return false
    // Questions / discussion are talk — but only when no
    // explicit creation order stands in the message. «عندي
    // فكرة: سوّي تطبيق موسيقى» and «سوّي تطبيق يجيب أخبار
    // شنو صار» are orders; a later question word must not
    // veto them (1.99.55 audit root).
    if (listOf("شلون", "كيف", "شنو", "ليش", "هل", "متى",
            "وين", "منو", "how", "what", "why").any {
            t.startsWith(it) }) return false
    val imperative187 = c187Has(t, "سوي", "اصنع", "ابني",
        "انشئ", "انشي", "صمم", "برمج", "جهز", "قم بصنع",
        "قوم بصنع", "create", "build", "make", "develop")
    if (!imperative187 && c187Has(t, "؟", "شنو", "شلون",
            "ليش", "هل ", "كيف", "متى", "وين", "كم سعر",
            "منو", "رايك", "اقترح", "فكره تطبيق", "لو سوينا",
            "اذا سوينا", "اشرح", "عرفني", "قارن", "الفرق",
            "عندي", "هذا التطبيق", "هاي ", "كان ", "صار ",
            "ما هو", "ماهي", "شنهي"))
        return false
    if (raw.contains('?') && !c187Has(t, "سوي", "اصنع",
            "ابني", "انشئ", "انشي")) return false
    // 1.96 (آرام live): «قم بصنع تطبيق أحلام فخم» matched NO
    // verb («بصنع» is not «اصنع») and fell to clarifying
    // questions. Every form of the creation-verb class counts.
    // 1.99.55: token-aware verbs — «مطور»/«نفذت»/«تسويق»
    // contain verb substrings but order nothing.
    val tokens187 = t.split(Regex("\\s+"))
        .map { it.trim('،', '.', '؟', '?', ':', '؛') }
    fun tok187(vararg vs: String) = vs.any { v ->
        tokens187.any { it == v || it.startsWith(v + "لي") ||
            it == v + "لنا" } }
    val verb = tok187("سوي", "اصنع", "انشئ", "انشي", "ابني",
        "صمم", "برمج", "جهز", "اعمل", "طور", "اخترع", "نفذ",
        "اريد", "ابي", "بدي", "عايز", "ابغي", "احتاج") ||
        c187Has(t, "صنع تطبيق", "قم بصنع", "قوم بصنع",
            "قم ببناء", "قم بانشاء", "قم بإنشاء", "ابدأ ببناء",
            "ابدا ببناء", "خلينا نسوي", "يلا نسوي", "انشاء تطبيق",
            "create", "build", "make", "develop", "design")
    // Installing an existing app is its own path, not a build.
    if (c187Has(t, "ثبت", "نزل", "حمل") && !c187Has(t,
            "صنع", "سوي", "ابني", "نشئ", "صمم",
            "برمج", "create", "build")) return false
    val appNoun = c187Has(t, "تطبيق", "ابلكيشن", "برنامج",
        "مشروع") || Regex("\\b(app|application|apk)\\b")
        .containsMatchIn(t)
    val cat = crow187Category(raw) != null
    if (verb && (appNoun || cat)) return true
    // Name alone: a short noun phrase naming the app/category.
    // 1.99.59 (CI run 51906117347 root): a statement or an
    // unrelated action that merely CONTAINS an app/category
    // word is talk, never a build — «اني مطور تطبيقات» is a
    // profession, «انشر منشور جديد بصورة الغروب» is a post
    // order inside a connector, neither builds an app.
    val words = t.split(Regex("\\s+")).filter { it.isNotBlank() }
    val statementOrAction187 = words.any { w ->
        w in setOf("اني", "انا", "احنا", "هو", "هي", "مطور",
            "مهندس", "مبرمج", "انشر", "نشر", "ارسل", "ابعت",
            "افتح", "استعمل", "استخدم", "احب", "اروح", "نروح",
            "باجر", "عندي", "عندك", "اشتري", "ابيع", "العب",
            "اتفرج", "اشاهد", "اسمع", "اقرا", "اكتب", "صور",
            "post", "publish", "send", "open", "use", "i",
            "my", "developer", "engineer") }
    if (!statementOrAction187 &&
        words.size in 1..7 && raw.length <= 70 &&
        (appNoun || cat)) return true
    // A bare name answering an app-name question in
    // context. 1.99.66 root: ANY short message after plan
    // context («قم بمراسلة maAr» after Velora messages)
    // counted as a bare app name and opened a build plan.
    // Now: the context must actually ask the app name AND
    // the message must be a plain noun phrase — no action
    // verb of any kind.
    if (words.size in 1..4 && raw.length <= 50 &&
        t !in listOf("لا", "ما اعرف", "ما ادري", "مو", "اي",
            "نعم", "تمام", "اوكي", "ok", "yes", "no") &&
        crow162Normalize(recentContext).contains("اسم التطبيق") &&
        words.none { w -> w in setOf("قم", "راسل", "مراسلة",
            "مراسله", "افتح", "استعمل", "استخدم", "شغل",
            "ادخل", "ارسل", "ابعت", "كلم", "حادث", "اخرج",
            "توقف", "انشر", "اكتب", "ابحث", "شوف", "اعرض") } &&
        !crow162RecentShowsBuiltApp(recentContext)) return true
    // «يلا نفذ» referring back to an unbuilt app request.
    return crow162IsNewAppRequest(raw, recentContext)
}

/** Explicit app name آرام gave (Arabic or Latin), else "". Pure. */
fun crow187ExplicitName(text: String): String {
    val latin = crow148RequestedRepoName(text)
    val m = Regex("(?:اسمه|اسمها|باسم|يسمى|يدعى|اسم التطبيق)" +
        "\\s*[:：]?\\s*([^\\s،.؟?]+(?:\\s+[^\\s،.؟?]+){0,2})")
        .find(text)
    val arabic = m?.groupValues?.get(1)?.trim()
        ?.replace(Regex("\\s+(احترافي|فخم|جديد|حلو|زين)$"), "")
        ?.trim().orEmpty()
    return when {
        arabic.isNotBlank() && arabic.any { it.code > 127 } ->
            arabic
        latin.isNotBlank() -> latin
        else -> ""
    }
}

data class Crow187Understanding(
    val appName: String, val feature: String,
    val repoName: String, val searchKeywords: String,
    val category: String)

/** Understand the name alone professionally: identity name,
 *  category spec (screens/features), English ready-search
 *  keywords and a repo slug. Pure. */
fun crow187Understand(text: String, recentContext: String = "",
                      nowMs: Long = System.currentTimeMillis()):
    Crow187Understanding {
    // 1.99.47 (آرام live): a NEW app order starts its own
    // goal alone — old pinned-plan context (Velora Studio)
    // must never contaminate or be judged for the new app.
    // «ابني تطبيق مفكرة احترافية وفخمة» matched no category
    // (مفكرة was not a notes key), fell back to recent
    // context + Velora Studio, and the purpose gate then
    // rejected the OLD generic app. Creation order = text
    // only; context only for a bare name answering a question.
    val creationOrder = listOf("ابني", "ابن ", "اصنع", "صنع",
        "سوي", "انشئ", "انشي", "صمم", "برمج", "جهز", "اعمل",
        "قم ب", "طور", "create", "build", "make")
        .any { crow162Normalize(text).contains(it) }
    // 1.99.55: cancelled clause never contaminates the new
    // goal/category («انسى السينما، سوّي مذكرة»).
    val positive187 = crow19955PositiveSegment(text)
    val source = if (creationOrder ||
        crow162NewAppScore(text) > 0 ||
        crow187Category(text) != null) positive187
        else (recentContext.trim() + "\n" + text.trim())
            .takeLast(600)
    val cat = crow187Category(source)
    val explicit = crow187ExplicitName(source)
    val derived = crow162Normalize(source)
        .replace(Regex("هسه|اريد|ريد|سوي|اصنع|انشئ|انشي|ابني|" +
            "صمم|برمج|جهز|اعمل|تطبيق|ابلكيشن|احترافي|فخم|جديد|لي|لنا"),
            " ")
        .replace(Regex("\\s+"), " ").trim()
    // 1.93: luxurious English brand name, never the agent's name
    // (آرام's quality order); his explicit name always wins.
    val appName = explicit.ifBlank {
        cat?.let { crow193BrandName(it.slug) }
            ?: "Velora Studio" }
    val keywords = cat?.keywords
        ?: crow162SuggestKeywords(source)
            .ifBlank { "android app" }
    // 1.92: deterministic repo name, NO timestamp suffix — the
    // suffix made every retry invent a new repo for the same app
    // (four e-store repos in آرام's screenshot).
    val repo = crow148RequestedRepoName(source).ifBlank {
        crow192CanonicalRepo(appName, source, keywords) }
    val screens = cat?.screens ?: listOf("الرئيسية",
        "التفاصيل", "البحث", "المفضلة", "الإعدادات")
    val features = cat?.features ?: listOf(
        "وظيفة التطبيق الأساسية كاملة من اسمه وغرضه",
        "بحث وفلترة", "حفظ محلي يبقى بعد الإغلاق",
        "حالات فارغة وتحميل وخطأ ونجاح مصممة")
    val feature = buildString {
        append(source.trim().take(400))
        append("\nفهم احترافي من الاسم وحده — التطبيق: ")
        append(appName)
        append("\nالشاشات: ").append(screens.joinToString("، "))
        append("\nالوظائف: ").append(features.joinToString("، "))
        append("\nقالب جاهز مفتوح المصدر أولاً يُعدَّل بهويتنا " +
            "العربية الفخمة (اسم إنجليزي فخم دون اسم الوكيل، أيقونة/حزمة/RTL) دون تخريب " +
            "وظائفه الشغالة، رخصته ومصدره ظاهران، كل زر مربوط " +
            "بفعل حقيقي، بناء وإصلاح ذاتي حتى يخضرّ وتسليم APK " +
            "دون سؤال استمرار ودون انتظار جواب.")
    }
    return Crow187Understanding(appName, feature, repo, keywords,
        cat?.slug ?: "general")
}

fun crow187BuildArgs(text: String, recentContext: String = "",
                     nowMs: Long = System.currentTimeMillis()):
    Crow186BuildArgs {
    val u = crow187Understand(text, recentContext, nowMs)
    return Crow186BuildArgs(u.appName, u.feature, u.repoName,
        u.searchKeywords)
}

/** Flutter entry is valid wherever the app widget lives in lib/
 *  (main.dart commonly delegates to app.dart). Pure. */
fun crow187FlutterEntryOk(files: Map<String, String>): Boolean =
    files.filterKeys { it.endsWith(".dart") }.values.any { src ->
        listOf("MaterialApp", "CupertinoApp", "GetMaterialApp",
            "WidgetsApp", "runApp").any { src.contains(it) }
    }

/** Internal instruction blocks never reach آرام's chat. Pure. */
fun crow187CleanResult(text: String): String =
    crow193CleanAgentText(text)
    .replace(Regex("(?s)\\[تعليمات[^\\]]*\\]"), "")
    .replace(Regex("(?s)\\[تعليمات للغراب:.*?\\]"), "")
    .replace(Regex("\n{3,}"), "\n\n").trim()

/** Every file-name range in a message (name.ext and paths),
 *  so Crow's file names render green. Pure. */
fun crow187FileNameRanges(text: String): List<IntRange> {
    val ext = "kt|kts|java|dart|py|js|ts|tsx|jsx|html|css|" +
        "json|xml|yml|yaml|gradle|properties|md|txt|zip|apk|" +
        "aab|png|jpg|jpeg|gif|webp|mp4|mp3|wav|pdf|docx|xlsx|" +
        "csv|sh|bat|jar|toml|lock|gitignore|env|svg|ico"
    val re = Regex("(?<![\\w.-])((?:[\\w.-]+/)*[\\w.-]+\\." +
        "(?:" + ext + "))(?![\\w])", RegexOption.IGNORE_CASE)
    return re.findAll(text).map { it.range }.toList()
}

fun crow187PromptNote(): String =
    "\nاسم التطبيق وحده أمر كامل 1.87 من آرام («فقط اطلب منه " +
    "اسم التطبيق وهو يسوي»): إن طلب تطبيقاً باسمه فقط أو بأي " +
    "صياغة إنشاء، النظام يشغّل build_android_app بنفسه فوراً " +
    "بنفس الدور — يفهمه احترافياً (شاشات ووظائف من فئته)، " +
    "يجلب قالباً جاهزاً مرخّصاً ويعدّله بهويتنا العربية " +
    "الفخمة، يبني ويصلح ذاتياً حتى يخضرّ ويسلّم APK، دون " +
    "سؤال استمرار ودون انتظار جواب ودون عرض مواصفة أو " +
    "تعليمات داخلية بالمحادثة. رسائل تقدم الشغل بلا كلمة " +
    "«كملت» أبداً، واسم أي ملف تكتبه يظهر أخضر تلقائياً.\n"
