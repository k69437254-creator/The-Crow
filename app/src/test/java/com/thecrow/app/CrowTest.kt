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
        assertEquals("أهلًا سيدي أنا Crow من تطوير Aram Aoyal أنا وكيل ذكاء اصطناعي متطور جدًا، صُمِمَت للمهمات الحساسة والكبيرة، يمكنك ربطي بحسابك على Github من خلال الاعدادات، كذلك قم بربط Api key الخاص بنموذجك العقل الذي سأعمل من خلاله لتلبية رغباتك.", CROW_WELCOME)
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
    @Test fun providersHaveFallbackModels() {
        assertEquals("azure", PROVIDERS.first().id)
        assertTrue(PROVIDERS.first().fallbackModels.contains("DeepSeek-V4-Pro"))
        assertTrue(PROVIDERS.first().base.isBlank())
        assertTrue(PROVIDERS.first { it.id == "deepseek" }.fallbackModels.contains("deepseek-chat"))
        assertTrue(PROVIDERS.first { it.id == "openai" }.fallbackModels.isNotEmpty())
    }
}
