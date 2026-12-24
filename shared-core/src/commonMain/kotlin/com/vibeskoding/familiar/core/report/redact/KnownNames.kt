package com.vibeskoding.familiar.core.report.redact

/** What a name on this phone belongs to, with the [mark] that takes its place. */
public enum class NameKind(internal val mark: String) {
    Computer("[computer]"),
    User("[user]"),
    Host("[host]"),
    Project("[project]"),
    Path("[path]"),
    Session("[session]"),
    Device("[device]"),
}

/** A name that a report must not carry. */
public data class KnownName(val text: String, val kind: NameKind)

/**
 * The names this phone knows and the chat it holds. Building it reads all of them once, and any number of texts are
 * read with it.
 */
public class KnownNames(names: List<KnownName>, chat: ChatLines = ChatLines.none) {
    private val spelled: List<KnownName> = names
        .map { it.copy(text = plainWords(it.text).trim()) }
        .filter { it.text.isNotEmpty() }
    private val long = LongNames(spelled.filter { it.text.length >= MIN_NAME })
    private val short = ShortNames(spelled.filter { it.text.length < MIN_NAME })

    internal val chatLines: ChatLines = chat
    internal val finders: List<NameFinder> = listOf(long, short)

    /** The names whose end is a place where noise was removed. O(length). */
    internal fun atNoise(form: FormText): List<Taken> =
        if (form.seams.isEmpty()) emptyList() else long.betweenNoise(form)

    /** The same names without the chat, for text that the app itself wrote. */
    internal fun withoutChat(): KnownNames = KnownNames(spelled)

    public companion object {
        public val none: KnownNames = KnownNames(emptyList())
    }
}

/** Finds names in a text: whole words, or words that start where noise was removed. */
internal abstract class NameFinder : Finder {
    protected abstract fun markOf(found: String): String

    /** For each place the end of the name there, or [NO_NAME]. At a seam nothing before the place counts. */
    protected abstract fun endsOf(text: String, isAtSeam: Boolean): IntArray

    override fun editsOf(text: String): List<TextEdit> {
        val ends = endsOf(text, isAtSeam = false)
        return buildList {
            var at = 0
            while (at < text.length) {
                val end = ends[at]
                if (end != NO_NAME) add(TextEdit(at, end, markOf(text.substring(at, end)), head = 0, tail = 0))
                at = maxOf(end, at + 1)
            }
        }
    }

    /** The names that start where noise was removed. O(length). */
    fun atSeams(form: FormText): List<Taken> {
        if (form.seams.isEmpty()) return emptyList()
        val ends = endsOf(form.text, isAtSeam = true)
        var done = 0
        return form.seams.mapNotNull { seam ->
            val end = ends[seam]
            if (seam < done || end == NO_NAME) return@mapNotNull null
            done = end
            form.taken(seam, end, markOf(form.text.substring(seam, end)))
        }
    }
}

/** Names of three characters or more, found wherever they stand as a word and however their parts are joined. */
private class LongNames(names: List<KnownName>) : NameFinder() {
    private val marks: Map<String, String> = names.reversed().associate { spelling(it.text) to it.kind.mark } - ""
    private val words = NameMatcher(marks.keys.filterNot(quad::matches), isSeparated = true)

    /** Known addresses: never a part of a longer number, but also right behind a "v" or in front of a letter. */
    private val quads = NameMatcher(marks.keys.filter(quad::matches), isSeparated = true)

    override fun markOf(found: String): String = marks[spelling(found)] ?: "[hidden]"

    override fun endsOf(text: String, isAtSeam: Boolean): IntArray {
        val found = words.endsOf(text) { start, end ->
            !text.isWordAt(end) && (isAtSeam || !text.isWordAt(start - 1))
        }
        val addresses = quads.endsOf(text) { start, end ->
            !text.isDigitAt(end) && (isAtSeam || !text.isDigitAt(start - 1))
        }
        return IntArray(text.length) { if (found[it] == NO_NAME) addresses[it] else found[it] }
    }

    /**
     * One kind of noise can join a name at one place and separate it at another, which no form reads; so a name also
     * counts when noise stood at either of its ends.
     */
    fun betweenNoise(form: FormText): List<Taken> {
        val text = form.text
        val ends = words.endsOf(text) { _, _ -> true }
        return ends.indices.filter { start ->
            val end = ends[start]
            end != NO_NAME && (form.isSeam(start) || !text.isWordAt(start - 1)) &&
                (form.isSeam(end) || !text.isWordAt(end))
        }.map { form.taken(it, ends[it], markOf(text.substring(it, ends[it]))) }
    }
}

/** Names of one or two characters, hidden only where they are used as a name: "as ci", "ci@host", never "ci tools". */
private class ShortNames(names: List<KnownName>) : NameFinder() {
    private val marks: Map<String, String> = names.reversed().associate { sameCase(it.text) to it.kind.mark }
    private val matcher = NameMatcher(marks.keys.toList(), isSeparated = false)

    override fun markOf(found: String): String = marks[sameCase(found)] ?: "[hidden]"

    override fun endsOf(text: String, isAtSeam: Boolean): IntArray = matcher.endsOf(text) { start, end ->
        val isBeforeAt = text.getOrNull(end) == '@'
        when {
            isAtSeam -> isBeforeAt
            isBeforeAt && !text.isPartOfNameAt(start - 1) -> true
            else -> text.isAfterUserWord(start) && !text.isWordAt(end)
        }
    }
}

private val quad = Regex("""[0-9]{1,3}(?:\.[0-9]{1,3}){3}""")

private fun sameCase(text: String): String = text.map { it.uppercaseChar().lowercaseChar() }.joinToString("")

/** A name in the one spelling of all that mean it. */
private fun spelling(name: String): String = buildString {
    sameCase(name).forEach { character ->
        when {
            !character.isSeparator() -> append(character)
            isNotEmpty() && last() != ' ' -> append(' ')
        }
    }
}.trimEnd()

private fun String.isDigitAt(index: Int): Boolean = getOrNull(index) in '0'..'9'

private fun String.isWordAt(index: Int): Boolean =
    getOrNull(index)?.let { it == '_' || it.isLetter() || it.category.isNumber() } ?: false

private fun CharCategory.isNumber(): Boolean =
    this == CharCategory.DECIMAL_DIGIT_NUMBER || this == CharCategory.LETTER_NUMBER || this == CharCategory.OTHER_NUMBER

private fun String.isPartOfNameAt(index: Int): Boolean =
    isWordAt(index) || getOrNull(index) == '.' || getOrNull(index) == '-'

private val userWords = listOf("user", "as", "account", "login", "-l", "-u", "--user")
private const val MAX_SPACES = 4

/** True after a word that a user name follows, such as "as " or "--user ". */
private fun String.isAfterUserWord(start: Int): Boolean {
    var end = start
    while (end > 0 && start - end < MAX_SPACES && this[end - 1] in " \t") end--
    return end < start && userWords.any { word ->
        val from = end - word.length
        regionMatches(from, word, 0, word.length, ignoreCase = true) &&
            getOrNull(from - 1)?.let { it.isAsciiWord() || it == '_' || it == '-' } != true
    }
}
