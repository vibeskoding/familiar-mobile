package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.adapter.cli.EXIT_COMMAND_NOT_FOUND
import com.vibeskoding.familiar.adapter.cli.LOCATE_COMMAND
import com.vibeskoding.familiar.adapter.cli.agents.AGENT_GAIN_PART
import com.vibeskoding.familiar.adapter.cli.agents.ROUND_MARK
import com.vibeskoding.familiar.core.transcript.AGENT_LONG_QUIET
import com.vibeskoding.familiar.core.transcript.AGENT_QUIET

/** Pause between two rounds on the computer (architecture section 6.1); a round that finds no change prints nothing. */
internal const val ROUND_PAUSE_SECONDS: Int = 15

/** How often the pause looks whether an editor window let go of a session (US-049.3: within 5 s). */
private const val PANEL_LOOK_SECONDS = 3

/** Longest run of one list command: a cold start on a busy computer takes a few seconds. */
private const val LIST_SECONDS = 20

/** How much of the start of a conversation file is read: its folder, its first prompt and its fork marks. */
private const val HEAD_BYTES = 65_536

/** How much of the end is read: the latest titles and how the last turn ended. */
private const val TAIL_BYTES = 262_144

/** Whole minutes of the two windows of [agentRuns], rounded up: a file past one is past that patience for certain. */
private val QUIET_MINUTES = AGENT_QUIET.inWholeMinutes + 1
private val LONG_QUIET_MINUTES = AGENT_LONG_QUIET.inWholeMinutes + 1

/**
 * `agents`: prints the agent list and the processes an editor window started, when the answer changed. `limited` keeps
 * the command in the process group of the script, so that it ends with the channel; GNU `timeout` does so only with
 * `--foreground`, and BusyBox, which has no such option, always does.
 */
private val AGENTS_PART = $$"""
    limited() {
      if timeout --foreground 1 true 2>/dev/null; then timeout --foreground $$LIST_SECONDS "$@"
      elif command -v perl >/dev/null 2>&1; then perl -e 'alarm shift; exec @ARGV' $$LIST_SECONDS "$@"
      elif command -v timeout >/dev/null 2>&1; then timeout $$LIST_SECONDS "$@"
      else "$@"; fi
    }
    one_line() { tr '\r\n\t' '   '; }
    panels() {
      for pid in $(printf '%s' "$1" | grep -o '"pid": *[0-9]*' | tr -dc '0-9\n'); do
        parent=$(ps -o ppid= -p "$pid" 2>/dev/null | tr -d ' ')
        case $(ps -o args= -p "${parent:-0}" 2>/dev/null) in *--type=extensionHost*) printf ' %s' "$pid" ;; esac
      done
    }
    agents() {
      raw=; code=$$EXIT_COMMAND_NOT_FOUND
      if usable "$cli"; then
        raw=$(cd; limited "$cli" agents --json --all 2>/dev/null </dev/null); code=$?
        if [ "$code" -ne 0 ]; then raw=$(cd; limited "$cli" agents --json --all 2>&1 </dev/null | head -c 800); fi
      fi
      answer=$code$tab$(printf '%s' "$raw" | one_line)
      if [ "$answer" = "$last_answer" ]; then return; fi
      last_answer=$answer; printed=1
      held=$(panels "$raw")
      printf '$${FeedMark.PANELS}\t%s\n' "$held"
      printf '$${FeedMark.AGENTS}\t%s\n' "$answer"
    }
""".trimIndent()

/**
 * `clients`: prints the jobs that an attach client of another connection is on, a terminal at the computer included,
 * when that set changed (US-050). The clients of this connection are the phone's own: they run under the same SSH
 * server process as this script. Where there is none, as with another SSH server, the two cannot be told apart and
 * nothing is marked. It also collects the processes [PAUSE_PART] watches. O(processes) once a round.
 */
private val CLIENTS_PART = $$"""
    attached() {
      { ps -A -o pid,ppid,args 2>/dev/null || ps -o pid,ppid,args 2>/dev/null; } | awk -v me="$$" '
        function server(p, steps) {
          for (steps = 0; p > 1 && steps < 64; steps++) {
            if (args[p] ~ /^sshd(-session)?:/) return p
            p = parent[p]
          }
          return 0
        }
        $1 ~ /^[0-9]+$/ {
          parent[$1] = $2; text = $0; sub(/^ *[0-9]+ +[0-9]+ +/, "", text); args[$1] = text
        }
        END {
          own = server(me)
          if (!own) exit
          for (p in args) {
            if (match(args[p], / attach [0-9a-f]+( |$)/) && server(p) != own) {
              split(substr(args[p], RSTART, RLENGTH), word, " "); print p " " word[2]
            }
          }
        }' | sort -n
    }
    clients() {
      found=$(attached)
      if [ "$found" != "$last_found" ]; then
        last_found=$found; printed=1
        printf '$${FeedMark.ATTACHED}\t%s\n' "$(printf '%s\n' "$found" | awk '{ print $2 }' | tr '\n' ' ')"
      fi
      watched=
      for pid in $held $(printf '%s\n' "$found" | awk '{ print $1 }'); do
        if kill -0 "$pid" 2>/dev/null; then watched="$watched $pid"; fi
      done
    }
""".trimIndent()

/**
 * `pause`: waits for the next round. While an editor window or an attach client holds sessions it ends as soon as one
 * of those processes is gone, because the person can go on from the phone then. That look is a shell builtin and starts
 * no process.
 */
private val PAUSE_PART = $$"""
    pause() {
      waited=0
      while [ -n "$watched" ] && [ "$waited" -lt "$1" ]; do
        sleep $$PANEL_LOOK_SECONDS; waited=$((waited + $$PANEL_LOOK_SECONDS)); alive=
        for pid in $watched; do if kill -0 "$pid" 2>/dev/null; then alive="$alive $pid"; fi; done
        if [ "$alive" != "$watched" ]; then return; fi
      done
      if [ "$waited" -lt "$1" ]; then sleep $(($1 - waited)); fi
    }
""".trimIndent()

/** `files`: prints the names and the facts of the conversation files that changed since the last round. */
private val FILES_PART = $$"""
    parts() {
      while read -r time size file; do
        printf '\001%s\t%s\t%s\n' "$time" "$size" "$file"
        head -c $$HEAD_BYTES "$file" 2>/dev/null
        printf '\n\002\n'
        if [ "$size" -gt $$HEAD_BYTES ]; then tail -c $$TAIL_BYTES "$file" 2>/dev/null; fi
        printf '\n'
      done
    }
    files() {
      now=$(find . -mindepth 2 -maxdepth 2 -type f -name '*.jsonl' -exec stat "$@" {} + 2>/dev/null | sort -rn)
      if [ "$now" = "$before" ]; then return; fi
      printed=1
      names=$(printf '%s\n' "$now" | sed 's|^.*/||; s|\.jsonl$||' | sort | tr '\n' ' ')
      if [ "$names" != "$last_names" ]; then last_names=$names; printf '$${FeedMark.NAMES}\t%s\n' "$names"; fi
      { printf '%s\n' "$before"; echo =; printf '%s\n' "$now"; } |
        awk -v since="$since" '
          $0 == "=" { late = 1; next }
          !late { old[$0] = 1; next }
          $0 != "" && !($0 in old) && $1 >= since' |
        parts | awk "$facts"
      before=$now; since=0
    }
    facts='$$FACTS_PROGRAM'
""".trimIndent()

/**
 * `subagents`: prints what the agent files of all sessions gained, then the computer's time. It looks only at files
 * written so lately that their agent can still count as running, over the same channel and once a round (DEC-28). The
 * time is printed again when a file leaves one of the two windows, because the count changes without a new byte then.
 */
private val SUBAGENTS_PART = $$"""
    agent_files() {
      minutes=$1; shift
      find . -mindepth 4 -maxdepth 4 -type f -path '*/subagents/agent-*.jsonl' -mmin "-$minutes" "$@" 2>/dev/null
    }
    subagents() {
      recent=$(agent_files $$LONG_QUIET_MINUTES -exec stat "$ids_flag" "$ids_format" {} + | sort | tr '|' '\t')
      young=
      if [ -n "$recent" ]; then young=$(agent_files $$QUIET_MINUTES | sort); fi
      if [ "$recent=$young" = "$agents_before" ]; then return; fi
      agents_before=$recent=$young
      gain "$recent"
      printed=1
      printf '$$ROUND_MARK\t%s\n' "$(date +%s)" || exit 0
    }
""".trimIndent()

/**
 * Watches the sessions of a computer until its channel closes (TE-30). Each round lists the sessions with the user's
 * own command and the conversation files by time and size, and prints only what changed since the round before; a file
 * is opened only when it changed. The phone therefore wakes only for a change. Files last written before
 * [sinceSeconds] (epoch) are taken as known in the first round.
 *
 * It only reads. The commands are the ones GNU, BSD and BusyBox share; `stat` has two spellings.
 */
internal fun feedScript(sinceSeconds: Long, pauseSeconds: Int = ROUND_PAUSE_SECONDS): String =
    listOf(LOCATE_COMMAND, AGENTS_PART, CLIENTS_PART, PAUSE_PART, FILES_PART, AGENT_GAIN_PART, SUBAGENTS_PART)
        .joinToString("\n", postfix = "\n") + $$"""
    since=$$sinceSeconds
    root=${CLAUDE_CONFIG_DIR:-$HOME/.claude}/projects
    tab=$(printf '\t')
    if stat -c %Y / >/dev/null 2>&1; then set -- -c '%Y %s %n'; ids_flag=-c ids_format='%i|%s|%n'
    else set -- -f '%m %z %N'; ids_flag=-f ids_format='%i|%z|%N'; fi
    before=none; last_names=none; last_answer=; held=; known=; agents_before==; last_found=; watched=
    cd "$root" 2>/dev/null || cd /
    while :; do
      printed=
      if ! usable "$cli"; then cli=${FAMILIAR_CLI:-}; fi
      if ! usable "$cli"; then cli=$(command -v claude 2>/dev/null); fi
      agents
      clients
      if [ "$PWD" = / ]; then cd "$root" 2>/dev/null; fi
      if [ "$PWD" != / ]; then files "$@"; subagents; fi
      if [ -n "$printed" ]; then echo $${FeedMark.ROUND}; fi
      pause $$pauseSeconds
    done
    """.trimIndent() + "\n"
