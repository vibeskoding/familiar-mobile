package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.terminal.ScreenEmulator
import com.vibeskoding.familiar.host.terminal.FolderTrust
import kotlin.test.Test
import kotlin.test.assertEquals

private const val HEIGHT = 24

/** The dialogs are written from public descriptions; the real ones are recorded with SPK-56. */
class TrustScreenTest {
    private fun trustOf(vararg lines: String, columns: Int = 80): FolderTrust = folderTrustOf(
        ScreenEmulator(columns, HEIGHT).apply { feed(lines.joinToString("\r\n").encodeToByteArray()) }.screen(),
    )

    @Test
    fun theQuestionForTrustIsKnown() {
        val question = "Do you trust the files in this folder?"
        assertEquals(
            FolderTrust.Asked,
            trustOf(question, "/home/dev/labs", "", " ❯ 1. Yes, proceed", "   2. No, exit"),
        )
        val check = "Quick safety check: Is this a project you created or one you trust?"
        assertEquals(
            FolderTrust.Asked,
            trustOf(check, "", "   1. Yes, I trust this folder", " ❯ 2. No, exit", "", " Enter to confirm"),
        )
        assertEquals(
            FolderTrust.Asked,
            trustOf("Is this a project you created or one", "you", "trust?", "❯ 1. Yes", "  2. No, exit", columns = 40),
            "the question is wrapped",
        )
    }

    @Test
    fun anotherDialogUnderATalkAboutTrustIsNot() {
        val talk = "● Do you trust the files in this folder?"
        val others = listOf(
            arrayOf(talk),
            arrayOf(talk, " ❯ 1. Yes", "   2. Yes, and do not ask again", "   3. No"),
            arrayOf(talk, " ❯ 1. Yes", "   2. No"),
            arrayOf(talk, "   1. Yes, proceed", "   2. No, exit"),
            arrayOf(talk, " ❯ 1. Yes, proceed", "", "   2. No, exit"),
            arrayOf("Do you want to go on?", " ❯ 1. Yes", "   2. No, exit"),
            arrayOf(" ❯ 1. Yes, proceed", "   2. No, exit", talk),
            arrayOf(""),
        )
        others.forEach { assertEquals(FolderTrust.Unknown, trustOf(*it), it.joinToString("|")) }
    }

    @Test
    fun theMessageBoxSettlesItWhateverTheTextSays() {
        val rule = "─".repeat(80)
        val quoted = arrayOf("● Do you trust the files in this folder?", " ❯ 1. Yes, proceed", "   2. No, exit")
        assertEquals(FolderTrust.Settled, trustOf(*quoted, rule, "❯ ", rule, "  ⏸ manual mode on"))
    }

    @Test
    fun aQuestionUnderAConversationIsNotTheOneForTrustInASession() {
        val question = arrayOf("Do you trust the files in this folder?", " ❯ 1. Yes, proceed", "   2. No, exit")
        fun ofSession(vararg lines: String) = sessionTrustOf(
            ScreenEmulator(80, HEIGHT).apply { feed(lines.joinToString("\r\n").encodeToByteArray()) }.screen(),
        )
        assertEquals(FolderTrust.Asked, ofSession(*question))
        listOf("● I will ask you.", "⏺ Bash(ls)", "\u001B[48;5;237m❯ hello\u001B[49m").forEach { said ->
            assertEquals(FolderTrust.Settled, ofSession(said, "", *question), said)
        }
        assertEquals(FolderTrust.Asked, ofSession("  ● indented text of a dialog", *question))
    }
}
