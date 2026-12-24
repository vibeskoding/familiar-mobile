package com.vibeskoding.familiar.core.files

/** What kind of viewer a file needs. */
public enum class FileFamily {
    Empty,
    Text,
    Markdown,
    Html,
    Table,
    Structured,
    Diff,
    Notebook,
    Diagram,
    Image,
    Pdf,
    Archive,
    Audio,
    Video,
    Executable,
    Font,
    Database,
    Binary,
}

/** A format the app tells apart. [title] is its proper name, the same in every language; empty when it has none. */
public enum class FileFormat(public val family: FileFamily, public val title: String = "") {
    Empty(FileFamily.Empty),
    PlainText(FileFamily.Text),
    Markdown(FileFamily.Markdown, "Markdown"),
    Html(FileFamily.Html, "HTML"),
    Csv(FileFamily.Table, "CSV"),
    Tsv(FileFamily.Table, "TSV"),
    Json(FileFamily.Structured, "JSON"),
    Yaml(FileFamily.Structured, "YAML"),
    Toml(FileFamily.Structured, "TOML"),
    Xml(FileFamily.Structured, "XML"),
    Diff(FileFamily.Diff, "Diff"),
    Notebook(FileFamily.Notebook, "Jupyter"),
    Mermaid(FileFamily.Diagram, "Mermaid"),
    Png(FileFamily.Image, "PNG"),
    Jpeg(FileFamily.Image, "JPEG"),
    Gif(FileFamily.Image, "GIF"),
    WebP(FileFamily.Image, "WebP"),
    Bmp(FileFamily.Image, "BMP"),
    Heif(FileFamily.Image, "HEIF"),
    Avif(FileFamily.Image, "AVIF"),
    Pdf(FileFamily.Pdf, "PDF"),
    Zip(FileFamily.Archive, "ZIP"),
    Gzip(FileFamily.Archive, "gzip"),
    Tar(FileFamily.Archive, "tar"),
    SevenZip(FileFamily.Archive, "7-Zip"),
    Bzip2(FileFamily.Archive, "bzip2"),
    Xz(FileFamily.Archive, "xz"),
    Zstd(FileFamily.Archive, "Zstandard"),
    Mp3(FileFamily.Audio, "MP3"),
    Flac(FileFamily.Audio, "FLAC"),
    Wav(FileFamily.Audio, "WAV"),
    Ogg(FileFamily.Audio, "Ogg"),
    M4a(FileFamily.Audio, "M4A"),
    Mp4(FileFamily.Video, "MP4"),
    Matroska(FileFamily.Video, "Matroska"),
    Avi(FileFamily.Video, "AVI"),
    Elf(FileFamily.Executable, "ELF"),
    MachO(FileFamily.Executable, "Mach-O"),
    Pe(FileFamily.Executable, "PE"),
    Wasm(FileFamily.Executable, "WebAssembly"),
    TrueType(FileFamily.Font, "TrueType"),
    OpenType(FileFamily.Font, "OpenType"),
    Woff(FileFamily.Font, "WOFF"),
    Sqlite(FileFamily.Database, "SQLite"),
    Unknown(FileFamily.Binary),
}

/** How sure the detection is. */
public enum class Confidence {
    /** A signature of the format stands at the start of the file. */
    Signature,

    /** The characters of the file say so. */
    Content,

    /** The content is text, and the name chose among the viewers of a text. */
    Name,
}

/** The result of the detection; [encoding] is null when the content is not text. */
public data class DetectedFile(
    val format: FileFormat,
    val confidence: Confidence,
    val encoding: TextEncoding? = null,
)
