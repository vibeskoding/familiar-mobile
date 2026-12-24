package com.vibeskoding.familiar.adapter.cli.hooks

/**
 * The scripts that the phone runs on the computer for the hook files. Each is sent as text by the phone, so nothing on
 * the computer has to be trusted to run it. Every value goes in as one quoted word. They print `name value` lines,
 * which [HostReport] reads.
 */
internal object HookScripts {
    /** The same fixed search path as in the hook. */
    private val START = $$"""
        PATH=/usr/bin:/bin:/usr/local/bin:/opt/homebrew/bin:/run/current-system/sw/bin
        LC_ALL=C
        export PATH LC_ALL
        umask 077
        sum() {
          if command -v sha256sum > /dev/null; then line=$(sha256sum < "$1"); else line=$(shasum -a 256 < "$1"); fi
          printf '%s' "${line%% *}"
        }
        own() { [ -d "$1" ] && [ ! -L "$1" ] && [ -O "$1" ]; }
        private() { own "$1" && chmod 700 "$1"; }
        clean() { printf '%s' "$1" | tr '\000-\037\177' '[?*]'; }
        exact() { [ "$(printf '%s' "$1" | tr -d '\000-\037\177')" = "$1" ] && printf '%s' "$1"; }
        real() {
          case $1 in /*) ;; *) return 1 ;; esac
          found=$(cd -P "$1" 2> /dev/null && pwd -P && echo .)
          if [ -n "$found" ]; then found=${found%??}; else found=$1; fi
          exact "$found"
        }
    """.trimIndent() + "\n"

    /**
     * The CLI's configuration folder as this connection sees it and as a terminal does: a variable that only a login
     * profile sets is missing in a connection's own environment. Each is printed as it is named and without links; one
     * that is not known, or that cannot be printed exactly, is printed empty and never altered or guessed. The default
     * counts for the terminal only when its shell answered between the two marks. It changes nothing.
     */
    val FOLDERS: String = START + $$"""
        nl='
        '
        named=${CLAUDE_CONFIG_DIR:-$HOME/.claude}
        answer=$("${SHELL:-/bin/sh}" -lc 'echo; echo familiar-login; printenv CLAUDE_CONFIG_DIR; echo familiar-end' \
          < /dev/null 2> /dev/null)
        answer=$(printf '%s\n' "$answer" | sed -n '/^familiar-login$/,/^familiar-end$/p')
        login_named=
        case $answer in
          "familiar-login${nl}familiar-end") login_named=$HOME/.claude ;;
          "familiar-login$nl"*"${nl}familiar-end")
            login_named=${answer#*"$nl"}
            login_named=${login_named%"$nl"*}
            case $login_named in *"$nl"*) login_named= ;; esac
            ;;
        esac
        config=$(real "$named")
        login=$(real "$login_named")
        printf 'config %s\nlogin %s\nconfig-named %s\nlogin-named %s\n' \
          "$config" "$login" "$(exact "$named")" "$(exact "$login_named")"
    """.trimIndent() + "\n"

    /** Facts about the computer before an install. It changes nothing. */
    val PROBE: String = FOLDERS + $$"""
        state=${XDG_STATE_HOME:-$HOME/.local/state}/familiar
        run=${XDG_RUNTIME_DIR:-/run/user/$(id -u)}
        if own "$run"; then spool=$run/familiar; else spool=$state/run; fi
        printf 'home %s\nstate %s\nspool %s\n' \
          "$(real "$HOME")" "$(exact "$state")" "$(exact "$spool")"
        for tool in awk od find ssh-keygen; do command -v "$tool" > /dev/null || echo "lacks $tool"; done
        command -v sha256sum > /dev/null || command -v shasum > /dev/null || echo 'lacks sha256sum'
        [ -x /usr/bin/env ] || echo 'lacks env'
        ssh-keygen -Y verify < /dev/null 2>&1 | grep -Eiq 'illegal option|invalid option|unknown option' && echo 'lacks ssh-keygen'
        managed=/etc/claude-code/managed-settings.json
        if grep -Eqs '"(allowManagedHooksOnly|disableAllHooks)"[[:space:]]*:[[:space:]]*true' "$managed"; then echo 'managed yes'; fi
        [ ! -L "$config/familiar" ] || echo "unsafe $(clean "$config/familiar")"
        exit 0
    """.trimIndent()

    /** Makes the folders of an install, private to the person, and clears the bundle's from what is not ours. */
    fun folders(place: HookPlace, bundleSha: String): String = START + words(place) + $$"""
        for folder in "$home" "$home/hooks" "$home/backup" "$home/hooks/$$bundleSha" "$state"; do
          mkdir -p "$folder" && private "$folder" || { echo "unsafe $folder"; exit 0; }
        done
        find "$home/hooks/$$bundleSha" -mindepth 1 ! -name $$HOOK_FILE -exec rm -rf {} +
        echo 'done yes'
    """.trimIndent()

    /**
     * After the files were written: checks that the bundle arrived whole, closes it, copies the settings file and makes
     * the new bundle the current one in one step. A hook that waits keeps the bundle it was started from.
     */
    fun activate(place: HookPlace, bundleSha: String): String = START + words(place) + $$"""
        file=$home/hooks/$$bundleSha/$$HOOK_FILE
        [ "$(sum "$file")" = $$bundleSha ] || { echo 'done no'; exit 0; }
        chmod 500 "$file" && chmod 600 "$home/allowed_signers" "$home/host.json" || { echo 'done no'; exit 0; }
        if [ -f "$config/settings.json" ]; then
          copy=$home/backup/settings.$(date -u +%Y%m%dT%H%M%SZ).json
          # A second install in the same second never writes over the copy without our entries.
          [ -f "$copy" ] || cp "$config/settings.json" "$copy" || { echo 'done no'; exit 0; }
        fi
        rm -f "$home/hooks/next"
        ln -s $$bundleSha "$home/hooks/next" || { echo 'done no'; exit 0; }
        mv -fT "$home/hooks/next" "$home/hooks/current" 2> /dev/null ||
          mv -fh "$home/hooks/next" "$home/hooks/current" || { echo 'done no'; exit 0; }
        echo 'done yes'
    """.trimIndent()

    /**
     * Prints every file that must not change, and renews the lease only when all of them are exactly [expected]: the
     * hook waits for the phone only while this has just been true. The last line says so with [tag], a word that
     * nothing on the computer could know before.
     */
    fun watch(place: HookPlace, expected: String, leaseSeconds: Int, tag: String): String {
        val given = listOf("expected=${quoted(expected)}", "lease_s=$leaseSeconds", "tag=${quoted(tag)}")
        return START + words(place) + given.joinToString("") { "$it\n" } + WATCH
    }

    private val WATCH = $$"""
        seen=$(
          printf 'link %s\n' "$(clean "$(readlink "$home/hooks/current")")"
          for file in "$home/allowed_signers" "$home/host.json" "$home/hooks/current/"* "$home/hooks/current/".[!.]*; do
            [ -e "$file" ] || [ -L "$file" ] || continue
            kind=file
            [ ! -L "$file" ] || kind=linked
            printf '%s %s %s\n' "$kind" "$(sum "$file")" "$(clean "${file#"$home/"}")"
          done
          printf 'settings %s\n' "$(sum "$config/settings.json")"
        ) 2> /dev/null
        now=$(date +%s)
        printf 'now %s\n%s\n' "$now" "$seen"
        if [ "$seen" != "$expected" ]; then
          rm -f "$spool/lease"
          exit 0
        fi
        for folder in "$spool" "$spool/payload" "$spool/decision" "$spool/cancel" "$spool/signature" "$state"; do
          mkdir -p "$folder" && private "$folder" || { echo "unsafe $folder"; exit 0; }
        done
        printf '%s\n' "$((now + lease_s))" > "$spool/lease.next" && mv -f "$spool/lease.next" "$spool/lease" || exit 0
        size=$(wc -c < "$state/events.jsonl" 2> /dev/null || echo 0)
        [ "$size" -le $$MAX_EVENT_BYTES ] || mv -f "$state/events.jsonl" "$state/events.1.jsonl"
        find "$state" -name 'events.*' -type f -mtime +$$EVENT_DAYS -exec rm -f {} +
        printf 'lease %s\n' "$tag"
    """.trimIndent()

    /**
     * The requests that still wait, then the last events and every new one, for as long as the script runs. A busy
     * session writes more than [LAST_EVENTS] lines while a request waits, so older lines are searched for requests
     * whose file is still there, and for the lines that say the computer answered them. The number of the first line
     * is fixed once, so a line that is added meanwhile comes once.
     */
    fun follow(place: HookPlace): String = START + words(place) + WAITING + $$"""
        events=$state/events.jsonl
        first=$(($(wc -l < "$events" 2> /dev/null || echo 0) - $$LAST_EVENTS + 1))
        [ "$first" -ge 1 ] || first=1
        { cat "$state/events.1.jsonl"; head -n "$((first - 1))" "$events"; } 2> /dev/null |
          tail -n $$SEARCHED_EVENTS | awk -v ids="$ids" -v ends=" $${HookEntries.TURN_ENDS.keys.joinToString(" ")} " "$waiting"
        exec tail -n "+$first" -F "$events" 2> /dev/null
    """.trimIndent() + "\n"

    /** The words of [follow]: the [ids] with a file, and the program that picks their lines out of older ones. */
    private val WAITING = $$"""
        ids=$(ls "$spool/payload" 2> /dev/null | tr '\n' ' ')
        waiting='
          function field(name, at, rest) {
            at = index($0, "\"" name "\":\"")
            if (!at) return ""
            rest = substr($0, at + length(name) + 4)
            return substr(rest, 1, index(rest, "\"") - 1)
          }
          BEGIN { count = split(ids, listed, " "); for (i = 1; i <= count; i++) open[listed[i]] = 1 }
          { session = field("session"); input = field("input") }
          field("what") == "request" {
            if (open[field("id")]) { waits[session] = 1; asked[session, input] = 1; print }
            next
          }
          waits[session] && (asked[session, input] || index(ends, " " field("event") " ")) { print }
        '
    """.trimIndent() + "\n"

    /**
     * The facts of the newest copy of the settings file that was made before our entries were in it. A settings file
     * that is a link gets no offer: putting a copy back would replace the link. Nothing of either file is printed.
     */
    fun backup(place: HookPlace): String = START + words(place) + $$"""
        written() { stat -c %Y "$1" 2> /dev/null || stat -f %m "$1"; }
        copy=
        for file in "$home/backup/"settings.*.json; do
          [ -f "$file" ] && [ ! -L "$file" ] || continue
          grep -qF '/familiar/hooks/current/$$HOOK_FILE' "$file" || copy=$file
        done
        [ -n "$copy" ] && [ -f "$config/settings.json" ] && [ ! -L "$config/settings.json" ] || exit 0
        printf 'copy %s\ncopy-sum %s\nsaved %s\nchanged %s\n' \
          "$(clean "${copy##*/}")" "$(sum "$copy")" "$(written "$copy")" "$(written "$config/settings.json")"
    """.trimIndent()

    /**
     * Puts the copy [name] back in one step, with the rights that the settings file has now, and only while that file
     * is still the one with the digest [settingsSha].
     */
    fun restore(place: HookPlace, name: String, settingsSha: String): String = START + words(place) + $$"""
        copy=$home/backup/$$name
        next=$home/backup/next
        same() { [ "$(sum "$config/settings.json")" = $$settingsSha ]; }
        same && [ ! -L "$config/settings.json" ] || { echo 'done changed'; exit 0; }
        rm -f "$next"
        if cp -p "$config/settings.json" "$next" && cat "$copy" > "$next" && [ "$(sum "$next")" = "$(sum "$copy")" ]; then
          if same; then mv -f "$next" "$config/settings.json" && echo 'done yes'; else echo 'done changed'; fi
        fi
        rm -f "$next"
    """.trimIndent()

    /** Ends the trust first, so that a waiting hook stops at once; the folders follow in [remove]. */
    fun release(place: HookPlace): String = START + words(place) + $$"""
        rm -f "$spool/lease" "$home/allowed_signers" && echo 'done yes'
    """.trimIndent()

    /** Removes our files. The copies of the settings file stay. */
    fun remove(place: HookPlace): String = START + words(place) + $$"""
        for folder in "$home/hooks" "$spool" "$state"; do
          [ ! -e "$folder" ] || { own "$folder" && rm -rf "$folder"; } || { echo "unsafe $folder"; exit 0; }
        done
        rm -f "$home/host.json"
        rmdir "$home/backup" "$home" 2> /dev/null
        echo 'done yes'
    """.trimIndent()

    private fun words(place: HookPlace): String = $$"""
        config=$${quoted(place.config)}
        home=$${quoted(place.home)}
        spool=$${quoted(place.spool)}
        state=$${quoted(place.state)}
    """.trimIndent() + "\n"

    /** One word of a shell script, whatever [text] holds. */
    private fun quoted(text: String): String = "'" + text.replace("'", """'\''""") + "'"

    /** Events are kept for 30 days and 50 MB in two files (architecture section 5.2). */
    private const val MAX_EVENT_BYTES = 25_000_000
    private const val EVENT_DAYS = 30

    /** Enough to say what became of the cards while the connection was away. */
    const val LAST_EVENTS: Int = 300

    /** Events that are searched for a request that still waits: 30 a second for as long as one waits. */
    private const val SEARCHED_EVENTS = 18_000
}
