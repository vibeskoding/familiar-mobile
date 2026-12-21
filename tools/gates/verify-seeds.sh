#!/usr/bin/env bash
# Gate self-test: every row of seeds.tsv names a deliberate violation (gate-seeds/<seed>/), the Gradle task that must reject
# it, and a regular expression for the message the failure must contain. A seed that does NOT fail the build is a broken
# gate, and this script exits non-zero.
#
#   nice -n 10 tools/gates/verify-seeds.sh [seed ...]      # all seeds, or only the named ones
#
# Needs JAVA_HOME (JDK 21) and ANDROID_HOME. Logs go to build/gate-seeds/<seed>.log.
set -uo pipefail
cd "$(dirname "$0")/../.."
log_dir="build/gate-seeds"
mkdir -p "$log_dir"
wanted=("$@")
failed=0
printf '%-34s %-6s %s\n' "seed" "result" "evidence"

while IFS=$'\t' read -r seed tasks pattern; do
  [[ -z "$seed" || "$seed" == \#* ]] && continue
  if ((${#wanted[@]})) && [[ ! " ${wanted[*]} " =~ " ${seed} " ]]; then continue; fi
  # shellcheck disable=SC2086 # $tasks is a deliberate word list
  ./gradlew --max-workers=4 --console=plain --continue -PseedViolation="$seed" $tasks >"$log_dir/$seed.log" 2>&1
  status=$?
  if ((status == 0)); then
    printf '%-34s %-6s %s\n' "$seed" "FAIL" "build passed with the seeded violation"
    failed=1
  elif grep -Eq "$pattern" "$log_dir/$seed.log"; then
    printf '%-34s %-6s %s\n' "$seed" "PASS" "rejected by $tasks"
  else
    printf '%-34s %-6s %s\n' "$seed" "FAIL" "build failed, but not with /$pattern/ (see $log_dir/$seed.log)"
    failed=1
  fi
done <tools/gates/seeds.tsv

./gradlew --stop >/dev/null 2>&1
exit "$failed"
