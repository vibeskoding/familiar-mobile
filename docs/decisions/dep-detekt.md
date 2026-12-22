# dep-detekt: static analysis and formatter (TE-119)

Date: 2026-12-21. Decided by: the M0 build agent under the owner's instruction to choose technical options with evidence;
to be ratified by the tech lead. Scope: build time only; nothing in this record ships in the APK.

## Need
One gate for Kotlin rules with complexity limits, formatting and type-resolution rules (`ElseCaseInsteadOfExhaustiveWhen`,
`UnsafeCast`, `GlobalCoroutineUsage`, `MagicNumber`), on Kotlin 2.5.0 with Kotlin Multiplatform and AGP 9.5.3.

## Candidates

| | detekt 2.0.0-alpha.8 (`dev.detekt`) | detekt 1.23.8 (`io.gitlab.arturbosch.detekt`) | ktlint 2.0.0 (via Spotless or a Gradle plugin) |
|---|---|---|---|
| Fit | Rules plus complexity plus formatting (ktlint wrapper, ktlint 2.x) in one tool; type resolution on JVM and Android compilations of a KMP module; built against **Kotlin 2.5.0, Gradle 9.9.4, AGP 9.5.3** | Same rule set, but built for Kotlin 2.0; cannot analyse Kotlin 2.5 code reliably | Formatting only; no complexity, no sealed-`when`, no `!!` rules |
| Maintenance | Released 2026-12-11; repository pushed 2026-12-21; ~7.1k stars | Last release 2025-02-21, no release for 22 months | Release 2.0.0 on 2026-12-07; ~6.8k stars |
| Licence | Apache-2.0 | Apache-2.0 | MIT |
| Size and RAM | Build-time only. 39 MB of jars in the Gradle cache; runs in the Gradle worker (about the heap of one compile) | same | smaller, same class |
| Risk | Pre-release (alpha): rule and config names may change before 2.0.0 | Not usable on this Kotlin | Needs a second tool for the rest |

## Decision
**detekt 2.0.0-alpha.8.** It is the only candidate that covers every rule of TE-119 on the toolchain in use. The alpha status
is accepted because it is a build-time tool (a regression cannot reach users) and the release was built against the exact
Kotlin, Gradle and AGP versions this repository uses.

## Consequences
- Configuration: `config/detekt/detekt.yml` over the defaults; zero findings (`warningsAsErrors`); a relaxed rule needs a
  written reason in that file.
- `./gradlew staticAnalysis` runs every detekt task of a module; type resolution runs on the `jvm` compilations
  (`detektMainJvm`, `detektTestJvm`), the plain `detekt` task covers all source sets without type resolution.
- Rules that detekt does not have (commented-out code, a suppression without a reason, duplicate code) are in the
  architecture test and in `dep-pmd-cpd.md`.

## Undo
Remove `dev.detekt` from `familiar.quality`; the architecture test and the compiler flags keep working. If the alpha
breaks, pin the previous alpha or move to the first 2.0.0 release.

## Sources (read 2026-12-21)
- https://github.com/detekt/detekt/releases (v2.0.0-alpha.8 notes: Kotlin 2.5.0, Gradle 9.9.4, AGP 9.5.3, JDK 25 tests)
- https://detekt.dev/docs/gettingstarted/gradle/ and https://detekt.dev/docs/gettingstarted/type-resolution/
- https://github.com/pinterest/ktlint/releases, https://repo.maven.apache.org/maven2/dev/detekt/detekt-gradle-plugin/maven-metadata.xml
