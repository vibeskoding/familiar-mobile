package com.vibeskoding.familiar.adapter.cli

/** The exit code of a POSIX shell for "command not found"; the scripts use it when no `claude` can be run. */
internal const val EXIT_COMMAND_NOT_FOUND: Int = 127

/**
 * Finds the command and leaves its absolute path in `cli` and the search path it needs in `PATH` (AR-15): first the
 * path the person chose, when a script before this one put it into `FAMILIAR_CLI` (US-011.4), then the
 * `PATH` of a plain ssh command, then the one of the user's login shell, then the usual install folders. A relative
 * entry of `PATH` is ignored. The login shell only starts `/bin/sh`, so its own syntax does not matter, and the answer
 * is the last line, so whatever its start files print does not either. The folder of the command joins `PATH` because
 * an npm install finds `node` beside it. When nothing is found, `usable` fails for `cli`.
 */
internal val LOCATE_COMMAND: String = """
    usable() { case "$1" in /*) [ -f "$1" ] && [ -x "$1" ] ;; *) return 1 ;; esac; }
    cli=${'$'}{FAMILIAR_CLI:-}
    if ! usable "${'$'}cli"; then cli=$(command -v claude 2>/dev/null); fi
    if ! usable "${'$'}cli"; then
      answer=$("${'$'}{SHELL:-/bin/sh}" -lc '/bin/sh -c "command -v claude; printenv PATH"' 2>/dev/null | tail -n 2)
      login_path=$(printf '%s\n' "${'$'}answer" | tail -n 1)
      cli=$(printf '%s\n' "${'$'}answer" | head -n 1)
      if usable "${'$'}cli"; then PATH=${'$'}login_path; fi
    fi
    if ! usable "${'$'}cli"; then
      for folder in "${'$'}HOME/.local/bin" /usr/local/bin /opt/homebrew/bin /home/linuxbrew/.linuxbrew/bin \
        "${'$'}HOME/.npm-global/bin" "${'$'}HOME/.bun/bin" "${'$'}HOME/.volta/bin" "${'$'}HOME"/.nvm/versions/node/*/bin; do
        cli=${'$'}folder/claude
        if usable "${'$'}cli"; then break; fi
      done
    fi
    if usable "${'$'}cli"; then PATH=${'$'}{cli%/*}:${'$'}PATH; export PATH; fi
""".trimIndent()

/** [LOCATE_COMMAND] for a script that can do nothing without the command: it ends with [EXIT_COMMAND_NOT_FOUND]. */
internal val FIND_COMMAND: String = LOCATE_COMMAND + "\n" + $$"""usable "$cli" || exit $$EXIT_COMMAND_NOT_FOUND"""

/**
 * Prints the session list. It is the documented read-only command of the CLI, run by the user's own binary; no file of
 * the CLI is opened. The search runs each time: it costs a few milliseconds when `PATH` or the login shell answers, and
 * an update that moves the command is found at the next call.
 */
internal val LIST_SESSIONS_SCRIPT: String = FIND_COMMAND + "\n" + """exec "${'$'}cli" agents --json --all""" + "\n"
