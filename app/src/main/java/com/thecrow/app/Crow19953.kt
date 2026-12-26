package com.thecrow.app

// Crow Agent 1.99.53 — آرام: «صلح المنظومة بالكامل كافي
// ترقيع». System audit root: the purpose/luxury gates were
// strict, but the ONLY proven category template was cinema.
// Every other category (music, store, maps, weather, …) fell
// into the generic workspace/tasks template, the gate
// rejected it, and the build returned an instruction telling
// the MODEL to write real code via app_build_custom — a
// deadlock loop (Echo Music rejected, plan 0/5, rebuilds).
// Fix, systemic: ONE category engine generating a real,
// functional, luxurious app for EVERY category slug —
// catalog, search, chips, detail, favourites, distinct
// screens, and a genuine category core (MediaPlayer playlist,
// cart+checkout, weather fetch, prayer countdown, vault
// cipher, drawing canvas, game, maps canvas, translator,
// scanner, gallery…). The gate now REPAIRS into this engine
// deterministically and never returns a dead-end instruction
// to the model or the user.

const val CROW19953_BATCH = true

/** Seed catalog per category: title|category|value|detail.
 *  Real starter content the user can extend, never lorem. */
fun crow19953Seeds(slug: String): List<String> = when (slug) {
    "music" -> listOf(
        "ليالي بغداد|شرقي|3:45|عود وقانون بإيقاع هادئ",
        "نبض المدينة|بوب|3:12|إيقاع سريع وطاقة عالية",
        "مطر على النافذة|هادئ|4:02|بيانو ناعم لليل طويل",
        "طريق السفر|روك|3:38|غيتار وكلمات عن الرحلة",
        "قمر الشتاء|كلاسيك|5:10|وتريات دافئة",
        "رقصة النجوم|إلكتروني|3:27|نبض إلكتروني راقص")
    "ecommerce-store" -> listOf(
        "سماعات لاسلكية فاخرة|إلكترونيات|149|عزل ضوضاء وبطارية 40 ساعة",
        "ساعة ذكية رياضية|إلكترونيات|229|نبض ونوم وGPS",
        "حقيبة جلدية أنيقة|أزياء|189|جلد طبيعي وخياطة يدوية",
        "عطر شرقي فخم|جمال|119|عود وعنبر يدوم يوماً كاملاً",
        "حذاء رياضي خفيف|أزياء|139|نعل مرن للجري اليومي",
        "مصباح مكتب ذكي|المنزل|79|إضاءة دافئة وتحكم باللمس")
    "food-delivery" -> listOf(
        "برغر لحم فاخر|رئيسي|18|لحم مشوي وجبن ذائب",
        "بيتزا نابوليتانا|رئيسي|22|عجينة حجرية وريحان طازج",
        "سلطة سيزر|مقبلات|12|دجاج مشوي وصوص خاص",
        "تشيز كيك التوت|حلويات|9|قاعدة بسكويت وتوت بري",
        "عصير برتقال طازج|مشروبات|6|يعصر عند الطلب",
        "باستا ألفريدو|رئيسي|20|كريمة وفطر وبارميزان")
    "notes", "dreams" -> listOf(
        "فكرة الصباح|أفكار|اليوم|اكتبها قبل أن تطير",
        "قائمة الأسبوع|تنظيم|الأسبوع|أهم ثلاث مهام أولاً",
        "حلم الطيران|رموز|ليلاً|فوق مدينة مضيئة",
        "باب ذهبي|رموز|ليلاً|يُفتح على نور هادئ",
        "ملاحظة سفر|سفر|قريباً|أماكن تستحق الزيارة",
        "وصفة جدتي|عائلة|دائماً|مقادير لا تُنسى")
    "tasks" -> listOf(
        "إنهاء التقرير|عمل|اليوم|قبل نهاية الدوام",
        "تمرين صباحي|صحة|يومياً|ثلاثون دقيقة مشي",
        "قراءة فصل|تعلم|الأسبوع|من كتابك الحالي",
        "ترتيب المكتب|منزل|اليوم|عشر دقائق فقط",
        "اتصال بالعائلة|عائلة|اليوم|مكالمة قصيرة دافئة",
        "خطة الشهر|أهداف|شهرياً|ثلاثة أهداف واضحة")
    "fitness" -> listOf(
        "ضغط صدر|قوة|3×12|راحة دقيقة بين الجولات",
        "قرفصاء|أرجل|4×10|ظهر مستقيم ونزول كامل",
        "جري خفيف|كارديو|20 دقيقة|إيقاع مريح ثابت",
        "بلانك|بطن|3×45 ثانية|جسم مشدود كلوح",
        "عقلة|ظهر|3×8|قبضة واسعة",
        "إطالة كاملة|مرونة|10 دقائق|تنفس عميق بطيء")
    "recipes" -> listOf(
        "دولمة عراقية|رئيسي|90 دقيقة|ورق عنب وخضار محشوة",
        "تشريب لحم|رئيسي|60 دقيقة|خبز منقوع بمرق غني",
        "كليجة تمر|حلويات|45 دقيقة|عجينة هشة وحشوة تمر",
        "سلطة تبولة|مقبلات|20 دقيقة|بقدونس وبرغل وليمون",
        "شوربة عدس|مقبلات|35 دقيقة|دافئة بكمون وليمون",
        "بقلاوة فستق|حلويات|50 دقيقة|طبقات رقيقة وقطر")
    "wallet" -> listOf(
        "راتب الشهر|دخل|1200|يُسجل أول الشهر",
        "إيجار السكن|سكن|-450|ثابت شهرياً",
        "تسوق الأسبوع|طعام|-120|قائمة قبل الشراء",
        "اشتراكات|خدمات|-25|راجعها كل شهر",
        "ادخار الطوارئ|ادخار|-100|عشرة بالمئة أولاً",
        "هدية عائلية|عائلة|-40|مناسبة قريبة")
    "education" -> listOf(
        "أساسيات الرياضيات|رياضيات|مستوى 1|كسور ونسب مئوية",
        "قواعد الإنجليزية|لغات|مستوى 1|أزمنة بسيطة بأمثلة",
        "مقدمة البرمجة|تقنية|مستوى 1|متغيرات وشروط وحلقات",
        "تاريخ العراق|تاريخ|مستوى 2|حضارات وادي الرافدين",
        "فيزياء الحركة|علوم|مستوى 2|سرعة وتسارع وقوى",
        "كتابة إبداعية|أدب|مستوى 1|ابدأ بمشهد واحد")
    "health" -> listOf(
        "فيتامين د|أدوية|صباحاً|مع الفطور",
        "قياس الضغط|قياسات|مساءً|سجّل القراءة هنا",
        "شرب الماء|عادات|يومياً|ثمانية أكواب",
        "نوم مبكر|عادات|ليلاً|سبع ساعات على الأقل",
        "فحص السكر|قياسات|أسبوعياً|على الريق",
        "مشي بعد العشاء|نشاط|يومياً|عشرون دقيقة")
    "news" -> listOf(
        "الاقتصاد اليوم|اقتصاد|قبل ساعة|أسواق وعملات باختصار",
        "كرة القدم|رياضة|قبل ساعتين|نتائج وانتقالات",
        "تقنية جديدة|تقنية|اليوم|ذكاء اصطناعي وهواتف",
        "طقس الأسبوع|طقس|اليوم|حرارة وأمطار متوقعة",
        "ثقافة وفن|ثقافة|أمس|معارض وكتب جديدة",
        "صحة وغذاء|صحة|أمس|نصائح موثوقة بسيطة")
    "quran" -> listOf(
        "الفاتحة|مكية|7 آيات|أم الكتاب",
        "البقرة|مدنية|286 آية|أطول سورة",
        "الكهف|مكية|110 آيات|نور ما بين الجمعتين",
        "يس|مكية|83 آية|قلب القرآن",
        "الملك|مكية|30 آية|شفيعة صاحبها",
        "الإخلاص|مكية|4 آيات|تعدل ثلث القرآن")
    "calendar" -> listOf(
        "اجتماع فريق|عمل|غداً 10:00|مراجعة أسبوعية",
        "موعد طبيب|صحة|الخميس|احمل التحاليل",
        "عيد ميلاد|عائلة|قريباً|هدية وكعكة",
        "تسليم مشروع|عمل|نهاية الشهر|نسخة نهائية",
        "سفر قصير|سفر|العطلة|حجز وتجهيز",
        "درس أسبوعي|تعلم|كل سبت|ساعة مركزة")
    "real-estate" -> listOf(
        "شقة المنصور|شقق|85000|3 غرف وإطلالة نهرية",
        "بيت الجادرية|بيوت|240000|حديقة وموقفان",
        "شقة زيونة|شقق|62000|قرب الخدمات والمدارس",
        "فيلا الحارثية|فلل|480000|مسبح وحديقة واسعة",
        "محل الكرادة|تجاري|130000|شارع رئيسي حيوي",
        "شقة الأعظمية|شقق|54000|طابق هادئ مشمس")
    "jobs" -> listOf(
        "مطور أندرويد|تقنية|عن بُعد|Kotlin وCompose",
        "مصمم واجهات|تصميم|بغداد|Figma وذوق عربي",
        "محاسب|مالية|بغداد|خبرة ثلاث سنوات",
        "مدير مبيعات|مبيعات|البصرة|فريق من خمسة",
        "كاتب محتوى|إعلام|عن بُعد|عربي وإنجليزي",
        "مهندس شبكات|تقنية|أربيل|شهادات معتمدة")
    "travel" -> listOf(
        "إسطنبول|مدن|5 أيام|بازارات وبوسفور",
        "دبي|مدن|4 أيام|أبراج وتسوق وشاطئ",
        "القاهرة|تاريخ|6 أيام|أهرامات ومتاحف",
        "بيروت|مدن|3 أيام|كورنيش ومطاعم",
        "أربيل|طبيعة|3 أيام|جبال وهواء نقي",
        "البصرة|مدن|يومان|شط العرب ونخيل")
    "kids" -> listOf(
        "حروف وأصوات|تعلم|مستوى 1|اسمع وكرر واربح نجمة",
        "أرقام مرحة|تعلم|مستوى 1|عدّ النجوم والبالونات",
        "قصة الأرنب|قصص|قبل النوم|حكاية قصيرة دافئة",
        "ألوان الطبيعة|فن|مستوى 1|لوّن الشمس والبحر",
        "أشكال حولنا|تعلم|مستوى 2|دائرة ومربع ومثلث",
        "أغنية الحروف|موسيقى|مستوى 1|غنِّ معنا")
    "gallery" -> listOf(
        "غروب دجلة|طبيعة|اليوم|ألوان ذهبية على الماء",
        "أزقة قديمة|مدينة|أمس|حجر وضوء وظل",
        "قمر الشتاء|سماء|ليلاً|سماء صافية باردة",
        "سوق شعبي|مدينة|الأسبوع|ألوان وحركة",
        "نخيل الجنوب|طبيعة|الأسبوع|خضرة لا تنتهي",
        "مطر المدينة|مدينة|اليوم|انعكاسات على الأسفلت")
    "chat" -> listOf(
        "العائلة|مجموعة|الآن|أهلاً بالجميع",
        "فريق العمل|عمل|قبل ساعة|اجتماعنا غداً",
        "صديق قديم|خاص|أمس|اشتقت لك",
        "نادي القراءة|مجموعة|أمس|كتاب هذا الأسبوع",
        "الجيران|مجموعة|الأسبوع|تنبيه صيانة",
        "الدراسة|عمل|الأسبوع|ملخص المحاضرة")
    "maps" -> listOf(
        "بغداد — الكرادة|مدينة|33.3|قلب التسوق والمطاعم",
        "البصرة — الكورنيش|مدينة|30.5|شط العرب والنخيل",
        "أربيل — القلعة|معلم|36.2|أقدم قلعة مأهولة",
        "النجف — المدينة القديمة|معلم|32.0|أزقة وأسواق تراثية",
        "الموصل — الحدباء|معلم|36.3|رمز المدينة التاريخي",
        "كربلاء — المركز|مدينة|32.6|قلب المدينة النابض")
    "weather" -> listOf(
        "بغداد|اليوم|42°|مشمس وحار",
        "البصرة|اليوم|45°|رطوبة عالية",
        "أربيل|اليوم|36°|نسيم جبلي لطيف",
        "الموصل|اليوم|38°|صافٍ غالباً",
        "النجف|اليوم|41°|شمس قوية ظهراً",
        "كربلاء|اليوم|40°|غبار خفيف مساءً")
    "prayer-times" -> listOf(
        "الفجر|صلاة|04:30|بداية اليوم بنور",
        "الشروق|صلاة|05:55|وقت الأذكار",
        "الظهر|صلاة|12:15|منتصف النهار",
        "العصر|صلاة|15:40|بعد العصر أذكار المساء",
        "المغرب|صلاة|18:35|غروب الشمس",
        "العشاء|صلاة|20:00|خاتمة اليوم")
    "translator" -> listOf(
        "مرحباً|تحية|Hello|أشهر تحية",
        "شكراً|تحية|Thank you|امتنان صادق",
        "صباح الخير|تحية|Good morning|بداية يوم جميلة",
        "إلى اللقاء|تحية|Goodbye|وداع لطيف",
        "من فضلك|طلب|Please|طلب بأدب",
        "أحبك|مشاعر|I love you|أصدق كلمة")
    "scanner" -> listOf(
        "هوية شخصية|وثائق|PDF|نسخة واضحة محفوظة",
        "عقد عمل|وثائق|PDF|موقّع ومؤرشف",
        "فاتورة كهرباء|فواتير|PDF|شهر الحالي",
        "شهادة جامعية|وثائق|PDF|نسخة مصدقة",
        "إيصال دفع|فواتير|PDF|محفوظ بالتاريخ",
        "وصفة طبية|صحة|PDF|راجعها عند الحاجة")
    "password-vault" -> listOf(
        "بريد العمل|حسابات|مشفر|محفوظ محلياً فقط",
        "حساب بنكي|مالية|مشفر|لا يغادر جهازك",
        "منصة دراسة|تعلم|مشفر|كلمة قوية فريدة",
        "متجر إلكتروني|تسوق|مشفر|تحقق بخطوتين",
        "حساب اجتماعي|تواصل|مشفر|راجعه كل سنة",
        "خدمة سحابية|عمل|مشفر|نسخة احتياطية آمنة")
    "drawing" -> listOf(
        "لوحة الغروب|طبيعة|جديدة|ألوان دافئة متدرجة",
        "وجه بالقلم|بورتريه|جديدة|ظل ونور",
        "مدينة خيالية|خيال|جديدة|أبراج وقمر",
        "زهرة حمراء|طبيعة|جديدة|بتلات ناعمة",
        "بحر هادئ|طبيعة|جديدة|موج أزرق عميق",
        "نجوم الليل|خيال|جديدة|سماء مرصعة")
    "game" -> listOf(
        "اصطد النجمة|سرعة|مستوى 1|المس النجمة قبل اختفائها",
        "ذاكرة الألوان|ذاكرة|مستوى 1|كرر التسلسل",
        "سباق الأرقام|سرعة|مستوى 2|رتبها تصاعدياً",
        "صياد الكنز|مغامرة|مستوى 1|اجمع العملات",
        "قفزة البطل|حركة|مستوى 2|توقيتك هو سلاحك",
        "لغز الصور|ألغاز|مستوى 1|طابق القطع")
    "video" -> listOf(
        "جولة في بغداد|وثائقي|12:40|مدينة لا تنام",
        "طبخ عراقي أصيل|طبخ|08:15|وصفات من البيت",
        "أهداف الموسم|رياضة|05:30|أجمل اللحظات",
        "رحلة جبلية|سفر|15:20|قمم ووديان",
        "حرف يدوية|ثقافة|09:45|أيدٍ تصنع الجمال",
        "سماء الليل|علم|11:10|نجوم وكواكب")
    "smart-clock" -> listOf(
        "منبه الفجر|منبه|05:00|بداية نشيطة",
        "مؤقت تركيز|مؤقت|25 دقيقة|بومودورو كلاسيكي",
        "ساعة إيقاف|رياضة|جاهزة|لفات دقيقة",
        "منبه دواء|منبه|21:00|لا تنسَ الجرعة",
        "عد تنازلي|مؤقت|10 دقائق|للطبخ والرياضة",
        "تذكير نوم|منبه|23:00|خفف الشاشات")
    else -> listOf(
        "عنصر أول مميز|عام|جديد|ابدأ من هنا واستكشف",
        "عنصر ثانٍ رائع|عام|جديد|تفاصيل تستحق النظر",
        "عنصر ثالث فخم|مميز|جديد|اختيار المحرر",
        "عنصر رابع عملي|عام|جديد|يفيدك كل يوم",
        "عنصر خامس جميل|مميز|جديد|تصميم يلفت العين",
        "عنصر سادس ذكي|عام|جديد|جرّبه بنفسك")
}

/** Category core module: genuine code per family, inserted
 *  into the engine activity. Only the relevant module ships. */
fun crow19953CoreModule(slug: String): String = when (slug) {
    "music" -> """
        private var player: android.media.MediaPlayer? = null
        private var nowTrack = ""
        private val playlist = mutableListOf<String>()
        private fun playTrack(title: String) {
            val uri = prefs().getString("track_uri", "") ?: ""
            if (uri.isBlank()) {
                toast("اختر ملفاً صوتياً من جهازك أولاً فيُشغَّل هنا فعلياً")
                pickAudio(); return }
            try {
                player?.release()
                player = android.media.MediaPlayer().apply {
                    setDataSource(this@MainActivity,
                        android.net.Uri.parse(uri))
                    setOnPreparedListener { it.start() }
                    prepareAsync() }
                nowTrack = title
                if (title !in playlist) playlist += title
                toast("يُشغَّل الآن: " + title); render()
            } catch (e: Exception) { toast("تعذّر تشغيل الملف") } }
        private fun pickAudio() {
            val i = android.content.Intent(
                android.content.Intent.ACTION_OPEN_DOCUMENT)
                .setType("audio/*")
                .addCategory(android.content.Intent.CATEGORY_OPENABLE)
            startActivityForResult(i, 41) }
        override fun onActivityResult(req: Int, res: Int,
                data: android.content.Intent?) {
            super.onActivityResult(req, res, data)
            val uri = data?.data ?: return
            try { contentResolver.takePersistableUriPermission(uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: Exception) { }
            prefs().edit().putString("track_uri", uri.toString())
                .apply()
            playTrack("ملفي الصوتي") }
        private fun renderCore() {
            content.addView(label("المشغّل", 24f, CrowDesign.text, true))
            content.addView(label(
                if (nowTrack.isBlank()) "اختر أغنية من المكتبة أو ملفاً من جهازك"
                else "يُشغَّل الآن: " + nowTrack,
                18f, CrowDesign.gold, true))
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL }
            row.addView(coreButton("تشغيل", "spark") {
                if (nowTrack.isBlank()) playTrack("أغنيتي")
                else player?.start() })
            row.addView(coreButton("إيقاف مؤقت", "history") {
                player?.pause() })
            row.addView(coreButton("تقديم 10ث", "search") {
                player?.let { it.seekTo(it.currentPosition + 10000) } })
            content.addView(row)
            content.addView(coreButton("اختيار ملف صوتي من الجهاز", "image") {
                pickAudio() })
            content.addView(label("قائمة التشغيل: " +
                if (playlist.isEmpty()) "فارغة بعد — شغّل أغنية فتنضم هنا"
                else playlist.joinToString("، "),
                16f, CrowDesign.dim)) }
    """
    "video", "cinema" -> """
        private var videoView: android.widget.VideoView? = null
        private fun playVideo(title: String) {
            val uri = prefs().getString("video_uri", "") ?: ""
            if (uri.isBlank()) {
                toast("اختر ملف فيديو من جهازك أولاً فيُعرض هنا فعلياً")
                pickVideo(); return }
            screen = 1; render()
            videoView?.setVideoURI(android.net.Uri.parse(uri))
            videoView?.start()
            toast("يُعرض الآن: " + title) }
        private fun pickVideo() {
            val i = android.content.Intent(
                android.content.Intent.ACTION_OPEN_DOCUMENT)
                .setType("video/*")
                .addCategory(android.content.Intent.CATEGORY_OPENABLE)
            startActivityForResult(i, 42) }
        override fun onActivityResult(req: Int, res: Int,
                data: android.content.Intent?) {
            super.onActivityResult(req, res, data)
            val uri = data?.data ?: return
            try { contentResolver.takePersistableUriPermission(uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: Exception) { }
            prefs().edit().putString("video_uri", uri.toString())
                .apply()
            playVideo("فيديوي") }
        private fun renderCore() {
            content.addView(label("المشغّل", 24f, CrowDesign.text, true))
            val vv = android.widget.VideoView(this)
            videoView = vv
            vv.setMediaController(
                android.widget.MediaController(this).apply {
                    setAnchorView(vv) })
            content.addView(vv, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 620))
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL }
            row.addView(coreButton("تشغيل", "spark") { vv.start() })
            row.addView(coreButton("إيقاف مؤقت", "history") { vv.pause() })
            row.addView(coreButton("تقديم 10ث", "search") {
                vv.seekTo(vv.currentPosition + 10000) })
            content.addView(row)
            content.addView(coreButton("اختيار فيديو من الجهاز", "image") {
                pickVideo() }) }
    """
    "ecommerce-store", "food-delivery" -> """
        private fun cartItems(): MutableMap<String, Int> {
            val raw = prefs().getString("cart", "") ?: ""
            val map = mutableMapOf<String, Int>()
            raw.split(";").filter { it.contains("=") }.forEach {
                val p = it.split("=")
                map[p[0]] = p.getOrElse(1) { "1" }.toIntOrNull() ?: 1 }
            return map }
        private fun saveCart(cart: Map<String, Int>) =
            prefs().edit().putString("cart",
                cart.entries.joinToString(";") {
                    it.key + "=" + it.value }).apply()
        private fun addToCart(title: String) {
            val cart = cartItems()
            cart[title] = (cart[title] ?: 0) + 1
            saveCart(cart); toast("أُضيف إلى السلة: " + title)
            render() }
        private fun cartTotal(): Double {
            val prices = items().associate {
                it.title to (it.value.toDoubleOrNull() ?: 0.0) }
            return cartItems().entries.sumOf {
                (prices[it.key] ?: 0.0) * it.value } }
        private fun renderCore() = renderStats()
        private fun renderStats() {
            content.addView(label("السلة", 24f, CrowDesign.text, true))
            val cart = cartItems()
            if (cart.isEmpty())
                content.addView(label("سلتك فارغة — أضف منتجاً من الرئيسية",
                    17f, CrowDesign.dim))
            cart.forEach { (title, qty) ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    background = CrowDesign.card()
                    setPadding(24, 18, 24, 18) }
                row.addView(label(title + " × " + qty, 17f,
                    CrowDesign.text, true),
                    LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                row.addView(coreButton("−", "history") {
                    val c = cartItems()
                    val q = (c[title] ?: 1) - 1
                    if (q <= 0) c.remove(title) else c[title] = q
                    saveCart(c); render() })
                row.addView(coreButton("+", "spark") {
                    addToCart(title) })
                content.addView(row) }
            val total = cartTotal()
            content.addView(label("المجموع: $" +
                String.format("%.2f", total),
                20f, CrowDesign.success, true))
            content.addView(coreButton("إتمام الطلب وحفظه", "cart") {
                if (cart.isEmpty()) toast("السلة فارغة")
                else {
                    val orders = prefs().getString("orders", "") ?: ""
                    prefs().edit().putString("orders",
                        orders + "\nطلب $" +
                        String.format("%.2f", total) + " — " +
                        cart.keys.joinToString("، ")).apply()
                    saveCart(emptyMap())
                    toast("انحفظ طلبك ✓ شكراً لك"); render() } })
            val orders = prefs().getString("orders", "") ?: ""
            if (orders.isNotBlank())
                content.addView(label("طلباتي:" + orders,
                    16f, CrowDesign.dim)) }
    """
    "weather" -> """
        private var weatherText = ""
        private fun fetchWeather() {
            weatherText = "جارٍ جلب الطقس الحقيقي…"; render()
            Thread {
                try {
                    val url = java.net.URL(
                        "https://api.open-meteo.com/v1/forecast" +
                        "?latitude=33.31&longitude=44.36" +
                        "&current=temperature_2m,weather_code" +
                        "&daily=temperature_2m_max,temperature_2m_min" +
                        "&forecast_days=5&timezone=Asia%2FBaghdad")
                    val conn = url.openConnection()
                        as java.net.HttpURLConnection
                    conn.connectTimeout = 12000
                    conn.readTimeout = 12000
                    val body = conn.inputStream.bufferedReader()
                        .readText()
                    val temp = Regex("temperature_2m\"\\s*:\\s*([0-9.]+)")
                        .find(body)?.groupValues?.get(1) ?: "؟"
                    weatherText = "بغداد الآن: " + temp +
                        "° — بيانات حية من open-meteo"
                } catch (e: Exception) {
                    weatherText = "تعذّر جلب الطقس (لا اتصال؟) — " +
                        "جرّب مجدداً، لم أختلق رقماً" }
                runOnUiThread { render() }
            }.start() }
        private fun renderCore() {
            content.addView(label("طقس حي", 24f, CrowDesign.text, true))
            content.addView(label(
                weatherText.ifBlank {
                    "اضغط تحديث لجلب حرارة بغداد الحقيقية الآن" },
                18f, CrowDesign.gold, true))
            content.addView(coreButton("تحديث الطقس الآن", "spark") {
                fetchWeather() })
            content.addView(label(
                "التوقعات بالأسفل تقديرية للعرض، والرقم الحي " +
                "أعلاه من مصدره الحقيقي عند الاتصال.",
                15f, CrowDesign.dim)) }
    """
    "prayer-times", "smart-clock" -> """
        private val prayerTimes = listOf("الفجر", "الشروق",
            "الظهر", "العصر", "المغرب", "العشاء")
        private val handler = android.os.Handler(
            android.os.Looper.getMainLooper())
        private var countdown = 0
        private var timerRunning = false
        private fun tick() {
            if (!timerRunning) return
            if (countdown > 0) {
                countdown--
                if (screen == 1) render()
                handler.postDelayed({ tick() }, 1000)
            } else {
                timerRunning = false
                toast("انتهى الوقت ✓")
                try {
                    val am = getSystemService(ALARM_SERVICE)
                        as android.app.AlarmManager
                    val pi = android.app.PendingIntent.getActivity(
                        this, 7,
                        android.content.Intent(this,
                            MainActivity::class.java),
                        android.app.PendingIntent.FLAG_IMMUTABLE)
                    am.set(android.app.AlarmManager.RTC_WAKEUP,
                        System.currentTimeMillis() + 1000, pi)
                } catch (e: Exception) { }
                render() } }
        private fun renderCore() {
            val now = java.time.LocalTime.now()
            content.addView(label("الوقت الآن " +
                String.format("%02d:%02d:%02d", now.hour,
                    now.minute, now.second),
                26f, CrowDesign.text, true))
            content.addView(label(
                if (countdown > 0) "العد التنازلي: " +
                    (countdown / 60) + ":" +
                    String.format("%02d", countdown % 60)
                else "اختر مدة وابدأ العد التنازلي مع تنبيه",
                18f, CrowDesign.gold, true))
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL }
            listOf(1, 5, 10, 25).forEach { mins ->
                row.addView(coreButton(mins.toString() + "د", "history") {
                    countdown = mins * 60
                    timerRunning = true; tick(); render() }) }
            content.addView(row)
            content.addView(coreButton("إيقاف العد", "settings") {
                timerRunning = false; countdown = 0; render() })
            content.addView(label(
                "مواقيت ومنبهاتك بالأسفل محفوظة وتُذكّرك هنا.",
                15f, CrowDesign.dim)) }
    """
    "translator" -> """
        private var arToEn = true
        private val sourceLanguage = "العربية"
        private val targetLanguage = "English"
        private val dictionary = mapOf(
            "مرحبا" to "Hello", "شكرا" to "Thank you",
            "صباح الخير" to "Good morning",
            "مساء الخير" to "Good evening",
            "الي اللقاء" to "Goodbye", "من فضلك" to "Please",
            "احبك" to "I love you", "صديق" to "Friend",
            "كتاب" to "Book", "ماء" to "Water",
            "hello" to "مرحباً", "thank you" to "شكراً",
            "friend" to "صديق", "book" to "كتاب",
            "water" to "ماء", "love" to "حب")
        private fun translate(text: String): String {
            val key = text.trim().lowercase()
                .replace("ً", "").replace("ٌ", "")
                .replace("ٍ", "").replace("َ", "")
                .replace("ُ", "").replace("ِ", "")
                .replace("ّ", "").replace("ْ", "")
                .replace("إ", "ا").replace("أ", "ا")
                .replace("آ", "ا").replace("ة", "ه")
                .replace("ى", "ي")
            return dictionary[key] ?: dictionary[text.trim()]
                ?: "غير موجودة بقاموسي المحلي بعد — " +
                "أضفها من الأسفل فتُحفظ وتُترجم فوراً" }
        private fun renderCore() {
            content.addView(label("الترجمة", 24f, CrowDesign.text, true))
            content.addView(label(
                if (arToEn) sourceLanguage + " ← " + targetLanguage
                else targetLanguage + " ← " + sourceLanguage,
                17f, CrowDesign.gold, true))
            val input = EditText(this).apply {
                hint = "اكتب كلمة أو عبارة قصيرة…"
                setTextColor(CrowDesign.text)
                setHintTextColor(CrowDesign.dim)
                background = CrowDesign.input()
                typeface = CrowDesign.arabicFont
                setPadding(28, 24, 28, 24) }
            content.addView(input)
            val out = label("", 20f, CrowDesign.success, true)
            content.addView(coreButton("ترجم الآن", "search") {
                out.text = translate(input.text.toString()) })
            content.addView(out)
            content.addView(coreButton("عكس الاتجاه", "history") {
                arToEn = !arToEn; render() }) }
    """
    "drawing" -> """
        private inner class DrawView :
                android.view.View(this@MainActivity) {
            val paths = mutableListOf<Pair<android.graphics.Path, Int>>()
            var brushColor = android.graphics.Color.rgb(224, 27, 60)
            var stroke = 14f
            private var current: android.graphics.Path? = null
            override fun onTouchEvent(
                    e: android.view.MotionEvent): Boolean {
                when (e.action) {
                    android.view.MotionEvent.ACTION_DOWN -> {
                        current = android.graphics.Path().apply {
                            moveTo(e.x, e.y) }
                        paths += current!! to brushColor }
                    android.view.MotionEvent.ACTION_MOVE ->
                        current?.lineTo(e.x, e.y) }
                invalidate(); return true }
            override fun onDraw(canvas: android.graphics.Canvas) {
                super.onDraw(canvas)
                canvas.drawColor(android.graphics.Color.rgb(20, 10, 16))
                val paint = android.graphics.Paint(
                    android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    style = android.graphics.Paint.Style.STROKE
                    strokeWidth = stroke
                    strokeCap = android.graphics.Paint.Cap.ROUND
                    strokeJoin = android.graphics.Paint.Join.ROUND }
                paths.forEach { (path, color) ->
                    paint.color = color
                    canvas.drawPath(path, paint) } } }
        private var drawView: DrawView? = null
        private fun renderCore() {
            content.addView(label("لوحة الرسم", 24f,
                CrowDesign.text, true))
            val dv = DrawView(); drawView = dv
            content.addView(dv, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 900))
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL }
            listOf("أحمر" to android.graphics.Color.rgb(224, 27, 60),
                "ذهبي" to android.graphics.Color.rgb(212, 175, 55),
                "أزرق" to android.graphics.Color.rgb(60, 140, 255),
                "أخضر" to android.graphics.Color.rgb(60, 200, 140),
                "أبيض" to android.graphics.Color.WHITE).forEach {
                    (name, color) ->
                row.addView(coreButton(name, "spark") {
                    dv.brushColor = color }) }
            content.addView(row)
            val row2 = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL }
            row2.addView(coreButton("فرشاة أسمك", "star") {
                dv.stroke += 6f })
            row2.addView(coreButton("تراجع", "history") {
                if (dv.paths.isNotEmpty())
                    dv.paths.removeAt(dv.paths.lastIndex)
                dv.invalidate() })
            row2.addView(coreButton("مسح اللوحة", "settings") {
                dv.paths.clear(); dv.invalidate() })
            content.addView(row2) }
    """
    "game", "kids" -> """
        private var score = 0
        private var level = 1
        private var starX = 0.5f
        private var starY = 0.5f
        private inner class GameView :
                android.view.View(this@MainActivity) {
            override fun onTouchEvent(
                    e: android.view.MotionEvent): Boolean {
                if (e.action ==
                        android.view.MotionEvent.ACTION_DOWN) {
                    val dx = e.x / width - starX
                    val dy = e.y / height - starY
                    if (dx * dx + dy * dy < 0.02f) {
                        score += 10 * level
                        if (score >= level * 100) level++
                        val best = prefs().getInt("highScore", 0)
                        if (score > best) prefs().edit()
                            .putInt("highScore", score).apply()
                        starX = (0.15 + Math.random() * 0.7).toFloat()
                        starY = (0.15 + Math.random() * 0.7).toFloat()
                        toast("أحسنت! نقاطك " + score)
                    } else toast("قريب! المس النجمة الذهبية")
                    invalidate(); if (screen == 1) render() }
                return true }
            override fun onDraw(canvas: android.graphics.Canvas) {
                super.onDraw(canvas)
                canvas.drawColor(android.graphics.Color.rgb(14, 8, 24))
                val paint = android.graphics.Paint(
                    android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.rgb(212, 175, 55)
                    style = android.graphics.Paint.Style.FILL }
                canvas.drawCircle(starX * width, starY * height,
                    70f, paint)
                paint.color = android.graphics.Color.WHITE
                paint.textSize = 54f
                canvas.drawText("★", starX * width - 27,
                    starY * height + 20, paint) } }
        private fun renderCore() {
            content.addView(label("العب واجمع النقاط", 24f,
                CrowDesign.text, true))
            content.addView(label("نقاطك: " + score +
                " • المستوى: " + level +
                " • أعلى نتيجة محفوظة: " +
                prefs().getInt("highScore", 0),
                18f, CrowDesign.gold, true))
            content.addView(GameView(),
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 900))
            content.addView(coreButton("لعبة جديدة", "spark") {
                score = 0; level = 1; render() }) }
    """
    "maps" -> """
        private inner class MapView :
                android.view.View(this@MainActivity) {
            override fun onDraw(canvas: android.graphics.Canvas) {
                super.onDraw(canvas)
                canvas.drawColor(android.graphics.Color.rgb(16, 24, 20))
                val road = android.graphics.Paint(
                    android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.rgb(90, 100, 95)
                    style = android.graphics.Paint.Style.STROKE
                    strokeWidth = 26f
                    strokeCap = android.graphics.Paint.Cap.ROUND }
                val route = android.graphics.Path().apply {
                    moveTo(width * 0.12f, height * 0.85f)
                    cubicTo(width * 0.35f, height * 0.55f,
                        width * 0.55f, height * 0.7f,
                        width * 0.62f, height * 0.4f)
                    lineTo(width * 0.85f, height * 0.18f) }
                canvas.drawPath(route, road)
                road.color = android.graphics.Color.rgb(212, 175, 55)
                road.strokeWidth = 10f
                canvas.drawPath(route, road)
                val marker = android.graphics.Paint(
                    android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.rgb(224, 27, 60)
                    style = android.graphics.Paint.Style.FILL }
                val spots = listOf(0.12f to 0.85f, 0.45f to 0.62f,
                    0.62f to 0.4f, 0.85f to 0.18f)
                spots.forEach { (x, y) ->
                    canvas.drawCircle(x * width, y * height,
                        34f, marker)
                    marker.color = android.graphics.Color.WHITE
                    canvas.drawCircle(x * width, y * height,
                        14f, marker)
                    marker.color =
                        android.graphics.Color.rgb(224, 27, 60) }
                val text = android.graphics.Paint(
                    android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.WHITE
                    textSize = 44f }
                canvas.drawText("مسارك الذهبي", width * 0.3f,
                    height * 0.3f, text) } }
        private fun renderCore() {
            content.addView(label("الخريطة والمسار", 24f,
                CrowDesign.text, true))
            content.addView(MapView(), LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 820))
            content.addView(label(
                "علامات ومسار مرسومان هنا، وأماكنك المحفوظة " +
                "بالأسفل تبقى بعد الإغلاق. خريطة شوارع حية " +
                "تحتاج خدمة خرائط خارجية — لا أدّعيها.",
                15f, CrowDesign.dim)) }
    """
    "gallery", "scanner", "image-analysis" -> """
        private var pickedUri = ""
        private fun pickImage() {
            val i = android.content.Intent(
                android.content.Intent.ACTION_OPEN_DOCUMENT)
                .setType("image/*")
                .addCategory(android.content.Intent.CATEGORY_OPENABLE)
            startActivityForResult(i, 43) }
        override fun onActivityResult(req: Int, res: Int,
                data: android.content.Intent?) {
            super.onActivityResult(req, res, data)
            val uri = data?.data ?: return
            try { contentResolver.takePersistableUriPermission(uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: Exception) { }
            pickedUri = uri.toString()
            prefs().edit().putString("photo_uri", pickedUri)
                .putString("document_uri", pickedUri).apply()
            render() }
        private fun renderCore() {
            content.addView(label("العارض", 24f,
                CrowDesign.text, true))
            val uri = pickedUri.ifBlank {
                prefs().getString("photo_uri", "") ?: "" }
            if (uri.isBlank())
                content.addView(label(
                    "لا صورة بعد — اختر صورة أو مستنداً من جهازك فيظهر هنا",
                    17f, CrowDesign.dim))
            else {
                val img = ImageView(this).apply {
                    setImageURI(android.net.Uri.parse(uri))
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    background = CrowDesign.card() }
                content.addView(img, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 820)) }
            content.addView(coreButton("اختيار صورة/مستند", "image") {
                pickImage() })
            content.addView(coreButton("حفظ في مكتبتي", "heart") {
                if (uri.isBlank()) toast("اختر صورة أولاً")
                else { addCustom("صورة محفوظة", "مكتبتي")
                    toast("انحفظت في مكتبتك ✓") } }) }
    """
    "password-vault" -> """
        private fun vaultKey(): javax.crypto.SecretKey {
            val ks = java.security.KeyStore.getInstance(
                "AndroidKeyStore").apply { load(null) }
            (ks.getEntry("vaultiq_key", null)
                as? java.security.KeyStore.SecretKeyEntry)
                ?.let { return it.secretKey }
            val gen = javax.crypto.KeyGenerator.getInstance(
                android.security.keystore.KeyProperties
                    .KEY_ALGORITHM_AES, "AndroidKeyStore")
            gen.init(android.security.keystore
                .KeyGenParameterSpec.Builder("vaultiq_key",
                    android.security.keystore.KeyProperties
                        .PURPOSE_ENCRYPT or
                    android.security.keystore.KeyProperties
                        .PURPOSE_DECRYPT)
                .setBlockModes(android.security.keystore
                    .KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(android.security.keystore
                    .KeyProperties.ENCRYPTION_PADDING_NONE)
                .build())
            return gen.generateKey() }
        private fun encryptSecret(plain: String): String {
            val cipher = javax.crypto.Cipher.getInstance(
                "AES/GCM/NoPadding")
            cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, vaultKey())
            val iv = android.util.Base64.encodeToString(
                cipher.iv, android.util.Base64.NO_WRAP)
            val body = android.util.Base64.encodeToString(
                cipher.doFinal(plain.toByteArray(Charsets.UTF_8)),
                android.util.Base64.NO_WRAP)
            return iv + ":" + body }
        private fun decryptSecret(stored: String): String = try {
            val p = stored.split(":")
            val cipher = javax.crypto.Cipher.getInstance(
                "AES/GCM/NoPadding")
            cipher.init(javax.crypto.Cipher.DECRYPT_MODE, vaultKey(),
                javax.crypto.spec.GCMParameterSpec(128,
                    android.util.Base64.decode(p[0],
                        android.util.Base64.NO_WRAP)))
            String(cipher.doFinal(android.util.Base64.decode(p[1],
                android.util.Base64.NO_WRAP)), Charsets.UTF_8)
        } catch (e: Exception) { "تعذّر فك التشفير" }
        private fun renderCore() {
            content.addView(label("الخزنة المشفرة", 24f,
                CrowDesign.text, true))
            content.addView(label(
                "حساباتك تُشفر بمفتاح جهازك نفسه (AES/GCM) " +
                "ولا تغادر هاتفك أبداً.",
                16f, CrowDesign.dim))
            val account = EditText(this).apply {
                hint = "اسم الحساب…"
                setTextColor(CrowDesign.text)
                setHintTextColor(CrowDesign.dim)
                background = CrowDesign.input()
                typeface = CrowDesign.arabicFont
                setPadding(28, 24, 28, 24) }
            val password = EditText(this).apply {
                hint = "كلمة السر…"
                inputType = android.text.InputType
                    .TYPE_CLASS_TEXT or android.text.InputType
                    .TYPE_TEXT_VARIATION_PASSWORD
                setTextColor(CrowDesign.text)
                setHintTextColor(CrowDesign.dim)
                background = CrowDesign.input()
                typeface = CrowDesign.arabicFont
                setPadding(28, 24, 28, 24) }
            content.addView(account); content.addView(password)
            content.addView(coreButton("تشفير وحفظ", "settings") {
                val a = account.text.toString().trim()
                val p = password.text.toString()
                if (a.isBlank() || p.isBlank())
                    toast("اكتب الحساب وكلمة السر")
                else {
                    prefs().edit().putString("vault_" + a,
                        encryptSecret(p)).apply()
                    toast("انحفظ مشفراً ✓"); render() } })
            prefs().all.keys.filter { it.startsWith("vault_") }
                .forEach { key ->
                    val name = key.removePrefix("vault_")
                    content.addView(coreButton(
                        "إظهار: " + name, "heart") {
                        toast(name + ": " + decryptSecret(
                            prefs().getString(key, "") ?: "")) }) } }
    """
    "chat" -> """
        private fun messages(): List<String> =
            (prefs().getString("messages", "") ?: "")
                .split("\n").filter { it.isNotBlank() }
        private fun sendMessage(text: String) {
            val all = messages() + ("أنا: " + text)
            prefs().edit().putString("messages",
                all.joinToString("\n")).apply() }
        private fun renderCore() {
            content.addView(label("المحادثة", 24f,
                CrowDesign.text, true))
            val msgs = messages()
            if (msgs.isEmpty())
                content.addView(label(
                    "لا رسائل بعد — اكتب أول رسالة بالأسفل",
                    17f, CrowDesign.dim))
            msgs.takeLast(30).forEach { message ->
                content.addView(label(message, 17f,
                    CrowDesign.text)) }
            val input = EditText(this).apply {
                hint = "اكتب رسالتك…"
                setTextColor(CrowDesign.text)
                setHintTextColor(CrowDesign.dim)
                background = CrowDesign.input()
                typeface = CrowDesign.arabicFont
                setPadding(28, 24, 28, 24) }
            content.addView(input)
            content.addView(coreButton("إرسال وحفظ", "spark") {
                val t = input.text.toString().trim()
                if (t.isNotBlank()) { sendMessage(t); render() } })
            content.addView(label(
                "رسائلك محفوظة على جهازك؛ إرسالها لشخص حقيقي " +
                "يحتاج خدمة مراسلة مرتبطة — لا أدّعيها.",
                15f, CrowDesign.dim)) }
    """
    else -> """
        private fun renderCore() = renderStats()
        private fun renderStats() {
            content.addView(label("مساحتك", 24f,
                CrowDesign.text, true))
            val all = items()
            val total = all.sumOf {
                it.value.toDoubleOrNull() ?: 0.0 }
            content.addView(label("العناصر: " + all.size +
                " • المجموع: " + total +
                " • المفضلة: " + favourites().size,
                18f, CrowDesign.success, true))
            content.addView(label(
                "أضف عنصراً جديداً من شاشة الإضافة، وابحث " +
                "وصنّف من الرئيسية، وكل شيء محفوظ على جهازك.",
                16f, CrowDesign.dim))
            all.groupBy { it.category }.forEach { (cat, list) ->
                content.addView(label(cat + ": " + list.size,
                    17f, CrowDesign.gold, true)) } }
    """
}

/** The category engine activity: real catalog + search +
 *  chips + detail + favourites + distinct screens + the
 *  category core module. Pure generation. */
fun crow19953CategoryActivity(name: String, slug: String,
        screens: List<String>,
        pkg: String = "com.crowbuilt.app"): String {
    val safe = name.replace("\"", " ").ifBlank { "Velora" }
    val seeds = crow19953Seeds(slug).joinToString(",\n            ") {
        "\"" + it.replace("\"", " ") + "\"" }
    val screenNames = (screens.ifEmpty {
        listOf("الرئيسية", "المساحة", "المفضلة", "إضافة") }
        .take(4) + listOf("الرئيسية", "المساحة", "المفضلة", "إضافة"))
        .distinct().take(4)
    val screenLit = screenNames.joinToString(", ") { "\"$it\"" }
    return """
package $pkg

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

data class Item(val title: String, val category: String,
    val value: String, val detail: String)

class MainActivity : Activity() {
    private lateinit var content: LinearLayout
    private lateinit var bottomBar: LinearLayout
    private val screens = listOf($screenLit)
    private var screen = 0
    private var category = "الكل"
    private var query = ""
    private val seedItems = listOf(
            $seeds).map { raw ->
        val p = raw.split("|")
        Item(p.getOrElse(0) { raw }, p.getOrElse(1) { "عام" },
            p.getOrElse(2) { "" }, p.getOrElse(3) { "" }) }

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
        bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(20, 14, 20, 22)
            background = CrowDesign.card() }
        root.addView(bottomBar)
        setContentView(root)
        render()
    }

    private fun prefs() = getSharedPreferences("app",
        MODE_PRIVATE)
    private fun toast(t: String) =
        Toast.makeText(this, t, Toast.LENGTH_SHORT).show()
    private fun customItems(): List<Item> =
        (prefs().getString("custom_items", "") ?: "")
            .split("\n").filter { it.isNotBlank() }.map { raw ->
                val p = raw.split("|")
                Item(p.getOrElse(0) { raw },
                    p.getOrElse(1) { "عام" },
                    p.getOrElse(2) { "" },
                    p.getOrElse(3) { "" }) }
    private fun items(): List<Item> = seedItems + customItems()
    private fun addCustom(title: String, cat: String,
            value: String = "", detail: String = "") {
        val old = prefs().getString("custom_items", "") ?: ""
        val line = listOf(title, cat, value, detail)
            .joinToString("|") { it.replace("|", " ")
                .replace("\n", " ") }
        prefs().edit().putString("custom_items",
            if (old.isBlank()) line else old + "\n" + line)
            .apply() }
    private fun save(item: Item) = addCustom(item.title,
        item.category, item.value, item.detail)
    private fun favourites(): Set<String> =
        prefs().getStringSet("favourites", emptySet())
            ?: emptySet()
    private fun toggleFav(title: String) {
        val favs = favourites().toMutableSet()
        if (!favs.add(title)) favs.remove(title)
        prefs().edit().putStringSet("favourites", favs).apply()
        render() }
    private fun progressDone(): Set<String> =
        prefs().getStringSet("progress", emptySet()) ?: emptySet()
    private fun toggleProgress(title: String) {
        val done = progressDone().toMutableSet()
        if (!done.add(title)) done.remove(title)
        prefs().edit().putStringSet("progress", done).apply()
        render() }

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
            .setDuration(420).setStartDelay(index * 55L).start() }
    private fun coreButton(text: String, icon: String,
            action: () -> Unit) = Button(this).apply {
        this.text = text; textSize = 16f
        typeface = CrowDesign.arabicFontBold
        setTextColor(CrowDesign.text)
        background = CrowDesign.primary()
        setCompoundDrawablesWithIntrinsicBounds(
            CrowDesign.iconDrawable(icon), null, null, null)
        setOnClickListener { action() } }

    private fun detail(item: Item) {
        AlertDialog.Builder(this)
            .setTitle(item.title)
            .setMessage(item.category + " • " + item.value +
                "\n\n" + item.detail)
            .setPositiveButton("إغلاق", null)
            .setNeutralButton(
                if (item.title in favourites())
                    "إزالة من المفضلة" else "أضف للمفضلة") { _, _ ->
                toggleFav(item.title) }
            .show() }

    private fun render() {
        content.removeAllViews()
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = CrowDesign.hero()
            setPadding(40, 44, 40, 44) }
        hero.addView(ImageView(this).apply {
            setImageDrawable(CrowDesign.iconDrawable("spark", 110))
            layoutParams = LinearLayout.LayoutParams(110, 110) })
        hero.addView(label("$safe", 32f, CrowDesign.text, true))
        hero.addView(label(screens[screen] +
            " • تجربة فخمة سريعة، بحث وتصنيفات وبطاقات احترافية",
            16f, CrowDesign.text))
        content.addView(hero); animateIn(hero, 0)
        when {
            screen == 0 -> renderHome()
            screen == 1 -> renderCore()
            screen == 2 -> renderFavourites()
            else -> renderAdd() }
        renderBottom()
    }

    private fun renderHome() {
        val search = EditText(this).apply {
            hint = "ابحث هنا…"; setText(query)
            setTextColor(CrowDesign.text)
            setHintTextColor(CrowDesign.dim)
            background = CrowDesign.input()
            typeface = CrowDesign.arabicFont
            setPadding(28, 24, 28, 24) }
        val searchRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 22, 0, 6) }
        searchRow.addView(search, LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        searchRow.addView(Button(this).apply {
            text = "بحث"; textSize = 17f
            typeface = CrowDesign.arabicFontBold
            setTextColor(CrowDesign.text)
            background = CrowDesign.primary()
            setCompoundDrawablesWithIntrinsicBounds(
                CrowDesign.iconDrawable("search"), null, null, null)
            setOnClickListener {
                query = search.text.toString().trim(); render() } })
        content.addView(searchRow); animateIn(searchRow, 1)
        val all = items()
        val cats = listOf("الكل") + all.map { it.category }
            .distinct()
        val chipRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL }
        cats.forEach { cat ->
            chipRow.addView(Button(this).apply {
                text = cat; textSize = 15f
                typeface = CrowDesign.arabicFontBold
                setTextColor(CrowDesign.text)
                background = CrowDesign.chip(cat == category)
                setOnClickListener { category = cat; render() } }) }
        content.addView(HorizontalScrollView(this).apply {
            addView(chipRow); setPadding(0, 8, 0, 8) })
        val shown = all.filter {
            (category == "الكل" || it.category == category) &&
                (query.isBlank() ||
                    it.title.contains(query, true) ||
                    it.detail.contains(query, true)) }
        if (shown.isEmpty()) {
            val empty = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = CrowDesign.card()
                setPadding(40, 60, 40, 60)
                gravity = Gravity.CENTER }
            empty.addView(label("✦", 40f, CrowDesign.gold, true)
                .apply { gravity = Gravity.CENTER })
            empty.addView(label(
                "لا عناصر مطابقة — جرّب بحثاً أو تصنيفاً آخر",
                17f, CrowDesign.text, true)
                .apply { gravity = Gravity.CENTER })
            content.addView(empty); animateIn(empty, 2) }
        val icons = listOf("star", "heart", "image", "spark",
            "chart", "history")
        shown.chunked(2).forEachIndexed { rowIndex, pair ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL }
            pair.forEachIndexed { colIndex, item ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = CrowDesign.card()
                    setPadding(18, 18, 18, 18)
                    elevation = 8f
                    layoutParams = LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        .apply { setMargins(8, 8, 8, 8) }
                    setOnClickListener { detail(item) } }
                card.addView(ImageView(this).apply {
                    setImageDrawable(CrowDesign.iconDrawable(
                        icons[(rowIndex * 2 + colIndex) %
                            icons.size], 120))
                    scaleType = ImageView.ScaleType.CENTER
                    background = CrowDesign.art(item.title.hashCode())
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, 220) })
                card.addView(label(item.title, 18f,
                    CrowDesign.text, true))
                card.addView(label(item.category + " • " +
                    item.value, 14f, CrowDesign.gold))
                card.addView(Button(this).apply {
                    text = if (item.title in favourites())
                        "✓ في المفضلة" else "أضف للمفضلة"
                    textSize = 15f
                    typeface = CrowDesign.arabicFontBold
                    setTextColor(CrowDesign.text)
                    background = if (item.title in favourites())
                        CrowDesign.primary() else CrowDesign.ghost()
                    setCompoundDrawablesWithIntrinsicBounds(
                        CrowDesign.iconDrawable("heart"),
                        null, null, null)
                    setOnClickListener { toggleFav(item.title) } })
                card.addView(Button(this).apply {
                    text = coreActionLabel()
                    textSize = 15f
                    typeface = CrowDesign.arabicFontBold
                    setTextColor(CrowDesign.text)
                    background = CrowDesign.primary()
                    setCompoundDrawablesWithIntrinsicBounds(
                        CrowDesign.iconDrawable("spark"),
                        null, null, null)
                    setOnClickListener { coreAction(item) } })
                row.addView(card); animateIn(card, rowIndex + 2) }
            if (pair.size == 1) row.addView(View(this),
                LinearLayout.LayoutParams(0, 1, 1f))
            content.addView(row) }
    }

    private fun renderFavourites() {
        content.addView(label("المفضلة والتقدم", 24f,
            CrowDesign.text, true))
        val favs = items().filter { it.title in favourites() }
        if (favs.isEmpty())
            content.addView(label(
                "لا عناصر في المفضلة بعد — اضغط قلب أي بطاقة",
                17f, CrowDesign.dim))
        favs.forEach { item ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                background = CrowDesign.card()
                setPadding(24, 18, 24, 18)
                setOnClickListener { detail(item) } }
            row.addView(ImageView(this).apply {
                setImageDrawable(CrowDesign.iconDrawable("heart", 72))
                layoutParams = LinearLayout.LayoutParams(72, 72) })
            row.addView(label(item.title + " • " + item.value,
                17f, CrowDesign.text, true),
                LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            content.addView(row) }
        val done = progressDone()
        content.addView(label("أنجزت " + done.size + " من " +
            items().size + " — استمر، تقدمك محفوظ",
            17f, CrowDesign.success, true))
        items().take(6).forEach { item ->
            content.addView(coreButton(
                (if (item.title in done) "✓ " else "○ ") +
                    item.title, "star") {
                toggleProgress(item.title) }) }
    }

    private fun renderAdd() {
        content.addView(label("إضافة جديدة", 24f,
            CrowDesign.text, true))
        val title = EditText(this).apply {
            hint = "العنوان…"
            setTextColor(CrowDesign.text)
            setHintTextColor(CrowDesign.dim)
            background = CrowDesign.input()
            typeface = CrowDesign.arabicFont
            setPadding(28, 22, 28, 22) }
        val cat = EditText(this).apply {
            hint = "التصنيف…"
            setTextColor(CrowDesign.text)
            setHintTextColor(CrowDesign.dim)
            background = CrowDesign.input()
            typeface = CrowDesign.arabicFont
            setPadding(28, 22, 28, 22) }
        val value = EditText(this).apply {
            hint = "قيمة أو سعر أو مدة…"
            setTextColor(CrowDesign.text)
            setHintTextColor(CrowDesign.dim)
            background = CrowDesign.input()
            typeface = CrowDesign.arabicFont
            setPadding(28, 22, 28, 22) }
        val detailText = EditText(this).apply {
            hint = "تفاصيل أو ملاحظة…"
            setTextColor(CrowDesign.text)
            setHintTextColor(CrowDesign.dim)
            background = CrowDesign.input()
            typeface = CrowDesign.arabicFont
            setPadding(28, 22, 28, 22) }
        content.addView(title); content.addView(cat)
        content.addView(value); content.addView(detailText)
        content.addView(coreButton("إضافة وحفظ", "spark") {
            val t = title.text.toString().trim()
            if (t.isBlank()) toast("اكتب عنواناً أولاً")
            else {
                addCustom(t,
                    cat.text.toString().trim().ifBlank { "عام" },
                    value.text.toString().trim(),
                    detailText.text.toString().trim())
                toast("انحفظ ✓"); screen = 0; render() } })
        content.addView(label(
            "كل ما تضيفه يُحفظ على جهازك ويبقى بعد الإغلاق.",
            15f, CrowDesign.dim))
    }

    private fun renderBottom() {
        bottomBar.removeAllViews()
        val icons = listOf("home", "spark", "heart", "settings")
        screens.forEachIndexed { i, name ->
            bottomBar.addView(Button(this).apply {
                text = name; textSize = 14f
                typeface = CrowDesign.arabicFontBold
                setTextColor(CrowDesign.text)
                background = if (i == screen)
                    CrowDesign.primary() else CrowDesign.ghost()
                setCompoundDrawablesWithIntrinsicBounds(
                    CrowDesign.iconDrawable(
                        icons[i % icons.size]), null, null, null)
                layoutParams = LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { screen = i; render() } }) }
    }

${crow19953CoreAction(slug)}
${crow19953CoreModule(slug)}
}
"""
}

/** Per-category card action: label + real behaviour. */
fun crow19953CoreAction(slug: String): String = when (slug) {
    "music" -> """
    private fun coreActionLabel() = "تشغيل"
    private fun coreAction(item: Item) = playTrack(item.title)
    """
    "video", "cinema" -> """
    private fun coreActionLabel() = "مشاهدة"
    private fun coreAction(item: Item) = playVideo(item.title)
    """
    "ecommerce-store", "food-delivery" -> """
    private fun coreActionLabel() = "أضف للسلة"
    private fun coreAction(item: Item) = addToCart(item.title)
    """
    "chat" -> """
    private fun coreActionLabel() = "فتح المحادثة"
    private fun coreAction(item: Item) {
        screen = 1; render() }
    """
    "gallery", "scanner", "image-analysis" -> """
    private fun coreActionLabel() = "فتح العارض"
    private fun coreAction(item: Item) {
        screen = 1; render() }
    """
    else -> """
    private fun coreActionLabel() = "فتح"
    private fun coreAction(item: Item) = detail(item)
    """
}

/** Honest gate problem when no category engine and no
 *  purpose-specific template kind knows this feature:
 *  shipping the generic workspace silently is forbidden —
 *  the build must fail honestly instead. Null when a real
 *  category/kind engine exists. Pure. */
fun crow19953UnknownCategoryProblem(feature: String):
        String? {
    if (crow187Category(feature) != null) return null
    if (crow145AppKind(feature) in setOf("calculator",
            "youtube_downloader", "converter",
            "image_analysis", "cinema")) return null
    return "فئة التطبيق غير معروفة لمحرك فئات مثبت ولا " +
        "قالب غرض خاص لها — رفضت تسليم قالب عام صامتاً " +
        "بدل تطبيق حقيقي لغرضه"
}

/** Repair any base into the proven category engine, keeping
 *  its package and every non-activity file (licences,
 *  attribution, build system) untouched. Pure. */
fun crow19953RepairToCategory(files: Map<String, String>,
        appName: String, feature: String): Map<String, String> {
    // Flutter base: its MainActivity is the Flutter host —
    // replacing it with the Kotlin category engine breaks
    // the app while pubspec.yaml still ships. Never touch
    // it; the gate judges the Flutter app as it stands.
    if (files.keys.any { it.endsWith("pubspec.yaml") })
        return files
    val cat = crow187Category(feature) ?: return files
    if (cat.slug == "cinema")
        return crow19940Repair(files, appName, feature)
    // Image analysis has its own proven pixel/EXIF template;
    // the engine must never replace it with a gallery.
    if (cat.slug == "image-analysis" ||
            cat.slug == "calculator") return files
    val entry = files.entries.firstOrNull {
        it.key.endsWith("MainActivity.kt") } ?: return files
    val pkg = Regex("(?m)^\\s*package\\s+([\\w.]+)")
        .find(entry.value)?.groupValues?.get(1)
        ?: "com.crowbuilt.app"
    val out = LinkedHashMap(files)
    out[entry.key] = crow19953CategoryActivity(appName,
        cat.slug, cat.screens, pkg)
    // The engine uses CrowDesign + AppLogic-free design file;
    // ensure the design tokens exist beside it.
    val dir = entry.key.substringBeforeLast("/")
    if (out.keys.none { it.endsWith("CrowDesign.kt") })
        out["$dir/CrowDesign.kt"] = crow145DesignTokensKt()
            .replace("package com.crowbuilt.app", "package $pkg")
    return out
}

fun crow19953PromptNote(): String =
    "\nمنظومة بناء التطبيقات 1.99.53: لكل فئة محرك مثبت " +
    "حقيقي (موسيقى بمشغّل وقائمة، متجر بسلة وطلب، سينما " +
    "بكتالوج ومشغّل، مفكرة ومهام وطقس ومواقيت وخزنة مشفرة " +
    "ورسم ولعبة وخرائط وترجمة وماسح ومعرض ودردشة…)، " +
    "والبوابة تصلح أي أساس إليه حتمياً ولا تعيد المهمة " +
    "إليك ولا إلى آرام أبداً. لا قالب مهام عام لفئة غير " +
    "المهام، ولا تسليم دون بوابة غرض وفخامة وبناء ناجح " +
    "حرفياً وAPK مسلّم."
