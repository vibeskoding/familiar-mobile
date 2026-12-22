# dep-kotlin-test: test framework (all modules)

Date: 2026-12-21. Decided by: the M0 build agent; to be ratified by the tech lead. Test classpath only.

## Candidates

| | kotlin-test 2.5.0 on the JUnit Platform (JUnit 6.1.3 launcher) | Kotest 6.3.0 |
|---|---|---|
| Fit | Multiplatform assertions in `commonTest`, one source for JVM and later iOS; `kotlinx-coroutines-test` 1.11.0 for `runTest` | Multiplatform too, richer matchers and property testing, own runner |
| Maintenance | Ships with Kotlin (2026-12-02); JUnit 6.1.3 | Release 2026-12-18, ~4.8k stars |
| Licence | Apache-2.0 and EPL-2.0 (JUnit Platform; test only, not shipped) | Apache-2.0 |
| Size and RAM | test classpath only | larger classpath, own runner |

## Decision
**kotlin-test on the JUnit Platform.** It is the smallest option that works in `commonTest`; Kotest can be added later
for property tests (a record then). The plan names kotlinx.coroutines (`docs/plan/02-architecture.md` section 3); the
`kotlinx-coroutines-test` artifact belongs to the same project and licence (Apache-2.0).

## Sources (read 2026-12-21)
- https://kotlinlang.org/docs/releases.html, https://github.com/kotest/kotest/releases
