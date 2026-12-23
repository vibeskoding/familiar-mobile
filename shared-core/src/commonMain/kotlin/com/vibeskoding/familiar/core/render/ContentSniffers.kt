package com.vibeskoding.familiar.core.render

import com.vibeskoding.familiar.core.text.isJsSpace
import com.vibeskoding.familiar.core.text.skipJsSpace

// How a document starts, read from at most the first 512 characters. Every function is one forward pass: no
// backtracking, so hostile content (many comment ends, many escape characters) costs O(n).

private const val XML_DECLARATION = "<?xml"
private const val COMMENT_OPEN = "<!--"
private const val COMMENT_CLOSE = "-->"
private const val SVG_ROOT = "<svg"
private val DRAWIO_ROOTS = listOf("<mxfile", "<mxGraphModel")

private const val SCENE_TYPE_NAME = "\"type\""
private val SCENE_TYPE_VALUES = listOf("\"excalidraw\"", "\"excalidraw/clipboard\"")

private const val CONTROL_SEQUENCE_INTRODUCER = "\u001b["
private const val SGR_FINAL = 'm'

private val RASTER_SIGNATURES = listOf("\u0089PNG\r\n\u001a\n", "\u00ff\u00d8\u00ff", "GIF87a", "GIF89a")
private const val RIFF = "RIFF"
private const val WEBP = "WEBP"
private const val WEBP_OFFSET = 8

internal fun isGitDiff(head: String): Boolean = head.startsWith("diff --git ")

internal fun isRasterImage(head: String): Boolean = RASTER_SIGNATURES.any { head.startsWith(it) } ||
    (head.startsWith(RIFF) && head.startsWith(WEBP, WEBP_OFFSET))

/** An SVG root element; the tag and the XML declaration in any ASCII case. */
internal fun isSvg(head: String): Boolean = head.hasRootAfterProlog(ignoreAsciiCase = true) { at ->
    val next = head.getOrNull(at + SVG_ROOT.length)
    head.hasAt(SVG_ROOT, at, ignoreAsciiCase = true) && next != null && (next == '>' || next.isJsSpace())
}

/** A draw.io root element, spelled as draw.io writes it. */
internal fun isDrawio(head: String): Boolean = head.hasRootAfterProlog(ignoreAsciiCase = false) { at ->
    DRAWIO_ROOTS.any { root ->
        val next = head.getOrNull(at + root.length)
        head.startsWith(root, at) && next != null && (next == '/' || next == '>' || next.isJsSpace())
    }
}

/**
 * True when [isRoot] holds after white space, an optional XML declaration and an optional comment. The comment may
 * close at any later `-->`, so several comments in a row pass (as the sibling app reads them).
 */
private fun String.hasRootAfterProlog(ignoreAsciiCase: Boolean, isRoot: (Int) -> Boolean): Boolean {
    var at = skipJsSpace()
    if (hasAt(XML_DECLARATION, at, ignoreAsciiCase)) {
        val close = indexOf('>', at + XML_DECLARATION.length)
        if (close >= 0) at = skipJsSpace(close + 1)
    }
    return isRoot(at) || (startsWith(COMMENT_OPEN, at) && hasRootAfterComment(at, isRoot))
}

private fun String.hasRootAfterComment(open: Int, isRoot: (Int) -> Boolean): Boolean =
    generateSequence(indexOf(COMMENT_CLOSE, open + COMMENT_OPEN.length)) { indexOf(COMMENT_CLOSE, it + 1) }
        .takeWhile { it >= 0 }
        .any { isRoot(skipJsSpace(it + COMMENT_CLOSE.length)) }

private fun Char.asciiLower(): Char = if (this in 'A'..'Z') lowercaseChar() else this

/**
 * True when [lowerAscii] stands at [at]. With [ignoreAsciiCase] only A to Z are folded: a Unicode comparison would
 * take the long s for an s.
 */
private fun String.hasAt(lowerAscii: String, at: Int, ignoreAsciiCase: Boolean): Boolean = if (ignoreAsciiCase) {
    at + lowerAscii.length <= length && lowerAscii.indices.all { this[at + it].asciiLower() == lowerAscii[it] }
} else {
    startsWith(lowerAscii, at)
}

/** An object that names itself an Excalidraw scene, anywhere after its opening brace. */
internal fun isExcalidraw(head: String): Boolean {
    val brace = head.skipJsSpace()
    if (head.getOrNull(brace) != '{') return false
    return generateSequence(head.indexOf(SCENE_TYPE_NAME, brace + 1)) { head.indexOf(SCENE_TYPE_NAME, it + 1) }
        .takeWhile { it >= 0 }
        .any { head.namesSceneAfter(it + SCENE_TYPE_NAME.length) }
}

private fun String.namesSceneAfter(at: Int): Boolean {
    val colon = skipJsSpace(at)
    if (getOrNull(colon) != ':') return false
    val value = skipJsSpace(colon + 1)
    return SCENE_TYPE_VALUES.any { startsWith(it, value) }
}

/** A colour or style sequence (`ESC [ numbers m`); other escapes alone do not make text ANSI. */
internal fun hasSgrSequence(head: String): Boolean =
    generateSequence(head.indexOf(CONTROL_SEQUENCE_INTRODUCER)) { head.indexOf(CONTROL_SEQUENCE_INTRODUCER, it + 1) }
        .takeWhile { it >= 0 }
        .any { start ->
            var at = start + CONTROL_SEQUENCE_INTRODUCER.length
            while (at < head.length && (head[at] in '0'..'9' || head[at] == ';')) at++
            head.getOrNull(at) == SGR_FINAL
        }
