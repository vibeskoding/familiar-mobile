package com.vibeskoding.familiar.architecture.support

/** One comment, with the 1-based [line] it starts on. [doc] is true for KDoc blocks (`/** ... */`). */
internal data class Comment(val text: String, val line: Int, val doc: Boolean)

/** One string literal's content (without quotes) and the 1-based [line] it starts on. */
internal data class StringLiteral(val text: String, val line: Int)

/**
 * A Kotlin file split into three views.
 *
 * [code] has the same length and line structure as the source, with comment text and string contents replaced by
 * spaces, so a pattern search on it never matches inside a comment or a string and reported lines stay exact.
 */
internal data class LexedSource(val code: String, val comments: List<Comment>, val strings: List<StringLiteral>)

/**
 * Minimal Kotlin lexer for the source rules: it understands line and nested block comments, character literals,
 * ordinary and raw strings, and `${...}` templates (whose contents are code). O(n) time and space for n characters.
 */
internal object KotlinLexer {
    private enum class StringKind { Plain, Raw }

    fun lex(source: String): LexedSource = Scanner(source).run()

    private class Scanner(private val s: String) {
        private val code = StringBuilder(s)
        private val comments = mutableListOf<Comment>()
        private val strings = mutableListOf<StringLiteral>()
        private var i = 0
        private var line = 1

        fun run(): LexedSource {
            scanCode(untilClosingBrace = false)
            return LexedSource(code.toString(), comments, strings)
        }

        private fun blank(from: Int, to: Int) {
            for (k in from until to) if (code[k] != '\n') code.setCharAt(k, ' ')
        }

        private fun advance() {
            if (s[i] == '\n') line++
            i++
        }

        private fun startsWith(token: String) = s.startsWith(token, i)

        private fun scanCode(untilClosingBrace: Boolean) {
            var depth = 0
            while (i < s.length) {
                when {
                    startsWith("//") -> lineComment()

                    startsWith("/*") -> blockComment()

                    startsWith("\"\"\"") -> rawString()

                    s[i] == '"' -> string()

                    s[i] == '\'' -> character()

                    untilClosingBrace && s[i] == '{' -> {
                        depth++
                        advance()
                    }

                    untilClosingBrace && s[i] == '}' -> {
                        if (depth == 0) return
                        depth--
                        advance()
                    }

                    else -> advance()
                }
            }
        }

        private fun lineComment() {
            val start = i
            val startLine = line
            while (i < s.length && s[i] != '\n') i++
            comments += Comment(s.substring(start + 2, i), startLine, doc = false)
            blank(start, i)
        }

        private fun blockComment() {
            val start = i
            val startLine = line
            var nesting = 0
            while (i < s.length) {
                if (startsWith("/*")) {
                    nesting++
                    i += 2
                } else if (startsWith("*/")) {
                    nesting--
                    i += 2
                    if (nesting == 0) break
                } else {
                    advance()
                }
            }
            comments += Comment(
                s.substring(start + 2, (i - 2).coerceAtLeast(start + 2)),
                startLine,
                doc = s.startsWith("/**", start),
            )
            blank(start, i)
        }

        private fun character() {
            val start = i
            i++
            while (i < s.length && s[i] != '\'' && s[i] != '\n') i += if (s[i] == '\\') 2 else 1
            if (i < s.length && s[i] == '\'') i++
            blank(start + 1, (i - 1).coerceAtLeast(start + 1))
        }

        private fun string() {
            val startLine = line
            i++
            strings += StringLiteral(readBody(StringKind.Plain), startLine)
            if (i < s.length && s[i] == '"') i++
        }

        private fun rawString() {
            val startLine = line
            i += 3
            strings += StringLiteral(readBody(StringKind.Raw), startLine)
            if (i < s.length) i += 3
        }

        private fun atEnd(kind: StringKind): Boolean = if (kind ==
            StringKind.Raw
        ) {
            startsWith("\"\"\"")
        } else {
            s[i] == '"' || s[i] == '\n'
        }

        /**
         * Reads a string body up to its closing quote. Only the literal segments are blanked in [code]; a `${...}`
         * template is code and stays visible to the rules.
         */
        private fun readBody(kind: StringKind): String {
            val body = StringBuilder()
            var segment = i
            while (i < s.length && !atEnd(kind)) {
                if (startsWith("\${")) {
                    blank(segment, i)
                    i += 2
                    scanCode(untilClosingBrace = true)
                    if (i < s.length) i++
                    segment = i
                } else {
                    val escaped = kind == StringKind.Plain && s[i] == '\\'
                    body.append(s[i])
                    advance()
                    if (escaped && i < s.length) {
                        body.append(s[i])
                        advance()
                    }
                }
            }
            blank(segment, i)
            return body.toString()
        }
    }
}
