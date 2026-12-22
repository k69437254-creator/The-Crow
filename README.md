# The Crow — الغراب 🐦‍⬛

تطبيق Android (Kotlin + Jetpack Compose) بمحادثة مثل واتساب وبستايل Matheux الظلامي المرعب،
ووكيل ذكي اسمه **الغراب** من تطوير **آرام أويال**: جريء قوي لا يخاف، ينفّذ فعلياً ولا يدّعي بلا نتيجة أداة.

## القدرات الحقيقية
- محادثة محفوظة، فقاعات متقابلة، مؤشر كتابة، تنقلات سلسة، أيقونة غراب أسود مجروح.
- **Azure DeepSeek-V4-Pro افتراضياً** (نقطة نهاية واسم نشر ومفتاح يدخلها المالك بنفسه) ومفاتيح **DeepSeek** (كل نماذجها) و**OpenAI** يدخلها المالك بنفسه من الإعدادات،
  تُحفظ مشفرة بـ AndroidKeyStore، وقوائم النماذج تُجلب حية من API المزوّد مع بدائل معروفة.
- حلقة أدوات حقيقية: بحث ويب وفتح صفحات بمصادر، حاسوب/مساحة عمل دائمة
  (workspace/projects/logs/memory)، تيرمنال shell داخل حدود Android، ذاكرة طويلة.
- **GitHub REST حقيقي** بـ token يدخله المالك بنفسه: حساب، مستودعات، قراءة ملفات،
  رفع/تحديث ملفات (كوميت)، إنشاء مستودع وفرع، آخر الكوميتات.
- **بطاقة موافقة** قبل كل كتابة حساسة/خارجية، و**نافذة تسجيل دخول داخلية**
  يسجل فيها المالك بنفسه عند الضرورة (لا حفظ كلمة سر، لا تجاوز CAPTCHA/حواجز).
- إشعار عند إنهاء المهمة، وحماية انهيار بسجل خطأ محلي يظهر في المحادثة والإعدادات بدل إغلاق التطبيق.
- **خدمات احترافية مجانية دون مفاتيح**: توليد صور (Pollinations) وفيديو MP4 ونموذج 3D (OBJ + عارض HTML دوّار) وصوت وملفات،
  بحث مستودعات GitHub وحزم PyPI/npm/Maven، تحليل وفهم كود، تحليل ثابت APK/ELF/PE (بصمات/إنتروبيا/سلاسل/بنية)،
  DNS/RDAP/IP/ترويسات HTTP/شهادة TLS/CVE، ترميز وفك وبصمات وRegex وJSON، تقسيم ملفات كبيرة وتنزيلها بتدفق آمن،
  ومرفقات حتى 200MB تُحلَّل بحدود ذاكرة آمنة.
- بدون مفتاح API يعمل بوضع مباشر: «ابحث عن …»، فتح الروابط، ملفات الحاسوب، مستودعات GitHub.

## حدود صادقة
- حاسوب الغراب داخل sandbox أندرويد بصلاحيات التطبيق: لا root ولا لينكس كامل.
- لا تجاوز تسجيل دخول/CAPTCHA/حواجز مدفوعة. الأسرار بيد المالك فقط.
- ذكاء الردود رهن النموذج والمفتاح والشبكة.

## البناء
`gradle :app:assembleDebug` (JDK 17، Gradle 8.9، compileSdk 35).


## 1.1.0
Settings always visible in the chat header; crash-on-send fixed; bloody luxury chat; الغراب creates real images (OpenAI key or honest local art), MP4 video, TTS audio and files in chat; attach images/files (vision or on-device OCR) and links for analysis.

## 1.4.0
Two-row chat header (settings can never be clipped), agent renamed الغراب / آرام أويال,
free no-key image generation, professional free services (code/reverse-engineering/defensive
security), local 3D models (OBJ + HTML viewer), large-file split/download, and crash
protection with a local error log instead of the app closing.

## 1.5.0
Settings simplified to exactly what آرام has: Azure endpoint, API key, and the
prefilled model name DeepSeek-V4-Pro, plus optional GitHub token and skills.
Direct DeepSeek/OpenAI providers and model lists removed. Phone back button
returns from settings/computer/login to chat. Free no-key image generation only.
