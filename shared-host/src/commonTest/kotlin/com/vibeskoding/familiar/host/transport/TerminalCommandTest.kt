package com.vibeskoding.familiar.host.transport

import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.text.ShellQuoteError
import kotlin.test.Test
import kotlin.test.assertEquals

class TerminalCommandTest {
    @Test
    fun theLoginShellOnlyStartsSh() {
        assertEquals("exec /bin/sh -c 'ls'", terminalCommand("ls").getOrNull())
        assertEquals("exec /bin/sh -c ''", terminalCommand("").getOrNull())
    }

    @Test
    fun aQuoteAndABackslashStandOutsideTheQuotes() {
        // No backslash is left between quotes, where one shell reads it as it is and another one as an escape.
        assertEquals("""exec /bin/sh -c 'a'\''b'\\'c'\\''\''d'""", terminalCommand("""a'b\c\'d""").getOrNull())
    }

    @Test
    fun aScriptWithANulIsRefused() {
        assertEquals(ShellQuoteError.HoldsNul, terminalCommand("a\u0000b").errorOrNull())
    }
}
