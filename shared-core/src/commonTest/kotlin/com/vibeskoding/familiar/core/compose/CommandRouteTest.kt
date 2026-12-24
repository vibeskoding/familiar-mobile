package com.vibeskoding.familiar.core.compose

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CommandRouteTest {
    @Test
    fun aBareCommandThatOpensAScreenHasATarget() {
        val targets = mapOf(
            "/model" to CommandTarget.Model,
            "/effort" to CommandTarget.Effort,
            "/resume" to CommandTarget.Sessions,
            "/continue" to CommandTarget.Sessions,
            "/context" to CommandTarget.Context,
            "/autocompact" to CommandTarget.Context,
            "/permissions" to CommandTarget.NotOnPhone,
            "/rewind" to CommandTarget.NotOnPhone,
            "/login" to CommandTarget.Account,
            "/terminal-setup" to CommandTarget.Install,
            "/theme" to CommandTarget.Display,
            "/plugin" to CommandTarget.TerminalScreen,
        )

        for ((text, target) in targets) assertEquals(target, bareCommandOf(text)?.target, text)
    }

    @Test
    fun blanksCapitalsAndUnseenCharactersHideNothing() {
        val texts = listOf("  /model  ", "/model\n", "/Model", "\u200B/model", "/mo\u200Bdel", "/model\uFEFF \u2060")

        for (text in texts) assertEquals(CommandTarget.Model, bareCommandOf(text)?.target, text)
        assertEquals("Model", bareCommandOf("/Model")?.name)
    }

    @Test
    fun everythingElseIsTypedAsItIs() {
        val texts = listOf(
            "", "/", "model", "/model opus", "/model\nand more", "/mo del", "//mcp", "/constructor", "/models",
            "/compact", "/clear", "/exit", "say /model", "/model.", "@/model", "!/model",
        )

        for (text in texts) assertNull(bareCommandOf(text), text)
    }
}
