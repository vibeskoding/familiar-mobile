package com.vibeskoding.familiar.adapter.cli.probe

import com.vibeskoding.familiar.adapter.cli.LOCATE_COMMAND
import com.vibeskoding.familiar.adapter.cli.driver.actionsOff
import com.vibeskoding.familiar.core.computer.CliFindings
import com.vibeskoding.familiar.core.computer.CliVersion
import com.vibeskoding.familiar.core.computer.CommandFinding
import com.vibeskoding.familiar.core.computer.PermissionFinding
import com.vibeskoding.familiar.core.computer.VersionedFeature
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.text.shellQuote
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.computer.CliProbe
import com.vibeskoding.familiar.host.computer.ProbedCli
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.terminal.GuardedAction
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** The whole check has 10 seconds on a local network (US-011.7); a cold start of the command takes a few. */
private val PROBE_TIMEOUT: Duration = 10.seconds

/** A settings file is a few kilobytes; the read is bounded so that a wrong file costs no memory on the computer. */
private const val MAX_SETTINGS_BYTES = 1_048_576

/**
 * Prints one fact a line. It runs the command once exactly as the phone runs it, without a login shell, so a path
 * that works only in a terminal of the computer does not pass (DEC-126). Of the settings of the user only two facts
 * leave the computer: the word of the default permission mode, and whether a rule allows every shell command.
 */
private val PROBE_BODY: String = """
    printf 'shell %s\n' "${'$'}{SHELL:-/bin/sh}"
    plain=${'$'}(command -v claude 2>/dev/null)
    $LOCATE_COMMAND
    if [ -n "${'$'}chosen" ]; then
      if usable "${'$'}chosen"; then cli=${'$'}chosen; PATH=${'$'}{cli%/*}:${'$'}PATH; export PATH
      else cli=; printf 'bad chosen\n'; fi
    fi
    if usable "${'$'}cli"; then
      printf 'command %s\n' "${'$'}cli"
      if [ "${'$'}cli" = "${'$'}plain" ]; then printf 'plain yes\n'; fi
      version=${'$'}(cd; "${'$'}cli" --version </dev/null 2>/dev/null)
      printf 'runs %s\n' "${'$'}?"
      printf 'version %s\n' "${'$'}(printf '%s\n' "${'$'}version" | head -n 1)"
    fi
    settings=${'$'}{CLAUDE_CONFIG_DIR:-${'$'}HOME/.claude}/settings.json
    if [ -f "${'$'}settings" ] && [ -r "${'$'}settings" ]; then
      flat=${'$'}(head -c $MAX_SETTINGS_BYTES "${'$'}settings" | tr -d '\n\r')
      printf 'mode %s\n' "${'$'}(printf '%s\n' "${'$'}flat" |
        sed -n 's/.*"defaultMode"[[:space:]]*:[[:space:]]*"\([A-Za-z]\{1,40\}\)".*/\1/p')"
      if printf '%s\n' "${'$'}flat" | grep -o '"allow"[[:space:]]*:[[:space:]]*\[[^]]*\]' |
        grep -q -E '"Bash(\(\*(:\*)?\))?"'; then printf 'allows every\n'; fi
    fi
""".trimIndent()

/** Looks for the command with one read-only script (TE-21, TE-22). */
public class ScriptCliProbe : CliProbe {
    override suspend fun probe(link: HostLink, chosenPath: String?): Outcome<ProbedCli, HostError> =
        when (val quoted = shellQuote(chosenPath.orEmpty())) {
            is Outcome.Failure -> Outcome.Failure(HostError.Rejected("the chosen path cannot be a path"))

            is Outcome.Success -> link.run("chosen=${quoted.value}\n$PROBE_BODY\n", PROBE_TIMEOUT)
                .map { probedCli(it.stdout, chosenPath) }
        }
}

/** The facts in the output of the script; every value is untrusted. O(n) in the length of the output. */
internal fun probedCli(output: String, chosenPath: String?): ProbedCli {
    val facts = output.lineSequence()
        .filter { ' ' in it }
        .associate { it.substringBefore(' ') to it.substringAfter(' ').trim() }
    val versionText = facts["version"].orEmpty()
    val findings = CliFindings(
        shell = facts["shell"].orEmpty(),
        command = commandIn(facts, chosenPath),
        versionText = versionText,
        permission = PermissionFinding(facts["mode"]?.ifEmpty { null }, "allows" in facts),
    )
    return ProbedCli(findings, featuresOffAt(CliVersion.of(versionText)))
}

private fun commandIn(facts: Map<String, String>, chosenPath: String?): CommandFinding {
    val path = facts["command"]
    return when {
        "bad" in facts -> CommandFinding.ChosenNotRunnable(chosenPath.orEmpty())
        path == null -> CommandFinding.NotFound
        facts["runs"] != "0" -> CommandFinding.DoesNotRun(path)
        else -> CommandFinding.Found(path, onPlainPath = "plain" in facts)
    }
}

/** Nothing is named for a version that could not be read: then nobody knows what the computer runs. */
private fun featuresOffAt(version: CliVersion?): Set<VersionedFeature> =
    version?.let { read -> actionsOff(read.toString()).map(::featureOf).toSet() }.orEmpty()

private fun featureOf(action: GuardedAction): VersionedFeature = when (action) {
    GuardedAction.SwitchMode -> VersionedFeature.ModeSwitch
    GuardedAction.Rewind -> VersionedFeature.Rewind
    GuardedAction.Fork -> VersionedFeature.Fork
    GuardedAction.StopAgent -> VersionedFeature.StopAgent
    GuardedAction.StopTask -> VersionedFeature.StopTask
    GuardedAction.SendToBackground -> VersionedFeature.SendToBackground
    GuardedAction.TakeBack -> VersionedFeature.TakeBack
    GuardedAction.TrustFolder -> VersionedFeature.Trust
    GuardedAction.RunCommand -> VersionedFeature.ShellMode
}
