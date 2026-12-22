#!/usr/bin/env bash
# Gate self-test: every row of seeds.tsv names a deliberate violation (gate-seeds/<seed>/), the Gradle task that must reject
# it, and a regular expression for the message the failure must contain. A seed that does NOT fail the build is a broken
# gate, and this script exits non-zero.
#
#   nice -n 10 tools/gates/verify-seeds.sh [seed ...]      # all seeds, or only the named ones
# GATE_MAX_WORKERS=2 caps the Gradle workers (default 4).
#
# Needs JAVA_HOME (JDK 21) and ANDROID_HOME. Logs go to build/gate-seeds/<seed>.log. Every build runs with --no-daemon and
# the script never stops daemons: other worktrees may be using Gradle at the same time.
set -uo pipefail
cd "$(dirname "$0")/../.."
log_dir="build/gate-seeds"
mkdir -p "$log_dir"
wanted=("$@")
failed=0
printf '%-34s %-6s %s\n' "seed" "result" "evidence"

# TE-01: dependency verification is enforced. In a scratch copy of the tracked files, one checksum is replaced and the
# build must refuse the artifact. The scratch copy is moved to trash/ afterwards (never deleted).
verify_dependency_verification() {
  local name="dependency-verification"
  if ((${#wanted[@]})) && [[ ! " ${wanted[*]} " =~ " ${name} " ]]; then return; fi
  local scratch=".cache/gate-dependency-verification"
  mkdir -p "$scratch"
  git ls-files -z | tar --null -T - -cf - | tar -xf - -C "$scratch"
  python3 -I - "$scratch/gradle/verification-metadata.xml" <<'PY'
import re, sys
path = sys.argv[1]
text = open(path, encoding="utf-8").read()
text, changed = re.subn(r'(<artifact name="kotlin-stdlib-2\.5\.0\.jar">\s*<sha256 value=")[0-9a-f]{64}"', r'\g<1>' + "0" * 64 + '"', text, count=1)
assert changed == 1, "kotlin-stdlib checksum not found"
open(path, "w", encoding="utf-8").write(text)
PY
  (cd "$scratch" && ./gradlew --no-daemon --max-workers="${GATE_MAX_WORKERS:-4}" --console=plain --offline --no-build-cache :shared-core:compileKotlinJvm) >"$log_dir/$name.log" 2>&1
  local status=$?
  if ((status != 0)) && grep -Eq "Dependency verification failed" "$log_dir/$name.log"; then
    printf '%-34s %-6s %s\n' "$name" "PASS" "a tampered checksum is refused"
  else
    printf '%-34s %-6s %s\n' "$name" "FAIL" "the tampered checksum was not refused (see $log_dir/$name.log)"
    failed=1
  fi
  local trash="trash/$(date +%Y%m%d-%H%M%S%z)"
  mkdir -p "$trash" && mv "$scratch" "$trash/"
}

verify_dependency_verification

while IFS=$'\t' read -r seed tasks pattern; do
  [[ -z "$seed" || "$seed" == \#* ]] && continue
  if ((${#wanted[@]})) && [[ ! " ${wanted[*]} " =~ " ${seed} " ]]; then continue; fi
  # shellcheck disable=SC2086 # $tasks is a deliberate word list
  ./gradlew --no-daemon --max-workers="${GATE_MAX_WORKERS:-4}" --console=plain --continue -PseedViolation="$seed" $tasks >"$log_dir/$seed.log" 2>&1
  status=$?
  if ((status == 0)); then
    printf '%-34s %-6s %s\n' "$seed" "FAIL" "build passed with the seeded violation"
    failed=1
  elif grep -Eq "$pattern" "$log_dir/$seed.log"; then
    # A static-analysis seed must raise exactly one rule: collateral findings would hide a rule that stopped working.
    ids=$(grep -E '^e: .*\[[A-Za-z]+\]$' "$log_dir/$seed.log" | sed -E 's/.*\[([A-Za-z]+)\]$/\1/' | sort -u | tr '\n' ' ')
    if [[ "$tasks" == *staticAnalysis* && "${ids% }" == *" "* ]]; then
      printf '%-34s %-6s %s\n' "$seed" "FAIL" "collateral findings: $ids"
      failed=1
    else
      printf '%-34s %-6s %s\n' "$seed" "PASS" "rejected by $tasks"
    fi
  else
    printf '%-34s %-6s %s\n' "$seed" "FAIL" "build failed, but not with /$pattern/ (see $log_dir/$seed.log)"
    failed=1
  fi
done <tools/gates/seeds.tsv

exit "$failed"
