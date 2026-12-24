package com.vibeskoding.familiar.core.render

/**
 * Which fenced block is a text for a document, shown as a card rather than as code (US-230.1). The word of the fence
 * decides first; `text` and a fence without a word only when the content is clearly prose. The rules are those of
 * familiar-vscode `renderers/document/detect.js`.
 */
public enum class DocumentKind { Email, Letter, Markdown, Text }

private val SUBJECT = Regex("""^subject: \S""", RegexOption.IGNORE_CASE)
private val GREETING = Regex(
    """^(?:dear|hi|hello|hey|halo|hai|yth\.?|kepada|selamat (?:pagi|siang|sore|malam))\b[^\n]{0,80}[,:]$""",
    RegexOption.IGNORE_CASE,
)

/** A line of code, a log, a tree or a table: an indent, a prompt, a statement, a box drawing character, a pipe row. */
private val CODE_LINE = Regex(
    listOf(
        """^(?:\t| {4})[ \t]*\S""",
        """^[ \t]*(?:[${'$'}>#] |[{}<]|//|/\*|import |from \S+ import |export |const |let |var )""",
        """^[ \t]*(?:function |def |class |SELECT )""",
        """[{};][ \t]*${'$'}""",
        """[\u2500-\u257F]""",
        """^[ \t]*\|.*\|""",
        """^\d{4}-\d{2}-\d{2}[T ]\d{2}:""",
    ).joinToString("|"),
    RegexOption.MULTILINE,
)

/** Characters that prose holds few of. */
private const val CODE_MARKS = "{}[]<>=;$\\|`^~"
private const val MAX_CODE_MARK_SHARE = 0.02
private const val MIN_LETTER_SHARE = 0.75

/** Words of a line that reads as a sentence. */
private const val SENTENCE_WORDS = 6

/** Sentences that make `text` prose without a sign of a message. */
private const val PROSE_SENTENCES = 2

private val SENTENCE_END = Regex("""[.!?…]["'”’)]?$""")
private val WORD_BREAK = Regex("""\s+""")

private class Prose(val opening: DocumentKind?, val sentences: Int)

private fun proseOf(text: String): Prose? {
    val lines = text.split('\n').map(String::trim).filter(String::isNotEmpty)
    val marks = text.count { it in CODE_MARKS }
    val letters = text.count { it.isLetter() || it.isWhitespace() || it.isMark() }
    val isMostlyWords =
        marks <= text.length * MAX_CODE_MARK_SHARE && letters >= text.length * MIN_LETTER_SHARE
    return if (lines.isNotEmpty() && isMostlyWords && !CODE_LINE.containsMatchIn(text)) read(lines) else null
}

private fun read(lines: List<String>): Prose {
    val first = lines.first()
    val opening = when {
        SUBJECT.containsMatchIn(first) -> DocumentKind.Email
        GREETING.matches(first) -> DocumentKind.Letter
        else -> null
    }
    val sentences = lines.count { SENTENCE_END.containsMatchIn(it) && it.split(WORD_BREAK).size >= SENTENCE_WORDS }
    return Prose(opening, sentences)
}

private fun Char.isMark(): Boolean = category == CharCategory.NON_SPACING_MARK ||
    category == CharCategory.COMBINING_SPACING_MARK || category == CharCategory.ENCLOSING_MARK

/** What [code] is as a document, or `null`: it stays a box of code. O(length). */
public fun documentKind(code: MarkdownBlock.Code): DocumentKind? {
    val word = code.language?.lowercase().orEmpty()
    return when (word) {
        "email" -> DocumentKind.Email

        "letter" -> DocumentKind.Letter

        "markdown", "md" -> DocumentKind.Markdown

        "text", "txt" -> proseOf(code.text)?.let { found ->
            DocumentKind.Text.takeIf { found.sentences >= if (found.opening != null) 1 else PROSE_SENTENCES }
        }

        "" -> proseOf(code.text)?.let { found -> found.opening?.takeIf { found.sentences > 0 } }

        else -> null
    }
}

/**
 * A card lays all of its text out at once, so a longer text stays a box of code, which a list lays out part by part.
 * Nothing of it is left out either way.
 */
private const val LONGEST_CARD_CHARS = 20_000

/** What [code] is shown as when it is a card; `null` for a box of code. */
public fun documentCard(code: MarkdownBlock.Code): DocumentKind? =
    if (code.text.length > LONGEST_CARD_CHARS) null else documentKind(code)

private val BLANK_LINES = Regex("""\n[ \t]*\n\s*""")

/** The paragraphs of a message as they were written: every line stays a line of its own. */
public fun messageBlocks(text: String): List<MarkdownBlock> =
    text.trim().split(BLANK_LINES).map { MarkdownBlock.Paragraph(RichLine(it)) }
