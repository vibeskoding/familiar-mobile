package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.adapter.cli.JsonTokens
import com.vibeskoding.familiar.adapter.cli.StrictJsonScanner

/**
 * A value of a JSON text with its place in it, so that a file can be edited as text and every other byte stays as it
 * is. [from] is the start of the member (its name) or of the value itself, [until] the index after the value.
 */
internal class JsonNode(val name: String?, val from: Int, private val valueFrom: Int, private val open: Char?) {
    var until: Int = from
        private set
    val children: MutableList<JsonNode> = mutableListOf()

    val isObject: Boolean get() = open == '{'
    val isArray: Boolean get() = open == '['

    /** The first index inside the brackets. */
    val inside: Int get() = valueFrom + 1

    fun child(name: String): JsonNode? = children.find { it.name == name }

    fun value(text: String): String = text.substring(valueFrom, until)

    companion object {
        /** The tree of [text], or null when it is not one JSON object or an object has a name twice. O(n). */
        fun of(text: String): JsonNode? {
            if (jsonMembers(text) == null) return null
            return TreeReader(text).read()
        }

        private class TreeReader(private val text: String) {
            private val open = ArrayDeque<JsonNode>()
            private var name: Pair<String, Int>? = null
            private var root: JsonNode? = null

            fun read(): JsonNode? {
                var at = 0
                while (at < text.length) at = step(at)
                return root
            }

            private fun step(at: Int): Int = when (val char = text[at]) {
                '{', '[' -> {
                    open.addLast(started(at, char))
                    at + 1
                }

                '}', ']' -> {
                    open.removeLast().until = at + 1
                    at + 1
                }

                '"' -> stringAt(at)

                ',', ':', ' ', '\t', '\r', '\n' -> at + 1

                else -> scalarAt(at)
            }

            private fun stringAt(at: Int): Int {
                val end = JsonTokens.stringEnd(text, at)
                val isName = open.last().isObject && name == null
                if (isName) name = text.substring(at + 1, end - 1) to at else started(at, null).until = end
                return end
            }

            private fun scalarAt(at: Int): Int {
                var end = at
                while (text[end] !in SCALAR_ENDS) end++
                started(at, null).until = end
                return end
            }

            private fun started(at: Int, bracket: Char?): JsonNode {
                val node = JsonNode(name?.first, name?.second ?: at, at, bracket)
                name = null
                open.lastOrNull()?.children?.add(node)
                if (root == null) root = node
                return node
            }
        }

        private const val SCALAR_ENDS = ",]} \t\r\n"
    }
}

/** True when [text] is one JSON document. */
internal fun isJson(text: String): Boolean = StrictJsonScanner(text).isValid()
