# dep-konsist: architecture test tool (TE-02)

Date: 2026-12-21. Decided by: the M0 build agent; to be ratified by the tech lead. Test time only; nothing ships.
The plan left the licence open ("Konsist licence [U]", `docs/plan/02-architecture.md` section 3): **Konsist is Apache-2.0**
(GitHub licence field, read 2026-12-21).

## Need
Rules over Kotlin *source*: layer direction by package and import, sealed-type rules, identifiers, parameters. It must
see `commonMain` (which is not an ordinary JVM source set) and accept a seeded file that does not even compile.

## Candidates

| | Konsist 0.18.1 | ArchUnit 1.5.1 | Own regex checks |
|---|---|---|---|
| Fit | Parses Kotlin source (declarations, imports, parents, parameters); runs as a JUnit test; works with Kotlin 2.5.0 here (14 + 9 tests pass) | Analyses **bytecode**: cannot read a seeded violation that does not compile, and sees `commonMain` only through the `jvm` jar | No dependency, but fragile for supertypes and parameters |
| Maintenance | 0.18.1 released 2026-10-10 after a 22-month gap; 1.0.0-beta.1 on 2026-11-04 (API freeze candidate); ~1.8k stars | Release 2026-09-25; ~3.9k stars | Ours |
| Licence | Apache-2.0 | Apache-2.0 | Ours |
| Size and RAM | Test classpath only: 1.7 MB plus its embedded Kotlin compiler (about 60 MB, Gradle cache); the suite runs in the test JVM (default heap) | about 1 MB | none |
| Risk | Single maintainer; embedded compiler is 2.4.21, parsing Kotlin 2.5 source works for the syntax we use | none | maintenance |

## Decision
**Konsist 0.18.1 (stable line).** Source-level checks are the requirement; ArchUnit cannot read seeds. The text-level rules
(literals, comments) use our own small lexer (`support/KotlinLexer.kt`), because Konsist does not expose comments or
string literals. 1.0.0-beta.1 is not adopted: a beta for a test tool buys nothing we need.

## Undo
The rules are plain functions over `KoScope`; swapping the tool changes `support/ProjectSources.kt` and the rule bodies
only. Fallback if Konsist stops working with a newer Kotlin: the layer and import rules become regex rules.

## Sources (read 2026-12-21)
- https://github.com/LemonAppDev/konsist/releases (0.18.0 fixes Kotlin 2.4; 1.0.0-beta.1 notes)
- https://github.com/TNG/ArchUnit/releases, https://docs.konsist.lemonappdev.com/
