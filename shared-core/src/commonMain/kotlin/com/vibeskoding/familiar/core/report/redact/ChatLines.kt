package com.vibeskoding.familiar.core.report.redact

/** A shorter line is no proof that it came from the chat. */
private const val MIN_LINE = 24

/** So many words in a row that stand in the chat are the chat, however its lines break. */
private const val WORDS_IN_A_ROW = 5

private const val FNV_OFFSET = -0x340d631b7bdddcdbL
private const val FNV_PRIME = 0x100000001b3L

private val word = compilePattern("""[\p{L}\p{N}]+""")

/**
 * What a pasted or retyped piece of chat is recognised by: a hash of every line and of every [WORDS_IN_A_ROW] words. It
 * holds no text, and two texts with one hash only hide more. Time and space O(total length of the texts).
 */
public class ChatLines(texts: Sequence<String>) {
    private val lines: LongArray
    private val runs: LongArray

    init {
        val lineHashes = HashCollector()
        val runHashes = HashCollector()
        texts.map(::plainWords).forEach { text ->
            text.lineSequence().forEach { line -> lineHash(line)?.let(lineHashes::add) }
            wordsOf(text).runs().forEach { runHashes.add(it.hash) }
        }
        lines = lineHashes.sorted()
        runs = runHashes.sorted()
    }

    /** The parts of [form] that stand in the chat. */
    internal fun foundIn(form: FormText): List<Taken> = linesIn(form) + runsIn(form)

    private fun linesIn(form: FormText): List<Taken> {
        if (lines.isEmpty()) return emptyList()
        var start = 0
        return form.text.split('\n').mapNotNull { line ->
            val from = start
            start += line.length + 1
            lineHash(line)?.takeIf { it in lines }?.let { form.taken(from, from + line.length, MARK) }
        }
    }

    private fun runsIn(form: FormText): List<Taken> {
        if (runs.isEmpty()) return emptyList()
        return wordsOf(form.text).runs().filter { it.hash in runs }.map { form.taken(it.start, it.end, MARK) }.toList()
    }

    private operator fun LongArray.contains(hash: Long): Boolean = binarySearched(hash)

    public companion object {
        internal const val MARK = "[chat text]"
        public val none: ChatLines = ChatLines(emptySequence())
    }
}

private class ChatWord(val start: Int, val end: Int, val text: String)

private class WordRun(val start: Int, val end: Int, val hash: Long)

private fun wordsOf(text: String): List<ChatWord> = buildList {
    word.eachIn(text) { add(ChatWord(it.start, it.end, it.value.lowercase())) }
}

private fun List<ChatWord>.runs(): Sequence<WordRun> = asSequence().windowed(WORDS_IN_A_ROW).map { words ->
    val hash = words.fold(FNV_OFFSET) { before, each -> hashOf("${each.text} ", before) }
    WordRun(words.first().start, words.last().end, hash)
}

private fun lineHash(line: String): Long? =
    line.trim().split(spaces).joinToString(" ").takeIf { it.length >= MIN_LINE }?.let(::hashOf)

private val spaces = Regex("""\s+""")

/** FNV-1a over the characters of [text], going on from [start]. */
private fun hashOf(text: String, start: Long = FNV_OFFSET): Long =
    text.fold(start) { hash, character -> (hash xor character.code.toLong()) * FNV_PRIME }

/** Collects hashes without an object for each. */
private class HashCollector {
    private var hashes = LongArray(FIRST_SIZE)
    private var size = 0

    fun add(hash: Long) {
        if (size == hashes.size) hashes = hashes.copyOf(size * 2)
        hashes[size++] = hash
    }

    fun sorted(): LongArray = hashes.copyOf(size).apply { sort() }

    private companion object {
        const val FIRST_SIZE = 64
    }
}

private fun LongArray.binarySearched(hash: Long): Boolean {
    var low = 0
    var high = lastIndex
    while (low <= high) {
        val middle = (low + high) ushr 1
        when {
            this[middle] < hash -> low = middle + 1
            this[middle] > hash -> high = middle - 1
            else -> return true
        }
    }
    return false
}
