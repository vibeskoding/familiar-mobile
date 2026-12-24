package com.vibeskoding.familiar.app.presentation.chat

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class LinkTargetTest {
    private fun hostOf(link: String) = assertIs<LinkTarget.Web>(linkTarget(link), link).host

    private fun assertNeverOpens(link: String) = assertIs<LinkTarget.Other>(linkTarget(link), link)

    @Test
    fun theHostIsTheOneTheNetworkUses() {
        assertEquals("example.com", hostOf("https://Example.com/a?b#c"))
        assertEquals("example.com", hostOf("http://example.com:8080"))
        assertEquals("localhost", hostOf("http://localhost:3000/"))
        assertEquals("192.168.0.1", hostOf("http://192.168.0.1/"))
        assertEquals("xn--pple-43d.com", hostOf("https://\u0430pple.com"))
        assertEquals("a.com", hostOf("https://a\u3002com"))
    }

    @Test
    fun aWebAddressOpensAsWrittenExceptForItsHost() {
        val target = assertIs<LinkTarget.Web>(linkTarget("HTTPS://b\u00fccher.de:1/\u00fc%2e?q=@1#x"))
        assertEquals("https://xn--bcher-kva.de:1/\u00fc%2e?q=@1#x", target.address)
        assertEquals("HTTPS://b\u00fccher.de:1/\u00fc%2e?q=@1#x", target.shown)
    }

    /** Each of these becomes a separator, a percent sign or a dot on the way to the network. */
    @Test
    fun aHostThatTurnsIntoAnotherOneNeverOpens() {
        val letters = "\uff20 \uff0f \uff1f \uff03 \uff1a \uff3c \u2100 \u2101 \u2488 \uff05"
        val escapes = "%2e %2f %40 %00"
        for (separator in "$letters $escapes".split(' ')) assertNeverOpens("https://good.com${separator}evil.com/")
    }

    @Test
    fun anAccountOrABackslashBeforeTheHostNeverOpens() {
        val links = listOf("https://good.com@evil.com", "https://a:b@evil.com/", "https://@evil.com", "https://a@")
        for (link in links + """https://evil.com\@good.com""" + """https://good.com\evil.com""") assertNeverOpens(link)
    }

    @Test
    fun aNumberThatIsReadAsAnotherAddressNeverOpens() {
        val hosts = listOf("2130706433", "0x7f.1", "127.1", "0177.0.0.1", "256.1.1.1", "1.2.3.4.5", "a.123", "1.2.3.4.")
        for (host in hosts) assertNeverOpens("http://$host/")
    }

    @Test
    fun aHostHasTheLengthsAndLettersOfAName() {
        val label = "a".repeat(63)
        assertEquals("$label.com", hostOf("https://$label.com"))
        assertEquals(LONGEST, hostOf("https://$LONGEST"))
        val tooLong = listOf("a$label.com", "a$LONGEST")
        val noNames = listOf("-a.com", "a-.com", "a_b.com", "a..com", ".com", "a.com.", "[::1]")
        for (host in tooLong + noNames) assertNeverOpens("https://$host/")
    }

    @Test
    fun everythingElseIsNoWebAddress() {
        val others = listOf(
            "", "src/a.kt", "/etc/passwd", "file:///etc/passwd", "javascript:alert(1)", "intent://x#Intent;end",
            "mailto:a@b.c", "https://", "https:///a", "https://a b.com", " https://a.com", "ftp://a.com",
            "https://a.com:99999999", "https:a.com",
        )
        for (link in others) assertEquals(LinkTarget.Other(link), linkTarget(link))
    }

    @Test
    fun aHiddenCharacterShowsAndNeverOpens() {
        assertEquals(LinkTarget.Other("""https://a.com/\u202Egpj"""), linkTarget("https://a.com/\u202egpj"))
        assertNeverOpens("https://a\u200b.com")
        assertNeverOpens("https://a\u00ad.com")
    }

    @Test
    fun aLongTextKeepsBothEnds() {
        assertEquals("abcde", shortenedInTheMiddle("abcde", 5))
        assertEquals("ab\u2026ef", shortenedInTheMiddle("abcdef", 5))
        assertEquals("a\u2026f", shortenedInTheMiddle("a\ud83d\ude00cdef", 4))
    }

    private companion object {
        /** 253 characters, the most a host may have. */
        val LONGEST = List(3) { "a".repeat(63) }.joinToString(".") + "." + "b".repeat(61)
    }

    @Test
    fun whatIsOnlyCopiedIsOneLine() {
        assertEquals("intent://a\\u000Arm\\u0009x", linkTarget("intent://a\nrm\tx").shown)
    }

}
