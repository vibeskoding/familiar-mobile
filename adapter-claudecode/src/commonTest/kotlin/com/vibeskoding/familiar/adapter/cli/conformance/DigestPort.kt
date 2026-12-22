package com.vibeskoding.familiar.adapter.cli.conformance

import com.vibeskoding.familiar.core.digest.BlockResult
import com.vibeskoding.familiar.core.digest.DigestSession
import com.vibeskoding.familiar.core.digest.readDigestBlock
import com.vibeskoding.familiar.core.digest.readDigestMessage

/**
 * The corpus functions `digestParse`, `digestBlock` and `digestRows` for the Kotlin runner. A value that is not a
 * string
 * is not a digest text (the argument is any JSON value); the events of `digestRows` are read as FORMAT.md, "Digest",
 * says: an event that is no object, or has no known shape, is ignored.
 */
internal object DigestPort {
    fun parse(args: List<Json>): Observation =
        Observation.Ok(DigestOutput.block(args.getOrNull(0).asText()?.let(::readDigestBlock) ?: BlockResult.Unreadable))

    fun block(args: List<Json>): Observation = Observation.Ok(
        DigestOutput.message(readDigestMessage(args.getOrNull(0).asText())),
    )

    fun rows(args: List<Json>): Observation {
        val events = (args.getOrNull(0) as? Json.Arr)?.items ?: throw InputShapeException(
            "argument 0 must be an array of events",
        )
        val session = DigestSession()
        events.forEach { apply(session, it) }
        return Observation.Ok(DigestOutput.rows(session.counts(), session.rows()))
    }

    private fun apply(session: DigestSession, event: Json) {
        val fields = (event as? Json.Obj)?.fields ?: return
        val seen = fields["seen"] as? Json.Arr
        val sent = fields["sent"] as? Json.Obj
        when {
            seen != null -> seen.items.forEach { mark ->
                val pair = (mark as? Json.Obj)?.fields
                session.markSeen(pair.text("key"), pair.text("rev"))
            }

            sent != null -> session.markSent(sent.fields.text("key"), sent.fields.text("msg"))

            fields["role"].asText() == "assistant" -> session.addReply(fields.text("id"), fields["text"].asText())

            fields["role"].asText() == "user" -> session.addPrompt(
                fields["text"].asText(),
                own = fields["own"] == Json.Bool(true),
            )
        }
    }

    private fun Map<String, Json>?.text(name: String): String =
        this?.get(name).asText() ?: throw InputShapeException("event field $name must be a string")
}
