#!/usr/bin/env bash
# Runs Gradle in one of 4 machine-wide slots, so that parallel builders never start more than 4 builds at once.
# Usage: tools/gradle-slot.sh :feature-chat:check   (from any worktree of this repository)
# The kernel frees a slot when the build ends, however it ends. Waits at most GRADLE_SLOT_WAIT seconds (default 3600).
set -euo pipefail

readonly SLOTS=4
readonly RETRY_SECONDS=2
root="$(git rev-parse --show-toplevel)"
# The main checkout holds the locks, so every worktree shares them.
locks="$(dirname "$(git rev-parse --path-format=absolute --git-common-dir)")/.cache"
mkdir -p "$locks"

for argument in "$@"; do
    if [[ "$argument" == "--stop" || "$argument" == "--daemon" ]]; then
        echo "gradle-slot: $argument is not allowed: other builders share this machine" >&2
        exit 2
    fi
done

deadline=$((SECONDS + ${GRADLE_SLOT_WAIT:-3600}))
while ((SECONDS < deadline)); do
    for ((slot = 1; slot <= SLOTS; slot++)); do
        exec {lock}>"$locks/gradle-slot-$slot.lock"
        if flock --nonblock "$lock"; then
            echo "gradle-slot: slot $slot" >&2
            cd "$root"
            status=0
            # The lock is not passed on ({lock}>&-), so a process that Gradle leaves behind cannot keep the slot.
            nice -n 10 ./gradlew --no-daemon --max-workers=2 "$@" {lock}>&- || status=$?
            exit "$status"
        fi
        exec {lock}>&-
    done
    sleep "$RETRY_SECONDS"
done
echo "gradle-slot: no free slot in time" >&2
exit 75
