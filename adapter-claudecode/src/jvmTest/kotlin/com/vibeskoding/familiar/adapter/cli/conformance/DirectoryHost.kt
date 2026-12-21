package com.vibeskoding.familiar.adapter.cli.conformance

import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile

/** The corpus read from a folder: the JVM binding of [CorpusHost]. */
internal class DirectoryHost(private val root: Path) : CorpusHost {
    override fun listFiles(directory: String): List<String> {
        val start = root.resolve(directory)
        if (!start.isDirectory()) return emptyList()
        return Files.walk(start).use { walk ->
            walk.map { path ->
                if (!path.isDirectory() && !path.isRegularFile()) throw CorpusException("not a regular file: $path")
                path
            }.filter { it.isRegularFile() }.map { root.relativize(it).joinToString("/") }.sorted().toList()
        }
    }

    /** Reads at most one byte more than the cap, which is enough for the caller to reject a file over it. */
    override fun readBytes(path: String): ByteArray? {
        val file = root.resolve(path)
        return if (file.isRegularFile()) Files.newInputStream(file).use { it.readNBytes(MAX_FILE_BYTES + 1) } else null
    }

    override fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    companion object {
        private const val PROPERTY = "familiar.conformance.dir"

        /** The corpus folder; Gradle passes it as `familiar.conformance.dir`, resolved from the project. */
        fun fromProject(): DirectoryHost {
            val folder = requireNotNull(System.getProperty(PROPERTY)) { "$PROPERTY is not set" }
            return DirectoryHost(Path.of(folder))
        }
    }
}
