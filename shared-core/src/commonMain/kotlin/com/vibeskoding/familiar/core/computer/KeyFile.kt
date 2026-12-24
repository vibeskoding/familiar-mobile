package com.vibeskoding.familiar.core.computer

private const val LINE_END = '\n'.code.toByte()
private const val COMMENT = '#'
private val SPACES = Regex("[ \\t\\r\\n]+")

/**
 * An `authorized_keys` file without the lines of this phone: [remaining] is every other byte unchanged, [removed] how
 * many lines went. [otherStays] says that the key is still there under another comment, so it still signs in.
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
        val found = keyOf(line.decodeToString())
        val isThisKey = found != null && found.type == phone.type && found.blob == phone.blob
        val isOwn = isThisKey && found.comment == phone.comment
        if (isOwn) removed++ else if (isThisKey) otherStays = true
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
 * The key of one line: after the options, a word that names the type, then the key and the first word of the comment.
 * `null` for a comment line and for a line without a key.
 */
private fun keyOf(line: String): KeyOnLine? {
    val words = line.split(SPACES).filter { it.isNotEmpty() }
    if (words.firstOrNull()?.startsWith(COMMENT) != false) return null
    val at = words.indexOfFirst { it.startsWith("ssh-") || it.startsWith("ecdsa-") }
    return if (at < 0 || at + 1 >= words.size) {
        null
    } else {
        KeyOnLine(words[at], words[at + 1], words.getOrElse(at + 2) { "" })
    }
}

/** Each line with its line end, so that joining them gives the file back byte for byte. */
private fun linesOf(content: ByteArray): List<ByteArray> {
    val ends = content.indices.filter { content[it] == LINE_END }.map { it + 1 }
    val cuts = (listOf(0) + ends + content.size).distinct()
    return cuts.zipWithNext { from, to -> content.copyOfRange(from, to) }
}
