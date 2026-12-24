package com.vibeskoding.familiar.core.computer

private const val LINE_END = '\n'.code.toByte()
private const val COMMENT = '#'
private const val QUOTE = '"'
private const val ESCAPE = '\\'
private val SPACES = Regex("""[ \t\r\n]+""")

/** How the name of a key type begins, the security keys included. */
private val KEY_TYPES = listOf("ssh-", "ecdsa-sha2-", "sk-ssh-", "sk-ecdsa-")

/** What came of taking this phone's key off a computer. Only [Removed] means that the key no longer signs in. */
public sealed interface KeyRemoval {
    /** The computer refuses the key now. */
    public data object Removed : KeyRemoval

    /** The key still signs in: under another comment, or from another key file than the usual one. */
    public data object StillSignsIn : KeyRemoval

    /** The lines of this phone are gone, but the computer could not be asked whether the key still signs in. */
    public data object Unchecked : KeyRemoval

    /** Somebody else wrote the file while it was saved; [backup] is where that version is kept on the computer. */
    public data class Conflict(public val backup: String) : KeyRemoval

    /** The computer could not be read or written; nothing changed. */
    public data object Failed : KeyRemoval
}

/**
 * An `authorized_keys` file without the lines of this phone: [remaining] is every other byte unchanged, [removed] how
 * many lines went. [otherStays] says that a line that stays holds the key of this phone, under another comment or
 * written in a way the app cannot read, so the key may still sign in.
 */
public class KeyFileWithout(public val remaining: ByteArray, public val removed: Int, public val otherStays: Boolean)

/**
 * Takes the lines with the key and the comment name of [phoneLine] out of [content] (US-009.2). Limits and the day in
 * the comment may differ, since the line can have been added more than once. O(size of the file).
 */
public fun withoutPhoneKey(content: ByteArray, phoneLine: String): KeyFileWithout {
    val phone = checkNotNull(keyOf(phoneLine)) { "the line of the phone has a type, a key and a comment" }
    var removed = 0
    var otherStays = false
    val kept = linesOf(content).filter { line ->
        val text = line.decodeToString().trim()
        val found = keyOf(text)
        val isOwn = found != null && found.type == phone.type && found.blob == phone.blob &&
            found.comment == phone.comment
        // A safety net beside the parser: whatever a line looks like, the key in it is not overlooked.
        val holdsTheKey = !text.startsWith(COMMENT) && phone.blob in text
        if (isOwn) removed++
        otherStays = otherStays || (!isOwn && holdsTheKey)
        !isOwn
    }
    val remaining = ByteArray(kept.sumOf { it.size })
    var at = 0
    for (line in kept) {
        line.copyInto(remaining, at)
        at += line.size
    }
    return KeyFileWithout(remaining, removed, otherStays)
}

private class KeyOnLine(val type: String, val blob: String, val comment: String)

/**
 * The key of one line, read as `sshd` reads it: an options field may stand first, and it ends at the first space
 * outside quotes. `null` for a comment line and for a line without a key.
 */
private fun keyOf(line: String): KeyOnLine? {
    val text = line.trim()
    if (text.isEmpty() || text.startsWith(COMMENT)) return null
    val fromKey = if (isKeyType(text)) text else text.substring(endOfOptions(text))
    val words = fromKey.split(SPACES).filter { it.isNotEmpty() }
    return if (words.size < 2 || !isKeyType(words[0])) {
        null
    } else {
        KeyOnLine(words[0], words[1], words.getOrElse(2) { "" })
    }
}

private fun isKeyType(text: String): Boolean = KEY_TYPES.any(text::startsWith)

/** Where the options of a line end; `\"` is a quote inside a value and opens or closes nothing. O(length). */
private fun endOfOptions(line: String): Int {
    var isQuoted = false
    var at = 0
    while (at < line.length && (isQuoted || !line[at].isWhitespace())) {
        if (line[at] == ESCAPE && line.getOrNull(at + 1) == QUOTE) {
            at++
        } else if (line[at] == QUOTE) {
            isQuoted = !isQuoted
        }
        at++
    }
    return at
}

/** Each line with its line end, so that joining them gives the file back byte for byte. */
private fun linesOf(content: ByteArray): List<ByteArray> {
    val ends = content.indices.filter { content[it] == LINE_END }.map { it + 1 }
    val cuts = (listOf(0) + ends + content.size).distinct()
    return cuts.zipWithNext { from, to -> content.copyOfRange(from, to) }
}
