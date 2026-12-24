package com.vibeskoding.familiar.core.report.redact

/** What takes the place of a secret. */
internal const val HIDDEN = "[redacted]"

/** A mark in a replacement; what stands before and after it is text that is kept. */
private val mark = compilePattern("""\[[a-z -]{2,20}\]|~""")
private val group = compilePattern("""\{([0-9])\}""")

/** The range `[start, end)` that [text] replaces; its first [head] and last [tail] characters are kept text. */
internal class TextEdit(val start: Int, val end: Int, val text: String, val head: Int, val tail: Int)

/** Something that finds what must go. */
internal fun interface Finder {
    /** What to take out of [text], from left to right and without overlap. */
    fun editsOf(text: String): List<TextEdit>
}

/** What takes the place of one match, or null when the match stays. */
internal fun interface Replacing {
    fun of(found: Found): Replacement?
}

/** [text] with where its last mark stands; everything outside the mark is kept text. */
internal class Replacement(val text: String, private val markStart: Int, private val markEnd: Int) {
    /** The change of [value], which stands at [start], or null when nothing changes. */
    fun at(start: Int, value: String): TextEdit? {
        if (text == value) return null
        val head = sharedStart(value, markStart)
        val tail = sharedEnd(value, minOf(text.length - markEnd, value.length - head))
        return TextEdit(start, start + value.length, text, head, tail)
    }

    private fun sharedStart(value: String, limit: Int): Int {
        var count = 0
        while (count < limit && count < value.length && value[count] == text[count]) count++
        return count
    }

    private fun sharedEnd(value: String, limit: Int): Int {
        var count = 0
        while (count < limit && value[value.lastIndex - count] == text[text.lastIndex - count]) count++
        return count
    }

    companion object {
        /** [template] is kept text around one mark; without a mark all of it is new. */
        fun around(template: String): Replacement {
            var start = 0
            var end = template.length
            mark.eachIn(template) {
                start = it.start
                end = it.end
            }
            return Replacement(template, start, end)
        }
    }
}

/** A pattern with what takes its place. */
internal class Rule(
    source: String,
    flags: String,
    /** One of them stands in every match; empty when nobody named any. */
    private val oneOf: List<String> = emptyList(),
    private val replacing: Replacing,
) : Finder {
    private val syntax = SharedSyntax(source, isMultiline = 'm' in flags)
    private val ignoresCase = 'i' in flags
    private val pattern = compilePattern(syntax.portable(), ignoresCase)
    private val required = PatternParts(source).requiredCharacters().toSet()

    /** Finds the pattern also where nothing before it says that a word starts. */
    private val anywhere by lazy { compilePattern(syntax.withoutEdges(), ignoresCase) }

    override fun editsOf(text: String): List<TextEdit> = if (!mayMatchIn(text)) {
        emptyList()
    } else {
        buildList { pattern.eachIn(text) { found -> replacing.of(found)?.at(found.start, found.value)?.let(::add) } }
    }

    /** Most rules need a character that most texts do not hold; looking for it costs far less than the pattern. */
    private fun mayMatchIn(text: String): Boolean =
        required.all { text.contains(it, ignoresCase) } && (oneOf.isEmpty() || oneOf.any { it in text })

    /** Where in [text] a match may start at or after a place, whatever stands before it; -1 when nowhere. */
    fun startsIn(text: String): (from: Int) -> Int = if (mayMatchIn(text)) anywhere.startsIn(text) else ({ -1 })

    /** Reads one part of a text after the other: the end of the match at its start, and what changes there. */
    fun atStarts(): (CharSequence) -> StartMatch? {
        val reader = pattern.atStarts()
        return { part -> reader(part)?.let { StartMatch(it.end, replacing.of(it)?.at(0, it.value)) } }
    }
}

/** A match at the start of a part; [edit] is null when the match stays. */
internal class StartMatch(val end: Int, val edit: TextEdit?)

/** Rules that run one after the other over the same text, each on what the one before left. */
internal class RuleClass(val id: String, val rules: List<Rule>) {
    constructor(id: String, vararg rules: Rule) : this(id, rules.asList())
}

/** [template] in place of each match; `{1}` is the text of a group, and `[...]` or `~` the mark. */
internal fun rule(source: String, template: String): Rule = rule(source, "", template)

/** [flags] are those of JavaScript: `i` for any case, `m` for lines. */
internal fun rule(source: String, flags: String, template: String): Rule {
    val fixed = if (group.isIn(template)) null else Replacement.around(template)
    return Rule(source, flags) { found -> fixed ?: Replacement.around(filled(template, found)) }
}

/** [HIDDEN] in place of each match that [isSecret] says is one. */
internal fun ruleWhen(source: String, isSecret: (String) -> Boolean): Rule = ruleWhen(source, "", HIDDEN, isSecret)

internal fun ruleWhen(source: String, flags: String, mark: String, isPrivate: (String) -> Boolean): Rule {
    val replacement = Replacement.around(mark)
    return Rule(source, flags) { found -> replacement.takeIf { isPrivate(found.value) } }
}

/** Another spelling of each match, with nothing taken out. */
internal fun respell(source: String, spelling: (String) -> String): Rule =
    Rule(source, "") { found -> spelling(found.value).let { Replacement(it, 0, it.length) } }

private fun filled(template: String, found: Found): String = buildString {
    var read = 0
    group.eachIn(template) { slot ->
        append(template, read, slot.start)
        append(found.group(slot.group(1).toInt()))
        read = slot.end
    }
    append(template, read, template.length)
}
