package com.vibeskoding.familiar.core.digest

/** An id that a prompt starts with, and the index in the prompt after the colon that follows it. */
internal class IdMatch(val id: String, val after: Int)

/**
 * A trie over the ids of the open questions (ASCII by the id format). [match] walks a prompt once: O(min(length of the
 * prompt, longest id)) however many ids are open; [insert] and [remove] are O(id). Memory follows the ids that are
 * open:
 * [remove] prunes the nodes only the removed id used.
 */
internal class IdTrie {
    private class Node {
        val next = HashMap<Char, Node>()
        var end = false
    }

    private val root = Node()

    fun insert(id: String) {
        var node = root
        for (char in id) node = node.next.getOrPut(char) { Node() }
        node.end = true
    }

    fun remove(id: String) {
        val path = ArrayList<Pair<Node, Char>>()
        var node = root
        for (char in id) {
            val child = node.next[char] ?: return
            path.add(node to char)
            node = child
        }
        node.end = false
        for ((parent, char) in path.asReversed()) {
            val child = parent.next[char]
            if (child == null || child.end || child.next.isNotEmpty()) break
            parent.next.remove(char)
        }
    }

    /** The longest id that [text] starts with at [from] and that spaces or tabs then a colon follow, or `null`. */
    fun match(text: String, from: Int): IdMatch? {
        var node = root
        var at = from
        var found: IdMatch? = null
        while (at < text.length) {
            node = node.next[text[at]] ?: break
            at++
            if (node.end) {
                var colon = at
                while (colon < text.length && (text[colon] == ' ' || text[colon] == '\t')) colon++
                if (text.getOrNull(colon) == ':') found = IdMatch(text.substring(from, at), colon + 1)
            }
        }
        return found
    }
}
