# Familiar for Mobile

**Your AI agents in your pocket: see who is working, who needs you, and who is done. Works with Claude Code.**

[![Sponsor on GitHub](https://img.shields.io/badge/Sponsor-GitHub-EA4AAA?logo=githubsponsors&logoColor=white)](https://github.com/sponsors/ifundeasy)
[![Support on Saweria](https://img.shields.io/badge/Saweria-Support-FAAE2B)](https://saweria.co/ifundeasy)

> Status: planned. Nothing is released from this repository yet.

Familiar for Mobile will let you check on your agent sessions from your phone and get told when one needs your input.

## What the app does today

The first slice (2026-12-24): add a computer, compare its SSH fingerprint, allow the phone's own key on it, and watch its
sessions live. It only reads: the one command it runs there is `claude agents --json --all`. The connection exists only while
the app is on screen. The computer needs an SSH server that the phone can reach, for example over Tailscale.

## Building

The build is Gradle (wrapper pinned by distribution checksum), Kotlin 2.5.0 and Android Gradle Plugin 9.5.3. Versions live
in `gradle/libs.versions.toml`; every dependency is checksum-verified (`gradle/verification-metadata.xml`).

| Need | Value |
|---|---|
| JDK | 21 (`JAVA_HOME`) |
| Android SDK | `ANDROID_HOME`, platform 37.1, build-tools 36.0.0 |

```sh
nice -n 10 ./gradlew --max-workers=4 build   # compile, unit tests, every gate below
```

| Task | What it checks |
|---|---|
| `compileCommonMainKotlinMetadata` (in `build`) | `shared-*` code has no `java.*` or `android.*` import (TE-01) |
| `staticAnalysis` per module | detekt with type resolution, zero findings (TE-119) |
| `cpdCheck` | no duplicated Kotlin block of 50 tokens or more (TE-119) |
| `:ui-system:composeStabilityCheck` | no unstable parameter on a `*Screen` composable (TE-119) |
| `:architecture-test:test` | layer direction, pattern skeleton, identifier rule, design tokens, brand guard (TE-02, TE-03, TE-05, TE-121, TE-165) |
| `tools/gates/verify-seeds.sh` | every gate rejects its seeded violation from `gate-seeds/` |

Modules: `shared-core`, `shared-host` and `adapter-claudecode` (Kotlin Multiplatform, no Android or JVM API in
`commonMain`), `shared-fakes` (stand-ins for the ports), `ui-system` and `ui-render` (Compose design system and text rendering),
`feature-api` and one `feature-*` module per area, `androidApp` (the shell and the wiring), and `architecture-test`.
Who builds what: `docs/build/parallel-plan.md`. Decisions: `docs/decisions/`.

## The Familiar family

| Repository | What it is | Status |
|---|---|---|
| [familiar-mobile](https://github.com/vibeskoding/familiar-mobile) | Mobile app, the main Familiar product | Planned |
| [familiar-vscode](https://github.com/vibeskoding/familiar-vscode) | [Familiar for Visual Studio Code](https://marketplace.visualstudio.com/items?itemName=vibeskoding.familiar), the companion extension | Available |

## Support

If Familiar saves you time, you can support it through
[GitHub Sponsors](https://github.com/sponsors/ifundeasy) or [Saweria](https://saweria.co/ifundeasy).

## Disclaimer

Familiar is an independent, unofficial project. It is not affiliated with, endorsed by, or sponsored by Anthropic.
Claude and Claude Code are trademarks of Anthropic PBC.

Made by [Vibeskoding](https://vibeskoding.com).
