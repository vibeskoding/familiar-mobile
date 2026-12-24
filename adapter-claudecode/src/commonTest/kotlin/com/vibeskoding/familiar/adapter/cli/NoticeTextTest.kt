@file:Suppress("StringShouldBeRawString") // reason: the line breaks are the data under test

package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.transcript.NoticeVariant
import kotlin.test.Test
import kotlin.test.assertEquals

class NoticeTextTest {
    @Test
    fun aTaskNotificationSaysItsSummary() {
        val raw = "<task-notification>\n<task-id>b1</task-id>\n<summary> Tests passed </summary>\n</task-notification>"

        assertEquals("Tests passed", noticeText(NoticeVariant.Task, raw))
    }

    @Test
    fun aCommandSaysItsNameAndArguments() {
        val raw = "<command-name>/model</command-name>\n<command-message>model</command-message>\n" +
            "<command-args>opus</command-args>"

        assertEquals("/model opus", noticeText(NoticeVariant.Command, raw))
        assertEquals("/init", noticeText(NoticeVariant.Command, "<command-message>init</command-message>"))
        assertEquals(
            "/clear",
            noticeText(NoticeVariant.Command, "<command-name>/clear</command-name><command-args></command-args>"),
        )
    }

    @Test
    fun theOutputOfACommandIsWhatItPrinted() {
        val raw = "<local-command-stdout>one\ntwo</local-command-stdout>"

        assertEquals("one\ntwo", noticeText(NoticeVariant.Output, raw))
        assertEquals("", noticeText(NoticeVariant.Output, "<local-command-stdout></local-command-stdout>"))
        assertEquals("bad", noticeText(NoticeVariant.Output, "<local-command-stderr>bad</local-command-stderr>"))
    }

    @Test
    fun aLineWithoutItsTagsStaysAsWritten() {
        assertEquals("<task-notification>x", noticeText(NoticeVariant.Task, "<task-notification>x"))
        assertEquals("<command-name>/a", noticeText(NoticeVariant.Command, "<command-name>/a"))
    }

    @Test
    fun hiddenBlocksAreCutOutAndKept() {
        val split = splitHidden("out\n<system-reminder>be kind</system-reminder>\nmore <system-reminder>open")

        assertEquals("out\n\nmore <system-reminder>open", split.kept)
        assertEquals(listOf("<system-reminder>be kind</system-reminder>"), split.blocks)
        assertEquals("<b>x</b>", splitHidden("<b>x</b>").kept)
    }
}
