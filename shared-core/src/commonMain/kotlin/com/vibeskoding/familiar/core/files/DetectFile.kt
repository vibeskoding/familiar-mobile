package com.vibeskoding.familiar.core.files

import com.vibeskoding.familiar.core.render.RenderInput
import com.vibeskoding.familiar.core.render.RenderKind
import com.vibeskoding.familiar.core.render.renderDetect

/** How much of a file the detection needs; a caller reads this many bytes. */
public const val DETECTION_BYTES: Int = 8 * 1024

private const val BYTE_MASK = 0xFF

private val BY_EXTENSION: Map<String, FileFormat> = mapOf(
    "md" to FileFormat.Markdown,
    "markdown" to FileFormat.Markdown,
    "mdx" to FileFormat.Markdown,
    "html" to FileFormat.Html,
    "htm" to FileFormat.Html,
    "xhtml" to FileFormat.Html,
    "yaml" to FileFormat.Yaml,
    "yml" to FileFormat.Yaml,
    "toml" to FileFormat.Toml,
    "xml" to FileFormat.Xml,
    "plist" to FileFormat.Xml,
    "xsd" to FileFormat.Xml,
    "webmanifest" to FileFormat.Json,
)

/** The extension of [name] in lower case, or an empty text. A leading dot starts a hidden name, not an extension. */
public fun extensionOf(name: String): String {
    val file = name.substringAfterLast('/')
    val dot = file.lastIndexOf('.')
    return if (dot > 0) file.substring(dot + 1).lowercase() else ""
}

/** The format of a text; a picture or drawing that is written as text opens as its source. */
private fun textFormat(name: String, head: ByteArray): FileFormat {
    val firstCharacters = buildString(head.size) { head.forEach { append((it.toInt() and BYTE_MASK).toChar()) } }
    return when (renderDetect(RenderInput(name = name.substringAfterLast('/'), head = firstCharacters))) {
        RenderKind.Diff -> FileFormat.Diff

        RenderKind.Mermaid -> FileFormat.Mermaid

        RenderKind.Csv -> FileFormat.Csv

        RenderKind.Tsv -> FileFormat.Tsv

        RenderKind.Json, RenderKind.Excalidraw -> FileFormat.Json

        RenderKind.Notebook -> FileFormat.Notebook

        RenderKind.Svg, RenderKind.Drawio -> FileFormat.Xml

        RenderKind.Ansi, RenderKind.Graphviz, RenderKind.Image, RenderKind.Math, RenderKind.Source ->
            BY_EXTENSION[extensionOf(name)] ?: FileFormat.PlainText
    }
}

/**
 * What the file [name] is, from its first [DETECTION_BYTES] bytes [head]. The content decides between a text and every
 * other family, so a picture called `.txt` is a picture and a text called `.png` is a text; the name only chooses among
 * the viewers of a text. HTML is drawn only when the name says HTML too: markup inside another file stays source
 * (SR-25). O(n) time and space for n = the size of [head].
 */
public fun detectFile(name: String, head: ByteArray): DetectedFile {
    if (head.isEmpty()) return DetectedFile(FileFormat.Empty, Confidence.Content)
    val encoding = encodingOf(head)
    val signature = signatureOf(head, readsAsText = encoding != null)
    return when {
        signature != null -> DetectedFile(signature, Confidence.Signature)

        encoding == null -> DetectedFile(FileFormat.Unknown, Confidence.Content)

        else -> {
            val format = textFormat(name, head)
            val confidence = if (format == FileFormat.PlainText) Confidence.Content else Confidence.Name
            DetectedFile(format, confidence, encoding)
        }
    }
}
