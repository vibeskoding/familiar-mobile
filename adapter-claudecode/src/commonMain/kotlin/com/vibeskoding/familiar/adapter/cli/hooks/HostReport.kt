package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.approval.InstallError

/** The `name value` lines that a script of [HookScripts] printed. They come from the computer and are untrusted. */
internal class HostReport(output: String) {
    private val lines = output.lineSequence().map { it.substringBefore(' ') to it.substringAfter(' ', "") }.toList()

    fun first(name: String): String? = lines.firstOrNull { it.first == name }?.second

    fun has(name: String, value: String): Boolean = (name to value) in lines

    /** The lines that name files and their digests, as text: what the phone compares with what it installed. */
    val listing: String = lines.filter { it.first in LISTED }.joinToString("\n") { "${it.first} ${it.second}" }

    /** The last line: a script writes it only when everything before it worked. */
    val last: String = output.trimEnd('\n').substringAfterLast('\n')

    /** The computer's clock in epoch seconds. */
    val now: Long? get() = first("now")?.toLongOrNull()

    private companion object {
        val LISTED = setOf("link", "file", "linked", "settings")
    }
}

/** The answer of [HookScripts.PROBE]. */
internal data class HostFacts(val place: HookPlace, val userHome: String) {
    companion object {
        fun of(report: HostReport): Outcome<HostFacts, InstallError> {
            val config = pathOf(report, "config")
            val userHome = pathOf(report, "home")
            val state = pathOf(report, "state")
            val spool = pathOf(report, "spool")
            val sound = config != null && userHome != null && state != null && spool != null
            return problem(report, config)?.let { Outcome.Failure(it) } ?: if (sound) {
                Outcome.Success(HostFacts(HookPlace(config, spool, state), userHome))
            } else {
                Outcome.Failure(InstallError.UnsafeFolder(report.first("config").orEmpty()))
            }
        }

        private fun problem(report: HostReport, config: String?): InstallError? {
            val terminal = report.first("login").orEmpty()
            return report.first("lacks")?.let(InstallError::ToolMissing)
                ?: report.first("unsafe")?.let(InstallError::UnsafeFolder)
                ?: InstallError.HooksDisabled.takeIf { report.has("managed", "yes") }
                ?: config?.takeIf { it != terminal }?.let { InstallError.TwoConfigFolders(it, terminal) }
        }

        private fun pathOf(report: HostReport, name: String): String? = report.first(name)?.takeIf(::isPlainPath)
    }
}

/**
 * True for an absolute path that is safe in a settings entry and a script: no `..` part, no control character, and no
 * replacement character, which stands for bytes that are not UTF-8: such a path would name another file.
 */
internal fun isPlainPath(path: String): Boolean = path.startsWith('/') &&
    path.none { it.isISOControl() || it == UNREADABLE } &&
    path.drop(1).split('/').none { it.isEmpty() || it == "." || it == ".." }

private const val UNREADABLE = '\uFFFD'
