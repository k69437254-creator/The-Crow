plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.chaquo.python")
}
val crowLinuxOut = layout.buildDirectory.dir("crow-linux").get().asFile
val crowLinuxJni = File(crowLinuxOut, "jniLibs")
val crowLinuxAssets = File(crowLinuxOut, "assets")

android {
    namespace = "com.thecrow.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.thecrow.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 155
        versionName = "1.99.40"
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
    }
    androidResources { noCompress += listOf("gz", "tar") }
    sourceSets { getByName("main") {
        jniLibs.srcDir(crowLinuxJni)
        assets.srcDir(crowLinuxAssets)
    } }
    // Release signing: credentials come only from environment variables
    // (locally or GitHub Actions secrets), never from the repository.
    // Without them the release build stays unsigned instead of failing,
    // so CI debug builds and unsigned checks keep working.
    val crowKeystore = System.getenv("CROW_KEYSTORE_PATH")
    signingConfigs {
        create("release") {
            if (!crowKeystore.isNullOrBlank()) {
                storeFile = file(crowKeystore)
                storePassword = System.getenv("CROW_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("CROW_KEY_ALIAS") ?: "the-crow"
                keyPassword = System.getenv("CROW_KEY_PASSWORD")
                    ?: System.getenv("CROW_KEYSTORE_PASSWORD")
            }
        }
    }
    buildTypes { getByName("release") {
        isMinifyEnabled = false
        if (!crowKeystore.isNullOrBlank()) {
            signingConfig = signingConfigs.getByName("release")
        }
    } }
    buildFeatures { compose = true }
    // 1.99.33: the signed release must never die in
    // lintVitalAnalyzeRelease resolving lint's own extra
    // dependencies (live failure: Maven Central 429 on
    // groovy-3.0.21.pom, Release Signed #258). Compile and
    // unit tests still gate every build; lint vital does not.
    lint { checkReleaseBuilds = false }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    packaging { jniLibs { useLegacyPackaging = true }
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1,DEPENDENCIES,LICENSE,LICENSE.txt,NOTICE,NOTICE.txt}"; pickFirsts += "/META-INF/INDEX.LIST" } }
}
chaquopy {
    defaultConfig {
        version = "3.12"
        buildPython("python3.12")
    }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.mlkit:image-labeling:17.0.9")
    implementation("com.eclipsesource.j2v8:j2v8:6.3.4")
    implementation("org.luaj:luaj-jse:3.0.1")
    implementation("org.apache-extras.beanshell:bsh:2.0b6")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("io.github.tim06:openvpn:1.1.3")
    implementation("info.guardianproject:tor-android:0.4.9.5")
    implementation("androidx.webkit:webkit:1.12.1")
    // 1.62: bundled OPEN emoji font (Noto Color Emoji) for a glossy
    // iPhone-like look on every phone. Apple emoji artwork is
    // copyrighted and is never copied into the app.
    implementation("androidx.emoji2:emoji2-bundled:1.4.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}

// Surface unit-test failures as CI annotations (logs need admin rights).
val printTestFailures by tasks.registering {
    doLast {
        val dir = layout.buildDirectory.dir("test-results").get().asFile
        dir.walkTopDown().filter { it.name.startsWith("TEST-") && it.extension == "xml" }
            .forEach { f ->
                val text = f.readText()
                Regex("(?s)<failure[^>]*message=\"([^\"]*)\"[^>]*>(.*?)</failure>")
                    .findAll(text).forEach { m ->
                        val msg = (m.groupValues[1] + " " + m.groupValues[2])
                            .replace(Regex("<[^>]+>"), " ")
                            .replace("%", "%25").replace("\n", "%0A").replace("\r", "")
                            .take(1500)
                        println("::error title=Unit test failure::" + msg)
                    }
            }
    }
}
tasks.withType<Test>().configureEach { finalizedBy(printTestFailures) }

gradle.buildFinished {
    failure?.let { f ->
        val chain = generateSequence(f) { it.cause }.take(6)
            .joinToString(" <- ") { (it.message ?: it.javaClass.simpleName) }
            .replace("%", "%25").replace("\n", "%0A").replace("\r", "").take(3000)
        println("::error title=Build failure::" + chain)
        val daemonLogs = File(gradle?.gradleUserHomeDir ?: File(System.getProperty("user.home"), ".gradle"), "daemon")
            .walkTopDown().filter { it.isFile && it.name.endsWith(".out.log") }
            .sortedByDescending { it.lastModified() }.take(2)
        daemonLogs.forEach { file ->
            file.readLines().takeLast(400)
                .filter { it.contains("error:") || it.contains("e: file") ||
                    it.contains("Exception") || it.contains("Caused by") ||
                    it.contains("OutOfMemory") }
                .takeLast(25).forEach { line ->
                    println("::error title=Kotlin daemon::" + line
                        .replace("%", "%25").replace("\r", "").take(1800))
                }
        }
        layout.buildDirectory.get().asFile.walkTopDown()
            .filter { it.isFile && it.length() in 1..2_000_000 &&
                (it.extension == "log" || it.extension == "txt") }
            .forEach { file ->
                file.readLines().filter { it.contains("error:") || it.contains("e: file") || it.contains("Internal compiler error") || it.contains("OutOfMemory") }.take(20).forEach { line ->
                    println("::error title=Kotlin compile::" + line
                        .replace("%", "%25").replace("\r", "").take(2000))
                }
            }
    }
}

// ---- Crow Linux: Alpine userspace + proot (fake root), fetched at build
// time from official sources with pinned SHA-256 (tools/fetch_crow_linux.py),
// so the repo stays text-only and every APK carries the exact verified
// binaries. proot and its loader ship as jniLibs (the only executable
// location on modern targetSdk); Alpine minirootfs ships as an asset.
val fetchCrowLinux by tasks.registering(Exec::class) {
    description = "Fetch verified proot + Alpine Linux for the Crow computer"
    inputs.file(rootProject.file("tools/fetch_crow_linux.py"))
    outputs.dir(crowLinuxOut)
    commandLine("python3",
        rootProject.file("tools/fetch_crow_linux.py").absolutePath,
        crowLinuxOut.absolutePath)
}
tasks.named("preBuild") { dependsOn(fetchCrowLinux) }

configurations.all {
    resolutionStrategy {
        force("org.jetbrains.kotlin:kotlin-stdlib:2.1.0")
        force("org.jetbrains.kotlin:kotlin-stdlib-jdk7:2.1.0")
        force("org.jetbrains.kotlin:kotlin-stdlib-jdk8:2.1.0")
    }
}
