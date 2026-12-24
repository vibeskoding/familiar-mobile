package com.vibeskoding.familiar.core.terminal

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PromptLineTest {
    @Test
    fun aQuestionForAPasswordIsKnown() {
        val prompts = listOf(
            "[sudo] password for afa: ",
            "Password:",
            "me@studio's password: ",
            "Enter passphrase for key '/home/me/.ssh/id_ed25519': ",
            "[sudo] Passwort f\u00FCr afa: ",
            "Mot de passe\u00A0: ",
            "[sudo] kata sandi untuk afa: ",
            "\u5BC6\u7801\uFF1A",
        )
        assertEquals(emptyList(), prompts.filterNot(::asksForPassword))
    }

    @Test
    fun otherTextIsNot() {
        val others = listOf(
            "",
            " ",
            ":",
            "$ ",
            "User name: ",
            "Password changed.",
            "password: hunter2",
            "Wrong password: try again",
            "Do you want to save the password? [y/N] ",
        )
        assertEquals(emptyList(), others.filter(::asksForPassword))
    }

    @Test
    fun aLongLineIsNoPrompt() {
        val word = "password:"
        assertTrue(asksForPassword("x".repeat(300 - word.length) + word))
        assertFalse(asksForPassword("x".repeat(301 - word.length) + word))
    }

    @Test
    fun theLineIsBoundedAndStartsAgain() {
        val line = PromptLine()
        repeat(100_000) { line.print('x'.code) }
        assertEquals(301, line.text.length)
        line.restart()
        line.print(0x1F600)
        assertEquals("\uD83D\uDE00", line.text)
    }

    @Test
    fun theFilterKnowsThePromptThatIsOpen() {
        val filter = OutputFilter { }
        fun promptAfter(output: String): Long? {
            filter.filter(output.encodeToByteArray())
            return filter.passwordPrompt
        }
        assertNull(promptAfter("$ sudo true\r\n"))
        assertNull(promptAfter("[sudo] pass"))
        val first = assertNotNull(promptAfter("word for me: "))
        assertEquals(first, promptAfter("\u001B[0m\u001B[K\u001B[?25h"), "nothing moved")
        val second = assertNotNull(promptAfter("\r\nSorry, try again.\r\n[sudo] \u001B[1mpassword\u001B[0m for me: "))
        assertNotEquals(first, second)
        assertNull(promptAfter("\r\n"))
    }

    @Test
    fun aLineThatGoesOnIsAnotherPrompt() {
        val line = PromptLine()
        fun promptAfter(text: String): Long? {
            text.forEach { line.print(it.code) }
            return line.passwordPrompt
        }
        val first = assertNotNull(promptAfter("Password:"))
        assertEquals(first, promptAfter(" \u00A0"), "blanks change nothing a person can see")
        assertNull(promptAfter("for"))
        assertNotEquals(first, assertNotNull(promptAfter(" the other host:")))
    }

    @Test
    fun aProgramThatDrawsItsOwnScreenDoesNotAsk() {
        val filter = OutputFilter { }
        filter.filter("Password: \u001B[5;1H".encodeToByteArray())
        assertNull(filter.passwordPrompt)
        filter.filter("Password: \u001BM".encodeToByteArray())
        assertNull(filter.passwordPrompt)
    }
}
