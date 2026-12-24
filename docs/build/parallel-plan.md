# M0-M3 in parallel: 9 packages beside slice 1

Date: 2026-12-24. Order from the owner: code all of M0-M3 first, then test M0, M1, M2 and M3 in that order, then one
security check. Base: branch `build/m0-m3`. Acceptance text lives in `docs/plan/04-epics.md` (TE rows) and
`docs/plan/05-stories.md` (US rows); this file only says who builds what. The accepted UI is `prototype/`. Behaviour
that must match the extension is read from our own `familiar-vscode`, branch `feat/panel-int`, with `git -C ... show`.

## 1. Packages

Points are estimates from the mid sizes in `04-epics.md`; an epic that two packages share is divided by judgement. Use
them only to compare packages.

| # | Package | Epics | Points | Real work depends on |
|---|---|---|---|---|
| S1 | Slice 1 (running, `feat/android-slice-1`): add computer, connect, host key, first session list | E-03, E-04, E-06 (parts) | - | - |
| P1 | Shell, design system, local store, languages | E-43, E-36, E-26, rest of E-01 | 24 | S1 for the store |
| P2 | Connections, onboarding, notifications | rest of E-03, rest of E-04, E-13, E-25 (pool, import), E-30 | 23 | S1 |
| P3 | Hooks, keys, approval cards | E-05, E-15, E-09, E-29, E-44 (approvals) | **34** | P2 link |
| P4 | Sessions, projects, agents, digest, search | rest of E-06, E-11, E-12, E-23, E-25 (merged list), E-42, E-37, E-44 (digest, job follow, git facts) | **33** | S1, P2 link |
| P5 | Conversation and text rendering | E-07, E-39 (reading), E-44 (reading, clocks, history) | **33** | P2 link |
| P6 | Message box, queue, commands, setup | E-08, E-38 (menu), E-24, E-39 (composer, commands, setup), E-44 (queue, shell mode, auto-compact) | **33** | P5 activity, P7 typing |
| P7 | Terminal and the guarded driver | E-10, E-38 (switch), driver parts of E-39, E-42 and E-44 | 24 | P2 link |
| P8 | Files, viewers, editors, drawn blocks | E-14, E-20, E-21, E-22, E-31, E-39 (explorer, archives) | **34** | P2 link |
| P9 | Settings, reports, updates, release, test harness | E-16, E-17 (code), E-18, E-19, E-27 (code), E-28, rest of E-02 | 32 | - |

Largest: P3 and P8, then P4, P5 and P6. If a builder ends early, it takes from the "can move" line of section 3.

## 2. Ownership

A builder edits only its own paths. Everything not listed is frozen: ask P9 (build files) or P1 (app module).

| # | Module | Shared code, main and tests (`core/`, `host/`, `adapter/cli/` packages) | Other |
|---|---|---|---|
| P1 | `androidApp/` (whole module, also `data/store` and every `.sq`/`.sqm` file), `feature-api/`, `ui-system/` | `core/design`, `core/layout`, `core/format` | `config/compose/`, `prototype/` stays read only |
| P2 | `feature-computers/` | `core/connection`, `core/computer`, `core/notify`, `host/connection`, `host/transport`, `host/computer`, `adapter/cli/probe` | - |
| P3 | `feature-approvals/` | `core/approval`, `core/signing`, `host/approval`, `host/security`, `adapter/cli/hooks` | `host-package/` |
| P4 | `feature-sessions/` | `core/session`, `core/model`, `core/agents`, `core/digest`, `core/search`, `host/session`, `host/agent`, `adapter/cli/sessions`, and the flat files `CliSessionSource`, `SessionRows`, `CliScripts`, `ParseAgents`, `SessionArgv`, `ArgvError`, `AgentsError`, `AttachId`, `ProjectDirs` | - |
| P5 | `feature-chat/`, `ui-render/` | `core/transcript`, `core/render`, `core/cache`, `core/history`, `host/transcript`, every other flat file of `adapter/cli` | `conformance/` (cases and FORMAT.md) |
| P6 | `feature-composer/` | `core/compose`, `core/commands`, `core/setup`, `host/composer`, `adapter/cli/setup` | - |
| P7 | `feature-terminal/` | `core/terminal`, `core/driver`, `host/terminal`, `adapter/cli/driver` | - |
| P8 | `feature-files/` | `core/files`, `core/document`, `host/files` | `feature-files/src/main/assets` (vendored renderers) |
| P9 | `feature-settings/`, new `benchmark/` | `core/settings`, `core/update`, `core/report`, `host/data`, `host/time`, `core/text` | `build-logic/`, `gradle/`, `settings.gradle.kts`, `architecture-test/`, `config/detekt`, `config/lint`, `fakehost/`, `tools/`, `.github/`, `legal/`, `NOTICE.md`, `docs/release/` |

Rules:
- **Strings and resources** live in the owner's module and start with its prefix (`chat_`, `files_`, `render_`); lint
  fails on any other name. English first, Indonesian in `values-in/` of the same module.
- **Database**: P1 alone changes the schema. Every other package keeps its phone-side state in `PhoneState`, under the
  namespace with its feature's name, and preferences in `SettingsStore`. P1 stores both in one migration (table
  `phone_state(namespace, key, value)`, primary key on the first two). Approval log, session cache and computers keep
  the tables they have; P3 and P4 ask P1 for a query.
- **Manifest**: a feature puts its services, receivers and permissions in its own module's manifest; the merge adds
  them to the app. P9's permission check holds the allow list.
- **S1 paths**: when S1 is merged, P2 moves the computer and SSH code to `feature-computers/`, P4 moves the list to
  `feature-sessions/` (`git mv`, same packages), and P1 takes the rest of `androidApp/`. S1's copies of `HostTransport`,
  `HostKey`, `ConnectError` and `Computer` win over the ones in this branch.
- **A change to a shared interface** (`host/*`, `core/*` types used by another package) is announced to its consumers
  and lands alone, before the code that needs it.

## 3. Interfaces

Each feature module has one wiring class (`ChatWiring` and so on). A builder replaces the stand-in of its port there;
`AppGraph` in `androidApp` does not change. Consumers use the fakes of `shared-fakes` until the real port is merged.

| Port or part | Provides | Uses it |
|---|---|---|
| `HostConnections`, `HostLink` | P2 | P3, P4, P5, P7, P8, P9 |
| `RemoteFiles` (SFTP implementation, atomic replace) | P2 | P3, P6, P8 |
| `TerminalChannel` | P2 | P7 |
| `ApprovalDesk`, `PersonCheck`, decision slot | P3 | P2 (notifications), P4 (badges), P5 (slot), P7, P9 |
| `SessionDirectory` | P4 | P2, P5, P6, P7, P8 |
| `SessionActivityFeed` | P5 | P4 (states), P6 (send and confirm, auto-compact), P2 |
| `MarkdownText`, `CodeText`, `DiffText` | P5 | P3, P4, P6, P8 |
| `PromptDesk`, composer slot | P6 | P3 (deny and say what to do), P4 (digest answers), P5 (quote) |
| `SessionTerminal`, `GuardedFlow` | P7 | P4 (stop agent), P5 (rewind, fork), P6 (send, `/compact`, mode) |
| `PhoneState`, `SettingsStore`, `Platform`, `Navigator`, shell | P1 | all |
| Controls of `ui-system` (S1 brings text, button, box, field in `component/`; P1 adds menu, sheet, dialog, row, bar as its first task) | S1, P1 | all |
| Drawn blocks (diagram, formula) as `(source) -> Composable` | P8, through a new slot in `feature-api` that P1 adds | P5 |

Can move if a package is late: E-29 from P3 to P2; E-37 from P4 to P8; E-31 media and notebooks from P8 to P7;
command and setup screens (SC-89 to SC-95) from P6 to P9.

## 4. Acceptance by package

Every listed TE check and US criterion passes on the level its row names. Common to all: `check` of the own modules is
green, every screen state has a JVM screen test (pattern: `feature-api` `PendingFeatureTest`) at compact and expanded
width, no string outside resources, no leftover process on the fake host.

| # | TE | US |
|---|---|---|
| P1 | 128 (screen harness), 154, 156-158, 166-170, 159, 147, 148, 175, 105, 106; store migration for `PhoneState` and `SettingsStore` | E-26, E-36, E-43 |
| P2 | 12-19, 21-23, 29 (tail transport), 57-60, 95, 135, 109 | E-03, E-04, E-13, E-30; US-002, 008, 101 |
| P3 | 24-28, 29 (lease), 161, 46-49, 50-54, 107, 108, 193, 206 | E-05, E-09, E-15, E-29; US-119 as changed by DEC-198; US-163, 183, 187, 206-209 |
| P4 | 30-32, 202, 44, 45, 55, 56, 92-94, 96, 172, 114, 188-191, 198, 200, 203 | E-06, E-11, E-12, E-23, E-37; US-048, 100, 147, 148, 158, 173, 177-182, 185, 192, 193, 195, 196, 216, 223 |
| P5 | 33-36, 91, 171, 181, 184, 186, 192, 194, 196, 197 (view), 204, 213 | E-07; US-025, 139, 146, 153, 155, 157, 160, 164-169, 176, 186, 188-191, 197-201, 204, 214, 217, 220, 222 |
| P6 | 41, 134, 43, 97 (menu), 113, 136, 173, 174, 177, 179, 180, 187, 195 (queue side), 197 (send), 201, 214; auto-compact below | E-08, E-24, E-38; US-032, 033, 143-145, 150-152, 156, 161, 162, 171, 172, 174, 175, 184, 194, 215, 218, 219, 224-226 |
| P7 | 37-40, 42, 97 (switch), 176, 178, 183, 185, 195 (driver side), 199, 205, 215 | E-10; US-159, 170, 205, 221 |
| P8 | 140, 164, 62-65, 82-90, 66, 137, 110-112, 182 | E-14, E-20, E-21, E-22, E-31; US-069, 070 |
| P9 | 67-70, 207, 208, 71-73 (files only), 75-78, 162, 98-101 (code), 209-212, 102, 103, 104, 138, 09-11, 74, 79-81, 123, 125-127, 129-133, 155, 160 | E-16, E-18, E-27, E-28 |

"E-nn" means every story of that epic in `05-stories.md`. Already on `main`: TE-01 to 03, 05 to 08, 119 to 122, 124
and 165, and the corpus and Kotlin part of 186, 188, 189, 192 and 196. TE-20 comes with S1.

Owner decisions of 2026-12-24 (DEC-198..DEC-200):
- **Auto-compact (P6, uses P5 and P7).** `Settings.autoCompact`, default on. The rules are those of familiar-vscode
  `src/core/auto-compact.js`: only after a message failed with "Prompt is too long"; wait 2 s for the CLI's own
  compaction; else send `/compact` once and hold the failed message as a visible queue item; one error, one compaction.
  Tests: no second try, setting off, CLI compacts first, error that says compaction failed, injected text.
- **Always allow (P3).** As familiar-vscode `src/core/hook-protocol.js`: only the request's own
  `permission_suggestions` (`RuleSuggestion`), the exact rule and where it is saved on the card, never preselected,
  biometric required. The signed answer returns the suggestion byte for byte; the hook accepts `updatedPermissions`
  only under the approval key and only when equal to one suggestion of that request. Tests: changed byte, other
  request's rule, deny key, empty and unknown suggestion. This replaces the "no `updatedPermissions`" byte check of
  `02-architecture.md` §5.4 and needs the security review before the hook is installed on the owner's computer.
- **minSdk stays 33.** Emulator runs use API 36 first; API 33 only as a last smoke run.

Spikes that never ran (SPK-03, 04, 08, 10, 13, 14, 21, 22, 23, 25 to 28, 48 to 50, 52, 56, 59): the owning builder
answers the part that the fake host or a JVM test can answer, writes the result in its report, and hides the control
behind its capability when only the real CLI can prove it. No control pretends to work.

### Added by the parity audit of 2026-12-25 (DEC-220..DEC-239)

Take the first column first. Security-sensitive rows need a second reader before the merge.

| # | Before the next APK | After it |
|---|---|---|
| P1 | US-191.5 (two places of one session become one) | US-195.6 (dim quarter behind the arc), US-227 with the density theme, US-198.5 slot |
| P2 | US-054.10, .11 in the notifications that are being built | US-011.10, US-012.5 |
| P3 | US-038.9 (**security**: an equal call closes a card that still waits), US-037.7 | US-038.8, US-039.2, US-187.2, US-119.2 |
| P4 | US-228 with TE-216 (today: a bare error) | US-024.5 detail, US-096.3, US-147.6, focus of the search for `/resume` |
| P5 | US-199.4 | US-157.4, US-198.5, US-227.2, US-230, US-231 (its pictures with P8) |
| P6 | US-151.11 (`/btw` must not be typed into the session), the Bypass texts of US-187.2 | US-145.6, US-197.4, US-229, US-226, US-032.6, US-143.5, US-151.10 (**security**) |
| P7 | US-027.16 (**sending fails on a wide terminal**) | US-041.11, the pane rule in TE-215 |
| P8 | - | US-198.5 for drawn blocks, US-199.4 in previews |
| P9 | - | Setting for US-227; the file-changes pane, disabled background sessions and an equal pair of calls in the fake CLI |

TE-214 (one settings writer, DEC-225) goes to P6, as US-219 did; P4 calls it for US-228.2. No key is written before its review is GO.

## 5. Gradle and git rules for builders

- Build only through `tools/gradle-slot.sh <tasks>`: at most 4 builds on the machine, `--max-workers=2
  --no-daemon`, low priority. Never `./gradlew --stop`, never a second build in the same worktree.
- Build your own modules (`:feature-chat:check :ui-render:check :shared-core:jvmTest`), not `build`.
  `:architecture-test:test` and `cpdCheck` once before handing over. `cpdCheck` fails on 50 equal tokens anywhere in
  the repository: look in `shared-*` and `ui-system` before writing a helper.
- Set `JAVA_HOME` to the JDK 21 and `ANDROID_HOME` as in the brief; write no absolute path into a file.
- One worktree and one branch `build/p<n>-<name>` from `build/m0-m3`; small commits; rebase on `build/m0-m3` before
  each hand-over; never push.
- **Open, before the first screen test:** the Android runtime of Robolectric (220 MB, `robolectric-android` in the
  catalog) is not downloaded yet: Maven Central answered 429 (too many requests) on 2026-12-24. Until it is,
  `:feature-api:testDebugUnitTest` and every JVM screen test fail while resolving it. One person, not nine builders,
  runs `tools/gradle-slot.sh --write-verification-metadata sha256 :feature-api:testDebugUnitTest` later and commits
  the new checksum in `gradle/verification-metadata.xml`.
- A new library: ask P9. It needs a record in `docs/decisions/` and new checksums in `gradle/verification-metadata.xml`.

## 6. Integration order

1. S1 into `build/m0-m3`, then the `git mv` steps of section 2 (P2, P4), so everyone rebases once. Ten files changed on
   both sides (state of S1 at `1437cf0`): take S1's `Computer`, `ConnectError`, `HostKey`, `HostTransport`; keep both
   sides of `androidApp/build.gradle.kts`, `docs/decisions/README.md`, `gradle/libs.versions.toml` (same versions) and
   `gradle/verification-metadata.xml` (or write it again: `tools/gradle-slot.sh --write-verification-metadata sha256
   help`, about 10 minutes the first time); `MainActivity` and `FamiliarApplication` keep this branch's `AppGraph` and
   get S1's wiring as the bodies of `ComputersWiring` and `SessionsWiring`.
2. P1: controls and `PhoneState`/`SettingsStore` (first hand-over, small and early).
3. P2: link, files, terminal channel.
4. P7 and P5 (each needs only P2).
5. P4 and P3.
6. P6 (needs P5 and P7) and P8.
7. P9, then P1's last hand-over: adaptive panes, languages and accessibility over the finished screens.
8. Close: `shared-fakes` moves from `implementation` to `testImplementation` in every module, `PendingFeature` and
   `pendingSlot` are deleted, the build fails if a fake is on the release class path, full `build` green.

P1's early hand-over includes S1's `ui/home` (panes, home screen), which it turns into the shell.

A package may hand over more than once; at every step the app builds and starts, because unfinished ports stay fakes.

## 7. Test phases

| Phase | What runs | Needs |
|---|---|---|
| M0 | `build` with every gate, seed self-test, fake-host node tests, start of the app and one connect on the emulator | Emulator API 36, fake host |
| M1 | Demo steps of `03-milestones.md` §5: connect, list, chat, send, approve, terminal, files, update, lock | Emulator, fake host, fake update server (P9); then the real CLI and the owner's phone for the rows below |
| M2 | §6: edit, conflict, CSV, HTML, changes, groups, several computers, commands, mode switch, digest | Emulator (phone, foldable, tablet profiles), two fake-host containers |
| M3 | §7 without the public parts: PDF, media, notebook, attachments, search, languages, TalkBack | Emulator, fake host |
| Security | Hook package, signed answers and "Always allow", SSH and host keys, untrusted text and files, updater, reports | All code merged; a second agent, not a builder |

What exists on this machine (checked 2026-12-24): emulator binary, `/dev/kvm`, system images `android-36` and
`android-33` (`google_apis`, `x86_64`), the three fake-host images, Docker, `tmux`, the `claude` CLI. Missing: an AVD
(none is defined; `avdmanager create avd` needs no download), `adb` on the `PATH` (use `platform-tools/adb`), and the
fake update server, HTTP canary and network fault proxy (P9 builds them). At most 2 emulators at once.

| Only this can prove it | Items |
|---|---|
| Owner's phone (Galaxy S26) | Keystore key with the real fingerprint, Samsung keyboard, battery and 60 min screen off, Doze, frame times and memory budgets, self-update over an installed build, notification behaviour |
| Real CLI (rules of OB-18) | Hook round trip with "Always allow", screens of the guarded driver (SPK-56), live reply lines (SPK-59), `/btw` (SPK-48), `/add-dir` (SPK-49), attach beside other clients (SPK-50) |
| A Mac or a Windows PC | E-29 hook package, the iOS compile job (TE-04) |

## 8. Not code: people only

| Item | Who |
|---|---|
| Key ceremony and offline signing (TE-152, parts of TE-72, TE-100) | Owner |
| GitHub settings, first push of workflows, publishing a release (TE-71, TE-73) | Owner's go |
| Developer verification and package registration (TE-98), wall-clock wait | Owner |
| Counsel questions (L-03 and the store and trademark items) | Counsel, then owner |
| External testers, hallway test of the cards (OB-19), public beta | Owner |
| Installing the hook on the owner's computer for the first time (OB-19) | Owner's go |
| DCO choice (OB-17), so TE-153 waits | Owner |

Left out on purpose: E-34 (M4), E-32, E-33, E-35, E-41 (Later). E-40 is out except "Always allow" (US-119), which the
owner moved into this build.
