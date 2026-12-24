package com.vibeskoding.familiar.core.files

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private fun latin(text: String) = ByteArray(text.length) { text[it].code.toByte() }

private fun utf16(text: String, high: Int) = ByteArray(text.length * 2) { at ->
    val unit = text[at / 2].code
    (if (at % 2 == high) unit shr 8 else unit and 0xFF).toByte()
}

class DetectFileTest {
    private fun formatOf(name: String, head: ByteArray) = detectFile(name, head).format

    @Test
    fun theContentWinsOverTheName() {
        assertEquals(FileFormat.Png, formatOf("notes.txt", latin("\u0089PNG\r\n\u001a\n") + ByteArray(32)))
        assertEquals(FileFormat.PlainText, formatOf("picture.png", latin("just words\n")))
        assertEquals(FileFormat.Zip, formatOf("report.docx", latin("PK\u0003\u0004") + ByteArray(32)))
    }

    @Test
    fun aPolyglotGetsTheMostRestrictiveViewer() {
        assertEquals(FileFormat.Gif, formatOf("run.js", latin("GIF89a/*x*/=1;alert(1)")))
        assertEquals(FileFormat.PlainText, formatOf("logo.png", latin("<html><script>alert(1)</script>")))
        assertEquals(FileFormat.Html, formatOf("index.html", latin("<html></html>")))
    }

    @Test
    fun lettersOfASignatureInATextStayText() {
        listOf("BMW is a car", "MZ is a mark", "ID3 tags explained", "OTTO", "fLaC", "RIFF....WAVE").forEach {
            assertEquals(FileFormat.PlainText, formatOf("a.txt", latin(it)), it)
        }
        assertEquals(FileFormat.Bmp, formatOf("a", latin("BM6\u0000\u0000\u0000\u0000")))
        assertEquals(FileFormat.Pe, formatOf("a", latin("MZ\u0090\u0000\u0003\u0000\u0000\u0000")))
    }

    @Test
    fun theSmallestFiles() {
        assertEquals(FileFormat.Empty, formatOf("a.txt", ByteArray(0)))
        assertEquals(FileFormat.PlainText, formatOf("a", latin("x")))
        assertEquals(FileFormat.Unknown, formatOf("a.txt", ByteArray(1)))
        assertEquals(TextEncoding.Latin1, detectFile("a", latin("\u00e9")).encoding)
    }

    @Test
    fun theNameChoosesTheViewerOfAText() {
        mapOf(
            "README.md" to FileFormat.Markdown,
            "A.YML" to FileFormat.Yaml,
            "Cargo.toml" to FileFormat.Toml,
            "data.csv" to FileFormat.Csv,
            "data.tsv" to FileFormat.Tsv,
            "package.json" to FileFormat.Json,
            "a.ipynb" to FileFormat.Notebook,
            "fix.patch" to FileFormat.Diff,
            "flow.mmd" to FileFormat.Mermaid,
            "logo.svg" to FileFormat.Xml,
            ".md" to FileFormat.PlainText,
            "Makefile" to FileFormat.PlainText,
        ).forEach { (name, format) -> assertEquals(format, formatOf(name, latin("a: 1\n")), name) }
        assertEquals(FileFormat.Diff, formatOf("out.txt", latin("diff --git a/x b/x\n")))
    }

    @Test
    fun aTarIsFoundPastItsFirstName() {
        assertEquals(FileFormat.Tar, formatOf("a", latin("file.txt") + ByteArray(249) + latin("ustar\u0000")))
        assertEquals(FileFormat.Unknown, formatOf("a", latin("file.txt") + ByteArray(248) + latin("ustar\u0000")))
    }

    @Test
    fun encodingsAreTold() {
        assertEquals(TextEncoding.Utf8, encodingOf("caf\u00e9 \ud83d\ude00".encodeToByteArray()))
        assertEquals(TextEncoding.Utf8WithMark, encodingOf(latin("\u00ef\u00bb\u00bfa")))
        assertEquals(TextEncoding.Utf16LeWithMark, encodingOf(latin("\u00ff\u00fea\u0000")))
        assertEquals(TextEncoding.Utf16Le, encodingOf(utf16("hello \u4f60\u597d\n", high = 1)))
        assertEquals(TextEncoding.Utf16Be, encodingOf(utf16("hello \u4f60\u597d\n", high = 0)))
        assertEquals(TextEncoding.Windows1252, encodingOf(latin("it\u0092s here")))
        assertNull(encodingOf(ByteArray(64)))
        assertNull(encodingOf(latin("\u0001\u0002\u0003\u0004\u0005\u0006")))
    }

    @Test
    fun oneControlInTwentyBytesIsStillText() {
        assertEquals(TextEncoding.Utf8, encodingOf(latin("\u0001" + "a".repeat(19))))
        assertNull(encodingOf(latin("\u0001" + "a".repeat(18))))
        assertEquals(FileFormat.PlainText, formatOf("build.log", latin("\u001b[31mred\u001b[0m\n")))
    }

    @Test
    fun aWholeFileThatEndsInALatinLetterIsNotUtf8() {
        assertEquals(TextEncoding.Latin1, encodingOf(latin("caf\u00e9")))
    }

    @Test
    fun aCharacterCutAtTheEndIsStillUtf8() {
        val whole = "ab\ud83d\ude00".encodeToByteArray()
        for (cut in 1..3) {
            assertEquals(2, wholeUtf8(whole.copyOf(whole.size - cut)), "cut $cut")
            val head = ("a".repeat(DETECTION_BYTES - 4 + cut) + "\ud83d\ude00").encodeToByteArray().copyOf(DETECTION_BYTES)
            assertEquals(TextEncoding.Utf8, encodingOf(head), "cut $cut")
        }
        assertEquals(whole.size, wholeUtf8(whole))
        assertEquals(0, wholeUtf8(ByteArray(0)))
    }
}
