package com.vibeskoding.familiar.core.report.redact

/** What was hidden, for the count beside the preview. */
public enum class HiddenKind {
    Secret,
    Key,
    Fingerprint,
    KeyFile,
    PushToken,
    PairingSecret,
    Host,
    Address,
    Name,
    Path,
    Email,
    Number,
    Remote,
    ChatLine,
    HiddenText,
}

/** The mark of a text that the person chose to hide. */
internal const val CHOSEN = "[hidden]"

private val kinds = mapOf(
    HIDDEN to HiddenKind.Secret,
    "[key]" to HiddenKind.Key,
    "[fingerprint]" to HiddenKind.Fingerprint,
    "[key file]" to HiddenKind.KeyFile,
    "[push token]" to HiddenKind.PushToken,
    "[pairing secret]" to HiddenKind.PairingSecret,
    "[host]" to HiddenKind.Host,
    "[ip]" to HiddenKind.Address,
    "[mac]" to HiddenKind.Address,
    "[user]" to HiddenKind.Name,
    "[computer]" to HiddenKind.Name,
    "[session]" to HiddenKind.Name,
    "[project]" to HiddenKind.Name,
    "[device]" to HiddenKind.Name,
    "[path]" to HiddenKind.Path,
    "~" to HiddenKind.Path,
    "[email]" to HiddenKind.Email,
    "[number]" to HiddenKind.Number,
    "[phone]" to HiddenKind.Number,
    "[remote]" to HiddenKind.Remote,
    ChatLines.MARK to HiddenKind.ChatLine,
    CHOSEN to HiddenKind.HiddenText,
)

/** A bare "~" stands for a home; the one in front of `/[path]` or `[user]` belongs to that mark. */
private val everyMark = compilePattern("""\[[a-z ]{2,20}\]|~(?!/\[path\]|\[user\])""")

/** A piece of a redacted text; the preview draws [isMark] as a chip. */
public data class TextPart(val text: String, val isMark: Boolean)

/** [text] cut at every mark in brackets. O(length). */
public fun partsOf(text: String): List<TextPart> = buildList {
    var read = 0
    everyMark.eachIn(text) { found ->
        if (found.value in kinds && found.value != "~") {
            if (found.start > read) add(TextPart(text.substring(read, found.start), isMark = false))
            add(TextPart(found.value, isMark = true))
            read = found.end
        }
    }
    if (read < text.length) add(TextPart(text.substring(read), isMark = false))
}

/** The words that [text] still shows, without marks, spaces and punctuation. */
internal fun shownWords(text: String): String =
    partsOf(text).filterNot { it.isMark }.joinToString("") { part -> part.text.filter(Char::isLetterOrDigit) }

/** How many marks of each kind [after] holds that [before] did not. */
internal fun hiddenBetween(before: String, after: String): Map<HiddenKind, Int> {
    val had = tallyOf(before)
    return tallyOf(after)
        .map { (mark, count) -> kinds.getValue(mark) to count - (had[mark] ?: 0) }
        .filter { (_, gained) -> gained > 0 }
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, gained) -> gained.sum() }
}

private fun tallyOf(text: String): Map<String, Int> {
    val counts = mutableMapOf<String, Int>()
    everyMark.eachIn(text) { found ->
        if (found.value in kinds) counts[found.value] = (counts[found.value] ?: 0) + 1
    }
    return counts
}
