package com.vibeskoding.familiar.app.presentation.chat

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class LinkTargetTest {
    private fun hostOf(link: String) = assertIs<LinkTarget.Web>(linkTarget(link)).host

    @Test
    fun theHostIsTheOneTheNetworkUses() {
        assertEquals("example.com", hostOf("https://Example.com/a?b#c"))
        assertEquals("example.com", hostOf("http://example.com:8080"))
        assertEquals("evil.com", hostOf("https://good.com@evil.com/good.com"))
        assertEquals("evil.com", hostOf("""https://evil.com\@good.com"""))
        assertEquals("xn--pple-43d.com", hostOf("https://\u0430pple.com"))
    }

    @Test
    fun aWebAddressOpensAsWrittenExceptForItsHost() {
        val target = assertIs<LinkTarget.Web>(linkTarget("https://b\u00fccher.de:1/\u00fc?q=1#x"))
        assertEquals("https://xn--bcher-kva.de:1/\u00fc?q=1#x", target.address)
        assertEquals("https://b\u00fccher.de:1/\u00fc?q=1#x", target.shown)
    }

    @Test
    fun everythingElseIsNoWebAddress() {
        val others = listOf(
            "", "src/a.kt", "/etc/passwd", "file:///etc/passwd", "javascript:alert(1)", "intent://x#Intent;end",
            "mailto:a@b.c", "https://", "https:///a", "https://a b.com", " https://a.com", "https://a@", "ftp://a.com",
            "https://a..com",
        )
        for (link in others) assertEquals(LinkTarget.Other(link), linkTarget(link))
    }

    @Test
    fun aHiddenCharacterShowsAndNeverOpens() {
        assertEquals(LinkTarget.Other("""https://a.com/\u202Egpj"""), linkTarget("https://a.com/\u202egpj"))
    }
}
