package com.vibeskoding.familiar.core.render

/** A spreadsheet may take a cell that starts like this, also after blanks or quotes, for a formula. */
private val FORMULA_START = Regex("""^[\s\p{Z}\uFEFF"]*[=+\-@\uFF1D\uFF0B\uFF0D\uFF20]""")
private val PLAIN_NUMBER = Regex("""^[\s\p{Z}]*+[+-]?\d++(?:[.,]\d++)*+%?[\s\p{Z}]*+$""")
private val LONE_SIGN = Regex("""^[\s\p{Z}]*[=+\-@][\s\p{Z}]*$""")

/** Put before a formula, it makes the cell plain text (US-230.3). */
internal const val TEXT_MARK = "'"

/** [cell] so that no spreadsheet runs it; a plain number and a lone sign run nothing and stay. O(length). */
public fun formulaSafe(cell: String): String {
    val isFormula = FORMULA_START.containsMatchIn(cell) && !PLAIN_NUMBER.matches(cell) && !LONE_SIGN.matches(cell)
    return if (isFormula) TEXT_MARK + cell else cell
}

/** What can stand between the start of a field and its formula. */
private fun isBeforeASign(character: Char): Boolean =
    character.isWhitespace() || character == '"' || character == '\uFEFF'

/** What separates the fields of a line in one spreadsheet or another, and the marks a formula may hide behind. */
internal class Edges(val delimiters: CharArray, val marks: String)

/** A spreadsheet splits at one of these: which one depends on the settings of the person. */
internal val CELL_EDGES = Edges(charArrayOf(';', ',', '\t'), marks = "")

/** A Markdown line splits at its pipes too, and a cell may open with the marks of bold, code or a link. */
internal val MARKDOWN_EDGES = Edges(charArrayOf(';', ',', '\t', '|'), marks = "`*_~[\\")

private val FORMULA_SIGNS = charArrayOf('=', '+', '-', '@', '\uFF1D', '\uFF0B', '\uFF0D', '\uFF20')

/**
 * [line] so that no field of it starts a formula, whichever of the delimiters a spreadsheet splits it at, also inside a
 * cell or a quoted one: the apostrophe goes before the sign and its marks. A pipe after a backslash is part of its
 * cell. O(length).
 */
internal fun safeFields(line: String, edges: Edges): String {
    val places = BooleanArray(line.length)
    for (delimiter in edges.delimiters) {
        var from = 0
        while (from <= line.length) {
            val end = line.edgeFrom(delimiter, from)
            val place = line.formulaPlace(from, end, edges.marks)
            if (place != null) places[place] = true
            from = end + 1
        }
    }
    if (places.none { it }) return line
    return buildString {
        line.forEachIndexed { index, character ->
            if (places[index]) append(TEXT_MARK)
            append(character)
        }
    }
}

/** The next [delimiter] that ends a field at or after [from], or the end of the line. */
private fun String.edgeFrom(delimiter: Char, from: Int): Int {
    var at = indexOf(delimiter, from)
    while (delimiter == '|' && at > 0 && this[at - 1] == '\\') at = indexOf(delimiter, at + 1)
    return if (at < 0) length else at
}

/** Where the apostrophe of the field between [from] and [end] goes, or `null` when the field runs nothing. */
private fun String.formulaPlace(from: Int, end: Int, marks: String): Int? {
    var start = from
    while (start < end && isBeforeASign(this[start])) start++
    var sign = start
    while (sign < end && (isBeforeASign(this[sign]) || this[sign] in marks)) sign++
    if (sign >= end || this[sign] !in FORMULA_SIGNS) return null
    val text = substring(sign, end).trimEnd { isBeforeASign(it) || it in marks }
    return start.takeIf { formulaSafe(text) != text }
}

/** The fence words whose lines a spreadsheet takes apart when they are pasted into it. */
private val TABLE_LANGUAGES = setOf("csv", "tsv")

/** The name a fence starts with: in `csv,x` or `csv{.wide}` it is `csv`. */
private val FENCE_WORD = Regex("""^[A-Za-z0-9_-]*+""")

private val LINE_END = Regex("""\r\n|\r|\n""")

/** The word of a fence that says [language], in small letters. */
internal fun fenceWord(language: String?): String =
    FENCE_WORD.find(language.orEmpty().trim())?.value.orEmpty().lowercase()

internal fun isTableSource(language: String?): Boolean = fenceWord(language) in TABLE_LANGUAGES

/** [text] with every field of every line made text; each line keeps its end, whichever of the three it is. */
internal fun safeLines(text: String): String {
    val safe = StringBuilder()
    var from = 0
    for (end in LINE_END.findAll(text)) {
        safe.append(safeFields(text.substring(from, end.range.first), CELL_EDGES)).append(end.value)
        from = end.range.last + 1
    }
    return safe.append(safeFields(text.substring(from), CELL_EDGES)).toString()
}

/**
 * The [text] of a block of code as it is copied. That of a CSV or TSV block has every field made text (US-230.3), line
 * by line and without reading it as a table, so an unclosed quote or any other fault changes nothing about it. Other
 * code stays as written. O(length).
 */
public fun spreadsheetSafe(language: String?, text: String): String =
    if (isTableSource(language)) safeLines(text) else text
