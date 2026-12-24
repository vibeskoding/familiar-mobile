package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.adapter.cli.EXIT_COMMAND_NOT_FOUND
import com.vibeskoding.familiar.adapter.cli.LOCATE_COMMAND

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
 * `pause`: waits for the next round. While an editor window holds sessions it ends as soon as one of those processes is
 * gone, because the person can go on from the phone then. That look is a shell builtin and starts no process.
 */
private val PAUSE_PART = $$"""
    pause() {
      waited=0
      while [ -n "$held" ] && [ "$waited" -lt "$1" ]; do
        sleep $$PANEL_LOOK_SECONDS; waited=$((waited + $$PANEL_LOOK_SECONDS)); alive=
        for pid in $held; do if kill -0 "$pid" 2>/dev/null; then alive="$alive $pid"; fi; done
        if [ "$alive" != "$held" ]; then held=$alive; return; fi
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
 * Watches the sessions of a computer until its channel closes (TE-30). Each round lists the sessions with the user's
 * own command and the conversation files by time and size, and prints only what changed since the round before; a file
 * is opened only when it changed. The phone therefore wakes only for a change. Files last written before
 * [sinceSeconds] (epoch) are taken as known in the first round.
 *
 * It only reads. The commands are the ones GNU, BSD and BusyBox share; `stat` has two spellings.
 */
internal fun feedScript(sinceSeconds: Long, pauseSeconds: Int = ROUND_PAUSE_SECONDS): String =
    listOf(LOCATE_COMMAND, AGENTS_PART, PAUSE_PART, FILES_PART).joinToString("\n", postfix = "\n") + $$"""
    since=$$sinceSeconds
    root=${CLAUDE_CONFIG_DIR:-$HOME/.claude}/projects
    tab=$(printf '\t')
    if stat -c %Y / >/dev/null 2>&1; then set -- -c '%Y %s %n'; else set -- -f '%m %z %N'; fi
    before=none; last_names=none; last_answer=; held=
    cd "$root" 2>/dev/null || cd /
    while :; do
      printed=
      if ! usable "$cli"; then cli=${FAMILIAR_CLI:-}; fi
      if ! usable "$cli"; then cli=$(command -v claude 2>/dev/null); fi
      agents
      if [ "$PWD" = / ]; then cd "$root" 2>/dev/null; fi
      if [ "$PWD" != / ]; then files "$@"; fi
      if [ -n "$printed" ]; then echo $${FeedMark.ROUND}; fi
      pause $$pauseSeconds
    done
    """.trimIndent() + "\n"
