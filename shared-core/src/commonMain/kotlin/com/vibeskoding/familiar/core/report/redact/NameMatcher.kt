package com.vibeskoding.familiar.core.report.redact

/** What every run of spaces, line breaks, `_` and `-` between the parts of a name reads as. */
private const val GAP = ' '.code

/** No name starts here. */
internal const val NO_NAME = -1

/**
 * Finds many names in a text at once: Aho-Corasick over the reversed names, so that what ends a match in the automaton
 * starts it in the text. Case does not matter. With [isSeparated] any run of spaces, line breaks, `_` or `-` between
 * the parts of a name stands for any other.
 *
 * Building takes O(total length of the names) time and space, a search O(length of the text) and one step for each
 * shorter name at a start that the search refuses.
 */
internal class NameMatcher(names: List<String>, private val isSeparated: Boolean) {
    private class Node(val depth: Int) {
        val next = HashMap<Int, Node>(1)
        var fail: Node = this

        /** True where a whole name was read. */
        var isName = false

        /** The longest name that starts where this node's text starts, and the next shorter one. */
        var longest: Node? = null
        var shorter: Node? = null
    }

    /** The compared characters of a text and the range `[starts, ends)` of each. */
    private class Symbols(length: Int) {
        val codes = IntArray(length)
        val starts = IntArray(length)
        val ends = IntArray(length)
        var size = 0

        fun add(code: Int, start: Int) {
            codes[size] = code
            starts[size++] = start
        }
    }

    private val root = Node(depth = 0)

    init {
        names.forEach(::add)
        link()
    }

    /**
     * For each place of [text], the end of the longest name that starts there and that [isTaken] accepts, or [NO_NAME].
     */
    fun endsOf(text: String, isTaken: (start: Int, end: Int) -> Boolean): IntArray {
        val found = IntArray(text.length) { NO_NAME }
        if (root.next.isEmpty()) return found
        val symbols = symbolsOf(text)
        var node = root
        for (index in symbols.size - 1 downTo 0) {
            node = step(node, symbols.codes[index])
            val start = symbols.starts[index]
            found[start] = generateSequence(node.longest) { it.shorter }
                .map { symbols.ends[index + it.depth - 1] }
                .firstOrNull { isTaken(start, it) } ?: NO_NAME
        }
        return found
    }

    private fun symbolsOf(text: String): Symbols {
        val symbols = Symbols(text.length)
        var at = 0
        while (at < text.length) {
            val isPair = text[at].isHighSurrogate() && at + 1 < text.length && text[at + 1].isLowSurrogate()
            val code = if (isPair) joined(text[at], text[at + 1]) else codeOf(text[at])
            val isMoreGap = code == GAP && symbols.size > 0 && symbols.codes[symbols.size - 1] == GAP
            if (!(isSeparated && isMoreGap)) symbols.add(code, at)
            at += if (isPair) 2 else 1
            symbols.ends[symbols.size - 1] = at
        }
        return symbols
    }

    private fun codeOf(character: Char): Int =
        if (isSeparated && character.isSeparator()) GAP else character.uppercaseChar().lowercaseChar().code

    private fun add(name: String) {
        val symbols = symbolsOf(name)
        var from = 0
        var until = symbols.size
        if (isSeparated) {
            while (from < until && symbols.codes[from] == GAP) from++
            while (until > from && symbols.codes[until - 1] == GAP) until--
        }
        var node = root
        for (index in until - 1 downTo from) {
            val above = node
            node = above.next.getOrPut(symbols.codes[index]) { Node(above.depth + 1) }
        }
        node.isName = node !== root
    }

    private fun link() {
        val queue = ArrayDeque(listOf(root))
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            node.next.forEach { (code, child) ->
                child.fail = if (node === root) root else step(node.fail, code)
                child.longest = if (child.isName) child else child.fail.longest
                child.shorter = if (child.isName) child.fail.longest else null
                queue.addLast(child)
            }
        }
    }

    /** The node for [code] after [node], over the links to shorter texts. */
    private fun step(node: Node, code: Int): Node {
        var at = node
        while (at !== root && code !in at.next) at = at.fail
        return at.next[code] ?: root
    }
}

internal fun Char.isSeparator(): Boolean = isWhitespace() || this == '_' || this == '-'

private fun joined(high: Char, low: Char): Int =
    SUPPLEMENTARY + ((high - Char.MIN_HIGH_SURROGATE) shl SURROGATE_BITS) + (low - Char.MIN_LOW_SURROGATE)

private const val SUPPLEMENTARY = 0x10000
private const val SURROGATE_BITS = 10
