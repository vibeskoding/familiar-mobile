# dec-0001: build and module structure (TE-01)

Date: 2026-12-21. Decided by: the M0 build agent, on the owner's instruction to decide technical choices with evidence;
to be ratified by the tech lead. Every version was read from the live source on 2026-12-21.

## Versions

| Part | Version | Source |
|---|---|---|
| Gradle (wrapper, distribution sha256 pinned, wrapper jar checksum checked) | 9.9.4 | https://services.gradle.org/versions/current (checksum and wrapper checksum fields), https://docs.gradle.org/current/release-notes.html |
| Android Gradle Plugin | 9.5.3 (stable; 9.6.0-rc01 and 9.7.0-alpha01 are not) | https://developer.android.com/build/releases/gradle-plugin, https://dl.google.com/android/maven2/com/android/tools/build/gradle/maven-metadata.xml |
| Kotlin | 2.5.0 (released 2026-12-02) | https://kotlinlang.org/docs/releases.html, Maven Central metadata of `kotlin-gradle-plugin` |
| Compose BOM | 2026.12.00 | https://dl.google.com/android/maven2/androidx/compose/compose-bom/maven-metadata.xml |
| activity-compose / profileinstaller | 1.13.1 / 1.4.1 | Google Maven metadata |
| kotlinx-coroutines | 1.11.0 | Maven Central metadata |
| JDK that runs Gradle | Temurin 21.0.13.1 | AGP 9.5 needs 17 or newer; Kotlin and Java bytecode target 17 |
| compileSdk / targetSdk / minSdk | 37.1 / 36 / 33 | Compose 1.13.1 needs compileSdk 37.1 (AGP metadata check); targetSdk 36 and minSdk 33 follow DEC-26 and DEC-51 |

## Decisions

| # | Decision | Why | Undo |
|---|---|---|---|
| 1 | Modules: `shared-core`, `shared-host`, `adapter-claudecode`, `androidApp` as briefed, plus **`ui-system`** and a test-only `architecture-test`. The plan creates `ui-system` in M1 (TE-166), but `docs/plan/02-architecture.md` section 3 puts the Compose theme and icons (TE-05, TE-165) there, so it starts now instead of being moved later | One home for the Compose binding; no later move | Merge its two packages into `androidApp` |
| 2 | Shared modules are Kotlin Multiplatform with targets `jvm`, `iosArm64`, `iosSimulatorArm64` and **no Android target** | AGP 9 refuses the `kotlin-multiplatform` plugin together with `com.android.library`; the new `com.android.kotlin.multiplatform.library` target only pays off with `androidMain` code, which does not exist; the Android app consumes the `jvm` variant. The iOS targets are what makes `compileCommonMainKotlinMetadata` reject `java.*` and `android.*` (proved by two seeds). The iOS compile job itself is TE-04 and is not built here | Add `android { }` to the convention plugin when the first `androidMain` file appears |
| 3 | Dependency verification: `gradle/verification-metadata.xml` with SHA-256, `verify-metadata=true`, **no signature verification** | Checksums pin every artifact after the first fetch (trust on first use). PGP verification needs a keyring that most Android artifacts do not publish keys for | Add `verify-signatures` and a keyring when the owner wants the stronger mode |
| 4 | Release build: AGP 9.3+ `optimization { enable = true }` (code and resource shrinking, obfuscation, optimisation), keep rules in `src/main/keepRules/*.keep`, a hand-written `src/main/baseline-prof.txt`, `androidx.profileinstaller` | AGP's current DSL. Verified on the unsigned release APK: 1,084,122 B, `assets/dexopt/baseline.prof` present, resources renamed. The Macrobenchmark producer that regenerates the profile is TE-79 | Set `enable = false` |
| 5 | Release artifact is **unsigned**; no signing config in the repository | DEC-21: CI builds, the owner signs offline | none needed |
| 6 | Manual constructor injection stays the baseline; the architecture test rejects DI framework imports | Plan section 3.2; a DI library needs its own `dependency-evaluation` | Delete the rule and add a `dep-*.md` record |
| 7 | Gradle logic lives in an included build `build-logic/` as convention plugins (`familiar.kmp-library`, `.quality`, `.android-*`, `.compose-stability`, `.jvm-tests`, `.root-gates`) | One place per concern instead of the same block in five modules | Inline into the module files |
| 9 | **Exemption from TE-03:** the Gradle module id and directory `adapter-claudecode` names the agent, because `docs/plan/02-architecture.md` section 3 names the module exactly so. TE-03 is read as "no agent name in a *shipped* id": packages, classes, resource ids and strings outside the adapter stay neutral, and a check of the release APK entries and `mapping.txt` finds 0 matches for the agent name (review m2, accepted; the tech lead amends the TE-03 wording) | Rename the module and its directory to `adapter-cli`; the architecture test already treats it as the one exempt name | none |
| 8 | Daemons exit on their own after 10 minutes idle (`org.gradle.daemon.idletimeout`) | No zombie process after a build, as engineering standard 6 asks | Remove the property |

## Known limits
- Kotlin/Native 2.5.0 (222 MB, Maven Central) is needed once per machine for the metadata compile; the macOS archive is
  added to the verification metadata by TE-04, which owns the macOS job.
- A task that the generating run did not resolve is not covered by the verification metadata; running it fails with
  "Dependency verification failed" until `--write-verification-metadata sha256 <task>` is run again.
