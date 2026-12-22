package com.vibeskoding.familiar.adapter.cli.conformance

import com.vibeskoding.familiar.core.digest.BlockResult
import com.vibeskoding.familiar.core.digest.DigestSession
import com.vibeskoding.familiar.core.digest.readDigestBlock
import com.vibeskoding.familiar.core.digest.readDigestMessage

/**
 * The corpus functions `digestParse`, `digestBlock` and `digestRows` for the Kotlin runner. A value that is not a
 * string is not a digest text (the argument is any JSON value). The events of `digestRows` are read as FORMAT.md,
 * "Decision digest", says: an argument that is not an array is an empty session, and an event of no known shape, or
 * without its required strings, is ignored; nothing here throws.
 */
internal object DigestPort {
    fun parse(args: List<Json>): Observation =
        Observation.Ok(DigestOutput.block(args.getOrNull(0).asText()?.let(::readDigestBlock) ?: BlockResult.Unreadable))

    fun block(args: List<Json>): Observation = Observation.Ok(
        DigestOutput.message(readDigestMessage(args.getOrNull(0).asText())),
    )

    fun rows(args: List<Json>): Observation {
        val events = (args.getOrNull(0) as? Json.Arr)?.items.orEmpty()
        val session = DigestSession()
        events.forEach { apply(session, it) }
        return Observation.Ok(DigestOutput.rows(session.counts(), session.rows()))
    }

    private fun apply(session: DigestSession, event: Json) {
        val fields = (event as? Json.Obj)?.fields ?: return
        val seen = fields["seen"] as? Json.Arr
        val sent = (fields["sent"] as? Json.Obj)?.fields
        val id = fields["id"].asText()
        when {
            seen != null -> seen.items.forEach { mark ->
                val pair = (mark as? Json.Obj)?.fields
                val key = pair?.get("key").asText()
                val rev = pair?.get("rev").asText()
                if (key != null && rev != null) session.markSeen(key, rev)
            }

            sent != null -> {
                val key = sent["key"].asText()
                val msg = sent["msg"].asText()
                if (key != null && msg != null) session.markSent(key, msg)
            }

            fields["role"].asText() == "assistant" -> if (id != null) session.addReply(id, fields["text"].asText())

            fields["role"].asText() == "user" -> session.addPrompt(
                fields["text"].asText(),
                own = fields["own"] == Json.Bool(true),
            )
        }
    }
}
