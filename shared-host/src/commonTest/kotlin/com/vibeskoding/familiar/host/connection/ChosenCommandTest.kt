package com.vibeskoding.familiar.host.connection

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.fake.FakeConnections
import com.vibeskoding.familiar.host.fake.FakeLink
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

private const val SEARCH = "cli=\${FAMILIAR_CLI:-}\n"

class ChosenCommandTest {
    private val link = FakeLink()
    private val inner = FakeConnections(mutableMapOf(1L to link))

    private suspend fun run(script: String, path: String?) {
        ChosenCommandConnections(inner) { path }.link(1L).getOrNull()?.run(script, 1.seconds)
    }

    @Test
    fun aScriptThatSearchesIsToldTheChosenPath() = runTest {
        run(SEARCH, "/opt/it's here/claude")
        assertEquals(listOf("FAMILIAR_CLI='/opt/it'\\''s here/claude'; export FAMILIAR_CLI\n$SEARCH"), link.ran)
    }

    @Test
    fun otherScriptsAndComputersWithoutAPathAreLeftAsTheyAre() = runTest {
        run("uname\n", "/opt/claude")
        run(SEARCH, null)
        run(SEARCH, "a\u0000b")
        assertEquals(listOf("uname\n", SEARCH, SEARCH), link.ran)
    }

    @Test
    fun aComputerWithoutAConnectionStaysAFailure() = runTest {
        val missing = ChosenCommandConnections(inner) { null }.link(2L)
        assertEquals(Outcome.Failure(HostError.NotConnected), missing)
    }
}
