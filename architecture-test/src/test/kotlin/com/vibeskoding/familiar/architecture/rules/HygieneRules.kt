package com.vibeskoding.familiar.architecture.rules

import com.lemonappdev.konsist.api.container.KoScope
import com.vibeskoding.familiar.architecture.support.Comment
import com.vibeskoding.familiar.architecture.support.KotlinLexer
import com.vibeskoding.familiar.architecture.support.ProjectSources
import com.vibeskoding.familiar.architecture.support.Violation

/** Source rules detekt does not have (TE-119): no commented-out code, and no suppression without a reason. */
internal object HygieneRules {
    private val codeKeywordLine = Regex(
        """^(val|var|fun|class|interface|object|import|package|return|if|else|for|while|when|try|catch|throw)\b""" +
            """.*[(){}=;].*""",
    )
    private val callLine = Regex("""^[A-Za-z_][A-Za-z0-9_.]*\(.*\)\s*$""")
    private val assignmentLine = Regex("""^[A-Za-z_][A-Za-z0-9_.]*\s*[-+*/]?=\s*\S.*$""")
    private val suppression = Regex("""@(file:)?Suppress(Warnings)?\b""")
    private const val REASON_MARK = "reason:"
    private const val CPD_SWITCH = "CPD-OFF"
    private const val MIN_REASON_LENGTH = 8

    /** True when a comment line reads like a line of Kotlin rather than a sentence. */
    fun looksLikeCode(commentText: String): Boolean {
        val text = commentText.trim()
        if (text.isEmpty() || text.startsWith(REASON_MARK)) return false
        return codeKeywordLine.matches(text) || callLine.matches(text) || assignmentLine.matches(text)
    }

    private fun codeLines(comment: Comment): List<Pair<Int, String>> = comment.text.lines().mapIndexed { offset, line ->
        comment.line + offset to line.trim().removePrefix("*").trim()
    }

    /** O(n) in the characters of the scope. */
    fun commentedOutCode(scope: KoScope): List<Violation> = scope.files.flatMap { file ->
        KotlinLexer.lex(file.text).comments.filter { !it.doc }.flatMap { comment ->
            codeLines(comment).filter { (_, text) -> looksLikeCode(text) }.map { (line, text) ->
                Violation("hygiene", "${ProjectSources.relative(file.path)}:$line", "commented-out code: '$text'")
            }
        }
    }

    private fun reasonIn(line: String?): Boolean {
        val marker = "// $REASON_MARK"
        val at = line?.indexOf(marker) ?: -1
        return line != null && at >= 0 && line.substring(at + marker.length).trim().length >= MIN_REASON_LENGTH
    }

    private fun hasReason(lines: List<String>, index: Int): Boolean =
        reasonIn(lines[index]) || (index > 0 && reasonIn(lines[index - 1]))

    /** A `@Suppress` needs `// reason: <why>` on its line or the line above (TE-119). O(L) for L lines per file. */
    fun suppressionsHaveReasons(scope: KoScope): List<Violation> = scope.files.flatMap { file ->
        val lines = file.text.lines()
        val lexed = KotlinLexer.lex(file.text)
        val where = ProjectSources.relative(file.path)
        val codeLines = lexed.code.lines()
        val annotations = codeLines.indices
            .filter { suppression.containsMatchIn(codeLines[it]) && !hasReason(lines, it) }
            .map { Violation("hygiene", "$where:${it + 1}", "suppression without '// reason: ...'") }
        val duplicateSwitches = lexed.comments
            .filter { it.text.contains(CPD_SWITCH) && !it.text.contains(REASON_MARK) }
            .map { Violation("hygiene", "$where:${it.line}", "$CPD_SWITCH without 'reason: ...'") }
        annotations + duplicateSwitches
    }
}
