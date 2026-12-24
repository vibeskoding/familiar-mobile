#!/usr/bin/env python3
"""Known vulnerabilities of the libraries that ship in the release APK (TE-74), from https://osv.dev.

Usage:
  tools/gradle-slot.sh -q :androidApp:dependencies --configuration releaseRuntimeClasspath > deps.txt
  python3 tools/security/osv_check.py deps.txt

Sends only public Maven names and versions. Exit codes: 0 none, 1 at least one advisory, 2 no usable input or answer.
"""

import json
import re
import sys
import urllib.request

OSV_BATCH = "https://api.osv.dev/v1/querybatch"
BATCH_SIZE = 500  # OSV accepts at most 1,000 queries in one request.
TIMEOUT_SECONDS = 60
# "+--- group:name:1.0 -> 1.1 (*)" or, for a version set by a BOM, "+--- group:name -> 1.1".
LINE = re.compile(r"--- ([\w.-]+):([\w.-]+)(?::([^\s:]+))?(?: -> (?:([\w.-]+):([\w.-]+):)?(\S+))?")


def coordinates(report):
    """The (name, version) pairs that Gradle chose, without the modules of this repository."""
    found = set()
    for match in LINE.finditer(report):
        group, name, asked, new_group, new_name, chosen = match.groups()
        version = chosen or asked
        if version and not version.startswith("{"):
            found.add((f"{new_group or group}:{new_name or name}", version))
    return sorted(found)


def advisories(pairs):
    """Pairs that have advisories, with the ids."""
    hits = {}
    for start in range(0, len(pairs), BATCH_SIZE):
        part = pairs[start : start + BATCH_SIZE]
        queries = [{"package": {"ecosystem": "Maven", "name": name}, "version": version} for name, version in part]
        request = urllib.request.Request(
            OSV_BATCH, json.dumps({"queries": queries}).encode(), {"Content-Type": "application/json"}
        )
        with urllib.request.urlopen(request, timeout=TIMEOUT_SECONDS) as answer:
            results = json.load(answer)["results"]
        if len(results) != len(part):
            raise ValueError("OSV answered for another number of libraries")
        for pair, result in zip(part, results):
            if result.get("vulns"):
                hits[pair] = [advisory["id"] for advisory in result["vulns"]]
    return hits


def main(arguments):
    if len(arguments) != 1:
        print(__doc__, file=sys.stderr)
        return 2
    with open(arguments[0], encoding="utf-8") as report:
        pairs = coordinates(report.read())
    if not pairs:
        print("osv-check: no library found in the report", file=sys.stderr)
        return 2
    try:
        hits = advisories(pairs)
    except (OSError, ValueError, KeyError) as error:
        print(f"osv-check: no answer from OSV: {error}", file=sys.stderr)
        return 2
    for (name, version), ids in hits.items():
        print(f"{name}:{version}: {', '.join(ids)}")
    print(f"osv-check: {len(pairs)} libraries, {len(hits)} with advisories")
    return 1 if hits else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
