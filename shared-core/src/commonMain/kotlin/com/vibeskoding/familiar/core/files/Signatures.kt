package com.vibeskoding.familiar.core.files

/** Bytes at a fixed [offset], written as characters of one byte each. */
private class Mark(val bytes: String, val offset: Int = 0) {
    fun matches(head: ByteArray): Boolean =
        head.size >= offset + bytes.length && bytes.indices.all { head[offset + it] == bytes[it].code.toByte() }
}

/** [spelled] marks a signature of plain letters, which a text may start with too: it counts only for a binary. */
private class Signature(val format: FileFormat, vararg val marks: Mark, val spelled: Boolean = false)

private const val BRAND = 8
private const val BOX = 4
private const val TAR_MARK = 257

private val SIGNATURES: List<Signature> = listOf(
    Signature(FileFormat.Png, Mark("\u0089PNG\r\n\u001a\n")),
    Signature(FileFormat.Jpeg, Mark("\u00ff\u00d8\u00ff")),
    // Not spelled: a GIF that also reads as a script opens in the most restrictive viewer (SR-25).
    Signature(FileFormat.Gif, Mark("GIF87a")),
    Signature(FileFormat.Gif, Mark("GIF89a")),
    Signature(FileFormat.WebP, Mark("RIFF"), Mark("WEBP", BRAND)),
    Signature(FileFormat.Wav, Mark("RIFF"), Mark("WAVE", BRAND), spelled = true),
    Signature(FileFormat.Avi, Mark("RIFF"), Mark("AVI ", BRAND), spelled = true),
    Signature(FileFormat.Bmp, Mark("BM"), spelled = true),
    Signature(FileFormat.Avif, Mark("ftypavif", BOX)),
    Signature(FileFormat.Avif, Mark("ftypavis", BOX)),
    Signature(FileFormat.Heif, Mark("ftyphei", BOX)),
    Signature(FileFormat.Heif, Mark("ftyphev", BOX)),
    Signature(FileFormat.Heif, Mark("ftypmif1", BOX)),
    Signature(FileFormat.M4a, Mark("ftypM4A", BOX)),
    Signature(FileFormat.Mp4, Mark("ftyp", BOX), spelled = true),
    Signature(FileFormat.Matroska, Mark("\u001aE\u00df\u00a3")),
    Signature(FileFormat.Pdf, Mark("%PDF-")),
    Signature(FileFormat.Zip, Mark("PK\u0003\u0004")),
    Signature(FileFormat.Zip, Mark("PK\u0005\u0006")),
    Signature(FileFormat.Gzip, Mark("\u001f\u008b")),
    Signature(FileFormat.SevenZip, Mark("7z\u00bc\u00af\u0027\u001c")),
    Signature(FileFormat.Bzip2, Mark("BZh"), Mark("1AY&SY", BOX)),
    Signature(FileFormat.Xz, Mark("\u00fd7zXZ\u0000")),
    Signature(FileFormat.Zstd, Mark("(\u00b5/\u00fd")),
    Signature(FileFormat.Mp3, Mark("ID3"), spelled = true),
    Signature(FileFormat.Mp3, Mark("\u00ff\u00fb")),
    Signature(FileFormat.Flac, Mark("fLaC"), spelled = true),
    Signature(FileFormat.Ogg, Mark("OggS"), spelled = true),
    Signature(FileFormat.Elf, Mark("\u007fELF")),
    Signature(FileFormat.MachO, Mark("\u00cf\u00fa\u00ed\u00fe")),
    Signature(FileFormat.MachO, Mark("\u00ce\u00fa\u00ed\u00fe")),
    Signature(FileFormat.MachO, Mark("\u00ca\u00fe\u00ba\u00be")),
    Signature(FileFormat.Pe, Mark("MZ"), spelled = true),
    Signature(FileFormat.Wasm, Mark("\u0000asm")),
    Signature(FileFormat.TrueType, Mark("\u0000\u0001\u0000\u0000\u0000")),
    Signature(FileFormat.OpenType, Mark("OTTO"), spelled = true),
    Signature(FileFormat.Woff, Mark("wOFF"), spelled = true),
    Signature(FileFormat.Woff, Mark("wOF2"), spelled = true),
    Signature(FileFormat.Sqlite, Mark("SQLite format 3\u0000")),
    Signature(FileFormat.Tar, Mark("ustar", TAR_MARK)),
)

/** The format whose signature starts [head]; [readsAsText] rules out a signature of plain letters. O(1). */
internal fun signatureOf(head: ByteArray, readsAsText: Boolean): FileFormat? =
    SIGNATURES.firstOrNull { signature ->
        !(readsAsText && signature.spelled) && signature.marks.all { it.matches(head) }
    }?.format
