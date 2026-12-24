# 04 Epic catalogue: Familiar for Mobile

Owner: `plan-tl` (tech lead). Revision: 2026-12-22, round 9 (owner feedback batch and parity with Familiar for Visual Studio Code 2.0: E-44, TE-179..TE-216, DEC-138..DEC-239; round 8: real-CLI spike results applied, DEC-120..DEC-137). Status: plan, phase 2. User stories (US-nnn) and
their acceptance criteria live in `05-stories.md` (owner `plan-pm`), grouped by the epic IDs below. Milestones,
their scope, demo tests and dates: `03-milestones.md`. Architecture and
the single budget table: `02-architecture.md` §12. Spikes and RAID: `06-spikes-raid.md` (SPK-nn). Decisions and the
owner batch: `07-decisions.md` (DEC-nn, OB-nn).

The plan is structured by milestones M0-M4 plus Later. Every epic belongs to exactly one milestone; an accepted epic
is never reopened.

## 1. Summary

| Milestone | Epics | Epic size, low – high (mid), ideal days | Spike boxes | Milestone total, low – high (mid) |
|---|---|---|---|---|
| M0 Foundation and spikes | 3: E-01, E-02, E-19 | 16.75 – 43 (30.3) | 10.75 (15 gate spikes) | 27.5 – 53.75 (41.05) |
| M1 | 17: E-43, E-03 … E-18 except E-01, E-02 | 72.75 – 176.5 (125.35) | 7.25 (14 spikes) | 80 – 183.75 (132.6) |
| M2 | 10: E-20, E-21, E-22, E-23, E-25, E-36, E-38, E-39, E-42, E-44 | 59.5 – 158.5 (110.1) | 10.0 (22 spikes) | 69.5 – 168.5 (120.1) |
| M3 | 8: E-24, E-26, E-27, E-28, E-29, E-30, E-31, E-37 | 14.5 – 37 (25.95) | 4.0 (8 spikes) | 18.5 – 41 (29.95) |
| M4 | 1: E-34 | top-down placeholder 25 – 45, **not summed** (§5, E-34) | — | — |
| Later | 5: E-32, E-33, E-35, E-40, E-41 | 5 – 11.5 (8.3) without E-35 (placeholder 6 – 10, not summed) | — | 5 – 11.5 (8.3) |
| **Total M0-M3** | 38 | | 32.0 (59 spikes) | **195.5 – 447 (323.7)** cumulative |

Cumulative low / mid / high: M0 27.5 / 41.05 / 53.75 · M1 107.5 / 173.65 / 237.5 · M2 177 / 293.75 / 406 ·
M3 195.5 / 323.7 / 447. Forecast dates (§2.1) are computed by `tools/sizes.py` and quoted in `03-milestones.md`;
the owner sets the milestone dates at M0 exit (deferred item OB-01). Overhead (§6) is outside these sums; its
owner-attention part is added as calendar days (§2.1).

## 2. Sizing rule, anchor and reproduction

| Item | Value |
|---|---|
| Overlap rule | A TE marked **"US-nnn"** in the "Counted in" column is the technical slice of that story and is counted inside the story's size. A TE marked **P** is platform work that no story describes and is added. **Epic size = Σ story sizes (`05-stories.md`) + Σ P-TE sizes.** Nothing else is added |
| Unit scale | **S** 0.25 / 0.4 / 0.5 · **M** 0.5 / 1.0 / 1.5 · **L** 1.5 / 2.25 / 3 ideal days (low / mid / high); anything above 3 d is split. Same scale as `05-stories.md` §0.1 |
| Ranges | Low and high are the sums of the unit lows and highs; mid is the sum of unit mids. Ranges are not narrowed |
| Spikes | Time boxes from `06-spikes-raid.md` §1.1, added per milestone |
| Excluded | E-34 (M4) and E-35 (Later) carry top-down placeholders until their spikes run; they are labelled and never summed |
| Reproduce | `python3 -I tools/sizes.py` from `docs/plan/` (the script holds the story and P-TE sizes below and the forecast rule; it has no file access until TE-163 (E-02) creates `docs/plan/accepted-units.csv`, and TE-163 then updates this row and the script header in the same change) |
| Anchor (sanity bound only) | `familiar-vscode` 0.1.0 → 0.1.4: 124 commits between 2026-12-19 (a Saturday) 06:10 and 22:09 +07:00, +38,130 / −4,639 lines; commits fall in 9 distinct clock hours (`git -C familiar-vscode log --date=format:%H`, 2026-12-21). It shows what the owner plus agents can do on a known stack in one day; it is **not** converted into the unit scale, because no defensible equivalence between that day's features and an S/M/L unit exists (one of its features changed 2,420 lines, six times the ≈ 400-line task limit) |
| Unit scale basis | S/M/L are planning units whose real speed is unknown until M0 measures it (§2.1). They are relative sizes: S ≈ half and L ≈ double an M |
| Assumption | The unit-to-calendar conversion T is an assumption until M0 exit (AS-06) |

An earlier line-count cross-check was withdrawn because its own arithmetic did not support it.

### 2.1 Forecast and calibration

One basis only: **T = ideal days of accepted work per working day** (Monday to Friday). The sums in §1 never change
between forecasts; only T does.

| Item | Value | Source or label | Replaced by, measured by |
|---|---|---|---|
| T before M0 exit | slow 1.0 / mid 1.25 / fast 1.5 | **Assumption** (no measurement exists for this stack) | T_M0 at M0 exit, measured by the tech lead from the accepted-unit log (TE-163) |
| Calendar adds (working days, cumulative) | M0 0.25 · M1 2.0 · M2 2.75 · M3 8.5 | From §6: acceptance demo 0.25 per milestone; release gate 0.5 per release (M1-M3); device soaks 1.0 (M1); developer-verification wait 5 working days (M3, Google states up to 7 calendar days, DI-11). Counsel turnaround is unknown and not added | Actual durations, logged by the tech lead |
| Composition factor F3 (M1 only) | 1.08 | Computed: security-critical epics E-05, E-09, E-15, E-16, E-17 are 26.8 % of M1 epic-mid days (32.65 of 121.95); the +30 % extra effort on them is an **assumption**. Not applied to M0 (M0 has no security-critical feature work) | Measured at the dogfood checkpoint (after E-03..E-09) by the tech lead: actual ÷ planned on those epics vs the rest |
| Formula | working day = ceil(cumulative ÷ T + calendar adds); day 1 = 2026-12-22; 2026-12-25 and 2027-01-01 off | `tools/sizes.py` | — |
| Sanity bound | Holding M1 on 2027-01-29 (working day 27) needs T ≈ 173.65 ÷ (27 − 2.0) ≈ 6.9 | Computed | If T_M0 > 6.9, the units are mis-scaled: re-size the remaining epics rather than only re-dating |

Forecast (slow / mid / fast T gives the slow / forecast / fast date): M0 2027-03-09 / 2027-02-09 / 2027-01-19 ·
M1 2027-11-24 / 2027-07-08 / 2027-04-06 · M2 2028-07-18 / 2027-11-22 / 2027-06-10 · M3 2028-09-21 / 2028-01-03 /
2027-07-06. The sizes of the 75 stories added on 2026-12-22 and 2026-12-23 are provisional until the tech lead verifies them (IS-06). These are assumption-based forecasts, not commitments.

**Re-baseline at M0 exit (tech lead, from the accepted-unit log):**
1. T_M0 = Σ mid sizes of accepted M0 units ÷ working days elapsed in M0. Spikes count at their **recorded effort**,
   not their time box. Weekend work is absorbed automatically.
2. Range: the cumulative T at the end of each full week of M0 from week 2 on; slow and fast are their minimum and
   maximum. With fewer than 3 weekly values (M0 can end in about 4 weeks), T_M0 is reported as a single value and the
   assumption range (slow 1.0 / fast 1.5) stays for slow and fast until the dogfood checkpoint.
3. M1 T = T_M0 ÷ F3 (1.08, assumption) until the dogfood checkpoint; then F3 is replaced by its measured value and
   M1-M3 are re-dated.
4. Calendar adds stay separate and are replaced by actual durations.
5. The owner sets the committed dates (deferred item OB-01).

## 3. Epic index

Order = build order inside the milestone; every dependency points to an earlier epic (no cycles, no forward
dependencies). Spike IDs in the dependency column must have a recorded result before the epic starts.

| ID | Title | M | Order | Depends on (epics; spikes) | Size low – high (mid) |
|---|---|---|---|---|---|
| E-01 | Project foundation, layering, adaptive scaffold and quality gates | M0 | 1 | —; SPK-17 | 6.25 – 17 (11.8) |
| E-02 | Test harness: fake host, corpora, instruments, demo kit, CI, measurement | M0 | 2 | E-01; SPK-12, SPK-15, SPK-40 | 10 – 25 (17.7) |
| E-19 | Performance gate on a real device | M0 | 3 | E-02; SPK-16 | 0.5 – 1 (0.8) |
| E-43 | Design system: tokens, layout policy, overlay and scaffold primitives, formatters | M1 | 1 | E-01, E-02 | 4.25 – 9.5 (6.9) |
| E-03 | SSH connection manager and host profiles | M1 | 2 | E-02, E-43; SPK-03, SPK-08, SPK-09 | 6.5 – 16.5 (11.5) |
| E-04 | Host onboarding and prerequisites | M1 | 3 | E-03; SPK-11 | 3.5 – 8.5 (6.05) |
| E-15 | App lock and security baseline (approval and deny keys) | M1 | 4 | E-03; SPK-03, SPK-04 | 1.75 – 5 (3.4) |
| E-05 | Host package: hooks, spool, lease, signed decisions | M1 | 5 | E-04, E-15; SPK-01, SPK-04..SPK-07; owner's go at OB-19 before the first hook install on the owner's host | 6 – 15 (10.5) |
| E-06 | Session list and states | M1 | 6 | E-05 | 3.25 – 8 (5.65) |
| E-11 | Project directory picker and switching (incl. the SFTP listing) | M1 | 7 | E-06 | 1.5 – 4 (2.8) |
| E-07 | Transcript parser, chat view, agents panel and Sessions sidebar + session list-detail | M1 | 8 | E-06, E-02; SPK-10 | 9.5 – 21 (15.25) |
| E-10 | Terminal view, PTY attach and input encoder | M1 | 9 | E-03; SPK-13, SPK-14 | 3.25 – 8 (5.65) |
| E-08 | Composer and live session control | M1 | 10 | E-07, E-10, E-11; SPK-13 | 3.5 – 9 (6.25) |
| E-09 | Dialog cards with signed answers | M1 | 11 | E-05, E-07, E-15; SPK-01 | 6.5 – 15.5 (11.1) |
| E-12 | Background-session continuation and ownership | M1 | 12 | E-08, E-09; SPK-02; SPK-53 (US-053.1 labels only; shared with familiar-vscode, inactive until it reports) | 3.5 – 8.5 (6.05) |
| E-13 | Local notifications and foreground service | M1 | 13 | E-09; SPK-08, SPK-38 | 4.5 – 10 (7.3) |
| E-14 | File explorer, detection, isolated decoding and read-only preview | M1 | 14 | E-11, E-07; SPK-21..SPK-24, SPK-37 | 7.75 – 19.5 (13.7) |
| E-17 | Release engineering and key ceremony | M1 | 15 | E-01; SPK-20, SPK-30, SPK-36; owner approval of the GitHub settings batch at E-17 start (OB-06.2) | 2.5 – 5.5 (4.05) |
| E-16 | In-app self-update | M1 | 16 | E-17; SPK-18, SPK-19 | 2.5 – 6.5 (4.6) |
| E-18 | Settings, diagnostics and privacy | M1 | 17 | E-16 | 4 – 9.5 (6.85) |
| E-20 | Text editing with conflict guard | M2 | 1 | E-14; SPK-25, SPK-26 | 2.75 – 6.5 (4.65) |
| E-21 | Rich formats: HTML static preview and source edit, CSV, JSON/XML | M2 | 2 | E-20; SPK-27 | 2.5 – 7.5 (5) |
| E-22 | Changes view (read-only git diff) | M2 | 3 | E-14 | 0.5 – 1.5 (1) |
| E-23 | Session organisation | M2 | 4 | E-06, E-11; SPK-49 (live move, US-099.4) | 3.75 – 10.5 (7.2) |
| E-25 | Multi-host overview and computer import | M2 | 5 | E-03, E-13 | 2.5 – 7.5 (5) |
| E-38 | Permission-mode switch | M2 | 6 | E-08, E-09; SPK-28 | 0.5 – 1.5 (1) |
| E-39 | Chat, composer and explorer extras | M2 | 7 | E-07, E-08, E-11, E-14, E-20; SPK-41, SPK-42, SPK-46, SPK-48, SPK-49 | 11.25 – 27 (19.2) |
| E-42 | Agents, context and workflow visibility | M2 | 9 | E-07, E-08, E-39 (US-032, TE-176); SPK-43, SPK-44, SPK-45 | 2 – 6 (4) |
| E-36 | Adaptive layouts: supporting panes, fold postures, keyboard and mouse extras | M2 | 8 | E-01 (TE-154, TE-156..TE-158), E-02 (TE-155), E-43, every M1 UI epic; SPK-39, SPK-47 | 4.5 – 13.5 (9) |
| E-44 | Parity with Familiar for Visual Studio Code 2.0 | M2 | 10 | E-07, E-08, E-12, E-22, E-23, E-36, E-38, E-39, E-42; SPK-50, SPK-51, SPK-53, SPK-54, SPK-55, SPK-56, SPK-58, SPK-59 | 29.25 – 77 (54.05) |
| E-27 | Public Android distribution | M3 | 1 | E-16, E-17; SPK-29, SPK-31, SPK-32, SPK-57 | 4.5 – 11.5 (8.05) |
| E-28 | Compliance and OSS governance | M3 | 2 | E-17, E-27 | 1.5 – 3.5 (2.6) |
| E-26 | Accessibility and internationalisation audit | M3 | 3 | all M1/M2 UI epics | 1 – 3 (2) |
| E-29 | Host OS expansion: macOS, Windows | M3 | 4 | E-05; SPK-33 | 2 – 4.5 (3.25) |
| E-30 | Target SDK 37 and local-network permission | M3 | 5 | E-03; SPK-34 | 0.25 – 0.5 (0.4) |
| E-31 | Extra previews: PDF, media, notebooks, image zoom, Mermaid and other drawn blocks, math | M3 | 6 | E-14 (provides SR-45 isolated decoding); SPK-35, SPK-52 | 3.25 – 9.5 (6.4) |
| E-24 | Prompt attachments | M3 | 7 | E-08, E-14 | 0.5 – 1.5 (1) |
| E-37 | Full-text transcript search | M3 | 8 | E-07, E-23 | 1.5 – 3 (2.25) |
| E-34 | iOS port | M4 | 1 | M3 accepted; DEC-62 limitation; deferred item OB-11 | placeholder 25 – 45, not summed |
| E-32 | Share-to-Familiar and saved prompts | Later | 1 | E-08; counsel L-03, DEC-45 | 0.5 – 1 (0.8) |
| E-33 | Familiar VS Code interop | Later | 2 | E-23; familiar-vscode release | 3 – 6 (4.5) |
| E-35 | Second agent adapter | Later | 3 | E-01 seam; own spike; counsel L-03, DEC-45 | placeholder 6 – 10, not summed |
| E-40 | Faster approvals (allow once from a notification) | Later | 4 | E-09, E-13; counsel L-03, DEC-45, UX R-01 | 0.5 – 1.5 (1) |
| E-41 | Pairing extras: QR pairing and key import | Later | 5 | E-03; security review of SR-01/SR-02 | 1 – 3 (2) |

## 4. Dependency graphs

M0 and M1 (generated from the index above):

```mermaid
flowchart LR
  E01[E-01 Foundation] --> E02[E-02 Harness]
  E02 --> E19[E-19 Perf gate]
  E01 --> E43[E-43 Design system]
  E02 --> E43
  E43 --> E03[E-03 Connection]
  E02 --> E03
  E03 --> E04[E-04 Onboarding]
  E03 --> E15[E-15 Security]
  E04 --> E05[E-05 Host package]
  E15 --> E05
  E05 --> E06[E-06 Session list]
  E06 --> E11[E-11 Picker]
  E06 --> E07[E-07 Chat]
  E02 --> E07
  E03 --> E10[E-10 Terminal]
  E07 --> E08[E-08 Composer]
  E10 --> E08
  E11 --> E08
  E05 --> E09[E-09 Cards]
  E07 --> E09
  E15 --> E09
  E08 --> E12[E-12 Continuation]
  E09 --> E12
  E09 --> E13[E-13 Notifications]
  E11 --> E14[E-14 Files]
  E07 --> E14
  E01 --> E17[E-17 Release eng]
  E17 --> E16[E-16 Self-update]
  E16 --> E18[E-18 Settings]
```

M2:

```mermaid
flowchart LR
  E14[E-14 Files] --> E20[E-20 Edit]
  E20 --> E21[E-21 Rich formats]
  E14 --> E22[E-22 Changes]
  E06[E-06 List] --> E23[E-23 Organise]
  E11[E-11 Picker] --> E23
  E03[E-03 Connection] --> E25[E-25 Multi-host]
  E13[E-13 Notifications] --> E25
  E08[E-08 Composer] --> E38[E-38 Mode switch]
  E09[E-09 Cards] --> E38
  E07[E-07 Chat] --> E39[E-39 Extras]
  E08 --> E39
  E11 --> E39
  E14 --> E39
  E20 --> E39
  E07 --> E42[E-42 Agents and workflows]
  E08 --> E42
  E39 --> E42
  E36 --> E44[E-44 VS Code parity]
  E39 --> E44
  E42 --> E44
  E22 --> E44
  E23 --> E44
  E38 --> E44
  UI1[M1 UI epics] --> E36[E-36 Adaptive layouts]
  E43[E-43 Design system] --> E36
```

M3, M4 and Later:

```mermaid
flowchart LR
  E16[E-16 Update] --> E27[E-27 Public dist]
  E17[E-17 Release eng] --> E27
  E17 --> E28[E-28 Compliance]
  E27 --> E28
  UI[M1 and M2 UI epics] --> E26[E-26 A11y and i18n]
  E05[E-05 Hooks] --> E29[E-29 Host OS]
  E03[E-03 Connection] --> E30[E-30 SDK 37]
  E14[E-14 Files] --> E31[E-31 Extra previews]
  E08[E-08 Composer] --> E24[E-24 Attachments]
  E14 --> E24
  E07[E-07 Chat] --> E37[E-37 Search]
  E23[E-23 Organise] --> E37
  M3[M3 accepted] --> E34[E-34 iOS]
  E08 --> E32[E-32 Share and prompts]
  E23 --> E33[E-33 VS Code interop]
  E01[E-01 Seam] --> E35[E-35 Second adapter]
  E09[E-09 Cards] --> E40[E-40 Faster approvals]
  E13[E-13 Notifications] --> E40
  E03 --> E41[E-41 Pairing extras]
```

## 5. Epics

Every TE is one reviewable diff (≤ about 400 changed lines) or is split. Tasks run static checks and the build;
each epic's tests run once at its end (§7). Levels: U unit, C Compose UI on the JVM, I integration on the fake host,
E E2E on emulator, D device gate, S static/CI. "Counted in": see §2.

### E-01 Project foundation, layering, adaptive scaffold and quality gates (M0, order 1, 6.25 – 17 d)
Goal: a KMP build whose layers, patterns and gates enforce the engineering standards (`familiar-mobile/CLAUDE.md`
§1-§7) from the first commit. Aspects: AR-01, AR-02, AR-43, AR-50, DI-35, DI-48, QA-19, UX-81, UX-82, LC-24, LC-25.
SR: SR-38, SR-41.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-01 | Gradle modules `shared-core`, `shared-host`, `adapter-claudecode`, `androidApp`; version catalog; dependency verification metadata; code shrinking and baseline-profile plumbing in release | Build passes; a `java.*` import in `shared-core` fails compilation; verification metadata enforced | S | M | P |
| TE-02 | Architecture test: layer direction UI → presentation → domain → data → adapters, `shared-*` never depends on `androidApp` (tool via `dependency-evaluation`) | A test diff that adds an inward-to-outward import fails CI | S | S | P |
| TE-03 | `AgentHost` port + capability set (AR-50). Identifier rule: no agent name in **shipped** ids (package, class, resource and manifest ids, and the release APK and its mapping); the build-time Gradle module directory `adapter-claudecode` named in §3 is the one recorded exemption (2026-12-21, foundation review); user-visible "works with" copy comes from adapter-supplied strings (LC-29) | CI check over ids passes; copy strings live only in `adapter-claudecode` | S, U | S | P |
| TE-04 | `iosArm64` + `iosSimulatorArm64` compile job for shared modules (SPK-17) | Job green on `macos-latest` | S | S | P |
| TE-05 | Design tokens and themes (light, dark), contrast-checked; brand guard | Text contrast ≥ 4.5:1; brand guard rejects `#D97757`; lint forbids hard-coded colours and dimensions in Compose | S, U | M | P |
| TE-06 | Local store: library by `dependency-evaluation` (Room KMP vs SQLDelight); schema via `schema-design`, reviewed by `database-engineer`: 3NF, primary key per table, foreign keys on, `NOT NULL`/`CHECK` invariants, WAL; no secrets in SQLite | Decision record written; schema review recorded; `PRAGMA foreign_keys` = 1 asserted in tests | U | M | P |
| TE-119 | Static analysis gate: Kotlin `allWarningsAsErrors`; formatter, linter with complexity limits, Android Lint, all with **zero findings** or a reviewed suppression carrying a reason; custom rules: no `!!`, no unchecked casts, no `GlobalScope`, no magic numbers, no commented-out code, exhaustive `when` over sealed types without `else`; duplication detector (no new duplicate over 50 tokens); Compose compiler stability report (no unstable parameter on a screen-level composable) | A seeded violation of each rule, including a seeded duplicate block and a seeded unstable parameter, fails CI; suppressions without a reason fail CI | S | M | P |
| TE-120 | Debug-build guards: StrictMode thread and VM policies (main-thread I/O, leaked closables) with crash-on-violation in tests; leak detection library by `dependency-evaluation` | A seeded main-thread read and a seeded leaked closable fail the instrumented test | S, E | S | P |
| TE-121 | Pattern skeleton (§3 of `02-architecture.md`): typed `Result` with sealed errors, FSM base with sealed states, renderer Strategy registry, Repository interfaces, constructor injection (manual DI baseline, alternative by `dependency-evaluation`) | Architecture test checks each pattern's package; a non-exhaustive `when` fails compilation | S, U | M | P |
| TE-122 | Dependency gate: every new runtime dependency needs a `docs/decisions/dep-<name>.md` record comparing ≥ 2 candidates (fit, maintenance, licence, size, RAM); licence allow list (MIT, BSD, Apache-2.0, ISC since 2026-12-24, plus OB-05); deny list: Google Play services, Firebase, Crashlytics, any analytics SDK (LC-24) | A dependency without a record, with a non-allowed licence, or on the deny list fails CI | S | S | P |
| TE-124 | Query-plan and migration test harness: `EXPLAIN QUERY PLAN` test for every app query (must use an index serving `WHERE`/`ORDER BY`, no full scan on unbounded tables); migration tests from a database built at the previous version with data-preservation asserts; every multi-statement write in one transaction | A seeded unindexed query and a seeded lossy migration each fail | U | S | P |
| TE-154 | Adaptive scaffold by window size class, **hand-built** (DEC-63; library adoption only if SPK-39 passes): four width classes compact < 600, medium 600-839, expanded 840-1199, large ≥ 1200 dp, and height classes from `androidx.window`; navigation: the Sessions list as a permanent sidebar from 840 dp and as the home screen plus a modal drawer below it, with no bottom bar and no rail of destinations (DEC-69, superseding the former bar-or-rail rule of LS-04 B); two panes only from 840 dp; readable width caps (chat and forms 720 dp, sheets 640 dp; LS-03); no orientation or resizability lock, no letterboxing (LS-02); minimum window 300 × 360 dp (LS-17); a list collapses to one pane when it would show < 24 characters at the current font scale (LS-35) | Component tests: the shared width set 360, 599, 600, 839, 840, 1199, 1200, 1280 dp × heights 400 dp and default switch layout exactly at each breakpoint; a 400 dp-high window at 1280 dp keeps the sidebar and gets no bar; lint forbids `screenOrientation` locks and device-type checks; architecture test: screens take `WindowInfo` as a parameter | C, S | M | P |
| TE-156 | Fold and hinge handling via Jetpack WindowManager: posture (flat, tabletop, book) and folding-feature bounds as state; when a fold `isSeparating`, the pane divider aligns to its bounds and no control lies in the fold area (LS-10); single-pane screens avoid the hinge | Component part (E-01): posture and hinge bounds mapped to `WindowInfo` in unit tests with injected folding features. End-to-end part: verified on screens in US-136 (E-12) and US-130 (E-36) | C, E | S | P |
| TE-157 | Continuity (AR-53, LS-13, LS-14, LS-15): one activity handles `screenSize, smallestScreenSize, screenLayout, orientation, density, keyboard, keyboardHidden, navigation` itself; destination, selected session, open pane, composer draft with cursor and IME state, scroll anchor by message key, open file and unsaved edit live in state holders plus SavedState; connection and PTY live in the service scope; terminal columns/rows recomputed on every size change, SSH `window-change` sent only when they change, 150 ms after the last change | Component part (E-01): saved-state round trip and configuration-change handling tested on a stub screen; the `window-change` debounce tested with an injected clock (one request 150 ms after the last of 10 changes). End-to-end part: US-136 (E-12) runs rotate, fold/unfold, split-screen, drag-resize and process death on chat, terminal and composer; LR-2 (TUI redraw ≤ 500 ms after 10 resizes in 5 s) and LR-3 (scroll anchor ± 1 item) are checked there | U, E | M | P |
| TE-158 | Keyboard and pointer primitives in the design system (DEC-64): hardware Enter sends and Shift+Enter inserts a newline, swappable in settings; on-screen keyboard Enter inserts a newline; extra-keys row hides when a hardware keyboard is attached (LS-21); defined focus order and a 3:1 focus ring (LS-22); terminal focus sends every key to the PTY except Ctrl+Shift app shortcuts, Esc to the PTY (LS-25); hover, tooltips, right-click opens the long-press menu (LS-26); 48 dp touch targets at every size (LS-27); **no shortcut ever approves a card**, card actions only by Tab and Enter, Esc never approves (LS-24) | Component part (E-01): key-event tests on the design-system text field (Enter/Shift+Enter, both settings), registry check that no approve shortcut exists, focus-ring contrast. End-to-end part: US-027 (composer), US-041 (terminal capture), US-035 (card keys), US-126 (E-36); pointer journeys (US-132) run in TE-155 | U, C, S | M | P |
| TE-165 | Icons and code palette in the design system (DEC-84, DEC-85, DEC-86): Material Symbols (Outlined, weight 400, Apache-2.0) and a Material Icon Theme subset (MIT) vendored as vector drawables, no runtime icon library; one action-to-icon map used by every menu, settings row, option row and sheet action; one file-icon helper; one `code` colour token set with the VS Code Light+ and Dark+ values used by every highlighter; NOTICE lists both icon licences | Lint fails a visible menu item, settings row or option row without an icon; brand guard rejects sparkle and star glyphs; APK size delta of the vendored subset reported against the CAC-BUDGET gate; code tokens pass contrast in both themes; the file icons are the theme's own unmodified SVGs (a subset of 288 files, `material-icon-theme` 5.41.0, checked by hash; owner feedback 2026-12-22, DEC-139), and the brand guard (TE-103) finds none that names or draws "Claude", "Claude Code" or "Anthropic" or a spark or asterisk shape (RK-33); the code typography check of CAC-CODE (DEC-148): a glyph-box measurement on the golden screenshots fails a code surface whose x-height is outside 0.85 to 0.90 of the body x-height or whose line pitch is above 0.80 of the body pitch, chips included | S, U, C | M | P |

### E-02 Test harness: fake host, corpora, instruments, demo kit, CI, measurement (M0, order 2, 10 – 25 d)
Goal: every later epic can prove every acceptance criterion with an observable oracle, without a real login or a
phone, and the deterministic gates exist from the first PR. Aspects: AR-04, AR-44, AR-45, QA-01..QA-04, QA-06,
QA-08, QA-11..QA-13, QA-15, QA-20, QA-21, QA-23, QA-25..QA-28, QA-31, QA-35, DI-39, DI-42.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-07 | Fake host container: OpenSSH server in **3 pinned versions** (each by version + digest), VSC `fake-claude.js` extended with `--version`, `logs`, `respawn`, transcript writer, hook firing, scripted scenarios (approval, question, plan, compaction, `/cd`, disconnect), and a **fake `attach` TUI** that honours bracketed paste and records any keystroke reaching a pending dialog | Each scenario runs over `ssh`; image references contain `@sha256:`; a paste ending early is detected by the TUI oracle | I | L | P |
| TE-08 | AR-03 (c): conformance corpus in `familiar-mobile/conformance/` (DEC-65), seeded from VSC tests (encodeProjectDir, cwdForProjectDir, parseAgents, argv builders, attachIdFrom, cleanName, stateOf incl. raw `failed`/`blocked`) with node and Kotlin runners | Same corpus green under `node --test` and Kotlin `commonTest`; a manifest of SHA-256 per fixture lets familiar-vscode verify its pinned copy | U | M | P |
| TE-09 | Fault injection: Toxiproxy between emulator and fake host (latency, cut, half-open); Doze commands scripted; seeded RNG for backoff jitter | A scripted cut gives `Backoff` → `Ready` deterministically under a fixed seed | I, E | M | P |
| TE-10 | CI jobs: static, unit, Compose-on-JVM, integration, emulator E2E; API matrix per DEC-51 (33, 34, 36); device profiles: phone, **foldable** and **tablet** emulator profiles plus the owner's phone; no retried pass counts as a pass | 20 consecutive runs: infra failure < 2 % (SPK-15) | S | M | P |
| TE-11 | Host-command allowlist test: every exec string the app sends is captured by the fake host and matched against the contract table; credential paths (SR-19 list) are on a forbidden list | An unlisted command or any access to a forbidden path fails | I | S | P |
| TE-74 | PR gates (moved from E-17): APK size (NFR-R7), `.so` list, 16 KB alignment, permission allowlist, licence report | A diff adding a GPL dependency, a new permission or a non-aligned `.so` fails CI | S | S | P |
| TE-79 | Macrobenchmark module (startup, frames, memory) + baseline profile generation (moved from E-19) | Runs on the reference device through the device-gate runner (TE-133) | D | M | P |
| TE-80 | `dumpsys` scripts for PSS, CPU, battery, netstats, archived per run (moved from E-19) | SPK-16 sample design: 10 runs per scenario over 3 days; coefficient of variation ≤ 5 % | D | S | P |
| TE-123 | Coverage gate (Kover or equivalent by `dependency-evaluation`): line ≥ 85 % and branch ≥ 75 % on `shared-core`, domain and data; line ≥ 95 % and branch ≥ 90 % on security-critical packages (ShellQuote, decision builder, manifest verifier, detector, payload parser, redactor). Thresholds set by the tech lead (DEC-47) | Runs in the end-of-epic test run and nightly (not per task). Coverage below a threshold fails; nightly mutation testing on the security-critical packages (tool by `dependency-evaluation`) must kill ≥ 80 % of mutants, so assertion-free tests fail | S, U | S | P |
| TE-125 | HTTP canary server, logging proxy and traffic capture for the emulator and the fake host network (AC9, SR-23, SR-30) | A seeded `<img src>` to the canary is recorded; capture lists every destination of a scripted session | I, E | M | P |
| TE-126 | Fake update server: serves manifests and APKs with Range/If-Range, ETag change mid-resume, 304, 404, 5xx, 403 rate limit, malformed and oversized JSON, captive-portal HTML | Each fault is selectable per test; responses are logged for the oracle | I | M | P |
| TE-127 | IME `InputConnection` trace replay harness (QA-21) | A recorded Gboard trace replays into the composer test with identical output | C, E | S | P |
| TE-128 | Determinism and UI harness: injected `Clock`, time zone and coroutine dispatchers; Compose state harness for every screen state (empty, loading, error, offline, reconnecting, stale, content) at font scale 100/130/200 %, RTL and dark; golden screenshots (tool by `dependency-evaluation`) | A test using `Thread.sleep` or the real clock fails a lint rule; golden diffs fail CI | C, S | M | P |
| TE-129 | Corpus productisation: deterministic, seeded generators and versioned fixtures for the transcript golden corpus, the file corpus (QA-23), the escape-sequence payloads, the hostile HTML/SVG/Markdown corpus, the filename fuzz corpus; a provenance file per fixture (synthetic only, generator version, `claude --version` when recorded); regeneration owned by the tech lead | Regeneration reproduces byte-identical fixtures; a fixture without provenance fails CI | U, S | M | P |
| TE-130 | Contract job (nightly, standing): docs-watch snapshot diff of the hooks and agent-view pages, schema probe of `agents --json` and hook payloads against pinned real CLIs at the floor and latest versions, stub-vs-real comparison; a failure opens a P1 issue | A seeded schema change fails the job | S, I | M | P |
| TE-131 | Flake nightly: each test rerun 20× at `nice -n 10`, at most 8 workers, after the load check (1-minute load ≤ cores, available RAM ≥ 20 %); > 1 % failure rate per test = flaky; quarantine needs an owner and an expiry date | A seeded flaky test is detected and listed with owner and expiry | S | S | P |
| TE-132 | Zero-leftover-process assertion: after every integration test and after a forced disconnect (Toxiproxy cut), the fake host scans **all** processes of the test user, in any group or session, for the test's `FAMILIAR_RUN` marker (from `/proc/<pid>/environ`) and for any descendant of the test's sshd session; none may remain | A seeded orphan started with `setsid` in its own session, carrying the marker, is found and fails the test; a process of another test's run is not counted | I | S | P |
| TE-160 | Demo kit for the milestone acceptance demos in `03-milestones.md`: fake-host scenarios `states`, `panel`, `echo` (with 3 user turns for quote, rewind and fork), `approve-rm`, `question`, `plan`, `untrusted`, `long-work`, `organise`, `modes` (session m1 with 4 modes, m2 also with `bypassPermissions`), `agents` (Read, Edit, Bash and Grep tool pairs plus 2 subagents with their own tool calls, one background shell task), `context` (sessions at 62 % and 96 % of the context window), `workflow` (one running and one finished run with phases and agents); a host command `familiar-demo` (`close-panel`, `write`); fixtures `demo-files/` (`prompt.txt`, `edit.txt`, `page.html`, `data.csv`, `repo/` with untracked, added, modified, deleted and ignored entries plus a protected `.env`, `other/`) generated by TE-129; provisioning of a separate Unix demo account whose `claude` is the stub, with 2 MCP servers, 1 hook, a CLAUDE.md and permission rules for the read-only setup views; a second test host for the multi-host demo; a capture script (workstation hotspot + `tcpdump`) with a timeout | Each demo step in `03-milestones.md` names a scenario that exists here; a dry run of every demo on the fake host passes; the capture script exits and leaves no process | I, E | M | P |
| TE-163 | Accepted-unit log behind T_M0 (§2.1): one file in the repo, `docs/plan/accepted-units.csv` (unit id, size, recorded effort in hours, accepted date `YYYY-MM-DD`), one row appended at each acceptance (the date the owner or reviewer accepts the unit), spikes with their recorded effort; `tools/sizes.py` reads it to compute T_M0 and the weekly cumulative values | A row with an unknown unit id, a missing date or a size that differs from 04 fails CI; T_M0 recomputes from the file | S, U | S | P |
| TE-155 | Large-screen test gate (QA-37, one matrix definition below): JVM goldens; nightly continuity scripts on the foldable and resizable emulators (rotate, fold/unfold, split-screen resize, drag-resize, process death); widest-layout check at 1280 dp for NFR-R10; keyboard-only and mouse journeys via Compose test input injection on the JVM; cross-app drop via SPK-40 or a recorded manual procedure; heavy runs at `nice -n 10` with at most 8 workers after the load check | A seeded clip at a boundary width, a crossed hinge, a lost draft after fold or a focus trap each fail; 20/20 unattended continuity runs | C, E, D | L | P |

**Screenshot matrix (TE-155, the only definition; CAC-ADAPTIVE in `05-stories.md` uses the same width set).**
Widths 360, 599, 600, 839, 840, 1199, 1200, 1280 dp × heights 400 dp and device default = 16 cells. High-risk
screens get all 16 cells × light/dark × font 1.0/2.0 = 64 goldens each; other screens get the 16 cells once, with
theme and font scale alternating = 16 goldens each.

| Screen | Epic | Enters at | Tier | Goldens |
|---|---|---|---|---|
| SC-15 Session: Chat | E-07 | M1 | High risk | 64 |
| SC-24 Permission card | E-09 | M1 | High risk | 64 |
| SC-09 Sessions list and sidebar (+ session pane) | E-06, E-07 | M1 | High risk | 64 |
| SC-85 Agents panel (replaces SC-10, now a redirect; DEC-113) | E-07 | M1 | Standard | 16 |
| SC-12 Folder picker | E-11 | M1 | Standard | 16 |
| SC-16 Session: Terminal | E-10 | M1 | Standard | 16 |
| SC-27 Plan review | E-09 | M1 | Standard | 16 |
| SC-29 Explorer | E-14 | M1 | Standard | 16 |
| SC-31 File preview | E-14 | M1 | Standard | 16 |
| SC-37 Computers | E-03 | M1 | Standard | 16 |
| SC-32 Text editor | E-20 | M2 | High risk | 64 |
| SC-33 CSV grid editor | E-21 | M2 | Standard | 16 |

Totals: 304 goldens at M1 exit, 384 at M2 exit (DEC-67 records the change from the 168 of QA-37). Every other UI
screen gets a layout-assertion Compose test at the 16 cells (control bounds inside the window, no text overflow, no
fold overlap, navigation rule) without goldens, as a C test added to every UI story whatever its header lists (CAC-ADAPTIVE). A screen joins the matrix in the epic that builds it. Runs on every PR
for changed screens and nightly for all; baseline changes are approved by a reviewer role other than the author;
rendering is pinned (Robolectric image by version and digest, bundled test fonts, fixed density).

### E-19 Performance gate on a real device (M0, order 3, 0.5 – 1 d)
Goal: the budgets in `02-architecture.md` §12 are gates on a real device from M0 on. Aspects: AR-39, QA-20, PM-11,
UX-84, RD-37.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-81 | Budget table as data (single source: 02 §12) + regression gate: baseline from SPK-16, freeze at baseline + 10 % or the hard cap, whichever is lower (DEC-18) | A synthetic regression above the budget fails the gate | S, D | S | P |
| TE-133 | Device-gate runner (DEC-58): a systemd user timer on the owner's workstation with the reference phone attached; never a self-hosted GitHub runner; each run has a timeout, runs at `nice -n 10` after the load check, and leaves no process behind; removed with `systemctl --user disable` | A scheduled run produces the TE-79/TE-80 report for the current `main`; after the run, 0 leftover processes and the timeout fires on a seeded hang | D | S | P |

### E-43 Design system: tokens, layout policy, overlay and scaffold primitives, formatters (M1, order 1, 4.25 – 9.5 d)
Goal: every screen is built from one measured token set and one set of primitives, so the Compose app matches the
accepted prototype by construction (DEC-100..DEC-105, DEC-111). Builds on TE-05, TE-154, TE-156, TE-158 and TE-165
(E-01) and is verified with TE-128 and TE-155 (E-02); every M1 UI epic depends on it. Platform work only, no stories.
Aspects: UX-75, UX-77, UX-82, LS-03, LS-10, LS-11, LS-31, LS-35.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-166 | Measured token table as data in `shared-core` (shape, bars, rows, controls, icons, caps, panes, chrome budget, type, colour incl. `brand` and `code`, motion; `02-architecture.md` §3.4) and its Compose binding in the new `ui-system` module; type roles fixed by one visual pass on the reference phone before the first screen merges | A value test compares every token with the §3.4 table (0 differences); TE-05 lint finds 0 literal dp, sp, colour or duration in screens; every text and background pair ≥ 4.5:1 and non-text ≥ 3:1 in both themes | U, S | M | P |
| TE-167 | Layout policy (DEC-102): pure function from `WindowInfo` (TE-154, TE-156) to sidebar mode, support pane beside or in place (Terminal 560, Files 320; chat ≥ 400; the Agents panel is a modal, DEC-97), overlay half under a hinge (right in book, lower in tabletop, half − 16 dp; popover in its anchor's half), tabletop home split, compact-height bar (≤ 480 dp tall) and the LS-35 one-pane rule; O(1) per call, no allocation per frame | Table test over the shared width set × heights 400 and default × flat, book and tabletop: every cell equals the expected layout; boundaries 399/400 dp chat, 559/560 terminal, 319/320 files, 479/480 height; property test: no overlay rectangle intersects the hinge bounds | U | M | P |
| TE-168 | Overlay primitives (DEC-103): menu, picker (pinned filter, O(n) filter, the list as the only scroller), content sheet (bottom sheet, dialog or side sheet by width), confirm with Cancel focused, banner slot (one per pane, "+N"), snackbar queue; placed by TE-167; focus trapped and restored; Esc, scrim and Back close every overlay except a non-dismissible one (app lock) | Compose tests at the 16 matrix cells: each primitive stays inside its half under a hinge; Esc on the app lock does nothing (TN) and closes a picker (TP); a second banner becomes "+1"; filtering 1,000 rows takes ≤ 2 ms per keystroke on the JVM benchmark | C, U | L | P |
| TE-169 | Pane scaffold and list primitives (DEC-101, DEC-103): app bar (48 / 40 dp, fixed action order, ⋮ named "More actions"), one sub-bar ≤ 36 dp, single scroller with sticky parent headers (≤ 3 stacked), tap-top handler (lists to the top; a hook the chat uses to step one turn), scroll ↓/↑ buttons, ghost icon button, chip, segmented row, select and 32 dp checkbox row; the floating-bar scaffold of the session screen (US-176: a scroller whose content padding follows the measured height of the header and the dock, the Compose counterpart of the prototype's `floatInsets`); the prototype's smoke gates as Compose checks: CHROME-BUDGET, NESTED-SCROLL, DUP-CONTROL, MENU-ICON, HINGE | Each gate fails on a seeded violation (a second vertical scroller, 85 dp of sidebar chrome, two "+" buttons, a menu row without an icon, a button on the hinge) and passes on the stub screen | C, S | L | P |
| TE-170 | Formatters (DEC-105) in `shared-core`: tokens, durations (`precise`, `compact`), bytes, ages, time and date-time in the device zone with the offset | Boundaries: 999 → "999", 1,000 → "1.0k", 999,949 → "999.9k", 999,950 → "1.0M"; null, NaN and −1 → "0"; 59m 59s vs 1h 0m; 23h 59m vs 1d 0h; zones UTC, +07:00, −03:30 and a DST change | U | S | P |

### E-03 SSH connection manager and host profiles (M1, order 2, 6.5 – 16.5 d)
Goal: a reliable, battery-cheap, secure connection to each computer. Aspects (M1 scope): AR-06..AR-09, AR-12, AR-33,
SEC-01..SEC-06, SEC-09..SEC-11, SEC-13, SEC-55, UX-09..UX-11, UX-14, UX-15, UX-18, UX-86, PM-38, PM-39, QA-08.
SR: SR-01..SR-06, SR-43. Stories: US-001, US-003, US-004, US-005, US-006, US-007, US-009.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-12 | SSH library adapter behind `HostTransport` (library from SPK-03): PTY, exec, SFTP, keepalive; every session, channel and handle closed in `use {}`/`finally` | 1 PTY + 4 exec + 1 SFTP for 30 min; after close, 0 open channels on the fake host (TE-132) | I | L | P |
| TE-13 | Connection FSM in `shared-core` (Idle … Suspended), sealed states; backoff with full jitter 1 s → 60 s (seeded); `NetworkCallback` triggers; dead link per NFR-A3 | U covers every transition; I: cut → Ready within NFR-A2 | U, I | M | US-007 |
| TE-14 | Channel budget: cap 8, priority queue, LRU eviction of tails, "channel limit" diagnostic | 9th channel request evicts the oldest tail, never the PTY | U, I | M | P |
| TE-15 | SSH key in Keystore (non-exportable; algorithm per SPK-03 and DEC-51), `authorized_keys` line `restrict,pty` + comment | Export attempt fails; generated line matches the fixture | U | M | US-003 |
| TE-16 | Host key TOFU (SHA256 fingerprint equal to `ssh-keygen -lf` output) and hard stop on change; client requests the pinned key type first | Multi-key server with the pinned type: connects (TN); pinned type removed: blocked (TP); no continue control | I | S | US-004, US-006 |
| TE-17 | Algorithm policy: strict KEX, no ssh-rsa SHA-1, no CBC; no forwarding code path | I vs weak sshd: refused; server log shows no forwarding request; S grep finds no forwarding API | I, S | S | US-004 |
| TE-18 | Profiles repository (several computers; Unicode alias) | Round-trip of Unicode and RTL names; `EXPLAIN QUERY PLAN` test passes | U | M | US-001, US-009 |
| TE-19 | One-time password key bootstrap (DEC-09): host key pinned first, password zeroed after use, line appended once | No password in memory dump, logs or DB; second run appends nothing | I | M | US-005 |

### E-04 Host onboarding and prerequisites (M1, order 3, 3.5 – 8.5 d)
Goal: the app finds a working `claude` and tells the user exactly what to fix. Aspects: AR-13..AR-16, AR-51, PM-37,
PM-40, PM-41, PM-53, UX-12, UX-19, UX-88, QA-05, QA-07, LC-27. SR: SR-19, SR-21. Stories: US-010 (the one "Set up
Familiar" wizard that hosts the E-03, E-04 and E-05 onboarding steps, DEC-76), US-011, US-012, US-228 (background sessions, DEC-223; TE-216 is in the E-44 table).

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-20 | `ShellQuote` + fixed `/bin/sh -s` executor; every remote command wrapped with a timeout, its own process group, and a per-run marker `FAMILIAR_RUN=<id>` in its environment; the whole group is killed when the channel closes (§5.7 of `02-architecture.md`) | Filename fuzz (TE-129): 0 injections under bash, zsh, fish, tcsh; channel close leaves 0 processes (TE-132) | U, I | M | P |
| TE-21 | `claude` discovery: plain exec → `$SHELL -lc` → known dirs; stored absolute path + PATH; re-detect; manual override; the check passes only after the stored command ran in the phone's non-login exec environment (DEC-126); the host check shows the user's default permission mode and "This computer rarely asks for approval" when few requests will prompt (DEC-120, DEC-122, DEC-226) | SPK-11 matrix cells pass on the fake host variants; a fixture whose `claude` lives in `~/.local/bin`, missing from the non-login `PATH`, passes only through the stored absolute path (TP) and fails without it (TN) | I | M | US-011 |
| TE-22 | Capability probes + version check; `knownGood` range and floor shipped as data; "signed in" inferred only from command results, never from credential files (SR-19, LC-26) | Unknown version ⇒ warning, terminal works; TE-11 sees no credential path access | U, I | S | US-011, US-012 |
| TE-23 | Agent-adapter wiring: probes and contract only in `adapter-claudecode` | Architecture test green | S | S | P |

### E-15 App lock and security baseline (M1, order 4, 1.75 – 5 d)
Goal: a stolen phone is not a shell, and approvals need a human. Aspects: SEC-01..SEC-04, SEC-07, SEC-08,
SEC-39..SEC-41, SEC-43..SEC-45, SEC-57, UX-87, PM-19, PM-59, LC-12, LC-14. SR: SR-01, SR-02, SR-07, SR-08,
SR-32..SR-34, SR-36..SR-38. Stories: US-071, US-072.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-46 | Approval key (auth per use) and deny key (no auth) in Keystore; public keys exported for pairing; invalidation handling (enrolment change, lockout, key lost after restore ⇒ fail closed, offer re-pairing) | Approval signature without biometric fails; invalidated key ⇒ no Allow sent, Deny still works | U, I, E | M | P |
| TE-47 | App lock (BiometricPrompt strong or device credential), on by default, 5 min grace | Background 5 min + 1 s ⇒ locked; 4 min 59 s ⇒ unlocked (injected clock) | E | M | US-071 |
| TE-48 | FLAG_SECURE always on approval cards and secret fields; setting for chat/terminal/preview; recents screenshot off (API 33+, the floor per DEC-51; an API 31-32 fallback is added only if DEC-51's preset fallback fires) | Screenshot attempt on a card fails | E | S | US-072 |
| TE-49 | Backup exclusion; sensitive clipboard + 60 s clear; no-learning IME flags; obscured-touch filter, `HIDE_OVERLAY_WINDOWS` and `accessibilityDataSensitive` (API 34+) on approval screens; exported-component check | MI + CI allowlist diff; `bmgr` backup returns no data; overlay test app cannot cover Allow | S, E | M | P |

### E-05 Host package: hooks, spool, lease, signed decisions (M1, order 5, 6 – 15 d)
Goal: cards for every session with zero blocking when the phone is away, and no forged answer. Aspects: AR-17..AR-23,
AR-48, AR-52, SEC-16..SEC-21, SEC-53, SEC-58, DI-31, DI-32, UX-13, PM-42, LC-27. SR: SR-12..SR-16.
Stories: US-013, US-014, US-015, US-016. Prerequisites: SPK-07 result recorded; the owner's go at deferred item OB-19
before the first hook install on the owner's host. Trust anchors live in the protected path
`${CLAUDE_CONFIG_DIR:-~/.claude}/familiar/` (DEC-52); the spool and lease stay in `$XDG_RUNTIME_DIR` (02 §5.2).

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-24 | `familiar-hook` (POSIX sh): **lease check first** with built-ins, without a fresh lease drain stdin and exit (DEC-124); one `PermissionRequest` entry for approvals, questions and plans (DEC-120); polls `cancel/<id>` and traps TERM; reads stdin **once**, hashing it while writing it (`tee` to the payload file, hash kept in a shell variable); never re-reads `payload/<id>` for verification; nonce; metadata index line; lease check; bounded wait; verify; emit | No lease: exit 0, no output, ≤ 10 ms p95 on the fake host (SPK-05 measured 6.5 ms), NFR-H1; a computer answer then `cancel/<id>` ends the wait; TERM leaves no process; payload file replaced after write and the phone signs the replacement ⇒ no decision | I | L | P |
| TE-25 | Verification with `ssh-keygen -Y verify`. Under `familiar-decision` the hook prints the signed stdout only if a byte check finds no `updatedPermissions`, or exactly the offerable suggestion of the request for "Always allow" (DEC-198). Under `familiar-deny` the signed decision token must be exactly `deny`; any other token fails verification and gives **no decision**; a `deny` token makes the hook print its own fixed `PermissionRequest` deny constant, ignoring any text | Negative suite: 1 changed stdin byte, nonce, namespace, host id, expiry; replayed nonce; under the deny key an `allow` token, an `updatedInput` or a non-deny token ⇒ no decision; a deny token with a message ⇒ fixed deny, message dropped, never allow; `updatedPermissions` under the approval key ⇒ no decision; oversized or malformed ⇒ no decision | I | M | P |
| TE-26 | Spool layout (runtime vs state dir), modes, `O_EXCL`/no-follow, GC (1 h payloads; 30 d / 50 MB index) | Runtime dir missing ⇒ no decision, no dir elsewhere; wrong owner/mode ⇒ no decision; a canary `tool_input` string has 0 hits in `events.jsonl` (SR-15) | I | M | P |
| TE-27 | `familiar-exec` + host manifest `host.json`, all under `${CLAUDE_CONFIG_DIR:-~/.claude}/familiar/`; drift check over the trust anchors: every bundle file, `readlink current`, `familiar-exec`, `familiar-read` (DEC-128), `allowed_signers`, `host.json`, the Familiar entries in `<config dir>/settings.json` (the config dir resolved once at install); run on connect, **before every approval signature** and on every lease write | One test per anchor: a change blocks cards and the next signature | I | S | US-015 |
| TE-28 | Install/upgrade/uninstall over SFTP: config dir resolved **once at install** and used for every path, including `<config dir>/settings.json` and its backup; absolute paths written into the hook entry in exec form (DEC-52); the `current` symlink and every target must resolve inside `familiar/`; consent with a diff per upgrade and per host; settings backup; atomic text-level merge (DEC-121; the plugin only via `--plugin-dir` for phone-started sessions); user-scope deny rules for the anchors in both `//` and `~/` forms (DEC-122); `current` flip; protocol N/N-1 | SSH-session and login-shell `CLAUDE_CONFIG_DIR` differ ⇒ mismatch shown, nothing written; equal ⇒ no warning; a canary `env` value and an `apiKeyHelper` command in `settings.json` never appear in app storage, logs, diagnostics or the UI tree (masked in the consent diff); uninstall leaves **our entries removed and every other byte identical**, also when another tool changed the file after install (DEC-121); a hook added by install fires in a session already running (user scope, DEC-125); upgrade during a pending decision loses none; a `current` link or target pointing outside `familiar/` ⇒ the hook refuses and makes no decision | I | L | US-013, US-014 |
| TE-161 | Signer management in `allowed_signers` (several phones): pairing adds a signer line with device comment and fingerprint; another phone's new line appears as "New phone paired: <comment>, <fingerprint>" and the drift baseline updates only after the user confirms it; reinstall writes only the signer lines the user confirms by fingerprint | Adding a second phone and confirming keeps both phones' cards working (TN); an unconfirmed added line blocks cards (TP); reinstall drops an unconfirmed line | I | S | US-015 |
| TE-29 | Phone-side event-tail client and lease writer (15 s); tail runs under the TE-20 wrapper | Disconnect during a hook write, reconnect: spool ids = cards seen (NFR-A1); 0 orphan tails (TE-132) | I | M | P |

### E-06 Session list and states (M1, order 6, 3.25 – 8 d)
Goal: the Familiar mental model on the phone. Aspects: AR-11, AR-35 (schema only), PM-17, PM-21, PM-25 (one host),
UX-01, UX-03, UX-07, UX-30, UX-31, UX-75, UX-76, QA-09. Stories: US-017, US-018, US-019, US-195 (the status icon, DEC-165). The list is one Sessions list
with sections, not separate Inbox, Background and Archived screens (DEC-69).

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-30 | Host-side feed loop via `familiar-exec` (print on hash change; 15 s / 60 s), hook state events, 60 s reconciliation | NFR-H2; no phone wakeup when nothing changes; loop ends on channel close (TE-132) | I | M | P |
| TE-31 | AR-03 (a) hand port: Kotlin port of `stateOf` and the row model against TE-08 | Corpus green in both runners, incl. raw `failed` and `blocked` | U | M | US-017 |
| TE-32 | Cache-first list; phone-local state schema identical to the future host `state.json` | Offline launch renders the last list within NFR-P1 | U | S | US-018 |
| TE-202 | Status icon facts (DEC-165): status, place and fork as pure functions in `shared` (status from the state, the pending request and the archive mark; place from the folder against the computer's current project; fork from the transcript's `forkedFrom` records, else a first message shared with an older transcript, familiar-vscode's rule), with the 36 cells in the conformance corpus; the six shapes and the arc drawn once as a Compose component | Corpus green in both runners; 36 of 36 cells; a continuation after compaction is not a fork (TN); a folder whose name only starts with the project's is outside (TN) | U, C | M | US-195 |

### E-11 Project directory picker and switching (M1, order 7, 1.5 – 4 d)
Goal: pick and switch the project in seconds; owns the one SFTP listing used by every browser. Aspects: UX-20..UX-25,
UX-27, UX-29, AR-30, PM-21. Stories: US-044, US-045, US-046, US-047.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-44 | Project sources: agent list cwd + transcript dirs + recent; ranking | Corpus cases for encoded dirs incl. Unicode and spaces | U | S | US-044 |
| TE-45 | The SFTP listing (TE-61 merged here): `git ls-files -co --exclude-standard` with readdir fallback, 500 per page, symlink loop guard, permission and missing-folder errors, paging O(page) memory | 100k entries listed without OOM; loop terminates; denied dir shown locked | I | M | US-045 |

### E-07 Transcript parser, chat view, agents panel and Sessions sidebar + session list-detail (M1, order 8, 9.5 – 21 d)
Goal: readable, live chat from the transcript, never from TUI scraping. Aspects: AR-05, AR-24..AR-26, F1, F11, QA-25,
UX-37..UX-40, UX-42, SEC-33, PM-10, LS-05, LS-06. SR: SR-23, SR-27, SR-44. Stories: US-020 … US-024 (US-024 now
includes subagent drill-down and the SC-85 Agents panel, DEC-97; TE-171 builds its registry), US-134 (Sessions sidebar + session side by side,
placed here because it needs the chat; DEC-69), US-140 (scroll buttons, tap-top and the sticky prompt of the turn in view, DEC-87, DEC-138; grew from S to M on 2026-12-22).

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-33 | AR-03 (c) independent implementation, AR-05: new tolerant parser in `shared-core` (user, assistant, tool_use/tool_result, thinking, images, compaction, sidechain, unknown); attachment records only from an allowlist (DEC-128); active chain from `parentUuid`, abandoned branches shown as rewound (DEC-136); O(new bytes) | TE-129 golden corpus + property test (any prefix parses without exception); unknown record ⇒ chip; a canary `instructions` attachment is never rendered or logged (TN); a rewound fixture from SPK-41 gives the CLI's active chain | U | L | P |
| TE-34 | Tail-from-offset, backwards paging, replaced-file detection, path after `/cd` | Cut at a random byte 100×: chat identical to the oracle | I | M | US-020 |
| TE-35 | Virtualised chat list with stable keys; memory O(window); no transcript on disk (SR-44) | NFR-P2, NFR-P3, NFR-R6 on the reference device; storage holds no transcript | D, I | M | P |
| TE-36 | Safe rendering: native Markdown, raw HTML as text, link targets shown, punycode, outside-project marker | Hostile Markdown (TE-129): 0 remote fetches at the canary (TE-125) | U, I | S | US-021 |
| TE-91 | Diff renderer (unified, per file, virtualised; moved from E-22), shared by chat and E-22 | 10k-line diff within NFR-R8 | U, D | S | US-022 |
| TE-171 | Agent registry (DEC-106): main session and subagents as a tree from sidechain records, with status, elapsed, current action and tokens; live running count for the composer chip and row line 3; finished beyond 10 folded; a "completed" notification while the agent's own shell task still runs shows as waiting, not finished; O(new records), at most 200 agents kept | Fixtures of the `agents` demo scenario give its tree and count; a completed agent with a running shell task shows waiting (TP) and one without shows finished (TN); 0, 1, 10 and 11 finished agents (fold boundary); an unknown sidechain record gives a chip, no crash | U | M | US-024 |
| TE-159 | Sessions sidebar (320 dp, collapsible to a 64 dp icon rail) + session list-detail from **840 dp** (expanded and wider), hand-built on TE-154 (DEC-63, DEC-69, LS-05, LS-06): narrowing keeps the detail and hides the list; widening shows both with the row selected; Back from the detail shows the list; below 840 dp the list is the home screen and a modal drawer inside a session (edge swipe) | Fold/unfold script on the foldable emulator: open a session, fold, Back, unfold: detail kept, list on Back, row highlighted; 839 dp shows one pane, 840 dp two | C, E | M | US-134 |

### E-10 Terminal view, PTY attach and input encoder (M1, order 9, 3.25 – 8 d)
Goal: the 100 % fallback works for every dialog and the trust prompt; owns the PTY plumbing the composer reuses.
Aspects: AR-49, SEC-22, SEC-31, SEC-32, SEC-42, QA-10, QA-21, QA-27, UX-02, UX-47, UX-79, PM-16, LC-19.
SR: SR-17, SR-20, SR-26, SR-35. Stories: US-041, US-042, US-043.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-37 | termlib on the PTY channel (attach, resize, detach without stopping) | 20 abrupt disconnects: 0 lost or forked sessions | I, E | M | US-041 |
| TE-38 | Escape-sequence filter: OSC 52 read ignored, write opt-in; OSC 8 shown and https-only; titles never in trusted UI | TE-129 payload corpus: 0 clipboard writes without gesture, 0 launched URLs, 0 forged replies | U | M | P |
| TE-39 | Trust-dialog route: untrusted folder ⇒ terminal view; no keystrokes for trust or permission dialogs except the confirmed prompt route of DEC-174 (TE-205, M2) | I: app sends no keys (fake attach TUI oracle) | I | S | US-043 |
| TE-40 | PTY input encoder (moved from E-08): strip C0/C1 (both raw and UTF-8 `C2 xx` forms) except LF/TAB; one bracketed paste + Enter | Fuzz set: no control byte reaches the PTY; 100 KiB paste < 1 s | U, I | S | P |
| TE-42 | Attach-on-act PTY lifecycle (moved from E-08): attach only to send, interrupt, dialog fallback or terminal; detach releases the channel | Channel count returns to its pre-attach value; 0 orphan processes | I | M | US-041 |

### E-08 Composer and live session control (M1, order 10, 3.5 – 9 d)
Goal: instruct a session from the phone safely. Aspects: SEC-31, SEC-41, QA-10, UX-33..UX-36, UX-43, UX-46, PM-10.
SR: SR-20, SR-34. Stories: US-027 … US-031.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-41 | Outbox: Sending, Queued, Sent (seen in transcript), Not sent. **At-most-once** per SPK-02 (DEC-123): a cut before any byte ⇒ sent once after reconnect; a cut mid-paste ⇒ on reattach read the prompt, clear our prefix with Ctrl+U, never append, "Not sent · Retry", nothing submitted without a tap; a cut after Enter ⇒ never resent, Sent once the transcript shows it | Cut at byte 0, mid-paste and after Enter, 20 runs each on the fake TUI set to the SPK-02 behaviour: 0 duplicates, 0 appended prefixes; states as specified | U, I | M | US-028 |
| TE-134 | Prompt-state detector from the transcript and hook events (idle prompt vs dialog vs tool run) gating when queued text may be typed | TP/TN set: dialog pending ⇒ no typing; tool running ⇒ queued; idle ⇒ typed | U, I | M | US-027 |
| TE-43 | `@` file picker inserting text only (the `/` picker and model chip moved to E-39) | Output is plain text in the PTY stream | U | S | US-031 |

### E-09 Dialog cards with signed answers (M1, order 11, 6.5 – 15.5 d)
Goal: answer approvals, questions and plan reviews from the phone, provably as the user. Aspects: AR-19, AR-22,
AR-52, SEC-14..SEC-16, SEC-20, SEC-21, SEC-33, SEC-54, QA-09, QA-29, UX-52..UX-56, PM-19. SR: SR-09..SR-13, SR-27,
SR-42, SR-43. Stories: US-034 … US-040, US-129, US-135 (sticky "Needs you" bar, LS-09).

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-50 | Payload parser for cards: rejects duplicate keys, invalid UTF-8, oversize (⇒ "answer in terminal") | Each reject fixture yields no card and a terminal hint | U | M | P |
| TE-51 | Decision-message builder (§5.4 of `02-architecture.md`): approval key for allow, answers, plan approve, deny-with-reason and keep-planning-with-feedback; deny key only for plain deny and cancel (no text) | Phone-built signatures verify on the fake host; builder refuses text under the deny key | U, I | M | US-035 |
| TE-52 | Verbatim rendering: control, bidi, zero-width as visible escapes; agent-written label; host label | Trojan-source and homoglyph fixtures render escapes | U | S | US-034 |
| TE-53 | Card lifecycle: answered elsewhere, expired → "Open in terminal", `cancel/<id>`; out-of-order answers; host-clock expiry | PC answer first ⇒ card resolves ≤ 2 s; 0 double executions; skew ± 1 s at expiry uses the host clock | I | M | US-038 |
| TE-54 | Local approval log, viewable and deletable | Entries contain no tool-input text | U | S | US-040 |

### E-12 Background-session continuation and ownership (M1, order 12, 3.5 – 8.5 d)
Goal: continue any session without forking or stealing it. Aspects: AR-47, PM-15, PM-23, UX-32..UX-34, UX-48, UX-92,
QA-09, LS-13, LS-14, LS-16, LS-17, AR-53. Stories: US-049 … US-053, US-136 (continuity on fold, resize and process death; verifies TE-157 end to end).

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-55 | Owned-elsewhere detection: `agents --json` + host `ps` table | Panel-owned session ⇒ read-only; 0 attach calls | I | M | US-049, US-050 |
| TE-56 | Continue saved/stopped via `--resume <id> --bg`, with no flag when the CLI has a job record (DEC-196); read-without-attach | 20 continue cycles: 0 unexpected new session ids | I | M | US-051 |

### E-13 Local notifications and foreground service (M1, order 13, 4.5 – 10 d)
Goal: the phone tells the user when a session needs them, without a server. Aspects: AR-36..AR-38, AR-42, SEC-14,
SEC-46, QA-16, QA-17, UX-16, UX-57..UX-60, UX-62..UX-64, LC-12, LC-15, PM-41. SR: SR-09, SR-43.
Stories: US-054 … US-058. (Quiet hours, UX-61, are Later and not in the RuleEngine at M1.)

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-57 | `EventNormalizer` + dedupe/coalesce + `RuleEngine` (per host/session mute, kinds) in `shared-core` | Duplicate event ids ⇒ 1 notification; 5 s coalescing per session | U | M | P |
| TE-58 | `specialUse` FGS with subtype text; policy B; `onTimeout`; never at boot; stops when no session needs it; `ApplicationExitInfo` recorded in the local log | FGS stops 10 min after the last working/waiting; kill reason visible in diagnostics | E | M | US-057 |
| TE-59 | Notifier adapter: channels; Deny (deny key, no text) and Open (unlock → lock → card) | Locked device: no Allow action exists; Deny verified by the hook | E | M | US-054 |
| TE-60 | Battery-optimisation exemption prompt only after "keep connected" and only if SPK-08 shows the need | Prompt never appears before opt-in | E | S | US-056 |

### E-14 File explorer, detection, isolated decoding and read-only preview (M1, order 14, 7.75 – 19.5 d)
Goal: open every file, whatever its extension, safely. Aspects: AR-27a, AR-27b, AR-28, RD-01..RD-10, RD-16, RD-22,
RD-25, RD-31, RD-35, RD-37, RD-38, RD-40, SEC-24, SEC-25, SEC-27..SEC-30, SEC-35, QA-23, UX-65, UX-67, UX-73, PM-27.
SR: SR-19, SR-23..SR-25, SR-28, **SR-45**. Stories: US-026, US-059 … US-068, US-141 (Explorer tree and git status,
DEC-81; TE-164). Every native decode of untrusted bytes runs
in an on-demand isolated process from the first image preview (DEC-55); TE-140 is built first.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-140 | SR-45 (moved from E-31): on-demand `android:isolatedProcess` decoder service behind `ImageDecoderPort`; bytes in only as a size-capped `ParcelFileDescriptor` or `SharedMemory`; bounds read first; > 50 MP rejected in the service; bitmap returned and its dimensions re-validated in the app; unbind after idle. Architecture test: no `BitmapFactory`, `ImageDecoder` or image-loader decode call outside the decoder module (Markdown-embedded images included) | A crashing decoder fixture leaves the app and the SSH connection alive; the service has no file, socket or Keystore access; a decode is killed after 5 s; the process is gone ≤ 30 s after the last decode; PSS ≤ 20 MB while running and ≤ 500 ms extra on the first decode (SPK-37 on the owner's phone) | I, E, D, S | M | P |
| TE-164 | Git status for the Explorer (DEC-81): `git status --porcelain=v2 -z --branch` via `familiar-exec` with a timeout (5 s) and caps (10,000 paths, 2 MiB), parsed in `shared` into per-path status, folder roll-up (worst child) and branch, upstream, ahead and behind; refreshed on file events; reused by TE-90 | Fixtures for U, A, M, D, R, C and ignored, nested roll-up, names with spaces, newlines and Unicode; cap and timeout give "Many changes" without blocking; non-repo gives no line; 0 leftover processes | U, I | M | US-141 |
| TE-62 | Detector: in-house magic table + text/binary heuristic + charset ladder in `shared-core` | SPK-22 corpus (productised by TE-129): ≥ 99 % correct family; 0 text files shown as binary | U | M | US-060 |
| TE-63 | Viewer router (Strategy registry) + text viewer (range-read, line index), highlighter (SPK-23), Markdown, images (bounds first, ≤ 50 MP), hex + info, diff colouring | SPK-24 targets; 1-byte, empty and truncated files open | U, I | L | US-061, US-062, US-063, US-064 |
| TE-64 | Config-dir allowlist (SR-19): inside the config dir (`${CLAUDE_CONFIG_DIR:-~/.claude}`, resolved once at install, and the default dir if different) only `projects/**` (transcripts) and `familiar/**` **except `familiar/backup/**`** are readable; everything else there is refused in explorer, preview, SFTP and search; `~/.claude.json` and `<config dir>/.claude.json` are refused by name. Matching uses the host-side `realpath` after resolving symlinks and `..`. Mandatory second layer (DEC-122): the user-scope deny rules for the anchors in both forms, `//<home>/.claude/familiar/**` and `~/.claude/familiar/**` | TP (refused): a symlink from the project into the config dir, a `..` path, the alternate config dir and a case variant, each to a non-allowlisted file; `familiar/backup/settings.<UTC>.json`; `~/.claude.json`; `<config dir>/.claude.json`; a symlink in the project pointing at `~/.claude.json`. TN (readable): a transcript under `projects/`, `familiar/host.json`, and a project file named `notes.claude.json`. Deny rules: a write to `familiar/` is refused in every permission mode, bypass included (TP); a rule written with a single leading `/` is rejected by the installer (TN for the SPK-07 pitfall) | I | S | US-066 |
| TE-65 | Preview cache (100 MB LRU under `cacheDir`) + "Save a copy" via the system picker | No `ACTION_VIEW` and no share intent in manifest or code (S), except the one allowlisted text share of the public key line and its install command on the key screen (DEC-116) | S, I | S | US-068 |

### E-17 Release engineering and key ceremony (M1, order 15, 2.5 – 5.5 d)
Goal: every release is built in the open, verified, and signed only by the owner. Aspects: DI-12..DI-17,
DI-34..DI-41, DI-43, DI-44, SEC-50, SEC-51, LC-22, PM-52, QA-19. SR: SR-41. Dependency: the owner approves the
GitHub settings batch at E-17 start (deferred item OB-06.2); SPK-20 then runs against the real rules.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-71 | GitHub Actions: build (read-only token) → verify rebuild on a second runner → attest unsigned APK + SBOM; actions pinned by SHA; toolchain image pinned by version + digest | Fork PR or unprotected tag gets no release | S | L | P |
| TE-72 | Offline signing kit (two keys, DEC-21): APK key via `apksigner` (SPK-36), Ed25519 manifest key; the script verifies the attestation bound to this repository, the signer workflow file and the tag's commit, and that the commit equals the tag the owner reviewed [U: exact `gh attestation verify` flags, checked in this TE] | Signed APK verifies; cert SHA-256 is in the app pin set; any repo/workflow/commit/digest mismatch ⇒ refuse | S | M | P |
| TE-73 | Release publishing: immutable release, `update.json`, Keep a Changelog, SemVer | Published manifest verifies with the app's verifier | S, U | S | P |
| TE-152 | Key ceremony (DEC-59, DEC-60): production APK key, Ed25519 manifest key, and the separate APK key of the `.beta` package (DEC-38, DI-16) generated on an offline machine, each in a passphrase keystore with 2 encrypted offline backups. Preferred order: the ceremony runs before the first owner install whose data matters, so no rotation is needed; fallback: one APK Signature Scheme v3.1 rotation from the development key to the production key with old-key capabilities revoked, only after SPK-30 passes; the development key never leaves the owner's machine, never enters CI, and is never registered with Google; runbook for the token import at M2 acceptance (SPK-36 real-token gate) | The owner's installed app updates across the rotation with profiles and per-device keys kept (no host re-pairing); a build signed only with the development key after rotation is refused; backup restore test passes | S, D | S | P |

### E-16 In-app self-update (M1, order 16, 2.5 – 6.5 d)
Goal: the app updates itself from GitHub Releases with one tap, and refuses anything not signed by the owner.
Aspects: DI-04..DI-10, DI-17..DI-22, DI-25, DI-26, DI-28, DI-29, SEC-47..SEC-49, QA-31, UX-89..UX-93, PM-44, PM-45,
PM-48, LC-13. SR: SR-39, SR-40. Stories: US-073 … US-077.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-75 | Manifest verifier in `shared-core`: signature against the embedded manifest key set {current, next}; `apk.signerCertSha256` must equal one **embedded** pin (never extends the set); `validUntil`; versionCode; `blocked[]`; `halt` (precedence: `halt` > `blocked[]` > normal); one channel rule (02 §10.2): the manifest channel must be in the build's accepted set (stable package: `stable` always, `pre` only with the setting on; beta package: `beta`); with `pre` on, both manifests are verified and the union of their `blocked[]` and either `halt` apply; the APK package name must equal the running app's | Tamper suite on the fake update server (TE-126): a stable manifest offered to a beta build and the reverse ⇒ refuse; a `pre` manifest with the setting off ⇒ refuse (TN with it on ⇒ accept); with `pre` on, a version blocked only in the stable manifest ⇒ not installed, and `halt` in the stable manifest ⇒ no install; with `pre` on and the stable manifest unavailable or invalid ⇒ fail closed, no install from `pre`; an APK whose package differs from the running app ⇒ refuse; wrong key, unknown cert in a validly signed manifest ⇒ refuse; lower versionCode; expired ⇒ warning only; `halt` and `blocked[]` boundaries N-1, N, N+1, empty, malformed | U, I | M | US-076, US-077 |
| TE-76 | Download engine: WorkManager; "updater enabled" is a persisted setting whose default is injected by the build flavour (GitHub flavour: on, DEC-35, DEC-61); ordered list of manifest URLs (one entry, GitHub, until a mirror is approved; DEC-57), resumable Range/If-Range, Wi-Fi-only default, SHA-256 + signer check, disk-full handling | Cut at 50 %: resume with equal SHA-256; ETag change restarts; disk full ⇒ no install session; URL list of 1 and of 2: first failing ⇒ second used, both signatures verified | I | M | US-073 |
| TE-77 | PackageInstaller session (at most one confirmation); status handling; defer while a card is pending or a draft is unsent; migration test N-2 → N | N → N+1 and N-2 → N keep profiles and keys | E | M | US-075 |
| TE-78 | After `MY_PACKAGE_REPLACED`: restart FGS, reconnect, check the host hook protocol, show release notes | Service running ≤ 60 s after update (SPK-18) | E | S | P |
| TE-162 | Pre-release channel for acceptance demos (DEC-66): Settings → "Receive pre-releases" (off by default) adds `pre` to the stable build's accepted channels (the rule in TE-75; with the stable manifest unavailable or invalid it fails closed and installs nothing from `pre`), published as a GitHub pre-release signed with the production keys; debug builds may override the manifest URL and say "debug build" on screen; release builds have no URL override | A release build with the setting off ignores `pre` manifests; on, it installs N+1 from a pre-release; a release build exposes no manifest-URL setting (S check) | U, E, S | S | P |

### E-18 Settings, diagnostics and privacy (M1, order 17, 4 – 9.5 d)
Goal: the user can see, export and erase what the app keeps; the owner can debug without telemetry. Aspects: AR-40,
PM-34..PM-36, PM-50, PM-55, SEC-37, SEC-38, QA-30, LC-33, LC-43. SR: SR-30, SR-31. Stories: US-078 … US-082, US-210, US-211, US-240.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-67 | Local log ring + redactor | `sensitive-data-scan` patterns on exports: 0 hits (NFR-O1) | U | M | US-081 |
| TE-68 | Export diagnostics zip (≤ 2 MB), user-initiated, delivered by "Save a copy" through the system picker (DEC-14) | Zip contents match the documented list | U, I | S | US-081 |
| TE-69 | On-device usage counters, resettable, never sent | Traffic capture (TE-125) shows only hosts + update source | I | S | US-080 |
| TE-70 | About, privacy notice, warranty notice, clear cache | Content review | U | S | US-079, US-082 |
| TE-207 | Problem model in `shared`: the closed catalogue (codes, states, error codes, actions) and the recorder API with enum, integer and version parameters only (DEC-178) | No public recorder function takes a `String` (architecture test); an unknown value read back is dropped | U | S | US-210 |
| TE-208 | Problem record store (JSON lines, 40 entries, 7 days, deleted when off), hooks in send, start, connect and cards, and canary tests over record, file, link and clipboard | Canaries: 0 hits; 41st entry evicts the oldest; 7 days + 1 ms is gone | U, I | M | US-210 |
| TE-240 | Two size tables of one type in `shared-core` (`UiSizes.compact`, `UiSizes.normal`), provided by `FamiliarTheme`; the text styles, the shared components of `ui-system` and `ui-render` and the bar height of the layout policy read the active table; raw spacing steps become the named tokens of `docs/design/ui-standard.md` §3.3 (DEC-241..DEC-243, DEC-245) | A value test compares both tables with §3 of that document and proves the ratio rules and the five exceptions; the architecture test fails on a seeded screen that reads a size outside the theme; Compact golden screenshots: 0 differences | U, S, C | M | US-240 |
| TE-241 | The setting `appearance.density` wired to the app root before the first frame, and the work per screen of `docs/design/ui-standard.md` §9. The full screenshot matrix (TE-155) runs in Normal; Compact is drawn at 360 and 1280 dp only, so the number of goldens does not double | Switching with a chat, a sheet and the terminal open: 0 lost drafts, 0 new connections, at most one terminal resize; every tapped element is 48 dp or more in Normal; 0 frames in the wrong density after a cold start | C, E, D | M | US-240 |

### E-20 Text editing with conflict guard (M2, order 1, 2.75 – 6.5 d)
Goal: safe edits while the agent may write the same file. Aspects: AR-29a, AR-29b, RD-04, RD-05, RD-11..RD-15,
SEC-36, QA-24, UX-69..UX-71, PM-28. SR: SR-29. Stories: US-083 … US-086.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-82 | Editor up to 256 KiB (SPK-25), read-only above | NFR-R9 | D | M | US-083 |
| TE-83 | Lossless round-trip guard (encoding, BOM, EOL, final newline) | Byte-identical when unchanged | U | M | US-083 |
| TE-84 | Atomic save with an observable conflict window: precondition = content SHA-256 at open (size and mtime only as a cheap pre-check); write the temp file and `fsync`; **hard-link the current file to `<name>.familiar-<time>`**, then `posix-rename` the temp file over the original, then hash the hard-linked backup; if that hash differs from the hash at open, the agent wrote in the window: keep the backup and tell the user; otherwise delete it. Without hard-link support, copy instead and state the residual window. Mode bits kept; failure classes (file deleted, replaced by a directory, made read-only, disk full) leave the original unchanged or the new file whole, never partial | SPK-26 kill tests; NFR-S1. Deterministic window: a transport test hook, compiled only into debug and test builds, delays the rename by 500 ms after the hard link, and the fake host's writer is triggered by the backup link's creation, so 20/20 runs write in the window: each is detected and the agent's bytes survive in the backup. Stray backups: after a cut at each step, the next connect lists any `<name>.familiar-<time>` left in the folder and offers to keep or remove it. Each failure class tested. Release-build check: the rename-hold hook is absent from the release APK (S check of the release build's classes) | I, S | M | US-083, US-085 |
| TE-85 | Conflict detection and sheet; identical-bytes `touch` ⇒ no conflict (TN); one changed byte with same size and mtime ⇒ conflict (TP); drafts of secret-pattern files are never stored | Concurrent writer every 2 s: 100 % conflicts detected, 0 false conflicts | I | M | US-085, US-084 |

### E-21 Rich formats (M2, order 2, 2.5 – 7.5 d)
Goal: render and edit HTML and CSV, view JSON/XML, with static-only HTML. Aspects: RD-18..RD-21, SEC-26, QA-28,
UX-68, UX-72, PM-29. SR: SR-22, SR-24, SR-25. Stories: US-087 … US-091. View switches have two modes at most, in the app
bar (Preview | Source, Table | Source, Tree | Source; no Pretty or Side by side; DEC-85).

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-86 | Locked-down WebView preview, ≤ 2 MiB | SPK-27 corpus (productised by TE-129) at the canary (TE-125): 0 requests, 0 JS, 0 intents | I | M | US-087 |
| TE-87 | HTML source edit with static preview, saving through TE-84 | Save path identical to E-20 tests | U, I | S | US-088 |
| TE-88 | CSV/TSV parser (RFC 4180), delimiter sniff, grid, cell edit ≤ 5 MiB and ≤ 10,000 rows through TE-84 (DEC-117; read-only grid above either cap) | Corpus: quoted newlines, BOM, CRLF, ragged rows round-trip | U | L | US-089, US-090 |
| TE-89 | JSON/XML view and validation (no external entities) | XXE fixture loads no entity | U | S | US-091 |

### E-22 Changes view (M2, order 3, 0.5 – 1.5 d)
Goal: see what the agent changed. Aspects: PM-33, UX-40, AR-31. Stories: US-092.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-90 | `git diff` via `familiar-exec`, 2 MiB cap and timeout, over the changed paths of TE-164 (the status half moved to E-14 with US-141); renders with TE-91 | Renames, binaries, non-repo folder handled | I | M | US-092 |

### E-23 Session organisation (M2, order 4, 3.75 – 10.5 d)
Goal: Familiar VS Code parity for organising sessions, baseline familiar-vscode 0.1.7 @ 9f7bd48 (DEC-88;
`prototype/PARITY.md` P-01..P-137 and the deliberate differences DD-R1, DD-R1E, DD-I, DD-J). Aspects: PM-21, PM-24,
UX-28, UX-49, UX-50 (filter), AR-35. Stories: US-093 … US-099, US-142 (delete, swipe-revealed row buttons, group batch
actions), US-149 (restore a deleted session from the trash, SC-57; DEC-114). US-099 gained the live `/cd` move and the session-menu entries on 2026-12-22 (US-099.4, US-099.5; DEC-141; SPK-49), with no change of size.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-92 | Rename, restart, remove, restore via the contract; delete permanently and restore from the trash (DEC-114): one fixed `familiar-exec` script plans, re-plans and moves the session's files into `<config dir>/trash/familiar-<UTC>/` with `manifest.json`, and moves them back from a manifest read as untrusted input (size cap, schema, every path inside the session's original locations) | Corpus argv cases equal VSC's; on the fake host a delete then restore leaves the session's files byte-identical; a grown plan or a new job aborts with the reason (TN); a manifest with `..`, an absolute path outside the session or 10,001 items is refused (TP); restore over an existing id is refused | U, I | M | US-093, US-097, US-098, US-142, US-149 |
| TE-93 | Move to folder (`/cd`), refuse when owned elsewhere, wait ≤ 20 s | Moved session lists under the new cwd; chat path follows | I | M | US-099 |
| TE-94 | Archive, groups and filter in phone-local state (shared schema) | Schema validates; `EXPLAIN QUERY PLAN` passes | U | S | US-094, US-095, US-096 |

### E-25 Multi-host overview and computer import (M2, order 5, 2.5 – 7.5 d)
Goal: one "needs you" list across computers, and faster computer setup. Aspects: PM-25, UX-04, UX-08 B, UX-17, AR-06,
SEC-55. SR: SR-43. Stories: US-002, US-008, US-100, US-101.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-95 | Connection pool: one connection per host; keep-alive only for hosts with watched sessions | NFR-R4 holds with 2 hosts, 1 watched | D | M | P |
| TE-96 | Merged list, "Not connected" section, per-host filter | Host label on every row, card and notification | U, E | M | US-100 |
| TE-135 | ssh_config import through the system picker; several addresses per computer sharing one pinned host key | Fixture `ssh_config` creates the expected profiles | U, I | M | US-002, US-008 |

### E-38 Permission-mode switch (M2, order 6, 0.5 – 1.5 d)
Goal: change permission mode from the composer, offering exactly the modes the session allows (DEC-72, DEC-73). Aspects: SEC-23, UX-45. SR: SR-18 (confirmation part; its bypass clause is superseded by DEC-73).
Stories: US-102.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-97 | Mechanism chosen by SPK-28, which also reports each session's `permissionModes`; the menu lists exactly those modes, including `bypassPermissions` when the session allows it (DEC-73, superseding the former "never offered"); `acceptEdits`, `auto` and `bypassPermissions` need one confirmation and no biometric; if SPK-28 picks a hook route, a recorded decision narrows SR-13 first (DEC-39) | Hook `permission_mode` confirms ≤ 2 s, 10/10; a session without bypass never lists it (TN), one with it lists it (TP); no keystroke reaches a dialog | I | M | US-102 |

### E-39 Chat, composer and explorer extras (M2, order 7, 11.25 – 27 d)
Goal: the M2 conveniences that complete the "VS Code for prompting" map. Aspects: UX-41, UX-44, UX-45 (model),
UX-25, UX-66, RD-29. Stories: US-025, US-032, US-033, US-048, US-069, US-070, US-139 (quote, fork and rewind,
DEC-87; SPK-41), US-143 and US-144 (setup, usage and status in the command menu, DEC-89; SPK-42), US-150 (setup controls, DEC-108; SPK-46; its settings-file edit needs E-20), US-146
(response copy, bookmark, time and export, DEC-92, DEC-109), and from the owner feedback of 2026-12-22 US-151 (side question, DEC-142; SPK-48), US-152 (add folder, DEC-140; SPK-49) and US-153 (code theme picker, DEC-139). US-032 is the command menu (DEC-89, DEC-94) built on the command registry TE-173; the setup controls of DEC-108 ride on TE-174 after SPK-46. TE-176 (guarded PTY driver) and TE-177 (host read helper) are platform work from the real-CLI spikes (DEC-127, DEC-128) that E-42 reuses.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-136 | `/` command picker and `/model` chip inserting text only | Output is plain text in the PTY stream | U | S | US-032, US-033 |
| TE-66 | Filename quick-open via `git ls-files`/`rg --files` probe, timeout, ≤ 1,000 results | Cancel closes the channel; 0 orphan processes | I | S | US-069 |
| TE-137 | Archive listing (zip, tar, gz) with entry-name sanitising and bomb caps (moved from TE-112) | Zip-slip and bomb fixtures refused | U | M | US-070 |
| TE-173 | Command registry (DEC-107): sections, the session's slash commands, icons from TE-165, enabled state from the capability set; one registry for `/`, `/` typed at the start, Ctrl/Cmd+K in the message box and the composer ⋮ | Every entry point lists the same entries; a missing capability disables its row with a reason (TN); no registry entry sends a prompt (S check) | U, C | M | US-032 |
| TE-174 | Setup reader and writer (DEC-108, DEC-129..DEC-131, DEC-134, DEC-135): reads from files, `claude plugin list --json`, `claude mcp get/list`, init fields, the helper TE-177 and the warm session; controls: MCP enable/disable/reconnect through `/mcp` (state in the CLI's `~/.claude.json`, fallback `disabledMcpjsonServers`), plugin `--scope local`, output style ("this project (local)"; `--settings` for phone-started sessions), sandbox `sandbox.enabled` in the project's local settings, shown only when a capability probe finds bubblewrap, socat and an AppArmor profile that allows them (else hidden), settings-file edit through E-20; no per-hook switch, no MCP tool count, no Workflows switch; secret-shaped values never fetched | On the fake host each control changes exactly the expected entry and the reverse action restores it (for MCP the reverse `/mcp enable`, since the TE-28 backup does not cover `~/.claude.json`); hooks show no switch and Familiar's row shows the lock (TN); no permission-rule write path exists (S); TE-11 records no credential path; the warm session ends ≤ 5 min after the last read with 0 leftover (TE-132); `/mcp enable` through the warm session is tested here (an assumption in SPK-46); a host without bubblewrap, socat or the AppArmor allowance shows no sandbox switch (TN) and one with them shows it (TP) | U, I, S | M | US-143, US-150 |
| TE-179 | Side-question route (DEC-142, DEC-229; replaces typing `/btw` into the session): `claude -p --resume <id> --fork-session --no-session-persistence --permission-mode dontAsk --settings <tool block> --output-format json` in the session's folder, the question on its input; the tool block is an ask rule for every tool and a `PreToolUse` hook that blocks every call; kept in memory only (`ui.btw.<session>`), one question in flight per session, no upper bound on its length (owner rule of 2026-12-22), a time limit, its own process group, no start in a folder the CLI does not trust | After 20 questions on the fake host the session transcript is byte-identical and no file is new (TN); 0 of 5 tools run with allow rules and an allowing hook (S), once on each known-good CLI version, because the CLI drops a settings value it cannot read without a word; text that starts with `/btw ` is never typed into the conversation or queued, a message that is only "btw" is sent normally (TN, TP); an empty question refused, a 200,000-character question accepted; a second question while one is open is refused as busy; the question is in no process list; 0 processes left | U, I, S | S | US-151 |
| TE-180 | Add-folder route (DEC-140, after SPK-49): `/add-dir <absolute path>` typed into the live session; the "Add directory to workspace" prompt answered "Yes, for this session" by label through TE-176, never the remembering option; the folder list read back from the transcript's folder records | On the fake host the user, project and local settings files are byte-identical before and after (TN); a shifted option order still picks the session-only option (TP); a screen with a permission or question dialog gets no key (TN); the root and an already added folder are refused; 0 leftover processes; `secure-code-review` | U, I, S | M | US-152 |
| TE-181 | Code theme data and gate (DEC-139, DEC-85): 16 families and 40 variants reduced to the `code` token roles; "follow app light and dark" picks a family's first variant of the app's mode; a contrast rule lifts a role below 4.5:1 on the theme's background and records the change; a licence record per family (`license-compliance`, MIT, BSD or Apache-2.0 only) and NOTICE entries | All 40 variants reach 4.5:1 on every role in both app modes (TP); a seeded 4.4:1 role fails the build (TN); a seeded family with a non-allowed licence fails CI (TN); a single-mode family keeps its mode when following the app | U, S | M | US-153 |
| TE-176 | Guarded PTY driver core and conversation flows (DEC-127): a screen model of the CLI's modal menus, option choice by label only, version gate against a known-good set built from recorded screens, refusal while a permission or question dialog shows, degrade to hidden; flows for rewind (conversation, code, both), fork from an older message and edit and resend; the file-changes pane the CLI opens at 110 columns or more is cut away before any screen is matched, and a border that is not on every row means no key (DEC-235) | Recorded-screen tests from the SPK-41 runs: every flow picks the right option 20/20; a shifted option order still picks by label (TP); a screen with a permission dialog or an unknown version ⇒ no key sent (TN); 0 leftover processes; `secure-code-review` | U, I, S | L | P |
| TE-177 | Host read helper `familiar-read` (DEC-128), part of the hook bundle and the drift check: user-scope settings through a key allowlist; transcript reads with an attachment allowlist that keeps original offsets; size caps and a timeout; the phone parser repeats the allowlist | Canary `env`, `apiKeyHelper` and token-shaped values: 0 hits in the output (TP and TN with a plain value); a canary `instructions` and `prompt_snapshot` attachment never leaves the host; offsets after filtering equal the original file's; a changed helper blocks signatures (drift); `secure-code-review` | U, I, S | L | P |

### E-27 Public Android distribution (M3, order 1, 4.5 – 11.5 d + wall-clock wait)
Goal: strangers can install and keep updating the app. Aspects: DI-01, DI-02, DI-11, DI-15, DI-16, DI-23, DI-29,
DI-30, LC-01..LC-04, LC-06, PM-46, PM-50, QA-32, QA-36. Stories: US-107 … US-110, US-212, US-213.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-98 | Developer verification: package + signing cert registered (owner action at deferred item OB-10; SPK-32) | Status `Registered`; sideloaded install with the advanced flow off succeeds | D | S | P |
| TE-99 | Beta package `com.vibeskoding.familiar.beta` (DEC-38): own signing key, own manifest, installs side by side | Stable never receives beta manifests; both apps coexist | U, I | M | US-107 |
| TE-100 | Key-rotation rehearsals: APK v3.1 lineage (method from SPK-30) and manifest key {current → next} drill; Obtainium compatibility | Both drills pass on a throwaway package | D | M | P |
| TE-101 | Install guide (SPK-31 dialogs) and redacted bug-report prefill | Guide matches recorded dialogs | S | M | US-108, US-110 |
| TE-209 | Redactor in `shared`: the classes of familiar-vscode in Kotlin with the same order, text forms and union of redactions; the phone patterns (keys, fingerprints, paths, push tokens, pairing secrets) as its extra class after the secret rules; then hidden texts, known names and chat lines, then hosts and users (DEC-179) | True and false positives and negatives per class, the fail-before cases of the security review of 2026-12-23; 200,000 hostile characters linear, under 1 s per text form, off the main thread | U | L | US-212 |
| TE-210 | The shared report vectors vendored with a pinned sha256 and a drift test, run by the Kotlin redactor and fingerprint | Every redact, keep and fingerprint vector passes (a difference only where the phone also hides a host, listed by name) | U | S | US-212 |
| TE-211 | Issue layout, fingerprint and link builder (6,000 characters, clipboard and file fallback, one fixed host and path), the issue form `.github/ISSUE_TEMPLATE/bug_report.yml` of this repository (added with the prototype, 2026-12-23) and its `feature:` labels | Form field ids equal the sections and its features the feature list (test); limit - 1, limit, limit + 1; no other host can be built | U | M | US-108 |
| TE-212 | Diagnostics writer through "Save a copy", Photo Picker, blackout editor and PNG re-encoding | No EXIF or marker bytes in the output; boxed pixels are black; the original is unchanged | U, I | M | US-213 |

### E-28 Compliance and OSS governance (M3, order 2, 1.5 – 3.5 d)
Goal: the public release meets its licence, trademark, privacy and disclosure duties. Aspects: LC-17..LC-25,
LC-28..LC-33, LC-36, LC-37, LC-40..LC-43, PM-51, PM-55, PM-57. Counsel gates (no agent is counsel), all answered
before the first public APK (M3) through the engagement at M1 acceptance (deferred item OB-07): L-01, L-02, **L-03**,
L-06, L-09, plus L-05 and L-07. Counsel gate list (DEC-45): the start of US-118, US-119, US-121, E-32 and E-35 waits
for L-03.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-102 | NOTICE and licence screen from the dependency report | Every shipped dependency appears with its licence | S | S | P |
| TE-103 | Brand guard over ids, icons and resources; "works with" copy per LC-29/LC-30 ("Visual Studio Code" spelled out where LC-30 requires) | CI check passes | S | S | P |
| TE-104 | SECURITY.md, CODE_OF_CONDUCT, contribution terms per deferred item OB-17 (DCO recommended), privacy notice page, EAR record (LC-37); counsel answers recorded | Files present; counsel answers dated before publishing | S | M | P |
| TE-138 | Clean-room route record (LC-32) checked at every release: record current, no reference code opened, R4 rules unchanged | Release checklist item fails when the record is older than the release | S | S | P |
| TE-153 | DCO check, if the owner confirms DCO at deferred item OB-17: `Signed-off-by` check by a pinned GitHub action before the first external PR; CONTRIBUTING explains it | A PR commit without sign-off fails the check | S | S | P |

### E-26 Accessibility and internationalisation audit (M3, order 3, 1 – 3 d)
Goal: WCAG 2.2 AA on non-terminal screens; English and Indonesian. Aspects: QA-22, QA-26, UX-77, UX-78, UX-83,
RD-40, PM-49, PM-54. Stories: US-105, US-106. Accessibility basics are in the DoD from M1.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-105 | String externalisation audit + Indonesian locale | 0 hard-coded UI strings; pseudo-locale clips nothing | S, U | M | US-105 |
| TE-106 | Accessibility audit (TalkBack, 200 % font, 48 dp, contrast) | `accessibility-review` findings closed | E | M | US-106 |

### E-29 Host OS expansion (M3, order 4, 2 – 4.5 d)
Goal: macOS verified; Windows supported if SPK-33 passes. Aspects: AR-16, QA-05, DI-33, PM-40. Stories: US-111,
US-112.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-107 | macOS: state-dir fallback, `shasum -a 256`, BSD tool differences | M1 demo passes on a Mac host (only if the owner widens the scope; DEC-31) | I, D | M | US-111 |
| TE-108 | Windows: PowerShell hook twin, quoting, ConPTY, path encoding | M1 demo passes on a Windows host | I, D | L | US-112 |

### E-30 Target SDK 37 and local-network permission (M3, order 5, 0.25 – 0.5 d)
Aspects: AR-10, DI-05, LC-16, QA-18. Stories: US-113.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-109 | `ACCESS_LOCAL_NETWORK` rationale and denial handling per profile (SPK-34) | Denied: LAN profile shows the fix; Tailscale works if SPK-34 says so | E | M | US-113 |

### E-31 Extra previews (M3, order 6, 3.25 – 9.5 d)
Goal: PDF, media, notebooks and zoomable images, all decoded in the E-14 isolated decoder (TE-140, a dependency, not a
TE here), and Mermaid diagrams drawn by a bundled renderer in its own isolated view (TE-182; proposed, waiting for SPK-52 and the owner's risk call OB-22). Aspects: RD-17, RD-22, RD-26, RD-27, RD-30, SEC-28. SR: SR-45 (from E-14), SR-24, SR-22 (kept: the HTML preview stays JavaScript-free). Stories: US-114 … US-117, US-154, US-202, US-203 (US-202 and US-203, drawn blocks and math, use the drawing view of TE-182; DEC-171, DEC-172).

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-110 | PDF via `PdfRenderer` inside TE-140 (≤ 3 pages of bitmaps), 100 MB cap with confirm | 500-page PDF within NFR-R1 | D | M | US-114 |
| TE-111 | Media over SFTP (SPK-35) | Start ≤ 3 s LAN; seek ≤ 2 s | D | M | US-115 |
| TE-112 | Notebook view (read-only; outputs text and PNG through TE-140) | No HTML or JS output rendered | U | S | US-116 |
| TE-182 | Mermaid diagram view (DEC-143, after SPK-52 and OB-22): the renderer bundled in the app and loaded once, run only in its own isolated view with strict security, SVG labels, no network, no bridge and no navigation, never in the HTML preview's WebView; a tap first by the rule of US-154.3 (small and plain draws, everything else asks), no refusal for size; the renderer refuses YAML aliases (the edit of the prototype's `tools/mermaid-no-alias.js`, and the build fails when it does not fit); **the view runs in a process of its own that the app can kill**: Cancel and a time budget end that process, never the app (DEC-191: the only hard time bound, since a drawing cannot be interrupted); one draw at a time; the view is released within 30 s after the last diagram | A hostile corpus (script in a label, HTML labels, `click` callbacks, remote images, `javascript:` links) against a LAN canary: 0 requests, 0 scripts executed, 0 intents, 0 navigations (S); each limit is drawn and one more asks first (limit ± 1); an ordinary diagram of every measured kind draws unasked; a kind that is not measured asks; a source that does not finish (20 gantt tasks to the year 9999) is killed at the budget and shows its source while the app keeps its frame budget; 25 YAML aliases of aliases fail at once; an unparsable source gives Source with a one-line error and no preview (TN); 0 leftover processes and the view's memory returns to its idle value 30 s after the last diagram; the APK delta is reported against NFR-R7; `secure-code-review` | U, I, S | M | US-154 |

### E-24 Prompt attachments (M3, order 7, 0.5 – 1.5 d)
Aspects: AR-46, PM-30. Stories: US-103.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-113 | Upload to `~/.cache/familiar/uploads/<sessionId>/<utc-ts>-<sanitised>` (0700/0600), GC 7 d / 200 MB, insert `@<abs path>` | Name-sanitiser fuzz; GC removes only expired files | U, I | M | US-103 |

### E-37 Full-text transcript search (M3, order 8, 1.5 – 3 d)
Aspects: UX-50, PM-21, AR-31. Stories: US-104.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-114 | Host search via `rg --json` → `git grep` → `grep -rIn`, timeout, 1,000 results, 2 MiB cap | Cancel closes the channel; 0 orphan processes; results match VSC corpus cases | I | M | US-104 |

### E-34 iOS port (M4, placeholder 25 – 45 d, not summed)
Goal: the same host and chat on iPhone via App Store/TestFlight (DEC-20). Aspects: AR-42, DI-45..DI-47, LC-39, RD-39,
PM-47. Story: US-124 (epic-level). Placeholder TEs, sized when M3 ends (exception to §2: no bottom-up size until the
iOS spike runs):

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-141 | SwiftUI shell over the KMP framework | Builds on CI; host list renders | E | not sized (E-34/E-35 spike; tech lead) | — |
| TE-142 | iOS SSH adapter (Citadel/SwiftNIO SSH, by `dependency-evaluation`) | Same I suite as TE-12 passes | I | not sized (E-34/E-35 spike; tech lead) | — |
| TE-143 | Keychain / Secure Enclave approval key; host `allowed_signers` accepts it | Signatures verify with `ssh-keygen -Y verify` | I | not sized (E-34/E-35 spike; tech lead) | — |
| TE-144 | App Store / TestFlight pipeline on macOS runners; export-compliance answers | TestFlight build installs | S | not sized (E-34/E-35 spike; tech lead) | — |

### E-32 Share-to-Familiar and saved prompts (Later, 0.5 – 1 d)
Aspects: PM-31, PM-32. Stories: US-120, US-121. Gated by DEC-45 and counsel L-03: shared or saved text only fills the
composer; a person sends it.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-115 | Share-target activity that never acts without confirmation (SR-37 allowlist updated) | Shared text opens a draft; never auto-sends | E | S | US-120 |
| TE-116 | Saved prompts stored locally, inserted as text | No scheduling or auto-send path exists (S) | U, S | S | US-121 |

### E-33 Familiar VS Code interop (Later, 3 – 6 d, cross-repo)
Aspects: AR-35, PM-24, UX-32 C. Stories: US-122, US-123.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-117 | Host `~/.config/familiar/state.json` (per-entry `updatedAt`, tombstones, last-writer-wins, VSC `lock.js` design) | A group made on the phone appears in VS Code and back | I | L | US-122 |
| TE-118 | Panel hand-off request handled by Familiar VS Code | The panel session moves to the background on request | I | L | US-123 |

### E-35 Second agent adapter (Later, placeholder 6 – 10 d, not summed)
Aspects: AR-50. Gated by DEC-45 and counsel L-03 (the target CLI's terms). Placeholder TEs:

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-145 | Spike on the target CLI's documented surface (no JSON session list for Codex CLI) | Recorded capability set | — | not sized (E-34/E-35 spike; tech lead) | — |
| TE-146 | Adapter module implementing `AgentHost` with `jsonSessionList = false` paths | List, chat and terminal work; no id names an agent | I | not sized (E-34/E-35 spike; tech lead) | — |

### E-42 Agents, context and workflow visibility (M2, order 9, 2 – 6 d)
Goal: the context window, single-agent control and workflow runs from the phone, each behind the spike that proves the
user's `claude` exposes it (DEC-90, DEC-97, DEC-98). Aspects: AR-05, AR-26, UX-37. Stories: US-145 (context ring and
compaction; SPK-43), US-147 (stop an agent, its transcript, background tasks; SPK-44), US-148 (workflow run view;
SPK-45). A failed spike moves its story to Later and leaves Open in Terminal as the route. TE-172 is the technical slice of US-145 and US-148; TE-178 (guarded stop flows) is platform work.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-178 | Guarded stop flows on the TE-176 driver (DEC-127): stop one agent (agents panel keys), stop one shell task (`/tasks`), stop a workflow run (`/workflows`); the focus row is read from the screen before `x` is sent; never the stop-all chord | Recorded-screen tests from the SPK-44 and SPK-45 runs, also with the turn still running (SPK-44 stopped only after the turn ended): the right row stops 20/20 and the others keep running; a focus on the main row ⇒ no `x` sent (TN: the stray-key case SPK-44 hit); 0 leftover processes; `secure-code-review` | U, I, S | M | P |
| TE-172 | Workflow registry and context state (DEC-106): runs with phases and their agents grouped under the run; used, limit and threshold tokens with the compaction FSM (queue blocked while Compacting); fed by the SPK-43 and SPK-45 sources | Fixtures of the `workflow` and `context` demo scenarios; an agent of a run is never a top-level row (TN); 79, 80, 94 and 95 % thresholds; a send during Compacting is held, then sent once; no phone-side compact-before-send (DEC-135, TN); the auto-compact window shown is the one in effect with its source (US-229.1); an unknown run-record layout ⇒ the call renders as a plain group and Stop is hidden (DEC-132) | U, I | M | US-145, US-148 |

### E-36 Adaptive layouts: supporting panes, fold postures, keyboard and mouse extras (M2, order 8, 4.5 – 13.5 d)
Goal: owner requirement 8 beyond M1: supporting panes, postures and keyboard/mouse extras, built on TE-154 and
TE-156..TE-158 and verified by TE-155 (every UI epic from M1 already meets the common adaptive criteria in
`05-stories.md`, and the Sessions sidebar list-detail ships in M1, E-07). Aspects: UX-06, UX-80, PM-58, LS-07, LS-08, LS-11,
LS-12, LS-16, LS-23, LS-26, LS-29, LS-30, LS-31. Stories: US-125 (project, computer and file detail beside the Sessions sidebar; LS-31 compact menus and sheets, DEC-76), US-126, US-130 … US-133, US-137 (terminal beside chat), US-138 (drag and drop).

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-147 | Support pane opened by the app-bar Terminal and Files toggles (DEC-71): beside the chat only when the chat keeps 400 dp and the pane its minimum (Files 320 dp, Terminal 560 dp), otherwise in place of the chat; file preview or editor (LS-07), terminal (LS-08); tabletop posture (transcript above; composer docked below the fold with session activity under it; LS-11, DEC-83), book posture (LS-12); library vs hand-built per SPK-39 | TE-155 goldens at all widths and postures; no pane straddles a hinge | C, E | M | US-130, US-133, US-137 |
| TE-175 | Tabletop linked viewports for screens without a dock (DEC-112, after SPK-47): one scroll state drives an upper and a lower viewport split at the fold | TE-155 tabletop goldens of Explorer, Settings, Computers and a viewer show content in both halves with no row lost or repeated at the fold; TalkBack reads each row once in order | C, E | M | P |
| TE-148 | Keyboard shortcuts list (Ctrl+/ and Meta+/ via `onProvideKeyboardShortcuts`; LS-23), mouse extras (Ctrl+wheel zoom), in-app drag of a file into the composer as `@path` (LS-29); shortcuts never approve (LS-24) | Each shortcut and pointer action works on the tablet profile; the shortcut list shows no approve action | E, S | S | US-126, US-138 |

### E-44 Parity with Familiar for Visual Studio Code 2.0 (M2, order 10, 29.25 – 77 d)
Goal: one mental model across both products (principle P7): the gaps between this plan and the extension's 2.0 chat panel
that the parity diff of 2026-12-22 marked adopt or adapt (G-01..G-18, G-10 unused). Built after E-36 and E-42 because it
extends their stories. Aspects: UX-31, UX-32, UX-37, UX-39, UX-40, UX-41, UX-45, UX-50, UX-52. Stories: US-155 … US-194, US-196 … US-198, US-199, US-200, US-201, US-204, US-205 … US-209, US-214 … US-227, US-229 … US-231 (US-227 and US-229 … US-231 come from the parity audit of 2026-12-25, DEC-220..DEC-239; US-226 is parity batch C of 2026-12-24, DEC-190..DEC-193; US-214..US-225 are parity batches B4 and B6, composer, history, menu, states and sync, DEC-182..DEC-188; US-205..US-209 are parity batch B5, agents and approvals, DEC-174..DEC-177; US-198..US-201 and US-204 are parity batch B3, reading replies, DEC-168..DEC-173; US-196 and US-197 are parity batch B2, DEC-166, DEC-167; US-194 is parity batch B1, DEC-164; US-188..US-193 are parity batch B of 2026-12-22, sweep 3, DEC-159..DEC-162; US-183..US-187 are parity batch A, DEC-155..DEC-158; US-177..US-182, the decision digest, are an owner request of 2026-12-22 made first in familiar-vscode, DEC-152..DEC-154; US-174, the composer's `!` shell mode, US-175, detach with `/exit`, and US-176, the floating header and composer, are owner requirements of 2026-12-22 that the
extension adopted first; it is not one of the parity diff's G-items).
The size classes are the product designer's and are not yet verified by the tech lead (IS-06). Three items depend on something
outside the epic: US-159 waits for SPK-50 (multi-attach, DEC-147) and uses SPK-53 (who holds a session, shared with
familiar-vscode); US-164 is unblocked, since SPK-51 (the prompt-cache clock, shared with familiar-vscode) passed on
2026-12-22 (DEC-146; TE-184, TE-186); and, through E-39, US-160 and US-170 need the guarded driver (TE-176, DEC-127;
US-170 also needs its screens recorded first, TE-185).

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-183 | Attach arbitration (DEC-147, after SPK-50): holder classification (terminal attach, Familiar 2.0 panel, the other vendor's chat panel, stale after a 10 min heartbeat, PP-24); the shared draft is kept and a "typed elsewhere" notice shows, and Ctrl+U is sent before a paste only when the last user record has no reply and no interrupt marker (PP-25; SPK-50 records both this variant and Ctrl+U before every paste); no continue prompt for a session the Familiar 2.0 panel holds | On the fake host with 3 attached clients 20 rotating sends each land once with 0 forks; a draft typed at another client is never wiped (TN); Ctrl+U then paste gives the exact text when the last user record has no reply and no interrupt marker (TP); the other vendor's panel and, with SPK-50 failed, the Familiar panel stay read-only (TN); a stale holder asks before Continue here; 0 leftover processes | U, I | M | US-159 |
| TE-184 | Prompt-cache clock reader (DEC-146, SPK-51 passed): one backward scan of the transcript tail from the end, widened until a qualifying record is found (O(n) time, O(1) space); the TTL per record from the `cache_creation` split, `ceil` minutes, the states hidden, warm, cooling (20 %) and cold; hidden after `compact_boundary`; the working display is the layer of TE-192 (DEC-156); subagent files never read; "now" is the computer's clock through an offset measured once per connection over the open SSH channel (midpoint of the round trip) | The shared corpus passes (TE-186); a phone clock 5 min ahead or behind gives the same minutes; a record 30 s in the future clamps to elapsed 0; no subagent file is opened (TN) | U | S | US-164 |
| TE-186 | `cacheClock` area of the conformance corpus and its Kotlin port (DEC-146, IS-05): the 28 shared cases of familiar-vscode's cache spike are taken into `conformance/` as a pinned, hash-checked copy (the way DP-05 describes for other shared files) and the Kotlin reader of TE-184 passes them in node and Kotlin; (IS-05 is closed: no busy mapping is needed, DEC-156) | 28 of 28 cases in node and in Kotlin; a seeded wrong TTL, a missing compaction rule and a changed `ceil` each fail; the hash of the copy is checked | U, I | S | US-164 |
| TE-187 | Shell-command route (DEC-149, after the record shape of familiar-vscode, CLI 2.1.348): the command is typed into the live session as `!` plus the text through the raw-text path of TE-179 (one paste, the same sanitiser, never a stray key); the pair of user records is read back with a whole-content strict parse (`<bash-input>`; `<bash-stdout>` then `<bash-stderr>`, both always present; no size cap, the owner rule of 2026-12-22), with escapes and bidi controls made visible; no exit status is read or shown; a command is not sent to a session that is read-only, offline or waiting on a card, and a queued one is sent only after the turn ends; the queued record (`queue-operation`) stays unread until IS-09 records it | Fake-host fixtures: the recorded pair, empty stdout and stderr, look-alike messages (mid-string, unclosed, repeated), a bidi override, an ANSI escape, a 1 MiB output; the 30 s idle run sends 0 commands (CAC-HUMAN) | U, I | S | US-174 |
| TE-188 | Kotlin shared digest core (DEC-152, DEC-154): `DigestSchema` (validate, the unsafe class and the id pattern), `DigestFence` (a CommonMark-style fence scanner over assistant text, or the renderer's tokenizer if SPK-54 says it agrees), `DigestText` (the **only** builder of sent strings: `answerText`, `undoText`, `quoteForComposer`, the review rule) and `DigestIndex` (revisions, answer detection by a trie of open ids, supersede, the Seen overlay, rows newest first); no Android or JVM imports; the unsafe class works on UTF-16 code units (tag characters are surrogate pairs; a lone surrogate is rejected), trimming uses the JavaScript whitespace set spelled out (not `isWhitespace`), the id match is a full match (a trailing line feed fails), JSON depth is counted on the text (256); parse O(block), index O(items), lookup O(min(prompt, longest open id)) | 153 of 153 corpus cases of TE-189 in node and Kotlin; every public function has unit tests with the edge cases (empty, limit ± 1, Unicode, RTL, emoji, 1 MiB labels); `secure-code-review` on `DigestText` | U, S | M | US-177 |
| TE-189 | Corpus area `digest` (DEC-154): three suites `digestBlock`, `digestParse`, `digestRows` in `conformance/cases/`, the `FORMAT.md` section (event and row vocabulary, the UTF-16 string rule, what is not in the corpus), the node reference model, the `manifest.js` entries and the Kotlin runner; an adapter `CONFORMANCE_ADAPTER=vsc` loads familiar-vscode's real functions; the cases are byte-compatible with their `schema.json` (67), `parse.json` (43) and `vectors.json` (43) and are pinned with the commit and `corpusSha256` | 153 of 153 in node with the reference model and with the vsc adapter; a mutant that skips the unsafe check, the duplicate rule or the supersede rule fails at least one case each | U, I | M | US-177 |
| TE-190 | Digest UI state tests: every row and sheet state (content, empty, waiting on a card, offline, read-only, working and queued, stale, sending, failed, undo requested, seen, superseded, unsafe option, unreadable block) at compact, medium and expanded widths, portrait and landscape, folded and unfolded, with a hardware keyboard and a mouse; the chip's overflow order; the "N new" bar keeps every row in place; focus moves to the next waiting item after a send and into the box after a draft; TalkBack names and custom actions | Each state renders and keeps its focus, with no content across a hinge and no target under 48 dp | U, I | M | US-180 |
| TE-191 | Send-path property and fake-host tests: every string handed to the send path is `{id}: {label}` or `undo #{n}` built only by `DigestText` (fuzz labels with the unsafe class, 1 MiB labels); a stale tap sends nothing; a double tap sends one; a queued tap keeps its revision; a digest tap is never held in the offline outbox; bypass mode and the review rule route to the composer; no leftover process on the fake host after every test and after a forced disconnect | 0 strings outside the two forms in 10,000 fuzz runs; 0 prompts from a stale or refused tap; 0 leftover processes | U, I | M | US-178 |
| TE-192 | `workingClock` (DEC-156): the working-turn layer above `cacheClock` (state in, display out) in `shared` and in the corpus as a new function with the 8 boundary cases of familiar-vscode (working with a known 1 h TTL and a reply 2 h old; unknown TTL; a 90-minute turn on a 1 h TTL; the turn ends and counts from the last real reply; a failed or stopped turn; between turns; no record; working with no timestamp yet); error replies never count; the shared `cacheClock` function and its 76 cases stay unchanged. The corpus part is another agent's work | The 8 cases pass in node and in Kotlin; a seeded count from the last record of any kind, from the turn's start or from the app's notice each fail; the 76 existing cases still pass | U | S | US-164 |
| TE-193 | Approvals watch state reader (DEC-157): the hook state of the session's computer from the host read (installed and current, outdated, missing, declined, not read yet), refreshed on connection and after US-013 installs; no polling | A fake host with each state gives the right sentence; before the first read the state is "not checked yet" and no dot shows; a change after an install updates the row without a reopen (TN: no poll while backgrounded) | U, I | S | US-183 |
| TE-194 | Session edit counter for the header pill and the Changes view (DEC-155): one scan of the transcript for Edit, MultiEdit and Write calls, per file, with added and removed lines per call, errored calls left out, an incremental update per new record; the diff body is rebuilt from the calls (DEC-148 typography) | A fixture of 3 Write, 4 Edit and 1 failed call gives the expected counts; a folder that is not a repository still counts (TN); 100,000 records scan in O(n) once and O(1) per new record | U | M | US-155 |
| TE-195 | Queue actions through the guarded driver (DEC-158): Send now writes the text and Enter into the live session without an interrupt; Take back withdraws the CLI's own queued copy and reports when it cannot confirm it; both refuse offline, read-only and while a card waits | On the fake host: Send now sends only the text and Enter (0 stray keys); Take back removes the queued copy or leaves the row with the reason; 0 leftover processes (TN: a refused action sends nothing) | U, I | S | US-184 |
| TE-196 | `transcriptView` area of the conformance corpus, built 2026-12-23 (DEC-189; FORMAT.md "Transcript view" is the contract, familiar-vscode maps it since 2026-12-23; a blank reply draws nothing since 2026-12-24; hidden-tag extraction of a tool result is not in it): the draw rule of US-188 and US-189 as one shared function: record in, "draw", "skip" or "unsupported" out (the first block of an assistant record decides, a meta image-source record is skipped), the injected-text cleaning (task notification, slash command, local-command output, reminder cut) and the hidden-tag extraction of a tool result; both products take it as a pinned, hash-checked copy (the way TE-186 does) and the Kotlin reader passes the same cases | The prototype rule (`Fam.lib.system.transcriptAllow`) is the oracle: a corpus of at least 60 cases (every skipped type, a sidechain, unreadable records one row each, the six known first blocks and an unknown one, a failure row, each injected form, an unclosed tag, a false-positive prompt that names a tag, empty and null input) passes in node and Kotlin with 0 differences; one pass over 100,000 records in O(n) time and O(1) extra space per record | U | M | US-188, US-189 |
| TE-197 | Image tokens on send and in the transcript (DEC-160): at send the tokens are renumbered from 1 and one trailing `@path` (or `@"path with space"`) line per picture is appended (US-103.1); the bubble's tiles come from the one user record (image blocks first, else the trailing lines), the bubble drops those lines and the pasted-content wrapper, and a meta `[Image: source: ...]` record is not drawn; thumbnails decoded in tiles at 56 dp; a missing file hides its tile. How the CLI records an image mention is not verified (IS-12), so the record is read on the real CLI under OB-18 rules before the tile code | On the fake host: a sent message carries only the path (0 stray text), the tile appears from the record, a deleted upload hides it (TN), 12 images including 24 MiB send and show; a 100 MP image decodes with PSS within NFR-R1; 0 leftover processes | U, I | M | US-190 |
| TE-198 | Job follow reader (DEC-161): from `claude agents --json` and the session listing, the job keeps its id when `/clear` gives it a new session id or `/cd` lists it under a new folder; the screen state, draft and queue are keyed by the job; the change is applied once at the next successful read after a gap | A fake host that clears and moves a session: the screen keeps its place, shows one row per change, a second read of the same state adds nothing; offline then reconnect applies once (TN: no row while offline); a session with no job (saved) is never followed | U, I | M | US-191 |
| TE-199 | Pre-session gate and page classifier (DEC-162): the host read of the session's pane (read-only, never a key) is matched against a closed list of the four gates (workspace trust, first run, custom API key, sign-in) and, for an interactive page, its text lines; an unrecognised screen stays the plain needs-terminal card (US-039); the lines are plain text, never HTML | Recorded screens of each gate on the real CLI (OB-18 rules) classify 20 of 20; an unknown dialog is never named for a step (TN false positive); a page line with markup or bidi characters stays inert; 0 keys sent by the classifier; `secure-code-review` | U, I, S | M | US-192 |
| TE-200 | Branch reader (DEC-159): the branch name from the host's git read of the session's folder with the status read (`git rev-parse --abbrev-ref HEAD`, no extra process per refresh), "" for a detached head or a folder that is not a repository | A fixture of a branch, a detached head, no repository and a missing git gives the branch or "" (TN: never "HEAD", never "null"); one read per refresh | U | S | US-193 |
| TE-201 | Held queue and delivery matching (DEC-164): the queue is a persisted list per session, released by one state machine (blocked: working, card, starting, compacting, offline, read-only) that sends the head once per unblock; a transcript record is matched to held and mid-turn messages, also when one record joins several; a task notification matches nothing | A truth table of every blocker (none lets a message out); 20 release runs with a cut at 3 points give 0 duplicates; a joined record of 3 marks 3 and sends 0 again; a notification record marks 0 (TN) | U, I | M | US-194 |
| TE-203 | Git and pull-request reader (DEC-166): branch and linked-worktree name from the host's git read of the session's folder; the pull request from `gh pr view --json number,url,state,isDraft,reviewDecision` with a timeout, its own process group, a per folder and branch cache with a size cap, run only for a folder the user trusts (a repository's configuration can name commands `gh` runs); every failure reads as none | A fake host with a worktree, seven pull-request answers, a hung and a missing `gh` and a malformed answer: the right status or none within the timeout, 0 leftover processes, 0 calls for an untrusted folder (TN); `secure-code-review` | U, I, S | M | US-196 |
| TE-204 | Reading rules in `shared` (DEC-168..DEC-172): format detection of a fence, the path scan, math delimiters, CSV and TSV rows, SGR colour runs and the numeric-column rule as pure functions, with familiar-vscode's `renderDetect` cases pinned in the conformance corpus | Corpus green in both runners; true and false cases for paths, money against math and numbers against dates; a 1 MiB input parses in linear time, and 200 KB hostile inputs (brackets after an address, unclosed marks, long space runs, wide headers) finish within 2 s; a 64 KB hostile reply draws its first and each further page within 200 ms on the reference desktop, and what formulas produce (cells, elements, macro tokens; one budget per drawing) is counted while they are typeset, never guessed from the source | U | M | US-199, US-201, US-203, US-204 |
| TE-205 | Prompt recogniser and key gate in `shared` (DEC-174): the closed table of recorded screens per CLI version, the match against the one unresolved call, the fingerprint, the second read and the one key through the gateway of TE-176; familiar-vscode's `dialog-signatures.js` behaviour as the reference for the permission, plan and question screens. Required (DEC-174 10-18): the rendered grid only with attributes, cursor row and visibility; `waitingFor` kind equal to the recognised kind; instance id in the fingerprint; strong biometric showing label and option number; signed answer (Keystore key per use) compared by the gateway with its second read in the writing step; no Retry on unknown delivery; trust folder equal to the session folder; an MCP server's command resolved only from the session's own project-scoped definitions (project id and scope in the fingerprint, "use" only for exactly one, a same-named server elsewhere with another command flagged; a `.mcp.json` with duplicate keys at any level rejected, command unknown; warnings in the fingerprint and read again before the write) | U: every kind with its near misses (version, footer, option, order, casing, wrapped and injected subject, quoted dialog, other call) recognised 0 times; 200,000-character rows linear. I (fake TUI oracle): 0 keys for every negative case, exactly 1 for a confirmed tap; a change between tap and write sends 0; 0 keys for scrollback or raw-byte input, another `waitingFor` kind, another instance, a device-credential result, a signature over other fields, another folder, unknown delivery | U, I, S | M | E-44 (P) |
| TE-206 | Feedback message and explain text builders in `shared` (DEC-176, DEC-177): the same strings as familiar-vscode, pinned as corpus cases | U: the shared cases, hidden characters removed from comments, empty input gives an empty message | U | S | E-44 (P) |
| TE-213 | Chat history index in the shared code (DEC-188): messages and reply text of one session, built from the end of the transcript, folded for case and accents, queried in slices and paged; the behaviour of familiar-vscode `chat-index` and `chat-fold` pinned as corpus cases | U: the shared cases; 10,000 messages answered in pages; a run of combining marks stays linear | U, I | M | US-214, US-215 |
| TE-214 | Writer of a closed list of user settings (DEC-185, DEC-225, RK-37): `promptCacheTtl` (`5m`, `1h`), `modelSettings.<model>.autoCompactWindow` (`auto` or a whole number from 100,000 to 1,000,000,000, a model name of a closed form) and `disableAgentView` (`false` only); allow-listed keys and values, bounded read, compare before an atomic rename, a copy kept | U, I (fake host): every other key unchanged; a concurrent change, a link, a huge and a malformed file are refused with no write; security review GO | U, I, S | M | US-219 |
| TE-215 | Reply lines from the terminal screen (DEC-187), as SPK-59 records them: a read-only attach per open chat, ended with it; per line, replaced by the transcript record; the CLI's file-changes pane is cut away first (DEC-235) | U: fake TUI screens; I: 0 keys sent, 0 processes left after the chat closes | U, I | M | US-222 |
| TE-216 | Background-sessions state (DEC-223) as pure functions in `shared` with the CLI's texts in the adapter: the reason from the refusal, the file that decides (managed, local, project, user; the first with a boolean wins; an `env` block counts), one state for the computer and one for each folder. Reads are bounded; a project file only in a folder the CLI trusts; a link is followed only inside the home and the settings folder | U: the recorded texts of 2.1.138 and 2.1.357, every layer order, a string "true" and a comment in the file are no setting; S: a linked `.claude` folder and a link loop read nothing; I: no extra command for each poll | U, I, S | S | US-228 |
| TE-185 | Send-to-background flow on the TE-176 driver (DEC-127, extended by DEC-144; no spike has run this flow, so the screens are recorded on the real CLI under OB-18 rules before any code and the control stays hidden until they exist): the focused row read from the screen before any key; the option picked by label; version gate; refusal while a permission or question dialog shows | Recorded-screen tests: the right row goes to the background 20 of 20 and the others keep running; a focus on the main row sends no key (TN); 0 leftover processes; `secure-code-review` | U, I, S | M | US-170 |

### E-40 Faster approvals (Later, 0.5 – 1.5 d)
Aspects: SEC-14 B, SEC-16 B, UX-58 B. Stories: US-118. Gates: DEC-45, counsel L-03 and the UX R-01 usability pass before any code. US-119 moved to E-09 (M1) by the
owner's DEC-198; TE-149 below is retired, its checks are those of US-119.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-149 | Session-scoped rule emission under the approval key with a host byte check (only after the SR-13 decision) | Rule destination is `session` only; user settings never change | I | M | US-119 |

### E-41 Pairing extras: QR pairing and key import (Later, 1 – 3 d)
Aspects: UX-08 C, SEC-04 B, SEC-09 B. Stories: US-127, US-128. Gate: security review of SR-01/SR-02 for imported keys.

| TE | Item | Pass/fail check | Levels | Size | Counted in |
|---|---|---|---|---|---|
| TE-150 | QR pairing payload with the host fingerprint | Fingerprint in QR equals `ssh-keygen -lf`; tampered QR refused | U | S | US-127 |
| TE-151 | Imported key wrapped by a Keystore key, never exportable, with a warning | Export attempt fails; warning shown | U | S | US-128 |

Retired or unused TE IDs: TE-61 (merged into TE-45); TE-139 (not allocated). TE count: 214 (TE-01 … TE-216; TE-166..TE-175 added at prototype acceptance, DEC-113; TE-176..TE-178 from the real-CLI spikes, DEC-127, DEC-128; TE-179..TE-201 on 2026-12-22 from the owner feedback batch, the parity diff, the shell-mode requirement, the decision-digest request, parity batch A, parity batch B and parity batch B1, TE-202 and TE-203 on 2026-12-23 from parity batch B2, all counted inside their stories).

## 6. Overhead (not in the sizes above)

| Item | Estimate | Basis |
|---|---|---|
| Review by another role per task (`code-change-review`; `secure-code-review` for security-sensitive code) | inside the measured T (accepted units include their review); not added | Working agreement; `familiar-mobile/CLAUDE.md` §4 |
| Owner acceptance demo per milestone | 0.25 d × 4 (M0-M3; M4 is not dated), added as calendar days (§2.1) | `03-milestones.md` demo tests |
| Release gate per release (device gate, security, update path) | 0.5 d per release (M1-M3), added as calendar days (§2.1) | `quality.md` §2 exit criteria |
| Device soaks (60 min screen off, 2 h battery runs, 3-day field test UX R-12) | about 1 d of owner attention in M1, added as calendar days (§2.1) | QA-17, UX R-12 |
| Developer verification wait | up to 7 calendar days (SPK-32), added as 5 working days in M3 (§2.1) | DI-11 |
| Counsel turnaround: L-01, L-02, L-03, L-06, L-09, L-05, L-07, engaged at M1 acceptance, answered before M3 | calendar time, unknown | `compliance.md` §3; deferred item OB-07 |
| Usability tests UX R-01..R-13 | 0.5 d each where run | `ux.md` §4 |

## 7. Definition of Ready, Definition of Done, and the engineering-standards gates

**Ready** (`quality.md` §6.1, QA-33): goal, scope in/out, dependencies done (all earlier in the build order),
aspect and SR IDs, pass/fail checks or Given/When/Then criteria covering boundaries, errors, offline, permissions,
accessibility, Unicode and TP/TN/FP/FN where something validates or authorises; spike results recorded; fixtures and
instruments it needs exist in E-02 (harness, corpora, demo kit); for D-level checks, the reference device is available.

**Done** (`quality.md` §6.2 applies unchanged, plus the rows below). A bug sub-task is done only when its new test
was recorded failing before the fix and passing after it. A TE is done when its pass/fail check has a
recorded verdict (command and output) and every gate below that applies is green.

| Standard (`familiar-mobile/CLAUDE.md`) | Rule | Enforcing gate |
|---|---|---|
| §1 Reusable | Layers point inward; `shared` has no Android/JVM imports | TE-01 compiler, TE-02 architecture test |
| §1 | Stateless Compose with state hoisting; tokens, no hard-coded styling | TE-05 lint rule; review checklist item "state hoisted" |
| §1 | Search before writing; duplication extracted | Duplication detector in TE-119 (threshold 0 new duplicates over 50 tokens); review checklist |
| §2 Patterns | MVVM/UDF, ports and adapters, Repository, FSMs, Strategy registry, Flow, constructor injection, typed errors | TE-121 skeleton + architecture test; reviewer names the pattern in `code-change-review` |
| §3 Tested | Unit tests for every public function of `shared`, domain, data | TE-123 coverage gate (line ≥ 85 %, branch ≥ 75 %; security-critical ≥ 95 % / 90 %) |
| §3 | Fake-host integration; UI tests for every screen state; E2E on a real device for demo flows | TE-07, TE-128, TE-79/TE-133; DoD row "tests run once at the end of the epic" |
| §3 | Edge cases and TP/TN/FP/FN | Ready check; `test-case-design` review per story |
| §3 | Bug fix starts with a failing test | DoD rule above §7's table: a bug sub-task is done only when its new test was recorded failing before the fix and passing after |
| §3 | Deterministic tests | TE-128 (no sleeps, injected clocks/dispatchers), TE-131 flake nightly |
| §4 No bad logic | Warnings as errors; zero static findings or reviewed suppression | TE-119 |
| §4 | No `!!`, casts, `GlobalScope`, main-thread blocking, magic numbers, dead code, flag arguments; exhaustive `when` | TE-119 custom rules; TE-120 StrictMode; compiler (TE-121) |
| §4 | Untrusted input validated and size-capped | TE-50, TE-33, TE-62, TE-75 negative suites; TE-129 fuzz corpora |
| §4 | Another role reviews every diff; security code gets `secure-code-review` | DoD row "Other role reviewed the diff" |
| §5 No bad schema | Library by `dependency-evaluation`; `schema-design`; `database-engineer` review; 3NF; keys; constraints; WAL; no secrets | TE-06 |
| §5 | Every query indexed; no unbounded queries; transactions; tested migrations | TE-124 (`EXPLAIN QUERY PLAN`, migration from previous version) |
| §6 No zombies (phone) | Structured scopes; `use {}`; FGS stops when unneeded; listeners unregistered; leak detection | TE-120 leak detection in debug; TE-12 channel-close check; TE-58 |
| §6 (host) | Timeout + own process group per remote command; ended on channel close; hooks within budget | TE-20 wrapper; TE-24 (NFR-H1); TE-132 zero-leftover assertion after every test and forced disconnect |
| §7 Optimized | Budgets are gates on a real device | TE-81 + TE-133 (02 §12 is the only budget table) |
| §7 | Complexity stated; nothing quadratic on unbounded input; streaming; capped caches | Review checklist item "complexity stated"; TE-35, TE-45, TE-63 paging checks |
| §7 | Shrinking, baseline profiles, stable Compose state, keyed lazy lists | TE-01 release config; TE-79 baseline profile; Compose compiler stability report in TE-119 |
| §7 | Dependency record with ≥ 2 candidates; licence allow list | TE-122 |
| §8 Every screen size | Adaptive layouts at every width and height class; postures; state kept across resize, fold and process death; no orientation lock or letterboxing; keyboard and mouse; no shortcut approves | TE-154 (scaffold, lint, breakpoints), TE-156 (hinge), TE-157 (continuity), TE-158 (keyboard and pointer), TE-155 (the screenshot matrix of §5 E-02: 304 goldens at M1, 384 at M2, shared width set; continuity scripts; widest-layout NFR-R10), TE-10 foldable and tablet profiles; DoD row: every UI story passes the common adaptive criteria |
