package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.core.approval.ApprovalRequest
import com.vibeskoding.familiar.core.approval.PersonAnswer
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.signing.P256PublicKey
import com.vibeskoding.familiar.core.signing.Sha256
import com.vibeskoding.familiar.core.signing.SshSignature
import com.vibeskoding.familiar.core.signing.hex
import com.vibeskoding.familiar.host.security.AnswerKey
import com.vibeskoding.familiar.host.security.ApprovalKeys
import com.vibeskoding.familiar.host.security.KeyError
import com.vibeskoding.familiar.host.security.PersonProof

/** Why an answer could not be sealed. In every case nothing was sent. */
public sealed interface SealError {
    /** The answer does not fit the request, such as a question that is not answered yet. */
    public data object DoesNotFit : SealError

    /** The answer is longer than the hook reads. */
    public data class TooLong(val maxBytes: Int) : SealError

    public data class Key(val cause: KeyError) : SealError
}

/** A decision file ready to be written, and how the person was confirmed for it. */
public class SealedAnswer(public val file: ByteArray, public val proof: PersonProof)

/** The computer an answer is for, and until when it is good, in epoch seconds of that computer's clock. */
public data class AnswerTarget(val hostId: String, val expiry: Long)

/** The names under which the two keys sign, also in the signers file of the computer. */
internal val AnswerKey.namespace: String
    get() = when (this) {
        AnswerKey.Approve -> "familiar-decision"
        AnswerKey.Deny -> "familiar-deny"
    }

/**
 * Turns the person's answer into the signed decision file of the hook protocol (TE-51). The signature covers the exact
 * bytes that the card showed, the request's id, the computer, the output and the expiry, so an answer is good for one
 * request on one computer for a short time.
 */
public class AnswerSealer(private val keys: ApprovalKeys, private val sha256: Sha256) {
    /** Seals [answer] for [target]; the system prompt shows [reason]. */
    public suspend fun seal(
        request: ApprovalRequest,
        answer: PersonAnswer,
        target: AnswerTarget,
        reason: String,
    ): Outcome<SealedAnswer, SealError> {
        val text = AnswerWriter.write(request, answer)
        return when {
            text == null -> Outcome.Failure(SealError.DoesNotFit)

            text.output.encodeToByteArray().size > MAX_OUTPUT_BYTES ->
                Outcome.Failure(SealError.TooLong(MAX_OUTPUT_BYTES))

            else -> sign(text, signedLines(request, text, target), target, reason).mapError(SealError::Key)
        }
    }

    private fun signedLines(request: ApprovalRequest, text: AnswerText, target: AnswerTarget): String {
        val head = listOf(VERSION, request.hash, request.decision.id, target.hostId, text.token)
        val tail = when (text.key) {
            AnswerKey.Approve -> listOf(changedHash(text), sha256.hex(text.output), target.expiry.toString())
            AnswerKey.Deny -> listOf(target.expiry.toString())
        }
        return (head + tail).joinToString("") { "$it\n" }
    }

    private suspend fun sign(
        text: AnswerText,
        lines: String,
        target: AnswerTarget,
        reason: String,
    ): Outcome<SealedAnswer, KeyError> {
        val namespace = text.key.namespace
        val data = SshSignature.textToSign(namespace, lines.encodeToByteArray(), sha256)
        return keys.publicKey(text.key).flatMap { public ->
            keys.sign(text.key, data, reason).flatMap { signed ->
                encoded(public, namespace, signed.der).map { signature ->
                    SealedAnswer(file(text, target, signature).encodeToByteArray(), signed.proof)
                }
            }
        }
    }

    private fun encoded(key: P256PublicKey, namespace: String, der: ByteArray): Outcome<String, KeyError> =
        SshSignature.encode(key, namespace, der)?.let { Outcome.Success(it) } ?: Outcome.Failure(KeyError.Unusable)

    private fun file(text: AnswerText, target: AnswerTarget, signature: String): String =
        listOf(VERSION, text.key.namespace, text.token, changedHash(text), target.expiry, signature, text.output)
            .joinToString("\n")

    private fun changedHash(text: AnswerText): String = text.changedInput?.let(sha256::hex) ?: "-"

    private companion object {
        const val VERSION = "v1"

        /** The most the hook reads of an output; it is held in the memory of a shell. */
        const val MAX_OUTPUT_BYTES = 1_048_576
    }
}
