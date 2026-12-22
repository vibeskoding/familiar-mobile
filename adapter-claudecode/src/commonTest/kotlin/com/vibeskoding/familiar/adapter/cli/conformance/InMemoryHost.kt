package com.vibeskoding.familiar.adapter.cli.conformance

/**
 * A corpus held in memory, with a stand-in hash (length and a rolling checksum, valid inside JSON text) so the tests of
 * the loader and the manifest check do not depend on a SHA-256 implementation; the real hash is exercised against the
 * real corpus.
 */
internal class InMemoryHost(private val files: Map<String, String>) : CorpusHost {
    override fun listFiles(directory: String): List<String> =
        files.keys.filter { it.startsWith("$directory/") }.sorted()

    override fun readBytes(path: String): ByteArray? = files[path]?.encodeToByteArray()

    override fun sha256Hex(bytes: ByteArray): String =
        "h${bytes.size}-" + bytes.fold(SEED) { sum, byte -> sum * MULTIPLIER + byte }

    /** The stand-in hash of the file at [path]. */
    fun hashOf(path: String): String = sha256Hex(files.getValue(path).encodeToByteArray())

    /** A copy with [path] set to [content], or removed when it is `null`. */
    fun with(path: String, content: String?): InMemoryHost =
        InMemoryHost(if (content == null) files - path else files + (path to content))

    /** The text of [path]. */
    fun text(path: String): String = files.getValue(path)

    companion object {
        /** A host holding [files] and a `MANIFEST.json` that lists the files under `cases/` and `fixtures/`. */
        fun withManifest(files: Map<String, String>): InMemoryHost {
            val bare = InMemoryHost(files)
            val listed = (bare.listFiles("cases") + bare.listFiles("fixtures")).sorted()
            val entries = listed.joinToString(",") { """{"path":"$it","sha256":"${bare.hashOf(it)}"}""" }
            val digest = bare.sha256Hex(listed.joinToString("") { "${bare.hashOf(it)}  $it\n" }.encodeToByteArray())
            val manifest = """{"schema":1,"algorithm":"sha256","files":[$entries],"corpusSha256":"$digest"}"""
            return InMemoryHost(files + ("MANIFEST.json" to manifest))
        }

        private const val SEED = 7
        private const val MULTIPLIER = 31
    }
}
