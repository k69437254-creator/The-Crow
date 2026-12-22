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
        versionCode = 28
        versionName = "1.24.0"
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
    }
    sourceSets { getByName("main") {
        jniLibs.srcDir(crowLinuxJni)
        assets.srcDir(crowLinuxAssets)
    } }
    buildTypes { getByName("release") { isMinifyEnabled = false } }
    buildFeatures { compose = true }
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
    implementation("org.mozilla:rhino:1.8.0")
    implementation("org.luaj:luaj-jse:3.0.1")
    implementation("org.apache-extras.beanshell:bsh:2.0b6")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("io.github.tim06:openvpn:1.1.3")
    implementation("info.guardianproject:tor-android:0.4.9.18.1")
    implementation("androidx.webkit:webkit:1.12.1")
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
        layout.buildDirectory.get().asFile.walkTopDown()
            .filter { it.isFile && it.length() in 1..2_000_000 &&
                (it.extension == "log" || it.extension == "txt") }
            .forEach { file ->
                file.readLines().filter { it.contains("error:") }.take(20).forEach { line ->
                    println("::error title=Kotlin compile::" + line
                        .replace("%", "%25").replace("\r", "").take(2000))
                }
            }
    }
}

// ---- Crow Linux: Alpine userspace + proot (fake root), fetched at build
// time from official sources with pinned SHA-256, so the repo stays
// text-only and every APK carries the exact verified binaries. proot and
// its loader ship as jniLibs (the only executable location on modern
// targetSdk); Alpine minirootfs ships as an asset and installs on first use.

val fetchCrowLinux by tasks.registering {
    description = "Fetch verified proot + Alpine Linux for the Crow computer"
    outputs.dir(crowLinuxOut)
    doLast {
        // url to sha256, pinned 2026-12-22 from the official indexes.
        val termux = "https://packages.termux.dev/apt/termux-main/"
        val alpine = "https://dl-cdn.alpinelinux.org/alpine/v3.25/releases/"
        class Pkg(val abi: String, val arch: String,
                       val debs: List<Pair<String, String>>,
                       val rootfs: Pair<String, String>)
        val pkgs = listOf(
            Pkg("arm64-v8a", "aarch64", listOf(
                "pool/main/p/proot/proot_5.1.107.105_aarch64.deb" to
                    "da329490a50b9708d3be17357013cb3cd1c20b84c1849b51d437cb19ea2b1439",
                "pool/main/libt/libtalloc/libtalloc_2.6.0_aarch64.deb" to
                    "9e1a28ccd53d96cf3f45ee51275f006f642cada4ee551dc38a1a96d4978d753d",
                "pool/main/liba/libandroid-shmem/libandroid-shmem_0.7_aarch64.deb" to
                    "0da3a24d558b93c92bcf8d611e0826a99ff96e396b148e6cdf33b47c47c57ff6"),
                "aarch64/alpine-minirootfs-3.25.1-aarch64.tar.gz" to
                    "ec3045bc27d4fdb0a6f4405f7f8a71058477832225c03f853f062e949d442964"),
            Pkg("x86_64", "x86_64", listOf(
                "pool/main/p/proot/proot_5.1.107.105_x86_64.deb" to
                    "34ffe5451db21351365202c4932b0713d668628c34aad4a04046fe2dacc9e388",
                "pool/main/libt/libtalloc/libtalloc_2.6.0_x86_64.deb" to
                    "55769ac31bb6ff4ac4ef3df9e12d4d78a48ac788047d3b45581bdcf577c93fff",
                "pool/main/liba/libandroid-shmem/libandroid-shmem_0.7_x86_64.deb" to
                    "ffa9e4c87467b158b148d0ff92dda796aa038276c2075af3269cdcdb06f25797"),
                "x86_64/alpine-minirootfs-3.25.1-x86_64.tar.gz" to
                    "b1382140c8e6c1b83d2aa7a1e2f1ea96d049110e9e75f79ea64af63ec0fa5a53"))
        fun sha256(f: File): String {
            val md = java.security.MessageDigest.getInstance("SHA-256")
            f.inputStream().use { ins ->
                val buf = ByteArray(64 * 1024)
                while (true) { val n = ins.read(buf); if (n < 0) break
                    md.update(buf, 0, n) }
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }
        fun download(url: String, sha: String, dest: File) {
            dest.parentFile.mkdirs()
            if (dest.isFile && sha256(dest) == sha) return
            println("CrowLinux: downloading $url")
            java.net.URL(url).openStream().use { ins ->
                dest.outputStream().use { ins.copyTo(it) } }
            val got = sha256(dest)
            check(got == sha) {
                "CrowLinux SHA-256 mismatch for $url: $got != $sha" }
        }
        fun run(vararg cmd: String, dir: File) {
            val p = ProcessBuilder(*cmd).directory(dir)
                .redirectErrorStream(true).start()
            val out = p.inputStream.readBytes().decodeToString()
            check(p.waitFor() == 0) {
                "CrowLinux command failed: ${cmd.joinToString(" ")}\n$out" }
        }
        // Android jniLibs must be named lib*.so; proot links libtalloc.so.2,
        // so rename the DT_NEEDED/SONAME string in place (same length).
        fun patchTalloc(f: File) {
            val bytes = f.readBytes()
            val from = "libtalloc.so.2".toByteArray()
            val to = "libtalloc.so\u0000\u0000".toByteArray()
            var i = 0
            while (i <= bytes.size - from.size) {
                if (from.indices.all { bytes[i + it] == from[it] }) {
                    to.copyInto(bytes, i); i += from.size
                } else i++
            }
            f.writeBytes(bytes)
        }
        val cache = File(crowLinuxOut, "cache").apply { mkdirs() }
        for (pkg in pkgs) {
            val jniDir = File(crowLinuxJni, pkg.abi).apply { mkdirs() }
            val work = File(cache, pkg.arch).apply { mkdirs() }
            val root = File(work, "root")
            if (root.exists()) root.deleteRecursively()
            root.mkdirs()
            for ((path, sha) in pkg.debs) {
                val deb = File(cache, path.substringAfterLast('/'))
                download(termux + path, sha, deb)
                val debDir = File(work, deb.nameWithoutExtension)
                    .apply { mkdirs() }
                run("ar", "x", deb.absolutePath, dir = debDir)
                val data = debDir.listFiles()
                    ?.firstOrNull { it.name.startsWith("data.tar") }
                    ?: error("CrowLinux: no data.tar in ${deb.name}")
                run("tar", "-xf", data.absolutePath, "-C",
                    root.absolutePath, dir = work)
            }
            val usr = File(root, "data/data/com.termux/files/usr")
            val copies = listOf(
                File(usr, "bin/proot") to File(jniDir, "libproot.so"),
                File(usr, "libexec/proot/loader") to
                    File(jniDir, "libprootloader.so"),
                File(usr, "lib/libtalloc.so.2.6.0") to
                    File(jniDir, "libtalloc.so"),
                File(usr, "lib/libandroid-shmem.so") to
                    File(jniDir, "libandroid-shmem.so"))
            for ((src, dst) in copies) {
                check(src.isFile && src.length() > 5_000) {
                    "CrowLinux: missing/short ${src.path}" }
                src.copyTo(dst, overwrite = true)
            }
            patchTalloc(File(jniDir, "libproot.so"))
            patchTalloc(File(jniDir, "libtalloc.so"))
            val (rootfsPath, rootfsSha) = pkg.rootfs
            download(alpine + rootfsPath, rootfsSha,
                File(crowLinuxAssets, "alpine-${pkg.arch}.tar.gz"))
            println("CrowLinux: ${pkg.abi} proot+Alpine ready")
        }
    }
}
tasks.named("preBuild") { dependsOn(fetchCrowLinux) }
