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
    @Test fun providersHaveFallbackModels() {
        assertEquals("azure", PROVIDERS.first().id)
        assertTrue(PROVIDERS.first().fallbackModels.contains("DeepSeek-V4-Pro"))
        assertTrue(PROVIDERS.first().base.isBlank())
        assertTrue(PROVIDERS.first { it.id == "deepseek" }.fallbackModels.contains("deepseek-chat"))
        assertTrue(PROVIDERS.first { it.id == "openai" }.fallbackModels.isNotEmpty())
    }
}
