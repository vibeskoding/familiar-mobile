package com.vibeskoding.familiar.core.digest

import com.vibeskoding.familiar.core.digest.DigestJson.Arr
import com.vibeskoding.familiar.core.digest.DigestJson.Bool
import com.vibeskoding.familiar.core.digest.DigestJson.Num
import com.vibeskoding.familiar.core.digest.DigestJson.Obj
import com.vibeskoding.familiar.core.digest.DigestJson.Text
import com.vibeskoding.familiar.core.text.isBlankJs

private const val SCHEMA_VERSION = 1.0
private const val MAX_SAFE_INTEGER = 9_007_199_254_740_991.0

private fun Double.isWholeNumber(): Boolean = isFinite() && this % 1.0 == 0.0

private fun Double.isSafeInteger(): Boolean = isWholeNumber() && this in -MAX_SAFE_INTEGER..MAX_SAFE_INTEGER

/** The outcome of reading one entry of `items`. */
internal sealed interface ItemOutcome {
    data class Read(val item: DigestItem) : ItemOutcome

    data class Dropped(val invalid: InvalidItem) : ItemOutcome

    data object Skipped : ItemOutcome
}

internal fun dropped(index: Int, field: String, reason: InvalidReason): ItemOutcome =
    ItemOutcome.Dropped(InvalidItem(index, field, reason))

/** A string that is present, absent (`null` or missing) or of another type. */
private sealed interface OptionalText {
    data object Absent : OptionalText

    data object WrongType : OptionalText

    data class Present(val value: String) : OptionalText
}

private fun optionalText(members: Map<String, DigestJson>, name: String): OptionalText =
    when (val value = members[name]) {
        null, DigestJson.Null -> OptionalText.Absent
        is Text -> OptionalText.Present(value.value)
        is Bool, is Num, is Arr, is Obj -> OptionalText.WrongType
    }

private fun OptionalText.orNull(): String? = (this as? OptionalText.Present)?.value

private fun readQuestion(members: Map<String, DigestJson>, index: Int): ItemOutcome {
    val id = (members["id"] as? Text)?.value?.takeIf(::isDigestId)
    val text = (members["text"] as? Text)?.value?.takeUnless { it.isBlankJs() }
    val options = readOptions(members["options"], index)
    return when {
        id == null -> dropped(index, "id", InvalidReason.Id)

        text == null -> dropped(index, "text", InvalidReason.Text)

        members["multi"] == Bool(true) -> dropped(index, "multi", InvalidReason.Multi)

        else -> when (options) {
            is OptionsOutcome.Failed -> options.outcome
            is OptionsOutcome.Options -> ItemOutcome.Read(DigestQuestion(id, text, options.options))
        }
    }
}

private fun readDecision(members: Map<String, DigestJson>, index: Int): ItemOutcome {
    val number = (members["n"] as? Num)?.value?.takeIf { it.isSafeInteger() && it >= 1.0 }?.toLong()
    val text = (members["text"] as? Text)?.value?.takeUnless { it.isBlankJs() }
    val optional = listOf("choice", "evidence", "undoNote").map { it to optionalText(members, it) }
    val undoable = members["undoable"]
    return when {
        number == null -> dropped(index, "n", InvalidReason.Number)

        text == null -> dropped(index, "text", InvalidReason.Text)

        optional.any { it.second == OptionalText.WrongType } ->
            dropped(index, optional.first { it.second == OptionalText.WrongType }.first, InvalidReason.Type)

        undoable != null && undoable !is Bool -> dropped(index, "undoable", InvalidReason.Type)

        else -> {
            val (choice, evidence, undoNote) = optional.map { it.second.orNull() }
            ItemOutcome.Read(DigestDecision(number, text, undoable != Bool(false), choice, evidence, undoNote))
        }
    }
}

private fun readItem(raw: DigestJson, index: Int): ItemOutcome {
    val members = (raw as? Obj)?.members
    val kind = (members?.get("kind") as? Text)?.value
    return when {
        members == null || kind == null -> dropped(index, "kind", InvalidReason.Kind)
        kind == "question" -> readQuestion(members, index)
        kind == "decision" -> readDecision(members, index)
        else -> ItemOutcome.Skipped
    }
}

/**
 * Reads the text of one `familiar-digest` block (JSON, [DigestJsonReader]). An item that fails a rule is dropped and
 * listed
 * in `invalid`; a kind other than `question` or `decision` is skipped and counted; a key that two items share is
 * ambiguous (a button could answer either), so every item with it is dropped and listed as a duplicate while the rest
 * of
 * the block stays. There is no cap on the size of the block, an id, a label, the number of items or of options.
 *
 * Time O(n) for n = text length (the reader is linear and each item is read once; a label is checked in O(length log
 * r));
 * space O(items).
 */
public fun readDigestBlock(text: String): BlockResult {
    val members = (DigestJsonReader.read(text) as? Obj)?.members
    val version = (members?.get("v") as? Num)?.value?.takeIf { it.isWholeNumber() }
    val items = (members?.get("items") as? Arr)?.items
    return when {
        members == null || version == null -> BlockResult.Unreadable

        // `v + 0.0` makes a negative zero 0: the corpus has one zero.
        version != SCHEMA_VERSION -> BlockResult.OtherVersion(version + 0.0)

        items == null -> BlockResult.Unreadable

        else -> readItems(items)
    }
}

private fun readItems(list: List<DigestJson>): BlockResult.Items {
    val invalid = ArrayList<InvalidItem>()
    val read = ArrayList<Pair<Int, DigestItem>>()
    var skipped = 0
    list.forEachIndexed { index, raw ->
        when (val outcome = readItem(raw, index)) {
            is ItemOutcome.Read -> read.add(index to outcome.item)
            is ItemOutcome.Dropped -> invalid.add(outcome.invalid)
            ItemOutcome.Skipped -> skipped++
        }
    }
    val uses = read.groupingBy { it.second.key }.eachCount()
    val (shared, kept) = read.partition { (uses[it.second.key] ?: 0) > 1 }
    shared.forEach { (index, _) -> invalid.add(InvalidItem(index, "key", InvalidReason.Duplicate)) }
    return BlockResult.Items(kept.map { it.second }, invalid.sortedBy { it.index }, skipped)
}
