package com.vibeskoding.familiar.core.terminal

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val E = "\u001B"
private const val ST = "$E\\"
private const val BEL = "\u0007"

class OutputFilterTest {
    private val requests = mutableListOf<ClipboardRequest>()
    private val filter = OutputFilter { requests += it }

    private fun through(text: String): String = filter.filter(text.encodeToByteArray()).decodeToString()

    @Test
    fun whatAProgramDrawsWithIsKept() {
        listOf(
            "plain\r\n\ttext\b",
            "$E[2J$E[H$E[1;31mred$E[0m",
            "$E[38:2::255:0:10mx",
            "$E[?1049h$E[?25l$E[?2004h$E[?2026h",
            "$E(0lqk$E(B",
            "${E}7${E}8${E}M",
            "$E[3 q",
            "日本語 👨‍👩‍👧 é",
        ).forEach { assertEquals(it, through(it)) }
    }

    @Test
    fun everyQueryIsDropped() {
        listOf(
            "$E[c", "$E[>c", "$E[=c", "$E[5n", "$E[6n", "$E[?6n", "$E[18t", "$E[21t", "$E[x", "${E}Z", "\u0005",
            "$E[?2026\$p", "$E[?u", "$E[>q", "${E}P+q544e$ST", "${E}P\$qm$ST", "$E]10;?$ST", "$E]4;1;?$BEL",
        ).forEach { assertEquals("ab", through("a" + it + "b"), it.drop(1)) }
    }

    @Test
    fun titlesImagesNotificationsAndReportsAreDropped() {
        listOf(
            "$E]0;Familiar$BEL", "$E]2;Approve?$ST", "$E]9;hello$ST", "$E]777;notify;a;b$ST", "$E]1337;File=:AA$BEL",
            "$E]7;file://h/p$ST", "${E}_Gf=100;AAAA$ST", "${E}Pq#0$ST", "$E^private$ST", "${E}Xsos$ST",
            "$E[?1000h", "$E[?1006h", "$E[?1004h", "$E[>4;2m", "$E[>1u", "$E[20h",
        ).forEach { assertEquals("ab", through("a${it}b"), it.drop(1)) }
    }

    @Test
    fun anAllowedModeBesideAForbiddenOneIsKeptAlone() {
        assertEquals("$E[?25;2004h", through("$E[?1000;25;1004;2004h"))
    }

    @Test
    fun theClipboardIsNeverReadAndAWriteOnlyAsks() {
        assertEquals("", through("$E]52;c;?$BEL$E]52;;?$ST"))
        assertTrue(requests.isEmpty())
        assertEquals("", through("$E]52;c;aGVsbG8=$BEL$E]52;p;aGk$ST"))
        assertEquals(listOf("hello", "hi"), requests.map { it.text })
    }

    @Test
    fun aBrokenOrEmptyClipboardWriteAsksNothing() {
        through("$E]52;c;***$BEL$E]52;c;$BEL$E]52$BEL$E]52;c;aGVsbG8=")
        assertTrue(requests.isEmpty())
    }

    @Test
    fun aClipboardWriteLongerThanTheParserKeepsIsDropped() {
        through("$E]52;c;" + "QUFB".repeat(MAX_STRING_BYTES / 4) + BEL + "after")
        assertTrue(requests.isEmpty())
        assertEquals("ok", through("ok"))
    }

    @Test
    fun onlyHttpsLinksStayLinks() {
        val link = "$E]8;id=1;https://a.example/x${BEL}t$E]8;;$BEL"
        assertEquals("$E]8;;https://a.example/x${ST}t$E]8;;$ST", through(link))
        listOf(
            "http://a.example",
            "javascript:alert(1)",
            "file:///etc/passwd",
            "intent://x",
            "https://bank.example@evil.example",
            "https://",
            "https://a.example/\u202Egpj",
            """https://a.example\@evil.example""",
        ).forEach { assertEquals("$E]8;;${ST}t", through("$E]8;;$it${ST}t"), it) }
    }

    @Test
    fun linkRuleHoldsAtTheLengthLimit() {
        val base = "https://a.example/"
        assertTrue(isSafeLink(base + "x".repeat(2083 - base.length)))
        assertFalse(isSafeLink(base + "x".repeat(2084 - base.length)))
        assertTrue(isSafeLink("HTTPS://a.example/p?q=a@b"))
    }

    @Test
    fun eightBitControlsAndDirectionMarksNeverPass() {
        assertEquals("52;c;?x", through("\u009D52;c;?\u009Cx"))
        assertEquals("abc", through("a\u202Eb\u2066c\u200F"))
    }

    @Test
    fun hugeCountsAreCutToANumberAScreenCanUse() {
        assertEquals("$E[9999b", through("$E[99999999999999b"))
        assertEquals("$E[9999;1H", through("$E[2147483647;1H"))
    }

    @Test
    fun aSequenceThatNeverEndsIsDroppedAndTheTextAfterItIsNot() {
        assertEquals("ok", through("$E[" + "1;".repeat(5_000) + "mok"))
    }

    @Test
    fun anySplitGivesTheSameOutput() {
        val text = "a$E[1;31mé😀$E]8;;https://a.example/$ST$E]52;c;aGk=$BEL$E]0;t$BEL$E[6nz"
        val whole = through(text)
        val bytes = text.encodeToByteArray()
        for (cut in 0..bytes.size) {
            val split = OutputFilter { }
            val joined = split.filter(bytes.copyOfRange(0, cut)) + split.filter(bytes.copyOfRange(cut, bytes.size))
            assertEquals(whole, joined.decodeToString(), "cut at $cut")
        }
    }

    @Test
    fun randomBytesNeverGiveAForbiddenFunction() {
        val random = Random(1)
        val alphabet = "$E[]?>;:0123456789cnhltPq_^X\\$BEL\u0018ab \u0005\u00909".encodeToByteArray()
        repeat(500) {
            val noise = ByteArray(400) {
                if (random.nextInt(9) == 0) random.nextInt().toByte() else alphabet[random.nextInt(alphabet.size)]
            }
            val out = filter.filter(noise).decodeToString()
            assertFalse(FORBIDDEN.containsMatchIn(out), out.replace(E, "<ESC>"))
        }
    }

    private companion object {
        val FORBIDDEN =
            Regex("""\x1B\[[^@-~]*[cntx]|\x1B\[[<=>]|\x1B[PX^_Z]|\x1B\](?!8;;)|[\x05\x07\x80-\x9F]""")
    }
}
