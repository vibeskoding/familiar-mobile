package com.vibeskoding.familiar.app.data.store.harness

import java.io.File

/** A labelled statement of a `.sq` file: one query or write the app runs. */
internal data class SqlQuery(
    val file: String,
    val name: String,
    val sql: String,
    /** The reason given in a `-- bounded:` comment above the label, or null when there is none (empty when blank). */
    val boundedReason: String?,
) {
    val id: String get() = "$file:$name"
}

/** A statement of a SQL file after comments are removed; [leadingComments] are the comment lines right above it. */
internal data class SqlStatement(val file: String, val text: String, val leadingComments: List<String>)

/** Reads the SQL the app is generated from, so a query cannot escape the harness by being left out of a list. */
internal object SqlSources {
    /** Gradle passes the directories that hold the `.sq` and `.sqm` files (and a seeded copy, for a gate self-test). */
    const val DIRECTORIES_PROPERTY: String = "familiar.store.sqlDirs"

    /** Gradle passes the directory of the `<n>.db` schema snapshots. */
    const val SCHEMA_PROPERTY: String = "familiar.store.schemaDir"

    private const val PREVIEW_LENGTH = 60
    private val label = Regex("""^([A-Za-z_][A-Za-z0-9_]*)\s*:\s*(.+)$""", RegexOption.DOT_MATCHES_ALL)
    private val bounded = Regex("""^bounded:\s*(.*)$""", RegexOption.IGNORE_CASE)
    private val definition = Regex(
        """^(CREATE\s+(UNIQUE\s+)?(TABLE|INDEX)\b|import\s+[\w.]+$)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    fun directories(): List<File> = requireNotNull(System.getProperty(DIRECTORIES_PROPERTY)) {
        "$DIRECTORIES_PROPERTY is not set; run the tests through Gradle"
    }.split(File.pathSeparator).filter { it.isNotBlank() }.map(::File)

    /** Every file with [extension] below the SQL directories, sorted by path. */
    fun files(extension: String): List<File> = directories()
        .flatMap { dir -> dir.walkTopDown().filter { it.isFile && it.extension == extension }.toList() }
        .sortedBy { it.path }

    /** The schema snapshot `<version>.db`, or null when it was never generated. */
    fun snapshot(version: Int): File? = requireNotNull(System.getProperty(SCHEMA_PROPERTY)) {
        "$SCHEMA_PROPERTY is not set; run the tests through Gradle"
    }.let { File(it, "$version.db") }.takeIf { it.isFile }

    /** Every labelled statement of every `.sq` file. A statement that is neither labelled nor a CREATE fails loudly. */
    fun queries(): List<SqlQuery> = files("sq").flatMap { queriesIn(it.name, it.readText()) }

    fun queriesIn(file: String, text: String): List<SqlQuery> =
        statements(file, text).mapNotNull { statement -> toQuery(file, statement) }

    private fun toQuery(file: String, statement: SqlStatement): SqlQuery? {
        val match = label.matchEntire(statement.text)
        return when {
            match != null -> SqlQuery(file, match.groupValues[1], match.groupValues[2].trim(), boundedReason(statement))

            definition.containsMatchIn(statement.text) -> null

            else -> error(
                "$file: not a labelled query, CREATE TABLE/INDEX or import (triggers need harness support): " +
                    statement.text.take(PREVIEW_LENGTH),
            )
        }
    }

    private fun boundedReason(statement: SqlStatement): String? =
        statement.leadingComments.firstNotNullOfOrNull { bounded.matchEntire(it)?.groupValues?.get(1)?.trim() }

    /** Splits [text] at `;` outside quotes and drops `--` comments; O(n) time and space for n characters. */
    fun statements(file: String, text: String): List<SqlStatement> = StatementScanner(file, text).scan()

    private class StatementScanner(private val file: String, private val text: String) {
        private val result = mutableListOf<SqlStatement>()
        private val body = StringBuilder()
        private val comments = mutableListOf<String>()
        private var quote: Char? = null
        private var index = 0

        fun scan(): List<SqlStatement> {
            while (index < text.length) {
                step(text[index])
            }
            emit()
            return result
        }

        private fun step(char: Char) {
            val open = quote
            when {
                open != null -> {
                    if (char == open) quote = null
                    take(char)
                }

                char == '\'' || char == '"' -> {
                    quote = char
                    take(char)
                }

                text.startsWith("--", index) -> comment()

                char == ';' -> {
                    emit()
                    index++
                }

                else -> take(char)
            }
        }

        private fun take(char: Char) {
            body.append(char)
            index++
        }

        private fun comment() {
            val end = text.indexOf('\n', index).let { if (it < 0) text.length else it }
            if (body.isBlank()) comments += text.substring(index + 2, end).trim()
            index = end
        }

        private fun emit() {
            val statement = body.toString().trim()
            if (statement.isNotEmpty()) result += SqlStatement(file, statement, comments.toList())
            body.clear()
            comments.clear()
        }
    }
}
