package com.vibeskoding.familiar.core.compose

import com.vibeskoding.familiar.core.files.isSecretName

/** A file or folder the person can mention. [path] is relative to the session's folder and is untrusted text. */
public data class MentionEntry(val path: String, val isFolder: Boolean) {
    /** The last part of [path]. */
    public val name: String get() = path.substringAfterLast('/')

    /** The folders above it, empty at the top. */
    public val folder: String get() = path.substringBeforeLast('/', "")

    public companion object {
        private const val HERE = "./"

        /**
         * One line of the listing: `./path`, with a slash at the end for a folder. Null for the folder itself, for a
         * path that would name a secret (SR-19), and for one with a control character, which could not be typed.
         */
        public fun of(line: String): MentionEntry? {
            val path = line.removePrefix(HERE).removeSuffix("/")
            val unusable = path.isEmpty() || path == "." || path.any(Char::isISOControl)
            return if (unusable || path.split('/').any(::isSecretName)) null else MentionEntry(path, line.endsWith('/'))
        }
    }
}
