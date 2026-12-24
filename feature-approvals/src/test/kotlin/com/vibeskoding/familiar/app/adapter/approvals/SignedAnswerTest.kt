package com.vibeskoding.familiar.app.adapter.approvals

import com.vibeskoding.familiar.adapter.cli.hooks.AnswerSealer
import com.vibeskoding.familiar.adapter.cli.hooks.AnswerTarget
import com.vibeskoding.familiar.adapter.cli.hooks.HookEvent
import com.vibeskoding.familiar.adapter.cli.hooks.RequestReader
import com.vibeskoding.familiar.adapter.cli.hooks.RequestTicket
import com.vibeskoding.familiar.adapter.cli.hooks.SealError
import com.vibeskoding.familiar.core.approval.PersonAnswer
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.security.AnswerKey
import com.vibeskoding.familiar.host.security.KeyError
import com.vibeskoding.familiar.host.security.PersonCheckError
import kotlinx.coroutines.test.runTest
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The phone's own bytes against the real hook and the real `ssh-keygen` (TE-51, TE-25). */
class SignedAnswerTest {
    private val keys = SoftwareKeys()
    private val computer = HookComputer(keys)
    private val sealer = AnswerSealer(keys, JvmSha256)

    @AfterTest
    fun close() = computer.close()

    private fun requestText(tool: String = "Bash", input: String = NPM, extra: String = "") =
        """{"session_id":"$SESSION","tool_name":"$tool","tool_input":$input$extra}"""

    private fun requestOf(asked: HookEvent.Asked, bytes: ByteArray) =
        assertNotNull(RequestReader(JvmSha256).read(RequestTicket(1, asked.id, 0), bytes))

    /** What the hook prints when the person gives [answer]. */
    private fun answered(
        stdin: String,
        answer: PersonAnswer,
        host: String = HookComputer.HOST_ID,
        tamper: (String) -> String = { it },
    ): String = computer.ask(stdin) { asked, bytes ->
        lateinit var file: String
        runTest {
            val target = AnswerTarget(host, Instant.now().epochSecond + VALID_S)
            val sealed = sealer.seal(requestOf(asked, bytes), answer, target, "why")
            file = checkNotNull(sealed.getOrNull()) { "$sealed" }.file.decodeToString()
        }
        tamper(file).encodeToByteArray()
    }

    private fun decision(text: String) =
        """{"hookSpecificOutput":{"hookEventName":"PermissionRequest","decision":{"behavior":$text}}}""" + "\n"

    @Test
    fun theHookAcceptsEveryAnswerOfTheCard() {
        assertEquals(decision(""""allow""""), answered(requestText(), PersonAnswer.AllowOnce))
        assertEquals(
            decision(""""deny","message":"The user denied this request.""""),
            answered(requestText(), PersonAnswer.Deny),
        )
        assertEquals(
            decision(""""deny","message":"Use \"pnpm\"\nünï 日本 🚧""""),
            answered(requestText(), PersonAnswer.DenyWithReason("""Use "pnpm"""" + "\nünï 日本 🚧")),
        )
        assertEquals(listOf(AnswerKey.Approve, AnswerKey.Deny, AnswerKey.Approve), keys.used)
    }

    @Test
    fun alwaysAllowReturnsTheProposalOfTheRequest() {
        val stdin = requestText(extra = ""","permission_suggestions":$RULE""")
        assertEquals(decision(""""allow","updatedPermissions":$RULE"""), answered(stdin, PersonAnswer.AlwaysAllow))
    }

    @Test
    fun answersAndPlansGoBackInTheInput() {
        val input = """{"questions":[{"question":"Which \"one\"?","options":[{"label":"Ä"}]}],"answers":{"old":"x"}}"""
        val answers = PersonAnswer.Answers(mapOf("Which \"one\"?" to "Ä, 日本"))
        assertEquals(
            decision(
                """"allow","updatedInput":{"questions":[{"question":"Which \"one\"?","options":[{"label":"Ä"}]}],""" +
                    """"answers":{"Which \"one\"?":"Ä, 日本"}}""",
            ),
            answered(requestText("AskUserQuestion", input), answers),
        )
        val plan = """{"plan":"# \"updatedPermissions\""}"""
        assertEquals(
            decision(""""allow","updatedInput":$plan"""),
            answered(requestText("ExitPlanMode", plan), PersonAnswer.ApprovePlan),
        )
    }

    @Test
    fun aChangedFileOrAnotherComputerPrintsNothing() {
        val other = HookComputer.HOST_ID.replace('6', '7')
        assertEquals("", answered(requestText(), PersonAnswer.AllowOnce, host = other))
        val reason = PersonAnswer.DenyWithReason("no")
        assertEquals("", answered(requestText(), reason) { it.replace("\"no\"", "\"on\"") })
        val renamed = answered(requestText(), PersonAnswer.Deny) { it.replace("familiar-deny", "familiar-decision") }
        assertEquals("", renamed)
    }

    @Test
    fun nothingIsSealedWhenItDoesNotFitOrNobodyConfirms() = runTest {
        val asked = RequestTicket(1, "0".repeat(ID_LENGTH), 0)
        val target = AnswerTarget(HookComputer.HOST_ID, 1)
        val tool = assertNotNull(RequestReader(JvmSha256).read(asked, requestText().encodeToByteArray()))
        val misfits = listOf(
            PersonAnswer.AlwaysAllow,
            PersonAnswer.ApprovePlan,
            PersonAnswer.DenyWithReason("  "),
            PersonAnswer.Answers(emptyMap()),
        )
        misfits.forEach { assertEquals(SealError.DoesNotFit, sealer.seal(tool, it, target, "").errorOrNull(), "$it") }
        val long = PersonAnswer.DenyWithReason("x".repeat(1_048_576))
        assertEquals(SealError.TooLong(1_048_576), sealer.seal(tool, long, target, "").errorOrNull())

        val cancelled = KeyError.NotConfirmed(PersonCheckError.Cancelled)
        keys.refusal = cancelled
        val refused = sealer.seal(tool, PersonAnswer.AllowOnce, target, "")
        assertEquals(Outcome.Failure(SealError.Key(cancelled)), refused)
        assertNotNull(sealer.seal(tool, PersonAnswer.Deny, target, "").getOrNull())
        assertEquals(listOf(AnswerKey.Deny), keys.used)
    }

    private companion object {
        const val SESSION = "7b0c1a52-9f3e-4d21-8a77-0123456789ab"
        const val NPM = """{"command":"npm test"}"""
        const val RULE = """[{"type":"addRules","rules":[{"toolName":"Bash","ruleContent":"npm test:*"}],""" +
            """"behavior":"allow","destination":"localSettings"}]"""
        const val VALID_S = 30
        const val ID_LENGTH = 32
    }
}
