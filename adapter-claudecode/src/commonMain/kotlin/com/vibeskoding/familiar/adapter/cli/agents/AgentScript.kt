package com.vibeskoding.familiar.adapter.cli.agents

import com.vibeskoding.familiar.core.model.SessionId

/** Seconds between two rounds; a round that finds no change prints nothing. */
internal const val AGENTS_PAUSE_SECONDS: Int = 2

/** The file beside an agent's own that says who started it holds a few short fields. */
private const val ABOUT_BYTES = 8_192

/**
 * Watches the files of the agents of session [id] until its channel closes and prints, for each that changed, what
 * [AGENT_PROGRAM] makes of the bytes it gained, then a line [ROUND_MARK] with the computer's time in seconds. The first
 * round always prints that line, so a session without agents is told apart from one that is still being read.
 *
 * The script remembers how far it read each file (path, number, size, end), so a file that grows is read once. A file
 * with another number, or a shorter one, starts again. A link is no agent of this session: the CLI links those of the
 * session it continues. It only reads, with the commands GNU, BSD and BusyBox share; `stat` has two spellings.
 * A round costs O(agents) and the new bytes.
 */
internal fun watchAgentsScript(id: SessionId, pauseSeconds: Int = AGENTS_PAUSE_SECONDS): String = $$"""
    export LC_ALL=C
    tab=$(printf '\t')
    root=${CLAUDE_CONFIG_DIR:-$HOME/.claude}
    if stat -c %i / >/dev/null 2>&1; then set -- -c '%i|%s|%n'; else set -- -f '%i|%z|%N'; fi
    facts='$$AGENT_PROGRAM'
    parts() {
      while IFS=$tab read -r file size start path; do
        printf '\001%s\t%s\t%s\t%s\n' "$file" "$size" "$start" "$path"
        printf '\003%s\n' "$(head -c $$ABOUT_BYTES "${path%.jsonl}.meta.json" 2>/dev/null | tr '\r\n\t' '   ')"
        tail -c "+$((start + 1))" "$path" 2>/dev/null | head -c "$((size - start))"
        printf '\002\n'
      done
    }
    known= before=none
    while :; do
      now=$(find "$root"/projects/*/'$${id.value}'/subagents -maxdepth 1 -type f -name 'agent-*.jsonl' \
        -exec stat "$@" {} + 2>/dev/null | sort | tr '|' '\t')
      if [ "$now" != "$before" ]; then
        found=$({ printf '%s\n' "$known"; echo =; printf '%s\n' "$now"; } | awk -F '\t' '
          $0 == "=" { late = 1; next }
          !late { file[$4] = $1; size[$4] = $2; end[$4] = $3; next }
          NF == 3 && !(file[$3] == $1 && size[$3] == $2) {
            start = file[$3] == $1 && size[$3] <= $2 ? end[$3] + 0 : 0
            print $1 "\t" $2 "\t" start "\t" $3
          }' | parts | awk "$facts")
        if [ -n "$found" ]; then
          printf '%s\n' "$found" || exit 0
          known=$({ printf '%s\n' "$known"; printf '%s\n' "$found" | cut -f 2,3,5,6; } | awk -F '\t' '
            NF == 4 { line[$4] = $0 }
            END { for (path in line) print line[path] }')
        fi
        before=$now
        printf '$$ROUND_MARK\t%s\n' "$(date +%s)" || exit 0
      fi
      sleep $$pauseSeconds
    done
""".trimIndent() + "\n"
