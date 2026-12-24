package com.vibeskoding.familiar.host.files

internal const val EXIT_NO_FOLDER = 3
internal const val EXIT_NO_GIT = 4
internal const val EXIT_NO_REPOSITORY = 5
internal const val EXIT_STARTS_PROGRAM = 6

/** Caps of one answer: they bound the memory of the phone, and the screen says when one was reached. */
internal const val MAX_CHANGED_PATHS = 10_000
private const val MAX_ANSWER_BYTES = 2 * 1024 * 1024

/** Stands after a zero character at the end of a diff that git finished; without it the diff was cut. */
internal const val DIFF_DONE = "exit 0"

/**
 * Enters `$1` and finds the repository. Git never waits for a lock the agent holds, never asks for a password, never
 * fetches, and never starts a program that the repository names: it has no hooks, checks no signature, the filters in
 * its own configuration are emptied, and a git too old for that is left alone. The filters of the person's own
 * configuration, such as those of large files, still run.
 *
 * The repository is found once and named to every later call: its work tree may hold another repository, whose filters
 * nobody has emptied.
 */
internal val ENTER_REPOSITORY = """
    cd -- "${'$'}1" || exit $EXIT_NO_FOLDER
    command -v git >/dev/null 2>&1 || exit $EXIT_NO_GIT
    export LC_ALL=C GIT_OPTIONAL_LOCKS=0 GIT_TERMINAL_PROMPT=0 GIT_ALLOW_PROTOCOL=none
    git() {
        command git -c core.fsmonitor=false -c core.hooksPath=/dev/null -c diff.autoRefreshIndex=false \
            -c log.showSignature=false -c core.quotePath=false --no-pager "${'$'}@"
    }
    top=$(git rev-parse --show-toplevel 2>/dev/null) || exit $EXIT_NO_REPOSITORY
    folder=$(git rev-parse --absolute-git-dir 2>/dev/null) || exit $EXIT_NO_REPOSITORY
    export GIT_DIR="${'$'}folder" GIT_WORK_TREE="${'$'}top"
    filters=$(for scope in --local --worktree; do
        git config "${'$'}scope" --includes --name-only --get-regexp '^filter\.' 2>/dev/null
    done)
    count=0
    while IFS= read -r key; do
        [ -n "${'$'}key" ] || continue
        export "GIT_CONFIG_KEY_${'$'}count=${'$'}key" "GIT_CONFIG_VALUE_${'$'}count="
        export "GIT_CONFIG_COUNT=$((count + 1))"
        [ -z "$(git config --get "${'$'}key")" ] || exit $EXIT_STARTS_PROGRAM
        count=$((count + 1))
    done <<KEYS
    ${'$'}filters
    KEYS
""".trimIndent()

/** A submodule has a configuration of its own, so git does not look into its work tree. */
internal val STATUS_SCRIPT = """
    printf '%s\0' "${'$'}top"
    git status --porcelain=v2 -z --branch --ignored --ignore-submodules=dirty | head -c $MAX_ANSWER_BYTES
""".trimIndent()

internal const val LAST_COMMIT_SCRIPT = "git log -1 --format='%ct %s'"

/** What the work tree is compared with: the last commit, or nothing before the first one. */
private val FIND_BASE = """
    cd -- "${'$'}top" || exit $EXIT_NO_FOLDER
    base=$(git rev-parse -q --verify HEAD) || base=$(git hash-object -t tree /dev/null)
    compare() {
        git diff --no-ext-diff --no-textconv --no-color \
            --submodule=short --ignore-submodules=dirty -M "${'$'}@"
    }
""".trimIndent()

internal val COUNTS_SCRIPT = FIND_BASE + "\n" + """
    compare --numstat -z "${'$'}base" | head -c $MAX_ANSWER_BYTES
""".trimIndent()

/**
 * Compares the path `$2`, which was `$3` before: the size on both sides, then the diff and how git ended. Only these
 * two files count: where one of them is or was a folder, what it holds has rules of its own.
 */
internal val DIFF_SCRIPT = FIND_BASE + "\n" + """
    before=$(git cat-file -s "${'$'}base:${'$'}3" 2>/dev/null)
    after=
    [ -f "${'$'}2" ] && [ ! -L "${'$'}2" ] && after=$(wc -c < "${'$'}2")
    set -- ":(top,literal)${'$'}3" ":(top,literal)${'$'}2" \
        ":(top,exclude,literal)${'$'}3/" ":(top,exclude,literal)${'$'}2/"
    printf '%s\0%s\0' "${'$'}before" "${'$'}after"
    { compare "${'$'}base" -- "${'$'}@"; printf '\0exit %s' "${'$'}?"; } | head -c $MAX_ANSWER_BYTES
""".trimIndent()
