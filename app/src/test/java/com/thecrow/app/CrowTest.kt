package com.thecrow.app

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

class CrowTest {
    @Test fun stripHtmlRemovesScriptsAndTags() {
        assertEquals("Hello world", stripHtml("<script>x()</script><p>Hello <b>world</b></p>"))
    }
    @Test fun privateHostsBlocked() {
        assertTrue(isPrivateHost("localhost"))
        assertTrue(isPrivateHost("127.0.0.1"))
        assertTrue(isPrivateHost("192.168.1.1"))
    }
    @Test fun computerWorkspaceRoundTripAndTraversalGuard() {
        val root = Files.createTempDirectory("crow").toFile()
        val c = Computer(root)
        assertTrue(c.write("workspace/a.txt", "غراب").contains("كُتب"))
        assertEquals("غراب", c.read("workspace/a.txt"))
        assertTrue(c.list("workspace").contains("a.txt"))
        try { c.read("../escape.txt"); fail("traversal must throw") } catch (e: Exception) { /* expected */ }
        assertTrue(c.delete("workspace/a.txt").contains("حُذف"))
    }
    @Test fun sensitiveToolsNeedApproval() {
        assertTrue("github_put_file" in SENSITIVE_TOOLS)
        assertTrue("terminal" in SENSITIVE_TOOLS)
        assertFalse("web_search" in SENSITIVE_TOOLS)
    }
    @Test fun welcomeIsExact() {
        assertEquals("أهلًا سيدي أنا الغراب من تطوير آرام أويال أنا وكيل ذكاء اصطناعي متطور جدًا، صُمِمَت للمهمات الحساسة والكبيرة، يمكنك ربطي بحسابك على Github من خلال الاعدادات، كذلك قم بربط Api key الخاص بنموذجك العقل الذي سأعمل من خلاله لتلبية رغباتك.", CROW_WELCOME)
    }
    @Test fun mediaIntentDetectsCreation() {
        assertEquals("image", mediaIntent("اصنع لي صورة غراب دامي")?.first)
        assertEquals("video", mediaIntent("سوّي فيديو عن القمر الأحمر")?.first)
        assertEquals("audio", mediaIntent("اقرأ بصوت: أنا الغراب")?.first)
        assertEquals("file", mediaIntent("أنشئ ملف تقرير")?.first)
        assertNull(mediaIntent("هلا شلونك"))
        assertNull(mediaIntent("ما هذه الصورة؟"))
        assertNull(mediaIntent("ملفات"))
    }
    @Test fun extractUrlFindsLink() {
        assertEquals("https://example.com/a?b=1", extractUrl("شوف https://example.com/a?b=1 وحلله"))
        assertNull(extractUrl("لا رابط هنا"))
    }
    @Test fun noKeyReplyNeverThrows() {
        assertTrue(localReplyFor("هلا")!!.contains("الإعدادات"))
        assertNull(localReplyFor("ابحث عن الغربان"))
    }
    @Test fun skillsMatchAndPrompt() {
        val skills = defaultSkills()
        assertTrue(skills.size >= 5)
        assertTrue(matchSkills(skills, "اصنع لي صورة غراب").any { it.id == "media-creation" })
        assertTrue(skillsPrompt(skills, "ابحث عن خبر حديث").contains("بحث عميق"))
        val off = skills.map { if (it.id == "media-creation") it.copy(enabled = false) else it }
        assertFalse(matchSkills(off, "اصنع لي صورة غراب").any { it.id == "media-creation" })
    }
    @Test fun skillInstallParsing() {
        assertTrue(isSkillInstallRequest("ثبّت هذه المهارة https://github.com/a/b"))
        assertFalse(isSkillInstallRequest("شوف https://github.com/a/b"))
        val ref = parseGithubUrl("https://github.com/owner/repo/blob/main/skills/x/SKILL.md")
        assertEquals("owner", ref?.owner); assertEquals("skills/x/SKILL.md", ref?.path)
        val (name, desc, ins) = parseSkillMarkdown(
            "---\nname: My Skill\ndescription: Does things\n---\n# My Skill\nFollow these steps.", "repo")
        assertEquals("My Skill", name); assertEquals("Does things", desc)
        assertTrue(ins.contains("Follow these steps"))
    }
    @Test fun freeImageUrlIsNoKeyPollinations() {
        val u = freeImageUrl("black crow & red moon", 42)
        assertTrue(u.startsWith("https://image.pollinations.ai/prompt/black%20crow"))
        assertTrue(u.contains("width=768")); assertTrue(u.contains("seed=42"))
        assertFalse(u.contains("key")); assertFalse(u.contains(" "))
    }
    @Test fun proToolsHashEncodeJwt() {
        assertTrue(hashText("abc").contains(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"))
        assertEquals("غراب", encodeDecode("base64_decode", encodeDecode("base64_encode", "غراب")))
        assertEquals("abc", encodeDecode("hex_decode", encodeDecode("hex_encode", "abc")))
        assertEquals("hello", encodeDecode("rot13", encodeDecode("rot13", "hello")))
        val jwt = encodeDecode("base64_encode", "{\"alg\":\"none\"}")
            .replace("=", "") + "." +
            encodeDecode("base64_encode", "{\"sub\":\"aram\"}").replace("=", "") + ".sig"
        assertTrue(encodeDecode("jwt_decode", jwt).contains("aram"))
    }
    @Test fun proToolsAnalyzeElfAndApk() {
        val elf = ByteArray(64); elf[0] = 0x7F; elf[1] = 'E'.code.toByte()
        elf[2] = 'L'.code.toByte(); elf[3] = 'F'.code.toByte(); elf[4] = 2; elf[5] = 1
        elf[18] = 0xB7.toByte()
        "hello-crow-string".toByteArray().copyInto(elf, 32)
        val elfReport = analyzeBytes("libx.so", elf)
        assertTrue(elfReport.contains("ELF")); assertTrue(elfReport.contains("AArch64"))
        assertTrue(elfReport.contains("hello-crow-string"))
        val baos = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(baos).use { zip ->
            zip.putNextEntry(java.util.zip.ZipEntry("AndroidManifest.xml")); zip.write(byteArrayOf(1,2,3)); zip.closeEntry()
            zip.putNextEntry(java.util.zip.ZipEntry("classes.dex")); zip.write(byteArrayOf(4,5)); zip.closeEntry()
            zip.putNextEntry(java.util.zip.ZipEntry("lib/arm64-v8a/libx.so")); zip.write(elf); zip.closeEntry()
        }
        val apkReport = analyzeBytes("app.apk", baos.toByteArray())
        assertTrue(apkReport.contains("APK")); assertTrue(apkReport.contains("DEX: 1"))
        assertTrue(entropyOf(ByteArray(256) { it.toByte() }) > 7.9)
    }
    @Test fun proToolsRegexJsonSecret() {
        assertTrue(regexTest("\\d+", "a12 b345").contains("345"))
        assertTrue(jsonTool("validate", "{\"a\":1}").contains("صالح"))
        assertTrue(jsonTool("format", "{\"a\":1}").contains("\"a\""))
        assertTrue(jsonTool("validate", "{bad").contains("غير صالح"))
        assertEquals(20, generateSecret("password", 20).length)
        assertEquals(36, generateSecret("uuid", 0).length)
        assertTrue(PRO_SERVICES_LIST.contains("هندسة عكسية"))
    }
    @Test fun crashLogFormat() {
        val text = formatCrash("main", IllegalStateException("boom"), 0L)
        assertTrue(text.contains("IllegalStateException")); assertTrue(text.contains("boom"))
    }
    @Test fun newDefaultSkillsPresent() {
        val ids = defaultSkills().map { it.id }
        assertTrue("code-engineering" in ids)
        assertTrue("reverse-engineering" in ids)
        assertTrue("cybersecurity" in ids)
    }
    @Test fun mesh3dObjAndViewer() {
        val crow = generateMesh("غراب دامي")
        assertTrue(crow.vertices.size > 500); assertTrue(crow.faces.isNotEmpty())
        assertTrue(crow.faces.all { f -> f.all { it in crow.vertices.indices } })
        val obj = meshToObj(crow, "غراب")
        assertTrue(obj.contains("\nv ")); assertTrue(obj.contains("\nf "))
        assertTrue(meshViewerHtml(crow, "غراب").contains("canvas"))
        assertEquals("sphere", generateMesh("كرة حمراء").name)
        assertEquals("terrain", generateMesh("جبال وادي").name)
        assertEquals("3d", mediaIntent("اصنع مجسم 3d لغراب")?.first)
    }
    @Test fun analyzeCodeAndSplit() {
        val report = analyzeCode("Main.kt",
            "import x.Y\nclass A { fun run() { if (true) println(1) } }\n// TODO fix")
        assertTrue(report.contains("Kotlin")); assertTrue(report.contains("TODO"))
        val root = Files.createTempDirectory("crow3").toFile()
        val big = File(root, "workspace/big.bin").apply { parentFile.mkdirs() }
        big.writeBytes(ByteArray(2_500_000) { (it % 251).toByte() })
        val split = splitWorkspaceFile(root, "workspace/big.bin", 1)
        assertTrue(split.contains("3 جزءاً"))
        assertTrue(File(root, "workspace/big.bin.parts/manifest.txt").exists())
    }
    @Test fun azureBrainOnlyDefaults() {
        assertEquals("https://example.services.ai.azure.com/openai/v1/chat/completions",
            chatUrlFor("https://example.services.ai.azure.com/openai/v1/chat/completions"))
        assertEquals("https://example.services.ai.azure.com/models/chat/completions",
            chatUrlFor("https://example.services.ai.azure.com/models/"))
        assertTrue(localReplyFor("هلا")!!.contains("DeepSeek-V4-Pro"))
        assertFalse(localReplyFor("هلا")!!.contains("OpenAI"))
    }
}
