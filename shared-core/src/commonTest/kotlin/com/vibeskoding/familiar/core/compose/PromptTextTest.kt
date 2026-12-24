package com.vibeskoding.familiar.core.compose

import com.vibeskoding.familiar.core.transcript.NoticeVariant
import com.vibeskoding.familiar.core.transcript.ShellStream
import com.vibeskoding.familiar.core.transcript.TranscriptItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PromptTextTest {
    private fun sent(text: String, kind: PromptKind = PromptKind.Message, paths: List<String> = emptyList()) =
        OutgoingPrompt("$kind $text", text, paths, PromptDelivery.Sent, kind)

    private fun shown(text: String, images: Int = 0) = TranscriptItem.Prompt(0, text, images, emptyList(), emptyList())

    @Test
    fun writesMentionsTheComputerReadsAsOnePath() {
        assertEquals("@/a/b.txt", mentionOf("/a/b.txt"))
        assertEquals("""@"/a b/ünï.txt"""", mentionOf("/a b/ünï.txt"))
        assertEquals("""@/root/say "hi".txt""", mentionOf("""say "hi".txt""", "/root/"))
        assertEquals("""@/say "hi".txt""", mentionOf("""/say "hi".txt""", "/root"))
    }

    @Test
    fun typesTextThenOneMentionForEachFile() {
        assertEquals("look\n@/a.png\n@/b.png", sent("look", paths = listOf("/a.png", "/b.png")).typedText)
        assertEquals("!ls -la", sent("ls -la", PromptKind.Shell).typedText)
        assertEquals("/compact", sent("ignored", PromptKind.Compaction).typedText)
    }

    @Test
    fun onlyTheBareCommandIsACompaction() {
        assertEquals(PromptKind.Compaction, OutgoingPrompt.kindOf("  /compact\n"))
        for (text in listOf("/compact keep the plan", "compact", "/Compact", "say /compact")) {
            assertEquals(PromptKind.Message, OutgoingPrompt.kindOf(text), text)
        }
    }

    @Test
    fun matchesTheWordsWhateverTheWhiteSpace() {
        val message = sent("  first\n second\tthird 👩‍👩‍👧 שלום")
        assertEquals(listOf(message), deliveredBy(shown("first second third 👩‍👩‍👧 שלום"), listOf(message)))
        assertEquals(emptyList(), deliveredBy(shown("first second"), listOf(message)))
    }

    @Test
    fun aRecordMarksEqualMessagesOneByOne() {
        val twice = listOf(sent("ok").copy(id = "1"), sent("ok").copy(id = "2"))
        assertEquals(listOf("1"), deliveredBy(shown("ok"), twice).map { it.id })
        assertEquals(listOf("1"), deliveredBy(shown("ok\nand more"), twice).map { it.id })
        assertEquals(listOf("1", "2"), deliveredBy(shown("ok\nok"), twice).map { it.id })
        assertEquals(emptyList(), deliveredBy(shown("it is ok now"), twice))
    }

    @Test
    fun commandsAndPicturesMatchByTheirKind() {
        val all = listOf(sent("/model fast"), sent("ls", PromptKind.Shell), sent("", paths = listOf("/a.png")))
        val command = TranscriptItem.Notice(0, NoticeVariant.Command)
        assertEquals(all.take(1), deliveredBy(command, all))
        assertEquals(emptyList(), deliveredBy(TranscriptItem.Notice(0, NoticeVariant.Output), all))
        assertEquals(listOf(all[1]), deliveredBy(TranscriptItem.Shell(0, ShellStream.Input), all))
        assertEquals(emptyList(), deliveredBy(TranscriptItem.Shell(0, ShellStream.Output), all))
        assertEquals(listOf(all[2]), deliveredBy(shown("[Image #1]", images = 1), all))
    }

    @Test
    fun aMessageThatWasNeverTypedIsNeverMarked() {
        val waiting = listOf(
            sent("ok").copy(delivery = PromptDelivery.Held),
            sent("ok").copy(delivery = PromptDelivery.NotSent, notSent = NotSentReason.Expired),
        )
        assertEquals(emptyList(), deliveredBy(shown("ok"), waiting))
    }

    @Test
    fun aMessageThatWaitsAgainAfterItWasTypedIsMarkedByItsWordsOnly() {
        val held = sent("ok").copy(delivery = PromptDelivery.Held, typedAtMillis = 1)
        assertEquals(listOf(held), deliveredBy(shown("ok"), listOf(held)))
        assertEquals(emptyList(), deliveredBy(shown("other"), listOf(held)))
        val wordless = listOf(held.copy(text = "/model x"), held.copy(text = "", attachmentPaths = listOf("/a.png")))
        val records = listOf(TranscriptItem.Notice(0, NoticeVariant.Command), shown("", images = 1))
        for (record in records) assertEquals(emptyList(), deliveredBy(record, wordless), "$record")
    }

    @Test
    fun storesEveryFieldAndAnyText() {
        val full = OutgoingPrompt(
            id = "id:1",
            text = """3:"quoted" 😀 :""" + "\u0000\n",
            attachmentPaths = listOf("/a b", "", "/12:x"),
            delivery = PromptDelivery.NotSent,
            kind = PromptKind.Shell,
            hold = PromptHold.Person,
            notSent = NotSentReason.Expired,
            createdAtMillis = Long.MAX_VALUE,
            typedAtMillis = 0,
        )
        for (prompt in listOf(full, OutgoingPrompt("", ""))) {
            assertEquals(prompt, OutgoingPromptCodec.decode(OutgoingPromptCodec.encode(prompt)))
        }
    }

    @Test
    fun refusesWhatItDidNotWrite() {
        val good = OutgoingPromptCodec.encode(OutgoingPrompt("a", "b"))
        val bad = listOf("", "x", "1:", "99:1", "-1:1", "99999999999:1", good.dropLast(4), good.replace("Held", "Hold"))
        for (stored in bad) assertNull(OutgoingPromptCodec.decode(stored), stored)
        assertNull(OutgoingPromptCodec.decode("1:2" + good.drop(3)), "another version")
    }
}
