package com.vibeskoding.familiar.adapter.cli.conformance

import com.vibeskoding.familiar.core.digest.BlockNote
import com.vibeskoding.familiar.core.digest.BlockResult
import com.vibeskoding.familiar.core.digest.DigestCounts
import com.vibeskoding.familiar.core.digest.DigestDecision
import com.vibeskoding.familiar.core.digest.DigestItem
import com.vibeskoding.familiar.core.digest.DigestMessage
import com.vibeskoding.familiar.core.digest.DigestQuestion
import com.vibeskoding.familiar.core.digest.DigestRow
import com.vibeskoding.familiar.core.digest.InvalidItem
import com.vibeskoding.familiar.core.digest.RowBody

/** The results of the digest functions as corpus JSON (FORMAT.md, "Digest"). */
internal object DigestOutput {
    private const val LIST_TAG = "text"

    private fun text(value: String): Json = Json.Str(value)

    private fun number(value: Number): Json = Json.Num(value.toDouble())

    private fun flag(value: Boolean): Json = Json.Bool(value)

    private fun obj(vararg fields: Pair<String, Json?>): Json = Json.Obj(
        fields.mapNotNull { (key, value) -> value?.let { key to it } }.toMap(),
    )

    private fun items(items: List<DigestItem>): Json = Json.Arr(items.map(::item))

    private fun invalid(list: List<InvalidItem>): Json = Json.Arr(
        list.map { obj("index" to number(it.index), "field" to text(it.field), "reason" to text(it.reason.key)) },
    )

    private fun item(item: DigestItem): Json = when (item) {
        is DigestQuestion -> obj(
            "kind" to text("question"),
            "key" to text(item.key),
            "id" to text(item.id),
            "text" to text(item.text),
            "options" to Json.Arr(
                item.options.map {
                    obj(
                        "label" to text(it.label),
                        "recommended" to flag(it.recommended),
                        "safe" to flag(it.safe),
                    )
                },
            ),
        )

        is DigestDecision -> obj(
            "kind" to text("decision"),
            "key" to text(item.key),
            "n" to number(item.n),
            "text" to text(item.text),
            "undoable" to flag(item.undoable),
            "choice" to item.choice?.let(::text),
            "evidence" to item.evidence?.let(::text),
            "undoNote" to item.undoNote?.let(::text),
            "source" to if (item.fromList) text(LIST_TAG) else null,
        )
    }

    /** The result of `digestParse`: `{ status, version?, items, invalid, skipped }`. */
    fun block(result: BlockResult): Json = when (result) {
        is BlockResult.Items -> obj(
            "status" to text("ok"),
            "items" to items(result.items),
            "invalid" to invalid(result.invalid),
            "skipped" to number(result.skipped),
        )

        is BlockResult.OtherVersion -> none("version", "version" to number(result.version))

        BlockResult.Unreadable -> none("invalid")
    }

    private fun none(status: String, vararg extra: Pair<String, Json?>): Json = obj(
        "status" to text(status),
        *extra,
        "items" to Json.Arr(emptyList()),
        "invalid" to Json.Arr(emptyList()),
        "skipped" to number(0),
    )

    private fun note(note: BlockNote): Json = when (note) {
        is BlockNote.OtherVersion -> obj("status" to text("version"), "version" to number(note.version))
        BlockNote.Unreadable -> obj("status" to text("invalid"))
        BlockNote.Unclosed -> obj("status" to text("open"))
    }

    /** The result of `digestBlock`: `{ items, invalid, skipped, notes, source }`. */
    fun message(message: DigestMessage): Json = obj(
        "items" to items(message.items),
        "invalid" to invalid(message.invalid),
        "skipped" to number(message.skipped),
        "notes" to Json.Arr(message.notes.map(::note)),
        "source" to text(message.source.key),
    )

    private fun row(row: DigestRow): Json {
        val body = row.body
        return obj(
            "key" to text(row.key),
            "kind" to text(if (body is RowBody.Question) "question" else "decision"),
            "section" to text(row.section.key),
            "state" to text(row.state.key),
            "msg" to text(row.msg),
            "text" to text(row.text),
            "answer" to row.answer?.let(::text),
            "stale" to if (row.stale) flag(true) else null,
            "tag" to row.tag?.let(::text),
            "safe" to (body as? RowBody.Question)?.let { q -> Json.Arr(q.options.map { flag(it.safe) }) },
            "rec" to (body as? RowBody.Question)?.let { q -> Json.Arr(q.options.map { flag(it.recommended) }) },
            "sends" to (body as? RowBody.Question)?.let { q -> Json.Arr(q.options.map { text(it.send.orEmpty()) }) },
            "draft" to (body as? RowBody.Question)?.let { q -> Json.Arr(q.options.map { flag(it.needsComposer) }) },
            "undoText" to (body as? RowBody.Decision)?.let { text(it.undoText.orEmpty()) },
        )
    }

    /** The result of `digestRows`: `{ counts: { waiting, decided }, rows }`. */
    fun rows(counts: DigestCounts, rows: List<DigestRow>): Json = obj(
        "counts" to obj("waiting" to number(counts.waiting), "decided" to number(counts.decided)),
        "rows" to Json.Arr(rows.map(::row)),
    )
}
