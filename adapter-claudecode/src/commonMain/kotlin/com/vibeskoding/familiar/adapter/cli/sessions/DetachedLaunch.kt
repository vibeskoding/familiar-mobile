package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.text.shellQuote
import kotlin.time.Duration

/** How long the command may take to end after it was asked to, before it is ended without asking. */
private const val END_GRACE_SECONDS = 5

/** The most that is read of what the command printed, so that a command gone wrong cannot flood the phone. */
private const val OUTPUT_BYTES = 65_536

/**
 * `start_apart command...` starts the command in a session of its own and leaves its pid in `$!`. No tool here forks
 * again, because a background command of a script never leads a group. macOS has no `setsid` but has Perl. The last way
 * makes only a process group, which is enough: a channel without a terminal sends no hang-up signal.
 */
private val START_APART = $$"""
    start_apart() {
      if command -v setsid >/dev/null 2>&1; then setsid "$@" &
      elif command -v perl >/dev/null 2>&1; then perl -MPOSIX -e 'POSIX::setsid(); exec { $ARGV[0] } @ARGV' "$@" &
      else set -m; "$@" & set +m
      fi
    }
""".trimIndent()

/**
 * Leads one launch: `$1` is the longest time in seconds, the rest is the command, whose exit code it passes on. The
 * clock is in the group of the leader, which ends as a whole with the launch (as in the wrapper of every remote
 * script); the command is apart from both, so whatever it leaves running stays.
 */
private val LAUNCH_LEADER = $$"""
    unset FAMILIAR_RUN
    limit=$1; shift
    start_apart "$@"
    command=$!
    { sleep "$limit"; kill -TERM "$command"; sleep $$END_GRACE_SECONDS; kill -KILL "$command"; } 2>/dev/null &
    wait "$command"; code=$?
    trap "" TERM
    kill -TERM 0
    exit "$code"
""".trimIndent()

/**
 * The shell function `launch command...`: runs a command that leaves a session running, and prints the line
 * [LaunchMark.EXIT] with its exit code and the start of what it printed.
 *
 * The session must outlive the script, whose process group ends with the channel. Whether the command detaches it is
 * not ours to know, so the whole launch happens apart from the script. It inherits no pipe either: its output goes to
 * a file that has no name any more, because a session that held a pipe would keep the script waiting for its end. A
 * launch goes on when the phone leaves in the middle; its own clock of [limit] ends a command that hangs.
 */
internal fun detachedLaunch(limit: Duration): String {
    val leader = shellQuote("$START_APART\n$LAUNCH_LEADER").getOrNull().orEmpty()
    return "launch_leader=$leader\n$START_APART\n" + $$"""
        launch() {
          if ! kept=$(mktemp "${TMPDIR:-/tmp}/familiar.XXXXXX"); then
            printf '$${LaunchMark.EXIT}\t1\tno temporary file could be made\n'
            return
          fi
          exec 4>"$kept" 5<"$kept"
          rm -f "$kept"
          start_apart /bin/sh -c "$launch_leader" sh $${limit.inWholeSeconds} "$@" </dev/null >&4 2>&4 4>&- 5<&-
          wait "$!"; code=$?
          printf '$${LaunchMark.EXIT}\t%s\t%s\n' "$code" "$(head -c $$OUTPUT_BYTES <&5 | tr '\r\n\t' '   ')"
          exec 4>&- 5<&-
        }
    """.trimIndent()
}
