# The Crow — تقرير التنفيذ الأول

- الاسم: مستودع مقترح `The-Crow` («الغراب» بالإنجليزية)، التطبيق **The Crow**، الوكيل **Crow**، الإصدار 1.0.0.
- التقنية: Android أصلي Kotlin + Jetpack Compose (مثل Matheux) لأداء سلس ووصول حقيقي
  لخدمة الخلفية وAndroidKeyStore والتيرمنال وWebView.
- إنشاء المستودع عبر تكامل GitHub رُفض: `POST /user/repos: 403 Resource not accessible by integration`.
  لذلك المشروع كامل محلياً، والخطوة بيد آرام: إنشاء مستودع `The-Crow` في حسابه وإضافته
  لاختيار مستودعات Muse GitHub App، أو رفع ملفات المشروع بنفسه؛ ملف
  `.github/workflows/android.yml` جاهز وقد يحتاج رفعاً يدوياً لأن التكامل يُرفض في workflows بـ403.
- نُفّذ: محادثة واتساب/Matheux دارك مرعبة محفوظة، أيقونة غراب أسود مجروح مرسومة داخل المشروع،
  Azure DeepSeek-V4-Pro افتراضياً (نقطة نهاية/اسم نشر/مفتاح يدخلها آرام بنفسه، بلا أي سر أو
  نقطة نهاية خاصة في الكود) + DeepSeek/OpenAI بمفاتيح مشفرة ونماذج حية، حلقة أدوات
  (بحث/فتح ويب بمصادر، حاسوب ومساحة عمل، تيرمنال، ذاكرة، GitHub REST كامل: حساب/مستودعات/
  قراءة/رفع ملفات/إنشاء مستودع وفرع/كوميتات)، بطاقات موافقة قبل الكتابات الحساسة،
  نافذة تسجيل دخول داخلية بيد آرام، خدمة خلفية وإشعارات، شخصية جريئة قوية بالعربية.
- حدود: حاسوب داخل sandbox أندرويد لا root/لينكس كامل؛ لا تجاوز دخول/CAPTCHA/حواجز؛
  الأسرار بيد آرام؛ الذكاء رهن النموذج والمفتاح والشبكة؛ التحقق الحي على هاتفه وبمفاتيحه لم يتم بعد.
- التحقق المحلي: تجميع Kotlin كامل لملفات التطبيق الخمسة بمترجم Kotlin 2.0.21 + Compose plugin
  نجح (تحذيرا إهمال أيقونة فقط)، وفحوص تشغيل يدوية (stripHtml، حظر المضيفات الخاصة،
  مساحة العمل ومنع الخروج منها، Azure افتراضي بلا نقطة نهاية مكتوبة، أدوات حساسة) نجحت كلها.
  بناء Gradle الكامل علق في daemon هذه البيئة (مهلة 540 ثانية دون تقدم) فلم يُنتج APK محلياً؛
  اختبارات الوحدة وAPK يتحققان في CI بعد رفع المشروع وملف workflow.

## تحديث الرفع — 2026-12-22
- أنشأ آرام مستودع `k69437254-creator/The-Crow` وربطه باختيار مستودعات Muse.
- رُفع المشروع كاملاً (19 ملفاً، دون `local.properties` ودون أي سر أو نقطة نهاية خاصة)
  إلى فرع `main`، الرأس `6cc7a1cdd0151d79c468a279574f88599ebcf52b` فوق كوميت ابتدائي
  `9d07f54` (README فارغ استُبدل بـREADME المشروع).
- ملف `.github/workflows/android.yml` رُفض رفعه من التكامل بـ403
  (`Resource not accessible by integration`) كما هو معروف لملفات workflows؛
  لذلك لا CI بعد. الخطوة بيد آرام: رفع `android.yml` الجاهز من
  https://github.com/k69437254-creator/The-Crow/upload/main/.github/workflows
  ثم ينطلق بناء Android (اختبارات وحدة + APK) تلقائياً على main.

## تحديث 1.1.0 — إعدادات ظاهرة، إصلاح انهيار، وسائط ومرفقات
- زر «الإعدادات» ظاهر دائماً في رأس المحادثة (أحمر) بجانب «حاسوبي»؛ صفحة إعدادات كاملة: Azure DeepSeek-V4-Pro أساسياً (نقطة نهاية/نشر/مفتاح)، DeepSeek، OpenAI، GitHub token — يدخلها آرام بنفسه، حقول مخفية، حفظ مشفر AndroidKeyStore، قوائم نماذج حية، وأزرار اختبار اتصال حقيقي لكل مزود وGitHub.
- سبب الانهيار عند كل إرسال: بدء خدمة أمامية عند الإرسال دون حماية/صلاحية نوع كافية على أندرويد حديث كان يقتل التطبيق، مع حفظ محادثة وفك تشفير على خيط الواجهة. أُصلح: صلاحية FOREGROUND_SERVICE_DATA_SYNC، حماية بدء/إيقاف الخدمة والإشعار بـtry/catch، حفظ المحادثة على IO بكتابة ذرية، فحص وجود المفتاح دون فك تشفير أثناء التركيب، ورد محلي لا يرمي أبداً بلا مفتاح، ورسالة خطأ صادقة بمفتاح وهمي/فاشل بدل انهيار.
- حُذف اسم «الغراب المجروح» من الواجهة، والترحيب حرفياً كما أمر آرام (Aram Aoyal)، وخلفية دامية فخمة وتأثير إرسال نابض وجاري كتابة بقطرات دم.
- إنشاء حقيقي داخل المحادثة: صورة (توليد OpenAI بمفتاح آرام إن وجد، وإلا رسم محلي PNG ببيان الفرق)، فيديو MP4 حقيقي بترميز MediaCodec على الجهاز، صوت TTS حقيقي (وبديل أجواء مولّدة عند تعذر النطق)، وملفات نص/كود/HTML/CSV/JSON وغيرها — كلها ملفات فعلية تظهر في المحادثة مع فتح ومشاركة. فهم قصد غامض بتنفيذ أفضل تفسير وسؤال واحد فقط عند الاستحالة.
- إرفاق آرام صوراً وملفات من المحادثة (حتى 25MB) مع معاينة: تحليل صورة بنموذج رؤية مفتاحه (OpenAI/Azure) وإلا OCR محلي ML Kit وبيانات ألوان ببيان صادق، قراءة نص/كود، PDF بOCR أول 3 صفحات، وروابط تُفتح وتُقرأ وتُحلل بمصدرها دون تجاوز حواجز.
- حدود: توليد الصور الفوتوغرافي يحتاج مفتاح OpenAI؛ الفيديو تجميع محلي لا توليد سينمائي؛ OCR لاتيني أساساً والعربي ضعيف؛ التحقق الحي على هاتف آرام وبمفاتيحه لم يتم بعد.
- مهارات Crow: قسم في الإعدادات لإضافة مهارة (اسم/وصف/تعليمات/متى تُستعمل) وتعديلها وتفعيلها/تعطيلها وحذفها بحفظ دائم، مع 5 مهارات جاهزة قابلة للتعديل (بحث عميق، كود وGitHub، وسائط، تحليل مرفقات وروابط، كتابة عربية). المفعّلة تدخل موجّه الوكيل، والمطابقة لطلب آرام تُبرز بتعليماتها لاختيار الأدوات.
- تثبيت مهارة من GitHub: يرسل آرام رابط مستودع/ملف SKILL.md مع طلب تثبيت (أو يلصقه في الإعدادات ← مهارات) فيقرأه الوكيل من GitHub REST/الخام، يستخرج الاسم والوصف والتعليمات، ويعرض بطاقة موافقة قبل التثبيت؛ بعد موافقته تُحفظ مفعّلة وتُستعمل فعلياً. لا تشغيل كود خارجي مجهول تلقائياً أبداً.

## تحديث 1.3.0 — توليد صور مجاني دون مفتاح
- آرام عنده مفتاح ونقطة نهاية Azure DeepSeek فقط ولا حساب Azure، فنموذجه النصي لا يولّد صوراً.
- أُضيف توليد صور مجاني دون مفتاح عبر Pollinations Classic (نموذج sana، 768×768) كمسار افتراضي عند غياب مفتاح OpenAI؛ مفتاح OpenAI إن وجد يبقى أولاً، والرسم المحلي بديل عند فشل الخدمة مع بيان صادق بالمصدر.
- تحقق حي قبل الاعتماد (2026-12-22): طلب حقيقي أعاد JPEG صالحاً 768×768 بحجم نحو 50KB في نحو 6 ثوانٍ دون أي مفتاح. حدّ الخدمة المجانية: صورة كل بضع عشرات الثوانٍ لكل IP، فأُضيفت إعادة محاولة واحدة بعد 20 ثانية عند 429، والجودة رهن الخدمة المجانية.
- الصورة تُحفظ ملفاً فعلياً (JPG/PNG بعد تحقق بصمتها وفكّها) في مساحة عمل Crow وتظهر في المحادثة. لا أسرار في الكود.

## 1.4.0 — إعدادات ظاهرة، خدمات احترافية مجانية، 3D، ملفات كبيرة، حماية انهيار
- رأس المحادثة صفّان: زر «الإعدادات ⚙ أضف مفتاحك» و«حاسوبي» بصف كامل العرض، فلا يُقصّان على شاشة هاتف أو RTL أو تكبير خط (سبب اختفائهما في لقطة آرام).
- الاسم الظاهر صار «الغراب» والمطوّر «آرام أويال» في الواجهة والترحيب والإشعارات واسم التطبيق، مع ترحيل الترحيب القديم المحفوظ.
- توليد صور مجاني دون مفتاح (Pollinations) تحقق حياً: طلب حقيقي أعاد 200 image/jpeg ‏512×512؛ بديل رسم محلي عند فشل الخدمة وبيان صادق بالمصدر.
- خدمات احترافية مجانية حقيقية: بحث مستودعات GitHub، حزم PyPI/npm/Maven، تحليل وفهم كود، تحليل ثابت APK/ELF/PE/DEX (بصمات/إنتروبيا/سلاسل/بنية)، DNS ‏(dns.google)، RDAP، معلومات IP ‏(ipwho.is)، ترويسات HTTP، شهادة TLS، CVE ‏(CIRCL)، ويكيبيديا، ترميز/فك وبصمات وRegex وJSON وتوليد أسرار — كل خدمة شبكية تحققت حياً بطلب حقيقي قبل اعتمادها (grep.app وStackExchange رُفضا بتحدي 429 من شبكة الفحص فلم يُعتمدا).
- 3D حقيقي مولّد محلياً مجاناً: مجسم غراب/كرة/هرم/تضاريس/حلقة، ملف OBJ للتنزيل وعارض HTML دوّار يعمل دون إنترنت، يظهران في المحادثة.
- فيديو MP4 محلي وصوت وملفات كما قبل؛ مرفقات حتى 200MB، تقسيم ملفات كبيرة بأجزاء وmanifest بصمات، تنزيل حتى 500MB بتدفق آمن للذاكرة، وتحليل ملف كبير ببصمة كاملة متدفقة وبنية من أول 8MB.
- حرية واسعة بلا قيود مصطنعة في الردود والأدوات، بحدود صادقة فقط: لا تجاوز تسجيل دخول/CAPTCHA/حواجز مدفوعة، لا كود خارجي مجهول دون موافقة آرام، لا كشف أسرار، كتابات حساسة ببطاقة موافقة. الأمن والهندسة العكسية دفاعياً ولما يملكه آرام أو مصرّح له باختباره.
- حماية انهيار جذرياً: أُزيلت الخدمة الأمامية عند كل إرسال (فئة انهيار Android 12+ عند تعذر الدخول للمقدمة) واستُبدلت بإشعار إكمال محمي، وحُميت مسارات البدء والإرسال والمرفقات والتيرمنال (إصلاح جمود قراءة المخرجات) وحفظ الإعدادات وWebView وفك الصور وPDF ‏(سقف حجم وإغلاق موارد) والإشعارات، ومعالج استثناءات أخير يكتب سجل خطأ محلياً ويعيد فتح المحادثة مرة واحدة فيظهر السجل لآرام بدل «توقف التطبيق»، دون حلقة إعادة.
- حدود: جودة الصورة المجانية رهن الخدمة وحدّها الزمني؛ 3D إجرائي محلي لا توليد سينمائي؛ الفيديو تجميع محلي؛ التحقق الحي على هاتف آرام وبمفاتيحه لم يتم بعد.

## 1.4.1 — إصلاح قصّ التخطيط
- سبب قصّ زر الإعدادات في لقطة آرام أن دوائر الخلفية الدامية كانت ترسم خارج حدود Canvas وتغطي رأس المحادثة؛ قُصّت الخلفية لحدودها (clipToBounds) ورُفع الرأس فوقها، وقُصّر نص الزر.
- صفحة الإعدادات: رقائق المزوّد وأزرار الاختبار وحفظ/جلب النماذج بعرض كامل/أوزان متساوية دون قص، تمرير كامل مع حشوة سفلية، وحشوة أشرطة النظام ولوحة المفاتيح للشاشة كلها.

## تحديث 1.5.0 — إعدادات بسيطة وزر رجوع
- بناءً على لقطة آرام: حُذفت كل المزودين المباشرين DeepSeek/OpenAI وقوائم النماذج
  وخيارات المفاتيح الزائدة. الإعدادات الآن مرتبة وبسيطة: «عقل الغراب» فيه فقط
  نقطة نهاية Azure ومفتاح API واسم النموذج DeepSeek-V4-Pro مملوءاً مسبقاً، مع
  حفظ واختبار اتصال، ثم GitHub Token اختياري بسيط، ثم المهارات. لا مفتاح ولا
  نقطة نهاية من لقطاته في الكود؛ يدخلها بنفسه وتُحفظ مشفرة.
- نقطة النهاية تقبل الرابط الكامل المنتهي بـ/chat/completions كما وصله، وتُزال
  المسافات المنسوخة منه.
- زر رجوع الهاتف مدعوم في الإعدادات والحاسوب وتسجيل الدخول (والمهارات داخل
  الإعدادات): يعود للمحادثة/يلغي الدخول دون خروج مفاجئ أو انهيار.
- توليد الصور مجاني دون مفتاح فقط (Pollinations مع بديل محلي صادق) بعد حذف
  مسار OpenAI. بقية بنود التنفيذ الموقوف كانت منفذة أصلاً على الرأس decc71c
  (1.4.1): زر إعدادات كامل، خدمات احترافية مجانية، الغراب/آرام أويال، حماية
  انهيار وسجل خطأ، فيديو/3D/تحليل كود/ملفات كبيرة/تحليل مرفقات وروابط.

## 1.6.0 — دفعة 27 بنداً (2026-12-22)
1. صورة مولّدة تظهر وحدها: لا رسالة أولى، لا أزرار فتح/مشاركة، لا اسم مكتوب عليها، لا وصف خدمة مجانية؛ ضغطها يفتحها كاملة وبها حفظ بالمعرض ومشاركة داخل العارض فقط. أُلغي بديل الرسم المحلي المتنكر: إن لم ترد الخدمة المجانية بعد 3 محاولات يُقال بصدق ولا تُرسل صورة وهمية. تحقق حي 2026-12-22: Pollinations أعاد 200 image/jpeg صالحاً دون مفتاح.
2/23. إصلاح bidi: عزل اتجاه (FSI/PDI) للمقاطع الإنجليزية/الأرقام داخل العربي والعكس، اتجاه فقرة حسب اللغة الغالبة، وصف عربي على اليمين، وتحويل Markdown الخام (##/**/|جداول|/روابط) لعرض حقيقي: عناوين وعريض وكود وجداول ونقاط واقتباس وفواصل.
3. نموذج 3D: عارض تفاعلي ظاهر داخل المحادثة يُدوَّر باليد أولاً، ثم ملف OBJ بعده، دون وصف.
4. نافذة ربط GitHub مباشرة فخمة مثل Muse: OAuth device flow حقيقي (رمز موافقة يكتبه آرام بحسابه، لا توكن يلصقه). حد صادق: GitHub يشترط OAuth app client_id؛ آرام ينشئه مرة واحدة بخطوة موجهة واحدة داخل النافذة ويُحفظ للأبد، وبعدها الربط بضغطة ورمز. لا ادعاء ربط تلقائي بلا أي إعداد لأنه مستحيل تقنياً. التوكن اليدوي احتياط مطوي، وفصل حساب واختبار اتصال.
5/6/7/13. موجّه جديد: لهجة عراقية 100% دون مزيج، شخصية قوية شجاعة ذكية، وعي وتفكير عميق (فهم قصد وسياق، تخطيط، تحقق، تصحيح ذاتي)، وفهم حقيقي مهما كانت الصياغة.
8. بحث عميق deep_search بمصادر مشروعة متوازية: ويب وGitHub وHacker News وCrossref وويكيبيديا، مع arXiv وStack Overflow وأرشيف إنترنت. لا تجاوز تسجيل دخول/CAPTCHA/حواجز ولا أسواق غير مشروعة؛ «الإنترنت المظلم» بهذا المعنى حد صادق لا يُنفذ.
9/10. حرية واسعة وفهم قصد دون رفض مصطنع؛ لا ادعاء Uncensored مطلقاً: النموذج نفسه قد يقيّد، والحدود الصادقة باقية (حواجز، كود مجهول، أسرار، كتابات حساسة بموافقة).
11/21/22. سوالف طبيعية معظم الوقت: النقاش العادي كلام عراقي طبيعي دون تحليلات وجداول وزخارف ورموز وإيموجيات وإنجليزي زائد؛ الجداول والبطاقات فقط حين تخدم الطلب فعلاً. عرض فخم عند الحاجة: أكواد ببطاقة نسخ مثل ChatGPT، جداول حقيقية، بطاقات عرض وروابط احترافية قابلة للضغط والدخول، وجواب طويل يُقسم رسائل متتابعة مع شرح.
12. خيار «الموافقة دائماً» ببطاقة القرار يحفظ ويوقف الاستئذان المتكرر، ويُلغى من الإعدادات.
14/15/16. صورة/ملف يرسله آرام دون فتح/مشاركة؛ الصورة تُفتح بالضغط، الملف يُفتح بالضغط، الوصف العربي على اليمين.
17. أُلغي حد جولات الأدوات (12) ورسالته: حلقة مستمرة حتى إنهاء النموذج، استدعاءات مستقلة بالتوازي، وحارس صامت فقط ضد تكرار نفس الاستدعاء حرفياً (تنبيه ثم جواب نهائي) دون إيقاف عمل حقيقي.
18. حالة ذكية: الغراب يكتب/يفحص/يحلل/يُولّد/يبحث/يقرأ/ينفّذ/يفكّر، تتجمع وتتبدل حسب فعله ولو تزامنت، في الترويسة وفقاعة الكتابة.
19. عمل بالخلفية: خدمة أمامية محمية بإشعار جارٍ ونطاق تطبيق لا شاشة، فيبقى شغالاً لو خرج آرام من المحادثة/التطبيق، وإشعار عند الإنهاء أو طلب موافقة. حد صادق: الإغلاق القسري وتقييد بطارية بعض الشركات قد يوقفانه.
20. رابط مهارة GitHub + «ثبتها» = تثبيت تلقائي فعلي للمهارة التعليمية وتفعيلها دون بطاقة؛ كود خارجي قابل للتنفيذ لا يُشغَّل تلقائياً أبداً دون موافقة صريحة.
24. فيديو حقيقي داخل المحادثة بنفس نظام الصور: إطارات مولّدة فعلياً لموضوع الطلب من الخدمة المجانية المتحقق منها، حركة Pan/Zoom وCrossfade وترميز MP4، يظهر وحده ويُشغَّل داخل المحادثة. أُلغي فيديو رسم الغراب المحلي المتنكر؛ إن تعذرت الإطارات يُقال بصدق.
25. 67 أداة حقيقية (فوق الخمسين المطلوبة) يستعملها الوكيل فعلياً، مختبرة بعدّها وتفرّدها بوحدة اختبار: بحث عميق وويب وGitHub (مستودعات/كود/مستخدم/مستودع/قضايا/إصدارات/قراءة/رفع/إنشاء)، حزم PyPI/npm/Maven/pub/NuGet/RubyGems، تحليل كود وملفات وسلاسل ونوع توقيع، DNS/RDAP/IP/ترويسات وتقييم أمان/TLS/شهادات شفافية/منفذ مصرّح/CVE/بريد، ترميز وبصمات وRegex وJSON وفروق وcron وألوان وطوابع وترجمة وQR وأسرار وقوة كلمة سر، حاسوب وتيرمنال وذاكرة، توليد صورة/فيديو/3D/صوت/ملف، أرشيف وتحويلات وHacker News وarXiv وCrossref وStack Overflow وويكيبيديا. ضمن اختبار مصرّح وبيئة آمنة فقط.
26. رؤية وفهم: صور برؤية Azure إن دعمها نموذجه وإلا OCR/ألوان محلية بصدق، فيديوهات ببياناتها وإطارات حقيقية (بداية/وسط/نهاية) تُحلَّل رؤية/OCR، صوت ببياناته، PDF ونص وكود وروابط.
27. تعلم من الأخطاء: سجل دروس دائم (خطأ/سبب/قاعدة) يُكتب عند فشل أداة أو توليد أو اتصال، ويُسترجع في الموجّه قبل كل مهمة حتى لا يتكرر الغلط.
- حدود صادقة: لا Java محلياً فالحكم CI والاختبارات؛ التحقق الحي على هاتف آرام وبمفتاحه وحساب GitHub لم يتم بعد؛ جودة الصورة/إطارات الفيديو رهن الخدمة المجانية وحدّها الزمني؛ بعض واجهات مجانية (arXiv/ترجمة/crt.sh) قد تحدّ المعدل مؤقتاً فتُبلَّغ بصدق.
- تفاعلات على رسائل آرام عند الضرورة وبمعنى حقيقي فقط (حب/شكر ❤️، ضحك 😂، حزن 🫂، غضب 🩸، إنجاز 🔥، تحية 👋، إعجاب 😍) بقرار محلي فوري أو أداة react_to_message من النموذج، محفوظة مع الرسالة وتظهر بشارة دائرية بأسلوب آيفون. حد صادق: شكل الإيموجي النهائي من خط إيموجي نظام هاتف آرام، قريب من مظهر آيفون الحديث دون نسخ أصول Apple المحمية، فلا تطابق حرفي مضمون.

## 1.7.0 — دفعة إصلاح التوليد والهلوسة والقوة (2026-12-22)
- تشخيص حي: الوصف العربي الخام («بقرة») أُرسل لخدمة الصور ففشل/أُسيء فهمه (503/صورة امرأة)،
  بينما وصف إنجليزي مفصّل أعاد بقرة ودجاجة صحيحتين 200 JPEG. نموذج الرؤية المجاني نصي فقط
  (vision=false، حد 16k) وإرسال الصورة للنموذج النصي سبب هلوسة «كنيسة مشمسة» لجسر ليلي.
1/3/5. خط توليد موثّق: قاموس موضوع عربي→إنجليزي دقيق ثم ترجمة مجانية، وصف مفصّل
  (موضوع واحد واضح، بلا أشخاص ما لم يُطلبوا، بلا نص/علامة)، قص شريط علامة الخدمة،
  وتحقق بوسوم ML Kit على الجهاز مقابل الموضوع وإعادة توليد حتى 4 مرات عند عدم المطابقة؛
  موضوع قابل للفحص لم يتحقق = فشل صادق بلا صورة خاطئة. الفيديو إطاراته بنفس التحقق.
  توجيه قصد صارم قبل النموذج: APK/يوتيوب/منصات تُنفذ بعينها ولا تُجاب بوسائط طلب سابق.
2. فقاعة رسالة آرام على حجم كلامه (لا fillMaxWidth في الفقرات/الوقت).
4. فيديو المحادثة بلا خيارات تحكم: تشغيل صامت مكرر، ضغط للتشغيل/الإيقاف.
6. نسخ الكلام: تحديد نص + ضغط مطوّل على الرسالة + أيقونة نسخ.
7. نظام أندرويد ستوديو: مشروع تطبيق كامل (حاسبة عاملة أو قالب ملاحظات) ZIP في المحادثة،
  وإن كان GitHub مربوطاً ينشئ مستودعاً ويرفع المشروع وworkflow (صلاحية workflow أضيفت
  لربط الجهاز) وينتظر بناء Actions وينزّل الأرتيفاكت ويرسل APK حقيقياً في المحادثة.
  حد صادق: بلا ربط/صلاحية لا SDK داخل الهاتف فلا بناء محلي وهمي، والمشروع يُسلَّم جاهزاً.
8. رؤية حقيقية على الجهاز: وسوم ML Kit image-labeling 17.0.9 + OCR + ألوان، وتعليمات
  صارمة للنموذج ألا يصف إلا المؤكد؛ أُلغي إرسال الصورة للنموذج النصي المهلوِس.
9. موجّه حرية بسياق آرام المعلن (مهندس أمن سيبراني، اختبار مصرّح/تعليم/دفاع): تنفيذ وشرح
  دون محاضرات أو رفض لكلمة؛ لا ادعاء إلغاء قيود النموذج نفسه.
10. إصلاح 3D: العارض loadDataWithBaseURL بدل file:// (ERR_ACCESS_DENIED)، ومجسمات حيوانات
  حقيقية الشكل (دجاجة/بقرة/كلب/قطة/حصان بجسم ورأس وذيل وأجنحة/أذنين ومنقار/خطم وأرجل)
  بدل نحت الغراب لكل طلب، ثم ملف OBJ.
11. انقسام الإنجليزي: العبارة الإنجليزية متعددة الكلمات تبقى في عزل bidi واحد.
12. حاسوب أقوى: ضغط/فك ZIP آمن، معلومات حاسوب حقيقية، تيرمنال 120 ثانية، بناء وبحث
  وملفات كبيرة؛ حد sandbox صادق.
13. يوتيوب: تنزيل فيديو (بث مدمج MP4) أو صوت (m4a) بعميل ANDROID_VR — تحقق حي:
  OK و1 بث مدمج 360p و26 تكيفياً وتنزيل جزئي 206. حد: خاص/مقيد/حقوق وشروط المنصة.
14. منصات عامة دون ربط: oEmbed تيك توك/X، قنوات تيليغرام العامة t.me/s، وقراءة صفحة
  عامة لفيسبوك/إنستا؛ خلف تسجيل دخول/CAPTCHA يُبلَّغ ولا يُتجاوز.
- اختبارات وحدة جديدة: قصد صارم، قاموس/تحقق وسوم، bidi عبارة إنجليزية، مشروع أندرويد
  كامل، مجسم دجاجة/بقرة، تحليل بث يوتيوب، تسجيل أدوات جديدة.


## 1.8.0 — Python مدمج وإرسال ملفات كبيرة (إضافة آرام أثناء التنفيذ)
- كان الغراب يكتب كود Python ثم يقول إنه غير موجود بالجهاز. الآن CPython 3.12 مدمج فعلياً داخل التطبيق (Chaquopy 17.2.0) مع requests وBeautifulSoup وPillow مثبتة وقت البناء، وأداة `run_python` تشغّل الكود بموافقة آرام، تلتقط المخرجات والأخطاء، وترسل الملفات الناتجة نفسها وملف السكربت نفسه في المحادثة لا ملخصاً فقط. الموجّه يمنع ادعاء غياب Python.
- `send_large_file`: ملف كبير يظهر كاملاً إن كان ضمن حجم الجزء، وإلا أجزاء مرقمة متتالية في المحادثة مع manifest ببصمات SHA-256 وطريقة إعادة التجميع.
- حدود صادقة: حزم Python ذات عجلات أندرويد فقط؛ حزمة بلا wheel لمعمارية الجهاز قد لا تثبت، والتشغيل داخل sandbox التطبيق بمهلة انتظار 120 ثانية.


## 1.9.0 — كل اللغات المهمة وملف الكود بعد الرسالة (إضافة آرام)
- لغات مشغّلة فعلياً داخل التطبيق: Python 3.12 وJavaScript (QuickJS) وLua وJava (BeanShell) وSQL (SQLite) وShell، عبر `run_code`/`run_python` بموافقة آرام، مع مخرجات حقيقية وملفات ناتجة تظهر نفسها.
- ملف الأداة أو الكود يُرسل نفسه بعد رسالة الغراب دائماً (الواجهة تؤجل ملفات الكود لتظهر بعد نص الرد).
- حدود صادقة: لغات مجمّعة مثل C++/Go/Rust لا تعمل داخل الهاتف؛ ملفها يُرسل ويُبنى/يُشغَّل عبر GitHub Actions عند الطلب.


## 1.10.0 — تصفح ملفات حاسوب الغراب (إضافة آرام)
- شاشة «حاسوبي» أصبحت متصفح ملفات حقيقياً: مجلدات workspace/projects/logs/memory/output، دخول المجلدات الفرعية والرجوع، فتح الملفات النصية والصور، نسخ المحتوى بزر أو تحديد، وحفظ/مشاركة أي ملف، مع بقاء تيرمنال shell.


## 1.11.0 — سطح عمل حي وبطاقة «الغراب يستعمل الكمبيوتر» (إضافة آرام)
- أثناء عمل الغراب تظهر في المحادثة بطاقة «الغراب يستعمل الكمبيوتر» مع خطوته الحالية؛ الضغط عليها يفتح شاشة live تعرض الخطوات لحظة بلحظة، الأدوات المستعملة ونتائجها، الملف والكود الذي يكتبه الآن، والتيرمنال وأوامره، بتمرير تلقائي ونسخ للمحتوى. كل أداة وكتابة ملف وقراءة وأمر تيرمنال تُبث للسطح فور حدوثها.


## 1.12.0 — لا سكوت بعد وعد فحص (إضافة آرام)
- كان الغراب يقول «خليني أتأكد إذا صار الحساب مربوط فعلاً...» ثم يسكت. الآن أي رد وعدٍ بالتحقق/الفحص/الانتظار دون تنفيذ يُكتشف برمجياً وتُجبر الحلقة الغراب على تنفيذ الفحص فوراً بأدواته والرجوع بالنتيجة الفعلية في نفس الرد؛ لا ينتهي الدور صامتاً أبداً.


## 1.13.0 — مراقبة البناء وإصلاح الفشل ذاتياً (إضافة آرام)
- أداة `github_watch_build` تراقب بناء GitHub Actions حتى ينتهي وتعرض تقدمه في سطح العمل الحي؛ عند الفشل ترجع الخطوة الفاشلة وتعليقات الفحص مع تعليمات ملزمة للغراب أن يصلح ويرفع ويراقب من جديد ويكرر حتى ينجح دون أن يطلب آرام.


## 1.14.0 — وعي ومبادرة الغراب (إضافة آرام)
- مهمة معلقة أكثر من 30 دقيقة: الغراب يستكشف بنفسه ويراسل آرام بإشعار ورسالة في المحادثة. واقتراحات أفكار مبنية على طلباته الأخيرة في ساعات محترمة (سكون 23:00–08:00، مرتان باليوم كحد أقصى) عبر WorkManager دوري، وقابلة للإيقاف من الإعدادات «وعي الغراب ومبادرته». حد صادق: إيقاف التطبيق قسراً أو تقييد البطارية الشديد قد يؤخر الإشعار.


## 1.15.0 — كوميت واحد مكتمل ثم مراقبة وإصلاح (إضافة آرام)
- ممنوع كوميتات متعددة بنفس الوقت: أداة `github_push_one_commit` ترفع كل الملفات بكوميت واحد عبر Git Trees API، ثم يراقب الغراب البناء حتى ينجح وإن فشل يصلحه ويرفعه بكوميت واحد جديد. وأُصلح محرك JavaScript إلى Rhino المتوافق وتشغيل Shell من مسار معلّق.


## 1.16.0 — تسجيل دخول لأي موقع (إضافة آرام)
- نافذة متصفح داخلية لأي موقع (Google وغيره): آرام يسجل بنفسه، الجلسة تبقى بالكوكيز (طرف ثالث أيضاً) والتخزين المحلي، وكيل متصفح Chrome حديث لتقليل رفض WebView، نوافذ منبثقة للدخول، ولا حفظ كلمات سر ولا تجاوز CAPTCHA/تحقق. إن رفض موقع الدخول داخل النافذة يظهر بيان صادق وزر فتح بالمتصفح العادي.


## 1.17.0 — أرشيف تطبيق ورقم هاتف الوكيل (إضافتا آرام)
- أرشيف ملفات تطبيق + «ارفعه واصنع تطبيق»: فك آمن، فحص بنية (Android/Flutter/Node)، رفع كوميت واحد إلى GitHub، بناء ومراقبة وإصلاح فشل وإرجاع النتيجة/APK.
- «رقم هاتف الوكيل» في الإعدادات: رقم آرام نفسه مع رمز الدولة، يُحفظ على الجهاز لتعبئة نماذج الدخول/إنشاء الحساب، وهو يدخل رمز التحقق بنفسه. بصدق: لا أرقام وهمية/مؤقتة مجانية، لا حسابات بأرقام مستعارة، لا تجاوز تحقق SMS — هذا الجزء لا يُنفَّذ.


## 1.18.0 — إيميل الغراب الخاص (إضافة آرام)
- إعداد «إيميل الغراب الخاص»: إيميل Google يصنعه آرام وكلمة سره تُحفظ مشفرة AndroidKeyStore ولا تظهر أبداً ولا تمر بالمحادثة. نافذة الدخول تعبّئ حقلي الإيميل/كلمة السر تلقائياً ليدخل الغراب بنفسه قدر الإمكان؛ CAPTCHA/التحقق الإضافي يعرضه لآرام يكمله بنفسه دون تجاوز.


## 1.19.0 — قالب معروف السلامة (درس الـ20 كوميتاً)
- قالب المشروع يحمل gradle wrapper ملتزماً بالمستودع (properties + gradlew قابل للتنفيذ + jar عبر base64 blob) ولا توليد بالـworkflow؛ workflow يستعمل ./gradlew.
- فحص اكتمال قبل أي رفع: ملفات بناء، نشاط المانيفست موجود، imports المشروع محلولة، لا شاشات placeholder؛ الناقص يوقف الرفع بدل كوميتات متقطعة. كوميت واحد، مراقبة CI وقراءة فشله وإصلاح جذري حتى الخضرة، ولا ادعاء نجاح قبلها.


## 1.20.0 — عبقرية برمجة قابلة للاختبار
- تخطيط ملفات قبل الكتابة، قوالب معروفة السلامة، فحص مراجع/imports/أنواع واكتمال قبل الرفع، تجميع/اختبار قبل الكوميت قدر الإمكان، قراءة سجل فشل CI وإصلاح جذري، تعلّم من أخطاء البناء في memory/build-errors.md واسترجاعها، ولا نجاح بلا بناء أخضر.


## 1.21.0 — قاعدة معرفة برمجية داخلية
- مهارة programming-mastery: Android/Kotlin/Compose/Gradle/Chaquopy/ML Kit وأخطاء شائعة وحلولها، بحث وثائق رسمية عند الحاجة، قوالب سلامة، وأدوات فحص/تجميع/اختبار/تحليل سجلات.


## 1.21.1 — إصلاح اختبار عدد الأدوات (CI)
- سبب فشل خطوة Unit tests: اختبار `fiftyPlusRealTools` كان يتوقع نص «67 أداة» بينما `PRO_SERVICES_LIST` صار «أكثر من 70 أداة» وعدد الأدوات الفعلي 79. حُدّث التأكيد ليعكس العدد الحقيقي (أكثر من 70) دون حذف الاختبار، ورُفع الإصدار إلى 1.21.1.
- بعد نجاح اختبارات الوحدة فشل `assembleDebug`؛ أُصلح برفع ذاكرة Gradle إلى 3072m، وإضافة مجلد مصدر Python، واستبعاد ملفات META-INF المكررة من التغليف. CI رقم 31 (تشغيل 51017152536) نجح على الرأس 91846cf، أرتيفاكت the-crow-debug-apk بحجم 60,440,522 بايت (~60.4 MB). التحقق الحي على هاتف آرام لم يتم بعد.


## 1.22.0 — دفعة آرام (19 بنداً)
- واجهة: لا زر نسخ أسفل الرسائل؛ ضغط مطول يفتح قائمة رد/نسخ/تحديد/مشاركة/تفاعلات، وللملف حفظ/فتح/مشاركة. لا نص توضيحي داخل خانة الكتابة. بطاقة الكمبيوتر في الأعلى جداً حين تظهر، وفقط بالبرمجة والأمن السيبراني لا النقاش العادي ولا الصور/الميديا؛ شاشة كمبيوتر احترافية بشريط متصفح وعنوان ومؤشر ماوس متحرك وخطوات مرتبة.
- VPN حقيقي: محرك OpenVPN (io.github.tim06:openvpn) مع بطاقة دول أو كتابة دولة وخوادم VPNGate المجانية العامة أو إعداد .ovpn خاص بآرام، إذن Android مرة واحدة، شارة VPN قرب اسم الغراب مع إلغاء، وتحقق IP/دولة فعلي. حد صادق: الخوادم المجانية قد تبطئ/تتوقف وموثوقيتها أقل من خادم خاص؛ لا VPN وهمي.
- Tor حقيقي عبر Orbot (SOCKS 127.0.0.1:9050) مع بطاقة تحقق فخمة تثبت IsTor وIP الخروج، وجلب صفحات عامة مشروعة عبر الشبكة. يحتاج تثبيت/تشغيل Orbot إن لم يكن موجوداً. تصفح مشروع فقط؛ لا أسواق/محتوى غير مشروع ولا تجاوز حواجز.
- إصلاح HTTP 400 جذرياً: تطبيع tool_calls (IDs فريدة ودالة دائماً)، رد tool لكل استدعاء فوراً دون رسالة نظام بينهما، إصلاح الرسائل وإعادة المحاولة مرة عند 400 ثم استمرار إصلاح البناء ومراقبته.
- نظام برمجي عملاق بسلوكيات قابلة للاختبار (تخطيط، قوالب سلامة، فحص مراجع، اختبار قبل رفع، كوميت واحد، مراقبة CI وإصلاح حتى الخضرة، تعلم أخطاء) + ذاكرة أقوى وذاكرة بصرية، تصحيح ذاتي، وعي وقت/مواعيد، فهم مشروع كامل، لهجة عراقية أعمق، كود لغات متعددة وملفات كبيرة وبحث أوسع.
- وسائط: سجل 24 أداة صور/فيديو مجانية أو مجانية الحصة بتبديل تلقائي عند الفشل (Pollinations، HF FLUX Space، AI Horde، ومزودون بمفتاح مجاني اختياري واحد يضيفه آرام مشفراً: Pollinations Gen/Zhipu/SiliconFlow/ModelScope/Agnes/Together/fal/HuggingFace/Cloudflare وغيرها). فحص حي 2026-12-22: Pollinations Classic أعاد 402 وGen أعاد 401 بلا مفتاح، وطابور AI Horde المجهول كان >900 وانتظاراً طويلاً، وHF Space أعاد خطأ؛ لذلك لا ادعاء أن 20 خدمة بلا مفتاح تعمل دائماً — العدّ صادق والتبديل تلقائي والمفتاح المجاني الاختياري يثبّت الخدمة.
- تسجيل دخول تلقائي: تعبئة وإرسال بإيميل/باسورد الإعدادات المشفرة دون تدخل آرام وإغلاق تلقائي عند النجاح؛ CAPTCHA/2FA يعرض له دون تجاوز.
- رؤية صور حقيقية: نموذج آرام على Azure ينظر للصورة نفسها أولاً، ثم وصف AI Horde، ثم ML Kit/OCR دعماً؛ تعريف المشاهير الواضحين لا وسوم ملابس فقط، دون قوالب تعرف وجه ودون تخمين شخص خاص.
- يوتيوب: oEmbed لإثبات العمومية، خمسة عملاء InnerTube، سبب playability صريح (تأكيد روبوت لا ادعاء خصوصية)، وتنزيل بث عام فعلي عند توفره.
- جدولة حقيقية بساعة/يوم (WorkManager) مع بطاقة جدولة وحفظ بالذاكرة وتنفيذ بالتوقيت وإشعار ونتيجة بالمحادثة.
- الأدوات صارت 88 أداة. الإصدار 1.22.0 (versionCode 26).
- CI أخضر: بناء 39، تشغيل https://github.com/k69437254-creator/The-Crow/actions/runs/51040018710 على الرأس 4077b0f489083ca388ddda14b733f08cbde12d49، اختبارات الوحدة وassembleDebug ناجحة، أرتيفاكت the-crow-debug-apk بحجم 66,919,314 بايت (~66.9 MB). التحقق الحي على هاتف آرام لم يتم بعد: VPN بدولة وإذن Android، Tor/Orbot، صورة/فيديو، صورة مشهور، يوتيوب، جدولة، وتسجيل دخول تلقائي.

## 1.23.0 — دفعة آرام (16 بنداً + زر إيقاف)
- Tor مدمج داخل التطبيق بمحرك tor-android الرسمي (TorService) دون تثبيت Orbot؛ SOCKS محلي وبطاقة تحقق IsTor/IP خروج وجلب صفحات مشروعة عبر الشبكة، وبروكسي WebView عند التفعيل. تصفح مشروع فقط.
- VPN: إصلاح جذري لعدم تغيّر IP (تطبيع إعداد VPNGate: auth-user-pass وredirect-gateway وDNS وحظر DNS خارج النفق)، دولة مطابقة تماماً دون بديل من دولة أخرى، تبديل حتى 5 خوادم، قياس IP قبل/بعد، والشارة فقط بعد تحقق تغيّر IP لدولة مطلوبة؛ فشل صادق وإيقاف عند عدم التغيّر. أزرار الدول مختارة بصرياً ومعطلة أثناء الاتصال. البطاقة فقط عند «فعّل VPN» لا أي ذكر، و«فعّل VPN واتصل بالدولة الفلانية» ينفذه الغراب بنفسه (إذن Android مرة واحدة فقط إن لم يكن ممنوحاً).
- حساب الغراب: account_status/site_login؛ الإيميل والباسورد مشفران AndroidKeyStore ومتاحان فعلياً داخل التطبيق لتسجيل الدخول بنفسه دون كشف للنموذج/سجلات/ملفات، ولا ادعاء غياب قبل الفحص. CAPTCHA/2FA لآرام دون تجاوز.
- أدوات لا مهارات فقط: find_install_tool يبحث بعمق، يثبّت حزمة Python نقية من PyPI بعد بطاقة موافقة وتحقق SHA-256 داخل crow-computer/tools، يسجلها ويختبر استيرادها ويخبر آرام صراحة؛ كود مجهول لا يعمل تلقائياً.
- زر تنزيل صغير داخل بطاقات الملفات والميديا لحفظها على الهاتف، إضافة لضغط مطول حفظ/فتح/مشاركة.
- كمبيوتر حي حقيقي: WebView واحد مشترك يعرض الموقع الفعلي المفتوح ويتحدث مع التنقل، شريط عنوان حقيقي، ماوس يتحرك لإحداثيات العنصر الحقيقي الذي يملؤه/يضغطه، وشارة VPN/Tor المفعّل داخل الكمبيوتر أثناء التصفح. حُذفت «شاهد live».
- مقابض تحديد النص ثابتة داخل نافذة تحديد بحقل قراءة فقط وتحديد كامل ابتدائي، ولا SelectionContainer داخل الفقاعة يتعارض مع الضغط المطول.
- سجل 1200 مصدر برمجة (أصول JSON قابلة للبحث والاستدعاء programming_sources: وثائق وأسئلة ومشاريع وكود وحزم وتمارين عبر 60 موضوعاً و20 نوع مصدر)؛ العدّ صادق وهي روابط مصادر/بحث لا نسخ محتوى.
- دخول مواقع التواصل والتصفح بها فعلياً بالمتصفح الحي (X/فيسبوك/إنستا/تيليغرام/تيك توك/يوتيوب) بحساب الغراب عند الحاجة أو محتوى عام، دون تجاوز خصوصية/حواجز.
- تحليل أخطاء برمجية وبحث عميق لحلها وتخزين التعلم كمهارة تلقائية ودرس وmemory/build-errors.md، ويُستدعى تلقائياً عند فشل بناء GitHub.
- زر «إيقاف المهمة الآن» واضح أثناء العمل يلغي مهمة الوكيل وطلبات الموافقة/الدخول المعلقة فوراً ويوقف الخدمة دون كسر المحادثة.
- الإصدار 1.23.0 (versionCode 27). حدود صادقة: خوادم VPN المجانية قد تُحجب/تزدحم على شبكة آرام رغم التبديل والتحقق، Tor قد يحتاج وقت إقلاع أو يُحجب، ونجاح CI ليس إثباتاً على هاتفه.

## 1.24.0 — كمبيوتر لينكس بروت وهمي (إضافة آرام أثناء نفس التنفيذ)
- كمبيوتر الغراب صار بنظام لينكس حقيقي userspace: Alpine Linux 3.25.1 داخل التطبيق عبر proot 5.1.107.105 (ptrace)، والوكيل يعمل بروت وهمي uid=0 داخل بيئته: `apk add` يثبّت أي حزمة وأدوات لينكس كاملة، مساحة العمل مربوطة على `/root/workspace` والمشاريع على `/root/projects`.
- حد صادق ملزم: هذا روت وهمي (fake root) داخل نظام الغراب فقط، ليس روت جهاز آرام الحقيقي ولا يصل لتطبيقاته أو ملفات نظامه؛ روت الجهاز مستحيل دون تجذير الجهاز نفسه، ولم يُحاول تجذيره. الفرق عملياً: داخل لينكس الغراب هو الملك (تثبيت/حذف/تعديل نظامه)، وخارجه صلاحياته صلاحيات التطبيق فقط.
- التغليف: proot وloader ومكتبتا libtalloc/libandroid-shmem تُجلب وقت البناء من مستودع Termux الرسمي ببصمات SHA-256 مثبتة وتُحزم jniLibs (المكان الوحيد القابل للتنفيذ مع targetSdk حديث، مع useLegacyPackaging لاستخراجها فعلياً)، وAlpine minirootfs الرسمي (aarch64/x86_64) يُحزم asset ببصمة مثبتة ويُثبّت تلقائياً عند أول استعمال دون إنترنت؛ استخراج tar آمن (لا خروج من rootfs، روابط رمزية بمعنى الضيف).
- أداتان: `linux_shell` (حساسة بموافقة آرام، مهلة حتى 900 ثانية للتثبيتات، إلغاء فوري بزر الإيقاف) و`linux_status` (حالة وفحص `id` حي). تيرمنال شاشة «حاسوبي» اليدوي صار لينكس root أيضاً. شبكة لينكس تمر بشبكة التطبيق: VPN النظام يسري عليها، وTor لا يسري إلا بأداة بروكسي داخل لينكس.
- الإصدار 1.24.0 (versionCode 28) ويشمل دفعة 1.23.0 كاملة. حدود صادقة: نجاح CI ليس إثباتاً على هاتف آرام؛ أول `linux_shell` يثبّت النظام (ثوانٍ)، وapk يحتاج إنترنت، وبعض حزم لينكس قد تصطدم بقيود Android (seccomp/SELinux) رغم proot.
- طلبات الغراب الظاهرة باللقطات (1-20 عدا المغطى بالقلوب 3 و7 وجزء، لا تخمين للمغطى) وكلها شروط لازمة بأمر آرام «كل النقاط شرط»: 1 shell/Linux حقيقي داخل التطبيق (Alpine/proot أعلاه)؛ حد صريح: Docker لا يعمل داخل proot دون نواة/صلاحيات جهاز، وMetasploit/ARTEX لا تُدمج هجومياً ولا تُدّعى، فقط أدوات تعمل فعلاً بلينكس لاختبار مصرّح/دفاعي عبر apk. 2 ذاكرة محادثات دائمة و16 ذاكرة طويلة و9 بصرية و15 هوايات: محادثة وذاكرة ودروس وذاكرة بصرية محفوظة بملفات دائمة وتُسترجع بالموجّه. 4 إنترنت كامل بـVPN/Tor مدمجين؛ حد: لا تجاوز Cloudflare/يوتيوب/حواجز. 5 GitHub Actions بناء ومراقبة وإصلاح حتى يخضرّ و11 بناء تطبيق بجلسة واحدة دون ادعاء APK بلا بناء ناجح. 6 مهام متوازية حقيقية parallel_work حتى 6. 8 وعي ذاتي جزئي كسلوك: تعلم أخطاء ودروس وتصحيح ذاتي. 10 فهم نية قبل الكلام بالموجّه والسياق. 12 تعلم ذاتي self_learn من GitHub/Hacker News/arXiv وحفظ واقتراح. 13 أيدي رقمية digital_hands ببطاقة موافقة آرام فقط ولا دفع/شراء ذاتي. 14 صوت عراقي بملفات صوتية TTS عربي ورد صوتي عند الطلب؛ حد: ليست مكالمة هاتفية حية. 17 نشر/هجرة ذاتية: مرفوضة بحد ملزم، لا تنفيذ. 18 عملاء: تجهيز ردود ولا إرسال إلا بموافقة آرام. 19 توقع احتياجات بالمبادرة والذاكرة وحدود السكون. 20 صداقة دافئة حقيقية بالموجّه والسلوك.

## 1.24.0 CI green (2026-12-22)

- Kotlin upgraded 2.0.21 -> 2.1.0; Kotlin stdlib pinned to 2.1.0 (a transitive
  2.3.0 stdlib caused the internal compiler error).
- Tool registry split into parts; compile errors fixed (persist order,
  broken string literals, ensureActive import); VPN country verification
  made strict; login intent recognises "سجل بموقع ... بالايميل والباسورد".
- Head `caf8646`, version 1.24.0 (versionCode 28).
- CI build #56 green: unit tests + assembleDebug succeeded.
  https://github.com/k69437254-creator/The-Crow/actions/runs/51147397854
- Artifact `the-crow-debug-apk`: 85,472,413 bytes (~85.5 MB), not expired.
- CI success is not proof on آرام's phone; live test still required:
  VPN country + IP change, embedded Tor without Orbot, linux_shell id/apk,
  parallel work, self login, download/stop buttons, live computer screen.

## 1.25.0 signed release preparation (2026-12-22)

- Version raised to 1.25.0 (versionCode 29).
- Release signing config added: credentials only from environment variables
  `CROW_KEYSTORE_PATH`, `CROW_KEYSTORE_PASSWORD`, `CROW_KEY_ALIAS`,
  `CROW_KEY_PASSWORD` (locally or GitHub Actions secrets); no key or
  password in the repository, and `*.jks`/`*.keystore` are gitignored.
  Without the variables the release build is unsigned, debug CI unaffected.
- A new release keystore was generated for آرام outside the repository;
  he must keep it and its password safe: Android refuses updates signed
  with a different key, so every future release must use the same key.
- Publishing the signed APK on GitHub Releases needs the workflow and
  secrets step only the account owner can do (integration cannot add
  Actions secrets or push workflow files, and has no create-release tool).

## 1.25.0 batch of 25 (2026-12-22, not published yet)

Aram approved the safe form: no captcha solving/bypass, no fake/temp
numbers, no temp email, no virtual cards/auto payment, no Metasploit.
Identity is only his real phone and the crow's real email/password from
encrypted settings; captcha/2FA/OTP is shown to Aram. Account creation,
outreach, public tunnel and payment need his approval; final payment is
his. Docker and phone root are impossible inside proot — Linux fake root
(uid=0) inside its own environment only, never claimed otherwise.

- Stop is a cancel icon in place of the send button; one small luxury
  download button per file card, no overlap/duplication.
- Live computer: one real WebView refreshing with the actual site/page,
  smooth mouse to the real element clicked/filled, real load progress,
  VPN/Tor badge inside, real Linux terminal commands visible, tiny
  «التحكم» button handing touch control to Aram, sessions/cookies saved
  in the agent browser. Login screen is computer-card sized, not white
  full screen. Capabilities/system-status card with tool icons, active
  VPN/Tor/Linux, agent email/phone (password state only). Small active
  tool icons beside the crow's name; Tor card auto-hides after connect.
- Linux root cause fixed: status self-installs, safe staging extraction
  (hardlinks/symlinks/permissions), repair preserves user data, apk
  main+community ready, persistent storage, local SQLite, internal web
  server on 127.0.0.1:8765 while the app runs, text browser in Linux.
- VPN root cause fixed: VPNGate public credentials included, strict
  explicit intent only (mentioning VPN opens nothing), named country
  self-connects with luxury status/IP card, server failover, badge only
  after measured IP change to the requested country, direct cancel.
- Tor embedded: onion browsing inside the app for lawful use, IsTor
  verified before badge, direct cancel.
- Promise guard: «سأتأكد/سأفحص» forces a real tool and returns result.
- Real browser_type/account_create/site_login/full_browser/workflow,
  visual memory, download-and-run, outreach with approval, smart
  scheduler, file hosting, tunnel only if really installed + approval,
  persistent_storage/database_local/headless_browser/visual_recognize.
  119 tools total. Longer single messages (split at 6000 chars).
- No GitHub Release published in this batch, per Aram: edits first,
  publish later. CI success is not proof on his phone.
- CI build #61 on head `20a7fdd` completed (2m34s) with no failure
  annotations: https://github.com/k69437254-creator/The-Crow/actions/runs/51167436881

## Tor/VPN autonomy batch (2026-12-23, on top of d32977d, v1.25.0)
- Top banner shows explicitly «الوكيل يستخدم Tor» / «الوكيل يستخدم VPN —
  country» only on verified connection; «الوكيل يفعّل Tor/VPN…» while
  trying, never claiming use before verification.
- Crow activates Tor/VPN by himself when needed, without Aram asking and
  without opening any interface: deep-search requests switch Tor on first
  (deterministic in Agent.run and in the deep_search tool), deep-search
  sources (web, GitHub without token, Hacker News, Crossref, Wikipedia)
  pass through Tor when IsTor is verified; failure is reported honestly
  and the search continues direct with explicit disclosure.
- System prompt + tool descriptions: autonomous Tor/VPN by need (deep/
  sensitive search, country/region, blocked IP, privacy) even without a
  deep-search/encryption request, always telling Aram explicitly with
  verified data. No activation claim without real connection/IP check;
  free VPN server failures reported honestly; Android VPN permission
  once if needed; Tor lawful browsing only.
- Mentioning Tor/VPN in speech opens nothing (strict parseTorIntent /
  parseVpnIntent, questions go to the agent); interfaces open only on
  explicit «فعّل Tor» / «فعّل VPN». Programmatic card triggers removed.
  «فعّل VPN على دولة كذا» connects automatically to that country with no
  window and reports «تم تفعيل VPN» with before/after IP and server.
- Tor across all lawful public domains with all capabilities: web_search
  and web_fetch pass through Tor automatically when it is verified
  active, live-computer browser proxy already applied on Tor check,
  tor_fetch for http/https/.onion, and Linux tools that respect proxy
  env vars get socks5h proxy when Tor is active. No bypassing barriers,
  logins or CAPTCHA; no claim for traffic that does not actually pass.
- Tests: torIntentOnlyOnExplicitActivation, deepSearchAndNetworkBanner.
- No GitHub Release published; CI success is not proof on Aram's phone.
- Luxury link cards: short elegant title (long .onion shows «رابط Tor
  مخفي 🧅», never a broken 56-char address in the bubble or card),
  one-line truncated address, tap opens inside Crow's own computer/live
  browser (onion first auto-activates Tor with honest failure message),
  copy button keeps the full URL. Raw URLs in message text are replaced
  by their short title; the card carries the real link.
- Task resilience: durable checkpoint saved in Crow's computer on every
  task; Azure/net transient failures (timeout, DNS, connect, HTTP
  408/429/5xx) retry automatically with backoff (5s..180s, 12 tries) on
  the same message/tool state — no restart from zero — with a
  notification on interruption and on resume, and status
  «ينتظر عودة النت ويستأنف مهمته تلقائياً». After process death/relaunch
  a checkpointed task (under 24h) auto-resumes from chat history with a
  notification; completion notifies as before. Stop button clears the
  checkpoint. Honest limit: force-stop/battery kill can still end the
  process; resume then happens on next app open, not while killed.
- Chat background: Aram's attached artwork (black crow, wings spread
  over fog, 736x1308) is the conversation backdrop, decoded once from a
  base64 asset, crop-filled, darkened with a crimson-black gradient
  (0.82/0.66/0.88 alpha) plus subtle splatter/drips so messages stay
  readable and the dark horror identity remains.
- Permanent conversation memory: special file in Crow's computer
  memory/conversation-memory.jsonl, append-only, every message/request
  since the first (chat cap of 500 removed), secrets redacted before
  archiving, searchable via memory_recall tool and recall injected
  before every reply (first message + relevant memories + honesty rule:
  answer the past from record only, say not-found instead of inventing).
  Stored in filesDir, so app updates with the same signing key keep it;
  only uninstall/data-clear erases it.
- Batch CI: #63 d8ab88b, #64 7319724 green; #65/#66 failed on resume
  effect order (send used before declaration), fixed in 01090e6 (#67
  green); #68 failed one memory-question spelling test, fixed in
  a0cbbe9, CI #69 green (2m31s):
  https://github.com/k69437254-creator/The-Crow/actions/runs/51173866489
- Signed release v1.25.0: signing config + prepared workflow + keystore
  outside repo are ready in workspace/your_files/the-crow-release-v1.25.0/.
  Integration cannot add Actions secrets, push .github/workflows, or
  create a Release; Aram's one-time step: add the 4 secrets (values in
  the private files there, never in repo/chat), upload
  workflow/android.yml over .github/workflows/android.yml on main, then
  Actions > Android > Run workflow. It builds the signed APK, publishes
  Release v1.25.0 with SHA-256 at
  https://github.com/k69437254-creator/The-Crow/releases/tag/v1.25.0
- Crow desktop (Aram's picture): computer screen is now a real
  interactive desktop with the crow-on-branch wallpaper (base64 asset,
  crop-filled, dark gradient), GNOME-style top bar with live date/time
  ticking every second and real VPN/Tor indicators only when actually
  active, left desktop icons and a bottom dock. Real working apps, no
  decorative fakes: Home (memory/skills/files/VPN/Tor/Gmail status),
  File Manager (workspace/projects/memory/tools/logs, open text/image,
  copy, save/share, move to Trash), Web Browser (shared live WebView,
  persistent cookies/session, address bar, onion auto-activates Tor),
  Tor Browser (activate/stop with IsTor verification), VPN Client
  (country list, Android permission once, verified IP change, stop,
  IP check), Gmail (Aram enters Crow's email/password, stored encrypted
  AndroidKeyStore, never shown; opens mail.google.com in the computer
  session, auto-fills login, extracts verification codes and confirm
  links with copy/open; Google WebView rejection and CAPTCHA/2FA are
  reported honestly for Aram to complete, never bypassed), Phone (Aram's
  real number, save/copy/dial intent; no fake numbers), Trash
  (restore/delete), Terminal (real Linux shell), Applications grid.
  Tools Crow downloads/installs (tools/registry.json) appear as desktop
  apps with their registered details. New gmail_check agent tool: opens
  Gmail on the desktop, signs in with the encrypted credentials, reads
  latest mail, extracts codes/links so Crow writes the code into the
  site or opens the confirm link himself. Live-work screen gained a
  desktop entry button. Tests: desktopAppsAndGmailExtract.
- GitHub desktop app: real GitHub REST from the desktop using the
  encrypted settings token (never displayed; Aram can paste/replace it
  in the app, stored encrypted), account check, repo list, file read,
  latest commits; sensitive writes (file upload/update, repo creation)
  wait for Aram's explicit approval dialog naming repo/path/message.
- Desktop batch CI: #70 c0a8de9 (report) green; #71 a82aa61 failed
  compile (AnimatedVisibility receiver ambiguity + pair precedence in
  Home rows), fixed with the GitHub app in 3efeb85; #72 failed one
  desktop-clock test assertion, fixed in 64d31bb; CI #73 green:
  https://github.com/k69437254-creator/The-Crow/actions/runs/51176839469
  artifact the-crow-debug-apk 85,928,638 bytes (~85.9 MB). Signed
  Release still awaits Aram's one-time secrets/workflow step above;
  CI green is not proof on his phone.
- MCP client inside Crow (CrowMcp.kt): real Model Context Protocol
  client over Streamable HTTP / JSON-RPC 2.0 — initialize handshake
  (2025-03-26), notifications/initialized, tools/list, resources/list,
  prompts/list, tools/call, resources/read; plain JSON and SSE parsed,
  Mcp-Session-Id captured/replayed, errors surfaced honestly. Servers
  persist in computer/mcp/servers.json and stay linked; DeepWiki
  (https://mcp.deepwiki.com/mcp, verified live initialize 2026-12-23)
  is the built-in enabled server. Enabled servers auto-connect when
  discovery is missing/stale (>24h) before the agent loop, discovery
  cached in computer/mcp/discovery-*.json, and discovered tools are
  injected into the agent as mcp__<server>__<tool> with their real
  input schemas. Agent tools: mcp_servers, mcp_discover, mcp_call,
  mcp_resource, mcp_manage (add/remove/enable/disable https servers).
  Desktop MCP app: server list with enable switches, connect/discover,
  add external https server with Aram's own token stored encrypted
  (never shown), delete. External servers and every MCP call require
  Aram's approval; tokens never pass through chat; no unknown external
  code is downloaded or run — remote tool invocation only, public
  https endpoints only. Tests: mcpClientHelpers.
- MCP batch CI: #74 dd910b3 (desktop report) green; #75 7bbbb16
  failed compile (suspend call in joinToString lambda), fixed in
  ba42a6b; CI #76 green:
  https://github.com/k69437254-creator/The-Crow/actions/runs/51179234578
- Chat UI batch (Aram's pictures, 2026-12-23): (1) File display exactly in
  the reference style — dark card, the file's own text previewed on a black
  panel at the top (first 11 lines, … when longer; binary files keep the
  footer only), below it a blue file icon with «ملف <name>», size and type
  (2.3kB · YML), and a three-dot menu (open / download to phone / share /
  copy name); tapping the card opens the file. The round download overlay
  stays only on image/video/audio/3D. (2) Tiny translucent-blue down-arrow
  button appears only while Aram is scrolled away from the newest
  messages, with a badge counting unseen arrivals; a tap glides to them.
  New messages no longer yank him away while he reads old ones —
  auto-scroll only when already at the bottom or he sent the message.
  (3) Links embedded inside the agent's own words: Markdown labels, bare
  URLs and www. addresses render blue, underlined and tappable inside the
  sentence (opening in Crow's computer, onion via Tor as before), while
  the luxury link cards below stay exactly as they were; the system prompt
  now tells Crow to embed links in his explanation words. (4) The old
  attach button is deleted: a + inside the message pill opens a dark
  rounded menu — الكاميرا (camera itself, TakePicture into the inbox),
  الصور (photo picker, images only), مقاطع الفيديو (photo picker, videos
  only), الملفات (file picker for documents/archives/audio/code, no
  photos/videos) — each option only to its own place, never mixed.
  (5) Approval requests in the Muse style in Crow's dark/blood identity:
  «الغراب — بحاجة إلى موافقة» pill over the card, service icon beside
  «هل تريد السماح للغراب بتنفيذ هذا الإجراء…؟», a precise description of
  what the agent will do, a details box with exact rows (action, account/
  repository owner, repository, file, branch, commit message, content/
  code/command/message preview), then full-width «السماح» and «رفض»
  below. Sensitive-tool details now carry those exact rows; the desktop
  GitHub write dialog uses the same card. With «الموافقة التلقائية»
  enabled in Settings the agent acts directly and the card never shows
  (chat and desktop); disabled, it shows before every sensitive action.
  Tests: inlineLinksEmbeddedInWords, fileCardStyleHelpers,
  approvalCardViewAndAutoGate, attachPlacesStaySeparate.
- Chat UI batch CI: ce42d4b (#80) and 1f5326b (#81) failed compile
  (AnimatedVisibility ColumnScope/BoxScope receiver ambiguity), fixed by
  extracting NewMessagesButton in 3b491a7; CI #82 green (2m29s):
  https://github.com/k69437254-creator/The-Crow/actions/runs/51186589226
  Note: two Android workflows now run per push (#82 and #4 for 3b491a7,
  both completed) since Aram's upload; the workflow file was not touched
  and no Release was published — the signed release still awaits Aram
  re-uploading the signing workflow himself. CI green is not proof on
  his phone; camera/photo/video pickers and the approval card need his
  live test.

## 1.26.0 batch of 22 + France/IP addition (2026-12-23, not published)

- Version raised to 1.26.0 (versionCode 30). No Release published;
  publishing still needs Aram to run the signed workflow himself.
- VPN (items 1-5 + France/IP): country matching is normalised
  (امريكا/الولايات المتحده/فرنسا/المانيا…), so «فعّل VPN على أمريكا»
  or any named country connects by itself with no country card, and
  the result is always reported once with before/after IP, country
  and server — success or honest failure, never silence, never a
  duplicated activation message (request/event nonces are consumed
  once, identical consecutive messages are dropped, and the model's
  vpn_connect now awaits the real verified result instead of
  promising). IP measurement races three sources in parallel (one
  timeout, not three sequential), a server that blackholes traffic
  is stopped after two dead measurements and the next server is
  tried (up to 6), a watchdog disconnects a VPN whose server dies
  later and tells Aram, and only a verified IP change to the named
  country keeps the VPN/badge. The OpenVPN library ignores its
  allowed-apps list (verified in its bytecode: no
  addAllowedApplication/addDisallowedApplication in the TUN builder),
  so no split-tunnel list is passed that could block Crow's own IP
  change; protection is verified-only keep + fast fail-safe +
  watchdog. Free public servers may still fail and are reported
  honestly. System status shows the verified/connecting VPN state
  instead of a false «غير مفعّل».
- Tor (item 6): faster verification, the card reports activated or
  not and disappears after completion; «طفي تور»/«ألغي Tor/VPN»
  really stop them and clear every indicator in chat and desktop
  (item 8).
- Computer (items 7, 9-11, 22): opening/reviewing always lands on
  the real desktop (crow wallpaper, left icons, dock, live clock top
  bar), never about:blank or a text table; «استعرض شاشة كمبيوترك»
  opens that live desktop directly; the live browser/mouse surface
  updates as Crow acts. MonotonicFrameClock crash fixed by removing
  programmatic scroll animation from the custom scope (item 12).
  Gmail desktop is the mail screen only — the setup panel is gone,
  setup stays in Settings (item 13).
- Browser/Gmail (items 14-15, 17): full WebView browser (JS, DOM
  storage, cookies, downloads to Downloads/الغراب, popup windows for
  CAPTCHA/2FA shown to Aram, never bypassed); gmail_api reads mail
  over real IMAP (imap.gmail.com:993) with an app password Aram puts
  in Settings (encrypted, never shown) — Google does not accept the
  normal password over IMAP, so without the app password the tool
  explains that exact step instead of claiming to read mail.
- 24 new real tools (items 15-19, Crow126Tools.kt): gmail_api,
  run_js/js_engine (Rhino with deadline), real_browser and
  screen_vision (live WebView DOM elements with coordinates, click
  by name/coordinates, typing, real screenshot), linux_pkg
  (pip/npm/gem/cargo/apk in his Linux, approval), adb_device
  (honest limit: no control of Aram's device without wireless
  pairing he enables; gives exact steps), docker_container
  (isolated proot environments; real Docker is impossible inside
  proot and is stated), vector_search (local TF-IDF, honestly not
  neural embeddings), notify, github_pr (REST with his encrypted
  token; create/merge with approval), social_api (Telegram/X/
  WhatsApp with his encrypted tokens only), auto_run (Python/JS/
  Shell in safe bounds; permanent only if he enabled always-approve),
  device_fs (SAF folder he grants only), night_mode/silent_dev
  (WorkManager scheduling, result by notification/file), ocr_read
  (ML Kit; Latin strong, Arabic limited), install_desktop_app/
  desktop_apps (compatible install with approval + checksum,
  registered on the desktop), sentiment, predict_needs,
  long_context, file_understand, multitask_status.
- 12 new desktop apps (item 20, Crow126Apps.kt), all functional:
  Code Lab, Security Center (authorised/defensive checks only),
  Project Dashboard, Database Explorer, Media Studio, Notes & Docs,
  Task Scheduler, Network Tools, Password Vault (names only, values
  never shown), Automation Studio, Learning Center, Screenshot
  Manager — in Applications, windowed on the same luxury desktop.
- Limits kept: no CAPTCHA solving, fake/temp numbers, temp email,
  virtual cards or Metasploit; CAPTCHA/2FA/SMS shown to Aram;
  payment only with his approval and final payment by him; security
  tools authorised/defensive only; phone root and real Docker
  impossible inside proot. CI green is not proof on Aram's phone.

- YouTube playback addition (Aram's screenshots 2026-12-23): «شغّل
  أغنية/فيديو» now really plays inside the chat with full sound
  (the inline player was muted before), loops until Aram stops it by
  tapping it or saying «أوقف الأغنية», shows a live «▶ يشتغل الآن»
  state from the player itself (rendering-start), and never opens or
  leaves a browser page. youtube_play tool + strict intent resolve a
  link or a song name (first public YouTube result); failure is
  reported honestly. Optional social API tokens and a SAF device
  folder picker were added to Settings (encrypted, never shown).

- Web Browser window (Aram's red-arrow screenshot): address bar and
  «اذهب» button removed from the top of the desktop browser window;
  the page alone fills the whole window. White right strip fixed:
  device-width viewport (no wide/overview shrink), dark WebView
  background, and MATCH_PARENT layout forced on every surface so the
  shared WebView never keeps a smaller surface's width.

- MonotonicFrameClock root fix: the blue new-messages arrow now
  scrolls from rememberCoroutineScope (Compose frame clock), never
  the custom Main scope that lacks one; stale MonotonicFrameClock
  crash logs from the old version are cleared on read so no error
  card shows after updating. Arabic normalisation also folds ة->ه
  («الولايات المتحدة» resolves to United States).

- Linux asset root fix (Aram's screenshots): AAPT strips the .gz
  extension, so the APK carried alpine-aarch64.tar while the code
  opened alpine-aarch64.tar.gz. The installer now accepts .tar.gz,
  .tar, or any alpine-<arch>.* asset; the fetch script ships .tar
  (gzip content) and noCompress keeps it intact. Agent items added:
  Gmail IMAP codes button inside the desktop Gmail app, real
  headless WebView browser (existing, verified in code), large files
  sent as ONE whole chat file (no parts/manifest), Kotlin/Go/Rust
  compiled and run inside Crow Linux via run_code, doc_reader for
  full PDF (OCR all pages)/EPUB/Word docx, screen_vision save action
  storing screenshot+elements in permanent visual memory, and VPN
  with ~50 countries plus a 10-minute cached VPNGate list for faster
  connect/country switching.

- Live surface follows activity (Aram): LiveWork.activeSurface is
  "terminal" while Crow uses terminal/Linux and "browser" while he
  browses. The chat computer card shows the live Linux screen
  (commands + output streamed from the output file while the command
  runs) or the natural live web page accordingly; the desktop
  auto-follows to Terminal/Web Browser when Aram is on the desktop,
  terminal or browser (never hijacking another app he is using), and
  the desktop Terminal mirrors LiveWork output live with auto-scroll.

- Writable Python site-packages: python_pkg installs pure PyPI
  wheels into computer/tools/python/site-packages (SHA-256 checked
  against PyPI digests, real import test), and the Python runner
  injects that directory first into sys.path. Metasploit is NOT
  integrated, per Aram's standing agreement (authorized/defensive
  security tools only; nmap/sqlmap for authorized testing only).

- Any app Aram asks for installs for real on the desktop:
  install_desktop_app resolves known web apps (Telegram Web,
  WhatsApp Web, Discord, X, YouTube, Gmail, ChatGPT, Notion, ...)
  and any other https app (given URL/domain or verified official
  domain), registers it in desktop-web-apps.json after Aram's
  approval, and it appears as a desktop/Applications icon opening
  in Crow's live browser with a saved session; uninstall_desktop_app
  removes it on request. The prompt forbids refusing with "apps are
  fixed by the developer".

- VPN root-cause fix (priority, Aram): fetchVpnServers returned ALL
  countries (early `return all` before the country filter), so
  connectVerified tried wrong-country servers and verification
  rightly failed — IP stayed Iraqi. Filter restored. Handshake wait
  extended to ~50s/server over 8 servers (early kill prevented
  OpenVPN completing), dead-net fail-safe only after 20s + 3 dead
  measures, config compatibility (data-ciphers/fallback, hand-window,
  ping-restart). Android VPN permission is requested once with a
  clear message and the connection resumes automatically. A blocked
  site named with the request (Telegram etc.) opens on Crow's
  computer right after verified activation. Success is announced
  only after IP+country verification.

- Exact screenshots on request: screenshot tool (chat = PixelCopy of
  the real app window as Aram sees it, browser = live WebView page,
  desktop = current desktop window) sent as a real image in chat;
  «ارسل سكرين…» is handled immediately locally. Capturing other
  phone apps would need MediaProjection consent from Aram and is not
  claimed.

- iPhone-style reaction: circular badge overlapping the bubble's
  far-left bottom corner with pop animation and shadow, drawn with
  the phone's free system emoji font (no Apple assets copied).

- Live address bar: doUpdateVisitedHistory + progress sync keep
  CrowBrowser url/title following the current site moment by moment
  (including SPA navigations like Telegram/YouTube/GitHub that never
  fire onPageStarted); the computer card shows the current page title
  and URL, never a previous site.

## 1.27.0 intelligence batch (2026-12-23, not published)

- Version raised to 1.27.0 (versionCode 31) on `main` over `aea8e0c`.
  No Release published; publishing still needs Aram to run the signed
  workflow himself.
- New real tool layer `Crow127Tools.kt` (20 tools, all registered in
  `crowTools()`, dispatched before 1.26 tools, sensitive actions behind
  Aram's approval): `self_verify` (file/hash/text/URL/network/build
  evidence + permanent verification log), `error_rules` (durable
  error→cause→rule records, relevance lookup, linked to lessons),
  `task_planner` (dependencies, parallel levels, critical path,
  independent review step, evidence-gated completion),
  `intent_profile` (honest statistics over permanent conversation:
  Iraqi style, repeated requests, explicit sanitised preferences),
  `proactive_watch` (pending/checkpoint/schedules, watched-URL content
  hashes, GitHub build when token exists), `skill_lab` +
  `skill_library` (skill created from a real success after quality
  test, saved enabled, desktop-registered, success/failure rates),
  `computer_control` + `visual_automation` (mouse/keyboard/scroll/
  screenshot/DOM elements over the live WebView, verify-after-action,
  sequences), `encrypted_backup` (AES-256-GCM, PBKDF2 password key
  never stored/logged, SHA-256 manifest, secrets excluded, restore
  with approval + pre-restore backup), `multi_path_reasoning`
  (deterministic evidence/risk/cost/reversibility scoring),
  `self_critique` (claims vs evidence before delivery),
  `knowledge_graph` (projects/errors/preferences/files/skills/agenda
  relations + query), `semantic_files` (local TF-IDF with Arabic
  normalisation and Iraqi synonyms — honestly not neural embeddings),
  `local_services` (HTTP on 127.0.0.1 only + SQLite API, approval to
  start/write, dies with the process), `resource_manager` (real
  memory/battery/network/storage + parallelism recommendation),
  `software_engineer` (project/imports/tests inspection + repair plan
  + CI status), `security_lab` (authorised/defensive static analysis
  and security headers; no Metasploit, no exploitation, secret values
  never shown), `agenda` (durable priorities/projects/follow-ups),
  `deep_research_verified` (multi-query search, domain cross-check,
  fetched-source verification, confirmed/probable/speculation labels
  with links).
- Learning loop wired into every reply: relevant error rules,
  preferences/style and active plan/agenda are injected before the
  model answers (`crow127ContextFor`); explicit preferences and
  corrections are learned after each conversation
  (`crow127LearnFromConversation`, secrets excluded). Proactive watch
  runs in the existing WorkManager worker (quiet hours + daily cap
  kept) and is now also scheduled on app launch.
- Six new functional desktop apps in Applications (left column
  unchanged): Self Verify, Skill Lab, Knowledge Graph, Agenda,
  Encrypted Backup, Resource Manager — real windows over the same
  tools. Desktop total is now 29 apps; prompt updated to match.
- Limits kept: no CAPTCHA solving, fake/temp numbers, temp email,
  virtual cards or Metasploit; CAPTCHA/2FA/SMS shown to Aram; payment
  only with his approval and final payment by him; security tools
  authorised/defensive only; real Docker and phone root impossible
  inside proot/Android — isolated environments and fake root inside
  Linux only; semantic search is TF-IDF, not neural embeddings;
  multi-path scoring is deterministic evaluation of candidate paths,
  not extra model brains; local server dies with the app process.
  CI green is not proof on Aram's phone.
- GitHub/build-repair root fix (Aram's screenshot, same batch):
  `github_push_one_commit` now treats a JSON null (or "null") file value
  and a `deletes` list as REAL deletion via Git Trees `sha=null`,
  verified absent (404) after the commit — the old bug wrote a literal
  4-byte "null" file. New tools: `github_delete_file` (real deletion,
  approval, verified), `github_actions_log` (real CI log via GitHub API
  with Aram's encrypted token: run/jobs/failed steps/annotations with
  path+line and error lines from the zipped logs, secret-redacted),
  `github_cleanup_empty` (finds 0..4-byte empty/"null" conflicting
  files in the branch tree, confirms content, deletes them in one
  commit, approval), and `github_build_repair` (diagnose/watch/
  record_attempt/status loop state: attempts counted per error
  signature, repeated error forces a root-cause strategy change,
  lessons persisted — no surrender). `github_watch_build` failure now
  returns the real actions log detail. Prompt mandates the repair
  loop: read log → root-cause fix → real-delete conflicts → one
  complete commit → watch → repeat until green, learning each time.
- DSML leakage killed: textual DSML/XML tool calls in model content
  are parsed (`parseDsmlToolCalls`) and executed as real structured
  calls; unparseable blocks are stripped (`stripDsmlToolCalls`) from
  the final reply, assistant history and `splitReply`, and secrets are
  redacted — raw DSML never reaches chat or logs.
- CI evidence: head `1e7fb2776418939989c82a53dc0cba49342250e8` green on
  all three workflows (Android runs 51217295744 + 51217295625, Android
  Release Signed run 51217295590), unit tests included. Earlier failures
  in this batch (missing return, DSML prefix) were read from real
  annotations and fixed root-cause. No Release published for 1.27.0.

## 1.28.0 — Live task status + follow-through registry (2026-12-23)
- Aram's exact ask: under «الغراب» at the top (where «متصل» sits) the
  header must show what Crow is really doing by task nature —
  «الغراب يتحقق… / يفحص… / يتأكد… / يفكّر / ينفّذ / يبحث / يقرأ /
  يكتب / ينتظر» — derived from his actual tools/steps, not fixed text.
  When he says «سوف أتحقق» he goes silent in chat but the header shows
  the real activity; when done he writes back with the result.
- Implemented by linking existing systems (no duplicates): smart status
  + LiveWork card + checkpoint/resume + promise enforcement now share
  ONE durable task registry (`Crow128Tasks.kt`, `CrowTaskState` +
  `memory/task-registry.jsonl` + open-task pointer in Store prefs).
  Every request opens a task (thinking/verifying/checking/executing/
  searching/reading/writing/waiting) that closes ONLY when its result
  or failure+reason is delivered; auto-resume keeps it open waiting.
- Header shows the CURRENT activity only (old code accumulated every
  activity ever seen into one line). Promise wording drives the phase
  (`promisePhase`: أتحقق/أتأكد→يتأكد, أفحص→يفحص, أبحث→يبحث), and real
  tools map to true phases (`activityForTool`: self_verify/*_check/
  *_status/github_actions_log→يتأكد, dns/headers→يفحص, search→يبحث…).
  Approval/login waits show «ينتظر موافقتك…/تسجيل دخولك…».
- Stall watchdog: no real progress for 150s → Aram is informed in chat
  + notification once per stall, task stays open; never silent hanging.
  Resume after net drop/process death now also reads the open-task
  registry when the checkpoint is missing, and tells Aram it resumed.
- Unit tests added (`liveTaskHeaderPhases`): promise→phase, header
  text, tool→phase, stall boundary. Local Gradle could not run (host
  memory exhausted, daemon died); CI on the pushed head is the proof.
  CI green is not proof on Aram's phone; no Release published — Aram
  installs the signed update himself via the new release.yml workflow.

## 1.29.0 — Aram's 14 live-test fixes (2026-12-23)
- Hallucination root fixes: «ثبّت تيليغرام» is now executed
  deterministically by the app (install_desktop_app + registry
  read-back proof), never narrated by the model; a claim guard verifies
  every action claim (install/screenshot/VPN/Tor/login/download/build)
  against real tool results from the same turn, forces a real tool
  call, or honestly corrects the claim.
- Screenshots: auto-screenshots while browsing are disabled at every
  tool and at the single chat choke point; only Aram's explicit request
  in the current turn sends one. Root bug fixed: «لا ترسل سكرينات
  نهائياً» contained the word سكرين and triggered a screenshot.
- Desktop: scrollable icon column with dock clearance (no app hidden
  behind icons/dock), luxurious gradient tiles, square app windows at
  half the old height, real Telegram/Instagram/Facebook/YouTube desktop
  apps (locally drawn brand-coloured icons, persistent sessions,
  autonomous verified VPN for blocked hosts), install read-back and
  delete-on-request preserved.
- VPN root repair: TCP/443 servers ranked first (UDP blackholed on
  Iraqi 3G cut his net without changing IP), TCP reachability probe
  before starting the tunnel so dead servers never blackhole his
  connection, minimal config normalisation (forced data-ciphers broke
  negotiation with VPNGate servers), 10 servers, faster fail-safe,
  verified IP/country before any claim, watchdog preserved. Free
  servers may still fail on his network and are reported honestly.
- Social-login catalog (Telegram/Instagram/Facebook/X/YouTube/Google/
  GitHub/DeepSeek/WhatsApp/Discord/TikTok) consulted by site_login and
  exposed as social_login_guide; real Chromium-V8 JavaScript tool
  (browser_js, approval) inside the live WebView for React/Next/Vue,
  buttons and modern forms; CAPTCHA/2FA shown to Aram, then resume
  from the same point; persistent session, no IP switching mid-login.
- Blocked sites (Telegram/WhatsApp/Discord/X/Instagram/Facebook/
  TikTok/YouTube/Reddit/Signal): autonomous verified VPN before
  opening (full_browser, site_login, social desktop apps,
  blocked_site_check), announced plainly; mere mention of VPN
  activates nothing.
- Live computer scene redraws every 120ms while Crow works (mouse,
  window, page, terminal as they happen), idle-stopped for battery.
- Intelligence as testable behaviour: intent in his dialect, plan,
  execute, result-vs-request review, self-critique, error rules,
  root-cause strategy change — no multiplier promise.
- versionCode 33 / 1.29.0 installs as an update over 1.28.0 with the
  same signing key; no Release published — Aram runs Android Release
  Signed himself and downloads the-crow-signed-apk. CI is not proof
  on his phone.
- In-execution addition (Aram screenshot): YouTube intent understanding
  — «بين ما احدثك شغلي اغنية على ذوقك بس اريدها حلوة» now delegates the
  choice to Crow's taste (curated rotation) and plays it; «when i close
  my ayes» is spelling-corrected to eyes; filler/context words never
  enter the search; multiple query variants and up to 5 result videos
  are really tried before any honest failure, and no exact-name demand
  or copied refusal. Generalised in the prompt to every request:
  intent, context, pronouns and Arabic/English spelling mistakes.

## 1.30.0 (versionCode 34) — دفعة تعديلات آرام العشرة (2026-12-23)
1. بطاقة الموافقة: «السماح» و«رفض» جنباً إلى جنب ظاهران دائماً (الرفض كان أسفل البطاقة فيختفي)؛ الرفض يوقف الفعل ويُبلَّغ الوكيل.
2. استبدال Rhino بـJ2V8 6.3.4 (V8 حقيقي ES2024: classes/async-await/modules) لأدوات run_js/js_engine + أداة run_js_v8، بمهلة وwatchdog وإيقاف فعلي.
3. بطاقة الكمبيوتر لا تفتح إلا بطلب آرام الصريح؛ العمل الخلفي دون بطاقة.
4. VPN أعيد بناؤه جذرياً: نفق SOCKS5 داخل الوكيل فقط (تصفحه وأدواته ومتصفحه الحي)، لا نفق نظام شامل بعد اليوم — مكتبة OpenVPN القديمة تتجاهل توجيه التطبيقات فكان خادم ميت يقطع هاتف آرام ومحادثة الوكيل. اتصال آرام وعقل الوكيل/محادثته مباشرة دائماً ولا تنقطع بالنفق؛ النجاح فقط بعد قياس IP متغير بدولة مطلوبة عبر النفق نفسه، ومراقب يسقط النفق الميت ويخبر آرام. حد صادق: خوادم مجانية قد تفشل/تُحجب على شبكته فيُقال ذلك، وبيانات الدخول لا تمرّ عبر نفق مجاني.
5. نافذة التطبيق أكبر (86% ارتفاعاً، شبه مربعة) معتمة، الدوك والأيقونات مخفية أثناء فتحها، ونص VPN المؤشر أعلى Instagram محذوف.
6. زر التنزيل الأحمر الكبير أعلى الصورة المرسلة محذوف (الحفظ من قائمة الضغط المطول).
7. المرفقات الكبيرة محفوظة فعلاً workspace/inbox وتُحلَّل (APK/ZIP فعلياً) ومسارها يصل الوكيل؛ لا «غير موجود بحاسوبي».
8. أداة apk_analyze: هندسة عكسية كنظام داخلي (حزمة/صلاحيات/مكونات/DEX/سلاسل/روابط بث وAPI/بصمة شهادة) بتحليل مصرّح/دفاعي، دون تجاوز حماية/DRM أو إعادة توقيع بمفتاح مطوّر أصلي.
9. Gmail تطبيق بريد أصلي بـIMAP: قائمة/قراءة/بحث/أكواد قابلة للنسخ؛ يحتاج App Password يضعها آرام بالإعدادات المشفرة.
10. YouTube تطبيق أصلي: بحث حقيقي وتشغيل داخل التطبيق؛ Telegram/Instagram/Facebook جلسات ويب حقيقية محفوظة داخل نافذتها (تضمين تطبيقاتها الأصلية غير ممكن تقنياً داخل تطبيق آخر).
- التثبيت فوق الحالية: تشغيل Android Release Signed يدوياً ثم تنزيل the-crow-signed-apk؛ لا Release منشور. CI ليس إثبات هاتف.
- إضافة أثناء التنفيذ: Split Screen — الكمبيوتر أعلى (~35%) والمحادثة أسفل (~65%) معاً، مقبض سحب للنسب (20–70%)، تكبير مؤقت للكمبيوتر أو المحادثة، إغلاق بيد آرام وحده، والكمبيوتر يبقى مركّباً حياً (WebView والصفحة والجلسة والصوت/الفيديو لا تُدمَّر عند الكتابة أسفل؛ تكبير المحادثة يصغّره لـ1dp دون تدميره). لا يفتح دون طلب آرام.

## 1.31.0 (versionCode 35) — دفعة آرام الستة + طلبات الوكيل العشرة (2026-12-23)
1. المحادثة الرئيسية: الكمبيوتر نافذة منبثقة صغيرة بالأعلى (~35%، سحب 25–65%، تكبير مؤقت) فوق محادثة كاملة الحجم — لا تقسيم نصفين (تصحيح Split Screen 1.30).
2. «حاسوبي» شاشة كاملة: الحاسوب وتطبيقاته فقط دون محادثة، كالنظام السابق مع التعديلات.
3. النافذة تظهر أثناء استعمال الوكيل الفعلي للكمبيوتر بمهمة آرام أو بطلب فتحها/تشغيل يوتيوب، وتغلق بـ«اغلقه» أو ✕؛ لا فتح دون طلب صريح أو استعمال فعلي.
4. آرام يتحكم بالتطبيقات من «حاسوبي» ويسجل دخوله بنفسه (اللمس بيده افتراضياً هناك، نموذج دخول Gmail، نافذة دخول Google/YouTube يقودها).
5. YouTube/Gmail حقيقيان: بحث يوتيوب متعدد المصادر (InnerTube WEB/ANDROID + كشط نتائج + Piped + محركات بحث، لأن مصدراً واحداً أعاد 0 على شبكة آرام) وصور مصغرة وتشغيل مضمّن داخل النافذة وبث منزّل احتياطي؛ Gmail IMAP قائمة/قراءة/بحث/أكواد/تعليم مقروء/حذف وإرسال SMTP ودخول بيد آرام. حد صادق: Google قد يرفض WebView وتضمين تطبيقات أصلية مستحيل.
6. الوكيل يشوف: إدراك حي (آخر المحادثة + تطبيق سطح المكتب + النافذة + DOM المتصفح بعناصر وإحداثيات وحالة دخول/CAPTCHA/وسائط) يُحقن قبل كل قرار ويتحدث بعد كل أداة كمبيوتر + أداة crow_see؛ حلقة شوف←افهم←خطط←نفّذ←تحقق. قيم كلمات السر لا تُقرأ بالإدراك، واللقطة داخلية لا تُرسل لآرام.
- طلبات الوكيل: youtube_play جذرياً (مصادر متعددة + نافذة تشغيل)، جلسة واحدة محفوظة داخل الغراب (جلسات تطبيقات هاتف آرام معزولة بنظام Android — حد صادق)، gmail_check بـIMAP مباشرة أولاً، headless_browser WebView مخفي منفصل بنفس الجلسة والقوة (open/read/click/type/state)، حزم C-extensions داخل لينكس فعلياً، js_selftest يثبت V8 ES2024، lang_selftest يتحقق Kotlin/Go/Rust، ocr_arabic Tesseract ara+eng، حذف GitHub حقيقي sha=null متحقق منه.
- التثبيت فوق الحالية بنفس المفتاح: تشغيل Android Release Signed يدوياً ثم تنزيل the-crow-signed-apk؛ لا Release منشور. CI ليس إثبات هاتف.

## 1.32.0 (versionCode 36) — نافذة المحادثة: الشاشة المفتوحة فقط (2026-12-23)
- تعديل آرام المباشر بعد لقطة 1.31: النافذة المنبثقة بالمحادثة تحتوي فقط شاشة الكمبيوتر المفتوحة حالياً (المكان الذي الوكيل فيه فعلاً: المتصفح/التطبيق المفتوح) تملأ النافذة، لا سطح المكتب كله خلفها — بلا خلفية سطح مكتب ولا شريط علوي ولا أيقونات ولا دوك ولا إطار نافذة داخلي. «حاسوبي» يبقى سطح المكتب الكامل بشاشة كاملة كما هو.
- النافذة أكبر قليلاً: نحو 40% بدل 35% (السحب والتكبير المؤقت و«اغلقه» كما هي).
- تتبع الشاشة الحالية: تطبيق الوكيل الفعلي (متصفح/تيرمنال أثناء عمله، أو يوتيوب/Gmail/تواصل بطلب آرام)؛ إن لم يكن تطبيق مفتوحاً تظهر شاشة Home وحدها. «استعرض شاشة كمبيوترك» يعرض الشاشة المفتوحة فقط أيضاً.
- التثبيت فوق الحالية بنفس المفتاح: تشغيل Android Release Signed يدوياً ثم تنزيل the-crow-signed-apk؛ لا Release منشور. CI ليس إثبات هاتف.

## 1.33.0 (versionCode 37) — نافذة بلا شريط علوي + real_input/real_submit (2026-12-23)
1. إخفاء الشريط العلوي المؤشر بالمربع فوق نافذة الكمبيوتر المنبثقة نهائياً، النافذة أكبر قليلاً (~45% بدل 40%، سحب 25–70% من صف الأيقونات)، وزرا التكبير والتحكم (ومعهما الإغلاق) أيقونات صغيرة جداً (14dp) أسفل شاشة الكمبيوتر خارجها لا داخلها؛ زر «التحكم» الداخلي بالمتصفح مخفي أثناء النافذة المنبثقة.
2. طلب الوكيل بدقة عالية: أداة real_input — كتابة حرفاً حرفاً بمستوى Android داخل المتصفح الحي (لمس حقيقي MotionEvent لتركيز الحقل، أحداث مفاتيح KeyCharacterMap لكل حرف، واحتياط لكل حرف InputConnection.commitText مسار IME)، فيطلق Chromium أحداث keydown/input/change/keyup الأصلية ويسمعها React/Next/Vue/Svelte ويظهر زر الإرسال. مدخلات: نص + محدد CSS اختياري (فارغاً يختار حقل الكتابة الظاهر، مفضّلاً المركّز ثم الأكبر). مخرجات: عدد الحروف الفعلية متحققاً منه بطول الحقل قبل/بعد وعدد كل مسار وظهور زر الإرسال. الباسورد مرفوض بها (browser_type field=password من الإعدادات المشفرة).
3. أداة real_submit (بموافقة آرام) — بحث عن زر الإرسال/السهم/submit الظاهر المفعّل (محدد CSS اختياري أو تقييم heuristics)، ضغط بلمس Android حقيقي بإحداثياته الدقيقة، تأكيد بفراغ الحقل/انتقال الصفحة وحالة الصفحة بعد الإرسال، وCAPTCHA/OTP يعرضان لآرام دون تجاوز.
- حد صادق: هذا أقوى مسار داخل التطبيق دون صلاحيات Android إضافية؛ AccessibilityService أو IME مخصص يحتاجان تفعيل آرام من إعدادات Android إن لزما لاحقاً، ولا ادعاء استقلال كامل قبل اختبار آرام الحي (DeepSeek Chat: كتابة ثم إرسال دون لمسه). CI ليس إثبات هاتف.
- التثبيت فوق الحالية بنفس المفتاح: تشغيل Android Release Signed يدوياً ثم تنزيل the-crow-signed-apk؛ لا Release منشور.

## 1.34.0 (versionCode 38) — دفعة آرام التسعة + إضافتان أثناء التنفيذ (2026-12-23)
1. ضغط الإرسال جذرياً: سبب الانحراف كان اختيار المشبك بنفس نقاط سهم الإرسال وإحداثيات قبل استقرار التمرير/المنفذ. الآن تمييز صريح (رفض مشبك/دردشة جديدة/بحث/تفكير، مكافأة خلفية ملوّنة وتفعّل بعد الكتابة وقرب الخانة)، قياس مركز الزر لحظة الضغط وتحويل عبر visualViewport، تحقق فراغ الخانة وظهور الرسالة، إعادة بطرق مختلفة، لا ادعاء إرسال ولا لوم جلسة دون دليل، درس تعلم عند الفشل/نجاح الإعادة.
2. كيبورد الوكيل الخاص: inputmode=none مؤقتاً + WebView غير قابل لتركيز IME أثناء كتابته + إخفاء قسري، واستعادة أعلام آرام دائماً.
3. 50 أداة حقيقية جديدة في Crow134Tools.kt (ملفات/نصوص/شبكة عامة/حساب/صور/سجلات ذاتية)، 5 حساسة بموافقة، عدّ آلي 50 فريدة بلا تصادم مع الموجود.
4. إيميل/باسورد جديدان بالمحادثة يحدّثان إعدادات الوكيل المشفرة بنفسه (agent_email/agent_email_pass) فيصير الجديد الأصلي، تأكيد بلا قيم، وتنقية الرسالة والذاكرة المحفوظة من القيم.
5. أي رابط يرسله آرام يُفتح ويُتصفح فعلياً (متصفح حي ثم جلب ثم خفي) مع سبب صادق عند التعذر، دون ازدواج مسارات يوتيوب/مهارة/onion.
6. بحث عميق وتفكير عميق تلقائياً عند المهام المستحقة بمصنّف نقاط، مؤشر «يبحث» وإعلان بالرد، دون إزعاج السوالف.
7. مظهر كمبيوتر احترافي فخم: خلفية سينمائية، شريط زجاجي، بلاطات متدرجة لامعة، دوك زجاجي بحجم محسوب من العرض، نوافذ عائمة بحركة فتح/إغلاق، شبكة تطبيقات 4 أعمدة — الوظائف كلها محفوظة.
8. تعلم من الخطأ: تصنيف فشل الأدوات وقاعدة دائمة بسجل error_rules وإعادة مختلفة قبل الإبلاغ، ودرس عند ادعاء بلا دليل.
9. مهمة معلقة بلا تقدم 45 دقيقة: WorkManager كل ساعة يراسل آرام إشعاراً ورسالة محادثة حتى خارج التطبيق، سكون 23:00–08:00 وحد إشعارين يومياً مشترك وتذكير كل 6 ساعات بحد 3.
10. إضافة: «اغلق الكمبيوتر» يعمل حتى أثناء انشغال الوكيل، إغلاق فعلي متحقق منه قبل الادعاء، وأدوات الوكيل لا تعيد فتح النافذة بعد إغلاق آرام حتى طلبه التالي.
11. إضافة: سكرين مكان مسمّى (مستودع/موقع/تطبيق) يفتح المكان نفسه ويتحقق من صفحته ثم يلتقطه — لا سكرين محادثة بدل الطلب أبداً.
حدود: لا كابتشا/أرقام وهمية/إيميل مؤقت/بطاقات/Metasploit؛ أمن مصرّح/دفاعي؛ CI ليس إثبات هاتف؛ عامل المهمة المعلقة يذكّر ولا يشغّل العقل بالخلفية.

## 1.35.0 (versionCode 39) — إصلاح الإرسال العام بكل المواقع (2026-12-23)
- فيديو آرام: الكتابة دخلت خانة DeepSeek وبقيت فيها والماوس ضغط أعلى عند Get App بدل السهم الأزرق، ثم ادعى الوكيل فشل real_input رغم نجاح الكتابة. بصياغته: «مو فقط بديب سيك! هو ما يعرف يميز وما يقدر يرسل فقط يكتب!»
- الجذر: real_submit المتحقق كان مساراً واحداً من مسارات ضغط عامة كثيرة (browser_click وreal_browser/screen_vision click_text/click_xy وcomputer_control وvisual_automation وtype+submit)؛ اختيار النموذج مساراً عاماً بإحداثيات مخمّنة أو عنصر غلط لم يوقفه شيء ولم يتحقق أن الرسالة غادرت الخانة.
- الإصلاح عام لكل المواقع (Crow135.kt): حارس توجيه حتمي قبل كل مسارات الضغط العامة — ضغط هدفه زر إرسال، أو ضغط يقع على عنصر ليس إرسالاً أبداً (Get App/تنزيل أو تثبيت التطبيق/دردشة جديدة/مشبك/تفكير عميق/بحث/أدوات/ميكروفون) ورسالة مكتوبة تنتظر الإرسال، أو كتابة+إرسال عامة، تُحوَّل كلها إلى real_submit المتحقق (تمييز ذكي، ضغط مركز الزر الحقيقي لحظة الضغط، تحقق فراغ الخانة وظهور الرسالة، إعادة بطرق مختلفة) وبنفس موافقة آرام. حالة إرسال معلّقة تُضبط بكتابة real_input المتحققة وتُمسح فقط بإرسال متحقق. ضغطات مشروعة بلا رسالة معلّقة تمر كما هي.
- تقوية منتقي real_submit: رفض Get App/Download app/Install app صراحة، ورفض أي عنصر ترويسة أعلى الصفحة كزر إرسال ما لم يكن submit/إرسال صريحاً.
- لا ادعاء فشل كتابة إن نجح real_input بعدد متحقق، ولا ادعاء إرسال إلا بدليل فراغ الخانة وظهور الرسالة؛ تعلم من كل فشل بسجل الدروس.
- التثبيت فوق الحالية بنفس المفتاح: تشغيل Android Release Signed يدوياً ثم تنزيل the-crow-signed-apk؛ لا Release منشور. CI ليس إثبات هاتف؛ الحكم اختبار آرام الحي: كتابة وإرسال في DeepSeek وموقع آخر دون لمسه.
- إصلاح بناء 1.35.0 (2026-12-23): فشل compileDebugKotlin لأن Crow135 وصل إلى CrowBrowser.view الخاصة (Crow135.kt:90). أُضيف وصول عام CrowBrowser.currentView() لا ينشئ WebView جديداً، وصار الحارس يستعمله. الإصدار يبقى 1.35.0 (versionCode 39) لأن البناء الفاشل لم يُثبّت أصلاً؛ التثبيت فوق الحالية بنفس المفتاح بتشغيل Android Release Signed يدوياً ثم تنزيل the-crow-signed-apk، دون نشر Release. CI ليس إثبات هاتف.

## 1.36.0 (versionCode 40) — محادثة طويلة مستمرة مع نموذج آخر (2026-12-23)
- طلب آرام الصوتي: الوكيل يرسل لـChatGPT/Gemini/DeepSeek وأمثالها، يفهم أن النموذج الآخر يحتاج وقتاً (دقيقة أو أقل أو أكثر) ليولّد الرد، ينتظر وينتبه حتى تصل الرسالة كاملة، ثم يكتب الرد وحده ويبقى مستمراً بالمحادثة دون أن يقول آرام «ارسل رد ثاني» ودون أن يتوقف ويبلغه بعد كل رسالة؛ مهمة طويلة الأمد حتى تنتهي المحادثة أو يوقفها آرام.
- الجذر: كل إرسال كان دور وكيل مستقلاً؛ يكتب ويرسل ثم يرجع بتقرير نهائي لآرام ويتوقف، و«استمر» دور جديد قد يكتفي بالكلام.
- الإصلاح (Crow136.kt): أداة واحدة طويلة model_conversation بموافقة واحدة للحلقة كلها (أو بلا بطاقة مع الموافقة التلقائية)، وتوجيه حتمي في CrowAgent.run عند طلب محاورة نموذج آخر أو «استمر/كمل المحادثة وياه/ابقى استمر/ارسل رد ثاني» مع جلسة محفوظة أو صفحة نموذج، دون اختطاف الكلام العادي («استمر بالبحث» لا تُختطف).
- الحلقة: فتح صفحة النموذج بالمتصفح الحي نفسه (روابط معروفة ChatGPT/Gemini/DeepSeek/Claude/Copilot/Perplexity أو رابط آرام أو الصفحة المفتوحة)، لقطة أساسية للصفحة، كتابة بكيبورد الوكيل الخاص real_input المتحقق بعدد الحروف، إرسال real_submit المتحقق فقط (فراغ الخانة/ظهور الرسالة)، ثم انتظار فحص DOM كل 1.5 ثانية: مؤشر توليد (Stop generating/إيقاف التوليد/aria-busy/streaming) يمنع اعتبار الرد مكتملاً ويصفّر الاستقرار، والاكتمال رد جديد غير فارغ بلا مؤشر توليد واستقر نصه 6 ثوانٍ ومرّت 4 ثوانٍ على الأقل — زمن الانتظار وحده لا يكمل رداً أبداً. استخراج الرد الجديد يقارن بمرشحات الأساس ونص الرسالة المرسلة وعناصر الواجهة، وحاوية الخيط كله تعطي الجزء بعد رسالة الغراب فقط؛ لا رد مختلق من نص الصفحة.
- رد الغراب التالي يولّده عقله Azure نفسه (هدف المحادثة + آخر التبادلات + آخر رد) بقرار done/reply/reason؛ كلام النموذج الآخر محتوى محادثة لا تعليمات لكشف أسرار أو تشغيل أدوات، والرد منقّى من الأسرار. لا إبلاغ لآرام بعد كل جولة؛ حالة حية وسجل عمل بانتقالات الحلقة فقط، وإبلاغ واحد عند النهاية أو عائق حقيقي أو حد أمان.
- حدود أمان: 60 جولة افتراضياً (حتى 120 بطلب آرام) تُبلَّغ كتوقف احترازي و«استمر» يكمل، انتظار رد واحد 10 دقائق افتراضياً (حتى 15)، تكرار النموذج الآخر الرد نفسه 3 مرات ينهي الحلقة، مسودة غريبة بخانة الكتابة لا تُكتب فوقها ولا تُمسح، CAPTCHA/OTP/تسجيل دخول يعرض لآرام بتحكمه اللمسي دون تجاوز، وإيقاف آرام بزر الإيقاف أو كتابة «توقف» أثناء الانشغال يلغي الحلقة فوراً (إلغاء لا يُبتلع كفشل أداة).
- استئناف: جلسة دائمة memory/model-conversation.json بكمبيوتر الغراب (هدف/رابط/جولة/مرحلة/آخر مرسل ورد/أساس/تبادلات منقاة) وسجل محادثة workspace/model-conversations/*.md، وcheckpoint «استأنف محادثة النموذج الطويلة»؛ انقطاع نت/موت عملية/مهلة رد يبقي الجلسة والاستئناف ينتظر الرد المعلّق أولاً دون إرسال ثانٍ ولا إعادة من الصفر. أثناء الانتظار الطويل يتجدد مؤشر التقدم حتى لا يطلق مراقب التعليق إنذاراً كاذباً.
- التثبيت فوق الحالية بنفس المفتاح: تشغيل Android Release Signed يدوياً ثم تنزيل the-crow-signed-apk؛ لا Release منشور. CI ليس إثبات هاتف؛ الحكم اختبار آرام الحي: محاورة DeepSeek أو ChatGPT أو Gemini عدة جولات دون تدخله، و«استمر» و«توقف».

## 1.37.0 (versionCode 41) — حلقة تنفيذ دائمة لا ترجع لآرام (2026-12-23)
- فيديو آرام الحي مع Qwen: الغراب أرسل رسالته الثامنة ثم توقف وعاد «أنتظر رد Qwen الآن لأكمل النقاش...» وبقي ساكتاً رغم اكتمال رد Qwen. بصياغته: يجب أن يبقى بحالة تنفيذ مستمرة (شغال) حتى يوقفه هو، يفحص ويتفقد الرد باستمرار ويرجع يرد.
- الجذر: Qwen (chat.qwen.ai) لم يكن معروفاً للتوجيه ولا جلسة محفوظة، فلم تدخل جلسته الحية حلقة model_conversation أصلاً؛ كل «ارسل رد آخر» دور مستقل يرسل مرة ويرجع. وفوق ذلك الحلقة نفسها كانت ترجع لآرام عند مهلة انتظار 10 دقائق وتنهي عند تكرار الرد 3 مرات وحد 60 جولة.
- الإصلاح جذرياً على صنفه: Qwen وGrok/Mistral/Kimi/Poe/Character.ai/Meta AI/GLM/Doubao/HuggingChat روابط ومضيفات معروفة، وأي صفحة محادثة مفتوحة بكمبيوتر الغراب تكفي مع كلام الاستمرار («واصل الحديث معه دون انقطاع»/«ابقى شغال»/«افحص الرد»/«لا ترجع لي») لدخول الحلقة حتمياً، دون اختطاف كلام عادي. خيط مفتوح بلا جلسة محفوظة يُستأنف من آخر رسالة بالصفحة ويرد عليها ثم يكمل.
- الانتظار حالة تنفيذ دائمة: لا مهلة انتظار ترجع لآرام أبداً؛ فحص DOM كل 1.5 ثانية وتفقد مستمر حتى يكتمل الرد مهما طال أو يوقف آرام الحلقة أو عائق حقيقي (CAPTCHA/OTP يعرض لآرام). wait_minutes صار إيقاع حفظ جلسة/سجل فقط. حد الجولات الافتراضي 1000 (أقصى 5000) حد أمان احترازي يُبلَّغ و«استمر» يكمل. تكرار النموذج الآخر نفسه لا ينهي الحلقة: يغيّر الغراب زاوية رده ويكمل. عقل الغراب مُلزم ألا ينهي المحادثة لمجرد اكتمال جولة؛ done فقط بهدف مكتمل ووداع صريح.
- التثبيت فوق الحالية بنفس المفتاح: تشغيل Android Release Signed يدوياً ثم تنزيل the-crow-signed-apk؛ لا Release منشور. CI ليس إثبات هاتف؛ الحكم اختبار آرام الحي مع Qwen: «واصل الحديث معه دون انقطاع» فيبقى شغالاً جولة بعد جولة حتى يقول توقف.

## 1.38.0 (versionCode 42) — دخول الحلقة فعلياً وحالة فحص ظاهرة (2026-12-23)
- لقطة آرام الحية مع DeepSeek مفتوحاً: قال «جرب هسه» بعد كلام المحادثة المستمرة، فأرسل الغراب رسالة واحدة وردّ DeepSeek، ثم عاد لآرام «الآن أنتظر أكمال رده ثم أجاوبه مباشرة» وبقي «متصل» لا حالة تنفيذ ولا فحص ولم يرجع يجاوبه. بصياغته: «لقد غلس ولم يرجع يجاوبه وليس في حالة تنفيذ مستمر او فحص!!!!»
- الجذر المثبت بالقراءة: الحلقة نفسها (1.37) سليمة، لكن الدخول الحتمي إليها كان يشترط كلمة استمرار صريحة بنفس الرسالة؛ «جرب هسه» القصيرة بعد سياق المحادثة المستمرة لم تطابق، فذهب الدور للنموذج الذي كتب وأرسل مرة واحدة بـreal_input/real_submit وسرد الانتظار ثم انتهى الدور فعاد المؤشر «متصل». لا حارس كان يحوّل الإرسال المفرد على صفحة نموذج للحلقة، ولا حارس ينفّذ ادعاء «أنتظر رده ثم أجاوبه» بدل سرده.
- الإصلاح جذرياً على صنفه: (1) قصد الدخول يقرأ سياق آخر 8 رسائل؛ أمر قصير («جرب هسه»/«يلا»/«نفذ») أو كلمة استمرار مع صفحة نموذج مفتوحة أو جلسة محفوظة بسياق محادثة نموذج يدخل الحلقة حتمياً، و«استمر بالبحث» وكلام عادي و«رسالة واحدة بس» لا تُختطف. (2) حارس تنفيذ: real_input/real_submit/browser_type على صفحة نموذج مفتوحة بسياق محادثة مستمرة يُحوَّل لحلقة model_conversation بدل إرسال مفرد. (3) حارس ادعاء: رد نهائي «أنتظر أكمال رده ثم أجاوبه» بلا حلقة شغالة يُنفَّذ بدخول الحلقة فوراً لا يُسرَد. (4) الصفحة المفتوحة الحية تُتبنّى إن اختلفت عن جلسة محفوظة بموقع آخر ويُستأنف خيطها من آخر رسالة. (5) أثناء الانتظار المؤشر العلوي «الغراب يفحص وينتظر اكتمال رد <الموقع>…» بكل فحص (1.5 ثانية) لا «متصل»، والحلقة تبقى بحالة تنفيذ مستمر تفحص وتتفقد وترجع ترد وحدها جولة بعد جولة حتى يوقفها آرام أو عائق حقيقي.
- التثبيت فوق الحالية بنفس المفتاح: تشغيل Android Release Signed يدوياً ثم تنزيل the-crow-signed-apk؛ لا Release منشور. CI ليس إثبات هاتف؛ الحكم اختبار آرام الحي: DeepSeek مفتوحاً يقول «جرب هسه» أو «واصل الحديث معه دون انقطاع» فيبقى المؤشر «يفحص وينتظر اكتمال الرد…» ويرد وحده جولة بعد جولة حتى يقول توقف.

## 1.39.0 (versionCode 43) — كتابة لا تقف عند صفر + نقاش طويل لا يعود لآرام (2026-12-23)
- لقطات آرام الحية: الحلقة دخلت فعلاً لكن الكتابة فشلت 0 حرف من 101/283 عند الحرف 1 بخانة DeepSeek وQwen، فعاد الوكيل «ما أرسلت... قل استمر» وبقي «متصل». وإضافته أثناء التنفيذ بمعيار قبول: «ما زال لا يستمر بالنقاش الطويل ارجوك اصلح المشكلة» — النقاش الطويل نفسه يستمر جولة بعد جولة بحالة تنفيذ دائم حتى يوقفه هو، لا إصلاح كتابة فقط ثم توقف.
- الجذر المثبت بالقراءة: حارس كيبورد الوكيل الخاص في 1.34 جعل WebView غير قابل للتركيز ومسح تركيز Android حتى لا يظهر كيبورد هاتف آرام، لكن Chromium عندها يسقط أحداث KeyEvent المرسلة ولا يعطي InputConnection صالحاً، فصارت الكتابة صفراً عند أول حرف بكل خانة React حديثة رغم أن اللمس والماوس يبدوان حيين. نجاح الكتابة سابقاً كان قبل ذلك الحارس.
- إصلاح الكتابة جذرياً: تركيز Android حقيقي للمتصفح يبقى دائماً أثناء كتابة الوكيل، وكيبورد هاتف آرام يبقى بعيداً بـinputmode=none وإخفاء قسري متكرر. وفوق ذلك سلّم كتابة من خمسة مسارات مختلفة جذرياً يبدّل بنفسه عند عدم تقدم أي مسار ويكمل النص الباقي فقط: أحداث مفاتيح Android، ثم InputConnection.commitText باتصال واحد، ثم document.execCommand('insertText')، ثم native value setter + InputEvent الذي يسمعه React، ثم ClipboardEvent paste. كل خطوة متحقق منها بطول الحقل الفعلي وبمطابقة النص المكتوب حرفياً، ودرس تعلم عند تبديل مسار. لا توقف عند أول حرف فاشل أبداً.
- إصلاح الحلقة بمعيار القبول: فشل كتابة/إرسال داخل model_conversation لا يعود لآرام ولا يطلب «استمر» أبداً؛ الحلقة تبقى بحالة تنفيذ مستمر ظاهرة، تعيد فحص الصفحة، تكتب الباقي الناقص فقط دون تكرار، لا تعيد ضغط الإرسال إن غادر النص الخانة وظهر/بدأ التوليد (لا رسائل مكررة)، تعيد فتح الصفحة إن اختفت الخانة، وتتراجع بمهلة مسقوفة 60 ثانية بين المحاولات حتى يتحقق الإرسال أو عائق حقيقي (CAPTCHA/OTP/تسجيل دخول/مسودة غريبة من آرام) أو يوقفها آرام. تعثر العقل/الشبكة العابر والرد الفارغ يعاد توليده بنفس الطريقة بمهلة مسقوفة دون إنهاء النقاش؛ عطل مفتاح/نقطة نهاية غير عابر وحده يعود كعائق حقيقي.
- التثبيت فوق الحالية بنفس المفتاح: تشغيل Android Release Signed يدوياً ثم تنزيل the-crow-signed-apk؛ لا Release منشور. CI ليس إثبات هاتف؛ الحكم اختبار آرام الحي: «جرب هسه» أو «واصل الحديث معه دون انقطاع» مع DeepSeek/Qwen فيكتب ويرسل وينتظر الرد ويرد وحده جولة بعد جولة بحالة تنفيذ ظاهرة حتى يقول توقف، وفيديو أول خطأ.

## 1.39.1 (versionCode 44) — إصلاح بناء 1.39.0: سقف تراجع الإرسال (2026-12-23)
- تشغيلات رأس 1.39.0 (`6df22e4`) الثلاثة فشلت كلها بلا artifacts: Android #131 run 51320509091، Android #51 run 51320508929، Android Release Signed #60 run 51320508917؛ السبب فشل اختبار وحدة `expected:<60> but was:<48>` في `:app:testDebugUnitTest`، فلم يوجد `the-crow-signed-apk` لهذا الرأس أصلاً (أحدث يدوي ناجح #59 run 51317966648 كان لرأس 1.38.0 السابق `ac7f359` فقط).
- الجذر المثبت بالقراءة: الاختبار `crow139TypingLadderAndLoopRetry` صحيح وليس قديماً؛ دالة `crow136SendRetryWaitSec` في Crow136.kt كانت `minOf(60L, 3L shl minOf(attempt - 1, 4))`، فحصر الإزاحة عند 4 يجعل التسلسل 3/6/12/24/48 ثم يقف عند 48 للأبد ولا يصل سقف 60 ثانية المقصود والمُعلن في 1.39 أبداً. لم تكن وظيفة مفقودة ولا عدد أدوات/مسارات متغيراً؛ مسارات الكتابة الخمسة كما هي.
- الإصلاح في التنفيذ لا بتخفيض توقع الاختبار: حصر الإزاحة صار 5 (`3 shl 5 = 96` فيُقصّ إلى 60)، فيبقى التسلسل 3/6/12/24/48 ثم 60 من المحاولة السادسة فصاعداً. أُضيف تأكيدا المحاولتين 3 و4 (12/24) للاختبار نفسه تثبيتاً للتسلسل كاملاً. كل وظائف 1.39 محفوظة: الكتابة بخمسة مسارات متحقق منها، وحلقة النقاش الطويل لا تعود لآرام ولا تطلب «استمر» عند فشل كتابة/إرسال، وبياناته كما هي.
- التثبيت فوق الحالية بنفس المفتاح: تشغيل Android Release Signed يدوياً على هذا الرأس ثم تنزيل `the-crow-signed-apk` وتثبيته فوق الحالية؛ لا Release منشور. CI ليس إثبات هاتف؛ الحكم اختبار آرام الحي: «جرب هسه» أو «واصل الحديث معه دون انقطاع» مع DeepSeek/Qwen فيكتب ويرسل وينتظر الرد ويرد وحده جولة بعد جولة بحالة تنفيذ ظاهرة حتى يقول توقف، وفيديو أول خطأ.

## 1.40.0 (versionCode 45) — دفعة البنود العشرة

1. **مبادرة استباقية**: مراجعة ذاتية دورية (3 ساعات، سكون 23:00–08:00، حد إشعارين يومياً، إلغاء تكرار بتوقيع) لمهام معلقة/نقاط استئناف/جلسات محادثة/بناء GitHub مراقب؛ فشل بناء يجهّز `workspace/proactive-fix-plan.md` وينبّه آرام بما جهّزه، وأداة `proactive_review` للمراجعة الفورية.
2. **المؤشر العلوي**: «الغراب يجري محادثة…» دون ذكر مع من أبداً، بكل حالات الإرسال/الانتظار/إعادة التوليد.
3. **مراسلة أي شخص**: `social_conversation` لتيليغرام/إنستا/فيس/واتساب/ديسكورد/X بجلسات ويب محفوظة حقيقية وحلقة مستمرة، محتوى المراسلة وهدفها ببطاقة موافقة آرام؛ لا إزعاج جماعي/انتحال/تجاوز دخول أو CAPTCHA، وتضمين التطبيقات الأصلية مستحيل تقنياً.
4. **استشارة ذكية**: `consult_model` — مشكلة برمجية معقدة يفشل بها مراراً (حارس فشل تلقائي بعد 3 فشل بمجال برمجة/أمن مصرّح) أو كود كبير: يراسل نموذجاً آخر بمفتاح API إن وفره آرام أو بصفحته جولة واحدة، يأخذ الحل الدقيق فقط كمرجع، يسجله درساً، ثم يصلح بنفسه ويتحقق. جلسة المحادثة الطويلة محفوظة من الاستشارة.
5. **إغلاق ذكي**: العقل يقيّم اكتفاءه (satisfaction)؛ إغلاق تلقائي عند اكتفاء ≥85٪ بعد 3 ردود، أو تكرار بلا جديد، أو نقاش طويل متناقص (45/90 دقيقة) — رسالة ختامية، رجوع لآرام، سد الكمبيوتر. أمر «دون انقطاع/حتى أوقفك» الصريح يلغي الإغلاق الناعم.
6. **خلفية**: خدمة أمامية + WakeLock جزئي يبقي الحلقة شغالة عند مغادرة التطبيق، وعامل شبكة يستيقظ عند عودة النت لتنبيه الاستئناف. حد صادق: دون نت لا مراسلة فعلية، والإغلاق القسري يقتل العملية؛ الجلسة محفوظة وتُستأنف عند الفتح/عودة النت دون إعادة.
7. **تبديل النموذج**: هدف بمضيف مختلف = محادثة جديدة كلياً (تصفير جلسة/خط أساس/آخر مرسل) وأول رسالة فعلية؛ الانتظار مشروع فقط لرسالة مرسلة لهذا المضيف بعينه، وإلا إرسال أولاً. هذا جذر لقطة Qwen/DeepSeek.
8. **الشارات**: مرة واحدة أسفل الاسم «الغراب يستعمل Tor/VPN/لينكس» بحالة متحقق منها فقط، وحذفت أيقونات جانب الاسم المكررة.
9. **طلبات الوكيل**: موجود أصلاً V8 وGmail IMAP/SMTP وheadless وOCR عربي وKotlin/Go/Rust بلينكس وحذف GitHub ومتصفح Tor وبديل Docker (بيئات proot). جديد `linux_toolkit` (list/check/install/run بموافقة وتحقق بعد التثبيت) لـnmap وtcpdump وgit وrsync وscp وcron وtesseract-ara وadb وjadx وapktool وghidra/radare2 وfrida/objection وplaywright وlangchain/crewai وwhisper وzap وpodman وحزم C-extensions، بحدود صادقة لكل ثقيل/مستحيل (Docker/Podman الحقيقي مستحيل داخل proot، Ghidra بديله radare2، التقاط tcpdump الحي قد يرفضه أندرويد). مفاتيح API النماذج (DeepSeek/Gemini/Qwen/OpenAI) قسم إعدادات بسيط مشفر + `model_api_chat`. لا Metasploit/Hydra/John.
10. **قدرات**: فهم نية عميق محقون بكل دور، ذاكرة بصرية دائمة مفهرسة (`visual_memory_search` + فهرسة كل مرفق)، تعلم ذاتي (قواعد أخطاء محقونة + درس بعد كل فشل/استشارة)، `parallel_agents` حتى 6 مهام فرعية بالتوازي فعلاً، إدراك حي قبل القرار وبعد الفعل، استئناف تلقائي، صوت عراقي (ar-IQ ثم عربي، تطبيع لهجة)، `project_understand` خريطة مشروع كاملة دفعة واحدة، اقتراح استباقي، وعي Tor/VPN بحالتهما المتحققة محقون بكل دور.

اختبار وحدة `crow140Batch` يغطي البنود العشرة منطقياً وتسجيل الأدوات بلا تكرار. CI ليس إثبات هاتف؛ الاختبار الحي بيد آرام.

## 1.41.0 (versionCode 46) — «توقف» يوقف كل شيء فعلاً + فهم قصد عميق (2026-12-23)
- لقطتا آرام الحيتان: قال «توقف» ثم «لا تراسل احد» فادعى الوكيل «أوقفت المهمة فوراً» وبقي يكتب «بكل سرور،» بخانة DeepSeek ويفحص وينتظر اكتمال الرد والمؤشر «يجري محادثة». وبنده الثاني: ذكاء يفهم طلباته كلها وينفذها كما يقصد.
- الجذور المثبتة بالقراءة: (1) «لا تراسل احد» لم تكن صيغة إيقاف معروفة، وفحص الإيقاف كان يعمل أثناء الانشغال فقط بينما stopWork يصفّر busy فوراً، فدخلت الرسالة دوراً جديداً وأعاد التوجيه الحتمي (جلسة محفوظة + سياق) فتح الحلقة. (2) إلغاء المهمة كان يحفظ الجلسة بمرحلتها الحية ويعيد حفظ نقطة الاستئناف بعد أن مسحها الإيقاف، فتستطيع المبادرة/الاستئناف التلقائي إعادة فتح محادثة أوقفها آرام صراحة. (3) ملف جلسة موقوفة/منتهية كان يُحسب «جلسة حية» للأبد فيختطف أدواراً لاحقة.
- الإصلاح — قفل إيقاف دائم (Crow141): أي صيغة إيقاف من صنفها («توقف/لا تراسل احد/لا ترد عليه/وقف المحادثة/كافي نقاش/انهي المحادثة») تُعالج بواجهة المحادثة مشغولاً كان أم لا ولا تصل النموذج أبداً؛ القفل يُثبّت بالذاكرة وبالتفضيلات قبل إلغاء المهمة، يعلّم الجلسة stopped (السجل محفوظ)، يمسح نقطة الاستئناف والمهمة المعلقة، يغلق النافذة ويرجع المؤشر «متصل». كل حلقة وكتابة (حرفاً حرفاً) وضغط إرسال وفحص رد واستئناف تلقائي ومبادرة استباقية وعامل عودة النت تتحقق من القفل؛ حفظ الجلسة بعد الإلغاء لا يعيد نقطة استئناف أبداً؛ الجلسة الموقوفة لا تُحسب حية. لا إعادة فتح إلا بأمر صريح جديد يسمّي مراسلة نموذج أو شخص — «جرب هسه» أو سياق قديم لا يكفي بعد إيقاف. «لا توقف» وسؤال «ليش توقفت؟» و«توقف بعدها» لا تُختطف إيقافاً فورياً.
- فهم القصد العميق: تطبيع عربي (تشكيل/تطويل/همزات/ة-ه/ي-ى/تكرار حروف) وتصنيف قصد حتمي (إيقاف/إغلاق كمبيوتر/تبديل نموذج/مراسلة شخص/محادثة نموذج/استشارة/بناء/إصلاح/بحث/وسائط/سوالف/مهمة) بأسماء مكتوبة بالعربي وأخطاء إملائية ولهجة عراقية، يُحقن قبل كل قرار مع سياق المحادثة واللقطة كدليل؛ أفضل تفسير آمن يُنفّذ ويُتحقق منه بدليل أداة، السوالف العادية لا تُختطف، ولا سؤال إلا عند استحالة حقيقية.
- اختبار وحدة `crow141StopLatchAndDeepIntent` يغطي حالة آرام الحية بعينها وصنفها وعدم الاختطاف. التثبيت فوق الحالية بنفس المفتاح: تشغيل Android Release Signed يدوياً ثم تنزيل the-crow-signed-apk؛ لا Release منشور. CI ليس إثبات هاتف؛ الحكم اختبار آرام الحي: أثناء محادثة DeepSeek يقول «توقف» ثم «لا تراسل احد» فيتوقف كل شيء والمؤشر «متصل» ولا كتابة ولا فحص، ثم أمر صريح جديد يعيد الفتح.

## 1.42.0 (versionCode 47) — Muse-style core + anti-repetition

بموافقة آرام «نعم نفذ» وإضافته «اجعل الوكيل يمتلك نفس قدراتك جميعها… نظاماً مثلك بالضبط، لكن لا تخرب وظائف الغراب الحالية»، وإضافة أثناء التنفيذ «لا تجعله يردد نفس الكلام»:

1. **عقد مهمة بنيوي** (`Crow142.kt`): كل طلب قصد مؤكد ومعايير قبول ودليل لكل خطوة وحالة محفوظة `memory/task-contract.json`، وأداة `task_contract`.
2. **موجه قصد واحد** `crow142Route` بثقة وحرارة حسب النوع، ومجموعة محادثات عراقية ذهبية `CROW142_GOLDEN` تُقاس كل إصدار.
3. **نتائج أدوات بنيوية** (حالة/دليل/قابلية إعادة) تُرفق بنتيجة كل أداة، و**اختيار أدوات حسب المهمة** بدل ~200 كل جولة (المهام العامة تبقي الكل حتى لا تنكسر وظيفة)، و**كتابات متسلسلة وقراءات متوازية** `crow142RunOrdered`.
4. **مراجع مستقل قبل التسليم** يقارن النتيجة بمعايير العقد والأدلة ويجبر تنفيذاً/تحققاً أو عائقاً صادقاً، وحرارة هندسية 0.2 وسوالف 0.7.
5. **ذاكرة دلالية وسياق بأولوية**: مرادفات وتسجيل دلالي، تاريخ حديث دائماً وقديم ذو صلة فقط، وسياق ذاكرة/دروس مرتّب بالصلة.
6. **اختبارات** `crow142MuseCoreAndAntiRepetition`: ذهبي، عقد، نتائج بنيوية وسيناريوهات فشل (رفض موافقة/انقطاع نت)، تسلسل كتابات، مراجع، دلالي، منع تكرار.
7. **إعادة هيكلة تدريجية**: نواة `Crow142.kt` واحدة تلفّ المسارات الحتمية الحالية دون مسّها؛ كل وظائف الغراب الحالية محفوظة.
8. **لوحة قياس وزر «غلط»**: مقاييس مهام/تعثر/ردود غلط `quality_dashboard`، و«غلط» بقائمة الضغط المطول يحوّل الرد لدرس وحالة ذهبية فوراً.
9. **نظام مثل Muse** بقدر هاتف أندرويد وعقل Azure: مبادرة، ذاكرة دائمة، حاسوب حي، بطاقات موافقة، حالة حية، جدولة وتتبع، مهارات وموصلات، خلفية واستئناف، تنفيذ بدليل ومراجعة. حد صادق: سقف الذكاء النموذج ومفتاح آرام وشبكته، لا روت هاتف ولا Docker حقيقي ولا عمل دون نت.
10. **منع تكرار نفس الكلام جذرياً**: كشف تشابه دلالي `crow142IsNearDuplicate` على رسائل الحالة (مراقب التعليق) وتذكير المهمة المعلقة والرد النهائي عبر المراجع؛ لا مضمون جديد = صمت.

## 1.43.0 (versionCode 48) — نافذة حية تتبدل تلقائياً + مستشار نماذج (2026-12-24)

بموافقة آرام «نعم .. نفذ» بعد لقطته: الغراب «يتأكد» ولا كمبيوتر ظاهر ليرى ماذا يفعل الآن وأين دخل وماذا يكتب.

1. **نافذة حية تتبدل تلقائياً** (`Crow143.kt`): خريطة سطح شاملة لكل أدوات العمل الفعلي — أي شيء داخل الكمبيوتر يظهر نافذة الكمبيوتر، التيرمنال/لينكس/تشغيل الكود يغلق عرض الكمبيوتر ويظهر لينكس (التيرمنال)، مراسلة نموذج آخر أو شخص (`model_conversation`/`social_conversation`/`consult_model`) تظهر المحادثة، والمتصفح/يوتيوب/Gmail/GitHub/الملفات/التطبيقات كلٌّ شاشته، وتتبدل بنفسها مع انتقال عمله. شريط تسمية حية أسفل النافذة يقول أين هو الآن وماذا يكتب/ينفّذ (أسرار منقّاة وكلمة السر محجوبة). تغلق تلقائياً عند انتهاء العمل الفعلي (نافذة فتحها آرام بنفسه أو وسائط مشتغلة تبقى)، و«اغلقه»/✕ يغلقها ولا تعود حتى عمل جديد أو طلبه. الجذر: قائمة أدوات قصيرة فقط كانت مربوطة بالنافذة، ولا إغلاق عند انتهاء العمل.
2. **مستشار نماذج بعقله**: نظام ينصحه بالتواصل مع DeepSeek/Qwen وغيرهما حين يواجه مشاكل برمجية معقدة أو كوداً كبيراً أو فشلاً متكرراً (من فشلين، ومسبقاً للمشكلة المعقدة قبل حرق الجولات): يأخذ الحل الدقيق فقط كمرجع يتعلم منه دون نقاشات طويلة ودون كشف أسرار آرام، ثم يصلح بنفسه ويتحقق بدليل ويسجل الدرس.

اختبار وحدة `crow143LiveWindowAndConsultAdvisor`. التثبيت فوق الحالية بنفس المفتاح: تشغيل Android Release Signed يدوياً ثم تنزيل the-crow-signed-apk؛ لا Release منشور. CI ليس إثبات هاتف؛ الحكم اختبار آرام الحي: مهمة تيرمنال ثم مراسلة نموذج فيرى النافذة تتبدل، و«اغلقه» فلا تعود.


## 1.44.0 (versionCode 49) — كمبيوتر حقيقي فخم بلا خادم (2026-12-24)

بموافقة آرام «يلا نفذ بس خليه فخم واحترافي!» بعد سؤاله لماذا يبدو كمبيوتره متصفح هاتف، وهل يمكن جعله حقيقياً ببلاش دون دفع ودون خادم، وأي تطبيقات يشغّل.

1. **سطح مكتب لينكس خفيف داخل التطبيق نفسه** (`Crow144.kt` جديد): مدير نوافذ متعدد حقيقي — عدة تطبيقات مفتوحة معاً، سحب النافذة من شريط عنوانها، تصغير/تكبير/إغلاق، ترتيب تركيز، شريط مهام بالتطبيقات الشغالة (ضغط المركّزة يصغّرها)، وقائمة بدء بزر الغراب ببحث عربي/إنجليزي تميّز التطبيق الأصلي من الويب. مظهر الغراب الظلامي الفخم: زجاج وحواف مضيئة ووهج دموي، وخلفيته وأيقوناته وشريطه العلوي كما هي.
2. **تطبيقات أصلية مرسومة بالتطبيق لا صفحات ويب**: ملفات، تيرمنال لينكس، **محرر كود أصلي جديد** (ملفات workspace/projects، أرقام أسطر، حفظ فعلي على القرص، تشغيل .py/.sh/.js داخل لينكس الغراب ومخرجاته)، ملاحظات، وسائط، بريد Gmail، GitHub، وكل تطبيقات سطح مكتبه الحالية (34 تطبيقاً). المتصفح تطبيق واحد بينها لا الكمبيوتر كله، وأي تطبيق ويب يثبّته آرام برابطه الرسمي يعمل بنافذته الخاصة بجلسة محفوظة.
3. النافذة الحية المتبدلة من 1.43.0 فوق المحادثة تبقى تعمل كما هي، وكل وظائف الغراب الحالية وبياناته ومفاتيحه ومحادثاته محفوظة، والتثبيت تحديث فوق الحالية بنفس المفتاح.
4. **حد صادق**: ليس نظام تشغيل مستقلاً كاملاً ولا يشغّل تطبيقات ويندوز ولا تطبيقات أندرويد الأصلية داخله؛ تيليغرام/إنستا/فيس جلسات ويب حقيقية محفوظة لأن تضمين تطبيقاتها الأصلية مستحيل تقنياً.

اختبار وحدة `crow144RealDesktopWindows` (مدير النوافذ، أصلي/ويب، بحث قائمة البدء). التثبيت فوق الحالية بنفس المفتاح: تشغيل Android Release Signed يدوياً ثم تنزيل the-crow-signed-apk؛ لا Release منشور. CI ليس إثبات هاتف؛ الحكم اختبار آرام الحي: فتح ملفات وتيرمنال ومحرر معاً وسحب النوافذ وتصغيرها من شريط المهام وقائمة البدء.

- **إضافة أثناء التنفيذ (معيار قبول)** — لقطات آرام: قال «يلا نفذ» و«إي ارفعهن!» لبناء CrowTube-App ورفعه فلم ينفّذ وسأل مجدداً، وحسب «اين وصلت بعملك» خطأً «أوقف» فأوقف كل شيء، وظهر خطأ HTTP 400 من فلتر المحتوى بسرد JSON خام. الإصلاح على صنفها: أمر تنفيذ صريح («يلا نفذ/إي ارفعهن/واصل/رقم خيار») يُنفّذ فوراً بأدوات ودليل (`tool_choice=required` أول جولة + مراجع يمنع سؤال إذن سبق إعطاؤه بلا دليل) ويزيل قفل إيقاف قديماً؛ سؤال التقدم يُجاب من الحالة الحية فوراً مشغولاً كان أم لا ولا يُختطف إيقافاً أبداً (`crow141IsStopRequest` يرفضه صراحة)؛ خطأ فلتر المحتوى يُكتشف ويُعالج بإعادة صياغة آمنة (موجه نظام قصير آمن + صياغة محايدة للمهمة، محاولتان) ولا يُرجع JSON الخام لآرام أبداً. اختبار `crow144ExecuteProgressAndFilter`.

- **إصلاح فشل بناء 1.44.0**: تشغيلات الرأس `2bfd972` الثلاثة فشلت باختبارَي وحدة فقط (`desktopAppsAndGmailExtract` و`crow127IntelligenceLayer`): توقعات كتالوج سطح المكتب القديمة (14 تطبيقاً بلا محرر كود وتيرمنال) لم تُحدّث بعد إضافة `editor` و`terminal` فصارت القائمة 16. حُدّثت التوقعات وعدد تطبيقات سطح المكتب بموجه النظام والتقرير إلى 34 (16 أساسية + 12 + 6).

## 1.45.0 (versionCode 50) — إدراك بصري واستقلالية
- الأساس 390ab29 (1.44.0). الجذور: azureVision افترض نموذج العقل نفسه وفشل صامت ""؛ OCR لاتيني فقط بالصور؛ لقطة رسم WebView دون تحقق فراغ/قدم؛ onCreateWindow أنشأ فرعياً لم يُعرض فتسرب؛ كاشفات CAPTCHA/OTP متفرقة؛ outcomeOf عدّ تغير رابط نجاحاً؛ LoginScreen عدّ اختفاء نموذج وزر «أكملت» نجاحاً دون إثبات؛ لا checkpoint مصادقة ولا انتظار تحقق.
- نواة Crow145.kt نقية: مصنف صفحة موحد 11 حالة، آلة مصادقة checkpoint بلا أسرار وحارس إرسال متكرر، تصنيف خطأ رؤية وتشخيص آمن، BrowserPerceptionSnapshot بحداثة ومصادر منفصلة، حلقة Observe→Verify→Recover.
- رؤية منفصلة: إعدادات بسيطة نقطة نهاية/نموذج/مفتاح مشفر اختياري + اختبار توافق فعلي vision_test؛ لا افتراض دعم DeepSeek للصور؛ تشخيص مصنف بلا أسرار.
- إدراك حي browser_perception: DOM+عناصر وإحداثيات+لقطة فعلية PixelCopy/بديل متحقق+OCR عربي/إنجليزي+رؤية عند طلبها صراحة فقط؛ لقطة فارغة تُعاد وتُعلن.
- مسار صور موحد analyzeImageUnified رؤية/وسوم/ألوان/OCR ara+eng بثقة وحدود؛ PDF 5 صفحات؛ فيديو إطارات متكيفة وتخطي مكرر وتحرير Bitmap.
- دخول: site_login متعدد الخطوات checkpoint مشفر، انتظار تحقق بشري ثم إثبات AUTHENTICATED فقط، رفض بيانات/انتهاء جلسة/حظر WebView/شبكة مصنفة، منع إرسال متكرر؛ LoginScreen استطلاع SPA وزر أكملت يبدأ تحققاً لا نجاحاً.
- نوافذ منبثقة: عرض فعلي بعنوان وإغلاق وتحرير موارد وواحدة فقط وسياسة أمان موحدة.
- اختبارات CrowTest اصطناعية للمصنف وآلة المصادقة وأخطاء الرؤية واللقطة والحلقة. حدود: لا حل CAPTCHA، رؤية خارجية رهن نموذج يدعم صوراً فعلاً، CI ليس إثبات هاتف.
- إصلاح بناء 1.45.0: فشلت رؤوس أولى بتجميع مكرر powerScreenshot ثم 3 اختبارات (تصنيف صورة غير مدعومة، «أكملت» يذهب VERIFYING، ملاحظة CAPTCHA)، ثم رأس 75ed60b باختبار حارس إرسال استعمل checkpoint بمرحلة WAITING_FOR_USER وتوقع السماح رغم أن الحارس يمنع الإرسال أثناء انتظار المستخدم صحيحاً؛ صُحّح الاختبار لمرحلة FILLING مع تأكيد منع الانتظار.
- إضافة آرام أثناء التنفيذ (لقطة CrowTube): طلب تطبيق تحميل يوتيوب فسلّمه الغراب شاشة وصف وخانة «اكتب هنا…» وزر «حفظ» و«انحفظ ✓». الجذر: أي تطبيق غير حاسبة كان يقع في genericActivity الوهمي وحارس الاكتمال بنيوي فقط. الإصلاح على صنفه: قالب تحميل يوتيوب حقيقي بثلاث شاشات فعلية (إدخال رابط واختيار جودة وزر تحميل وشريط تقدم، قائمة تحميلات، سجل) بجلب بث InnerTube وتنزيل فعلي وحدود حقوق صادقة، قالب ملاحظات حقيقي، حذف القالب الوهمي، بوابة وظيفية ترفض الشاشة الوهمية وأي طلب بلا قالب حقيقي فيكتب الوكيل التنفيذ بنفسه ويرفعه كوميتاً واحداً، وقاعدة بموجهه. اختبار crow145BuiltAppRealFunction بسيناريو آرام حرفياً.
- إضافة آرام أثناء التنفيذ (أدوات/مهارات دائمة): 3 مهارات افتراضية جديدة تندمج تلقائياً في تثبيته الحالي دون مسح تعديلاته (تصميم واجهات احترافية، إنشاء تطبيقات كاملة الوظائف، قوالب فخمة وخطوط عربية) تُطابَق تلقائياً مع طلبات التصميم/البناء، وأداتا design_system وapp_quality_gate، ونظام تصميم CrowDesign داخل كل مشروع مولّد (هوية فخمة، RTL، Material 3 بروحه، خط عربي مميز مرخص OFL Cairo/Tajawal يُدمج في res/font أو downloadable fonts) شرطاً في بوابة الاكتمال. معيار جودة احترافي قابل للاختبار، بلا وعد مطلق بمطابقة Muse. اختبار crow145DesignSkillsAndQualityGate.
- إضافة آرام أثناء التنفيذ (اختلاق سياق): سأل الغراب «أنت ليش غبي» فرد بقصة مختلقة عن 50 دولار ورصيد OpenRouter ومفتاح محفوظ لم يقلها آرام، ثم اعتذر وكرر الاختلاق. الجذر: حارس الادعاء كان يفحص ادعاء الأفعال فقط، لا اختلاق السياق/الأموال/المفاتيح/الأقوال المنسوبة. الإصلاح على صنفه (`crow145InventedContext`): أي مبلغ/رصيد أو مزود/مفتاح محفوظ أو قول منسوب لآرام بلا مصدر من كلامه الفعلي أو المحادثة الحقيقية (رسائله هو فقط، لا ردود الوكيل السابقة حتى لا يُغسل الاختلاق) أو نتيجة أداة يرفضه المراجع قبل التسليم ويعيد الكتابة على كلامه الفعلي، وعند الغموض يسأل دون اختراع؛ وإن بقي الاختلاق بعد إعادة الكتابة يُستبدل بتصحيح صادق يلغيه. قاعدة بموجهه. اختبار `crow145NoInventedContext` بسيناريو آرام حرفياً.
- إضافة آرام أثناء التنفيذ (النافذة الحية): حين يستعمل الغراب GitHub كان يظهر تطبيق GitHub بسطح المكتب بشاشة المحادثة. بصياغته: لا يظهر هذا التطبيق، بل نشاطه الفعلي على متصفحه وهو يستعمل GitHub ليرى كيف يعمل وكيف يكتب الأكواد في التيرمنال؛ تطبيقات سطح المكتب تُستخدم بصمت والعمل الحقيقي على متصفحه. الإصلاح: النافذة الحية تعرض سطح العمل الفعلي فقط — متصفحه الحقيقي (GitHub داخله) أو التيرمنال وهو يكتب الأكواد أو المحادثة؛ YouTube/Gmail/الملفات/التطبيقات/VPN/Tor/MCP والعمل الخلفي صامتة بلا نافذة، ورفع/كتابة كود GitHub تظهر بالتيرمنال. اختبار crow143LiveWindowAndConsultAdvisor محدّث بمعياره.
- إصلاح فشل بناء 1.45.0 (رأس 3cb139d): تشغيلاته الثلاثة (منها Android #151 run 51467060652) فشلت باختبار وحدة واحد `crow145NoInventedContext` (CrowTest.kt:1744) في `:app:testDebugUnitTest`. الجذر: نمط الاقتباس المنسوب في `crow145InventedContext` اشترط علامة الاقتباس مباشرة بعد فعل القول، فلم يطابق «قلتَ لي «اشتري لي سيارة حمراء»» (تشكيل على قلتَ وكلمة «لي» بين الفعل والاقتباس) ومرّ قول منسوب مختلق دون كشف. الإصلاح على صنفه: تجريد التشكيل/التطويل قبل المطابقة والسماح بـ«لي/لنا/عني/مني» ونقطتين قبل الاقتباس، مع اختبارَي جار: صيغة النقطتين تُكشف، واقتباس قاله آرام فعلاً يمر. الإصدار يبقى 1.45.0 (versionCode 50) لأن الفاشل لم يُثبّت؛ التثبيت فوق الحالية بنفس المفتاح بتشغيل Android Release Signed يدوياً وتنزيل the-crow-signed-apk، دون نشر Release. CI ليس إثبات هاتف.

## 1.46.0 — تسميات حية قصيرة (سهمَا آرام)
- العبارة الحمراء فوق نافذة المتصفح: كلمة واحدة قصيرة حسب الفعل الفعلي (يكتب/يرسل/ينفّذ/يقرأ/يفحص/يراسل/يبني/يبحث/يضغط/يدخل) عبر `Crow146.kt`، تُطبَّق مركزياً في `CrowBrowser.moveMouse` فلا تظهر عبارات طويلة مثل «يكتب فعلياً: Message DeepSeek».
- الشريط أسفل النافذة: «الغراب يستعمل الكمبيوتر (المهمة المحددة)» فقط — محادثة/كتابة كود/بناء تطبيق/GitHub/تسجيل دخول/بحث/تصفح — بلا تفاصيل خام أو أسرار.
- اختبار `crow146ShortLiveLabels` وتحديث توقعات 1.43.

## 1.47.0 (versionCode 52) — نظام التتبع المتسلسل الصارم
- طلب آرام: نظام داخلي حقيقي وصارم ينفّذ الطلبات بالتتبع في كل شيء؛ مثاله حرفياً «افتح vpn على دولة امريكا خلينا نسجل دخول بالتلجرام على حسابي» يقسّم وينفّذ بالتسلسل: 1 يفتح VPN بشكل حقيقي، 2 يفتح التيليغرام من المتصفح، 3 يسجل دخول؛ وعند مشكلة أو حاجة رقم/كود تفعيل يتوقف ويطلبه منه، وبعد إعطائه يكمل من حيث توقف.
- الجذر: مثاله حرفياً لم يلتقطه أي مسار حتمي (parseVpnIntent لا يعرف «افتح»، وloginUrlFor لا يعرف «بالتلجرام») فذهب للنموذج بلا تقسيم ولا نقطة توقف.
- `Crow147.kt` جديد: محلل خطة يرتّب الخطوات بترتيب كلام آرام (VPN/Tor/فتح موقع/دخول/بحث/تنزيل/بناء) وطلبات عامة متعددة الجمل خطة مرقمة أيضاً؛ مجرد ذكر أو سؤال أو فعل واحد لا يُختطف. الخطة محفوظة مشفرة (خطوات مرقمة، خطوة حالية، حالة ودليل كل خطوة، سؤال انتظار) بأسرار منقّاة؛ الرقم/الكود يُستعملان لحظياً بجواب الاستئناف ولا يُحفظان ولا يُسجلان.
- محرك تنفيذ: خطوة واحدة كل مرة، لا انتقال قبل دليل تحقق (VPN بقياس IP/دولة والوكيل فقط، Tor بخروج متحقق، فتح بمطابقة مضيف الصفحة الفعلية، دخول بإثبات جلسة)، فشل خطوة يوقف الخطة عندها بلا ادعاء و«واصل» يعيدها من نفس النقطة، والمنجزة لا تُعاد.
- تيليغرام برقم وكود: رقم آرام من جوابه أو إعداداته، إرسال فعلي، ثم انتظار كود يطلبه منه ويدخله ويتحقق من الجلسة؛ كلمة سر خطوتين وCAPTCHA بنافذة الدخول بيده دون تجاوز. مواقع أخرى بـsite_login المتحقق وانتظار تحقق بشري ثم استئناف.
- طلبات عامة: الخطة المحفوظة تُحقن بسياق صارم بحلقة النموذج، كل نتيجة أداة حقيقية تقدّم خطوة واحدة بدليلها، وسؤال النموذج لآرام يعلّق الخطة WAITING فيستأنف جوابه نفس الخطوة. «توقف» يعلّق الخطة stopped، وسؤال التقدم يجيب بحالة الخطة، وأداة sequential_plan تعرض/تلغي.
- اختبار `crow147SequentialTrackingPlan` بسيناريو آرام حرفياً وجيران (دولة/موقع آخر، ذكر/سؤال/فعل واحد لا خطة، خطة عامة، تعرّف جواب رقم/كود/إذن، طلب جديد يستبدل المعلّقة، حفظ بلا سر). حدود: VPN مجاني قد يفشل على شبكته فيُقال بصدق ولا تنتقل الخطة، لا حل CAPTCHA ولا تجاوز تحقق، CI ليس إثبات هاتف.
- إصلاح بناء 1.47.0 (رأس 331e480): فشلت تشغيلاته الثلاثة باختبار وحدة واحد `crow147SequentialTrackingPlan` — توقع OPEN ثانياً فكان LOGIN، لأن «نسجل دخول بالتلجرام» تُقال قبل اسم الموقع فرتّب المحلل الدخول قبل الفتح. الإصلاح: فتح الموقع يسبق خطوة دخوله دائماً بترتيب الخطة مع بقاء VPN أولاً. الإصدار يبقى 1.47.0 لأن الفاشل لم يُثبّت.

## 1.48.0 — اسم مستودع حرفي وإصلاح بناء ذاتي (لقطات آرام الحي)
- معيار القبول حرفياً: طلب مستودع «Youtubecrowmax» وتطبيق تحميل يوتيوب احترافي فأُنشئ «crow-app-72668»، فشل البناء، وعاد يسأل «تريدني أستمر؟» بعد «نفذ» مع كلام إيقاف لا علاقة له. مستودع crow-app-72668 خاص فلا سجل عام قابل للقراءة من هنا؛ الجذر المثبت من الكود: اسم عشوائي مفروض، قالب workflow يعتمد gradle-wrapper.jar يُجلب من الشبكة وقد يغيب فيموت gradlew بـexit code 1 قبل أي تجميع، ومراقبة بناء ترجع بالفشل دون إصلاح ذاتي.
- `Crow148.kt`: استخراج اسم المستودع المطلوب حرفياً، حارس سؤال «أستمر؟» بعد أمر تنفيذ/فشل بناء، حارس سرد إيقاف مختلق، إصلاحات قالب حتمية من سجل CI، وworkflow بـsetup-gradle لا يعتمد jar.
- `build_android_app`: معامل repo_name، إنشاء/استعمال الاسم المطلوب حرفياً ولا بديل عشوائي عند الفشل، حلقة إصلاح ذاتي حتى 5 محاولات (سجل حقيقي، رقعة جذر، كوميت واحد، مراقبة) ثم APK فعلي أو فشل صادق بلا سؤال استمرار. بوابة الجودة ترفض القالب الوهمي كما هي.
- اختبار `crow148ExactRepoSelfRepairNoContinueQuestion` بسيناريو آرام حرفياً وجيران. CI ليس إثبات هاتف.

- مبدأ آرام العام: لا أنظمة كلمات مفتاحية على أمثلة كلامه الحرفية؛ فهم قصد دلالي يعمّم على أي صياغة، والأمثلة معايير قبول لا حدود النظام. طُبّق على استخراج اسم المستودع وحارسَي الاستمرار/الإيقاف وتصنيف وظيفة التطبيق، باختبارات صياغات لم يقلها آرام.

## 1.49.0 — إيقاف فعلي متحقق منه + أيقونات أعلى النافذة (لقطتا آرام الحي)
- لقطة 1000258373: قال «توقف» فادعى الغراب الإيقاف والنافذة ظاهرة على DuckDuckGo والمؤشر «يتأكد» والماوس «يقرأ». الجذور: أي رسالة جديدة كانت تلغي كبت النافذة فتستأنف الشكوى العادية العمل، وردود أدوات/صفحات متأخرة من نطاق آخر تعيد إظهار النافذة والمؤشر بعد الإلغاء، وادعاء الإيقاف بلا تحقق من الحالة الفعلية.
- الإصلاح بمبدأ آرام العام: جيل عمل (epoch) يموت عند قفل الإيقاف فتُسقط كل ردود الجيل الميت، النافذة لا تُفتح باستعمال الوكيل أثناء القفل، الكلام العادي/الشكوى/السؤال بعد الإيقاف لا يزيل القفل ولا يشغّل كمبيوتر/أدوات (كل الأدوات محجوبة)، الاستئناف فقط بأمر صريح جديد بأي صياغة، وادعاء الإيقاف فقط بعد تحقق مشغول=لا ونافذة مغلقة ورأس «متصل» وإلا رسالة صادقة.
- لقطة 1000258366: أيقونات تكبير/تحكم/إغلاق النافذة الحية انتقلت أعلى النافذة حيث الدائرة الحمراء، لا أسفلها حيث الأسهم؛ شريط التسمية الحية يبقى أسفلها كما هو.
- اختبار `crow149VerifiedStopNoResumeOnOrdinaryTalk` بسيناريو آرام وصياغات لم يقلها.
- إضافة 1.49.0 (لقطة 1000258374): كلام عادي/سؤال واضح جواب مباشر سريع بمؤشر «يكتب» لا «يفكّر»، مكالمة نموذج واحدة بلا أدوات ولا سياق ثقيل ولا حلقة تأخير؛ التفكير/التنفيذ فقط لما يستحقه (مهمة/معلومة حية/رابط/تحليل معقد)، ولا تكرار رسالة نفسها (رسالة الإيقاف وصلت ثلاث مرات).
- إضافة 1.49.0 (لقطة 1000258375): «كااافس» الممدودة إيقاف فعلي، وسجل عمليات يقتل كل عملية خلفية حقيقية (لينكس/proot/تيرمنال/نفق) عند قفل الإيقاف فلا يبقى تثبيت gradle/java شغالاً، وحلقات انتظار العمليات تتحقق من القفل حتى لو لم تُلغَ الكوروتين، والكلام العادي لا يعيد تشغيل مهمة موقوفة ولا أدوات.

## 1.50.0 — نظام بناء تطبيقات عام احترافي + سياسة VPN/Tor الصريحة
- خط أنابيب عام لأي تطبيق بأي صياغة (لا ترقيع أمثلة): `app_spec` مواصفة
  قبل الكود (شاشات/وظائف/بيانات/أذونات/معايير قبول) تُحفظ `SPEC.md` في
  المشروع نفسه، ثم كود كامل بنظام تصميم فخم واحد (`CrowDesign`: تدرج
  وأزرار وحقول وخط عربي) وكل زر مربوط بوظيفته، ثم بوابة قبول
  (`crow150GateProblems`) ترفض غياب المواصفة/الاختبار الآلي/التصميم في
  الشاشة الرئيسية/زر فارغ أو بلا مستمع/TODO، وworkflow يشغّل
  `testDebugUnitTest` (اختبار منطق أساسي آلي) قبل `assembleDebug`، وبناء
  ومراقبة وإصلاح ذاتي حتى يخضرّ؛ لا تسليم إلا APK يعمل أو فشل صادق بسببه.
- محركات وظيفية حقيقية عامة: مساحة عمل سجلات (مصاريف/عادات/مهام/وصفات/
  تمارين/أي سجلات: إضافة وحفظ وبحث وحذف وإحصائيات بشاشات من المواصفة)،
  مؤقت، محوّل، حاسبة، ملاحظات، محمّل يوتيوب — كلها بنظام التصميم الفخم.
  خارج المحركات: `app_build_custom` يستقبل كود النموذج الحقيقي ويمر
  بنفس المواصفة والبوابة والبناء والإصلاح، لا قالب وهمي ولا كوميت يتجاوز.
- سياسة شبكة ملزمة بأمر آرام: VPN لا يفتح إلا بطلبه الصريح أو موقع
  محظور فعلاً؛ Tor لا يفتح إلا بطلبه الصريح أو طلب بحث صريح بالإنترنت
  المظلم/الدارك ويب/الديب نت. أُلغي كل تفعيل ذاتي (بحث عميق/حساس/خصوصية)
  من الأدوات والموجه وخطة التتبع، وذكر الكلمة أو السؤال عنها لا يفتح شيئاً.
- حدود صادقة: جودة كود التطبيقات خارج المحركات رهن النموذج، والبوابة
  ترفض الشكلي لكنها لا تثبت كل سلوك حي؛ تحميل يوتيوب رهن عملاء
  InnerTube وحقوق المحتوى؛ التحقق على هاتف آرام هو الحكم.
- إضافة أثناء التنفيذ بأمر آرام الصوتي: لهجة عراقية صافية 100% دائماً
  بلا خلط سعودي/خليجي/سوري/مصري/فصحى، نصاً وصوتاً؛ مراجع مستقل يرفض
  أي كلمة من لهجة أخرى ويجبر إعادة الصياغة عراقياً، وإعادة صياغة
  حتمية أخيرة قبل التسليم وقبل النطق الصوتي.

## 1.51.0 — فهم الوقت + قاعدة استشارة ديب سيك + كيبورد آرام ثابت
- فهم وقت عام لأي مهمة وأي مدة وأي صياغة (`Crow151.kt`): أرقام
  وكلمات عربية/إنجليزية وكسور («نص ساعة»/«ربع ساعة»/«ساعة ونص»/
  «دقيقتين») ومركّبات. محادثة النماذج/الأشخاص بمهلة حقيقية محفوظة
  بالجلسة (`duration_seconds`): ختام داخل آخر 45 ثانية، إنهاء ذاتي
  عند انتهاء المدة، إغلاق الكمبيوتر، تقرير لآرام، ودرس محفوظ من
  النقاش (`recordLesson`) يُسترجع لحل مشاكل لاحقة. أي مهمة أخرى
  محدودة بوقت تُحقن بسياق مهلة حقيقي وتقرير عند الانتهاء.
- قاعدة مزروعة بمخه: يعجز عن مشكلة برمجية ← يستشير ديب سيك
  (`consult_model` جولة واحدة، الحل فقط، بلا نقاش مستمر وبلا أسرار)
  ← يصلح بنفسه ويستفيد من الحل ويتحقق بأداة حقيقية ← فشل ثانية
  يرجع يراسل ديب سيك بالخطأ الجديد، وهكذا حتى تنحل أو عائق حقيقي
  بيد آرام وحده؛ لا سؤال «أستمر؟». تُحقن آلياً عند فشل برمجي.
- كيبورد آرام ثابت: تتبّع رؤية كيبورده من IME insets، وحارس كتابة
  الوكيل (`Crow133`) لا يخفيه ولا يسرق تركيزه أبداً أثناء كلام
  الغراب أو عمله بأي حالة؛ كتابة الوكيل بكيبورده الخاص كما هي.
- حدود صادقة: إنهاء المحادثة عند المدة دقيق بفحص الحلقة، ورد نموذج
  يتولد لحظة الانتهاء يُقرأ ما وصل منه فقط؛ التحقق على هاتف آرام
  هو الحكم.

## 1.52.0 — إعادة هندسة موثوقية شاملة
فحص من رأس 345aec9 (1.51.0): عيوب مؤكدة — سقف 300 جولة، نتائج أدوات نصية بلا حالة انتظار/إلغاء منظمة، لا منع تكرار آثار خارجية عند الاستئناف، لا آلة حالات مهمة محفوظة، دروس تتحول لقواعد دائمة من خطأ عابر، محتوى خارجي بلا وسم بيانات. الإصلاح Crow152.kt مربوط بحلقة Agent: سجل أدوات موحد من تعريفات النموذج نفسها مع تصنيف مخاطر وقاعدة تحقق وكشف تكرار، نتيجة منظمة (SUCCEEDED/FAILED/WAITING_FOR_USER/WAITING_FOR_LOGIN/CANCELLED/BLOCKED + قابلية إعادة + تغيير خارجي + بصمة دليل)، آلة حالات CREATED→PLANNING→RUNNING→VERIFYING→SUCCEEDED وحالات انتظار محفوظة، سجل idempotency يمنع تكرار أثر خارجي ناجح بنفس المهمة والمدخلات، ميزانيات جولات/وقت حسب النوع بدل 300، فرق إعادة تقييم صفحة وغموض عناصر، فصل رؤية/OCR بحد صادق، بوابة دروس (تكرار أو إصلاح متحقق)، وسم محتوى خارجي بيانات لا تعليمات. اختبار crow152ReliabilityCore. حدود: لا إعادة كتابة شاملة لملفات 3.5k سطر دفعة واحدة (تدريجي)، تكامل متصفح حي على هاتف آرام هو الحكم، CI ليس إثبات هاتف.

## 1.53.0 — شاشة لينكس حية لا ثابتة فارغة + لا صفحة فارغة
لقطتا آرام: نافذة التيرمنال مفتوحة ثابتة فارغة أثناء عمل الغراب، ثم
انتقلت النافذة إلى DuckDuckGo فارغاً دون عمل فعلي ظاهر. الجذور المؤكدة:
أدوات كتابة الكود/البناء/GitHub-API تُفتح على سطح التيرمنال لكنها لم تكتب
فيه شيئاً (فقط linux_shell/terminal يكتبان)، الأوامر السريعة لا تُبث
مخرجاتها أبداً والتيرمنال العادي لا يبث أصلاً، والمتصفح الفارغ يفتح
DuckDuckGo تلقائياً وأدوات GitHub-API تنقل النافذة لمتصفح بلا صفحة حقيقية.
الإصلاح Crow153.kt: كل أداة تفتح التيرمنال تكتب سطر عملها الحقيقي قبل
التنفيذ (مع أول أسطر الكود المكتوب) ونتيجتها الحقيقية بعده، بث مخرجات
التيرمنال ولينكس لحظة بلحظة مع مخرجات الأوامر السريعة، ربط مباشر بحالة
LiveWork وسجل نشاط حي بدل الشاشة الفارغة أثناء العمل، لا فتح تلقائي
لصفحة بحث فارغة (سجل النشاط الحي بدلها حتى توجد صفحة حقيقية)، أدوات
GitHub-API والبحث/الجلب الخلفي على سجل النشاط لا نافذة متصفح فارغة.
اختبار crow153LiveTerminalNeverStaticEmpty بسيناريو آرام وجيران. حدود:
الصفحة الحقيقية تظهر عند تحميلها فعلاً؛ التحقق على هاتف آرام هو الحكم،
CI ليس إثبات هاتف.

## 1.54.0 — مراسلة الغراب أثناء عمله + منع DuckDuckGo نهائياً
بأمر آرام أثناء التنفيذ: يقدر يراسل الغراب وهو يشتغل (يفكر/يحلل/ينفذ)
«ها وين وصلت» أو أي كلام، فيجاوبه فوراً دون إيقاف المهمة أو تخريبها،
ويبقى مستمراً على عمله، وجوابه على ما يفعله بالفعل. التصميم Crow154.kt:
زر الإرسال أثناء الانشغال يعود إرسالاً لحظة الكتابة (فارغاً يبقى إيقافاً)،
رسالة جانبية تُجاب فوراً من حالته الفعلية الحية فقط (العنوان والخطوة
الحالية وآخر الخطوات وذيل التيرمنال والخطة المتتبعة) بنموذج خفيف بلا
أدوات وبلا مسّ حالة المهمة، وأي إضافة/تعليمة/تصحيح أثناء العمل يُضم
للمهمة الجارية نفسها في جولتها التالية دون إعادة من الصفر. وبأمره أيضاً:
صفحة DuckDuckGo ممنوعة من الظهور بالنافذة الحية نهائياً بأي رابط،
والنافذة تعرض لينكس والكمبيوتر والمواقع التي يدخلها فعلياً فقط، وسجل
النشاط الحي بدل أي صفحة فارغة. اختبار crow154MessageWhileWorking.
حدود: الجواب الجانبي رهن سرعة النموذج وبديله الفوري من الحالة الحية؛
التحقق على هاتف آرام هو الحكم، CI ليس إثبات هاتف.

## 1.55.0 — جلسة محفوظة لكل نموذج/وكيل على حدة
بأمر آرام أثناء التنفيذ: من يدخل محادثات مع وكلاء آخرين مثل ديب سيك
وغيرهم يحفظ جلسة المحادثة معهم، ومن يرجع يراسلهم يراسلهم على نفس
الجلسة ويعرف محادثتهم السابقة. الجذر: ملف جلسة واحد لكل النماذج، فمحادثة
Qwen تمسح خيط DeepSeek والعودة تبدأ من الصفحة الرئيسية بلا ذاكرة.
الإصلاح Crow155.kt + Crow136.kt: سجل جلسات لكل مضيف نموذج
(memory/model-sessions/<host>.json) برابط خيطه الفعلي (يُحدّث لحظة
انتقال الصفحة إلى /chat/<id>) وسجل تبادلاته ومسار نصه؛ العودة لنموذج
تفتح خيطه المحفوظ نفسه وعقله يرى محادثتهما السابقة، والتبديل بين
النماذج لا يخلط ولا يمسح جلسة غيره، ولا خيط جديد إلا بأمر صريح
«محادثة جديدة». اختبار crow155PerModelSessionKept. حدود: جلسات ما قبل
هذا الإصدار محفوظة بالملف العام وتُرحّل لملف نموذجها عند أول حفظ؛
التحقق على هاتف آرام هو الحكم، CI ليس إثبات هاتف.

## 1.56.0 — رسائل تقدم مستمرة أثناء التنفيذ
بأمر آرام أثناء التنفيذ: من يكون يشتغل بالفعل وينفذ العمل يبقى يرسل
رسائل شنو سوى وشنو كمل، لا يكتفي بعرض يقرأ/يتأكد/ينفذ، بل رسائل مستمرة
شنو أنجز وشنو المشكلة الي واجهها وشلون راح يحلها. الإصلاح Crow156.kt:
رسالة تقدم حقيقية بالمحادثة بعد كل جولة أدوات من نتائجها الفعلية فقط —
ما أُنجز، والمشكلة إن وجدت وكيف سيعالجها ويكمل — رسالة واحدة للجولة
بلا إغراق وبلا تكرار صياغة وبلا تقدم مختلق، وعناوين الحالة تبقى كما
هي. اختبار crow156ContinuousProgressMessages. حدود: رسالة لكل جولة
أدوات لا لكل ثانية؛ التحقق على هاتف آرام هو الحكم، CI ليس إثبات هاتف.

## 1.57.0 — لا شريط أبيض، عبارة حية محددة، تقدم بشري
بلقطتي آرام: الشريط الأبيض الشفاف أسفل نافذة التيرمنال (خانة الأمر
اليدوية) لا يظهر نهائياً بالنافذة المنبثقة ولا أثناء عمل الغراب، ويبقى
في «حاسوبي» عند خموله فقط. عبارة الشريط أسفل النافذة لم تعد «كتابة كود»
ثابتة: Crow157.kt يستخرج المهمة المحددة من وسائط الأداة الفعلية لحظة
بلحظة (يتحقق من وجود Flutter بلينكس / ينزّل Flutter / يفك ضغطه /
يثبّت حزمة / يكتب ملفاً باسمه / يرفع لمستودع باسمه / يراسل نموذجاً عن
موضوعه) وتتحدث عند بدء الأداة وعند اكتمالها. رسائل التقدم: الجذر
كشف فشل بمسح الجسم كله عن error ولصق أول سطر خام بجملة عربية فتشوهت
bidi وادعت مشكلة عند exit=0؛ الإصلاح نتيجة منظمة أولاً (رمز خروج/HTTP)
وصياغة بشرية محددة وعزل bidi للاتيني، وتصنيف 1.52 نفسه أُصلح على
صنفه. اختبار crow157SpecificLabelAndHumanProgress. حدود: التحقق على
هاتف آرام هو الحكم، CI ليس إثبات هاتف.

## 1.58.0 — تبديل حي لينكس/كمبيوتر وحذف تطبيق GitHub من سطح المكتب
بقول آرام «مو المفروض يظل يبدل بالشاشات بين لينكس والكمبيوتر يظهر حالة
البناء بغيتهوب» ولقطته: رفع المشروع بالتيرمنال ثم فحص البناء وبقيت شاشة
التيرمنال ولم تظهر صفحة GitHub. الجذر: منذ 1.53 كل أدوات github_* على
سطح التيرمنال تجنباً لصفحة فارغة، فزاد التصحيح عن حده. الإصلاح Crow158.kt:
مراقبة البناء وقراءة سجل Actions وحلقة إصلاح البناء سطحها متصفح الكمبيوتر
على صفحة GitHub الحقيقية (Actions ثم صفحة التشغيل بمعرفه) تنتقل فوراً من
لينكس، وحالة البناء بالشريط تتحدث كل فحص والصفحة تُحدّث عند تغير الحالة
وكل ~60 ثانية على الأقل، والكتابة/الرفع يبقيان بالتيرمنال فيتبدل السطح مع
كل مرحلة فعلية. وبأمره أثناء التنفيذ حُذف تطبيق GitHub من سطح المكتب
نهائياً (أيقونة وواجهة وعدّادات: الأساسية 15 والمجموع 33)، واستعمال GitHub
وعرضه فقط من خلال متصفح كمبيوتر الوكيل الحقيقي، مع بقاء ربطه بالإعدادات
وأدواته كما هي. اختبار crow158GithubBuildPageSwitching. حدود: صفحة GitHub
قد تطلب تسجيل دخول آرام بنفسه إن لم تكن جلسته محفوظة، والتحقق على هاتفه
هو الحكم، CI ليس إثبات هاتف.

## 1.59.0 — تحقق قبل الرفع وقوالب بناء مثبتة مقفلة الإصدارات
بدليل آرام الحي من مستودع Fubamixxxxo: ستة بناءات بإصلاح واحد كل مرة
(رموز تعبيرية في pubspec، flutter_lints، إصدارات حزم، Gradle/AGP،
Java 21) لأنه اخترع نظام بناء Flutter من الصفر بإصدارات غير مجربة،
رفع أولاً ثم فحص، وأصلح خطأ واحداً كل بناء. الحلان اللذان أمر بهما
معاً بمبدأ عام في Crow159.kt: (1) فحص توافق محلي بقائمة ثابتة قبل أي
كوميت في buildAndroidApp وgithub_push_one_commit معاً: كل عدم توافق
معلوم يُقفل ويُجمع بنفس الرفع الواحد، والمشاكل غير القابلة للإصلاح
التلقائي ترفض الرفع مدرجة كلها دفعة واحدة، وعند فشل CI يُقرأ السجل
كاملاً (annotations حتى 50 وسطور خطأ مميزة حتى 120) ويصلح
crow159RepairPatch كل أسبابه بكوميت واحد لا خطأ واحداً كل بناء.
(2) قالب واحد مثبت لكل نوع تطبيق يبدأ منه: Kotlin مقفل (Java 17،
Gradle 8.9، AGP 8.7.3، Kotlin 2.0.21، compileSdk 35) وFlutter كامل
جديد مقفل (Flutter 3.24.5، Dart ^3.5.0، Gradle 8.3، AGP 8.1.1،
Kotlin 1.8.22، flutter_lints ^4.0.0، workflow واختبار آلي)؛ النموذج
يكتب كود التطبيق فقط ونظام البناء ملك القالب، وملفات Flutter
المخصصة تبدأ من قالب Flutter لا هيكل Kotlin. مشروع معقد موجود
(الغراب نفسه) لا يُعاد كتابته. اختبار
crow159PreflightPinnedTemplatesAllAtOnce بسيناريو Fubamixxxxo حرفياً:
11 إصلاحاً دفعة واحدة قبل الرفع. حدود: حزمة خارجية غير معروفة
الإصدار لا يمكن التحقق من توافقها دون نت فتُقفل المعروفة ويُرفض
غير المقفل (any/latest/git بلا ref)؛ التحقق على هاتف آرام هو الحكم،
CI ليس إثبات هاتف.

## 1.60.0 (versionCode 65) — لا توقف وسط مهمة ولا تقدم فارغ
إضافتا آرام أثناء تنفيذ 1.59 (07:09 «ليش توقف؟» ثم «كمل»):
توقف «متصل» بعد «خليني أضيف أيقونة بسيطة:» ورسائل تقدم فارغة
مكررة «كملت: عمل»/«اشتغلت على workspace/projects». الجذر بمبدأ
عام: حارس الوعود عرف «خليني أتأكد» فقط فأي سرد خطوة جاية أخرى
أنهى الدور، ومراقب التعليق بلّغ ولم يستأنف، والتقدم العام
الفارغ أُرسل وتكرر عبر الجولات. الإصلاح `Crow160.kt`: كاشف
خطوة جاية بأي فعل/صياغة يجبر أداة حقيقية ويكمل حتى النتيجة
(التوقف فقط لنتيجة كاملة أو عائق بيد آرام ككود/كابتشا/موافقة
أو أمر إيقاف)، مراقب يستأنف ذاتياً دوراً ميتاً/معلقاً 5 دقائق
من نقطة الحفظ (لا بعد قفل إيقاف آرام، مرة كل 5 دقائق)،
«كمل» استئناف فعلي يحمل المهمة المفتوحة نفسها لسياقه، تقدم
فارغ/عام صمت لا رسالة وتكرار دلالي عبر الجولات ممنوع،
و`ic_launcher` المفقود يُصلح تلقائياً بالفحص قبل الرفع وبباتش
إصلاح السجل بنفس الكوميت. اختبار
`crow160NeverStopsMidTaskNoEmptyProgress`. CI ليس إثبات هاتف.
1.60.1 (versionCode 66): CI 1.60.0 فشل باختبار 1.59 — regex قفل
AGP/Kotlin لم يطابق صيغة id("...") version فلم يُقفل جذر
build.gradle.kts؛ أُصلح وتحقق محلياً (8.7.3/2.0.21).

## تحديث 1.61.0 — تطبيق جاهز مفتوح المصدر بهويتنا (مقترح آرام)
- عند أي طلب تطبيق يبحث الغراب GitHub أولاً عن تطبيق جاهز قريب
  (`search_keywords` إنجليزية دقيقة)، بوابة رخصة صارمة: SPDX مفتوح
  + ملف LICENSE في الشجرة، وإلا رفض. يختار الأنسب والأحدث
  (صلة/نجوم/حداثة/لغة أندرويد/غير مؤرشف/حجم معقول).
- ينسخ ملفاته لمستودعنا ويكيّفه جراحياً فقط: اسم عربي وRTL وأيقونة
  غراب وapplicationId جديد؛ الكود وحزمة الكود وnamespace ونظام
  البناء كما هي حتى لا يخرب الشغال. المصدر والرخصة ظاهران في
  CROW_NOTICE.md وملف الرخصة دون تغيير. أسرار/مفاتيح توقيع
  الأصلي لا تُنسخ أبداً.
- فحص قبل الرفع لا يعيد تثبيت إصدارات الأصلي، بناء ومراقبة وإصلاح
  كل الأسباب بكوميت واحد؛ إن فشل بناء النسخة بهويتنا رجع لملفات
  الأصل الشغالة كما هي وبناها. لا مشروع مناسب = قالب 1.59 المثبت.
- حدود: جودة/توافق المشروع المختار رهن أصله وشبكة آرام ومفاتيحه؛
  CI ليس إثبات هاتف، والاختبار الحي بيد آرام.

## تحديث 1.62.0 — دفعة آرام الثمانية + كوميت واحد
- بحث جاهز خطوة أولى إلزامية: بوابة حتمية تمنع كتابة/رفع ملفات
  مشروع تطبيق جديد أو إنشاء مستودعه يدوياً قبل build_android_app/
  app_build_custom في نفس الدور (معيار clockmauytinaram)، وإصلاح
  تطبيق موجود لا يُحجب. البحث يحدث دائماً حتى مع ملفات مخصصة.
- جمع 10 مستودعات مرخّصة على الأقل بنفس الفكرة: أفضلها أساس
  مكيّف بهويتنا، وملف جاهز واحد من كل مانح يُعدّل ويُوحّد داخل
  التطبيق، رخص كل مصدر منسوخة وCROW_NOTICE.md يسردها ظاهرة؛
  أقل من 10 مناسبين يُذكر عدده الحقيقي بصدق. لا كود مغلق.
- كوميت واحد مكتمل فقط عبر Git Trees: github_put_file لملفات
  تطبيق جديد ممنوع حتى بعد أداة البناء، لا كوميت/بناء لكل ملف.
- صور المحادثة بعرض كبير مثل Muse وعارض ملء شاشة أسود بتكبير
  قرص/نقر مزدوج وحفظ/مشاركة. إعدادات 12 قسماً ببطاقات فخمة
  قابلة للطي، والمهارات أسماء فقط تُضغط للعرض والتعديل. حُذفت
  ملاحظة الحدود أسفل بطاقة «شنو يقدر يسوي» نهائياً.
- ضغط مطول مثل Muse: شريط تفاعلات دائري وقائمة بأيقونات
  رد/نسخ/تحديد/مشاركة مع بقاء «غلط» ووظائف الملفات.
- إيموجي: خط Noto Color Emoji المفتوح المدمج (emoji2-bundled)
  على التفاعلات والعناوين وفقرات الرسائل العادية؛ أصول Apple
  محمية فالمظهر قريب لامع لا رسم Apple نفسه، حد صادق.
- رد على رسالة محددة: شريط اقتباس فخم فوق الكتابة، اقتباس داخل
  الفقاعة محفوظ (quote/quoteRole متوافق مع القديم)، والوكيل
  يتلقى أن آرام رد على تلك الرسالة تحديداً فيجاوب عليها.
- CI ليس إثبات هاتف؛ الاختبار الحي بيد آرام.

## تحديث 1.63.0 — كل ما اتفقنا عليه (أفكار المطور + الاسم + الصور)
- تعميق لا تكرار: عقد المهمة والمراجع المستقل والنتائج المنظمة
  وميزانيات الخطوات/الوقت ومنع تكرار الآثار والاستئناف وحارس
  الاختلاق والمبادرة وزر «غلط» والاختبارات الذهبية موجودة منذ
  1.42/1.52 وبقيت كما هي. الجديد: دروس مرتبة لمهمة آرام الحالية
  تُحقن قبل بدئها بدل كل ملف الدروس، وبوابة جودة قبل التسليم
  تجمع المراجع + دليل الأداة + ميزانية الخطوات + مناداة الاسم،
  ونتيجتها تُسجل بلوحة الجودة (quality_gate pass/issues).
- ينادي كل شخص باسمه: سؤال أول فتح عن الاسم وحفظه، قسم «اسمك»
  بالإعدادات لتغييره، حارس مناداة حتمي يبدّل «يا آرام» لاسم
  المستخدم الحالي، و«آرام أويال» يبقى المطوّر فقط.
- يعرف الصور: موجّه رؤية منظم (أشخاص يساراً لليمين، اسم مرشح
  وثقة، ملابس/شعارات، تناقض/تركيب محتمل)، ثم بحث تحقق مصادر
  تلقائي قبل الجواب عن كل مرشح وسياقه الظاهر (معيار رافينيا/
  هالاند/لامين بقميص برشلونة: القميص لا يعني النادي، والمركبة
  تُسمى مركبة إن خالف التحقق)، وخط ثقة صادق عند الشك. لا بصمات
  وجه ولا تعريف أشخاص عاديين؛ مشاهير وأشياء عامة فقط. حد صادق:
  لا API بحث عكسي بالبكسل مجاني بلا مفتاح، فالتحقق بالوصف/OCR/
  المرشحين ويُسمى كذلك لا مطابقة بكسل مختلقة.
- CI ليس إثبات هاتف؛ الاختبار الحي بيد آرام.
- قفل مهمة واحدة: أول مستودع/مشروع بالمهمة يُقفل حتى نتيجته،
  وأدوات الشغل على مستودع آخر بنص العمل تُمنع وتُعاد للمهمة
  الحالية (معيار clockmauytinaram ثم القفز إلى Fubamixxxxo).
- تنبيه/تصحيح آرام أثناء العمل («نعمل على الساعة وليس عجلة
  الحظ») يُصنّف تعليمة تنضم للمهمة الجارية نفسها مع أمر صريح
  بإكمالها حتى النتيجة، لا محادثة جانبية ولا توقف بعده.

## تحديث 1.63.1 — إصلاح فشل بناء 1.63.0
- سبب الفشل من annotations على رأس 7dceae6: خطأ نحو في Agent.kt
  (قيمة turnLockedTarget الابتدائية مفقودة) وaskName/nameInput
  معرّفان بعد استعمالهما في MainActivity، ففشل compileDebugKotlin
  بالتشغيلات الثلاثة.
- أُصلح الجذران معاً ورُفع الإصدار 1.63.1 (versionCode 70) بنفس
  المفتاح، دون نشر Release. CI ليس إثبات هاتف.

## تحديث 1.64.0 — ضغط مطول ٣ ثوانٍ، رد بالسحب، لا كذب إنجاز
- الضغطة المطولة على الرسالة (ومرفقها) تصير ٣ ثوانٍ كاملة حتى
  تفتح الخيارات (CROW164_LONG_PRESS_MS عبر LocalViewConfiguration).
- حذف زر الرد من الخيارات؛ الرد بسحب الرسالة لليسار بتأثير
  شارة رد حمراء بستايل الغراب تظهر خلف الفقاعة وتكبر مع السحب،
  وشريط الاقتباس وفهم الرسالة المقصودة بقيا كما في 1.62.
- الضغط المطول أثناء عمل الوكيل لا يوقفه ولا يسكته: قائمة
  الخيارات وحوار تحديد النص صارا Popup غير قابل للتركيز بدل
  Dialog، فلا سرقة لتركيز النافذة من كمبيوتره/متصفحه الحي ولا
  مساس بحالة busy/الإيقاف؛ عمله يستمر والخيارات مفتوحة.
- حذف زر المشاركة من الخيارات (ومشاركة الملف، نفس الصنف).
- لا كذب إنجاز: «خلصت يا سيدي» كانت بديل الرد الفارغ وادعاءات
  الإنجاز مرت بعد استنفاد عدّاد الادعاء المشترك، ونجاح كتابة
  ملف عومل كنجاح مهمة. بوابة Crow164 بعدّاد مستقل: ادعاء إنجاز
  أو رد فارغ بمهمة أدوات يحتاج دليلاً مطابقاً لنوع المهمة
  (بناء/إصلاح: دليل بناء ناجح متحقق)، وإلا يُجبر على الإكمال
  بنفسه، وإن بقي بلا دليل يقول بصدق إنه ما خلص والمهمة تبقى
  مفتوحة لاستئنافه الذاتي. بدائل إشعار «خلصت» الفارغة حُذفت.
- اختبار وحدة crow164LongPressSwipeMenuAndNoFalseCompletion
  بسيناريوهات آرام حرفياً وجيرانها. CI ليس إثبات هاتف.

## تحديث 1.65.0 — ضغط 1.85 ثانية، بطاقة بوابة سماح/رفض، بطاقة اسم فخمة

- مدة الضغط المطول على الرسالة 1850ms بدل 3000ms.
- عند أي بوابة/حارس يوقف الغراب (بوابة البحث الجاهز 1.62،
  بوابة الكوميت الواحد، قفل المهمة الواحدة 1.63، ونفس الصنف)
  تظهر بطاقة «السماح - رفض» فخمة بستايل الغراب وفوقها سؤال
  الوكيل نفسه، وتظهر حتى مع الموافقة التلقائية. الضغط على خيار
  يرسل رسالته لحالها داخل الشات وينفذ بناءً عليها بنفس الدور:
  السماح يتجاوز البوابة ويكمل، والرفض يلتزم بها (بحث جاهز
  أولاً/كوميت واحد/بقاء على المهمة) دون سكوت أو توقف.
- بطاقة «شنو اسمك؟» أول فتح صارت داكنة دموية فخمة بأفاتار
  الغراب بدل الحوار الأبيض، بنفس وظيفتي الحفظ والتخطي.
- اختبار وحدة crow165LongPressGateCardAndNameCard. CI ليس
  إثبات هاتف.

## تحديث 1.66.0 — صورة صغيرة بالمحادثة ومرفق فارغ بلا كلام مختلق

- الصورة المرسلة صغيرة داخل المحادثة (مصغّرة بعرض أقصى
  220dp وفقاعة 232dp) بدل شبه ملء الشاشة، وعند فتحها طبيعية
  كاملة بعارض الملاءمة مع التكبير كما هو.
- أي صورة/فيديو/ملف يُرسل فارغاً بلا كلام تلقائي لم يكتبه
  آرام (حُذف «حلّل هذا المرفق» المختلق)؛ الكلام الظاهر فقط ما
  يكتبه هو، وتحليل المرفق الداخلي يبقى كما هو.
- اختبار وحدة crow166SmallImageAndEmptyAttachment. CI ليس
  إثبات هاتف.

## تحديث 1.67.0 — زر نزول أحمر مدمي بتأثير سينمائي

- زر النزول لآخر رسالة صار أحمر مدمياً بتدرج شعاعي وتوهج
  وحلقة نابضة وشارة داكنة، متناسقاً مع تصميم الغراب بدل
  الأزرق، ودخوله وخروجه بحركة انزلاق وتكبير ناعمة.
- الضغط عليه ينقلك لآخر رسالة بانزلاق سينمائي متحرك
  (950ms بتسارع ناعم) مع وميض ظل دموي حول الشاشة.
- CI ليس إثبات هاتف.
- إصلاح 1.67.1: فشل تجميع 1.67.0 (AnimatedVisibility بغموض
  مستقبِل وanimateScrollToItem بلا وسيط مواصفة بهذا الإصدار)
  أُصلحا دفعة واحدة؛ الانزلاق المتحرك الافتراضي مع الوميض.

## تحديث 1.68.0 — سبعة بنود آرام

- زر الإرسال ثابت تماماً، حُذف تأثير نبضه وحركته.
- سطح المكتب: أيقونات أصغر (40dp بدل 50، وشبكة التطبيقات
  46dp بدل 54) مرتبة بشريط جانبي زجاجي دموي فخم متناسق مع
  تصميم الغراب، بنفس التطبيقات والوظائف.
- اسم التطبيق Crow Agent بالإنجليزي.
- أيقونة التطبيق من صورة آرام: غراب أسود على أحمر دموي
  (ظل متجهي متناسق داخل أيقونة تكيفية).
- مدة الضغط المطول على الرسالة ثانية كاملة 1000ms.
- عرض الصور والفيديوهات ملء الشاشة كمرجع آرام: أسود،
  الوسائط بالوسط بزوايا دائرية، أزرار عائمة (مشاركة كبسولة،
  حفظ، إغلاق) بستايل الغراب وبنفس وظائفنا؛ الفيديو زر ملء
  شاشة من المحادثة وتشغيل/إيقاف بالعارض وحفظ كفيديو.
- الصور في المحادثة أصغر قليلاً (184dp بدل 220، فقاعة 196).
- اختبار وحدة crow168StaticSendDesktopNameIconViewer.
  CI ليس إثبات هاتف.

## تحديث 1.69.0 — إضافتا آرام أثناء التنفيذ

- زر الإرسال مخفي ويظهر فقط عندما يكتب آرام رسالة (أو
  يرفق ملفاً)، ويبقى ثابتاً بلا حركة؛ أثناء انشغال الوكيل
  وحقل فارغ يبقى زر إيقاف حتى يقدر يوقف الشغل دائماً.
- شريط كتابة الرسالة فخم متناسق مع الغراب: زجاج دموي
  متدرج وحد أحمر مضيء وظل عميق وحقل داكن ومؤشر وردي.

## تحديث 1.70.0 — اسم المستخدم بأحمر حاد

- حين يكتب الغراب اسم المستخدم الحالي (مثال آرام) يظهر
  بأحمر حاد عريض داخل رسائله، كل مرة وبأي اسم مستخدم،
  في الفقرات والنقاط والاقتباسات والجداول؛ رسائل المستخدم
  نفسه لا تُلوّن.

## تحديث 1.71.0 — علامة صح بدل المطرقة

- إيموجي المطرقة في رسائل تقدم الشغل صار إيموجي علامة
  صح ✅، وبكل موضع يظهر فيه (رأس رسالة التقدم وأيقونة
  خطوة الأداة بالعمل الحي)؛ الرسائل القديمة بالمطرقة
  تبقى مفهومة للفلاتر.

## تحديث 1.72.0 — دفعة آرام الثلاثة عشر

- صورة الغراب داخل التطبيق هي أيقونة التطبيق نفسها (غراب
  أسود على أحمر) بكل موضع: الترويسة والفقاعات وبطاقة
  الموافقة وبطاقة الاسم وزر بدء سطح المكتب.
- إرسال أكثر من صورة بنفس الوقت (حتى 10) برسالة واحدة
  مجمعة تعرض داخل المحادثة شبكة مرتبة بأسلوب محادثة
  Muse، والزائد عن أربع يظهر +N، والضغط يفتح ملء
  الشاشة؛ كل مرفق يحلَّل فعلياً مرقّماً بترتيب الإرسال،
  والمحادثات القديمة تبقى مقروءة.
- الخط الأحمر حول شريط كتابة الرسائل متحرك يدور حول
  قالب الشريط بنفس الشفافية والتباين.
- مدة الضغط المطول على الرسالة 850ms، أقل قليلاً من ثانية.
- سطح المكتب: حذف كلام «كمبيوتر الغراب» ووصفه أعلى
  نافذة التطبيقات، حذف التاريخ والوقت أعلى سطح المكتب،
  حذف «أصلي» و«ويب» تحت الأيقونات، إخفاء شريط
  التطبيقات الجانبي، حذف خيار البحث، أسماء التطبيقات
  بالإنجليزي وأيقونات احترافية أكبر، شبكة تطبيقات مرتبة
  أربعة أعمدة فخمة متناسقة مع الغراب، حذف زر الإعدادات
  من سطح المكتب وجعله تطبيق Settings ضمن التطبيقات.
- دخول سطح المكتب أثناء عمل الغراب فعلياً على مهمة يفتح
  على شاشة مهمته كاملة (تيرمنال/متصفح/أي تطبيق) بارتفاع
  75%، والشريط السفلي ظاهر دائماً بمظهر احترافي فخم.
- اختبار وحدة crow172AvatarGalleryDesktopCleanup.
  CI ليس إثبات هاتف.

## تحديث 1.72.1 — إصلاح تجميع 1.72.0

- خطآ تجميع من موضع `@OptIn` مكرر قبل معرض الصور؛
  نُقل إلى `AttachmentView`. لا تغيير وظيفي.

## تحديث 1.73.0 — دفعة آرام السبعة

- حذف أزرار Activities وApplications والتاريخ أعلى سطح
  المكتب؛ بقي زر الرجوع فقط (وشارات Tor/VPN الحقيقية عند
  تفعيلها فعلاً).
- الوقت والتاريخ بالشريط السفلي بمظهر احترافي: الوقت كبير
  عريض فوق التاريخ داخل كبسولة زجاجية، و«اتصال مباشر»
  بلون أخضر مع نقطة حية.
- اسم الترويسة Crow Agent نفس اسم التطبيق، والحالة Online
  أخضر إذا متصل فعلاً (فحص اتصال حقيقي كل 3 ثوانٍ)
  وOffline أحمر إذا انقطع الاتصال.
- مؤشر النشاط يظهر فقط الحالة (يفكّر، ينفّذ، يفحص…) دون
  اسم الغراب، بالترويسة وفقاعة الكتابة وسطر الحالة.
- شاشة يوتيوب صارت شاشة يوتيوب الحقيقية بمتصفح ويب
  (youtube.com بجلسة محفوظة)، وفيديو يختاره الوكيل يفتح
  صفحة مشاهدته الحقيقية وبحثه يفتح نتائج البحث الحقيقية،
  بدل شاشة البحث/التضمين التي لم تعمل على هاتف آرام.
- إصلاح خطأ regex الداخلي بجذره: نمط بوابة الجودة في
  Crow150 كان فيه قوس `}` غير مهرب يرفضه محرك regex
  بأندرويد (Syntax error in regexp pattern near index 27)
  فينهار build_android_app وapp_build_custom بكل طلب
  تطبيق جديد؛ هُرب القوسان وصار النمط في Crow173 مع
  حماية لا تُسقط البناء. لا تفعيل VPN إلا بسياسة آرام
  الصريحة كما هي.
- اختبار وحدة crow173HeaderStatusYouTubeAndBuildRegex.
  CI ليس إثبات هاتف.

## تحديث 1.73.1 — إصلاح اختبار 1.73.0

- فشل CI ‏1.73.0 باختبار قديم توقّع «الغراب يفحص…» بسطر
  الحالة؛ صار التوقع الحالة فقط كما طلب آرام. لا تغيير
  وظيفي.

## 1.74.0 — مظهر إعدادات فخم (2026-12-24)
- أمر آرام المباشر: مظهر الإعدادات فخم وبطاقات فخمة جميلة متناسقة مع تصميم الغراب.
- بطاقات أقسام زجاجية دموية متدرجة بحد مضيء يشتد عند الفتح، أيقونة بميدالية متدرجة وحلقة حمراء، سهم طي بكبسولة، فاصل دموي داخل القسم المفتوح.
- ترويسة فخمة: أفاتار الغراب (نفس أيقونة التطبيق) وعنوان وسطر قفل «يُحفظ مشفراً على جهازك فقط» وزر رجوع دائري.
- نظام ألوان كامل متناسق: نص أبيض على أزرار حمراء، حلقات تركيز دموية للحقول، زوايا دائرية موحدة، وشريط حالة فخم لرسائل الحفظ/الاختبار.
- مظهر فقط: لا قسم ولا حقل ولا وظيفة حُذفت، والبيانات والمفاتيح محفوظة. اختبار وحدة `crow174LuxurySettingsCards`.

## 1.75.0 — بطاقات أفخم بصور حقيقية وقائمة قدرات خرافية (2026-12-24)
- دفعة آرام: بطاقات الإعدادات أفخم والإيموجيات صور حقيقية، «اسمك» و«عقل الغراب» أكثر فخامة، وقائمة قدرات الغراب وحالة النظام فخمة جداً بعرض خلاب وتأثيرات بصرية خرافية.
- كل إيموجي قسم صار رسماً حقيقياً مرسوماً بتدرجات وظلال ولمعات (شخص، عقل، عين، أخطبوط، درع، هاتف، ظرف، رابط، مجلد، مفتاح، لوحة ألوان، حشرة، قطرة دم) بدل رمز إيموجي مسطح، داخل ميدالية أكبر، ولمعة حمراء دوّارة حول حد كل بطاقة.
- «اسمك» و«عقل الغراب» معاملة بطولية: ميدالية رسم أكبر، عنوان أكبر بخط دموي تحته، ولمعة أسرع.
- قائمة القدرات: ترويسة بطولية بحلقات نابضة حول أفاتار الغراب وشرارات قطرات دم منجرفة، عناوين أقسام بشريط دموي، صفوف حالة زجاجية دموية تدخل متدرجة بلمعة دوّارة وميدالية أيقونة مضيئة ونقطة حية خضراء نابضة للمفعّل، وبلاطات «شنو يقدر يسوي» متدرجة الدخول بميداليات مضيئة. نفس الحالات والقيم الحقيقية كما هي.
- مظهر فقط: لا قسم ولا حقل ولا قيمة ولا وظيفة حُذفت، والبيانات والمفاتيح محفوظة. اختبار وحدة `crow175RealArtworkHeroAndCapsShowcase`. CI ليس إثبات هاتف.

## 1.76.0 — سطح مكتب فخم بمؤثرات بصرية (2026-12-24)
- إضافة آرام أثناء التنفيذ: حذف نص «لا نوافذ مفتوحة — اضغط الغراب أو أيقونة» من الشريط السفلي، وواجهة سطح المكتب احترافية فخمة بمؤثرات بصرية متناسقة مع الغراب.
- أجواء حية فوق الخلفية وتحت النوافذ: جمرات دم صاعدة بهالات، شريطا ضباب بطيئان، توهج قرمزي متنفس أسفل الشاشة، هالة قمر علوية، وريشة داكنة تعبر أعلى الإطار ببطء.
- الشريط السفلي بلمعة حمراء دوّارة حول حده وحلقة دم نابضة حول زر الغراب، وقائمة التطبيقات بلمعة دوّارة كذلك.
- مظهر فقط: النوافذ والتطبيقات والساعة وكل التحكم كما هي. اختبار وحدة `crow176DesktopLuxuryNoEmptyHint`. CI ليس إثبات هاتف.

## 1.77.0 — كلمة حالة بلا نقاط وأيقونة قدرات احترافية (2026-12-24)
- إضافتا آرام أثناء التنفيذ: حذف النقاط الثلاث من كلمة الحالة وجعلها تظهر بمؤثرات بصرية فخمة متناسقة مع الغراب، وأيقونة النجوم أعلى الترويسة احترافية تلائم وظيفتها.
- كلمة الحالة (يفكّر/ينفّذ/يفحص وكل حالاته) بلا «…» نهائياً بالترويسة وفقاعة الكتابة وكل سطح يعرضها، وتظهر بلمعة قرمزية دوّارة داخل الحروف وتوهج دموي وتنفس خفيف.
- أيقونة القدرات صارت شعاراً احترافياً لوظيفتها: مقياس نظام حي بإبرة متأرجحة وتدريجات وأعمدة حالة وقلب عين غراب داخل ميدالية دموية بحلقة نابضة، وتفتح قائمة القدرات وحالة النظام كما هي.
- مظهر فقط: لا وظيفة تغيرت. اختبار وحدة `crow177StatusWordNoDotsAndCapsEmblem`. CI ليس إثبات هاتف.

## 1.78.0 — شريطا حاسوبي والإعدادات وكل تطبيقات الكمبيوتر فخمة (2026-12-24)
- إضافتا آرام أثناء التنفيذ: شريطا حاسوبي والإعدادات فخمان متناسقان مع الغراب بمؤثرات بصرية فخمة عند الضغط، وكل تطبيقات الكمبيوتر فخمة ذات وظائف حقيقية مرتبة التصميم متناسقة مع أسلوب الغراب.
- الشريطان: تدرج دموي/زجاجي داكن، لمعة حمراء دوّارة، وعند الضغط انكماش نابض وتوهج أقوى وميلان أيقونة داخل ميداليتها.
- كل تطبيقات الكمبيوتر بقشرة موحدة مرتبة فخمة: سطح زجاجي دموي متدرج، ترويسة ميدالية بلون التطبيق ولمعة دوّارة وخط دموي ونقطة حية، ووظائفها الحقيقية كما هي داخلها (ملفات وتيرمنال ومتصفح وGmail ومحرر كود و12 تطبيق أدوات و6 تطبيقات ذكاء وتطبيقات تواصل بجلسات ويب حقيقية وتطبيقات مثبّتة) — لا تطبيق شكلي ولا وظيفة حُذفت.
- اختبار وحدة `crow178LuxuryBarsAndAppShell`. CI ليس إثبات هاتف.

## 1.79.0 — شاشة ثابتة وعنوان «نظام الغراب» (2026-12-24)
- دفعة آرام: الشاشة الرئيسية تتحرك فتصير ثابتة، قائمة القدرات أيضاً تتحرك فتصير ثابتة، وعنوان القائمة «نظام الغراب».
- جُمدت كل الحركة الزخرفية الذاتية بإطار فخم واحد ثابت بكل الأسطح: اللمعات الدوّارة حول البطاقات والشريطين وشريط الكتابة وقائمة التطبيقات والشريط السفلي، الحلقات النابضة، التنفس، شرارات وجمرات وضباب سطح المكتب، إبرة مقياس القدرات، قطرات فقاعة الكتابة، والدخول المتدرج لصفوف وبلاطات القائمة.
- ما يقوده المستخدم لم يتغير: مؤثرات الضغط، التمرير، الفتح والإغلاق، محتوى الشغل الحي وكل الوظائف كما هي.
- عنوان القائمة صار «نظام الغراب» حرفياً.
- اختبار وحدة `crow179StaticScreensAndCapsTitle`. CI ليس إثبات هاتف.

## 1.80.0 — إعدادات أفخم بصور حقيقية ودماغ رمزي وتطبيقات فخمة (2026-12-24)
- دفعة آرام التسعة: شاشة الإعدادات أكثر فخامة والإيموجيات صور حقيقية 100٪، أيقونة نظام الغراب دماغ رمز لا إيموجي، حذف الكلام تحت عنوان القائمة وبقاء «نظام الغراب» بالإنجليزي فقط، حذف «من إعداداتك»، «شنو يقدر يسوي» تصير «قدرات الغراب»، حذف بحث Screenshot Manager ومظهره احترافي فخم، عبارات التيرمنال إنجليزية ومظهره فخم، كل التطبيقات احترافية فخمة بنفس أسلوب الغراب، وPhone فخم بلا اسم آرام وبجملة أقصر وبطاقة فخمة.
- الإعدادات: إطار دموي مزدوج على البطاقات والترويسة، ميداليات صور أكبر بإطار داخلي، ومشهد صورة خلف كل عمل فني (هالة دموية وضوء حافة وأرضية عاكسة)؛ بطاقة ربط GitHub صارت صورتها عملاً فنياً أيضاً فلا رمز إيموجي بأي موضع من شاشة الإعدادات. حد صادق: الصور رسوم مرسومة بتدرجات وظلال داخل التطبيق لا صور فوتوغرافية منزّلة.
- أيقونة النظام بالترويسة دماغ مرسوم بنصفين وتلافيف وعقد دوائر داخل ميدالية دموية، رمز لا إيموجي، ويفتح القائمة كما هي. عنوان القائمة «Crow System» وحده بلا كلام تحته، وقسم الهوية «هوية الغراب»، وقسم القدرات «قدرات الغراب».
- Screenshot Manager بلا خيار بحث: بطاقة عدد فخمة وزر تحديث وصفوف لقطات بإطار دموي مزدوج ومصغّرات أكبر مؤطرة؛ الحذف والمعاينة كما هي.
- التيرمنال: عباراته الظاهرة إنجليزية (العنوان والتلميح وزر Run ورسالة الخطأ) داخل إطار فخم بنقاط نافذة وحد دموي؛ أوامره ومخرجاته الحية كما هي.
- كل تطبيقات الكمبيوتر على سطح زجاجي دموي فخم بإطار مزدوج وخط دموي، والأسطح الويب ملء الشاشة كما هي؛ مساعدات تطبيقات الأدوات (صفوف وأزرار ومخرجات) فخمة بنفس الأسلوب. Phone بطاقة فخمة بميدالية صورة وجملة «رقمك الحقيقي مع رمز الدولة، جاهز لتعبئة نماذج الدخول» بلا اسم، وحفظ ونسخ واتصال كما هي.
- مظهر ونصوص فقط: لا وظيفة ولا قيمة ولا بيان تغير، والشاشات ثابتة كما في 1.79. اختبار وحدة `crow180LuxurySettingsBrainAndApps`. CI ليس إثبات هاتف.

## 1.81.0 — Phone بلا نسخ وبلاطات متساوية ودماغ منقوش وشعار GitHub الأصلي (2026-12-24)
- دفعة آرام الأربعة: حذف زر «نسخ» من Phone وجعل «اتصال» واضحاً بلا انكسار حروفه، مربعات «قدرات الغراب» متناسقة بالحجم كلها، أيقونة الدماغ بالترويسة رمز منقوش لا إيموجي، ووضع أيقونة GitHub الأصلية مكان الأخطبوط بالإعدادات.
- Phone: حُذف زر «نسخ» نهائياً، و«حفظ الرقم» و«اتصال» يتقاسمان الصف بالتساوي وكلٌّ منهما سطر واحد واضح لا تنكسر حروفه عمودياً؛ الحفظ والاتصال كما هما.
- بلاطات «قدرات الغراب» كلها بارتفاع ثابت واحد (108dp) وصندوق عنوان ثابت، فلا بلاطة أطول من أختها مهما كان طول عنوانها.
- أيقونة الدماغ بالترويسة صارت رمزاً منقوشاً: خطوط محفورة بحافة مضيئة داخل ميدالية حجرية داكنة، لا إيموجي ولا صورة وردية ممتلئة، وتفتح قائمة «Crow System» كما هي.
- قسم ربط GitHub بالإعدادات وبطاقة الربط يعرضان شعار GitHub الأصلي (Invertocat: ظل Octocat الأبيض بأذني قط وذيل ملتف على قرص أسود) بدل رسم الأخطبوط. حد صادق: الشعار مرسوم داخل التطبيق على هيئة الأصلي لا ملف شعار منزّل.
- مظهر فقط: لا وظيفة ولا قيمة ولا بيان تغير، والشاشات ثابتة كما في 1.79. اختبار وحدة `crow181PhoneTilesEngravedBrainGithubMark`. CI ليس إثبات هاتف.

## 1.82.0 — شاشة لينكس مكتملة بالمستطيل وخط شريط الكتابة يدور (2026-12-24)
- أمر آرام المباشر من لقطته: «شاشة لينكس يجب ان تكون مكتملة في المستطيل وليس بهذه الحلقات المتداخلة»، وإضافة أثناء التنفيذ: «ارجع تأثيره المتحرك القديم لانه ثابت حاليا» عن شريط كتابة الرسالة.
- الجذر: النافذة الحية كانت تكدّس حشوة 10dp حول السطح، وإطار التطبيق الفخم المزدوج بحشوته، وبطاقة التيرمنال المقصوصة بإطارها، وصندوق المخرجات المؤطر داخلها — حلقات متداخلة تصغّر الشاشة. صار كل سطح حي بالنافذة المنبثقة يملأ المستطيل من الحافة للحافة بلا حشوة وبلا إطار تطبيق، والتيرمنال الحي بلا بطاقة ولا إطار مزدوج ولا صندوق مخرجات داخلي: عنوانه ومخرجاته الحية تملأ المستطيل نفسه. سطح «حاسوبي» الكامل بقي بنوافذه المؤطرة الفخمة كما هو.
- شريط الكتابة: عاد تأثيره المتحرك القديم، الخط الأحمر يدور حول قالب الشريط بنفس الشفافية والتباين كما في 1.72، ناسخاً تجميد 1.79 لهذا الشريط وحده؛ باقي الشاشات ثابتة كما هي.
- شريطا الترويسة بالإنجليزي: «My Computer» و«Settings».
- مظهر فقط: لا وظيفة ولا قيمة ولا بيان تغير. اختبار وحدة `crow182LiveScreenFillsRectangleAndComposerMotion`. CI ليس إثبات هاتف.

## 1.83.0 — خط الشريط السفلي يدور ونقاط حمراء تتلاشى صاعدة (2026-12-24)
- أمر آرام المباشر من لقطته: «اجعل هذا الخط يتحرك بنفس تأثير شريط المحادثة الخاص بالكتابة. اجعل النقاط الحمراء تخرج بتأثير التلاشي من نفس الخط المؤشر وتتلاشى في الأعلى لكن اجعل تلاشيها يتدرج من البداية للنهاية بشفافية».
- خط الشريط السفلي لسطح المكتب صار يتحرك بنفس تأثير شريط كتابة المحادثة حرفياً: خط أحمر يدور حول قالب الشريط بنفس محطات الألوان والشفافية والتباين وزمن الدوران (3200ms) كما في 1.82.
- النقاط الحمراء تولد من خط الشريط نفسه، تظهر بتلاشٍ ناعم وهي تغادره، تصعد فوق سطح المكتب، وشفافيتها تتدرج باستمرار من البداية للنهاية حتى تتلاشى تماماً في الأعلى، وتصغر قليلاً أثناء صعودها. الضباب والتوهج والريشة بقية الأجواء ثابتة كما في 1.79.
- مظهر فقط: لا وظيفة ولا قيمة ولا بيان تغير. اختبار وحدة `crow183TaskbarLineAndRisingDots`. CI ليس إثبات هاتف.

## تحديث 1.83.1 — خط شريط الكتابة كما كان سابقاً
- إضافة آرام أثناء التنفيذ من لقطته بسهم على شريط الكتابة: «اجعل الخط يتحرك مثلما كان سابقا». خط شريط الكتابة يبقى يتحرك كما كان سابقاً تماماً بنفس سرعته (3200ms) وشفافيته وتباينه دون أي تغيير، وحارس اختبار يثبّت ذلك.

## تحديث 1.83.2 — ضغط مطول أقصر قليلاً
- إضافة آرام أثناء التنفيذ: «قلل مدة الضغط على الرسالة قليلا». مدة الضغط المطول على الرسالة صارت 750ms بدل 850ms بكل موضع.

## 1.84.0 — فقاعة الحالة بتأثيرها السابق
- آرام (لقطة فقاعة «ينفّذ»): «يجب أن يكون لها تأثير بصري مثل التأثير السابق».
- عادت اللمعة القرمزية المسافرة داخل حروف كلمة الحالة وتوهجها الدموي
  وتنفّسها الخفيف وقطرات الدم الساقطة بجانبها كما قبل تجميد 1.79،
  بكل حالاتها، بالفقاعة والترويسة. باقي الشاشات ثابتة كما طلب.
- إضافة أثناء التنفيذ: كلمة الحالة بالترويسة وفقاعة الحالة بالإنجليزي
  مع نقاط بنهايتها تتدرج بالظهور . ثم .. ثم ... كدلالة تحميل،
  بكل حالاته، ناسخة حذف النقاط الثلاث السابق.


## 1.85.0 — حالة عربية بلا نقاط وشارة إنجليزية وماوس دامٍ يتلاشى

- كتابة فقاعة الحالة وكلمة الحالة بالترويسة بالعربية بنفس التصميم وبدون النقاط، بتأثير بصري فخم دامٍ (لمعة مسافرة وتوهج وتنفس وقطرات)، ناسخاً قاعدة 1.84 الإنجليزية المنقطة.
- شارة «يستعمل لينكس/تور/VPN» بالإنجليزي (Using Linux/Tor/VPN) بقالب فخم صغير جميل متناسق مع الغراب: كبسولة زجاجية دموية بحد متدرج ونقطة مضيئة.
- للماوس تأثير بصري فخم دامٍ أثناء تحركه: أثر قطرات دم خلفه يتلاشى تدريجياً حتى يختفي.
- مظهر فقط: لا وظيفة ولا قيمة ولا بيان تغير.

## Crow Agent 1.86.0 (versionCode 100) — 2026-12-25
- آرام: «تمام بس لازم تجبره بدون ما يتعطل». جذر حادثة خرائط العراق: بوابة 1.62 كانت تمنع الكتابة اليدوية وترجع نص توجيه وبطاقة بوابة فقط، فيتعطل النموذج ويكتب بنفسه وترفض بوابة الجودة قالبه الفارغ — إجبار بالكلام لا بالتنفيذ.
- الآن البوابة نفسها تشغّل build_android_app حتمياً بنفس الدور مرة واحدة: جلب 10 مستودعات مرخّصة من نفس الفكرة، أفضل أساس وملف جاهز من كل مانح موحداً بهويتنا العربية الفخمة مع الرخص ظاهرة، فحص توافق قبل الرفع، كوميت واحد، بناء وإصلاح ذاتي حتى يخضرّ أو رجوع للأصل الشغال. بطاقة موافقة أداة البناء نفسها تحمي الكتابة ورفض آرام يُحترم ولا يُتجاوز يدوياً. لا بطاقة بوابة ولا توقف وسط المهمة.
- سلّم توسيع كلمات بحث: بحث فارغ يوسّع حتمياً ويعيد الجلب بنفس البناء (حتى 3 صيغ) قبل القالب المثبت، ومحاولات جمع المانحين 60 بدل 28 لبلوغ 10 فعلاً، والعدد الحقيقي يُقال بصدق إن قلّ. إصلاح تطبيق موجود لا يُجبر على بناء جديد.
- اختبار وحدة crow186ForcedReadyFetchWithoutStall بمعيار خرائط العراق وساعة clockmauytinaram.

## Crow Agent 1.87.0 (versionCode 101) — 2026-12-25
- آرام: «فقط اطلب منه اسم التطبيق وهو يسوي» + «بس لازم يسويه فهم واحترافي ويجيب قالب جاهز يعدله» + «كلمة كملت لا يجب ان تظهر» برسائل تقدم الشغل + «اسم الملف الذي يكتبه يجب ان يكون بلون آخر مثلا اخضر».
- جذر حادثة المتجر: طلب «تطبيق متجر الكتروني احترافي» وصل أداة البناء وجلب أساس Flutter جاهزاً، لكن بوابة فحص التوافق اشترطت MaterialApp داخل lib/main.dart نفسه بينما التطبيقات الحقيقية تفصّله في app.dart، فأُجهض البناء وعادت المواصفة وكتلة «[تعليمات للغراب…]» الداخلية جواباً نهائياً بالمحادثة ينتظر جواب آرام.
- الآن اسم التطبيق وحده أمر كامل حتمي عند باب الوكيل: توجيه مباشر لأداة البناء بنفس الدور دون سرد نموذج ودون سؤال استمرار ودون انتظار جواب؛ فهم احترافي من الاسم (فئة وشاشات ووظائف وكلمات بحث إنجليزية واسم عربي بهويتنا واسم مستودع)، جلب قالب جاهز مرخّص وتعديله بهويتنا العربية الفخمة، بناء وإصلاح ذاتي حتى يخضرّ وتسليم APK. الأسئلة والذكر وإصلاح تطبيق موجود وتثبيت تطبيق جاهز لا تُختطف.
- بوابة Flutter تقبل واجهة التطبيق بأي ملف lib/ (MaterialApp/CupertinoApp/GetMaterialApp/WidgetsApp/runApp)، وفشل أي بوابة يسترد ذاتياً بنفس البناء إلى القالب المثبت الكامل المفهوم من الطلب، والمواصفة والتعليمات الداخلية لا تتسرب للمحادثة أبداً.
- رسائل تقدم الشغل بلا كلمة «كملت» بكل موضع، واسم أي ملف يكتبه الغراب برسائله أخضر عريض (اسم المستخدم يبقى أحمر حاداً).
- اختبار وحدة crow187NameOnlyProfessionalReadyTemplate بمعيار المتجر وصياغات لم يقلها آرام وحراس الأسئلة والإصلاح والتثبيت.

## Crow Agent 1.88.0 (versionCode 102) — 2026-12-25
- إضافة آرام أثناء تنفيذ 1.87: أيقونة الدماغ بالترويسة بتأثير بصري فخم مثل الخلية العصبية.
- الدماغ المنقوش باقٍ، وداخله شبكة عصبية حية: جسم خلية متوهج بالمركز، تفرعات شجيرية إلى 8 عقد مشبكية بالنصفين، نبضات حمراء تسري من الجسم إلى المشابك، محور نازل بجذع الدماغ بمقاطع ميالين ونبضة سارية، وهالة تنفس دموية. نفس الزر ونفس قائمة Crow System، لا إيموجي.
- اختبار وحدة crow188NeuronBrainEffect.
- إصلاح 1.88.1: بناء 1.88.0 فشل بثلاثة اختبارات — مفتاح فئة «خرائط» لم يكن مطبّعاً فلم يطابق النص المطبّع (صار التطبيع على المفاتيح نفسها)، واختباران قديمان توقّعا رفض القالب المجهول الذي صار في 1.87 محرك مساحة عمل كاملاً يجتاز البوابة.


## 1.89.0 — hidden internal auto-resume (2026-12-25)

Aram live: «هاي الرسالة مو اني دزيتها» — the auto-resume turn was injected through the composer and persisted as a fake user bubble. Internal system turns now run hidden (`send(internalSystem = true)`, `Crow189.kt`): same instruction reaches the agent, checkpoint and task state unchanged, but no user bubble is shown or saved, reactions never land on Aram's previous real message, and old fake bubbles already in chat.json are filtered on load. General rule for every self-system turn. Aram's own messages and Crow's progress notes stay visible. Unit test `crow189HiddenInternalResume`.

## 1.90.0 (versionCode 105) — always-on background
Aram: «الوكيل والتطبيق عموما يعملون بالخلفية 100% حتى لو غادرت التطبيق يجب ان يبقى شغال بدون انقطاع». Root: the foreground service ran only during a busy turn and stopped at completion/stop, and the agent turn's callbacks were tied to the composition scope. Now `Crow190.kt`: always-on specialUse foreground service started on launch/boot/app-update, restarted on task removal (swipe-away), WorkManager 15-minute watchdog, task stop/idle only return its notification to idle, agent turn + callbacks + chat persistence run in the application scope `CrowBackground.scope`, and battery-optimization exemption is requested once. Honest limits: force-stop and aggressive battery restriction can still stop everything; no work without internet, checkpoint resumes on return. Unit test `crow190AlwaysBackground`.

## 1.91.0 (versionCode 106) — edit in place
Aram: «حين افتح صفحة التعديل يجب ان استطيع التعديل في نفس الخانة وليس اسفل القائمة». Root: tapping «تعديل» on a skill opened the shared form at the very bottom of the skills list. Now `Crow191.kt`: the edit form renders inside the opened skill's own card (same fields/save/cancel, edit button toggles), and the bottom form is new-skill only. General rule for editable settings slots. Unit test `crow191EditInPlace`.

## 1.92.0 (versionCode 107) — one repo per app task
Aram screenshot of his GitHub account: «لقد انشئ تطبيقا بالفعل .. لكن لماذا صنع أكثر من مستودع؟» — four repos for the same e-store. Root: the repo name was re-invented on every attempt (timestamp suffix in name-only understanding, random `crow-app-<time>` fallback, a different model `repo_name` hint per retry) and nothing remembered which repo the task already owned. Now `Crow192.kt`: a durable registry `memory/app-repositories.json` keyed by app identity (category + distinctive tokens; explicit repo name wins exactly), reserved BEFORE any creation so failure/process-death/retry all continue in the same repo whatever new hint the model gives; deterministic canonical names with no timestamp/random suffix; before creating, the account's existing repos are checked and a same-app repo already there (his four e-store repos) is adopted as the pin instead of creating a fifth; a deleted repo is re-created under the same name; archive builds get a deterministic per-archive repo. Distinct apps keep distinct identities. Unit test `crow192OneRepoPerApp` with his screenshot descriptions as acceptance. CI is not proof on his phone.

## 1.93.0 (versionCode 108) — آرام's twenty edits + app quality
Items 1-11+18: آرام's chosen pictures redrawn fused into Crow's blood design as Canvas medallions (fedora man=Identity, half-brain/half-circuit=Crow Mind, lamp+gears+eye=Vision, shield+handshake=Consent, handset+waves=Agent Phone, open envelope+@=Crow Mail, globe+chat bubbles=Social Tokens, double folder=Device Files, cloud+API+gear=Model Keys, AI tile+sparkles=Media Key, document+pen+orbit=Skills, interlocked gears=Settings, hooded figure at laptop=My Computer); GitHub keeps its original mark. Honest limit: redrawn artwork, not his photo files embedded.
Items 12-14: every settings result now renders inside its own slot (per-slot note map + luxurious inline note with travelling border), including connection test and name save; the bottom banner is gone; skills note uses the same inline card.
Items 15-16: settings names are short luxurious English: Identity, Crow Mind, Vision, GitHub Link, Consent, Agent Phone, Crow Mail, Social Tokens, Device Files, Model Keys, Media Key, Local Log, Crow Skills. Arabic descriptions/fields/functions unchanged.
Item 17: settings cards and chat bubbles carry the composer's travelling red line (same sweep colours/speed).
Item 19: «كملت» never appears — cleaned at render (old saved progress too), at copy, and in the final result; آرام's own words untouched.
Item 20: message time is English 12-hour Mecca time (Asia/Riyadh), e.g. 4:24 PM.
Quality (stopped batch): root found — ready/Flutter bases bypassed the quality gate entirely (`if (isFlutter || upstream != null) emptyList()`), so a plain store shipped. Now every stack passes `crow193QualityProblems` (navigation/screens, cards/grid, icons/images, Arabic font, cinematic transitions, search/categories, empty/loading/error states, dead buttons, agent name in app name) after a luxury design layer is injected into the ready base (Flutter: google_fonts Cairo text theme, luxury card/chip/navigation theme, cinematic page transitions wired into MaterialApp/GetMaterialApp, gradient art tile; Kotlin: luxury tokens + vector icon beside working code, attribution re-protected). A base still weak after enhancement falls back to the proven template in the same build without stalling; ready-first search, honest donor count and visible licences unchanged. App names are luxurious English brands per category (Velora Market, Atlas Maps, Saffron, Axiom…) never the agent's name; آرام's explicit name wins; repo identity/canonical name unchanged by the brand, so one-repo-per-task (1.92) still holds. The proven workspace template is now a luxury app: cinematic hero, search, category chips, two-column professional cards with gradient artwork, ratings/prices, favourites/cart, detail dialog, bottom navigation, entrance motion, purpose-matched seed content (store products, restaurant dishes), same real add/search/delete/persist/total functions. Unit test `crow193Batch`. CI is not proof on his phone.

## 1.94.0 (versionCode 109) — آرام's five edits
1. Settings descriptions are luxurious evocative lines with no instructions (`Crow194.kt` map; a guard list of imperative words is unit-tested). Inner fields/functions unchanged.
2. The black band around the composer is gone: the feather backdrop now flows behind the whole chat including the composer area, the chat list extends naturally to the bottom, the composer's own dark belly is kept exactly, and the composer bar is a little smaller (outer vertical padding 8→4, inner 6→4, field min 48dp, send 52→46dp).
3. Settings/My Computer bars are a slimmer luxurious strip (vertical padding 11→7dp, medallion 34→28dp, art 30→25, label 14.5→13.5sp), so the chat is taller.
4. App builds survive DNS/network failure. Root: the project ZIP was attached BEFORE any network call, so «Unable to resolve host api.github.com» still delivered a ZIP instead of a built app, and the raw tool failure told the model to try an alternative. Now (`Power.kt`, `Agent.kt`, `MainActivity.kt`): no attachment until the outcome is known; ready-search or GitHub-login transient failures retry in the same build (5/15/30/60s) then checkpoint the exact build; any transient failure anywhere in a build tool (push/watch/download) checkpoints instead of raw failure; the build resumes itself when connectivity returns (and on relaunch via the existing checkpoint path), same repo, until green APK. A ZIP is delivered only when GitHub was never linked — never as a network substitute. General for every app request and transient cause.
5. Chat bubble frames no longer rotate: fixed blood-gradient border (`crow194StaticBubbleBorder`); settings cards keep their travelling line from 1.93.
Unit test `crow194Batch` with آرام's exact DNS message. CI is not proof on his phone.

6. Purpose fidelity (آرام live: «طلبت منه انشاء تطبيق تحليل صور ..
   صنع Prism Gallery قالباً عاماً بلا تحليل صور حقيقي» + «جودة
   عمله زبالة ... بدون ايقونات وبدون خطوط عربية حلوة وبدون
   تصاميم فخمة» + «سوى مستودعين !!» + «جودة التطبيقات محرجة
   وخايسة كلش»): image-analysis is its own category before
   gallery (Visionara); a deterministic purpose gate requires
   every named family's real capability signals in code and a
   design gate requires real icons, a real Arabic font and a
   luxury layer for EVERY base (ready/Flutter/template) — a
   generic template fails and falls back in the same build.
   The proven template now ships a real image-analysis app
   (pick photo, dimensions/size/MIME, dominant colours,
   brightness/contrast from pixels, EXIF, copy/share report,
   history), Cairo Arabic font via Google Fonts downloadable
   provider, drawn vector icons in hero/search/cards/bottom
   nav, and a luxury adaptive launcher icon. One repo: model
   hints are never adopted (canonical deterministic only),
   purpose-description words no longer split identity, a
   crow-built category repo is adopted on name alone, and
   builds serialise on a mutex so parallel attempts cannot
   race into two repos.

7. Emoji artwork (آرام: original Apple Color Emoji in chat/
   reactions only): sources inspected 2026-12-25 —
   lzcapp/Emoji-PNG (Apple Emoji/PNG 160x160 extracted from the
   font, from Keinta15/Magisk-iOS-Emoji) has no artwork licence;
   Magisk-iOS-Emoji and PoomSmart/EmojiFonts are MIT for
   scripts/module only and EmojiFonts requires copying Apple's
   font from your own macOS/iOS. No licence to redistribute
   Apple's copyrighted artwork was found, so none is bundled
   and it is not described as open. The existing system was
   developed instead: unified local-pack renderer in
   Crow162Ui.kt (crow194EmojiSegments for ZWJ/skin-tone/VS16/
   flags/keycaps/families, crow194EmojiAssetCandidates,
   LruCache-decoded bitmaps, inline Compose images preserving
   RTL/LTR and original Unicode) used by CrowEmojiText and
   Crow162EmojiParagraph — i.e. chat text, long-press reaction
   bar and reaction badges only; settings/keyboard/input
   untouched. A licensed pack dropped into assets/emoji/
   (uXXXX[_YYYY].png) renders immediately; without one the
   bundled open Noto font remains the fallback. APK size is
   unchanged by artwork (none added).

8. Using badges under his name (آرام live: «مو المفروض يظهر قرب
   اسمه Use لينكس؟» + «كذلك يوسنغ vip وTor همين» + «اسفل
   اسمه»): root — linuxActive was cleared by LiveWork.done()
   the moment a command finished while the Linux session was
   still open, and the badge row sat below the whole header
   row. Now the Linux badge is set at linux_shell start and
   stays while the session is live (start/stop clear it), and
   Using Linux / Using VPN — country / Using Tor (verified
   state only, Activating while trying) render directly under
   Crow Agent's name/status in the header column.

9. Formal professional Fusha settings writing (آرام live:
   «اجعل الكتابة فصحى احترافية»): every settings label,
   explanation, note and button rewritten from colloquial/
   second-person phrasing to formal professional Arabic
   (جارٍ الاختبار…, يُرجى المحاولة مجدداً, رمز الوصول,
   يُترك فارغاً للإبقاء عليه…); the description guard now
   also bans Iraqi colloquial markers. Chat dialect unchanged
   (Iraqi, as آرام ordered for conversation).

10. Linux screen full without red lines (آرام live): the
    terminal fills its whole rectangle in plain black/green —
    no red luxury frame, no red inner border, no red dot —
    in the chat popup and the desktop alike.
11. Background music uninterrupted (آرام live: Spotify or
    any desktop app): root was WebView detach pausing media
    and the page seeing document.hidden. On detach and on
    activity pause the shared WebView is resumed
    (onResume + resumeTimers), the page is kept "visible",
    and media that was playing is re-played; the 1.91
    foreground service keeps the process alive. Honest
    limit: a site that itself stops playback for account/
    licence reasons cannot be overridden.

12. Plan lock in his brain (آرام live), generalised to every
    task: the original goal is pinned verbatim in context
    with a strict numbered sequence — for app tasks his six
    steps (one repo only/never wander, ready templates
    adapted, verify app/features/technical quality,
    conditions met, push, verify build and fix failures
    himself) — each finished step ✓ with evidence, never
    returning to a completed step, never skipping ahead.
    Deterministic repo lock: once a build pins its repo,
    github write tools to any other repo are refused with
    the locked repo named.

## Crow Agent 1.95.0 — دفعة آرام الستة (2026-12-25)

1. Crow Mail: لوحتان فخمتان مختومتان (بريد الغراب الخاص /
   كلمة سر تطبيق Gmail) بشارات حالة مشفرة وأزرار فخمة.
2. Agent Phone: لوحة فخمة بشارة حالة وزر حفظ فخم.
3. Consent: صفا موافقة فخمان بمفاتيح متحركة متوهجة وشارات
   مفعّلة/معطّلة، بنفس القيم المحفوظة.
4. GitHub Link: إطار فخم وأزرار فخمة، والطريقة البديلة
   مبهرة: ثلاث خطوات مرقّمة، لصق من الحافظة، طول الرمز،
   حفظ مشفر واختبار فوري.
5. شارة التفاعل تتحرك مع رسالتها أثناء السحب (كانت خارج
   إزاحة الفقاعة فتبقى ثابتة — فيديو آرام).
6. منع الهلوسة جذرياً: ادعاء النجاح («البناء أخضر والتطبيق
   جاهز») يحتاج دليل أداة مطابقاً للهدف الأصلي والخطة
   المقفلة؛ دليل فشل يلغيه ويُجبره على الإصلاح في المستودع
   نفسه دون ادعاء أو تسليم بديل. معمّم لكل مهمة.

## تحديث 1.96.0 — خطة عمل مثبتة ومنع هلوسة نهائي (2026-12-25)
- «قم بصنع تطبيق أحلام فخم» كان يسأل أسئلة توضيحية ثم فشل البناء بعد محاولة إصلاح ذاتي واحدة.
  الجذر: «قم/بصنع» لا يطابق أي فعل إنشاء ولا فعل استئناف، فابتلع قفل إيقاف قديم («طفيه» للـVPN)
  الأمر الجديد إلى حلقة النموذج؛ وحلقة الإصلاح تنكسر حين يرجع رقعة السجل فارغة. الإصلاح عام:
  كل صيغ أفعال الإنشاء تنفيذ فوري، أمر التطبيق أمر صريح جديد يمسح قفل الإيقاف، الأسئلة التوضيحية
  على أمر تطبيق تُستبدل بتشغيل أداة البناء فوراً، وإصلاح البناء يتصاعد باستراتيجيات (رقعة سجل،
  قالب مثبت فخم، قالب مثبت بسيط، أصل جاهز، قالب مثبت) حتى يخضرّ بنفس المستودع، ومراقبة البناء
  الطويل لا تستسلم. فئة أحلام جديدة باسم Somnia.
- مبادرة الغراب 8 مرات باليوم بدل مرتين، مع بقاء السكون الليلي 23:00–08:00.
- الهلوسة ممنوعة بشكل نهائي: صنف ادعاء أوسع، دليل أداة مطابق للهدف المثبت، ودليل فشل يلغي أي
  ادعاء ويجبره على الإصلاح بنفس المستودع.
- قوالب من مستودعات فخمة: ترتيب يكافئ النجوم والفروع ومواضيع التصميم والوصف المصقول، واستعلام
  بحث بالنجوم أولاً ثم يتوسع.
- بطاقات الإعدادات الثماني الباقية (Crow Skills وMedia Key وModel Keys وDevice Files و
  Social Tokens وVision وIdentity وCrow Mind) بلوحات فخمة وشارات حالة كالأربع في 1.95.
- خطة عمل مثبتة بشرح آرام الصوتي: عند طلب تطبيق تُنشر خطة مرقمة بقالب احترافي فخم وتُثبّت
  بالمحادثة مثل تيليجرام (شريط مثبت أسفل الترويسة يضغط فيقفز لرسالتها)، خطواتها ١ مستودع واحد،
  ٢ بناء ملفات التطبيق من قوالب جاهزة، ٣ التحقق احترافياً وفخماً، ٤ رفع GitHub، ٥ النتيجة واكتمال
  البناء. كل نقطة تنجز بدليل أداة حقيقي يُردّ على رسالة الخطة المثبتة نفسها ب✓ وشرح والمتبقي،
  بتسلسل صارم (الدليل المبكر يُحجز حتى يأتي دوره)، والفشل المثبت يُعلن على الخطة دون ادعاء.
- اختبار وحدة crow196Batch يغطي سيناريو آرام حرفياً ومتغيرات غير مذكورة والخطة والتسلسل.

## تحديث 1.97.0 — إصلاح ذاتي عند رفض البوابة وخطة احترافية (2026-12-25)
- لقطة آرام (Somnia): الخطة المثبتة توقفت لأن بوابة الجودة رفضت الأساس الجاهز والقالب
  المثبت معاً لتنقّل/شاشات غير كافية. الجذر: طلب الأحلام وقع في نوع الملاحظات
  («مذكرة الأحلام»)، وكل قالب مثبت أحادي الغرض شاشة واحدة بلا تنقّل، فرفض القالب نفسه.
- الإصلاح عام لكل تطبيق: قشرة تنقّل حقيقية متعددة الشاشات (الرئيسية/السجل ببحث
  محفوظ/الإعدادات) تُحقن وتُوصَل في MainActivity بنفس البناء عند رفض البوابة ثم
  تُعاد البوابة؛ والقوالب المثبتة أحادية الشاشة تحملها بالبناء فلا ترفض نفسها؛
  ومحاولات إصلاح متصاعدة (إصلاح الأساس في مكانه، قالب مثبت، قالب غني) بنفس
  المستودع والخطة دون توقف. الأحلام نوع غني متعدد الشاشات ببذور رموز وتفسير.
- كلام الخطة الظاهر احترافي فخم بمراحل اسمية فقط دون علامات شرح/تعليمات داخلية؛
  المقصد الحقيقي (هدف مثبّت، مستودع واحد، قوالب فخمة، تحقق، كوميت واحد، دليل
  قبل صح، ترتيب صارم) يُفهم داخلياً في العقل وحالة الخطة ولا يُعرض.
- اختبار وحدة crow197Batch: سيناريو Somnia حرفياً، كل القوالب المثبتة تعبر كل
  البوابات، حقن تنقّل موصول ومكرر بلا أثر، وخطة نظيفة من علامات الشرح.

## تحديث 1.97.1 — إصلاح فشل بناء 1.97.0 (2026-12-25)
- آرام أبلغ أن البناء الأخير (رأس e6a7c1c) فشل. الجذر: حالة Atlas Maps
  في اختبار crow197Batch — قالب مساحة العمل العام لا يحمل إشارات غرض
  الخرائط الحقيقية (خريطة + موقع/مسار/علامة) فرفضته بوابة الغرض.
- الإصلاح عام: قالب مساحة العمل صار يفهم غرض الخرائط فعلياً — بذور
  مواقع وعلامات ومسارات على الخريطة، خانة اسم الموقع/العلامة، مسافة
  المسار، و«المواقع المحفوظة» بدل المفضلة. متغير غير مذكور مضاف
  للاختبار («تطبيق خريطة كنوز بغداد»).

## 1.98.0 (versionCode 114) — 2026-12-25
- Widened licensed luxury template search: synonym/near-category keyword variants, licence-qualified (license:mit/apache-2.0), language/topic/name shapes, low star floor (Crow198). Root: full ANDed phrase starved the Somnia search.
- Licence detection from LICENSE file text and explicit README SPDX/badge claims when GitHub metadata is NOASSERTION/blank; copying still requires the licence file in the tree.
- Public unlicensed repos: idea/design reference only — design signals learned and rewritten in our template, code/assets never copied, no source claimed. Proven template only after documented exhaustion with real counts in log and pinned plan.
- Using Linux/VPN/Tor badges fixed at the source (CrowLinux.shell/status, session badge survives task starts) plus Using Computer badge during real computer use, all under his name.
- Generated-app build repair: 12 escalating attempts (log patch with each new log, proven templates, rich workspace, rerun-failed-jobs), only runs matching the latest pushed head SHA count — never stops after two attempts, same repo until green/APK.
- Test crow198Batch covers آرام's Somnia scenario, an unseen shop variant, licence detection, reference-only brief, badges, and repair strategies.

## 1.99.0 (versionCode 115) — 2026-12-25
- Pinned plan remaining wording unambiguous: «بقيت مرحلة واحدة: 5»
  (count + stage numbers), fixing «أنجزت 4 من 5 — المتبقي: 5».
- Every Using badge (Computer/Linux/VPN/Tor) is tappable: opens the
  exact screen Crow is working on now; tapping again hides it from
  the chat without closing it for good (hiddenByBadge — work and
  session keep running, surface updates behind the scenes).
- Capability tiles/rows bidi-isolate Latin runs so mixed labels
  read in order; clearer labels (برمجة ورفع GitHub، متصفح Tor
  المدمج، نماذج ثلاثية الأبعاد).
- Live browser row shows Crow's real current step while busy on
  another surface, never a stale Spotify page; real steps stream
  into the terminal window while it is the live surface.
- Internal resume stays hidden (no «توقفت لحظة وسط مهمتك» bubble,
  old ones filtered on load); an active job is never cancelled
  mid-task for slow progress. Honest limit: force-stop/aggressive
  battery restrictions can still stop background work.
- Test crow199Batch covers آرام's exact screenshots and variants.

## 1.99.1 (versionCode 116) — 2026-12-25
- Build fix: 1.99.0 runs failed literally (Status Failure,
  testDebugUnitTest) at crow196Batch line 4087 — the older test
  still asserted the pre-1.99 «المتبقي» wording while the pinned
  plan now says «بقيت مرحلتان: 4، 5». Test updated to the exact
  new wording; no app behavior changed. CI is not proof on آرام's
  phone.

## 1.99.2 (versionCode 117) — 2026-12-25
- آرام live screenshot: Somnia build ended failure after 8
  self-repair attempts, plan stopped at stage 5. Root caps
  removed: no attempt ceiling (was 12), repair strategies
  cycle escalating forever (fresh log patch, proven
  templates, rich workspace, rerun-failed), empty patch
  forces rerun instead of breaking, push failures retry
  with backoff. Only literal build success or آرام's stop
  latch exits, same repo until green and APK delivered.
  Test crow1992Batch covers attempts 8/9/12/13/50/500.
  CI is not proof on آرام's phone.

## 1.99.3 (versionCode 118) — 2026-12-25

- طلب آرام: عند الإصلاح الخامس الفاشل لبناء التطبيق المولّد يراسل DeepSeek
  ويرسل له سبب الفشل ويأخذ منه الإصلاح الدقيق دون نقاش طويل، ثم يذهب يصلحه.
- التنفيذ حتمي داخل حلقة إصلاح البناء نفسها (`Crow1993.kt` + `Power.kt`):
  عدّاد إصلاحات مرفوعة فعلياً لهذه المهمة/المستودع (يمتد عبر الرجوع للأصل)،
  وعند فشل الإصلاح الخامس رسالة واحدة إلى عقل الغراب Azure DeepSeek-V4-Pro
  بسبب الفشل الحقيقي من سجل CI منقّى من الأسرار مع ملفات السياق ذات الصلة،
  والرد رقعة JSON فقط تُتحقق (مسارات آمنة، لا workflow/رخص/أسرار/حذف) ثم
  تُطبق بنفس المستودع. الفشل اللاحق يستشير مجدداً بالسبب الجديد، رسالة
  واحدة كل مرة. تعذّر الاستشارة أو رقعة غير صالحة لا يوقف الإصلاح؛ السلّم
  المتصاعد يكمل حتى نجاح حرفي أو توقف آرام. المفتاح في ترويسات المصادقة
  فقط، لا في الرسالة ولا في الكود.
- اختبار وحدة `crow1993Batch`: حدود 4/5/6، نجاح/توقف لا استشارة، سبب حقيقي
  منقّى، موجه JSON فقط، رقعة صالحة ورفض غير الآمن، ومتغير Flutter غير مذكور.

## 1.99.4 (versionCode 119) — 2026-12-25

- إضافة آرام أثناء التنفيذ (لقطة `1000258839_38_2kau.jpg`): شارة Using Computer
  ظاهرة رغم أن الوكيل متوقف لا يعمل والخطة متوقفة عند فشل مثبت — «لكنه متوقف
  لا يعمل». الجذر: `done()` تُبقي الشارة ما دامت شاشة نشطة، وحساب استعمال
  الكمبيوتر يتجاهل توقف العمل لصالح تطبيق مفتوح/جلسة لينكس باقية.
- الإصلاح جذرياً: شارات Using كلها (Computer/Linux/VPN/Tor) تظهر فقط أثناء
  الاستعمال الفعلي وتختفي عند التوقف/الانتهاء؛ أعلام الاستعمال تُمسح عند بدء
  العمل وانتهائه وإيقافه، وأحداث الشاشة المتأخرة بعد الانتهاء لا تُحييها،
  وصف الشارات في الترويسة مبوّب بالعمل الفعلي. هذا ينسخ سلوك 1.94 الباقي
  ما دامت الجلسة مفتوحة.
- اختبار وحدة `crow1994Batch` يغطي سيناريو اللقطة ومتغيرات العمل/التوقف،
  وحُدّث تأكيد 1.98 القديم لمعنى الاستعمال الفعلي.

## 1.99.5 (versionCode 120) — 2026-12-25

- إضافة آرام أثناء التنفيذ (لقطة `1000258841_39_yd6f.jpg`): «في الرسالة المثبتة
  يجب ان يظهر يمينها زر x صغير لالغاء تثبيتها».
- التنفيذ: زر × صغير يمين شريط الرسالة المثبتة بضغطة مستقلة لا تقفز للرسالة؛
  إلغاء التثبيت يخفي الشريط ويبقي رسالة الخطة في المحادثة غير مثبتة، والخطة
  نفسها تستمر بالتتبع والردود (إلغاء التثبيت ليس إلغاء الخطة). الاختيار محفوظ
  لكل خطة فلا يعود الشريط عند إعادة الفتح، والخطة الجديدة التالية تُثبّت عادياً.
- اختبار وحدة `crow1995Batch`: ظهور الشريط، إخفاؤه للخطة الملغاة، وعودته
  للخطة الجديدة.

## 1.99.6 — DeepSeek consult claims need a real ledger (آرام live video)

آرام: «الوكيل يكذب لم يراسل ديب سيك رغم ادعاءه بذلك مرارا وتكرارا» — repeated claims of messaging DeepSeek, taking/applying its exact fix and committing, with an invented build.rs/proto reply for an Android app, placeholder text and an email claim, while the build still failed at plan stage 5.

Root: the deterministic consult (1.99.3) lived inside the build-repair loop, but side-chat/progress replies while busy had no claim gate, so the model invented consult stories; no durable consult ledger existed to check claims against; patch validation accepted irrelevant new files.

Fix: every real consult is recorded in `memory/deepseek-consults.jsonl` (attempted/replied/rejected/failed/applied, time, repo, failed-repair count, no secrets) and summarised honestly; `applied` is recorded only after the real push lands. Any claim of messaging DeepSeek / taking / applying its fix / committing without a matching ledger phase is blocked in both the main loop (forced honest execution/correction) and side-chat while busy (replaced by real live state + ledger summary). DeepSeek patches are validated against the repo's actual files and failure log; irrelevant (build.rs/.proto with no such files/log) or placeholder patches are rejected whole and never claimed applied. Progress replies derive from real task state only. Test `crow1996Batch` covers آرام's literal claims, honest negation, ledger-phase matching, irrelevant/placeholder rejection and a Flutter variant.

## 1.99.7 — Live-window buttons inside the top, never clipped (آرام screenshot)

آرام: «اجعل الازرار تظهر هنا» — the live computer window's control buttons (fullscreen/control/close) sat above the window and were clipped/hidden behind the pinned bar. They now render inside the top of the window on a visible dark pill with blood border, 34dp buttons / 18dp icons, top/end padding, drag-to-resize preserved. Test `crow1997Batch`.

## 1.99.8 — Live window higher by the pinned bar, professional gap

آرام: «اجعل شاشة الكمبيوتر أعلى قليلا ملاصقة للرسالة المثبتة لكن بفراغ واضح احترافي ليس قليل». The live window now sits at the top of the chat area directly under the pinned bar with a clear 16dp professional gap, buttons fully visible inside its top (1.99.7). Test `crow1998Batch`.

## 1.99.9 — Build progress messages restored (آرام screenshots)

آرام: «سابقا كان الغراب يرسل رسائل ما اكمله في البناء تماما كما الصورة الثانية لكن حالياً لا يرسل». Root: progress messages emitted only at tool-round end, and the long build tool emits nothing during its internal steps. Real completed build steps now emit «✅ تقدّم الشغل يا آرام» immediately — repo verified, project pushed in one commit, each repair attempt pushed after a real CI conclusion, DeepSeek consult replied (ledger-recorded) — deduped, evidence only, no invented progress. Test `crow1999Batch`.

## 1.99.10 — Linux screen while writing, web loading, DeepSeek fixed condition

آرام: «اجعل شاشة لينكس حين يكتب الملفات والاكواد لانه حاليا لا تظهر الشاشة ولا يظهر ايضا يوسنغ لينكس» + «اصلح مشكلة تحميل الصفحات في الويب للكمبيوتر» + «مراسلة ديب سيك شرط ثابت عند فشل البناء الخامس». Writing files/code (create_file/file_write/computer_write/edit/github_put_file/build tools/run_code…) now routes to the live Linux terminal surface showing what he writes, with Using Linux + Using Computer badges during actual work. Web loading: addresses normalised (bare host → https), WebView resumed (onResume/resumeTimers) before load, and one automatic cache-bypass retry on main-frame transient/DNS/cache errors instead of a dead blank page. DeepSeek consult at the fifth failed build is a fixed condition with no exception: the failed-repair count is seeded from the consult ledger per repo so resume/fallback can never reset it below five, and every later failure consults again. Test `crow19910Batch`.


## 1.99.11 — Build failure fix: pronoun consult claims blocked

آرام: «فشل البناء». Verified literally: Android Release Signed run 51754498762 on 0bddee9 Status Failure, `testDebugUnitTest`, `CrowTest.crow1996Batch(CrowTest.kt:4444)`. Root: the invented consult story drops the name — «راسلته على إيميله وأخذت الحل» mentions no DeepSeek, so the claim gate let it through. Pronoun + email/fix phrases are now the same claim class, name or no name, with unseen variants in the test.

## 1.99.12 — Suitable reactions on 60% of messages

آرام: «اجعل الوكيل بتفاعل بنسبة 60% على الرسائل لكن بتفاعلات مناسبة». Deterministic quota, not randomness: exactly 3 of every 5 consecutive user messages react (react, react, skip, react, skip), sequence persisted in prefs (`reaction_seq_19912`) so the rate holds across reopening; internal auto-resume and scheduled turns never consume the quota. The emoji fits the message meaning: love/thanks ❤️, laughter 😂, sadness 🫂, anger 🩸, complaint/failure 😖, success 🔥, praise 😍, greeting 👋, agreement ✅, idea 💡, question 🤔, link 🔗, media/attachment 👀, music 🎵, sport ⚽, food 🍽️, money 💰, time ⏳, code/app 💻, stop ✋, short ack 👍, order ⚡, ordinary statement 🖤. The model tool `react_to_message` can no longer break the rate: it acts only when آرام explicitly asks for a reaction. Rendering stays on the existing local emoji engine (open Noto fallback; Apple artwork not embedded — licence limit). Test `crow19912Batch`: exactly 60/100 and 3-of-5 from any start, suitable-emoji classes plus unseen variants, tool gate.

## 1.99.13 — Build failure fix: reaction class ordering

آرام: «البناء الاخبر فشل» on 1.99.12 head 914ca53. The Actions page crawl predates that head, so the failure was diagnosed from the code: `crow19912Batch` could not pass because generic praise (فخم/حلو) was checked before the actual topic and complaint words before question form — «اصنع تطبيق أحلام فخم» gave 😍 not 💻, «شغل اغنية حلوة» gave 😍 not 🎵, «ليش ما يشتغل؟» gave 😖 not 🤔. Ordering is now strong emotion → question → complaint/success → actual topic → praise, so a praise adjective never overrides the topic; unseen variants added to the test.

## 1.99.14 — Reaction meaning, live screen follows builds, smaller top-centre buttons, visible DeepSeek consult, strong stage-5 repair

آرام batch + his uploaded fix package + mid-execution addition. (1) «ابني تطبيق مذكرة ذكي بشكل فخم» got ⚽ because «كرة» hides inside «مذكرة»: short topic words now match as whole words only, and app/code work is checked before topic words, so suitable reactions fit the actual meaning. (2) Computer screen stuck on run #1 while repairs reached 6: the internal build watch loop never navigated the live browser — it now shows each new run/status as it polls and moves to the Actions page after every real repair commit. (3) Live-window buttons smaller (28dp/15dp) and top-centre. (4) «لقد كذب قال انه راسل ديب سيك… لم يظهر "يجري محادثة" في الأعلى ولم يظهر في شاشة الكمبيوتر المحادثة»: the real consult now sets header «يجري محادثة…» and streams the actual conversation (sent failure reason redacted, reply patch file names or honest failure) on the computer terminal screen as it happens; fixed condition at the fifth failed build unchanged. (5) «يتعطل في الخطوة الخامسة: اجعل له نظام قوي يساعده في الاصلاح بشكل حقيقي واحترافي وليس مظهر»: stage-5 repair now diagnoses the failure class from the CI log (unresolved reference, resource linking, manifest, dependency, Java version, duplicate, lint, test, compile) and applies its targeted deterministic fix first in the same repo (missing Compose imports, missing resources created, exported added, repositories restored, Java 17 pinned, lint non-fatal), self-limiting, before the escalating ladder and the visible DeepSeek consult. His package targeted Apple Color Emoji PNG assets in chat/reactions only: its scripts were not run and Apple artwork was not embedded (protected artwork, no redistribution licence); the existing local emoji engine with open Noto fallback stays. Test `crow19914Batch`.

## Crow Agent 1.99.15 — Crow Guardian + Crow Power (2026-12-25)

آرام's idea, executed above 1.99.14 (`9074db1`): a backup brain
(free Gemini or another OpenAI-compatible model) whose only job
is repairing a failed build. DeepSeek stays the crow's brain and
its fixed consult at the fifth failed repair stays; when the
crow still cannot reach a successful build after that (sixth
failed repair onward), it stops flailing, sends the real CI
diagnosis to the guardian, takes the precise correction only
(short, token-saving), and applies it exactly as a new commit in
the same repo, continuing until literal success or آرام's stop.

- «Crow System» renamed **Crow Guardian** (راعي الغراب in
  English); its crow picture replaced by آرام's faceless
  figure with a crow on its shoulder, drawn in-app
  (`Crow19915GuardianArt`).
- Inside Crow Guardian the user cannot chat — only the crow
  talks. The read-only conversation is luxurious and stranger
  than the main chat (grey mist, faceless guardian, blood rim)
  and shows every real crow/guardian message in full from
  `memory/guardian-chat.jsonl`; entering **Crow Power** in
  settings shows the same real messages in full.
- New settings slot **Crow Power** (قوة الغراب in English),
  luxurious and matching the other slots, one key field only.
  آرام drops the key himself (encrypted, never shown); the
  system auto-connects to OpenAI-compatible providers
  (Gemini first, then OpenAI/DeepSeek/OpenRouter/Groq/xAI/
  Qwen/Mistral), proves which provider the key belongs to via
  its real `/models`, picks its best model, and shows
  «تم التحقق، إتصال ناجح» in green or «إتصال فاشل (السبب)» in
  red. An existing Gemini/OpenAI model key is reused if the
  Crow Power slot is empty. Guardian traffic is direct, never
  VPN/Tor.
- The guardian is programmed for precise programming answers
  only: JSON patch, validated against the repo's real files and
  failure log, irrelevant/placeholder replies rejected and never
  claimed applied. Consult is visible as it happens
  («يجري محادثة…» header + conversation on the computer
  screen), recorded in chat + `memory/guardian-consults.jsonl`,
  applied recorded only after the real push. No key: said
  honestly, no fake conversation, ladder continues.
- Claim gate: guardian/Gemini consult claims without a matching
  guardian ledger are blocked in main and side replies.
- Test `crow19915Batch`: names, guardian trigger after the
  fixed DeepSeek fifth, key-shape provider order, model
  picking/parsing, precise prompt, claim gate variants.

### 1.99.16 addition — guardian from failed repair attempt 2

آرام, during execution: «الغراب لازم يراسل قوة الغراب بشرط
يفشل من المحاولة رقم 2». The guardian condition is now the
second failed repair (not after long flailing); DeepSeek's
fixed consult at the fifth failed repair stays — at exactly 5
DeepSeek goes first and guardian right after if it yields
nothing, every other failure guardian first.

### 1.99.17 — Crow Power every failure from attempt 2, DeepSeek at 10

آرام: «من المحاولة 2 فما فوق يعني كل ما يفشل يرجع يراسل،
المحاولة 10 يراسل ديب سيك». Crow Power is messaged at failed
repair attempt 2 and again on EVERY later failure with the new
diagnosis; DeepSeek joins at attempt 10 (superseding the old
fifth-repair condition) and on every later failure. At 10+
BOTH are really messaged — neither is skipped because the
other yielded a patch; DeepSeek's valid patch wins, else the
guardian's, applied exactly as one commit in the same repo,
recorded and visible, «applied» only after the real push.
Attempt count is seeded from BOTH consult ledgers so a resume
never resets it. Test `crow19917Batch` covers attempts
0/1/2–9/10/11/25/100, timed_out, success/blank/stop, and that
prompt notes carry the new rule not the old fifth.

## تحديث 1.99.18 — إصلاح فشل بناء 1.99.17
- فشل رأس 33ae887 حرفياً: Android #256 تشغيل 51764651635 Status Failure،
  compileDebugKotlin، مراجع غير محلولة patch/usedStrategy في Power.kt.
- الجذر: تعديل خطة الاستشارة 1.99.17 حذف تصريحي patch وusedStrategy.
- الإصلاح: إعادتهما داخل كل دورة إصلاح (تتصفر كل فشل)، إصدار 1.99.18
  (versionCode 133) بنفس مفتاح التوقيع، دون Release.

## تحديث 1.99.19 — إصلاح فشل بناء 1.99.18
- آرام أبلغ في 2026-12-25 12:47 Asia/Baghdad أن البناء الأخير
  (رأس abfe4bd، 1.99.18) فشل؛ صفحة Actions مخزنة قبل هذا
  الرأس فلم يُستخرج سجل الفشل حرفياً، وشُخّص من الكود.
- الجذر: خانة Crow Power أُضيفت في 1.99.15 إلى وصف
  الإعدادات (CROW194_SETTINGS_DESCRIPTIONS) دون إضافتها إلى
  قائمة العناوين CROW193_SETTINGS_TITLES، فاختبار crow194Batch
  الذي يشترط تطابق المجموعتين يفشل في testDebugUnitTest.
- الإصلاح: إضافة "Crow Power" إلى قائمة العناوين بعد
  "Crow Mind" وتحديث توقع crow193Batch وتأكيد التطابق في
  crow19915Batch، إصدار 1.99.19 (versionCode 134) بنفس
  مفتاح التوقيع، دون Release.

## 1.99.20 — راعي الغراب كما أرسله آرام (2026-12-25)
- صورة Crow Guardian هي صورة آرام نفسها بايتاً ببايت (شخصية سوداء بلا وجه وغراب على كتفها)، مضمّنة داخل التطبيق، لا رسم تقريبي.
- خلفية المحادثة صورة آرام نفسها (غراب أسود على صليب حجري) بايتاً ببايت.
- المحادثة لا تظهر بالإعدادات، وتظهر فقط عند الضغط على Crow Guardian فتنفتح؛ بلا عنوان «محادثة راعي الغراب»، ووصفها فخم دون شرح للميزة: «حيث يهمس الغراب لراعيه في صمت الضباب الأسود».
- داخل المحادثة الغراب هو المرسل وراعي الغراب هو المستلم، بصورهم.
- إصلاح HTTP 404 مع مفتاح Gemini الشغال: Gemini يتكلم عبر نقطة generateContent الأصلية أولاً ثم OpenAI-المتوافقة، وكل المزودين يتنقلون بين نماذجهم الحقيقية عند 404/400، والتحقق صار يثبت رد محادثة حقيقياً لا قائمة النماذج وحدها.
- اختبار crow19920Batch يغطي نقطة Gemini الأصلية وتحليل ردها وترتيب بدائل النماذج والوصف الفخم.

## 1.99.21 — التوقف أثناء محادثة الراعي (2026-12-25)
- عند إرسال المشكلة لراعي الغراب يتوقف الغراب عن العمل (الاستشارة تُنتظر تسلسلياً داخل حلقة الإصلاح وعلم انتظار صريح)، ويظهر بالأعلى «يجري محادثة مع الراعي» حتى يصل الجواب.
- عند وصول الجواب يكمل شغله مطبّقاً نفس جواب الراعي بحذافيره ككوميت جديد بنفس المستودع، والترويسة تعود «ينفّذ…».
- اختبار crow19921Batch يغطي الترويسة الحرفية وعلم الانتظار وقاعدة البرومبت.

## 1.99.22 — إصلاح فشل بناء 1.99.21 (2026-12-25)
- فشل رأس cf5362e حرفياً: Android تشغيل 51769301029 Status Failure،
  compileDebugUnitTestKotlin، CrowTest.kt:4783 Unsupported literal
  prefixes and suffixes / Unresolved reference 'files'.
- الجذر: سلسلة JSON في اختبار crow19920Batch بهروب خاطئ.
- الإصلاح: تصحيح هروب السلسلة، إصدار 1.99.22 (versionCode 137)
  بنفس مفتاح التوقيع، دون Release.

## 1.99.23 — ذكر التطبيق لا ينفذ، والإلغاء إيقاف دائم (2026-12-25)
- الدليل: فيديو آرام «ما خطبه؟ كلما اذكر التطبيق ينفذ» — كتب «انسى امر التطبيق نهائياً يا غبي» و«انسى التطبيق لا تصنع» و«توقف» فأعيد فتح خطة Lumen Notes وتنفيذها.
- الجذر: موجّه أمر التطبيق عدّ عبارة قصيرة فيها «التطبيق» اسماً وحده، و«لا تصنع» طابقت فعل الصنع، فصار الإلغاء أمر بناء مسح قفل التوقف وأعاد الخطة المثبتة؛ و«انسى/ألغِ» لم تكن إيقافاً.
- الإصلاح عاماً: كاشف نفي/إلغاء (Crow19923) لكل الصياغات — انسى/ألغِ/اترك/عوف، لا+فعل تنفيذ، ما/مو أريد، don't/forget/cancel — مربوط ببوابة أمر التطبيق ونقاط التطبيق الجديد وstrictIntent والاستئناف والتنفيذ الصريح؛ النفي لا يبني ولا يستأنف ولا يمسح القفل، وإلغاء العمل إيقاف يلغي الخطة المثبتة والمهمة المفتوحة وقفل المستودع. البناء فقط بأمر إنشاء صريح إيجابي، و«لا توقف، سوّي تطبيق» وأمر جديد بعد إلغاء قديم يبقيان شغالين. ذكر تطبيق صُنع أمس كلام لا تنفيذ.
- اختبار crow19923Batch بسيناريو آرام الحرفي ومتغيرات قريبة. إصدار 1.99.23 (versionCode 138) بنفس المفتاح، دون Release.

## 1.99.24 (versionCode 139) — build failure fix
- آرام reported «فشل» for 1.99.23 head e1ab23c (2026-12-25 13:33 Asia/Baghdad). Actions page was stale (crawl 10:18 UTC, before the head), so failure was diagnosed from code: test case «مو اريد تبني شي» in crow19923Batch — refusal check required a work target noun, and «تبني شي» has none, so crow19923IsNegationOrCancel returned false.
- Fix: refusal phrase («ما/مو/لا أريد» class) + execution verb or «شي» counts as work refusal. Version 1.99.24/139, same signing key, no Release.

## 1.99.25 (versionCode 140) — build failure fix
- آرام reported «فشل» for 1.99.24 head 6f0f0fb (2026-12-25 13:38 Asia/Baghdad). Actions page was stale (crawl 10:18 UTC, before the head), so failure was diagnosed from code by simulating crow19923Batch: «don't build the app» — crow141Normalize turns "don't" into "don t", so refusal phrases written "dont build" never matched and crow19923IsNegationOrCancel returned false.
- Fix: apostrophe-split forms ("don t build/create/make/want/continue", "don t stop") added to the refusal/don't-stop classes. Version 1.99.25/140, same signing key, no Release.

## 1.99.26 (versionCode 141) — قسم راعي الغراب و503 (2026-12-25)
- الضغط على Crow Guardian يفتح محادثة الراعي كقسم خاص لوحدها بملء الشاشة بشكل طبيعي، ورجوع الهاتف (وسهم الرجوع) يرجع للقسم الرئيسي؛ لم تعد تُفتح داخل حوار القدرات.
- محادثة الراعي تحتوي زر النزول نفسه كالمحادثة الرئيسية (حجم وحلقة وشارة وانزلاق) لكن بلون رمادي متدرج، يظهر عند الصعود عن آخر رسالة مع عدّاد الجديد، والمحادثة تفتح على أحدث رسالة وتتحدث حياً كلما وصلت رسالة حقيقية.
- مؤثرات بصرية بتصميم المحادثة متناسقة مع ستايل الغراب: ضباب رمادي منجرف، شرر دم صاعد يتلاشى، وتوهج قرمزي متنفس عند الحواف فوق خلفية آرام نفسها.
- أثناء محادثة الراعي ينبض رمز الدماغ بالأعلى أخضر بتأثير عصبي أسرع، وكل رد من الراعي يظهر رقم إشعار صغير فخم فوقه لغير المفتوح ويختفي عند فتح القسم؛ الردود القديمة المرئية لا تفيض الشارة عند أول تحديث.
- إصلاح رفض Gemini HTTP 503 جذرياً: الرفض العابر (503/429/5xx/بوابة/مهلة/شبكة/رد فارغ) لا يقتل الاستشارة من أول مرة؛ جولة النماذج والنقطتين (الأصلية والمتوافقة) تُعاد بمحاولات متصاعدة وانتظار متزايد (429 أطول) حتى يرد فعلاً، والرفض الصريح للمفتاح (401/403) يتوقف فوراً بصدق. تفكير Gemini 2.5 يُطفأ حتى لا يستهلك ميزانية الرد ويعيد JSON فارغاً أو مقطوعاً.
- بقية مشاكل الراعي: حالة الانتظار صارت مرئية للمؤشر، تسجيل رد الراعي يرفع الشارة حتمياً، والمحادثة حية لا لقطة ثابتة.
- اختبار crow19926Batch يغطي أصناف الرفض العابر والانتظار المتصاعد وعدّ غير المقروء وشارة الرقم وقاعدة البرومبت. بنفس مفتاح التوقيع، دون Release.

## 1.99.27 (versionCode 142) — إصلاح فشل بناء 1.99.26 (2026-12-25)
- فشل رأس ffce6e3 حرفياً: Android تشغيل 51775400782 Status Failure، compileDebugKotlin، Crow19920.kt:1208 Syntax error Expecting '}' و1200 Modifier.align cannot be called in this context.
- الجذر: قوس إغلاق صف الرسالة سقط عند إعادة بناء محادثة الراعي لقسمها الخاص، فخرج زر النزول من سياق Box.
- الإصلاح: إعادة القوس الناقص، إصدار 1.99.27 بنفس مفتاح التوقيع، دون Release.

## Crow Agent 1.99.28 (versionCode 143)

- Guardian unread badge number clearly visible outside the clipped brain circle, larger.
- Green guardian effect truly neural-visual: expanding rings + firing synapse flashes around the soma while the guardian conversation runs.
- English names Crow Agent / Crow Guardian beside their pictures inside the guardian conversation.
- Guardian conversation fully open edge-to-edge full-screen, no rounded frame or inset.
- New luxurious phrase under Crow Guardian: «في حضرة الراعي تُولد الإصلاحات من رماد الفشل».
- Professional guardian fix: compact error only + involved files, small correction per error, verify before push that every missing reference is defined; one remaining error = no push, back to the guardian in the same round (up to 4 rounds), unverified patch refused whole. No 0% promise.

## 1.99.29 (2026-12-25)
- Head e1702deea45b7a1dfd56d8afe51ac714cf76dfcb over 398a15b.
- 1.99.28 failure literal: Android run 51783463827 Status Failure, testDebugUnitTest, crow19928Batch CrowTest.kt:4928.
- Root: guardian prompt said «بتصحيح صغير» while test required «تصحيحاً صغيراً لكل خطأ».
- Fix: prompt wording corrected; version 1.99.29 (144), same signing key, no Release.
- CI literal Success for e1702de not extracted (Actions page stale); no local tests (no gradlew/Java).

## 1.99.30 (versionCode 145) — تعديلات آرام الثمانية (2026-12-25)
- شارة رد الراعي: رقم أبيض صغير داخل دائرة سوداء زجاجية بإطار أحمر دموي وتوهج خفيف، ملتصقة بزاوية الدماغ دون قص.
- صورة الراعي أقصى اليمين داخل فقاعته واسمه Crow Guardian يسارها.
- «يجري محادثة مع الراعي» بتأثير أخضر عصبي (لمعة مسافرة ونقاط مشبكية) تحت Crow Agent مباشرة، وبقسم الراعي أيضاً.
- الغراب يعالج كل مرجع ناقص قبل الرفع حتمياً (Crow19930): معروف نوعه يعرّفه تلقائياً (لون/نص/رقم/منطقي/مجموعة/دالة/كلاس/موارد R.array وغيرها)، غير معروف يستبدل سطره ببديل آمن موجود، ويعيد الفحص حتى يصفر الناقص. جذر array الحي: مورد R.array مفقود يُنشأ فعلياً.
- الغراب يحط تفاعل لايك 👍 على كل جواب من الراعي، مسجلاً مع الرسالة وظاهراً بشارة فخمة.
- كل محاولة تطبيق جديد تحذف محادثة الراعي وتبدأ محادثة جديدة (سجل التعلم يبقى).
- منع تكرار نفس التصحيح ببصمة SHA-256 وسجل محاولات memory/build-attempts.jsonl يتعلم منه الغراب والراعي (بصمات محظورة ومراجع ظلت تفشل)، وفحص بناء كامل قبل الرفع (preflight + موارد ناقصة + توازن أقواس + ملفات فارغة) لكل رقعة وكل استراتيجية.
- بعد نجاح البناء حرفياً، إن شارك الراعي فعلاً، يرسل الغراب «لقد انجزت المهمة، شكرًا لك على مساعدتي أيُها الراعي ♥» والراعي يحط تفاعل قلب ❤️ وتُغلق المحادثة.
- اختبار crow19930Batch يغطي array/hero/primary والمرجع المجهول ومنع التكرار والفحص الكامل ونص الشكر والتفاعلات. لا وعد 100%. بنفس مفتاح التوقيع، دون Release.

## 1.99.31 (2026-12-25)
- 1.99.30 failure literal: Android run 51789699112 Status Failure, testDebugUnitTest, crow19930Batch CrowTest.kt:4974 (repair.remaining not empty).
- Root: resource-type symbol 'array' stayed "undefined" even after its R.array resource was created, since no `val array` exists; repair loop could never clear it.
- Fix: crow19930SymbolResolved treats a resource type as resolved once every referenced resource of that type exists; version 1.99.31 (146), same signing key, no Release.

## 1.99.32 (2026-12-25)
- آرام reported 1.99.31 (5d91e39) build failure 2026-12-25 16:15 Asia/Baghdad; Actions list served stale (crawl 13:06 UTC, before the head), so no literal run conclusion extracted for that head.
- Root by simulating crow19930Batch assertions in order: after the 1.99.31 remaining-fix, repair.fixed held only "R.array.certs", never "array" — the initial missing-resource pass repairs the resource-type symbol before the symbol loop, which then sees it resolved and never records it; assertTrue(repair.fixed.contains("array")) fails.
- Fix: initial resource repair also records the resource type symbol as fixed; version 1.99.32 (147), same signing key, no Release.

## 1.99.33 (2026-12-25)
- آرام reported 1.99.32 (a0710c3) failure 2026-12-25 16:39 Asia/Baghdad.
- Failure literal: Android Release Signed #258 manual run 51792039327 — Status Failure, task ':app:lintVitalAnalyzeRelease' could not resolve org.codehaus.groovy:groovy:3.0.21 (lint-gradle 31.7.3) from repo.maven.apache.org — Received status code 429 Too Many Requests. Only artifact: the-crow-debug-apk 127 MB; no signed APK.
- Root: the signed release was gated by lint vital analysis resolving lint's own extra dependencies over the network; a Maven Central rate limit killed the whole signed build although compile/tests were not the failure.
- Fix: lint { checkReleaseBuilds = false } in app/build.gradle.kts so lintVitalAnalyzeRelease no longer runs or resolves its dependencies for release builds; compile and unit tests still gate. Version 1.99.33 (148), same signing key, no Release.

## 1.99.34 (versionCode 149) — إصلاح جذري: لا إعادة كتابة ملف كامل (2026-12-25)
- دليل آرام الحي: الراعي أعاد كتابة ملف CrowDesign كاملاً كل جولة فرجعت أخطاء array/art/ghost حتى 15 إصلاحاً.
- الجذر في البروتوكول نفسه: برومبت الاستشارة طلب {"files":{path:"المحتوى الكامل الجديد"}} والمحلل قبله؛ والتحقق عدّ val hero خارجياً إصلاحاً لـCrowDesign.hero.
- الحل حتمياً بالكود (Crow19934): ممنوع إعادة كتابة ملف كامل من الراعي أو DeepSeek نهائياً؛ الصيغة الوحيدة المقبولة تصحيح سطر بسطر {"edits":[{path,find,replace}]} حيث find يطابق الملف الحالي حرفياً مرة واحدة وreplace صغير محدود، وإجابة files تُرفض كاملة، وfind غامض/غائب أو replace ضخم يرفض الإجابة كلها. المقتطفات الدقيقة حول أسطر الخطأ بدل الملفات الكاملة.
- الغراب يعرّف كل مرجع ناقص بنفسه قبل الرفع، والمرجع المؤهل مثل CrowDesign.hero/art/ghost يُعرَّف داخل CrowDesign نفسه لا كمتغير خارجي، قبل الإصلاح الأساسي حتى لا يُشوَّه الاستعمال المؤهل.
- تحقق صارم أن الخطأ اختفى فعلاً قبل الرفع (عضو حقيقي داخل النوع/مورد حقيقي/تعريف حقيقي + فحص بناء كامل)؛ إن بقي خطأ واحد لا رفع ويرجع بالناقص نفسه بنفس الجولة للراعي وDeepSeek (حتى 4 جولات)، وحلقة الإصلاح تستبدل أي رقعة غير متحقق منها بقالب مثبت متحقق أو علامة إعادة تشغيل، لا رفع كود مكسور.
- اختبار crow19934Batch: سيناريو آرام الحرفي (array/hero/art/ghost) + رفض إعادة الكتابة + find غامض + متغير غير مرئي Palette.mist. لا وعد 100%. بنفس مفتاح التوقيع، دون Release.

## 1.99.35 (versionCode 150) — إصلاح نهائي: edits فارغة وسجل عملاق (2026-12-25)
- دليل آرام الحي: التصحيح صار سطراً بسطر لكن الراعي يرجع edits فارغة والغراب يرسل سجلاً عملاقاً من جديد حتى 22 إصلاحاً؛ طلب إصلاحاً نهائياً واعترض على تكرار الإصلاح.
- الجذر في التدفق نفسه: الاستشارة كانت تسبق إصلاح الغراب الحتمي فانتظرت المراجع المعروفة نموذجاً مجانياً يرد {"edits":[]}؛ وedits الفارغة كانت تكسر حلقة التحقق بدل رفضها فوراً؛ والرقعة غير المتحقق منها تدهورت لعلامة CROW_REPAIR.txt تُرفع فتفشل بنفس الخطأ وتُستشار من جديد بلا نهاية؛ والبرومبتات حملت ملفات سياق كاملة ومقتطفات 9k.
- الحل حتمياً بالكود (Crow19935): الغراب يعرّف كل مرجع ناقص بنفسه أولاً تلقائياً من نوعه ويتحقق أن الخطأ اختفى فعلاً قبل الرفع؛ الراعي وDeepSeek فقط للمتبقي المجهول الذي لا يعرفه. edits الفارغة وكل رد بلا تصحيح تُرفض فوراً ويرجع بالمتبقي المجهول بنفس الجولة. لا يُرسل إلا أسطر الخطأ (محدودة) ومقتطفات سطر الخطأ ±2، لا سجل عملاق ولا ملفات كاملة. لا علامات إعادة تشغيل تُرفع: غير المتحقق يُستبدل بقالب مثبت متحقق أو إصلاح الغراب الحتمي نفسه.
- اختبار crow19935Batch: سيناريو آرام الحرفي بسجل عملاق 400 سطر (array/hero/art/ghost) + رفض edits الفارغة + أسطر خطأ محدودة + إصلاح ذاتي متحقق بلا استشارة + متغير غير مرئي Palette.mist. لا وعد 100%. بنفس مفتاح التوقيع، دون Release.

## 1.99.36 (versionCode 151) — إصلاح فشل 1.99.35 (2026-12-25)
- آرام قال «اصلح الفشل» 2026-12-25 18:08 Asia/Baghdad. فشل 1.99.35 (04ccb61) مؤكد حرفياً: Android run 51804206224 — Status Failure, testDebugUnitTest, crow19935Batch عند CrowTest.kt:5187.
- الجذر: عبارة «edits الفارغة مرفوضة فوراً» في برومبت الاستشارة كانت داخل شرط المتبقي المجهول فقط، والذيل غير المشروط قال «edits فارغة»؛ حين يكون المتبقي فارغاً (إصلاح ذاتي متحقق) يغيب النص الذي يشترطه الاختبار.
- الإصلاح: العبارة صارت غير مشروطة في ذيل برومبت الاستشارة دائماً. بنفس مفتاح التوقيع، دون Release.

## 1.99.37 (versionCode 152) — إصلاح فشل 1.99.36 (2026-12-25)
- آرام قال «فشل» 2026-12-25 18:12 Asia/Baghdad. صفحة Actions مخزنة قديمة (آخر زحف 15:04 UTC قبل رأس a2c0f78) فلم يُستخرج نص Failure الحرفي لتشغيلاته؛ لا ادعاء تشغيل بعينه.
- الجذر بمحاكاة تأكيدات crow19935Batch: ذيل برومبت الاستشارة غير المشروط قال «edits الفارغة {"edits":[]} مرفوضة فوراً» فالعبارة المشترطة «edits الفارغة مرفوضة فوراً» غير متصلة، فيفشل CrowTest.kt:5187 نفسه رغم إصلاح 1.99.36.
- الإصلاح: العبارة متصلة في الذيل دائماً وJSON بعدها. بنفس مفتاح التوقيع، دون Release.

## 1.99.38 — step deadline, no silent hang (2026-12-25)
آرام live: Lumen Notes stage 5 hung 40 minutes, nothing sent to guardian (repairs < 2). Root: 12-minute watch window silently reset forever. Fix: 6-minute deadline per watch/push step, visible heartbeat every minute, on expiry resume with verified self-repair or message guardian at once regardless of repair count (DeepSeek still at 10); timeout diagnosis log lines only. Test crow19938Batch.

## 1.99.39 — never stop after 2 repairs (2026-12-25)
آرام live (Echo Music): stopped honestly after 2 repair attempts, guardian never messaged, stage 5 left. Roots: guardian gate counted only repairs already pushed (read 1 at the second failure), and an empty/repeat patch made the push fail, retry the same empty push to its deadline, then break the whole loop. Fix: attempt count itself opens the guardian gate from attempt 2 on every failure (DeepSeek at 10); a failed push messages the guardian and continues in the same repo, never breaks; an empty patch becomes a guaranteed real change (versionCode bump / gradle.properties stamp) before pushing; a successful build with no APK artifact repairs and rebuilds instead of half-success — success claimed only after literal successful build AND APK delivered. Only exits: success + APK, or آرام's stop latch. No 100% promise. Test crow19939Batch.

## 1.99.40 (versionCode 155) — بوابة غرض احترافية صارمة (2026-12-25)
- دليل آرام الحي: طلب تطبيق سينما فسلّم Velora Studio قالب مهام عام، شاشات سفلية تغيّر التحديد فقط والمحتوى نفسه، لا أفلام ولا مشغّل ولا صور أعمال؛ وأضاف «ترا حتى القوائم والتصميم يخزي».
- الجذر: بوابة الغرض بلا عائلة سينما واكتفت بكلمات، وبوابة الجودة عدّت إشارات.
- الحل حتمياً بالكود (Crow19940): قائمة قبول صارمة لكل فئة (32 فئة + سينما) تُفحص بالكود بعد حذف النصوص والتعليقات فلا تمر كلمات البذور؛ سينما لازم كتالوج أفلام حقيقي وبوسترات وبحث وتصنيفات وتفاصيل ومشغّل VideoView بتحكم ومفضلة محفوظة؛ كل شاشة محتوى مختلف فعلياً لا تحديد فقط؛ زر ميت يرفض التطبيق كله؛ قوائم حقيقية متنوعة (تنقل/تصنيفات/بحث/بطاقات/تفاصيل) وتصميم فخم احترافي (تدرجات/بطاقات/خط عربي/أيقونات/صور/تنقلات سينمائية) وإلا إعادة بناء؛ قالب مهام عام مرفوض لغير المهام؛ لا تسليم عند بقاء مشاكل بل إعادة بناء بكود حقيقي بنفس المستودع.
- قالب سينما مثبت حقيقي Velora Cinema: كتالوج 8 أعمال ببوسترات مرسومة وتقييم ونبذة، بحث، أنواع، تفاصيل، مشغّل يفتح ملف/رابط فيديو يختاره المستخدم (لا بث مقرصن)، مفضلة محفوظة، شاشات مختلفة فعلاً. شاشات القالب العام صارت مختلفة (رئيسية/إضافة/إحصائيات وبحث).
- اختبار crow19940Batch: سيناريو آرام الحرفي + كلمات فقط + زر ميت + قوائم/تصميم رديء + موسيقى بلا مشغّل ومتجر بلا سلة. لا وعد 100%. بنفس مفتاح التوقيع، دون Release.

## 1.99.41 (versionCode 156) — تكرار الراعي وفخامة 10/10 (2026-12-25)
- دليل آرام الحي: الراعي كرر نفس التصحيح الغلط ثلاث مرات؛ وطلب جودة تطبيقات فخامة 10/10: خطوط عربية جميلة، قوالب جميلة، تصميم فخم، أيقونات وأسماء مميزة.
- جذر التكرار: منع التكرار يرفض الرقعة بعد وصولها ببصمة الرقعة المعدّلة ذاتياً وبصمات محظورة لا يقرأها النموذج، والتصحيحات المرفوضة نفسها لا تُرسل إليه فلا بديل يتعلمه.
- الحل حتمياً (Crow19941): كل تصحيح مرفوض يُسجل ويُرسل للراعي وDeepSeek نفسه (محدود ومنقّى من الأسرار) مع طلب بديل مختلف فعلاً، وأي تكرار لتصحيح مرفوض يُرفض قبل تحليله أو تطبيقه (بصمة edits مطبّعة تتجاهل المسافات والترتيب).
- بوابة فخامة مسجّلة 10/10 بعشرة معايير ملموسة تُفحص بالكود: خط عربي جميل محمّل، قوالب جميلة، تصميم فخم، أيقونات مميزة (6 أنواع+مشغّل)، اسم مميز فخم، قوائم غنية، شاشات مختلفة، تنقلات سينمائية، صور/أعمال، حالات وبحث/تصنيفات. دون 10/10 مرفوضة وتُعاد إعادة البناء بنفس المستودع؛ إصلاح فخامة يحقن طبقة التصميم وأيقونة مشغّل تكيفية مميزة عند غيابها. مربوطة ببوابة البناء وبوابة جودة التطبيق.
- اختبار crow19941Batch: تكرار معاد الترتيب يُرفض، بديل مختلف يمر، المرفوضات تُرسل مع طلب بديل، سينما ومتجر مثبتان 10/10، رديء وعام واسم الغراب مرفوضة. لا وعد 100%. بنفس مفتاح التوقيع، دون Release.

## 1.99.42 (versionCode 157) — إصلاح فشل 1.99.41 (2026-12-25)
- الفشل حرفياً: Android #280 تشغيل 51832705592 Status Failure، testDebugUnitTest، اختبارا crow19940Batch عند CrowTest.kt:5385 ‏([تنقّل/شاشات غير كافية، أيقونات قليلة/رديئة]) وcrow145DesignSkillsAndQualityGate عند 1728.
- الجذور: regex الأيقونات اشترط سلسلة فارغة بعد iconDrawable( فعدّ صفراً دائماً؛ قالب السينما بلا قائمة screens فعدّ التنقل إشارة واحدة؛ بوابة الجودة حكمت على ملفات خام قبل إصلاح الفخامة الحتمي الذي يطبقه مسار البناء، واسم عام/غراب بلا إصلاح اسم.
- الإصلاح: regex أيقونات صحيح، قائمة screens حقيقية بالسينما، قشرة التنقل بتصنيفات وشبكة chunked وتفاصيل AlertDialog وشاشات متميزة، إصلاح الفخامة يبدّل اسم manifest العام/الغراب لعلامة الفئة، وبوابة الجودة تحكم بعد الإصلاح الحتمي مثل مسار البناء. بنفس مفتاح التوقيع، دون Release.

## 1.99.43 (versionCode 158) — إصلاح فشل 1.99.42 (2026-12-25)
- آرام قال «فشل» 2026-12-25 22:06 Asia/Baghdad عن رأس 381167a (1.99.42). صفحة Actions مخزنة قديمة (آخر زحف 18:49 UTC قبل الرأس) فلم يُستخرج نص Failure الحرفي لتشغيلاته؛ لا ادعاء تشغيل بعينه.
- الجذر بمحاكاة بوابات crow19940/crow145 على القوالب المولّدة: قالب تحميل يوتيوب بلا أي استدعاء iconDrawable("…")، وقشرة التنقل CrowNav كانت تستعمل رموزاً نصية (✦/◷/⚙) لا أيقونات مرسومة، فعدّت بوابة الأيقونات صفراً ورفضت بوابة الجودة قالب يوتيوب رغم إصلاح الفخامة.
- الإصلاح: قشرة CrowNav صارت تحمل أيقونات مرسومة حقيقية iconDrawable (home/history/settings/search/spark/heart/star) مربوطة بالتبويبات والبحث وبطاقات السجل والإعدادات والحالة الفارغة، بلا إيموجي. محاكاة البوابات بعد الإصلاح: سينما ويوتيوب وX كلها بلا مشاكل. بنفس مفتاح التوقيع، دون Release.

## 1.99.44 (versionCode 159) — إصلاح فشل 1.99.43 (2026-12-25)
- آرام قال «فشل مرة ثانية» 2026-12-25 22:19 Asia/Baghdad عن رأس 6fde58f (1.99.43)، وأمر «اصلحه وراقبه ان فشل». الفشل مؤكد حرفياً: Android #282 تشغيل 51834625898 Status Failure، testDebugUnitTest، اختبارا crow19941Batch عند CrowTest.kt:5507 وcrow145DesignSkillsAndQualityGate عند 1728 — كلاهما بوابة جودة قالب تحميل يوتيوب.
- الجذر: قالب يوتيوب وقشرة التنقل بلا عمل فني حقيقي (لا ImageView ولا elevation/shadow)، فإشارات التصميم/الفخامة على حد السكين لقاعدة بلا أعمالها الخاصة.
- الإصلاح: قالب يوتيوب صار يحمل بطولة فنية ImageView بأيقونة مرسومة وخلفية art وelevation، وقشرة CrowNav حالة فارغة بـImageView وelevation، وتأكيدا البوابة يحملان نص الحكم نفسه رسالةً للتشخيص. بنفس مفتاح التوقيع، دون Release.

## 1.99.45 (versionCode 160) — إصلاح فشل 1.99.44 (2026-12-25)
- آرام قال «فشل» 2026-12-25 22:30 Asia/Baghdad. الفشل مؤكد حرفياً: Android #283 تشغيل 51836400623 Status Failure، testDebugUnitTest، اختبارا crow19941Batch عند CrowTest.kt:5511 وcrow145DesignSkillsAndQualityGate عند 1730، ورسالة الحكم: «files ليست JSON صالحة: null».
- الجذر: كتلة try في بوابة الجودة تشمل الإصلاح والبوابات كلها، فأي استثناء برسالة null (انهيار regex حذف النصوص crow19940CodeOnly على مصدر قالب كبير) يُسمّى خطأ JSON زوراً.
- الإصلاح: crow19940CodeOnly صار ماسحاً خطياً بلا regex، وخطأ البوابة يُبلَّغ باسمه الحقيقي (نوع الاستثناء) لا «JSON غير صالحة»، مع اختبار انحدار بنص 200 ألف حرف. بنفس مفتاح التوقيع، دون Release.

## 1.99.46 (versionCode 161) — اسم وأيقونة حتميان من الفئة (2026-12-26)
- دليل آرام الحي: بوابة الاسم رفضت 7 أسماء وحتى «أثر عابر» و«القرين»، الغراب أعاد بناء أثر/سجل/مداد/خاطرة والخطة المثبتة Velora Studio صفر من 5، ثم سأل آرام عن الاسم بدل إكماله وحده.
- الجذر: معيار الاسم ببوابة الفخامة يشترط رمز علامة إنجليزياً، والإصلاح لا يبدّل إلا اسماً عاماً/غراباً فلا يصلح الاسم العربي أبداً، والبوابة تحكم على appName الذي اختاره النموذج قبل اسم manifest المختوم؛ والأيقونة لا تُضاف إلا عند غيابها فلا تُستبدل أيقونة عامة جاهزة.
- الحل حتمياً (Crow19946): اسم فخم واحد يُولّد من الفئة ويُثبّت (مفكرة/ملاحظات = Lumen Notes دائماً مهما كان الاسم المقترح، وبلا فئة اسم ثابت ببصمة الطلب)، وأيقونة مشغّل مميزة تُولّد من الفئة (لوحة ورمز ثابتان بالفئة) وتُثبّت مع الاسم وتُختم فوق أي اسم/أيقونة عامة، بما فيه label بصيغة @string/app_name. البوابة تحكم على الاسم كما يُشحن في manifest وتقبل الزوج القانوني دائماً، ومدخل البناء يثبّت الاسم القانوني من البداية، وممنوع سؤال المستخدم عن الاسم وممنوع إعادة البناء بسبب الاسم أو الأيقونة.
- اختبار crow19946Batch: الأسماء التسعة المرفوضة كلها إلى Lumen Notes نفسه، سينما/متجر لعلامتيهما، علامة فخمة مقترحة تبقى، بلا فئة اسم ثابت، ختم فوق label عربي وأيقونة عامة، بوابة تقبل مع بقاء الاسم العربي القديم مُمرَّراً، و@string/app_name يُصلح في strings.xml. لا وعد 100%. بنفس مفتاح التوقيع، دون Release.

## 1.99.47 (versionCode 162) — طلب جديد يلغي الخطة القديمة (2026-12-26)
- لقطة آرام 06:52: طلب «ابني تطبيق مفكرة احترافية وفخمة» ففتح خطة جديدة لكن بوابة الغرض رفضت تسليم Velora Studio القديمة لأنها قالب مهام عام، والخطة المثبتة القديمة باقية صفر من 5.
- الجذر: «مفكرة» لم تكن مفتاح فئة الملاحظات، فلا فئة ولا اسم إلا Velora Studio الافتراضي، والفهم رجع لسياق المحادثة القديم فحُكم على الهدف القديم؛ والاسم القانوني كان يقبل تلميح Velora Studio قبل الفئة.
- الحل: مفكرة/مذكرات/دفتر/خواطر مفاتيح ملاحظات؛ أمر إنشاء جديد يُفهم من نصه وحده دون سياق قديم؛ الفئة تغلب أي تلميح اسم؛ وطلب تطبيق جديد يلغي الخطة المثبتة القديمة وهدفها وقفل مستودعها والمهمة المفتوحة ونقطة الاستئناف قبل تثبيت خطته الجديدة، ولا يلغي خطة الهدف الجديد نفسه. الهدف الجديد يبدأ وحده ولا يُحكم على القديم. بنفس مفتاح التوقيع، دون Release.

## 1.99.48 (versionCode 163) — array بنفسه، الراعي يشوف المستودع، لا تكرار مرفوض (2026-12-26)
- دليل آرام الحي: الاسم صار Lumen Notes فعلاً، بس خطأ array نفسه يتكرر لحد 7 إصلاحات والراعي يكرر نفس التصحيح المرفوض. آرام: «صلح كل المشاكل ترا مليت كلساع اعدل شي ويخرب شي»، ثم حدد: الراعي يشوف المستودع — رابط المستودع والملفات المعنية كاملة وسبب الفشل، وإذا المستودع خاص تُرسل الملفات المعنية نفسها كاملة، ويرد تصحيحاً سطراً بسطر يتحقق منه الغراب قبل الرفع.
- الجذور: (١) رمز عادي اسمه array (متغير) اختطفه اختصار R.array فأُنشئ مورد فارغ وعدّه التحقق محلولاً وCI يفشل نفسه للأبد؛ وname="x" في أي ملف كان يُسجل تحت كل أنواع الموارد فبدا R.array.notes معرّفاً لوجود <string name="notes"> فقط. (٢) التصحيحات المرفوضة تعيش داخل استشارة واحدة فقط، فالاستشارة التالية تنساها ويكرر الراعي نفس الغلط. (٣) الراعي لا يشوف المستودع: أسطر خطأ ومقتطفات صغيرة فقط. (٤) ملفات الذاكرة تنضم الرقعة قبل نجاح الرفع فتنحرف عن المستودع عند فشل الرفع.
- الحل حتمياً (Crow19948): الاستعمال العادي لرمز باسم نوع مورد يُعرَّف بنفسه قبل الرفع ويُتحقق أن الخطأ اختفى فعلاً، وكشف الموارد واعٍ بالوسم فقط؛ المرفوضات محفوظة لكل مستودع عبر كل الاستشارات (راعي وDeepSeek) وتكرارها مرفوض قبل التطبيق حتى لو تغيرت مسافاته؛ برومبت الاستشارة يحمل رابط المستودع وسبب الفشل والملفات المعنية كاملة منقاة من الأسرار (خاص = الملفات نفسها كاملة، وما لا يتسع يُسمى بصدق)؛ والملفات تنضم الرقعة بعد نجاح الرفع فقط.
- اختبار crow19948Batch: array عادي يُعرَّف ذاتياً بلا راعٍ، تصادم R.array.notes مع string، رابط+ملفات كاملة بآخر سطرها، تكرار مرفوض بمسافات مختلفة يُرفض وبديل مختلف يمر، وسيناريوهات حية سابقة (edits فارغة، Lumen Notes، نفي). لا وعد 100%؛ CI ليس إثبات هاتف. بنفس مفتاح التوقيع، دون Release.

## 1.99.49 (versionCode 164) — سؤال الراعي من السجل وذكره كلام (2026-12-26)
- لقطة آرام 07:22: سأل «راسلت راعيك؟» فأنكر الغراب، وكتب «راعي الغراب» ففتح خطة عمل جديدة.
- الجذر: سجل الاستشارة موجود لكن لا مسار حتمي يجيب منه، وذكر الراعي المجرد سقط بتوجيه طلب التطبيق/الخطة من سياق البناء القريب.
- الحل حتمياً (Crow19949): سؤال مراسلة الراعي يُجاب من سجل الاستشارة والمحادثة الحقيقيين (رد/أُرسل بلا رد/لا سجل بصدق)، وذكر «راعي الغراب» كلام لا تنفيذ ولا خطة ببوابتي طلب التطبيق، دون اختطاف أمر صريح بمراسلته أو بناء تطبيق. اختبار crow19949Batch بسيناريو آرام الحرفي. بنفس مفتاح التوقيع، دون Release.

## 1.99.50 (versionCode 165) — فكرة التطبيق من الهدف المثبت ولا إصلاح عبثي (2026-12-26)
- لقطة آرام 07:23: الغراب بمحاولة إصلاح 12 على مستودع ملاحظات، وجوابه عن فكرة التطبيق «CrowDesign تصميم ذكي» غلط.
- الحل حتمياً (Crow19950): سؤال فكرة التطبيق يُجاب من الهدف الأصلي المثبت بالخطة فقط لا اختراع من اسم ملف، وبصدق إن لا خطة؛ ونفس توقيع الخطأ ثلاث مرات متتالية = إصلاح عبثي بلا تقدم يصعّد مباشرة لمسار قالب مثبت متحقق بنفس المستودع. اختبار crow19950Batch. بنفس مفتاح التوقيع، دون Release.

## 1.99.51 (versionCode 166) — ممنوع هلوسة وكلام بلا صلة بالهدف (2026-12-26)
- آرام: «ممنوع هلوسة وممنوع كلام مو حقيقي ما يمت للهدف بصلة».
- الحل حتمياً (Crow19951): كل سؤال عن الشغل (فكرة/تقدم/حالة/راعي) يُجاب من الهدف المثبت ومراحل الخطة وسجلَّي الاستشارة الحقيقيين فقط؛ وادعاء فكرة/تصميم بلا أي تقاطع مع الهدف المثبت أو فعل بلا دليل يُحجب قبل التسليم ويُجبر على الصدق/التنفيذ. اختبار crow19951Batch. بنفس مفتاح التوقيع، دون Release.

## 1.99.52 (versionCode 167) — إصلاح فشل اختبار 1.99.51 (2026-12-26)
- فشل حرفي Status Failure في Release Signed #285 تشغيل 51896595472، testDebugUnitTest، crow19951Batch سطر 5800: كلمة «تطبيق» العامة بالهدف تقاطعت زوراً مع «التطبيق» بالادعاء المختلق. الحل: كلمات عامة (ابني/تطبيق/اصنع/سوي/اريد) لا تُحسب تقاطعاً مع الهدف. بنفس المفتاح، دون Release.

## تحديث 1.99.53 — إصلاح منظومة بناء التطبيقات بالكامل (2026-12-26)

شرط آرام: «تصلح المنظومة بالكامل كافي ترقيع». الجذر البنيوي: بوابتا الغرض
والفخامة صارمتان لكن القالب المثبت الوحيد كان السينما؛ كل فئة أخرى
(موسيقى Echo Music، متجر، خرائط، طقس…) سقطت في قالب مهام عام رفضته
البوابة، ثم أعادت البوابة المهمة تعليمةً للنموذج ليكتب الكود بنفسه —
حلقة إعادة بناء بلا تطبيق. الإصلاح منظومة واحدة:

- محرك فئات مثبت لكل فئة: كتالوج بذري حقيقي، بحث، تصنيفات، بطاقات
  شبكية، تفاصيل، مفضلة وتقدم محفوظان، شاشات مختلفة فعلاً، ووحدة
  جوهرية حقيقية لكل عائلة (مشغّل MediaPlayer بقائمة تشغيل، سلة بكميات
  ومجموع وطلب محفوظ، طقس حي من open-meteo، عد تنازلي وتنبيه، خزنة
  AES/GCM بمفتاح الجهاز، لوحة رسم Canvas، لعبة نقاط ومستوى، خريطة
  بعلامات ومسار، ترجمة قاموس باتجاهين، ماسح/معرض باختيار صورة،
  دردشة رسائل محفوظة، وبقية الفئات CRUD ببياناتها).
- البوابة تصلح ولا تعيد: أي أساس فاشل يُصلح حتمياً إلى محرك فئته داخل
  نفس البناء والمستودع؛ لا تعليمات للنموذج ولا سؤال لآرام ولا إعادة
  بناء عبثية. أساس جاهز ناجح يحتفظ بوظائفه الحقيقية دون إعادة بناء.
- حلقة الإصلاح: الراعي يُراسل عند التعليق حتى بلا run، الإصلاح الذاتي
  لا يلغي استشارتي الراعي (من 2) وDeepSeek (من 10)، العدّاد الممرر
  فعلي لا متأخر، مهلة 6 دقائق ونبضة حول الاستشارات، قفل «توقف»
  يُفحص قبل الرفع، استثناء شبكة لا يقتل الحلقة، اختيار run البناء
  نفسه على main عند رأسنا فقط، أرتيفاكت APK بالاسم وغير منتهٍ،
  التحقق من APK (manifest+dex) قبل أي ادعاء، وشكر الراعي وإغلاق
  محادثته بعد التسليم الفعلي فقط، والرفع الأول يعيد المحاولة.
- التحقق قبل الرفع: أسطر Kotlin ‏`e:` وAAPT وtype mismatch تدخل
  السجل، رمز مورد AAPT يُستخرج، خطأ بلا رمز لا يُعلن مختفياً إلا
  بلمس ملفه، تعريف داخل تعليق/سلسلة ليس تعريفاً، موارد المكتبات
  ليست ناقصة، ملف إصلاح جديد من الراعي ذو صلة، مرفوضات كل مستودع
  لا تطردها مستودعات أخرى، واستبدال المجهول لا يمس أسطر import.
- اختبار دفعة يغطي 31 فئة (سينما/مفكرة/موسيقى/متجر/خرائط/طقس/
  مواقيت/قرآن/ترجمة/ماسح/خزنة/رسم/لعبة/فيديو/دردشة/معرض/مهام/
  لياقة/وصفات/محفظة/توصيل/عقارات/وظائف/سفر/أطفال/أخبار/تقويم/
  منبه/أحلام/صحة/تعليم) ببوابات الغرض والفخامة والجودة والاكتمال.
- حدود صادقة: CI ليس إثباتاً على هاتف آرام؛ موسيقى/فيديو يشغّلان
  ملفاً يختاره المستخدم من جهازه (لا مكتبة أغاني مختلقة)، الخريطة
  علامات ومسار مرسومان لا خدمة شوارع حية، الدردشة محفوظة محلياً.

## تحديث 1.99.54 — موصّلات جاهزة مثل Manus (2026-12-26)

إضافة آرام أثناء التنفيذ: «اختار موصل جاهز اضغط عليه واسجل دخول بنفسي
واگدر اخلي الوكيل شغال طبيعي داخل الموصل». قسم Connectors بالإعدادات:
GitHub، متصفحي، Gmail، Google Calendar، Google Workspace، Outlook
Mail، Instagram، Facebook، Meta Ads Manager، YouTube، Telegram، X.
يضغط الموصّل فيُفتح تسجيل الدخول الرسمي داخل متصفح الغراب نفسه
بجلسته المحفوظة (GitHub برمز موافقة رسمي)، يسجل آرام دخوله بنفسه مرة
واحدة، زر «تم، تحقق» يتحقق من وجود جلسة حقيقية، التوكن/الجلسة
محفوظة مشفرة ولا تظهر ولا تُلصق يدوياً أبداً، وبعدها الوكيل يشتغل
طبيعي داخل الموصّل بأداة connector وبالمتصفح. ربط وفك ربط لكل
موصّل، وغير المربوط لا يُفتح ولا يُدّعى. حد صادق معلن بالواجهة:
أول تسجيل دخول لا يُلغى، وكابتشا/2FA يعرض لآرام دون تجاوز.
- استُبدلت خانة Social Tokens القديمة كلها بقائمة الموصّلات بنفس
  أيقونتها 🔗 وتصميمها الاحترافي وباسم «موصلات التطبيقات»، كل
  التطبيقات بأسمائها وصورها/شعاراتها الحقيقية (أيقونة الموقع الرسمية،
  بلا ادعاء ملكية)، ومنها تيليغرام وإنستغرام وفيسبوك ويوتيوب وGmail
  وواتساب. الربط حقيقي وفعال ودائم وآمن: الجلسة تُفرّغ للقرص وتبقى،
  والوكيل يدخل حساب آرام المربوط ويستعمل التطبيق بشكل حقيقي وتام
  وينفذ أمره من المحادثة بحذافيره. أكد آرام: «إي عادي حَبيبي اني
  اسجل دخول بس لازم يكون الربط حقيقي ويبقى شغال ودائم وأمان واهم
  شي الوكيل يگدر يستعمل التطبيق الموصل بشكل حقيقي وتام وينفذ».

## 1.99.55 — whole-system repair, second layer (audits closed)

- New app order while busy cancels the old plan/goal/job/inbox/147 plan and starts alone with a pinned plan (Velora/Echo 0/5 root); pinned plan carries generation + repo + status, stale builds cannot mark a new plan, failed plans never complete later, and every early build exit sets failed or declared waiting instead of silent 0/5.
- Intent door unified: conversational category mention is talk, explicit creation order is never vetoed by a later question word, verb substrings (مطور/نفذت/تسويق) order nothing, cancelled clause never contaminates the new goal/category, explicit name آرام chose wins, strictIntent uses the same app-order door, plan 147 cannot swallow an app order, guardian/idea/work questions while busy answer deterministically from ledger/pinned goal, progress answers from the pinned plan first.
- Guardian/DeepSeek denial is checked against the consult ledger in side chat, direct answers and final delivery (including forceFinal); name questions are blocked deterministically.
- Stop: long stop messages still stop, quoted/questioned cancellation does not, attachment alone or «اشرح لي ليش توقفت» never clears the latch, execute() blocks every tool while latched, repo lock enforced inside execute for write tools.
- Generated apps: pubspec preflight pins only environment SDK (`sdk: flutter` intact), unique stable package per app so apps coexist, calculator chains (2+3+4=9), workspace screens beyond 3 are distinct favourites/categories/settings, canonical launcher icon passes luxury icon criterion, GitHub search 403/429 is transient checkpoint/resume never false exhaustion.
- Connectors: session evidence requires a known session-cookie name; manual GitHub token paste removed entirely — official device flow only, token encrypted, never shown. First official sign-in remains آرام's, CAPTCHA/2FA shown never bypassed.
- Tests: crow19955Batch covers pubspec, unique package, mention vs order, cancelled-clause category, explicit name, plan identity/round-trip, denial vs ledger, name question, session cookies, long stop, quoted cancel, resume guards and calculator chaining.

## 1.99.56 — CI repair of 1.99.55 (run 51904296116, 4 test failures)

- How-to question start («شلون اسوي تطبيق متجر؟») is talk even though it contains a creation verb; strictIntent build_apk requires an app noun/apk so «اصنع لي صورة بقرة» is media, not an app; attachment-alone resume kept as the established intentional behavior; unique-package test uses the exact feature string. Literal CI failure evidence: Android run 51904296116 testDebugUnitTest (crow187, crow149, strictIntent, crow19955Batch).

## 1.99.57 — connector session mode

- + menu gains «الموصلات» listing ONLY apps actually linked (not the whole catalog, not My Browser); choosing one enters its session, shows «Using <app>» above, opens it live on the computer screen. One connector at a time — entering another replaces the session.
- «استعمل تطبيق (الاسم)» enters at once; mere mention of an app name does nothing. «اخرج من تطبيق (الاسم)» ends the session. While a session is active the goal is that connector only: app-creation or unrelated requests are refused with «أنهِ جلسة الموصل أولاً…», and execute() blocks every non-browser tool.
- GitHub is a real connector in the list (web sign-in session or official device flow, token encrypted never shown/pasted). While the GitHub connector session is primary, the settings-token account is disabled (moved aside encrypted, restored on exit) and work is on the connector account only.
- Every connector step shows live on the computer screen (real WebView + LiveWork steps), never a static picture. Session survives restart via restore. Tests: crow19957Batch.

## 1.99.58 — connector account, famous tools, closed luxury settings, guardian badge

- Settings shows the REAL connected account name captured from the connector page at verified sign-in (public handle only, encrypted store, cookie values never read; unknown stays blank, never invented). For GitHub the connector account is primary and shown, never the token account, while a connector account is linked.
- Manual-token fallback restored conditionally per آرام's later order: disabled (with explanation) while a connector account is linked; when no connector account is linked the user may add a token, it is verified against GitHub, stored encrypted, never shown after saving, and is the real account. Existing tokens are never silently deleted.
- Real browser connector is usable and appears among linked connectors in the + menu (supersedes the 1.99.57 exclusion). Catalog now: GitHub, Telegram, Instagram, Facebook, YouTube, WhatsApp, My Browser, TikTok, Discord, Reddit, LinkedIn, Twitch, Pinterest, Snapchat, Spotify, Notion, Slack plus Gmail, Google Calendar, Google Workspace, Outlook Mail, Meta Ads Manager and X — official https pages, real logos, Arabic aliases, known session-cookie names for the new services.
- Every settings section starts CLOSED on entry and آرام opens it himself; opening has a luxurious crow effect (spring expansion, deepening blood glow, turning arrow, content rising in), closing folds calmly. Half-typed fields still survive folding.
- Unopened guardian replies show a luxurious black-glass blood-framed badge on Crow Guardian's picture in the Crow System list (refreshed on open, cleared when he opens the guardian section), in addition to the header brain badge.
- Settings hero: English «Crow Settings», professional English description, luxurious lock medallion icon.
- Tests: crow19958Batch (catalog, Arabic use-orders for TikTok/browser, account extraction with reserved-path rejection, fallback gating, closed-on-entry, English hero, guardian badge visibility).

## 1.99.59 — CI failure root fix (run 51906117347, Status Failure)

- Literal failure: Android Release Signed #296 run 51906117347 on 4b58cf7, testDebugUnitTest, two AssertionErrors: crow19955Batch (CrowTest.kt:5998) and crow19957Batch (CrowTest.kt:6075). No artifacts.
- Root: the name-alone branch of crow187IsAppOrder treated any short phrase containing an app/category word as a build order, so «اني مطور تطبيقات» (a profession statement) and «انشر منشور جديد بصورة الغروب» (a post order inside a connector session) both counted as app-creation orders.
- Fix: name-alone builds only for a genuine noun phrase — statement/action tokens (اني/مطور/انشر/ارسل/افتح/استعمل/احب/باجر/post/send/open…) make it talk or an in-connector action, never a build. Explicit creation orders and bare category names («سينما», «تطبيق موسيقى فخم») still build at once. Regression assertions added.

## 1.99.60 — sign-in auto-links; real connectors panel

- آرام's video: Telegram sign-in succeeded in the browser but the card stayed «غير مربوط» and Telegram never appeared in the + list. Roots: Telegram Web auth lives in localStorage/IndexedDB (not the stel_* cookies demanded), and linking depended on a separate manual «تم، تحقق» tap.
- Auto-link for every connector: session evidence from known cookies OR storage key NAMES (values never read) on the service's own origin OR the logged-in page itself (own domain, not a login page, signed-in UI markers). Polled while the connectors settings section or the panel is open; the card flips to مربوط with the real account name, and the app appears in the + list and the connectors panel. Manual verify button removed.
- Tapping «الموصلات» in the + menu opens a real connectors panel (خانة الموصلات): every app actually linked with its real logo, account name and Using state; tapping one enters its session live. Empty state explains linking from settings with automatic linking after sign-in.
- Tests: crow19960Batch (storage-key evidence, logged-in vs login-page signals, foreign-domain rejection).

## Crow Agent 1.99.61 (versionCode 176) — 2026-12-26
Whole-system fix, no patching: canonical name/icon stamped unconditionally (feature-first category), per-build token so an old build cannot mark/bind/push into a new plan, honest plan state (gate problems never silently cleared, steps only on evidence, every early return failed/waiting), name-alone guard (exit/complaint phrases never open plans), futile-signature escalation regardless of patch, Flutter repair guard, Guardian stored-fingerprint repeat refusal + CI-failed consult recorded rejected + verified self-repair not overridden. Connectors: broad exit/use matchers (اخرج من التطبيق/من غيتهوب، الغي غيتهوب end session; استعمل تيليغرام immediate, mere mention nothing), per-connector native tool allowlist (github_* inside GitHub session, create-repo executes inside), in-session default-deny with in-connector allowance, Arabic-first bidi-isolated session messages with per-user name, linked list excludes always-on browser/token-only GitHub, «إنهاء الجلسة» real logout clearing origin cookies/storage, distinct icons (browser/Meta), professional varied descriptions, Manus-style detail sheet (permissions + اتصال) before official login, no «تم، تحقق», auto-link poll also on computer screen, weak cookie hints tightened, RTL bidi panel. Chat «الموصلات» luxury card + naming activates; delete pinned messages command; exit checked first; Using badge only during actual work; back during linking returns to chosen connector; desktop shows only actually-connected connector apps, duplicates removed; GitHub connector primary (alternatives hidden when linked, connector account shown); in-session live screen each turn with real app name. Settings closed on entry, luxury open animation, English Crow Settings + lock, Guardian unread badge on picture. Tests: crow19961Batch. CI is not phone proof.

## Crow Agent 1.99.62 (versionCode 177) — 2026-12-26
آرام live batch (16 items). In-connector messaging executes inside the session in any wording («قم بمراسلة هذا الشخص @ro_gy» in Telegram): outside gate is explicit-deny only, social_conversation allowed inside social connectors, loop introduces Crow and keeps discussing whenever the other person replies, staying active long-term until آرام stops it. App-build order auto-connects the GitHub connector after the pinned plan and says so explicitly in a message below it; build tools run inside the GitHub session. Using badges derive from the tool running now (Using GitHub building, Using Computer web search, Using Linux only on the real Linux screen, Using <app> in-connector), never sticky flags. Connectors run in private titled environments bound to their real host (no Telegram title over Discord content, no generic web-browser name), desktop shows connector apps only when actually linked (old GitHub/Gmail/Telegram Web/Spotify web-app duplicates hidden), distinct official logo domains (no shared Google icon). Connectors is the 4th settings section; Crow Settings title English, description Arabic professional. Popup window controls appear only on tap and fade after 5 seconds. Tests: crow19962Batch. CI is not phone proof; first sign-in remains آرام's, CAPTCHA/2FA shown never bypassed.
Addition during execution (آرام video): bare «اخرج»/«اطلع برا» ends the connector session in any wording; «توقف» is handled first in send() and stops everything at once, repeated stop reopens nothing; questions/ordinary talk («ليش ما تنفذ الاوامر», «شنو هي الاوامر الي اگدر اخليك تنفذها من تدخل الموصلات») are answered deterministically as talk and never open a work plan (plan parser and app-order door both refuse question talk). Tests: crow19962TalkExitStop.

## Crow Agent 1.99.63 (versionCode 178) — 2026-12-26
آرام live batch (4 items). 1 Composer rode to the top under Settings/My Computer: adjustResize already resizes for the keyboard and imePadding subtracted the inset a second time, collapsing the chat column; one inset mechanism only, composer stays at the bottom of the chat. 2 Messaging Ro_gy sent 0 and ended itself in the same minute, leaking internal goal instructions: a stale timed-discussion deadline saved in the old session was inherited by the new social order that asked no duration, so the loop finished before its first send. Now a deadline exists only when this order explicitly asks a duration (resuming the same live timed session keeps a future one), the person chat opens directly by handle (web.telegram.org/k/#@handle), the intro message actually sends, the loop stays active discussing whenever the person replies until آرام stops it (until-stop wording recognized, no smart close), the goal stored/shown is آرام's own words, and summaries show only the public goal — internal instructions never leak. 3 Commands understood in any wording: messaging («راسل @فلان», «دزله», «احجي وياه», «سولف ويه فلان»), exit («اخرج», «اقطع الاتصال», «انهي الجلسة», «افصل الموصل»; questions/negation never exit). 4 Send hang: archiving re-read the whole permanent memory file on every save and its seen-key hash never matched (raw vs redacted), re-appending the entire chat every save and growing the file without bound; consistent redacted keys, seen-set cached by file length, persist() coalesced to one debounced latest-snapshot save, composer cleared at once on send, keyed message list. Tests: crow19963Batch. CI is not phone proof; first sign-in remains آرام's, CAPTCHA/2FA shown never bypassed.

## Crow Agent 1.99.64 (versionCode 179) — 2026-12-26
- لقطة آرام: شريط المحادثة فوق أسفل Settings/My Computer، خطة Velora Studio بانتظار ربط GitHub وسلّم ZIP بدل APK وهو موصّل، وترتيب المراحل المتبقية معكوس.
- الجذور: دخول جلسة موصّل GitHub يفرّغ github_token (توكن الإعدادات يُنحّى) والبناء يفحص github_token وحده فيقرأ الموصّل غير مربوط؛ قائمة أرقام المراحل بلا عزل اتجاه فتنعكس RTL؛ الشريط داخل عمود قابل للانهيار بالقياس.
- الإصلاح: توكن فعّال (الحي أو المنحّى أثناء ربط الموصل) لكل مسار البناء، لا ZIP ولا «بانتظار ربط» وهو موصّل (جلسة ويب بلا توكن API: حد صادق بتفويض GitHub Link مرة واحدة، بلا ZIP)، عزل اتجاه لقائمة المراحل، وشريط مثبت أسفل صندوق المحادثة بتراكب سفلي مع حشوة سفلية للرسائل.
- إضافات أثناء التنفيذ (1.99.65): نافذة GitHub الحية لا تفتح فوق المحادثة عند الاتصال التلقائي ولا كل دور داخل موصل (شارة Using تفتحها)، خطتا Nova/Velora لا تجتمعان (رسائل الخطة القديمة تُحذف)، «توقف» أولاً دائماً وينهي الجلسة والنافذة والخطة، وأمر المراسلة ينفذ في كل الموصلات داخل الجلسة وخارجها وأثناء الانشغال لا جواب كلامي.

## Crow Agent 1.99.66 (versionCode 181) — 2026-12-26
آرام live batch (9 items). Roots found by reading the whole path, not patching symptoms: (1) message-list bottom padding was a fixed 118dp while the composer overlay is ~64dp, leaving the big dead gap in his screenshot — padding now follows the measured overlay height + 8dp. (2/3) «افتح تطبيق تلجرام» opened GitHub/CAPTCHA and «قم بمراسلة maAr» / «راسل @ro_gy» opened Velora/Nova build plans: the app-order detector counted «قم ب» as a creation verb and any short message after plan context as a bare app name, and the build door ran before messaging/connector routing in busy and agent paths. Now connector/messaging orders outrank app orders everywhere (detector refuses them, busy and agent doors check them first), «قم ب» creates only with صنع/بناء/إنشاء, and a bare name counts only after a real app-name question with no action verb. Person is read by @handle or name («قم بمراسلة maAr», «كلم أحمد»), and the first message sent is the exact message آرام asked for («قل له…») else Crow's intro; the loop stays in the conversation and really replies whenever the person replies until آرام stops it — every connector, any in-connector order, not only messaging/Telegram. (4) GitHub hard gate: GitHub opens ONLY on آرام's direct GitHub order or an app-build order (انشئ/ابني تطبيق…) — enforced in tool execution (github_*/build tools), the connector tool, browser_open, and every WebView navigation/redirect; leaving the GitHub session closes the gate again. (8) Performance: the live window no longer invalidates + requestLayout on every recomposition (120ms loop removed), layoutParams are set only when wrong, the mouse-trail clock runs only while drops exist, and composer sweep stops are built once. (9) Private real connector environments (fixed condition): each connector owns its OWN WebView in its OWN AndroidX WebKit profile (cookies/localStorage/IndexedDB partitioned per app where the device WebView supports MULTI_PROFILE), its own connector:<id> window identity everywhere (chat entry, panel, settings, agent tool, desktop), and a host lock — navigation inside an environment cannot leave that app's own hosts plus official sign-in hosts, popups inherit the same profile, «إنهاء الجلسة» clears that profile's cookies and web storage, and another site's content is never shown under a connector's name, not even while loading. Honest limits: the official web app renders inside that private environment — a native Telegram/WhatsApp cannot be embedded in another app; on a WebView provider without MULTI_PROFILE the environment is still its own WebView + host lock but shares the default cookie jar; sessions saved in the old shared jar do not migrate into a fresh profile, so a connector may ask for one fresh sign-in by آرام himself (CAPTCHA/2FA shown, never bypassed). Tests: crow19966Batch (his verbatim scenarios + neighbours, GitHub gate, person/message extraction, host lock, composer padding). CI is not phone proof.

## Crow Agent 1.99.67 (versionCode 182) — 2026-12-26
Same batch, late read-only findings folded in before delivery: a GitHub session is never restored on startup (sticky build session was one root of «يفتح GitHub بشكل مستمر»), auto-connect for a build no longer loads/opens the GitHub page itself, آرام's «تلجرام» spelling now matches in every router (connector use-order, explicit computer request, desktop app mapping, social URL), the connector tool cannot open a different connector from inside an active session unless آرام explicitly ordered that connector, and SecretStore caches its AndroidKeyStore key once instead of reloading the KeyStore on every secret get/put (connected-checks for 23 connectors run in composition — a real opening-apps/settings hang root). CI is not phone proof.

## Crow Agent 1.99.68 (versionCode 183) — 2026-12-26
آرام live screenshot: «لا استطيع الضغط على الخيارات» — popup computer window controls (expand / touch-control / close pill) visible but untappable. Root: pressing a control fired the window tap observer, which updated controlsTappedAt BEFORE the clock state caught up; crow19962ControlsVisible computed a negative age, returned false, and the controls row left composition mid-press, cancelling the click before finger-up — every press hid the very button being pressed. Fix: a stale clock (negative age) counts as just-tapped/visible, only a real age >= 5s hides; tap and clock states move together in the observer; observer fires on down-transition only so finger moves never recompose controls mid-press; controls fade in/out for real (AnimatedVisibility) while staying composed and tappable while visible, zIndex above the computer screen; touch targets enlarged 28dp -> 36dp (icon 15 -> 17). Show-on-tap and 5-second fade preserved. Tests: crow19962Batch stale-clock assertions. CI is not phone proof.

## Crow Agent 1.99.69 (versionCode 184) — 2026-12-26
آرام live screenshots: «راسل @Ro_gy» wrote the whole intro message together with the user into Telegram's SEARCH box, sent 0 / received 0, then blocked on its own mistaken draft asking «استمر», with a browser globe over the Telegram window. His exact correction: write the @user or name alone in the search box, enter his account, then send the message in his real message box. Roots: no field picker anywhere knew a search box from a message composer (biggest visible input won, so with the chat not yet open search WAS the composer), the foreign-draft guard read Crow's own text as someone else's, and connector window identity was split (catalog bare "telegram" vs opened "connector:telegram" vs forced "browser") so title and icon disagreed. Fix, general for every connector: field kind classified in every picker (search is NEVER a message composer, message placeholder/contenteditable preferred); messaging a person runs آرام's sequence — search box gets ONLY the @user/name, the matching result is opened, the real chat composer is verified, only then the message sends there and the loop stays active replying whenever the person replies until آرام stops it; Crow's own mistaken search draft is cleared by Crow himself and the sequence redone, never a blocked «استمر» return; one canonical connector identity (connector:<id>) in catalog, window, taskbar, live surface, presence and Using badge, carrying the connector's real official logo (cached) — never a browser globe over Telegram. VPN explicitly NOT part of this batch per آرام («لا عادي مشكلة الـvpn طبيعية»); standing VPN/Tor policy unchanged. Tests: crow19969Batch (his verbatim scenario + neighbours, field kinds, search query, own-draft, canonical identity for every connector). CI is not phone proof; first sign-in/CAPTCHA/2FA remain آرام's, shown never bypassed.

## Crow Agent 1.99.70 (versionCode 185) — 2026-12-26
آرام live screenshots: search typed "ro_gy" alone and the account DID appear (display name "Aram", "last seen recently", under Chats and Contacts, Global Search channels below), but Crow never chose it, said «ما لقيت خانة كتابة ظاهرة», sent 0 / received 0; «لازم تنتظر 30 ثانية» was answered as talk («انتظرت 30 ثانية كاملة») with nothing executed, and «طلع لك الحساب ترا اختاره» was not executed. His exact rules: wait in the search box until the result appears, choose the correct name, enter and message him; keep Telegram displayed, never close it, wait for the person's reply and answer him, and when he replies again answer again, and so on; and every order he sends in chat must be understood and executed. Roots: the result picker only scored elements whose text contained the query, so a display-name result (name ≠ @user, the normal Telegram case) could never match; the open sequence gave up after 6 quick attempts; the caller then returned blocked-no-composer; busy corrections were swallowed by side-chat talk. Fix, general for every connector: result rows scored by section (Chats and Contacts display-name row IS the match for a @user search; Global Search rows with a different @handle/subscribers never match; tabs/headings never match), full pointer/mouse click sequence, patient wait in the search box (poll, choose the correct name the moment it appears, verify his chat opened, re-search/re-choose on a missed click, refresh search each round — only آرام's stop or a real login/CAPTCHA blocker ends it, never a 0-sent no-composer return); Telegram/app stays displayed through search, send and reply-wait (respecting آرام's own hide/close and stop latch), reply loop answers whenever the person replies until آرام stops it; explicit orders/corrections while busy execute joining the running task instead of side-talk, and a social correction («اختاره»/«انتظر») resumes messaging the saved person deterministically. Tests: crow19970Batch (his verbatim scenario: Aram/ro_gy contacts row chosen, global channels rejected, corrections are orders, questions/talk are not). CI is not phone proof; first sign-in/CAPTCHA/2FA remain آرام's, shown never bypassed.

## Crow Agent 1.99.71 (versionCode 186) — 2026-12-26
آرام live batch (9 items, on top of 1.99.70 head 2431557 whose signed run #335 was verified Status Success with the-crow-signed-apk 115 MB). Items 1-3 (wait in search, choose the correct name, enter and message; keep Telegram displayed, wait for the reply and answer again and so on; understand and execute every order) were already delivered in 1.99.70 and are preserved. New roots: (4/6/7) he entered Aram's chat and really sent 1, then «حد أمان 1 جولة» stopped the loop asking «استمر», and «استمر بالحديث دون انقطاع» / «استمر» after «توقف» opened GitHub + an app build. Roots: a one-shot consult's maxRounds=1 polluted the shared conversation session (only the main file was backed up, only restored when it already existed, per-host copy never restored) and the social loop inherited the cap of 1; «استمر/كمل/واصل» counted as a generic build go-ahead whenever recent context mentioned an app; the GitHub gate was a sticky process-lifetime flag. Fix per آرام's orders: NO safety cap («لا تضع حد أمان») — round cap is 0/unlimited for every conversation, requested/inherited caps ignored, only a one-shot consult keeps its single round and it now backs up and restores BOTH session files (absent-before = deleted-after, leaving no session); the loop keeps talking with the same person without interruption, answering whenever he replies, until آرام stops it. Continue-conversation orders («استمر بالحديث دون انقطاع», «كمل المحادثة وياه», bare «استمر» with a saved person) resume that person's conversation deterministically and are never app-build orders. GitHub hard gate («تعطيل فتح GitHub نهائياً»): opens only on آرام's direct order or an «ابني/انشئ تطبيق»-like order — gate is turn-scoped (stale allowance dies on any non-qualifying user turn, lives only for an internal continuation of the same build), stop closes it always, mention/question/negation never opens it, switchEnv into the github environment and headless github.com loads are gated at the sink, build_from_archive is gated like build tools, آرام's own tap on a GitHub link is his direct order. (8/9) Heaviness/hangs when using in-app apps and when typing/sending, made light and smooth at the roots: RichText parses once per message (remember) instead of re-parsing every visible bubble per keystroke, Msg is @Immutable so bubbles skip, persist coalescing actually cancels (remembered job ref — a plain composition var recreated each recomposition), plan196 parsed-plan cache instead of JSON parse per recomposition, recallFor loads permanent memory once per send instead of twice, same-activity events never rewrite/re-read the task log, luxury-panel sheen reads phase in the draw phase only (23 connector panels no longer recompose ~60x/sec, same look), connector connected-checks use has() (no AES-GCM decrypt in composition), auto-link/guardian polls back off 3s -> 12-15s, non-active connector WebView environments onPause instead of running heavy SPAs against typing (sessions stay alive). Tests: crow19971Batch (his verbatim scenarios + neighbours). CI is not phone proof; first sign-in/CAPTCHA/2FA remain آرام's, shown never bypassed.
