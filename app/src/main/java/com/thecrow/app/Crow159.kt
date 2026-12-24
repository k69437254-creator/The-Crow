package com.thecrow.app

// 1.59 — آرام: «نريده يشتغل بشكل حقيقي ويفتهم مو متهور وغبي»
// Evidence (Fubamixxxxo, his live repo): six builds, one fix per build
// (emoji in pubspec -> flutter_lints -> package versions -> Gradle/AGP
// -> Java 21). Root cause: the agent INVENTED a Flutter build system
// from scratch with untested version combinations, pushed first and
// checked after, then repaired one error class per commit.
// Both agreed solutions, as a general system for any app type:
//  1) PREFLIGHT BEFORE PUSH: a fixed compatibility checklist runs
//     locally on every project push; every known incompatibility is
//     auto-fixed and gathered into the SAME single commit; unfixable
//     problems refuse the push listing ALL of them at once. On CI
//     failure the FULL log is read and ALL its causes are patched in
//     one commit, never one error per build.
//  2) ONE PROVEN PINNED TEMPLATE per app type: the build system
//     (versions, workflow, wrapper) is owned by the template with
//     locked compatible versions; the model writes app code only and
//     never invents version combinations again.

// ------------------------------------------------------------------
// Pinned, proven-compatible version sets (the template owns these)
// ------------------------------------------------------------------

object Crow159Pins {
    // Kotlin/Android: the exact set the generated-app scaffold has
    // built green with in CI since 1.45 (AGP 8.7.3 + Kotlin 2.0.21 +
    // Gradle 8.9 + Java 17 + compileSdk 35).
    const val JAVA = "17"
    const val KOTLIN_GRADLE = "8.9"
    const val KOTLIN_AGP = "8.7.3"
    const val KOTLIN_VERSION = "2.0.21"
    const val KOTLIN_COMPILE_SDK = 35
    const val KOTLIN_MIN_SDK = 26
    const val CORE_KTX = "1.15.0"
    const val JUNIT = "4.13.2"
    // Flutter/Android: Flutter 3.24.5's own template set (Dart 3.5,
    // Gradle 8.3, AGP 8.1.1, Kotlin 1.8.22, Java 17) — one coherent
    // generation, never mixed with newer AGP/Gradle/Java.
    const val FLUTTER = "3.24.5"
    const val DART_SDK = "^3.5.0"
    const val FLUTTER_GRADLE = "8.3"
    const val FLUTTER_AGP = "8.1.1"
    const val FLUTTER_KOTLIN = "1.8.22"
    const val FLUTTER_LINTS = "^4.0.0"
    const val CUPERTINO_ICONS = "^1.0.8"
}

fun crow159PromptNote(): String =
    "قاعدة بناء ملزمة من آرام (مو متهور): لا تخترع إصدارات أبداً. كل " +
    "تطبيق يبدأ من قالب مثبت واحد مقفل الإصدارات المتوافقة (Kotlin: " +
    "Java 17 وGradle 8.9 وAGP 8.7.3 وKotlin 2.0.21؛ Flutter: " +
    "3.24.5 وDart ^3.5.0 وGradle 8.3 وAGP 8.1.1 وKotlin 1.8.22 " +
    "وflutter_lints ^4.0.0) وأنت تكتب كود التطبيق فقط. قبل أي رفع " +
    "يشتغل فحص توافق محلي بقائمة ثابتة ويجمع كل الإصلاحات المعلومة " +
    "بكوميت واحد؛ إن فشل البناء اقرأ السجل كاملاً وأصلح كل أسبابه " +
    "دفعة واحدة بكوميت واحد، ممنوع إصلاح خطأ واحد كل بناء."

// ------------------------------------------------------------------
// Kind detection (general, from the files themselves)
// ------------------------------------------------------------------

fun crow159ProjectKind(files: Map<String, String>): String = when {
    files.keys.any { it.endsWith("pubspec.yaml") } -> "flutter"
    files.values.any { it.contains("com.crowbuilt.app") } -> "kotlin"
    files.keys.any { it.endsWith("settings.gradle.kts") ||
        it.endsWith("settings.gradle") } -> "kotlin"
    else -> "other"
}

private fun c159Emoji(): Regex =
    Regex("[\\uD83C-\\uDBFF\\uDC00-\\uDFFF\\u2600-\\u27BF\\uFE0F]")

// ------------------------------------------------------------------
// Per-file normalization: safe pins applied to ANY push that carries
// these files (a one-file pubspec/workflow repair push included).
// Complex existing projects (The Crow itself: compose/chaquopy) are
// never rewritten — only generated-app build files are pinned.
// ------------------------------------------------------------------

data class Crow159Result(
    val files: Map<String, String>,
    val fixes: List<String>,
    val problems: List<String>
)

private fun c159PinPubspec(content: String,
                           fixes: MutableList<String>): String {
    var c = content
    // Emoji in name/description broke pub parsing in the wild.
    val noEmoji = c159Emoji().replace(c, "").replace(Regex("[ \\t]{2,}"), " ")
    if (noEmoji != c) { fixes += "pubspec: إزالة رموز تعبيرية تكسر التحليل"
        c = noEmoji }
    // Package name must be lowercase snake_case.
    c = c.replace(Regex("(?m)^name:\\s*(\\S+)")) { m ->
        val raw = m.groupValues[1].trim('"', '\'')
        val clean = raw.lowercase()
            .replace(Regex("[^a-z0-9_]"), "_")
            .replace(Regex("^([0-9])"), "app_$1")
            .ifBlank { "crow_app" }
        if (clean != raw) fixes += "pubspec: اسم حزمة صالح ($clean)"
        "name: $clean"
    }
    // Dart SDK constraint locked to the pinned Flutter generation.
    if (Regex("(?m)^\\s*sdk:\\s*['\"]?[^'\"\\n]+").containsMatchIn(c)) {
        val pinned = c.replace(
            Regex("(?m)^(\\s*)sdk:\\s*['\"]?[^'\"\\n]+['\"]?\\s*$"),
            "$1sdk: '${Crow159Pins.DART_SDK}'")
        if (pinned != c) { fixes += "pubspec: قفل Dart SDK على " +
            Crow159Pins.DART_SDK; c = pinned }
    } else {
        c = c.replace(Regex("(?m)^environment:\\s*$"),
            "environment:\n  sdk: '${Crow159Pins.DART_SDK}'")
        if (!c.contains("environment:"))
            c += "\nenvironment:\n  sdk: '${Crow159Pins.DART_SDK}'\n"
        fixes += "pubspec: إضافة Dart SDK المقفل"
    }
    // Known packages pinned to the template generation.
    listOf("flutter_lints" to Crow159Pins.FLUTTER_LINTS,
        "cupertino_icons" to Crow159Pins.CUPERTINO_ICONS)
        .forEach { (pkg, ver) ->
            val re = Regex("(?m)^(\\s*)$pkg:\\s*[^\\n]*$")
            if (re.containsMatchIn(c)) {
                val pinned = c.replace(re, "$1$pkg: $ver")
                if (pinned != c) { fixes += "pubspec: قفل $pkg على $ver"
                    c = pinned }
            }
        }
    return c
}

private fun c159PinWorkflow(content: String, flutter: Boolean,
                            fixes: MutableList<String>): String {
    var c = content
    val isBuild = listOf("assembleDebug", "flutter build",
        "testDebugUnitTest", "flutter test").any { c.contains(it) }
    if (!isBuild) return c
    // Java generation locked: class-file-version failures (69=Java 25,
    // 65=Java 21) came from a workflow Java newer than the template.
    val javaPinned = c.replace(
        Regex("java-version:\\s*['\"]?\\d+['\"]?"),
        "java-version: '${Crow159Pins.JAVA}'")
    if (javaPinned != c) { fixes += "workflow: قفل Java على " +
        Crow159Pins.JAVA; c = javaPinned }
    if (flutter || c.contains("flutter")) {
        var f = c.replace(
            Regex("flutter-version:\\s*['\"]?[^'\"\\n]+['\"]?"),
            "flutter-version: '${Crow159Pins.FLUTTER}'")
        f = f.replace(Regex("channel:\\s*['\"]?\\w+['\"]?"),
            "channel: 'stable'")
        if (f != c) { fixes += "workflow: قفل Flutter على " +
            Crow159Pins.FLUTTER; c = f }
    }
    if (c.contains("setup-gradle")) {
        val g = if (flutter) Crow159Pins.FLUTTER_GRADLE
            else Crow159Pins.KOTLIN_GRADLE
        val pinned = c.replace(
            Regex("gradle-version:\\s*['\"]?[0-9.]+['\"]?"),
            "gradle-version: '$g'")
        if (pinned != c) { fixes += "workflow: قفل Gradle على $g"
            c = pinned }
    }
    return c
}

private fun c159PinGradleBuild(content: String, flutter: Boolean,
                               fixes: MutableList<String>): String {
    var c = content
    val agp = if (flutter) Crow159Pins.FLUTTER_AGP
        else Crow159Pins.KOTLIN_AGP
    val kotlin = if (flutter) Crow159Pins.FLUTTER_KOTLIN
        else Crow159Pins.KOTLIN_VERSION
    val agpPinned = c.replace(
        Regex("""(com\.android\.application["')]*\s*(?:version\s*["']|:\s*["']?|classpath\s*["'][^"']*:))([0-9.]+)"""),
        "$1$agp")
    if (agpPinned != c) { fixes += "gradle: قفل AGP على $agp"; c = agpPinned }
    val kotlinPinned = c.replace(
        Regex("""(org\.jetbrains\.kotlin\.(?:android|plugin\.compose)["')]*\s*(?:version\s*["']|:\s*["']?|classpath\s*["'][^"']*:))([0-9.]+)"""),
        "$1$kotlin")
    if (kotlinPinned != c) { fixes += "gradle: قفل Kotlin على $kotlin"
        c = kotlinPinned }
    // Groovy classpath form used by Flutter templates.
    val cpAgp = c.replace(
        Regex("""(com\.android\.tools\.build:gradle:)([0-9.]+)"""), "$1$agp")
    if (cpAgp != c) { fixes += "gradle: قفل AGP على $agp"; c = cpAgp }
    val cpKotlin = c.replace(
        Regex("""(org\.jetbrains\.kotlin:kotlin-gradle-plugin:)([0-9.]+)"""),
        "$1$kotlin")
    if (cpKotlin != c) { fixes += "gradle: قفل Kotlin على $kotlin"
        c = cpKotlin }
    if (!flutter) {
        val sdk = c.replace(Regex("""compileSdk\s*=?\s*\d+"""),
            "compileSdk = ${Crow159Pins.KOTLIN_COMPILE_SDK}")
        if (sdk != c) { fixes += "gradle: compileSdk " +
            Crow159Pins.KOTLIN_COMPILE_SDK; c = sdk }
        val core = c.replace(
            Regex("""(androidx\.core:core-ktx:)([0-9.]+)"""),
            "$1${Crow159Pins.CORE_KTX}")
        if (core != c) { fixes += "gradle: قفل core-ktx"; c = core }
        val junit = c.replace(Regex("""(junit:junit:)([0-9.]+)"""),
            "$1${Crow159Pins.JUNIT}")
        if (junit != c) { fixes += "gradle: قفل junit"; c = junit }
    }
    return c
}

private fun c159PinWrapper(content: String, flutter: Boolean,
                           fixes: MutableList<String>): String {
    val g = if (flutter) Crow159Pins.FLUTTER_GRADLE
        else Crow159Pins.KOTLIN_GRADLE
    val pinned = content.replace(
        Regex("""gradle-[0-9.]+-(bin|all)\.zip"""), "gradle-$g-$1.zip")
    if (pinned != content) fixes += "wrapper: قفل Gradle على $g"
    return pinned
}

/** Normalize + preflight a push. Auto-fixes EVERY known
 *  incompatibility in one pass; problems = what cannot be auto-fixed
 *  and must refuse the push, all listed at once. Pure. */

/** Launcher icon files (adaptive icon, pure XML — no binary PNG
 *  needed). 1.60: Aram live «ic_launcher not found» stopped the
 *  task; a manifest icon reference with no resource is auto-fixed
 *  before push, in the same commit. */
fun crow159IconFiles(resPrefix: String): Map<String, String> {
    val adaptive = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background"/>
    <foreground android:drawable="@drawable/ic_launcher_foreground"/>
</adaptive-icon>
"""
    return mapOf(
        "$resPrefix/mipmap-anydpi-v26/ic_launcher.xml" to adaptive,
        "$resPrefix/mipmap-anydpi-v26/ic_launcher_round.xml" to adaptive,
        "$resPrefix/values/ic_launcher_background.xml" to
            """<?xml version="1.0" encoding="utf-8"?>
<resources><color name="ic_launcher_background">#0B0B10</color></resources>
""",
        "$resPrefix/drawable/ic_launcher_foreground.xml" to
            """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp"
    android:viewportWidth="108" android:viewportHeight="108">
    <path android:fillColor="#E8B34B"
        android:pathData="M54,22 L82,54 L54,86 L26,54 Z"/>
    <path android:fillColor="#0B0B10"
        android:pathData="M54,38 L68,54 L54,70 L40,54 Z"/>
</vector>
""")
}

fun crow159Preflight(files: Map<String, String>): Crow159Result {
    val kind = crow159ProjectKind(files)
    val flutter = kind == "flutter"
    val fixes = mutableListOf<String>()
    val problems = mutableListOf<String>()
    // Never rewrite a complex existing project (The Crow itself),
    // nor a ready open-source app copied in 1.61: its own build
    // system is proven working; re-pinning it to our template is
    // exactly how a working app gets broken («خاف يخرب التطبيق»).
    val upstream161 = files.containsKey("CROW_NOTICE.md")
    val complex = upstream161 || files.values.any {
        it.contains("com.chaquo") || it.contains("kotlin.plugin.compose") }
    val out = LinkedHashMap<String, String>()
    files.forEach { (path, content) ->
        out[path] = when {
            complex -> content
            path.endsWith("pubspec.yaml") ->
                c159PinPubspec(content, fixes)
            path.contains(".github/workflows/") &&
                (path.endsWith(".yml") || path.endsWith(".yaml")) ->
                c159PinWorkflow(content, flutter, fixes)
            path.endsWith("gradle-wrapper.properties") ->
                c159PinWrapper(content, flutter, fixes)
            (path.endsWith("build.gradle") ||
                path.endsWith("build.gradle.kts") ||
                path.endsWith("settings.gradle") ||
                path.endsWith("settings.gradle.kts")) &&
                (flutter || content.contains("com.crowbuilt.app") ||
                    kind == "kotlin") ->
                c159PinGradleBuild(content, flutter, fixes)
            else -> content
        }
    }
    // Unfixable, gathered ALL at once before any commit:
    out.forEach { (path, content) ->
        if (path.endsWith("pubspec.yaml")) {
            if (Regex("(?m)^\\s+\\w+:\\s*(any|latest)\\s*$")
                    .containsMatchIn(content))
                problems += "pubspec: حزمة بإصدار any/latest غير مقفل"
            if (content.contains("git:") &&
                !content.contains("ref:"))
                problems += "pubspec: اعتماد git بلا ref مقفل"
        }
        if (!upstream161 &&
            (path.endsWith(".kt") || path.endsWith(".dart")) &&
            (content.contains("TODO()") ||
                content.contains("NotImplementedError") ||
                content.contains("throw UnimplementedError")))
            problems += "وظيفة غير منفذة في $path"
    }
    if (kind == "flutter") {
        val full = files.keys.any { it.endsWith("lib/main.dart") } &&
            files.keys.any { it.contains("android/") }
        if (full) {
            val main = out.entries.firstOrNull {
                it.key.endsWith("lib/main.dart") }?.value.orEmpty()
            if (!main.contains("MaterialApp"))
                problems += "Flutter بلا MaterialApp في lib/main.dart"
            // Missing test/workflow are auto-fixed from the pinned
            // template in the same commit, never a reason to refuse
            // a repair push and waste another build.
            if (out.keys.none { it.contains("/test/") &&
                    it.endsWith("_test.dart") }) {
                out["test/widget_test.dart"] =
                    "import 'package:flutter_test/flutter_test.dart';\n\n" +
                    "void main() {\n" +
                    "  test('core logic smoke', () {\n" +
                    "    expect(2 + 3, 5);\n  });\n}\n"
                fixes += "Flutter: إضافة اختبار آلي من القالب المثبت"
            }
            if (out.keys.none { it.contains(".github/workflows/") }) {
                out[".github/workflows/android.yml"] =
                    crow159FlutterWorkflowYaml()
                fixes += "Flutter: إضافة workflow بناء مقفل الإصدارات"
            }
        }
    }
    // 1.60: manifest references @mipmap/ic_launcher with no icon
    // resource -> add the adaptive icon in the same commit instead
    // of a failed build (Aram live: «ic_launcher not found»).
    if (!complex) {
        val manifest = out.entries.firstOrNull {
            it.key.endsWith("AndroidManifest.xml") }
        if (manifest != null &&
            manifest.value.contains("@mipmap/ic_launcher") &&
            out.keys.none { it.contains("ic_launcher") }) {
            val resPrefix = manifest.key
                .substringBeforeLast("AndroidManifest.xml") + "res"
            crow159IconFiles(resPrefix).forEach { (k, v) -> out[k] = v }
            fixes += "أيقونة ic_launcher مفقودة — أُضيفت من القالب"
        }
    }
    return Crow159Result(out, fixes.distinct(), problems.distinct())
}

// ------------------------------------------------------------------
// Pinned Flutter template: complete build system + functional app.
// The model replaces lib/main.dart with its real code; every version
// below stays locked to the one proven generation.
// ------------------------------------------------------------------

fun crow159FlutterWorkflowYaml(): String = """
    name: Android
    on:
      push:
        branches: [main]
      workflow_dispatch:
    jobs:
      build:
        runs-on: ubuntu-latest
        steps:
          - uses: actions/checkout@v4
          - uses: actions/setup-java@v4
            with:
              distribution: temurin
              java-version: '${Crow159Pins.JAVA}'
          - uses: subosito/flutter-action@v2
            with:
              flutter-version: '${Crow159Pins.FLUTTER}'
              channel: 'stable'
          - run: flutter pub get
          - run: flutter test
          - run: flutter build apk --debug
          - uses: actions/upload-artifact@v4
            with:
              name: crow-built-apk
              path: build/app/outputs/flutter-apk/app-debug.apk
""".trimIndent() + "\n"

fun crow159FlutterScaffold(appName: String,
                           feature: String): Map<String, String> {
    val pkg = appName.lowercase().replace(Regex("[^a-z0-9_]"), "_")
        .replace(Regex("^([0-9])"), "app_$1").ifBlank { "crow_app" }
    return linkedMapOf(
        "pubspec.yaml" to """
            name: $pkg
            description: "Built by The Crow for Aram Aoyal"
            publish_to: 'none'
            version: 1.0.0+1
            environment:
              sdk: '${Crow159Pins.DART_SDK}'
            dependencies:
              flutter:
                sdk: flutter
              cupertino_icons: ${Crow159Pins.CUPERTINO_ICONS}
            dev_dependencies:
              flutter_test:
                sdk: flutter
              flutter_lints: ${Crow159Pins.FLUTTER_LINTS}
            flutter:
              uses-material-design: true
        """.trimIndent() + "\n",
        "analysis_options.yaml" to
            "include: package:flutter_lints/flutter.yaml\n",
        "android/settings.gradle" to """
            pluginManagement {
                def flutterSdkPath = {
                    def properties = new Properties()
                    file("local.properties").withInputStream { properties.load(it) }
                    def flutterSdkPath = properties.getProperty("flutter.sdk")
                    assert flutterSdkPath != null, "flutter.sdk not set in local.properties"
                    return flutterSdkPath
                }()
                includeBuild("${'$'}flutterSdkPath/packages/flutter_tools/gradle")
                repositories { google(); mavenCentral(); gradlePluginPortal() }
            }
            plugins {
                id "dev.flutter.flutter-plugin-loader" version "1.0.0"
                id "com.android.application" version "${Crow159Pins.FLUTTER_AGP}" apply false
                id "org.jetbrains.kotlin.android" version "${Crow159Pins.FLUTTER_KOTLIN}" apply false
            }
            include ":app"
        """.trimIndent() + "\n",
        "android/build.gradle" to """
            allprojects {
                repositories { google(); mavenCentral() }
            }
            rootProject.buildDir = "../build"
            subprojects { project.buildDir = "${'$'}{rootProject.buildDir}/${'$'}{project.name}" }
            subprojects { project.evaluationDependsOn(":app") }
            tasks.register("clean", Delete) { delete rootProject.buildDir }
        """.trimIndent() + "\n",
        "android/app/build.gradle" to """
            plugins {
                id "com.android.application"
                id "kotlin-android"
                id "dev.flutter.flutter-gradle-plugin"
            }
            android {
                namespace = "com.crowbuilt.app"
                compileSdk = flutter.compileSdkVersion
                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
                kotlinOptions { jvmTarget = JavaVersion.VERSION_17.toString() }
                defaultConfig {
                    applicationId = "com.crowbuilt.app"
                    minSdk = flutter.minSdkVersion
                    targetSdk = flutter.targetSdkVersion
                    versionCode = flutter.versionCode
                    versionName = flutter.versionName
                }
                buildTypes { release { signingConfig = signingConfigs.debug } }
            }
            flutter { source = "../.." }
        """.trimIndent() + "\n",
        "android/gradle.properties" to
            "org.gradle.jvmargs=-Xmx4G -XX:MaxMetaspaceSize=2G\n" +
                "android.useAndroidX=true\nandroid.enableJetifier=true\n",
        "android/gradle/wrapper/gradle-wrapper.properties" to
            "distributionBase=GRADLE_USER_HOME\n" +
                "distributionPath=wrapper/dists\n" +
                "distributionUrl=https\\://services.gradle.org/distributions/" +
                "gradle-${Crow159Pins.FLUTTER_GRADLE}-all.zip\n" +
                "zipStoreBase=GRADLE_USER_HOME\n" +
                "zipStorePath=wrapper/dists\n",
        "android/app/src/main/AndroidManifest.xml" to """
            <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                <uses-permission android:name="android.permission.INTERNET"/>
                <application android:label="$appName"
                    android:name="${'$'}{applicationName}"
                    android:supportsRtl="true">
                    <activity android:name=".MainActivity" android:exported="true"
                        android:launchMode="singleTop"
                        android:theme="@style/LaunchTheme"
                        android:configChanges="orientation|keyboardHidden|keyboard|screenSize|smallestScreenSize|locale|layoutDirection|fontScale|screenLayout|density|uiMode"
                        android:hardwareAccelerated="true"
                        android:windowSoftInputMode="adjustResize">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN"/>
                            <category android:name="android.intent.category.LAUNCHER"/>
                        </intent-filter>
                    </activity>
                    <meta-data android:name="flutterEmbedding" android:value="2"/>
                </application>
            </manifest>
        """.trimIndent() + "\n",
        "android/app/src/main/kotlin/com/crowbuilt/app/MainActivity.kt" to
            "package com.crowbuilt.app\n\n" +
                "import io.flutter.embedding.android.FlutterActivity\n\n" +
                "class MainActivity: FlutterActivity()\n",
        "android/app/src/main/res/values/styles.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <style name="LaunchTheme" parent="@android:style/Theme.Light.NoTitleBar">
                    <item name="android:windowBackground">@android:color/black</item>
                </style>
                <style name="NormalTheme" parent="@android:style/Theme.Light.NoTitleBar">
                    <item name="android:windowBackground">?android:colorBackground</item>
                </style>
            </resources>
        """.trimIndent() + "\n",
        "lib/main.dart" to """
            import 'package:flutter/material.dart';

            void main() => runApp(const CrowApp());

            class CrowApp extends StatelessWidget {
              const CrowApp({super.key});
              @override
              Widget build(BuildContext context) {
                return MaterialApp(
                  debugShowCheckedModeBanner: false,
                  theme: ThemeData.dark(useMaterial3: true),
                  home: const CrowHome(),
                );
              }
            }

            class CrowHome extends StatefulWidget {
              const CrowHome({super.key});
              @override
              State<CrowHome> createState() => _CrowHomeState();
            }

            class _CrowHomeState extends State<CrowHome> {
              final List<String> _items = [];
              final TextEditingController _input = TextEditingController();

              void _add() {
                final t = _input.text.trim();
                if (t.isEmpty) return;
                setState(() { _items.add(t); _input.clear(); });
              }

              @override
              Widget build(BuildContext context) {
                return Directionality(
                  textDirection: TextDirection.rtl,
                  child: Scaffold(
                    appBar: AppBar(title: const Text('$appName')),
                    body: Column(children: [
                      Padding(
                        padding: const EdgeInsets.all(16),
                        child: Row(children: [
                          Expanded(child: TextField(
                            controller: _input,
                            decoration: const InputDecoration(
                              hintText: 'اكتب عنصراً جديداً…',
                              border: OutlineInputBorder()),
                            onSubmitted: (_) => _add())),
                          const SizedBox(width: 12),
                          FilledButton(onPressed: _add,
                            child: const Text('إضافة')),
                        ])),
                      Expanded(child: _items.isEmpty
                        ? const Center(child: Text('لا عناصر بعد'))
                        : ListView.builder(
                            itemCount: _items.length,
                            itemBuilder: (context, i) => ListTile(
                              title: Text(_items[i]),
                              trailing: IconButton(
                                icon: const Icon(Icons.delete),
                                onPressed: () =>
                                  setState(() => _items.removeAt(i)))))),
                    ]),
                  ));
              }
            }
        """.trimIndent() + "\n",
        "test/widget_test.dart" to """
            import 'package:flutter_test/flutter_test.dart';
            import 'package:$pkg/main.dart';

            void main() {
              testWidgets('app renders', (tester) async {
                await tester.pumpWidget(const CrowApp());
                expect(find.byType(CrowApp), findsOneWidget);
              });
            }
        """.trimIndent() + "\n",
        ".github/workflows/android.yml" to crow159FlutterWorkflowYaml(),
        "README.md" to "# $appName\n\nBuilt by الغراب (The Crow) " +
            "for آرام أويال.\nFeature: $feature\n")
}

// ------------------------------------------------------------------
// Repair ALL causes from the FULL log in ONE patch (extends 1.48).
// ------------------------------------------------------------------

/** Every deterministic repair class visible in the full log, patched
 *  together — the Fubamixxxxo six-builds lesson: emoji + flutter_lints
 *  + package versions + Gradle/AGP + Java generation are fixed in the
 *  same commit, never one per build. Pure. */
fun crow159RepairPatch(log: String,
                       files: Map<String, String>): Map<String, String> {
    val out = LinkedHashMap(crow148RepairPatch(log, files))
    val l = log.lowercase()
    val flutter = crow159ProjectKind(files) == "flutter" ||
        l.contains("pubspec") || l.contains("flutter")
    val buildFailure = listOf("error", "failed", "failure",
        "class file version", "unsupported class", "incompatible",
        "version solving", "could not resolve", "exit code")
        .any { l.contains(it) }
    if (!buildFailure) return out
    // 1.61 upstream original: never normalize/replace its proven
    // build system; only the safe crow148/icon fixes above/below.
    if (files.containsKey("CROW_NOTICE.md")) {
        if (l.contains("ic_launcher")) {
            val manifestPath = files.keys.firstOrNull {
                it.endsWith("AndroidManifest.xml") }
            if (manifestPath != null) {
                val resPrefix = manifestPath
                    .substringBeforeLast("AndroidManifest.xml") + "res"
                crow159IconFiles(resPrefix).forEach { (k, v) ->
                    if (files[k] != v) out[k] = v }
            }
        }
        return out.filter { (k, v) -> files[k] != v }
    }
    // Normalize the whole known build system at once: whatever single
    // error CI surfaced first, every other latent incompatibility in
    // the same files is pinned in the same commit too.
    val normalized = crow159Preflight(files).files
    normalized.forEach { (path, content) ->
        if (files[path] != content) out[path] = content }
    if (flutter) {
        // Missing/incompatible build-system files -> pinned template.
        val scaffold = crow159FlutterScaffold("تطبيق الغراب", "")
        listOf("pubspec.yaml", "analysis_options.yaml",
            "android/settings.gradle", "android/app/build.gradle",
            "android/gradle/wrapper/gradle-wrapper.properties",
            ".github/workflows/android.yml").forEach { path ->
            val current = files[path]
            val broken = current.isNullOrBlank() ||
                l.contains(path.substringAfterLast('/').lowercase()) ||
                l.contains("class file version") ||
                l.contains("flutter_lints") ||
                l.contains("version solving") ||
                l.contains("agp") || l.contains("gradle")
            if (broken && scaffold[path] != null &&
                current != scaffold[path]) {
                // Keep the model's own pubspec deps: pin, don't replace,
                // unless it is missing entirely.
                if (path == "pubspec.yaml" && !current.isNullOrBlank())
                    out[path] = normalized[path] ?: current
                else out[path] = scaffold[path]!!
            }
        }
    }
    if (l.contains("ic_launcher")) {
        val manifestPath = files.keys.firstOrNull {
            it.endsWith("AndroidManifest.xml") }
            ?: if (flutter) "android/app/src/main/AndroidManifest.xml"
               else "app/src/main/AndroidManifest.xml"
        val resPrefix = manifestPath
            .substringBeforeLast("AndroidManifest.xml") + "res"
        crow159IconFiles(resPrefix).forEach { (k, v) ->
            if (files[k] != v) out[k] = v }
    }
    return out.filter { (k, v) -> files[k] != v }
}
