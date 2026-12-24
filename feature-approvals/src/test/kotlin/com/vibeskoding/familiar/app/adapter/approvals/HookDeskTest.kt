package com.vibeskoding.familiar.app.adapter.approvals

import com.vibeskoding.familiar.adapter.cli.hooks.DeskTools
import com.vibeskoding.familiar.adapter.cli.hooks.HookDesk
import com.vibeskoding.familiar.core.approval.CardDecision
import com.vibeskoding.familiar.core.approval.CardState
import com.vibeskoding.familiar.core.approval.PersonAnswer
import com.vibeskoding.familiar.core.approval.isOpen
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.approval.AnswerError
import com.vibeskoding.familiar.host.approval.ApprovalCard
import com.vibeskoding.familiar.host.records.ApprovalDecision
import com.vibeskoding.familiar.host.records.AuthMethod
import com.vibeskoding.familiar.host.security.AnswerKey
import com.vibeskoding.familiar.host.security.KeyError
import com.vibeskoding.familiar.host.security.PersonCheckError
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeout
import kotlin.io.path.appendText
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

private typealias TestBody = suspend CoroutineScope.() -> Unit

/** A request from the real hook to the card and back (TE-53), with the hook started as the settings file says. */
class HookDeskTest {
    private val computer = ShellComputer(SETTINGS)
    private val phone = Phone(computer)
    private val log = InMemoryApprovalLog()
    private val conversation = WrittenConversation()
    private val clock = WallClock(System::currentTimeMillis)
    private val tools = DeskTools(phone.records, phone.keys, JvmSha256, clock, log, conversation)
    private val desk = HookDesk(phone.connections, phone.packages, tools)

    @AfterTest
    fun close() = computer.delete()

    /** Installs, watches while [test] runs, and proves that nothing is left running after it. */
    private fun watched(test: TestBody) = runBlocking {
        val plan = assertNotNull(phone.packages.plan(ID).getOrNull())
        assertEquals(null, phone.packages.install(plan, emptySet()).errorOrNull())
        phone.connections.current.value = mapOf(ID to ConnectionState.Online(0))
        val watch = watch(desk)
        withTimeout(LIMIT) { test() }
        watch.cancelAndJoin()
        assertEquals(0, computer.running())
    }

    private fun CoroutineScope.watch(watching: HookDesk, io: CoroutineDispatcher = Dispatchers.IO) =
        launch(io) { watching.run() }

    /** The command of our entry for [event], as the computer's program starts it. */
    private fun command(event: String): List<String> {
        val entry = computer.settingsFile.readText().substringAfter(""""$event":[""")
        val arguments = entry.substringAfter(""""args":["""").substringBefore(""""]""").split("\",\"")
        return listOf("/usr/bin/env") + arguments
    }

    private fun ask(text: String) = computer.ask(command("PermissionRequest"), text)

    private fun requestText(command: String = "npm test", session: String = SESSION) =
        """{"session_id":"$session","permission_mode":"default","tool_name":"Bash",""" +
            """"tool_input":{"command":"$command"},"permission_suggestions":$RULE}"""

    private suspend fun card(state: (CardState) -> Boolean): ApprovalCard = desk.cards()
        .first { all -> all.any { state(it.state) } }
        .first { state(it.state) }

    private suspend fun output(process: Process, work: CoroutineDispatcher = Dispatchers.IO): String =
        runInterruptible(work) { process.inputStream.readAllBytes().decodeToString() }

    @Test
    fun allowsWhatThePersonSaw() = watched {
        val hook = ask(requestText())
        val open = card { it == CardState.Pending }
        assertEquals("""{"command":"npm test"}""", open.request.input)
        assertEquals(1, desk.pending().first().size)
        val answers = List(2) { desk.answer(open.request.decision.id, PersonAnswer.AlwaysAllow, "why") }
        assertEquals(listOf(null, AnswerError.NotOpen), answers.map { it.errorOrNull() })
        assertTrue(""""updatedPermissions":$RULE""" in output(hook))
        assertEquals(CardState.AnsweredHere(CardDecision.Allowed), card { it is CardState.AnsweredHere }.state)
        val logged = assertNotNull(log.page(beforeId = null, limit = 2).getOrNull()).single().entry
        assertEquals(ApprovalDecision.Allowed to AuthMethod.Biometric, logged.outcome.run { decision to authMethod })
        assertEquals("Bash", logged.tool)
        assertEquals(emptyList(), desk.pending().first())
    }

    @Test
    fun withoutThePersonNothingIsSentAndDenyStillWorks() = watched {
        val hook = ask(requestText())
        val id = card { it == CardState.Pending }.request.decision.id
        phone.keys.refusal = KeyError.NotConfirmed(PersonCheckError.Cancelled)
        val refused = desk.answer(id, PersonAnswer.AllowOnce, "why")
        assertEquals(Outcome.Failure(AnswerError.Key(KeyError.NotConfirmed(PersonCheckError.Cancelled))), refused)
        assertEquals(CardState.Pending, card { true }.state)
        assertTrue(hook.isAlive)
        assertEquals(Outcome.Success(Unit), desk.deny(id))
        assertTrue(""""behavior":"deny"""" in output(hook))
        assertEquals(listOf(AnswerKey.Deny), phone.keys.used)
    }

    @Test
    fun aChangedFileStopsTheAnswerBeforeAnythingIsSigned() = watched {
        val hook = ask(requestText())
        val id = card { it == CardState.Pending }.request.decision.id
        computer.config.resolve("familiar/allowed_signers").appendText("familiar-phone ssh-ed25519 AAAA x\n")
        assertEquals(Outcome.Failure(AnswerError.CardsOff), desk.answer(id, PersonAnswer.AllowOnce, "why"))
        assertEquals(emptyList(), phone.keys.used)
        computer.root.resolve("run/familiar/cancel/$id").writeText("")
        assertEquals("", output(hook))
    }

    /** Without a lease the hook asks nobody: the computer's own dialog is all there is. */
    @Test
    fun aComputerWithACommandBelowTheFloorGetsNoCard() {
        phone.isCliSupported.value = false
        watched {
            assertEquals("", output(ask(requestText())))
            assertEquals(emptyList(), desk.cards().first())
        }
    }

    @Test
    fun theComputerAnswersFirst() = watched {
        val hook = ask(requestText())
        card { it == CardState.Pending }
        conversation.calls("asks", "npm test")
        conversation.ends("asks")
        val went = computer.ask(command("PostToolUse"), requestText())
        assertEquals("", output(went))
        assertEquals(CardState.AnsweredOnComputer, card { it == CardState.AnsweredOnComputer }.state)
        assertEquals("", output(hook))
    }

    @Test
    fun twoRequestsGetTheirOwnAnswersInAnyOrder() = watched {
        val first = ask(requestText("one"))
        val one = card { it == CardState.Pending }.request.decision.id
        val second = ask(requestText("two"))
        val two = desk.pending().first { it.size == 2 }.last().id
        desk.answer(two, PersonAnswer.DenyWithReason("only one"), "why")
        assertTrue("only one" in output(second))
        desk.answer(one, PersonAnswer.AllowOnce, "why")
        assertTrue("\"allow\"" in output(first))
    }

    private val events get() = computer.root.resolve("home/.local/state/familiar/events.jsonl")

    /** Lines of a second session that works on, more than a new connection repeats. */
    private fun otherWork(): String = (1..400).joinToString("") {
        """{"v":1,"t":$it,"id":"-","what":"state","event":"PostToolUse","session":"$OTHER",""" +
            """"tool":"Bash","mode":"default","agent":"","input":"${"%064x".format(it)}"}""" + "\n"
    }

    private fun connectAgain(whileAway: () -> Unit) {
        phone.connections.current.value = emptyMap()
        whileAway()
        phone.connections.current.value = mapOf(ID to ConnectionState.Online(1))
    }

    @Test
    fun aRequestIsFoundAgainAfterMuchOtherWork() {
        val other = Phone(computer, state = phone.state, keys = phone.keys)
        val later = HookDesk(phone.connections, other.packages, tools)
        watched {
            val hook = ask(requestText())
            card { it == CardState.Pending }
            events.appendText(otherWork())
            // Another start of the app knows nothing but what the computer says.
            val watch = watch(later)
            val found = later.pending().first { it.isNotEmpty() }.single().id
            assertEquals(null, later.answer(found, PersonAnswer.Deny, "").errorOrNull())
            assertTrue(""""behavior":"deny"""" in output(hook))
            watch.cancelAndJoin()
        }
    }

    @Test
    fun aRequestThatTheComputerAnsweredWhileAwayDoesNotOpenAgain() = watched {
        val hook = ask(requestText())
        val id = card { it == CardState.Pending }.request.decision.id
        connectAgain {
            conversation.calls("asks", "npm test")
            conversation.ends("asks")
            computer.ask(command("PostToolUse"), requestText()).waitFor()
            events.appendText(otherWork())
        }
        assertEquals(CardState.AnsweredOnComputer, card { it == CardState.AnsweredOnComputer }.state)
        assertEquals(id, card { true }.request.decision.id)
        assertEquals("", output(hook))
    }

    @Test
    fun ofTwoEqualRequestsOnlyTheOneOnTheCardIsAnswered() = watched {
        val hooks = List(2) { ask(requestText()) }
        val ids = desk.pending().first { it.size == 2 }.map { it.id }
        assertEquals(null, desk.answer(ids.last(), PersonAnswer.AllowOnce, "why").errorOrNull())
        val open = desk.pending().first { it.size == 1 }.single()
        assertEquals(ids.first(), open.id)
        // One of the two hooks got the answer; the other one still waits for its own.
        assertEquals(null, desk.answer(open.id, PersonAnswer.Deny, "").errorOrNull())
        val outputs = hooks.map { output(it) }
        assertEquals(1, outputs.count { """"behavior":"allow"""" in it })
        assertEquals(1, outputs.count { """"behavior":"deny"""" in it })
    }

    /** A main agent and a sub-agent may run the same command, and a call may run without asking (DEC-228). */
    @Test
    fun theEndOfAnEqualCallClosesNoCardWhileAnotherOneIsOpen() = watched {
        val hook = ask(requestText())
        card { it == CardState.Pending }
        listOf("allowed before", "asks").forEach { conversation.calls(it, "npm test") }
        conversation.ends("allowed before")
        computer.ask(command("PostToolUse"), requestText()).waitFor()
        stays()
        assertTrue(hook.isAlive)
        conversation.ends("asks")
        assertEquals(CardState.AnsweredOnComputer, card { !it.isOpen }.state)
        assertEquals("", output(hook))
    }

    @Test
    fun theEndOfACallOfASubAgentClosesNoCardOfTheMainAgent() = watched {
        val hook = ask(requestText())
        card { it == CardState.Pending }
        conversation.calls("older", "npm test")
        conversation.ends("older")
        val ofSubAgent = requestText().replaceFirst("{", """{"agent_id":"agent-7",""")
        computer.ask(command("PostToolUse"), ofSubAgent).waitFor()
        stays()
        assertEquals(null, desk.answer(desk.pending().first().single().id, PersonAnswer.Deny, "").errorOrNull())
        assertTrue("\"deny\"" in output(hook))
    }

    @Test
    fun withoutProofInTheTranscriptACardStaysOpen() = watched {
        val hook = ask(requestText())
        card { it == CardState.Pending }
        conversation.calls("asks", "npm test")
        conversation.ends("asks")
        conversation.hidesALine()
        computer.ask(command("PostToolUse"), requestText()).waitFor()
        stays()
        // The end of the turn closes it: after that nothing of the turn can still ask.
        computer.ask(command("Stop"), requestText()).waitFor()
        card { !it.isOpen }
        assertEquals("", output(hook))
    }

    /** The event was read, and the card is still open: the mode, which every event brings, is the sign of it. */
    private suspend fun stays() {
        computer.ask(command("Notification"), requestText().replace("\"default\"", "\"plan\"")).waitFor()
        desk.modes().first { it.containsValue("plan") }
        assertEquals(1, desk.pending().first().size)
    }

    @Test
    fun aRequestThatIsTooLargeIsLeftToTheTerminal() = watched {
        val hook = ask(requestText("x".repeat(262_144)))
        assertEquals("", output(hook))
        assertEquals(1, desk.terminalOnly().first { it.isNotEmpty() }.size)
        assertEquals(emptyList(), desk.cards().first())
    }

    private companion object {
        val LIMIT = 40.seconds
        const val SESSION = "7b0c1a52-9f3e-4d21-8a77-0123456789ab"
        const val OTHER = "11111111-2222-4333-8444-555555555555"
        const val RULE = """[{"type":"addRules","rules":[{"toolName":"Bash","ruleContent":"npm test:*"}],""" +
            """"behavior":"allow","destination":"localSettings"}]"""
    }
}
