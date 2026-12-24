package com.vibeskoding.familiar.core.computer

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val KEY = "ecdsa-sha2-nistp256 AAAA+/= familiar@Pixel 2026-12-24"
private const val PHONE = "restrict,pty $KEY"

/** US-009.2: only the lines of this phone go, every other byte stays. */
class KeyFileTest {
    private fun without(file: String) = withoutPhoneKey(file.encodeToByteArray(), PHONE)

    private fun KeyFileWithout.text() = remaining.decodeToString()

    @Test
    fun theLinesOfThisPhoneGoWhateverTheirDayAndLimits() {
        val older = """restrict,pty,from="100.64.0.0/10" ecdsa-sha2-nistp256 AAAA+/= familiar@Pixel 2026-01-01"""
        val windows = "ssh-ed25519 BBBB you\r"
        val others = listOf("", "  # note")
        val last = "ssh-rsa CCCC other"
        val result = without((listOf(windows, PHONE) + others + older + last).joinToString("\n"))
        assertEquals((listOf(windows) + others + last).joinToString("\n"), result.text())
        assertEquals(2, result.removed)
        assertFalse(result.otherStays)
    }

    @Test
    fun whatIsNotThisPhonesLineStays() {
        val others = listOf(
            "# $PHONE",
            PHONE.replace("AAAA+/=", "AAAB+/="),
            PHONE.replace("AAAA+/=", "AAAA+/x="),
            "ecdsa-sha2-nistp256",
            "",
        ).joinToString("\n")
        val result = without(others)
        assertEquals(others, result.text())
        assertEquals(0, result.removed)
        assertFalse(result.otherStays)
    }

    @Test
    fun theSameKeyUnderAnotherCommentStaysAndIsSaid() {
        val copy = "ecdsa-sha2-nistp256 AAAA+/= added by hand"
        val result = without("$copy\n$PHONE\n")
        assertEquals("$copy\n", result.text())
        assertEquals(1, result.removed)
        assertTrue(result.otherStays)
    }

    @Test
    fun bytesThatAreNoTextAreKeptAsTheyAre() {
        val junk = byteArrayOf(0xFF.toByte(), 0x00, 0xC3.toByte(), '\n'.code.toByte())
        val result = withoutPhoneKey(junk + "$PHONE\n".encodeToByteArray() + junk, PHONE)
        assertContentEquals(junk + junk, result.remaining)
        assertEquals(0, without("").remaining.size)
    }

    @Test
    fun aKeyTypeWrittenInsideTheOptionsIsNotTheKeyOfTheLine() {
        val quoted = """command="echo ssh-ed25519 ZZZZ",no-pty $KEY"""
        val escaped = """command="say \"ssh-rsa x\" now",from="10.0.0.0/8" $KEY"""
        val result = without("$quoted\n  $escaped\n")
        assertEquals("", result.text())
        assertEquals(2, result.removed)
    }

    @Test
    fun aLineThatCannotBeReadButHoldsTheKeyCountsAsStaying() {
        val unreadable = listOf("""command="never closed $KEY""", "x-new-type@example.com AAAA+/= familiar@Pixel")
        unreadable.forEach { line ->
            val result = without("$line\n")
            assertEquals("$line\n", result.text())
            assertTrue(result.otherStays, line)
        }
    }
}
