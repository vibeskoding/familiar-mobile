package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.core.approval.ApprovalRequest
import com.vibeskoding.familiar.core.approval.PersonAnswer
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.signing.hex
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.approval.AnswerError
import com.vibeskoding.familiar.host.approval.AnsweredRequest
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.files.FileError

/** Checks the computer's files, has the answer signed and writes it (architecture section 5.4). */
internal class AnswerSender(
    private val connections: HostConnections,
    private val packages: HostHookPackages,
    private val tools: DeskTools,
) {
    private val sealer = AnswerSealer(tools.keys, tools.sha256)

    /** Nothing is signed before the check passed, and nothing is written before the person was confirmed. */
    suspend fun send(request: ApprovalRequest, answer: PersonAnswer, reason: String): Outcome<Unit, AnswerError> =
        packages.verify(request.decision.session.computerId).mapError(AnswerError::Host).flatMap { seen ->
            if (seen.state.takesAnswers) {
                sealed(request, answer, seen, reason)
            } else {
                Outcome.Failure(AnswerError.CardsOff)
            }
        }

    private suspend fun sealed(
        request: ApprovalRequest,
        answer: PersonAnswer,
        seen: Verified,
        reason: String,
    ): Outcome<Unit, AnswerError> {
        val target = AnswerTarget(seen.record.manifest.hostId, seen.hostNow + VALID_S)
        return sealer.seal(request, answer, target, reason).mapError(::answerError).flatMap { sealed ->
            write(request, seen.record.place, sealed).map { tools.log.record(entryOf(request, answer, sealed)) }
        }
    }

    /** The first answer wins: a decision that is already there is never replaced. */
    private suspend fun write(
        request: ApprovalRequest,
        place: HookPlace,
        sealed: SealedAnswer,
    ): Outcome<Unit, AnswerError> =
        connections.link(request.decision.session.computerId).mapError(AnswerError::Host).flatMap { link ->
            link.files.replace(place.decision(request.decision.id), sealed.file, expectedSha256 = null)
                .map { }
                .mapError(::writeError)
        }

    private fun writeError(error: FileError): AnswerError = when (error) {
        FileError.Changed -> AnswerError.NotOpen

        is FileError.Host -> AnswerError.Host(error.cause)

        FileError.NoSpace, FileError.NotAllowed, FileError.NotFound ->
            AnswerError.Host(HostError.Failed("the answer could not be written"))
    }

    private fun answerError(error: SealError): AnswerError = when (error) {
        SealError.DoesNotFit -> AnswerError.DoesNotFit
        is SealError.Key -> AnswerError.Key(error.cause)
        is SealError.TooLong -> AnswerError.TooLong(error.maxBytes)
    }

    private fun entryOf(request: ApprovalRequest, answer: PersonAnswer, sealed: SealedAnswer) = AnsweredRequest(
        session = request.decision.session,
        tool = request.tool,
        inputHash = tools.sha256.hex(request.input),
        answer = answer,
        proof = sealed.proof,
        answeredAtMillis = tools.clock.nowMillis(),
    )

    private companion object {
        /** How long an answer is good after the check; the hook refuses more than 120 s. */
        const val VALID_S = 90L
    }
}
