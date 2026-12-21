package com.vibeskoding.familiar.host.agent

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull

class AgentHostPortTest {
    private val id: SessionId = assertNotNull(SessionId.parse("abc123").getOrNull())

    /** A host with no capability: every operation that needs one reports it as unsupported, never throws. */
    private class BareHost : AgentHost {
        override val capabilities: CapabilitySet = CapabilitySet.NONE

        override suspend fun listSessions(): Outcome<List<AgentSession>, HostError> =
            Outcome.Failure(HostError.Unsupported(AgentCapability.JSON_SESSION_LIST))

        override suspend fun attach(id: SessionId): Outcome<AttachHandle, HostError> = Outcome.Failure(
            HostError.NotFound(id),
        )

        override fun transcriptSource(id: SessionId): TranscriptSource = TranscriptSource { emptyFlow() }

        override fun approvalChannel(): ApprovalChannel = object : ApprovalChannel {
            override fun requests(): Flow<Outcome<ApprovalRequest, HostError>> = emptyFlow()

            override suspend fun answer(requestId: String, answer: ApprovalAnswer): Outcome<Unit, HostError> =
                Outcome.Failure(HostError.Unsupported(AgentCapability.APPROVAL_HOOKS))
        }

        override suspend fun sendMessage(
            id: SessionId,
            text: String,
            delivery: MessageDelivery,
        ): Outcome<Unit, HostError> = if (delivery == MessageDelivery.Queued) {
            Outcome.Failure(HostError.Unsupported(AgentCapability.QUEUE_MESSAGE))
        } else {
            Outcome.Failure(HostError.NotConnected)
        }

        override suspend fun stop(id: SessionId): Outcome<Unit, HostError> = Outcome.Failure(HostError.TimedOut)

        override suspend fun remove(id: SessionId): Outcome<Unit, HostError> = Outcome.Failure(
            HostError.Rejected("busy"),
        )

        override suspend fun resume(id: SessionId): Outcome<Unit, HostError> = Outcome.Failure(HostError.Failed("gone"))
    }

    @Test
    fun anAdapterWithoutCapabilitiesReportsTypedFailuresOnEveryOperation() = runTest {
        val host: AgentHost = BareHost()
        assertEquals(Outcome.Failure(HostError.Unsupported(AgentCapability.JSON_SESSION_LIST)), host.listSessions())
        assertEquals(Outcome.Failure(HostError.NotFound(id)), host.attach(id))
        assertEquals(
            Outcome.Failure(HostError.Unsupported(AgentCapability.QUEUE_MESSAGE)),
            host.sendMessage(id, "hi", MessageDelivery.Queued),
        )
        assertEquals(Outcome.Failure(HostError.NotConnected), host.sendMessage(id, "hi", MessageDelivery.Immediate))
        assertEquals(Outcome.Failure(HostError.TimedOut), host.stop(id))
        assertEquals(Outcome.Failure(HostError.Rejected("busy")), host.remove(id))
        assertEquals(Outcome.Failure(HostError.Failed("gone")), host.resume(id))
        assertEquals(
            Outcome.Failure(HostError.Unsupported(AgentCapability.APPROVAL_HOOKS)),
            host.approvalChannel().answer("r1", ApprovalAnswer.Deny),
        )
    }

    @Test
    fun aTranscriptLineRejectsANegativeOffsetAndAcceptsZero() {
        assertEquals(0L, TranscriptLine(0L, "").offset)
        assertFailsWith<IllegalArgumentException> { TranscriptLine(-1L, "x") }
    }
}
