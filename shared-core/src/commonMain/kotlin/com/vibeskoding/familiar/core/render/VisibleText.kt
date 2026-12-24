package com.vibeskoding.familiar.core.render

import com.vibeskoding.familiar.core.digest.CodePointSet
import com.vibeskoding.familiar.core.digest.DEFAULT_IGNORABLE_SPEC
import com.vibeskoding.familiar.core.digest.EXTENDED_PICTOGRAPHIC_SPEC
import com.vibeskoding.familiar.core.digest.codePointAtUnit
import com.vibeskoding.familiar.core.digest.isLoneSurrogate
import com.vibeskoding.familiar.core.digest.unitsOf

private val IGNORABLE = CodePointSet.of(DEFAULT_IGNORABLE_SPEC)
private val PICTOGRAPHIC = CodePointSet.of(EXTENDED_PICTOGRAPHIC_SPEC)

/** What draws nothing or moves other text and is not default ignorable: C0, DEL and C1, separators, blank, marks. */
private val CONTROLS = CodePointSet.of(listOf("0-8 b-1f 7f-9f 2028-2029 2800-2800 fff9-fffb"))
private val EMOJI_MODIFIERS = 0x1f3fb..0x1f3ff
private val SELECTORS = 0xfe0e..0xfe0f
private val JOINERS = 0x200c..0x200d

/** Arabic, Syriac, the scripts of India and Sri Lanka, Myanmar, Khmer, Mongolian, and the Arabic forms. */
private val JOINING_SCRIPTS =
    CodePointSet.of(listOf("600-7ff 860-8ff 900-dff 1000-109f 1780-17ff 1800-18af fb50-fdff fe70-fefc"))
private const val ZERO_WIDTH_JOINER = 0x200d
private const val EMOJI_SELECTOR = 0xfe0f
private const val KEYCAP = 0x20e3
private const val KEYCAP_BASES = "0123456789#*"
private const val HEX_RADIX = 16
private const val SHORT_ESCAPE_DIGITS = 4
private const val LAST_SHORT_ESCAPE = 0xffff

/** The characters [start] until [end] of a [VisibleText] are an escape the app wrote, not text of the source. */
public data class TextMark(val start: Int, val end: Int)

/** Text that hides nothing: every hidden character is an escape, and [marks] says where, so a view can tell them. */
public data class VisibleText(val text: String, val marks: List<TextMark>)

/** Where in an emoji the reader is: only there a joiner or a selector is part of a picture. */
private enum class Emoji { None, Picture, Dressed }

/**
 * [raw] with every character that hides or reorders text written as an escape (`\u202E`, `\u{E0041}`): controls other
 * than tab and line feed, a carriage return included, line and paragraph separators, everything Unicode calls default
 * ignorable (zero-width, bidirectional, tag and filler characters), the blank Braille cell, the annotation marks and a
 * lone surrogate. A joiner or selector that builds an emoji stays, since the emoji itself shows it. Nothing is dropped
 * or cut, so what a person approves or reads is what the computer has.
 *
 * Time O(n log r) for n characters and r table ranges (a few hundred); space O(n). A text with nothing hidden is
 * returned as it is, and neighbouring escapes share one mark.
 */
public fun visibleText(raw: String): VisibleText = visible(raw) { false }

/**
 * [raw] as [visibleText], for a text people wrote to be read: a joiner stays between two characters of a script that
 * spells with it (Persian, Hindi and others). Never for a command, a path or a name, where it could hide.
 */
public fun visibleProse(raw: String): VisibleText = visible(raw) { index ->
    raw[index].code in JOINERS && index > 0 && index + 1 < raw.length &&
        raw[index - 1].code in JOINING_SCRIPTS && raw[index + 1].code in JOINING_SCRIPTS
}

/** [raw] as [visibleText], and on one line: a tab and a line feed are escapes too. For a link or a path. */
public fun oneLineText(raw: String): String = visibleText(raw).text.replace("\t", "\\u0009").replace("\n", "\\u000A")

/**
 * [text] as it is copied: lines and tabs stay, a line may end as Windows ends it, and every other control character is
 * an escape, so that a paste into a terminal carries no key and no command of its own. O(length).
 */
public fun pasteSafe(text: String): String {
    val lines = text.replace("\r\n", "\n")
    if (lines.none(::isPasteControl)) return lines
    return buildString {
        lines.forEach { if (isPasteControl(it)) append(escapeOf(it.code)) else append(it) }
    }
}

private fun isPasteControl(character: Char): Boolean = character.isISOControl() && character != '\n' && character != '\t'

private inline fun visible(raw: String, isSpelling: (Int) -> Boolean): VisibleText {
    val out = StringBuilder()
    val marks = mutableListOf<TextMark>()
    var copied = 0
    var index = 0
    var emoji = Emoji.None
    while (index < raw.length) {
        val codePoint = raw.codePointAtUnit(index)
        val next = index + unitsOf(codePoint)
        val hidden = isHidden(codePoint) && !buildsEmoji(raw, index, codePoint, emoji) && !isSpelling(index)
        if (hidden) {
            out.append(raw, copied, index)
            marks.addJoined(out.length, out.append(escapeOf(codePoint)).length)
            copied = next
        }
        emoji = if (hidden) Emoji.None else emoji.after(codePoint)
        index = next
    }
    return if (copied == 0) {
        VisibleText(raw, emptyList())
    } else {
        VisibleText(out.append(raw, copied, raw.length).toString(), marks)
    }
}

private fun MutableList<TextMark>.addJoined(start: Int, end: Int) {
    val before = lastOrNull()
    if (before?.end == start) set(lastIndex, TextMark(before.start, end)) else add(TextMark(start, end))
}

private fun isHidden(codePoint: Int): Boolean =
    codePoint in CONTROLS || codePoint in IGNORABLE || isLoneSurrogate(codePoint)

private fun buildsEmoji(raw: String, index: Int, codePoint: Int, emoji: Emoji): Boolean = when (codePoint) {
    in SELECTORS -> emoji == Emoji.Picture || (codePoint == EMOJI_SELECTOR && isKeycap(raw, index))

    ZERO_WIDTH_JOINER ->
        emoji != Emoji.None && index + 1 < raw.length && raw.codePointAtUnit(index + 1) in PICTOGRAPHIC

    else -> false
}

private fun isKeycap(raw: String, selector: Int): Boolean = selector > 0 &&
    raw[selector - 1] in KEYCAP_BASES &&
    raw.getOrNull(selector + 1)?.code == KEYCAP

private fun Emoji.after(codePoint: Int): Emoji = when {
    codePoint in PICTOGRAPHIC -> Emoji.Picture
    this == Emoji.Picture && (codePoint in SELECTORS || codePoint in EMOJI_MODIFIERS) -> Emoji.Dressed
    else -> Emoji.None
}

private fun escapeOf(codePoint: Int): String {
    val hex = codePoint.toString(HEX_RADIX).uppercase().padStart(SHORT_ESCAPE_DIGITS, '0')
    return if (codePoint > LAST_SHORT_ESCAPE) "\\u{$hex}" else "\\u$hex"
}
