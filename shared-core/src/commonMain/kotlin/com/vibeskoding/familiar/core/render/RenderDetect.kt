package com.vibeskoding.familiar.core.render

import com.vibeskoding.familiar.core.text.isJsSpace
import com.vibeskoding.familiar.core.text.trimJs

/** A fence language is a plain ASCII word of at most this many characters; a longer word is no language. */
private const val MAX_LANGUAGE_CHARS = 24
private const val LANGUAGE_MARKS = "_+#.-"

/**
 * Characters of the head that are looked at, in UTF-16 code units. A clue is how a document starts, so the rest is
 * never read; nothing is cut from the content that is shown.
 */
private const val HEAD_CHARS = 512

/** How strong each clue is; the strongest claim of any format wins. */
private const val BY_LANGUAGE = 4
private const val BY_MIME = 3
private const val BY_CONTENT = 2
private const val BY_NAME = 1
private const val NO_CLAIM = 0

/**
 * What is known about a fence, a file or a tool output; an absent field is empty.
 *
 * [lang] is the whole info string of a fence, [mime] a MIME type with or without parameters, [name] a file name or a
 * path with `/` or `\` separators, and [head] the first characters of the content (the bytes of a file are read as
 * ISO-8859-1, one character each).
 */
public data class RenderInput(
    val lang: String = "",
    val mime: String = "",
    val name: String = "",
    val head: String = "",
)

/** The four clues after normalising; an absent one is empty. */
private class Clues(val lang: String, val mime: String, val extension: String, val head: String)

/**
 * One row of the table. [containerLangs] and [containerMimes] name the types (a `xml` fence, a JSON MIME type) whose
 * content [sniffs] may still name, as strongly as the container.
 */
private class Format(
    val kind: RenderKind,
    val langs: Set<String> = emptySet(),
    val mimes: Set<String> = emptySet(),
    val extensions: Set<String> = emptySet(),
    val containerLangs: Set<String> = emptySet(),
    val containerMimes: Set<String> = emptySet(),
    val sniffs: (String) -> Boolean = { false },
)

/** In the order that breaks a tie between equally strong claims. */
private val FORMATS: List<Format> = listOf(
    Format(
        RenderKind.Diff,
        langs = setOf("diff", "patch"),
        mimes = setOf("text/x-diff", "text/x-patch"),
        extensions = setOf("diff", "patch"),
        sniffs = ::isGitDiff,
    ),
    Format(
        RenderKind.Mermaid,
        langs = setOf("mermaid"),
        mimes = setOf("text/vnd.mermaid"),
        extensions = setOf("mmd", "mermaid"),
    ),
    Format(RenderKind.Math, langs = setOf("math")),
    Format(
        RenderKind.Drawio,
        langs = setOf("drawio"),
        mimes = setOf("application/vnd.jgraph.mxfile"),
        extensions = setOf("drawio"),
        containerLangs = setOf("xml"),
        sniffs = ::isDrawio,
    ),
    Format(
        RenderKind.Excalidraw,
        langs = setOf("excalidraw"),
        mimes = setOf("application/vnd.excalidraw+json"),
        extensions = setOf("excalidraw"),
        containerLangs = setOf("json"),
        containerMimes = setOf("application/json"),
        sniffs = ::isExcalidraw,
    ),
    Format(
        RenderKind.Svg,
        langs = setOf("svg"),
        mimes = setOf("image/svg+xml"),
        extensions = setOf("svg"),
        sniffs = ::isSvg,
    ),
    Format(
        RenderKind.Image,
        mimes = setOf("image/png", "image/jpeg", "image/gif", "image/webp"),
        extensions = setOf("png", "jpg", "jpeg", "gif", "webp"),
        sniffs = ::isRasterImage,
    ),
    Format(RenderKind.Ansi, langs = setOf("ansi"), extensions = setOf("ans", "ansi"), sniffs = ::hasSgrSequence),
    Format(RenderKind.Csv, langs = setOf("csv"), mimes = setOf("text/csv"), extensions = setOf("csv")),
    Format(
        RenderKind.Tsv,
        langs = setOf("tsv"),
        mimes = setOf("text/tab-separated-values"),
        extensions = setOf("tsv"),
    ),
    Format(RenderKind.Json, langs = setOf("json"), mimes = setOf("application/json"), extensions = setOf("json")),
    Format(
        RenderKind.Notebook,
        langs = setOf("ipynb"),
        mimes = setOf("application/x-ipynb+json"),
        extensions = setOf("ipynb"),
    ),
    Format(
        RenderKind.Graphviz,
        langs = setOf("dot", "graphviz"),
        mimes = setOf("text/vnd.graphviz"),
        extensions = setOf("dot", "gv"),
    ),
)

/**
 * The renderer for [input] (pattern: Strategy selected by content type). The clues count in this order: the fence
 * language, the MIME type, the content's first characters, the file extension. A named language decides alone, except
 * that a `xml` fence may hold draw.io XML and a `json` fence or a JSON MIME type an Excalidraw scene. Nothing matches:
 * [RenderKind.Source]. Contract and cases: `conformance/FORMAT.md`, "Renderer detection".
 *
 * Time O(n) for n = the length of the language, MIME type and name; the head is read up to 512 characters, so sniffing
 * is constant. Space O(n).
 */
public fun renderDetect(input: RenderInput): RenderKind {
    val clues = cluesOf(input)
    return FORMATS.map { it.kind to it.claim(clues) }
        .maxByOrNull { (_, strength) -> strength }
        ?.takeIf { (_, strength) -> strength > NO_CLAIM }
        ?.first
        ?: RenderKind.Source
}

private fun cluesOf(input: RenderInput): Clues {
    val file = input.name.substring(maxOf(input.name.lastIndexOf('/'), input.name.lastIndexOf('\\')) + 1)
    val dot = file.lastIndexOf('.')
    return Clues(
        lang = languageOf(input.lang),
        mime = input.mime.substringBefore(';').trimJs().lowercase(),
        extension = if (dot > 0) file.substring(dot + 1).lowercase() else "",
        head = input.head.take(HEAD_CHARS),
    )
}

/** The first word of a fence's info string when it is a plain word, in lower case, else empty. */
private fun languageOf(info: String): String {
    val word = info.trimJs().takeWhile { !it.isJsSpace() }
    val plain = word.length <= MAX_LANGUAGE_CHARS &&
        word.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it in LANGUAGE_MARKS }
    return if (plain) word.lowercase() else ""
}

/** The strength of this format's claim on the clues. */
private fun Format.claim(clues: Clues): Int {
    val content = clues.head.isNotEmpty() && sniffs(clues.head)
    val inContainer = content && (clues.lang in containerLangs || clues.mime in containerMimes)
    return when {
        clues.lang.isNotEmpty() -> if (inContainer || clues.lang in langs) BY_LANGUAGE else NO_CLAIM
        inContainer || clues.mime in mimes -> BY_MIME
        content -> BY_CONTENT
        clues.extension in extensions -> BY_NAME
        else -> NO_CLAIM
    }
}
