package com.vibeskoding.familiar.app.adapter.ssh

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.FollowUse
import com.vibeskoding.familiar.host.connection.OwnedLink
import com.vibeskoding.familiar.host.terminal.TerminalChannel
import com.vibeskoding.familiar.host.terminal.TerminalSize
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val SIZE = TerminalSize(columns = 80, rows = 24)
private val LIMIT = 20.seconds

class SshjLinkTest {
    @TempDir
    lateinit var home: Path

    private fun linked(work: suspend (TestComputer, OwnedLink) -> Unit) = onLink(home, work = work)

    @Test
    fun aFollowedScriptGivesItsLinesAndCompletes() = linked { _, link ->
        val seen = link.follow("echo a; echo '\u00fc \uD83D\uDC4B'; echo; printf last; echo noise >&2").toList()
        assertEquals(listOf("a", "\u00fc \uD83D\uDC4B", "", "last"), seen.map { it.getOrNull() })
    }

    @Test
    fun aFollowedScriptThatFailsSaysSoAfterItsLines() = linked { _, link ->
        val seen = link.follow("echo a; exit 3").toList()
        assertEquals("a", seen.first().getOrNull())
        assertIs<HostError.Failed>(seen.last().errorOrNull())
        assertEquals(2, seen.size)
    }

    @Test
    fun aScriptThatFloodsItsErrorOutputDoesNotStopTheLines() = linked { _, link ->
        val seen = link.follow("yes | head -c 8000000 >&2; echo done").toList()
        assertEquals(listOf<String?>("done"), seen.map { it.getOrNull() })
    }

    @Test
    fun leavingAFollowedScriptEndsItOnTheComputer() = linked { computer, link ->
        val pid = link.follow("echo \$\$; sleep 300 & sleep 300").first().getOrNull()
        assertNotNull(pid)
        computer.assertNothingRuns()
    }

    @Test
    fun theNinthChannelTakesTheOldestTailAndNeverTheTerminalOrTheEvents() = linked { _, link ->
        coroutineScope {
            val terminal = assertNotNull(link.openTerminal("cat", SIZE).getOrNull())
            val events = launch { link.follow("echo up; sleep 300", FollowUse.Events).toList() }
            val tails = List(6) { number ->
                val up = CompletableDeferred<Unit>()
                val end = async {
                    link.follow("echo $number; sleep 300").onEach { up.complete(Unit) }.toList().last()
                }
                withTimeout(LIMIT) { up.await() }
                end
            }
            assertTrue(tails.none { it.isCompleted })

            assertEquals("ok", link.follow("printf ok").first().getOrNull())

            val evicted = withTimeout(LIMIT) { tails.first().await() }
            assertEquals(HostError.Rejected(SshjLink.CHANNEL_LIMIT_REACHED), evicted.errorOrNull())
            assertTrue(tails.drop(1).none { it.isCompleted })
            assertTrue(events.isActive)
            assertEquals("still here", echo(terminal, "still here"))
            (tails + events).forEach { it.cancelAndJoin() }
            terminal.close()
        }
    }

    private suspend fun echo(terminal: TerminalChannel, text: String): String {
        assertIs<Outcome.Success<Unit>>(terminal.write(text.encodeToByteArray()))
        var seen = ""
        withTimeout(LIMIT) {
            terminal.output.first { bytes ->
                seen += bytes.decodeToString()
                seen.length >= text.length
            }
        }
        return seen
    }

    @Test
    fun aTerminalCarriesBytesBothWaysAndLearnsItsSize() = linked { computer, link ->
        val terminal = assertNotNull(link.openTerminal("cat", SIZE).getOrNull())
        assertEquals("80x24", computer.awaitWindow(1))
        terminal.resize(TerminalSize(columns = 40, rows = 100))
        assertEquals("40x100", computer.awaitWindow(2))
        assertEquals("h\u00e9", echo(terminal, "h\u00e9"))
        terminal.close()
        terminal.close()
        assertEquals(HostError.NotConnected, terminal.write(byteArrayOf(1)).errorOrNull())
    }

    @Test
    fun aClosedTerminalGivesItsPlaceBack() = linked { _, link ->
        repeat(12) { assertNotNull(link.openTerminal("cat", SIZE).getOrNull()).close() }
        assertEquals("ok", link.run("printf ok", 1.minutes).getOrNull()?.stdout)
    }

    @Test
    fun aTerminalScriptRunsUnderShAsItIsWritten() = linked { _, link ->
        val script = """printf '%s|' "${'$'}0" 'a\b' "it's" 'c\'"""
        val terminal = assertNotNull(link.openTerminal(script, SIZE).getOrNull())
        val all = withTimeout(LIMIT) { terminal.output.toList() }
        assertEquals("""/bin/sh|a\b|it's|c\|""", all.joinToString("") { it.decodeToString() })
        terminal.close()
    }

    @Test
    fun theOutputOfATerminalEndsWithItsCommand() = linked { _, link ->
        val terminal = assertNotNull(link.openTerminal("printf bye", SIZE).getOrNull())
        val all = withTimeout(LIMIT) { terminal.output.toList() }
        assertEquals("bye", all.joinToString("") { it.decodeToString() })
        terminal.close()
    }

    @Test
    fun aComputerThatGoesAwayEndsTheLinkAndEveryFeed() = linked { computer, link ->
        assertTrue(link.answers(LIMIT))
        coroutineScope {
            val up = CompletableDeferred<Unit>()
            val feed = async { link.follow("echo up; sleep 300").onEach { up.complete(Unit) }.toList() }
            withTimeout(LIMIT) { up.await() }
            computer.close()
            withTimeout(LIMIT) { link.awaitEnd() }
            assertEquals(HostError.NotConnected, withTimeout(LIMIT) { feed.await() }.last().errorOrNull())
        }
        assertFalse(link.answers(1.seconds))
        assertEquals(HostError.NotConnected, link.follow("echo").take(1).toList().single().errorOrNull())
        assertEquals(HostError.NotConnected, link.openTerminal("cat", SIZE).errorOrNull())
    }

    @Test
    fun closingEndsTheLinkForWhoeverWaits() = linked { _, link ->
        link.close()
        withTimeout(LIMIT) { link.awaitEnd() }
        assertEquals(HostError.NotConnected, link.run("true", 1.seconds).errorOrNull())
    }
}
