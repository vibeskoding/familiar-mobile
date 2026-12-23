package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.text.isBlankJs
import com.vibeskoding.familiar.core.text.isJsSpace
import com.vibeskoding.familiar.core.text.trimEndJs
import com.vibeskoding.familiar.core.text.trimJs

private val WRAPPER_NAMES = listOf("<pasted_content", "</pasted_content")

/** A prompt's [text] without the `@path` lines of its attachments, and those paths by kind, in order. */
internal data class Mentions(val text: String, val imagePaths: List<String>, val files: List<String>)

private enum class Attachment { Image, File, None }

private class Attached {
    val images = mutableListOf<String>()
    val files = mutableListOf<String>()

    fun add(kind: Attachment, path: String) {
        when (kind) {
            Attachment.Image -> images += path
            Attachment.File -> files += path
            Attachment.None -> Unit
        }
    }
}

private class Trailing(val lines: List<String>, val images: List<String>, val files: List<String>)

/**
 * Takes out of [text] the lines that name attached files: the trailing run of mention lines, and anywhere the files
 * Familiar wrote itself (the program may join several queued messages into one record; each numbers its pictures from
 * 1, so the tokens of a later one are counted on). A relative or selection mention stays. Blank lines and one paste
 * wrapper line at each end go. Time and space O(n) for n = text length.
 */
internal fun splitMentions(text: String): Mentions {
    val lines = text.split('\n')
    val trailing = takeTrailing(lines, boundsOf(lines))
    val found = Attached()
    val rest = ungroup(trailing.lines, found).joinToString("\n")
    val shown = if (rest.isBlankJs()) "" else rest.substring(leadingBlankLines(rest)).trimEndJs()
    return Mentions(shown, found.images + trailing.images, found.files + trailing.files)
}

/** The length of the lines at the start that hold only spaces and tabs. */
private fun leadingBlankLines(text: String): Int {
    var start = 0
    var at = 0
    while (at < text.length && text[at] in " \t\n") {
        if (text[at] == '\n') start = at + 1
        at++
    }
    return start
}

/** The first line and the line after the last, without blank lines and one paste wrapper line at each end. */
private fun boundsOf(lines: List<String>): IntRange {
    var start = 0
    var end = lines.size
    val trim = {
        while (start < end && lines[start].isBlankJs()) start++
        while (end > start && lines[end - 1].isBlankJs()) end--
    }
    trim()
    if (start < end && isWrapperLine(lines[start].trimJs())) start++
    if (end > start && isWrapperLine(lines[end - 1].trimJs())) end--
    trim()
    return start until end
}

/** A line that only opens or closes the program's wrapper around a long paste, whatever its attributes. */
private fun isWrapperLine(line: String): Boolean {
    val name = WRAPPER_NAMES.firstOrNull { line.startsWith(it) }
    val next = name?.let { line.getOrNull(it.length) }
    return next != null && !next.isWordChar() && line.indexOf('>', name.length) == line.length - 1
}

private fun Char.isWordChar(): Boolean = isAsciiLetterOrDigit() || this == '_'

private fun Char.isAsciiLetterOrDigit(): Boolean = this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'

/** What a mention line names, else empty: `@path`, or `@"path"` for a path with a space or an at sign. */
private fun mentioned(line: String): String {
    val mention = line.trimJs()
    if (!mention.startsWith('@')) return ""
    val name = mention.substring(1)
    val quoted = name.length > 2 && name.first() == '"' && name.indexOf('"', 1) == name.length - 1
    return when {
        quoted -> name.substring(1, name.length - 1)
        name.any { it.isJsSpace() } -> ""
        else -> name
    }
}

private fun attachmentOf(name: String): Attachment = when {
    isImageName(name) -> Attachment.Image
    isOwnFile(name) || (isAbsolutePath(name) && !hasLineSuffix(name)) -> Attachment.File
    else -> Attachment.None
}

/** The mention lines of Familiar's own files taken out wherever they stand, and later messages' tokens counted on. */
private fun ungroup(lines: List<String>, found: Attached): List<String> {
    val kept = mutableListOf<String>()
    var before = 0
    var inRun = false
    for (line in lines) {
        val name = mentioned(line)
        if (isOwnFile(name)) {
            found.add(attachmentOf(name), name)
            inRun = true
        } else {
            if (inRun) before = found.images.size
            inRun = false
            kept += if (before > 0) countTokensOn(line, before) else line
        }
    }
    return kept
}

/**
 * The lines in [bounds] without the attached files of the trailing run of mention lines. A mention that is a path but
 * no attachment (the editor's file) stays; any other line ends the run.
 */
private fun takeTrailing(lines: List<String>, bounds: IntRange): Trailing {
    val images = mutableListOf<String>()
    val files = mutableListOf<String>()
    val stay = mutableListOf<String>()
    var at = bounds.last + 1
    var inRun = true
    while (inRun && at > bounds.first) {
        val name = mentioned(lines[at - 1])
        when (if (name.isEmpty()) Attachment.None else attachmentOf(name)) {
            Attachment.Image -> images += name
            Attachment.File -> files += name
            Attachment.None -> if (isPathLike(name)) stay += lines[at - 1] else inRun = false
        }
        if (inRun) at--
    }
    return Trailing(lines.subList(bounds.first, at) + stay.asReversed(), images.asReversed(), files.asReversed())
}
