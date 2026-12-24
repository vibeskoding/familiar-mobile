package com.vibeskoding.familiar.host.composer

import com.vibeskoding.familiar.core.compose.MentionEntry
import com.vibeskoding.familiar.core.result.getOrNull
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Runs the real script with the shell of this computer. */
class ListingScriptTest {
    @TempDir
    lateinit var folder: File

    private fun list(root: File): Pair<Int, List<String>> {
        val process = ProcessBuilder("sh", "-c", checkNotNull(listingScript(root.path).getOrNull())).start()
        val lines = process.inputStream.bufferedReader().readLines()
        assertTrue(process.waitFor(LIMIT_SECONDS, TimeUnit.SECONDS))
        return process.exitValue() to lines.mapNotNull(MentionEntry::of).map { it.path + if (it.isFolder) "/" else "" }
    }

    private fun file(root: File, path: String) = File(root, path).apply { parentFile.mkdirs() }.writeText("x")

    @Test
    fun listsTheFolderWithoutCopiesSecretsAndWhatLinksLeadTo() {
        val root = File(folder, "it's a \$(touch hacked) `folder`").apply { mkdirs() }
        val outside = File(folder, "outside").apply { mkdirs() }
        file(outside, "private.txt")
        val listed = setOf("a b/ünï 日本.txt", "-rf", "quote\"d")
        val leftOut = setOf("node_modules/x.js", ".git/config", ".env", "two\nlines")
        for (path in listed + leftOut) file(root, path)
        Files.createSymbolicLink(File(root, "link").toPath(), outside.toPath())
        Files.createSymbolicLink(File(root, "a b/circle").toPath(), root.toPath())

        val (exit, paths) = list(root)
        assertEquals(0, exit)
        assertEquals(listed + setOf("link", "a b/circle", "a b/"), paths.toSet())
        assertEquals(setOf("outside", root.name), folder.list().orEmpty().toSet(), "nothing in the name ran")
    }

    @Test
    fun aFolderThatIsGoneIsAFailure() {
        assertEquals(1 to emptyList(), list(File(folder, "gone")))
    }

    private companion object {
        const val LIMIT_SECONDS = 10L
    }
}
