package com.vibeskoding.familiar.app.data.chat

import com.vibeskoding.familiar.adapter.cli.CliConversationReader
import com.vibeskoding.familiar.app.support.TestComputer
import com.vibeskoding.familiar.app.support.TestComputer.Companion.prompt
import com.vibeskoding.familiar.app.support.TestComputer.Companion.reply
import com.vibeskoding.familiar.core.session.ContextUse
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.transcript.ConversationEntry
import com.vibeskoding.familiar.core.transcript.TranscriptItem
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.fake.FakeSessionDirectory
import com.vibeskoding.familiar.host.session.SessionDirectory
import com.vibeskoding.familiar.host.transcript.LiveConversation
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val RUNS = 100
private const val MIB = 1024 * 1024

/** The followed conversations over the real reader and a computer in memory. */
@OptIn(ExperimentalCoroutinesApi::class)
class LiveConversationsTest {
    private val computer = TestComputer()

    private fun TestScope.conversations() = LiveConversations(
        { CliConversationReader(computer.connections) },
        backgroundScope,
        StandardTestDispatcher(testScheduler),
    )

    /** Every value of [flow] from now on, as a list that grows. */
    private fun <T> TestScope.collected(flow: Flow<T>): List<T> {
        val values = mutableListOf<T>()
        flow.onEach { values += it }.launchIn(backgroundScope)
        runCurrent()
        return values
    }

    private fun texts(live: LiveConversation) = assertIs<LiveConversation.Open>(live).entries.map { textOf(it) }

    private fun textOf(entry: ConversationEntry) = textOf(assertIs<ConversationEntry.Said>(entry).item)

    private fun textOf(item: TranscriptItem) =
        (item as? TranscriptItem.Prompt)?.text ?: assertIs<TranscriptItem.Reply>(item).text

    /** What [conversations] and the list [directory] prove; nothing here asks for agents. */
    private fun activityOf(conversations: LiveConversations, directory: SessionDirectory) =
        ConversationActivity(conversations, agents = { error("not read") }, sessions = { directory })

    @Test
    fun newLinesArriveByThemselves() = runTest {
        computer.connect()
        computer.write(prompt("a"))
        val seen = collected(conversations().of(computer.session))
        assertEquals(listOf("a"), texts(seen.last()))
        computer.append(reply("b"), prompt("c"))
        runCurrent()
        assertEquals(listOf("a", "b", "c"), texts(seen.last()))
    }

    @Test
    fun aHalfWrittenLineIsShownOnlyWhenItIsWhole() = runTest {
        computer.connect()
        computer.write(prompt("a"))
        val seen = collected(conversations().of(computer.session))
        val line = (prompt("\u00e9") + "\n").encodeToByteArray()
        val half = line.indexOfFirst { it < 0 } + 1
        computer.append(line.copyOfRange(0, half))
        runCurrent()
        assertEquals(listOf("a"), texts(seen.last()))
        computer.append(line.copyOfRange(half, line.size))
        runCurrent()
        assertEquals(listOf("a", "\u00e9"), texts(seen.last()))
    }

    /** US-020.3: wherever the connection is cut, the conversation is the one that was never cut. */
    @Test
    fun aCutAnywhereLosesAndRepeatsNothing() = runTest {
        val random = Random(20)
        computer.connect()
        repeat(RUNS) { run ->
            val lines = List(random.nextInt(1, 30)) {
                if (it % 2 == 0) prompt("$run.$it \u732b\ud83d\ude00") else reply("$it")
            }
            computer.file++
            computer.write()
            val seen = collected(conversations().of(computer.session))
            appendInParts(lines.joinToString("") { "$it\n" }.encodeToByteArray(), random)
            advanceTimeBy(1.minutes)
            val whole = collected(conversations().of(computer.session)).last()
            assertEquals(lines.size, texts(whole).size)
            assertEquals(texts(whole), texts(seen.last()), "run $run")
            assertEquals(progressOf(whole), progressOf(seen.last()))
        }
    }

    private fun progressOf(live: LiveConversation) = assertIs<LiveConversation.Open>(live).progress

    /** Writes [bytes] in pieces that end anywhere, and cuts the connection after some of them. */
    private fun TestScope.appendInParts(bytes: ByteArray, random: Random) {
        var at = 0
        while (at < bytes.size) {
            val end = (at + random.nextInt(1, 400)).coerceAtMost(bytes.size)
            computer.append(bytes.copyOfRange(at, end))
            if (random.nextInt(3) == 0) computer.cut()
            if (random.nextBoolean()) advanceTimeBy(1.seconds)
            at = end
        }
    }

    @Test
    fun aReplacedConversationIsReadAgain() = runTest {
        computer.connect()
        computer.write(prompt("a"), prompt("b"))
        val seen = collected(conversations().of(computer.session))
        val first = assertIs<LiveConversation.Open>(seen.last()).opening
        computer.write(prompt("x"))
        runCurrent()
        assertEquals(listOf("x"), texts(seen.last()))
        assertNotEquals(first, assertIs<LiveConversation.Open>(seen.last()).opening)
        computer.file++
        computer.write(prompt("y"), prompt("longer than before"))
        runCurrent()
        assertEquals(listOf("y", "longer than before"), texts(seen.last()))
    }

    @Test
    fun aConversationThatMovedGoesOn() = runTest {
        computer.connect()
        computer.write(prompt("a"))
        val seen = collected(conversations().of(computer.session))
        val opening = assertIs<LiveConversation.Open>(seen.last()).opening
        computer.write(prompt("a"), prompt("b"), path = "/home/u/projects/other/s1.jsonl")
        runCurrent()
        assertEquals(listOf("a", "b"), texts(seen.last()))
        assertEquals(opening, assertIs<LiveConversation.Open>(seen.last()).opening)
    }

    @Test
    fun aLostConnectionKeepsTheTextAndSaysSoUntilItIsBack() = runTest {
        computer.connect()
        computer.write(prompt("a"))
        val seen = collected(conversations().of(computer.session))
        computer.disconnect()
        runCurrent()
        assertEquals(HostError.NotConnected, assertIs<LiveConversation.Open>(seen.last()).problem)
        advanceTimeBy(10.minutes)
        assertEquals(0, computer.following, "nothing connects by itself")
        computer.connect()
        advanceTimeBy(1.minutes)
        assertEquals(null, assertIs<LiveConversation.Open>(seen.last()).problem)
        assertEquals(listOf("a"), texts(seen.last()))
    }

    @Test
    fun aConversationThatIsNotWrittenYetIsNamedAndThenOpens() = runTest {
        computer.connect()
        val seen = collected(conversations().of(computer.session))
        assertEquals(LiveConversation.Failed(HostError.NotFound(computer.session.sessionId)), seen.last())
        computer.write(prompt("a"))
        runCurrent()
        assertEquals(listOf("a"), texts(seen.last()))
    }

    @Test
    fun everyReaderSharesOneFollowerThatEndsWithTheLast() = runTest {
        computer.connect()
        computer.write(prompt("a"))
        val conversations = conversations()
        val readers = List(3) { backgroundScope.launch { conversations.of(computer.session).collect { } } }
        runCurrent()
        assertEquals(1, computer.following)
        readers.forEach { it.cancelAndJoin() }
        advanceTimeBy(1.minutes)
        assertEquals(0, computer.following)
        // Coming back shows what was read and then what was written meanwhile.
        computer.append(prompt("b"))
        val seen = collected(conversations.of(computer.session))
        assertEquals(listOf("a", "b"), texts(seen.last()))
        assertEquals(1L, assertIs<LiveConversation.Open>(seen.last()).opening)
    }

    @Test
    fun aLongAbsenceOpensTheNewestPageAgain() = runTest {
        computer.connect()
        computer.write(prompt("a"))
        val conversations = conversations()
        val activity = activityOf(conversations, FakeSessionDirectory())
        val seen = collected(conversations.of(computer.session))
        val items = collected(activity.newItems(computer.session))
        computer.append(*Array(5) { prompt("x".repeat(MIB - 100)) }, prompt("last"))
        runCurrent()
        val open = assertIs<LiveConversation.Open>(seen.last())
        assertEquals(2L, open.opening)
        assertEquals("last", texts(open).last())
        assertNotEquals(null, open.earlier)
        assertEquals("last", assertIs<TranscriptItem.Prompt>(items.last()).text)
    }

    @Test
    fun onlyWhatIsWrittenAfterwardsIsNew() = runTest {
        computer.connect()
        computer.write(prompt("old"))
        val conversations = conversations()
        val first = backgroundScope.launch { conversations.of(computer.session).collect { } }
        runCurrent()
        first.cancelAndJoin()
        advanceTimeBy(1.minutes)
        computer.append(prompt("old too"))
        val items = collected(activityOf(conversations, FakeSessionDirectory()).newItems(computer.session))
        assertEquals(emptyList(), items)
        computer.append(prompt("new"), reply("yes"))
        computer.cut()
        advanceTimeBy(1.minutes)
        computer.append(prompt("newer"))
        runCurrent()
        assertEquals(listOf("new", "yes", "newer"), items.map { textOf(it) })
    }

    @Test
    fun theTurnComesFromTheListAndFromAConversationSomebodyReads() = runTest {
        computer.connect()
        computer.write(prompt("go"))
        val row = SessionRow(sessionId = "s1", status = "idle", pid = 5L)
        val directory = FakeSessionDirectory(listOf(SessionEntry(computer.session, "pc", row)))
        val conversations = conversations()
        val turns = collected(activityOf(conversations, directory).turn(computer.session))
        assertEquals(TurnState.Idle, turns.last())
        assertEquals(0, computer.following, "asking for the turn follows nothing")
        val reader = backgroundScope.launch { conversations.of(computer.session).collect { } }
        runCurrent()
        assertEquals(TurnState.Working, turns.last())
        computer.append(reply("done"))
        runCurrent()
        assertEquals(TurnState.Idle, turns.last())
        reader.cancelAndJoin()
    }

    private fun idleSession() = FakeSessionDirectory(
        listOf(SessionEntry(computer.session, "pc", SessionRow(sessionId = "s1", status = "idle", pid = 5L))),
    )

    /** A message typed on an early "idle" would be written before new items have their starting point. */
    @Test
    fun theTurnIsUnknownUntilAFollowedConversationIsWhole() = runTest {
        computer.connect()
        computer.write(prompt("old"), reply("done"))
        computer.reading.value = false
        val activity = activityOf(conversations(), idleSession())
        val items = collected(activity.newItems(computer.session))
        val turns = collected(activity.turn(computer.session))
        assertEquals(listOf(TurnState.Unknown), turns)
        computer.reading.value = true
        runCurrent()
        assertEquals(listOf(TurnState.Unknown, TurnState.Idle), turns)
        computer.append(prompt("typed"))
        runCurrent()
        assertEquals("typed", assertIs<TranscriptItem.Prompt>(items.single()).text)
        computer.disconnect()
        runCurrent()
        assertEquals(TurnState.Unknown, turns.last())
    }

    /** The first message of a new session creates its transcript. */
    @Test
    fun theFirstMessageOfANewSessionIsNew() = runTest {
        computer.connect()
        val activity = activityOf(conversations(), idleSession())
        val items = collected(activity.newItems(computer.session))
        val turns = collected(activity.turn(computer.session))
        assertEquals(TurnState.Idle, turns.last())
        computer.write(prompt("first"))
        runCurrent()
        assertEquals("first", assertIs<TranscriptItem.Prompt>(items.single()).text)
    }

    @Test
    fun theContextIsTheOneOfTheNewestReply() = runTest {
        computer.connect()
        computer.write(prompt("go"))
        val uses = collected(activityOf(conversations(), FakeSessionDirectory()).context(computer.session))
        computer.append("""{"type":"assistant","message":{"content":[],"usage":{"input_tokens":7}}}""")
        runCurrent()
        assertEquals(listOf(null, ContextUse(7L, 200_000L)), uses)
    }

    @Test
    fun theTextsOfAnOpenConversationAreThereForAReport() = runTest {
        computer.connect()
        val call = """{"type":"tool_use","id":"t","name":"Bash","input":{"command":"ls -la"}}"""
        val block = """{"type":"tool_result","tool_use_id":"t","content":"total 8"}"""
        computer.write(
            prompt("asked"),
            reply("answered"),
            """{"type":"assistant","message":{"content":[$call]}}""",
            """{"type":"user","message":{"content":[$block]}}""",
        )
        val conversations = conversations()
        assertEquals(emptyList(), conversations.texts().toList())
        collected(conversations.of(computer.session))
        assertEquals(listOf("asked", "answered", "ls -la", "total 8"), conversations.texts().toList())
    }
}
