package com.vibeskoding.familiar.adapter.cli.sessions

/** As large a manifest as familiar-vscode reads: the shared trash stays readable by both, and by a phone's memory. */
private const val LARGEST_MANIFEST_BYTES = 1_048_576

/** The longest job record that is read; a real one is a few kilobytes. */
private const val RECORD_BYTES = 262_144

/** The end of the here-document that carries a manifest, which is one line that starts with `"`. */
private const val END_OF_MANIFEST = "FAMILIAR_MANIFEST"

/** Goes to the config folder; `real` is where that truly is. It needs a `tab`. */
private val AT_ROOT = $$"""
    export LC_ALL=C
    tab=$(printf '\t')
    cd "${CLAUDE_CONFIG_DIR:-$HOME/.claude}" || exit 1
    real=$(pwd -P)
    there() { [ -e "$1" ] || [ -h "$1" ]; }
    inside() {
      folder=$1
      while [ ! -d "$folder" ]; do case $folder in */*) folder=${folder%[/]*} ;; *) folder=. ;; esac; done
      case $(cd -P -- "$folder" && pwd -P)/ in "${2:-$real}"/*) return 0 ;; esac
      return 1
    }
""".trimIndent()

/**
 * `move_all`: moves each path of `list` from `from` to `to`, a prefix of each side. When one cannot move, or `seal`
 * fails after the last one, everything moved comes back. A hang-up does not stop it half way.
 */
private val MOVE_ALL = $$"""
    move_all() {
      trap '' HUP INT PIPE TERM
      moved= failed=
      for rel in $list; do
        target=$to$rel
        case $target in */*) mkdir -p "${target%[/]*}" 2>/dev/null ;; esac
        if ! there "$target" && mv "$from$rel" "$target" 2>/dev/null; then moved="$rel $moved"
        else failed=$rel; break; fi
      done
      if [ -z "$failed" ] && ! seal; then failed=manifest.json; fi
      if [ -z "$failed" ]; then return 0; fi
      back=1
      for rel in $moved; do
        if there "$from$rel" || ! mv "$to$rel" "$from$rel" 2>/dev/null; then back=0; fi
      done
      return 1
    }
""".trimIndent()

/** The script of [planTrashScript] after [AT_ROOT], for the session in `sid`. */
private val PLAN_PART = $$"""
    if stat -c %s / >/dev/null 2>&1; then how=-c format=%s; else how=-f format=%z; fi
    item() {
      there "$2" || return 0
      inside "${2%[/]*}" || { echo $${TrashMark.OUTSIDE}; exit 0; }
      size=$(find "$2" ! -type d -exec stat "$how" "$format" {} + 2>/dev/null |
        awk '{ files++; bytes += $1 } END { printf "%d\t%.0f", files, bytes }')
      printf '$${TrashMark.ITEM}\t%s\t%s\t%s\n' "$1" "$size" "$2"
    }
    printf '$${TrashMark.ROOT}\t%s\n' "$real"
    for folder in projects/*; do
      case ${folder#projects/} in *[!A-Za-z0-9-]*) continue ;; esac
      item transcript "$folder/$sid.jsonl"
      item sessionDir "$folder/$sid"
    done
    jobs=$(find jobs -mindepth 2 -maxdepth 2 -name state.json -exec \
      grep -ilE "\"(sessionId|resumeSessionId)\"[[:space:]]*:[[:space:]]*\"$sid\"" {} + 2>/dev/null |
      sed 's|^jobs/||; s|/state.json$||' | grep -E '^[0-9a-f]{6,64}$' | sort)
    for job in $jobs; do
      record=jobs/$job/state.json
      [ -f "$record" ] && [ ! -h "$record" ] || continue
      item job "jobs/$job"
      printf '$${TrashMark.RECORD}\t%s\t' "$job"
      head -c $$RECORD_BYTES "$record" | tr '\r\n\t' '   '
      echo
    done
    item sessionEnv "session-env/$sid"
    item fileHistory "file-history/$sid"
    item tasks "tasks/$sid"
""".trimIndent()

/**
 * Prints what there is of session [sessionId], a UUID: its conversation and session folder in every project, the folder
 * of each job whose record names the session anywhere, with that record, and its environment, file history and tasks.
 * It only reads. O(projects + jobs + files of the session).
 */
internal fun planTrashScript(sessionId: String): String =
    listOf(AT_ROOT, "sid=$sessionId", PLAN_PART).joinToString("\n", postfix = "\n")

/** Makes the new trash folder `dir` for the paths in `list` and starts `seal`, which writes its manifest. */
private val MOVE_START = $$"""
    for rel in $list; do inside "${rel%[/]*}" || { echo $${TrashMark.OUTSIDE}; exit 0; }; done
    umask 077
    mkdir -p trash
    inside trash || { echo $${TrashMark.OUTSIDE}; exit 0; }
    base=trash/familiar-$(date -u +%Y%m%dT%H%M%SZ)
    dir=$base
    count=0
    until mkdir "$dir" 2>/dev/null; do
      count=$((count + 1)); [ "$count" -lt 1000 ] || exit 1; dir=$base-$count
    done
    seal() {
      { printf '{"createdAt":"%s",' "$(date -u +%Y-%m-%dT%H:%M:%SZ)" && cat <<'$$END_OF_MANIFEST'
""".trimIndent()

/** Ends `seal`, moves, and takes the empty trash folder away again when nothing stayed in it. */
private val MOVE_END = $$"""
    $$END_OF_MANIFEST
      } >"$dir/manifest.json.tmp" && mv "$dir/manifest.json.tmp" "$dir/manifest.json"
    }
    from= to=$dir/
    if move_all; then echo $${TrashMark.MOVED}; exit 0; fi
    printf '$${TrashMark.FAILED}\t%s\t%s\t%s\n' "$failed" "$back" "${dir#trash/}"
    if [ "$back" = 1 ]; then
      rm -f "$dir/manifest.json.tmp"
      find "$dir" -depth -type d -exec rmdir {} + 2>/dev/null
    fi
""".trimIndent()

/**
 * Moves [paths], each of which [fits] a kind, into a new trash folder and writes its manifest, whose last part is
 * [manifest]; see [manifestRest].
 */
internal fun moveToTrashScript(paths: List<String>, manifest: String): String {
    val list = "list='${paths.joinToString(" ")}'"
    return listOf(AT_ROOT, MOVE_ALL, list, MOVE_START, manifest, MOVE_END).joinToString("\n", postfix = "\n")
}

/** The script of [listTrashScript] after [AT_ROOT]. */
private val LIST_PART = $$"""
    cd trash 2>/dev/null || exit 0
    inside . || { echo $${TrashMark.OUTSIDE}; exit 0; }
    for dir in familiar-*; do
      [ -d "$dir" ] && [ ! -h "$dir" ] || continue
      file=$dir/manifest.json
      if ! there "$file" && there "$dir/restored.json"; then continue; fi
      printf '$${TrashMark.ENTRY}\t%s\t' "$dir"
      if [ -f "$file" ] && [ ! -h "$file" ] && [ "$(wc -c <"$file")" -le $$LARGEST_MANIFEST_BYTES ]; then
        tr '\r\n\t' '   ' <"$file"
      fi
      echo
    done
""".trimIndent()

/**
 * Prints every folder of the trash that was not restored, each with its manifest on one line; a folder that an
 * interrupted delete left without one comes with none. It only reads.
 */
internal fun listTrashScript(): String = listOf(AT_ROOT, LIST_PART).joinToString("\n", postfix = "\n")

/** The script of [restoreTrashScript] after the names of what it restores. */
private val RESTORE_PART = $$"""
    [ -d "$dir" ] && [ ! -h "$dir" ] || { echo $${TrashMark.MISSING}; exit 0; }
    inside "$dir" || { echo $${TrashMark.OUTSIDE}; exit 0; }
    kept=$(cd -P -- "$dir" && pwd -P)
    for file in projects/*/$sid.jsonl; do there "$file" && { echo $${TrashMark.IN_THE_WAY}; exit 0; }; done
    for rel in $list; do
      there "$dir/$rel" || { echo $${TrashMark.MISSING}; exit 0; }
      inside "$dir/${rel%[/]*}" "$kept" && inside "${rel%[/]*}" || { echo $${TrashMark.OUTSIDE}; exit 0; }
      there "$rel" && { echo $${TrashMark.IN_THE_WAY}; exit 0; }
    done
    seal() { mv "$dir/manifest.json" "$dir/restored.json"; }
    from=$dir/ to=
    if move_all; then echo $${TrashMark.MOVED}; exit 0; fi
    printf '$${TrashMark.FAILED}\t%s\t%s\t%s\n' "$failed" "$back" "${dir#trash/}"
""".trimIndent()

/**
 * Moves [paths] of session [sessionId] out of the trash folder [folder] back to their places. It moves nothing when one
 * of them is missing, when a place is taken, or when the session has a conversation again.
 */
internal fun restoreTrashScript(folder: String, sessionId: String, paths: List<String>): String {
    val names = "dir=trash/$folder\nsid=$sessionId\nlist='${paths.joinToString(" ")}'"
    return listOf(AT_ROOT, MOVE_ALL, names, RESTORE_PART).joinToString("\n", postfix = "\n")
}
