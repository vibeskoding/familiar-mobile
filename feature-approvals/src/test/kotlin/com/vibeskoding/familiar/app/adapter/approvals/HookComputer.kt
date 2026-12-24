package com.vibeskoding.familiar.app.adapter.approvals

import com.vibeskoding.familiar.adapter.cli.hooks.HookEvent
import com.vibeskoding.familiar.core.signing.hex
import com.vibeskoding.familiar.host.security.AnswerKey
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlin.io.path.absolute
import kotlin.io.path.copyTo
import kotlin.io.path.createDirectories
import kotlin.io.path.createSymbolicLinkPointingTo
import kotlin.io.path.deleteRecursively
import kotlin.io.path.exists
import kotlin.io.path.moveTo
import kotlin.io.path.readBytes
import kotlin.io.path.readLines
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText

/** The real hook in a scratch folder below `build/`; nothing outside it is touched. */
internal class HookComputer(keys: SoftwareKeys) : AutoCloseable {
    private val hook = Path.of(checkNotNull(System.getProperty("familiar.hook.bundle")), "familiar-hook")
    private val root = Files.createTempDirectory(Path.of("build").absolute().createDirectories(), "hook-")
    private val home = folder("config/familiar")
    private val spool = folder("runtime")
    private val state = folder("state")
    private val processes = mutableListOf<Process>()

    init {
        listOf("payload", "decision", "cancel", "signature").forEach { folder("runtime/$it") }
        val bundle = folder("config/familiar/hooks/${JvmSha256.hex(hook.readBytes())}")
        hook.copyTo(bundle.resolve("familiar-hook"))
        home.resolve("hooks/current").createSymbolicLinkPointingTo(bundle.fileName)
        home.resolve("allowed_signers").writeText(
            """
            familiar-phone namespaces="familiar-decision" ${keys.public(AnswerKey.Approve).keyFileFields()} phone
            familiar-phone namespaces="familiar-deny" ${keys.public(AnswerKey.Deny).keyFileFields()} phone
            """.trimIndent() + "\n",
        )
    }

    private fun folder(path: String): Path = root.resolve(path).also {
        Files.createDirectories(it)
        Files.setPosixFilePermissions(it, PosixFilePermissions.fromString("rwx------"))
    }

    /** Starts the hook with [stdin], waits for its request and lets [answer] build the decision file. */
    fun ask(stdin: String, answer: (HookEvent.Asked, ByteArray) -> ByteArray): String {
        spool.resolve("lease").writeText("${Instant.now().epochSecond + LEASE_S}\n")
        val process = ProcessBuilder(command()).start()
        processes += process
        process.outputStream.use { it.write(stdin.encodeToByteArray()) }
        val asked = nextRequest()
        val decision = spool.resolve("decision").resolve(asked.id)
        val temporary = spool.resolve("decision").resolve("${asked.id}.tmp")
        temporary.writeBytes(answer(asked, spool.resolve("payload").resolve(asked.id).readBytes()))
        temporary.moveTo(decision)
        val output = process.inputStream.readAllBytes().decodeToString()
        check(process.waitFor(LIMIT_S, TimeUnit.SECONDS)) { "the hook did not end" }
        return output
    }

    private fun command() = listOf(
        "/usr/bin/env", "-i", "/bin/sh", home.resolve("hooks/current/familiar-hook").toString(),
        "PermissionRequest", spool.toString(), state.toString(), home.toString(), HOST_ID, "$LIMIT_S",
    )

    private fun nextRequest(): HookEvent.Asked {
        val events = state.resolve("events.jsonl")
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(LIMIT_S)
        while (System.nanoTime() < deadline) {
            val asked = if (events.exists()) events.readLines().firstNotNullOfOrNull(::waiting) else null
            if (asked != null) return asked
            Thread.onSpinWait()
        }
        error("no request arrived")
    }

    private fun waiting(line: String): HookEvent.Asked? =
        (HookEvent.parse(line) as? HookEvent.Asked)?.takeIf { spool.resolve("payload").resolve(it.id).exists() }

    @OptIn(kotlin.io.path.ExperimentalPathApi::class)
    override fun close() {
        processes.forEach { it.destroyForcibly() }
        root.deleteRecursively()
    }

    companion object {
        const val HOST_ID = "c0ffee00-1111-4222-8333-444455556666"
        private const val LEASE_S = 40
        private const val LIMIT_S = 10L
    }
}
