package com.vibeskoding.familiar.ui.system.icons

/**
 * The one file-icon helper: picks the Material Icon Theme asset for a file or folder name. Matching is by the last
 * extension, case-insensitive; an unknown or missing extension gives the default file icon. Folders use
 * [FileIconAsset.Folder] and [FileIconAsset.FolderOpen] directly. O(n) time for a name of
 * length n, O(1) extra space.
 */
object FileIcons {
    private val byExtension: Map<String, FileIconAsset> = mapOf(
        "md" to FileIconAsset.Markdown,
        "markdown" to FileIconAsset.Markdown,
        "html" to FileIconAsset.Html,
        "htm" to FileIconAsset.Html,
        "css" to FileIconAsset.Css,
        "js" to FileIconAsset.Javascript,
        "mjs" to FileIconAsset.Javascript,
        "cjs" to FileIconAsset.Javascript,
        "jsx" to FileIconAsset.Javascript,
        "ts" to FileIconAsset.Typescript,
        "tsx" to FileIconAsset.Typescript,
        "json" to FileIconAsset.Json,
        "jsonc" to FileIconAsset.Json,
        "yaml" to FileIconAsset.Yaml,
        "yml" to FileIconAsset.Yaml,
        "toml" to FileIconAsset.Toml,
        "png" to FileIconAsset.Image,
        "jpg" to FileIconAsset.Image,
        "jpeg" to FileIconAsset.Image,
        "gif" to FileIconAsset.Image,
        "webp" to FileIconAsset.Image,
        "bmp" to FileIconAsset.Image,
        "svg" to FileIconAsset.Image,
        "heic" to FileIconAsset.Image,
        "avif" to FileIconAsset.Image,
        "pdf" to FileIconAsset.Pdf,
        "log" to FileIconAsset.Log,
        "sh" to FileIconAsset.Console,
        "bash" to FileIconAsset.Console,
        "zsh" to FileIconAsset.Console,
    )

    /** The icon for a file called [fileName]. */
    fun forFile(fileName: String): FileIconAsset {
        val dot = fileName.lastIndexOf('.')
        if (dot <= 0 || dot == fileName.lastIndex) return FileIconAsset.File
        return byExtension[fileName.substring(dot + 1).lowercase()] ?: FileIconAsset.File
    }
}
