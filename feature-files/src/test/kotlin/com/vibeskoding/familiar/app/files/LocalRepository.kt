package com.vibeskoding.familiar.app.files

import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.text.shellQuote
import java.nio.file.Path
import kotlin.io.path.createParentDirectories
import kotlin.io.path.writeText
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

/** A git repository in [folder] on this machine, changed the way a person would. */
class LocalRepository(private val host: LocalHost, val folder: Path) {
    /** Runs git with a name of its own, so that nothing of the developer's setup is needed. */
    suspend fun git(vararg arguments: String): String {
        val command = arguments.joinToString(" ") { shellQuote(it).getOrNull().orEmpty() }
        val identity = "-c user.name=t -c user.email=t@example.com -c init.defaultBranch=main"
        val done = host.run("cd '$folder' && git $identity $command", 30.seconds).getOrNull()
        assertEquals(0, done?.exitCode, command)
        return done?.stdout.orEmpty()
    }

    suspend fun commitAll() {
        git("add", ".")
        git("commit", "-q", "-m", "All")
    }

    fun put(path: String, text: String): Path =
        folder.resolve(path).createParentDirectories().also { it.writeText(text) }
}
