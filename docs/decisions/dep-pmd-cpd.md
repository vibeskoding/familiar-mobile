# dep-pmd-cpd: duplicate-code detector (TE-119)

Date: 2026-12-21. Decided by: the M0 build agent; to be ratified by the tech lead. Build time only; nothing ships.

## Need
"No new duplicate over 50 tokens" over all production Kotlin, failing the build.

## Candidates

| | PMD CPD 7.30.0 (`pmd-cli` + `pmd-kotlin`) | jscpd 5.4.4 | Own token matcher in `build-logic` |
|---|---|---|---|
| Fit | Kotlin lexer, token-based, `--minimum-tokens`, exit code 4 on duplicates; runs as a plain JVM process from Gradle | Kotlin supported, line/token based, JSON reports; needs Node.js | Exactly what we need, but about 150 lines of code to write, test and keep |
| Maintenance | Release 2026-11-27, repository pushed 2026-12-21 | Release 2026-12-17 | Ours |
| Licence | BSD-style, four clauses (the fourth asks for a DARPA acknowledgement in end-user documentation that comes with a redistribution) | MIT | Ours |
| Size and RAM | Build-time only; no Node toolchain | Adds a Node toolchain to an Android repository | none |

## Decision
**PMD CPD 7.30.0.** It runs on the JDK the build already needs, supports Kotlin and needs no code of ours.

## Licence note (open item for the owner)
The shipped-licence rule allows MIT, BSD and Apache-2.0. PMD's licence is a BSD variant with the extra acknowledgement
clause. PMD is used only while building; it is not distributed, not linked into the app and not copied into this
repository, so the clause is not triggered. If the owner wants a strict MIT/BSD-3/Apache-2.0 allow list for build tools
as well, the fallback is jscpd (MIT, adds Node) or the own matcher.

## Consequences
`./gradlew cpdCheck` (part of the root `check`) scans every `src/*` directory except test source sets and
`architecture-test`; generated icon enums are scanned too (their lines differ in identifiers, so they never match).

## Sources (read 2026-12-21)
- https://docs.pmd-code.org/latest/pmd_userdocs_cpd.html, https://github.com/pmd/pmd/blob/main/LICENSE
- https://github.com/kucherenko/jscpd/releases
