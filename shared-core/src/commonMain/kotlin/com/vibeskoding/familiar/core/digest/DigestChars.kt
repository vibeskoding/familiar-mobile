package com.vibeskoding.familiar.core.digest

internal val DEFAULT_IGNORABLE = CodePointSet.of(DEFAULT_IGNORABLE_SPEC)
private val EXTENDED_PICTOGRAPHIC = CodePointSet.of(EXTENDED_PICTOGRAPHIC_SPEC)
private val LETTER_OR_NUMBER = CodePointSet.of(LETTER_OR_NUMBER_SPEC)

private const val LAST_C0 = 0x1f
private const val DELETE = 0x7f
private const val LAST_C1 = 0x9f
private const val LINE_SEPARATOR = 0x2028
private const val PARAGRAPH_SEPARATOR = 0x2029
private const val BRAILLE_BLANK = 0x2800
private const val FIRST_ANNOTATION_MARK = 0xfff9
private const val LAST_ANNOTATION_MARK = 0xfffb
private const val TEXT_SELECTOR = 0xfe0e
private const val EMOJI_SELECTOR = 0xfe0f

/**
 * True when [text] holds a character that may not appear in an id, a label or sent text: a control (C0, DEL, C1),
 * U+2028,
 * U+2029, a lone surrogate, the Braille blank U+2800, the annotation marks U+FFF9 to U+FFFB, any code point with the
 * Unicode property Default_Ignorable_Code_Point, or the selector U+FE0E or U+FE0F unless it directly follows an
 * Extended_Pictographic code point (a heart, a check mark). These draw nothing and a model can read them, so a label
 * that
 * holds one is shown but never clicked. Tables, not the platform's character data, decide ([UnicodeTables]).
 *
 * Time O(n log r) for n code points and r ranges (r is a few hundred at most); space O(1).
 */
internal fun hasUnsafe(text: String): Boolean {
    var index = 0
    var afterPictographic = false
    var unsafe = false
    while (!unsafe && index < text.length) {
        val codePoint = text.codePointAtUnit(index)
        unsafe = isAlwaysUnsafe(codePoint) || isStraySelector(codePoint, afterPictographic) ||
            (codePoint != TEXT_SELECTOR && codePoint != EMOJI_SELECTOR && codePoint in DEFAULT_IGNORABLE)
        afterPictographic = codePoint in EXTENDED_PICTOGRAPHIC
        index += unitsOf(codePoint)
    }
    return unsafe
}

private fun isAlwaysUnsafe(codePoint: Int): Boolean = codePoint <= LAST_C0 || codePoint in DELETE..LAST_C1 ||
    codePoint == LINE_SEPARATOR || codePoint == PARAGRAPH_SEPARATOR || codePoint == BRAILLE_BLANK ||
    codePoint in FIRST_ANNOTATION_MARK..LAST_ANNOTATION_MARK || isLoneSurrogate(codePoint)

private fun isStraySelector(codePoint: Int, afterPictographic: Boolean): Boolean =
    (codePoint == TEXT_SELECTOR || codePoint == EMOJI_SELECTOR) && !afterPictographic

/** An identifier: `[A-Za-z0-9][A-Za-z0-9._:-]*`, ASCII only. A format, not a size cap. */
internal fun isDigestId(id: String): Boolean =
    id.isNotEmpty() && id[0].isAsciiAlphanumeric() && id.all { it.isAsciiAlphanumeric() || it in "._:-" }

internal fun Char.isAsciiAlphanumeric(): Boolean = this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'

/** True when [codePoint] is a letter or a number of Unicode (categories L and N), by the table. */
internal fun isLetterOrNumber(codePoint: Int): Boolean = codePoint in LETTER_OR_NUMBER
