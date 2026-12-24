# Familiar for Mobile: milestones

- Owner: `plan-tl` (tech lead; dates computed by `tools/sizes.py`, story placement from `plan-pm`). Revision: 2026-12-22, round 9 (owner feedback batch and parity with Familiar for Visual Studio Code 2.0, DEC-138..DEC-197; round 8: real-CLI spike results applied, DEC-120..DEC-137). Status: plan. This file replaces `03-mvp.md`.
- The HTML prototype is **done** (GitHub PR #2, branch `prototype/v1`; DEC-100). It is the UX source of truth for every
  screen below; no milestone schedules prototype work. Where a SPEC milestone tag differs from this file, this file wins.
- Epic IDs come from `04-epics.md` (plan-tl); story IDs from `05-stories.md`; DEC and OB IDs from
  `07-decisions.md`; spike IDs (SPK-nn) from `06-spikes-raid.md`; NFR IDs from `02-architecture.md` §12.
- Dates are proposals with ranges. The engineering manager owns delivery dates; the owner chooses through OB-01.

## 1. Structure and the MVP alias

The plan is structured by milestones. Each milestone is a cumulative outcome the owner can see working, with its own
scope, demo test, exit criteria and date range. Anything after M4 is **Later**.

**MVP** is an alias of **M2**: the first milestone at which all eight owner requirements are met (`01-product.md` §10).
The term is defined only here and in the `01-product.md` glossary; everywhere else the plan uses M0-M4 and Later.

```mermaid
flowchart LR
  M0[M0 foundation and spikes] --> M1[M1 daily driver]
  M1 --> M2[M2 work on files]
  M2 --> M3[M3 public Android beta]
  M3 --> M4[M4 iOS]
  M4 --> L[Later]
```

| Milestone | Outcome | Epics (build order in `04-epics.md`) | Stories |
|---|---|---|---|
| M0 | Foundation and spikes: the risky parts are proven; the harness and gates exist | E-01, E-02, E-19 + M0 gate spikes | TE only |
| M1 | Owner daily driver: watch, unblock and instruct sessions from the phone; preview files; self-update | E-43, E-03, E-04, E-15, E-05, E-06, E-11, E-07, E-10, E-08, E-09, E-12, E-13, E-14, E-17, E-16, E-18 | 83 |
| M2 (alias MVP) | Work on files and large screens: edit, HTML, CSV, changes, organisation, several computers, adaptive panes and fold postures, and parity with Familiar for Visual Studio Code 2.0 | E-20, E-21, E-22, E-23, E-25, E-36, E-38, E-39, E-42, E-44 | 113 |
| M3 | Public Android beta | E-24, E-26, E-27, E-28, E-29, E-30, E-31, E-37 | 20 |
| M4 | iOS | E-34 | 1 (epic-level) |
| Later | After M4, unordered until scheduled | E-32, E-33, E-35, E-40, E-41 | 8 |

Large-screen rule (owner requirement 8; `aspects/ux-large-screens.md` §7):
- M1: every screen adapts to the window size class (CAC-ADAPTIVE: Tier 3 baseline, width caps, hinge avoidance,
  keyboard and mouse basics) and follows the size rules in both densities, Normal and Compact (CAC-COMPACT, P13, US-240), built from one measured token set and one set of
  primitives (E-43; DEC-101..DEC-103), with every sheet, dialog and picker inside one screen half under a hinge (DEC-102). From 840 dp the Sessions list is a permanent sidebar
  beside the session; below 840 dp the list is the home screen and opens as a modal drawer inside a session (US-134;
  DEC-63, DEC-69). A pending card is always visible (US-135). State survives fold, unfold, resize and process death
  (US-136). Hardware Enter sends (DEC-64).
- M2 (E-36): list-detail on every list screen, a support pane at 70/30 for Files, Terminal and the editor beside the
  chat when both fit (DEC-71), tabletop and book postures with both halves used (DEC-83), including screens without a
  dock as two linked viewports (DEC-112; until then their lower half stays empty, a documented state), app shortcuts, hover,
  right-click and zoom, and in-app drag and drop.
- Later: multi-instance, a resizable divider, custom cursors and scrollbars, cross-app drag and drop, the desktop default
  size, cover screens.

## 2. Dates (forecast ranges)

The owner sets the committed milestone dates at M0 exit (plan-tl, `07-decisions.md`). Until then these are forecasts.

Rule (reproducible with `python3 -I docs/plan/tools/sizes.py`, by plan-tl):
- Cumulative ideal days per milestone come from `04-epics.md` §2. An epic's size is the sum of its story sizes plus its P
  TEs. Spike boxes are added per milestone.
- T is the throughput in ideal days per working day. Label order is always slow / mid / fast, T ascending.
- **T is an assumption until M0 exit: slow 1.0 / mid 1.25 / fast 1.5.** It is a conventional pace for one owner
  directing agents and is not measured.
- Working-day index = ceil(cumulative ideal days ÷ T + calendar adds). Day 1 = 2026-12-22. Working days run Monday to
  Friday, with 2026-12-25 and 2027-01-01 off. The slow T with the high size gives the slow date; the mid T with the mid
  size gives the forecast; the fast T with the low size gives the fast date.
- Calendar adds are owner attention outside the sizes (`04-epics.md` §6), as cumulative working days: M0 0.25, M1 2.0,
  M2 2.75, M3 8.5. They are made of:
  - acceptance demos, 0.25 per milestone;
  - release gates, 0.5 per release;
  - device soaks, 1.0 in M1;
  - the developer-verification wait, 5 working days in M3.
  Counsel turnaround is not dated.
- **Anchor as a sanity bound only.** The owner plus agents shipped `familiar-vscode` 0.1.0 → 0.1.4 on 2026-12-19 in a
  16 h span with commits in 9 distinct clock hours (git log, checked 2026-12-21). It is one sample, on a known stack and
  without device or security work, so it is not converted to T (`04-epics.md` §2). Holding M1 on 2027-01-29 needs
  T ≈ 6.9.
- **Risk:** 2027 Indonesian public holidays and collective leave are not counted. They can add about 1-2 weeks after
  February. Owner: plan-pm. Check against the published 2027 government holiday decree by M0 exit, then add the days
  as calendar adds.

| Milestone | Cumulative ideal days (low / mid / high) | Fast date | **Forecast** | Slow date | Earlier proposal |
|---|---|---|---|---|---|
| M0 | 27.5 / 41.05 / 53.75 | 2027-01-19 | **2027-02-09** | 2027-03-09 | 2027-01-08 |
| M1 | 106.5 / 171.65 / 234.5 | 2027-04-05 | **2027-07-07** | 2027-11-19 | 2027-01-29 |
| M2 (alias MVP) | 173.75 / 287.35 / 396.5 | 2027-06-08 | **2027-11-15** | 2028-07-05 | 2027-02-26 |
| M3 | 192.25 / 317.3 / 437.5 | 2027-07-02 | **2027-12-27** | 2028-09-07 | 2027-03-26 |
| M4 | E-34 top-down only | not dated | not dated (after DEC-20, DEC-62, OB-11) | — | — |

Round 7 (2026-12-21, prototype acceptance) moved the forecasts: M0 unchanged (2027-02-09), M1 2027-06-25 → 2027-07-02
(+5 working days), M2 2027-08-23 → 2027-09-02 (+8), M3 2027-09-23 → 2027-10-06 (+9). The causes are E-43 (M1, mid
6.9 d), US-149 and US-150 (M2, mid 2.0 d), TE-175 (M2, mid 1.0 d) and SPK-46 and SPK-47 (M2, 1.0 d). Round 8 (2026-12-21, real-CLI spikes) added TE-176 (L) and TE-177 (L) to E-39 and TE-178 (M) to E-42 (M2, mid 5.5 d): M2 2027-09-02 → 2027-09-09, M3 2027-10-06 → 2027-10-12; M0 and M1 unchanged. Round 9 (2026-12-22, owner feedback batch and the parity diff) added 23 stories and 5 spikes and grew US-140 from S to M: US-151..US-153 and E-44 (US-155..US-173) in M2 (mid 13.6 d, plus SPK-48..SPK-51, 1.75 d), US-154 in M3 (mid 1.0 d, plus SPK-52, 0.5 d) and 0.6 d in M1. M1 2027-07-02 → 2027-07-05 (+1 working day), M2 2027-09-09 → 2027-09-28 (+13), M3 2027-10-12 → 2027-11-01 (+14); M0 unchanged. Round 9 also added US-174 (the `!` shell mode, M2, M, mid 1.0 d; DEC-149): M2 stays 2027-09-28, M3 2027-11-01 → 2027-11-02 (+1 working day). Round 9 also added US-175 (detach with `/exit`, M2, S, mid 0.4 d; DEC-150, the owner rule of no artificial limits, which changes no other size): M2 2027-09-28 → 2027-09-29, M3 2027-11-02 → 2027-11-03 (+1 working day each). Round 9 also added US-176 (the floating header and composer, M2, M, mid 1.0 d; DEC-151, the owner requirement of 2026-12-22): the M2 and M3 forecasts stay 2027-09-29 and 2027-11-03, the slow dates move 2 working days. Round 9 also added the decision digest (US-177..US-182, M2: M, L, S, M, M, S, mid 6.05 d; SPK-54 and SPK-55, 0.5 d; DEC-152..DEC-154, the owner request of 2026-12-22 made first in familiar-vscode): M2 2027-09-29 → 2027-10-07 and M3 2027-11-03 → 2027-11-11 (+6 working days each), the slow dates +9. Round 9 also added parity batch A (US-183..US-187, M2: S, M, S, S, S, mid 2.6 d; DEC-155..DEC-158; no new spike): M2 2027-10-07 → 2027-10-11 and M3 2027-11-11 → 2027-11-15 (+2 working days each), the slow dates +3. Round 9 also added parity batch B (US-188..US-193, M2: M, S, M, M, M, S, mid 4.8 d; DEC-159..DEC-162; no new spike, TE-196 is a proposal that is not built): M2 2027-10-11 → 2027-10-15 (+4 working days) and M3 2027-11-15 → 2027-11-19 (+3), the slow dates +7 and +8 working days. The sizes of the 43 stories are provisional until the tech lead verifies them (`06-spikes-raid.md` IS-06). Parity batch B2 (2026-12-23) added US-195 in E-06 (M1, M, mid 1.0 d; DEC-165), US-196 (M2, M, mid 1.0 d; DEC-166) and US-197 (M2, S, mid 0.4 d; DEC-167): M1 2027-07-05 → 2027-07-06 (+1 working day), M2 2027-10-15 → 2027-10-19 and M3 2027-11-19 → 2027-11-23 (+2 working days each). Parity batch B3, reading replies (2026-12-23), added US-198..US-201 and US-204 with TE-204 in E-44 (M2, mid 4.2 d) and US-202 and US-203 in E-31 (M3, mid 2.0 d; DEC-168..DEC-173): M2 2027-10-19 → 2027-10-25 (+4 working days) and M3 2027-11-23 → 2027-11-30 (+5); M0 and M1 unchanged.

**Re-baseline at M0 exit** (method in `04-epics.md` §2.1, agreed with plan-tl):
1. Measure T_M0 = the mid sizes of the accepted M0 units ÷ the working days elapsed in M0. The units come from the
   accepted-unit log `docs/plan/accepted-units.csv` (TE-163). The range rule is in 04 §2.1; with fewer than 3 weekly
   values, T_M0 is reported as one value, and the assumed slow/fast T stays as the range.
2. Apply it to M1 with the M1 composition correction stated in 04 §2.1, until it is re-measured.
3. Re-measure at the "first dogfood build" checkpoint (after E-03..E-09).
4. Then dates = ceil(remaining cumulative ÷ T + calendar adds). The assumed T is retired.

**The owner sets the committed dates at M0 exit (OB-01).** No date in this section is a commitment. The scope and timing
choice is the owner's (OB-01, deferred to M0 exit):
- **A** Keep the scope, plan with the forecast column, and commit dates at M0 exit with the measured T.
- **B** A thin M1 (E-03..E-10, E-13, E-16). It fails owner requirements 3 and 5 and principle P2 at M1.
- **C** Keep M1 on 2027-01-29 (wd 27). That needs T ≈ 6.9 (171.65 ÷ (27 − 2)). Not credible.

**Recommendation: A**, plus the "first dogfood build" checkpoint when E-03..E-09 pass. Daily use then starts early, and T
gets its second measurement there.

## 3. Exit criteria common to every milestone

| # | Criterion |
|---|---|
| X1 | Every story and epic of the milestone is accepted (`05-stories.md` §0.4, `04-epics.md` DoD) |
| X2 | Every `[release]` AC of the milestone passes on the release candidate; `[field]` ACs have started and are tracked |
| X3 | 0 open Blocker or Major defects; every Minor has an owner and a target milestone |
| X4 | NFR gates of `02-architecture.md` §12 pass on the reference phone (the owner's phone, read on M0 day 1, DEC-51) |
| X5 | The release candidate is installed on the owner's phone first (local-deploy-first rule) |
| X6 | The owner accepts the milestone demo (§4-§9), every step pass |

## 4. M0: foundation and spikes

| Part | Content |
|---|---|
| Scope in | E-01 (modules, boundary checks, agent-adapter seam), E-02 (fake host, corpora, fault injection, proxy and canary, fake update server, IME replay, clock and a11y harness, CI), E-19 (measurement scripts, benchmark build, PR size gate) and the M0 gate spikes of `06-spikes-raid.md` |
| Scope out | Any user-visible feature (M1 onwards) |
| Inputs needed before M1 starts | The phone model and Android version read on M0 day 1 (DEC-51: minSdk 33, with a preset fallback); the trust-anchor conditions of DEC-52 proven by SPK-07 (passed 2026-12-21; `claude update` and cleanup still to run on the fake host, DEC-137); the owner's go for real-CLI spike runs by hand (OB-18, given and used 2026-12-21); OB-05 (licence list); the owner's go before Familiar's hooks are installed on the owner's own account in M1 (OB-19, needed before L-03 is answered). Counsel is engaged at M1 acceptance, and L-03 is answered before M3 (DEC-45) |

**Demo test (pass/fail).** Run on the owner's workstation and the reference phone. Each step names the instrument that
observes it.

| # | Step | Observation | Pass |
|---|---|---|---|
| 0.1 | Approval round trip on a real `--bg` session (SPK-01; real CLI after the owner's go, OB-18; the 2026-12-21 run was agent-driven scripts, not by hand) | SPK-01 report with the hook log and `claude agents --json` before and after | 10 of 10 per type (approval, question, plan), all through `PermissionRequest` (DEC-120). Status 2026-12-21 (`claude` 2.1.348, `default` mode only): approval 10/10, question 10/10, plan 5 sessions (10 decisions) with 5 sessions not run; the rest and the other modes follow DEC-137 |
| 0.2 | 20 abrupt disconnects during working sessions (SPK-02; real CLI, OB-18) | Session ids from `claude agents --json` before and after | 0 lost, 0 new ids (the 2026-12-21 workstation run passed 10 of 10 cuts; the phone airplane-mode cuts run in M1, DEC-137) |
| 0.3 | Transcript write to render (SPK-10) | Host write timestamp (UTC) against the phone trace section, 30 samples | Within NFR-P7 over Tailscale on 4G |
| 0.4 | No-lease hook overhead (SPK-05) | `hyperfine`-style timing log, 100 runs | Within NFR-H1 |
| 0.5 | CI runs the fake-host E2E smoke on an emulator | CI run link | Green with 0 retries; 0 leftover processes on the fake host |
| 0.6 | Empty Compose shell footprint (SPK-16) | `dumpsys meminfo` and Macrobenchmark output | Recorded; CV 5 % or less |

Exit: X1, X3, X6, plus every M0 gate spike passed or its fallback recorded in `07-decisions.md`.

**Start list (2026-12-21).** M0 work that can start at once, on a local branch of this repository, and the work that
waits for an owner go. Pushing any branch, which every CI-based item needs, is an outward-facing action and waits for
the owner's go (project rule). "Done" is the TE's or spike's pass/fail check in `04-epics.md` or `06-spikes-raid.md`
with a recorded verdict.

| Item | Owner role | Done when | Needs first |
|---|---|---|---|
| TE-01 Gradle modules (`shared-core`, `shared-host`, `adapter-claudecode`, `androidApp`; `ui-system` follows in TE-166), TE-02 architecture test, TE-03 `AgentHost` port, TE-121 pattern skeleton | frontend-engineer (Kotlin), reviewed by tech-lead | Build passes; a `java.*` import in `shared-core` and an outward import each fail | Nothing |
| TE-05 themes and brand guard, TE-119 static gate, TE-120 debug guards, TE-165 icons | frontend-engineer | Each seeded violation fails the local build | Nothing |
| TE-06 store library choice and schema, TE-124 query-plan harness | database-engineer | Decision record and schema review recorded; seeded unindexed query fails | Nothing |
| TE-07 fake host container (3 pinned sshd images by digest, extended `fake-claude.js`, fake attach TUI), TE-08 conformance corpus, TE-132 zero-leftover check | devops-platform-engineer, qa-engineer | Each scenario runs over `ssh` locally; corpus green in node and Kotlin; a seeded orphan fails | Nothing |
| SPK-03 SSH library, SPK-04 SSHSIG with a Keystore key, SPK-11 `claude` discovery on the fake host variants, SPK-10 parser speed (emulator part), SPK-17 (16 KB alignment part) | backend-engineer, security-architect (SPK-04) | Pass/fail recorded with the updated estimate | Emulator only |
| SPK-08 Doze, SPK-16 device measurements, the reference-phone half of SPK-03 and SPK-10 | qa-engineer | Pass/fail on the owner's phone | The owner plugs the phone in once (B.1 item 1, DEC-51) |
| Done 2026-12-21: SPK-01, 02, 05, 06, 07, 12 and SPK-41..SPK-46 on the real CLI (`06-spikes-raid.md` §1.3). Left: `claude update` and cleanup (SPK-07) and the stub comparison (SPK-12) on the fake host once TE-07 exists | backend-engineer, security-architect | Rows of DEC-137 recorded | TE-07 |
| SPK-15 emulator CI, SPK-17 (iOS compile part), SPK-40 fold scripting in CI, TE-04, TE-10 | devops-platform-engineer | 20/20 CI runs as each check states | The owner's go to push the implementation branch |

## 5. M1: owner daily driver

| Part | Content |
|---|---|
| Scope in | The design system every screen is built from: the measured token set, the layout policy for size, posture and hinge, the overlay, scaffold and list primitives, and the formatters (E-43; DEC-101..DEC-105). Add a computer safely (US-001, 003-007, 009) with a host check and hook consent (US-010-016), all inside one "Set up Familiar" wizard (DEC-76). One Sessions list with Familiar states (sections Needs you, Working, Recent, Archived; group by Status or Project; Background as a filter), beside the session from 840 dp (US-017-019, 134; DEC-69). State kept across fold, resize and process death (US-136); the sticky "Needs you" bar (US-135); every screen adaptive and compact (CAC-ADAPTIVE, CAC-COMPACT). Chat from the transcript with the tool-call timeline and working line, agent rows, and the read-only agents panel with drill-down to each agent's prompt and tool calls; the composer with the mode inside the box and an always-visible live agent count; turn stepping, interrupt and end (US-020-024, 027-031, 140; DEC-78, DEC-79, DEC-87, DEC-91, DEC-95, DEC-97). Signed approval, question and plan cards, approval log and mode indicator (US-034-040, 129). Terminal fallback and folder trust (US-041-043). Project picker and switch (US-044-047). Continuing Visual Studio Code and PC sessions, read-only while open elsewhere (US-049-053). Notifications with Deny and Open, and the background connection (US-054-058). Explorer tree with git colours, and preview of any file by content (US-026, 059-068, 141; DEC-81, DEC-85). App lock and screen privacy (US-071-072). One-tap self-update (US-073-077). Settings, About, usage, diagnostics and cache (US-078-082), with a Normal and a Compact display (US-240) |
| Scope out | Everything in M2-Later; see §10 for each item with its reason and target |

**Demo test (pass/fail).** It is deterministic: no step depends on what a model writes. It runs in 3 parts:
- Part A runs on the **demo account** of the owner's workstation (Linux): a separate Unix user whose `claude` on PATH is
  the pinned fake-host stub (TE-07). The **demo kit** (TE-160, E-02) provides:
  - the scenarios named below, as event scripts;
  - the `familiar-demo` host command;
  - the seeded `demo-files/` generator, with provenance;
  - the demo-account provisioning script;
  - a second test host from the TE-07 image;
  - the hotspot capture script.
- Part B is run by hand by the owner on their normal account with the real `claude`, as the local-deploy-first
  checklist (DEC-53 b). It is never scripted, and it uses only steps whose result does not depend on model output.
  Familiar's hooks are installed on that account only after the owner's go (OB-19). The checklist also carries the
  spike parts that need the owner's own setup (DEC-137): the Visual Studio Code panel shows its dialog while the hook
  waits and 20 panel prompts add no visible delay; questions reach the phone through `PermissionRequest` in
  acceptEdits, auto, plan and bypass modes or the card is absent with the terminal route; a plan-mode session does not
  write the anchors.
- Part C is the guardrail run.

**Test update channel** (steps 1.13 and 2.9; DEC-66, TE-162):
- Release N+1 is published as a GitHub pre-release with `channel: pre` in its signed manifest.
- It is signed with the production keys, so the key ceremony (TE-152) happens before M1 exit.
- The release APK accepts it only after Settings → "Receive pre-releases" is turned on (off by default). The manifest is
  bound to the build's channel and package.
- Earlier dogfood builds use a debug-flavour manifest override and are labelled "debug build"; they are not used in
  this demo.

The reference phone is on USB to the workstation for observation only (adb over USB, no tethering). Root steps (the
hotspot and `tcpdump`) run once at setup with the owner's password prompt; nothing runs with passwordless sudo.

| # | Part, network | Fixture or trigger | Action on the phone | Observation | Pass |
|---|---|---|---|---|---|
| 1.1 | A, 4G over Tailscale | Fresh install of the release APK; demo account with password auth on | In the "Set up Familiar" wizard: add the computer, compare the fingerprint, install the key with the password | `ssh-keygen -lf` on the host against the shown fingerprint; `grep familiar@ ~/.ssh/authorized_keys` | Fingerprints equal; the line starts with `restrict,pty` |
| 1.2 | A | Stub reports the floor version (DEC-15) | Host check, then hook consent | Screen; `diff` of `settings.json` against the backup | All rows pass; the diff equals the consent-sheet diff |
| 1.3 | A | Scenario `states`: 6 sessions in waiting, working, done, failed, stopped and saved | Open the Sessions list | Screen compared with the US-017.2 table | Words, order, shapes and sections match; the waiting row is in Needs you with the yellow icon and no row tint (DEC-165) |
| 1.4 | A | Scenario `panel`: one session marked as open in a panel | Open it, then run `familiar-demo close-panel` on the host | Screen recording with the host clock in view | A one-line read-only notice in place of the composer, no banner (DEC-82); composer active within 5 s after close |
| 1.5 | A | Scenario `echo` (the stub writes each received prompt to `received.txt` and the transcript); fixture `demo-files/prompt.txt` = `héllo 👋🏽 مرحبا` | Open `prompt.txt` in Files, copy its text, paste it into the composer, send | `sha256sum demo-files/prompt.txt` against `sha256sum received.txt`; count of lines in `received.txt` | Equal hashes; exactly 1 line |
| 1.6 | A | Phone locked; at T0 the scenario `approve-rm` emits a permission request for `rm -rf build` | Wait for the notification | `adb shell dumpsys notification --noredact`: actions and `when`; stub event time | Lock-screen text has no command; actions Deny and Open only; within NFR-P5 |
| 1.7 | A | Same request | Open, unlock, read, Allow with a biometric | Stub command log (one `allow` per request id); the app's approval history (US-040) shows auth method "biometric"; screen recording shows the prompt | Exactly one `allow` for that request id; the biometric was prompted; the tool ran within NFR-P9 |
| 1.8 | A | Scenarios `question` and `plan` | Answer, then approve | Stub log; approval history (US-040) auth method per answer | Each answer arrives once; each needed a biometric |
| 1.9 | A | Scenario `untrusted` on a new folder | Start a session | Screen, stub log | Terminal opens on the trust dialog; Chat shows Working after acceptance |
| 1.10 | A | Scenario `long-work` (the stub writes 40 numbered messages, 1 per 3 s) | Airplane mode 60 s, then back | `claude agents --json` ids before and after; `adb shell uiautomator dump` of the chat after "Jump to latest", the message numbers extracted, compared with the 40 numbers in the JSONL | 0 lost, 0 new ids; the chat shows each number 1-40 exactly once, in order |
| 1.11 | A | Fixture folder `demo-files/` from the E-02 corpus generator: `notes.txt` (a PNG), `blob` (random 4 KiB, seed 7), `README.md` | Open each | Screen | Image; info and hex; rendered Markdown |
| 1.12 | B, Wi-Fi through the workstation hotspot | Real `claude`; a session started in Visual Studio Code on the workstation, then its tab closed | Open it and send `/help` | Screen; `claude agents --json` | Chat shows the session; the id is unchanged after the send |
| 1.13 | B, same hotspot | Release N+1 as a pre-release on the test update channel (above); "Receive pre-releases" turned on | Wait for the update; tap Install | Version in About; computers and keys present | Installed with at most one tap; data kept |
| 1.14 | C | `tcpdump -i <hotspot interface>` running live during steps 1.11-1.13 (step 1.11 is repeated on the hotspot first; the update in 1.13 is captured as it happens, not repeated) | — | Capture summary of destination hosts | Only the test host and the update host names in `02-architecture.md` §10 (plus DNS) |
| 1.15 | C | Steps 1.3-1.11 repeated with `dumpsys meminfo` every 60 s | — | PSS log | Below the hard cap of NFR-R1 at every sample |
| 1.16 | A, Wi-Fi | Medium Tablet emulator at 1280 × 800 dp (large width class); scenario `states` | Open the Sessions list, then a session; resize the window to 839 dp and back to 840 dp; at 839 dp swipe from the left edge | Screenshots at 1280, 840 and 839 dp | Sidebar list and session side by side at 840 dp and wider, with the row highlighted; at 839 dp the session alone, and the edge swipe opens the list as a modal drawer; back at 840 dp both, same row (US-134, DEC-69) |
| 1.17 | A, Wi-Fi | Foldable emulator (4:3 inner, TE-155 profile); scenario `approve-rm`; draft "fold test ✓" typed, chat scrolled up | Fold, unfold, rotate, enter split-screen; then with "Don't keep activities" on, fold and unfold again | Screenshots; `received.txt` and the stub log; `ss` on the host for the SSH session | Draft, cursor, scroll anchor, pending card and the "Needs you" bar kept each time; no control in the hinge; the SSH connection is the same one (or one reconnect after process death); one `allow` after Allow (US-136, US-135, LR-1 run of US-134.7) |
| 1.18 | A, Wi-Fi | Tablet emulator with a hardware keyboard and a mouse attached | Type in the composer and press Enter; Shift+Enter; Tab to the card's Allow and press Esc, then Enter | Stub log | Enter sends; Shift+Enter inserts a newline; Esc gives no answer; Enter on the focused Allow asks for the biometric (DEC-64, US-035.7) |
| 1.19 | A, Wi-Fi | Scenario `agents`: the stub writes tool-call and result pairs (Read, Edit, Bash, Grep) and 2 subagents, one done with 6 tools and one running | Open the session; expand a tool group; tap the composer's agents chip; open the running agent | Screen recording; `adb shell uiautomator dump` compared with the scenario JSONL | Consecutive tool calls form one group with a plain-words summary; the running tool stays visible; the agents chip shows 1 running and stays visible at 360 dp; the agents panel lists the main session and both subagents with status, elapsed time and current action, equal to the JSONL; the drill-down shows the agent's prompt and its tool calls; the panel offers no Stop or transcript action in M1 (US-022, US-024, US-027; DEC-78, DEC-87, DEC-97) |
| 1.20 | A, Wi-Fi | Scenario `long-work` finished (40 messages) | In the chat tap ↑ three times, then ↓; in the Sessions list scroll down, then tap the app bar title | `adb shell uiautomator dump` after each tap | Each ↑ lands on the start of the previous user turn and loads nothing; ↓ returns to the latest message; the list tap returns to the top; with a long reply scrolled, one sticky strip shows the prompt of the turn in view and the next prompt pushes it out (US-140, US-140.5; DEC-74, DEC-87, DEC-138) |
| 1.21 | A, Wi-Fi | Fixture `demo-files/repo/` with untracked, added, modified, deleted and ignored entries, a dotfile and a protected `.env` | Open Files | `git status --porcelain=v2 -z` on the host against the screen | One tree with everything shown; each entry's colour and badge equal its git status; ignored entries dimmed; folders with changes carry the dot; the git info line shows the same branch, ahead/behind and change count; `.env` shows the lock and does not open (US-059, US-141; DEC-81) |
| 1.22 | C | Screenshots of every M1 screen at 360 × 800 dp and 1280 × 800 dp, light and dark, font 100 % and 200 %, in Normal and Compact | Switch Settings › Appearance › Density | CAC-COMPACT checks on the screenshots and view tree | The switch applies at once (US-240). Every check passes (the TE-169 gates CHROME-BUDGET, NESTED-SCROLL, DUP-CONTROL, MENU-ICON and HINGE), Normal / Compact: one 60 / 48 dp app bar (48 / 40 dp at compact height), at most 60 / 48 dp of fixed chrome above the phone list and 108 / 84 dp in the sidebar (plus a 40 / 32 dp status line only while a computer is offline), one vertical scroller per pane, nothing floating except the scroll buttons and snackbars, 8 px box corners and square list rows, every menu item with an icon and every ⋮ named "More actions", every value equal to the active column of `docs/design/ui-standard.md` §3 (P13; DEC-101, DEC-240) |

Exit: X1-X6.

## 6. M2: work on files (alias MVP)

| Part | Content |
|---|---|
| Scope in | Text editing with a conflict guard (US-083-086); HTML static preview and source edit; CSV grid and cell edit; JSON and XML view (US-087-091); changes view (US-092); rename, archive as a collapsed Archived section, the Background-only filter, groups, remove with restore, restart and kill, move to folder (US-093-099); delete a session or a whole group permanently, stopping it first, and restore it from the trash (US-142, US-149; DEC-88, DEC-114); ssh_config import, several addresses, one Sessions list and notifications across computers (US-002, 008, 100, 101); permission-mode switch offering exactly the session's own modes, bypass included where the session allows it (US-102, DEC-73); quote a selection, rewind to or fork from a message (US-139, DEC-87, after SPK-41); the Command menu with a view of the computer's setup, usage and status, no login, and the setup controls the prototype shows where SPK-42 and SPK-46 prove a documented route (US-032, 143, 144, 150; DEC-89, DEC-108, DEC-118); copy, bookmark, time and export responses as text or `.md` (US-146; DEC-92, DEC-109); Edit opens at once with a toast while a session works in the project (DEC-110); context gauge and compaction (US-145, DEC-90, after SPK-43); agent Stop, agent transcript and background tasks (US-147, DEC-97, after SPK-44); workflow runs (US-148, DEC-98, after SPK-45); pickers as compact popup modals (DEC-94); images in chat, model and effort chip, pin and alias, Quick Open, archive listing (US-025, 032, 033, 048, 069, 070); adaptive layouts for large screens: list-detail on every list screen and menus by size, tabletop and book postures (dockless screens as two linked viewports, DEC-112, after SPK-47), smooth resize, app shortcuts, hover, right-click and zoom, support pane at 70/30 with Files, Terminal or the editor beside the chat when both fit, in-app drag and drop (US-125, 126, 130-133, 137, 138; DEC-71, DEC-83; owner requirement 8); from the owner feedback of 2026-12-22: the side question (US-151; DEC-142; after SPK-48), Add folder for this session only and the live `/cd` move with the session-menu entries (US-152, US-099.4, US-099.5; DEC-140, DEC-141; after SPK-49), five entry points to Bookmarks (US-146.6) and the code theme picker (US-153; DEC-139); and parity with Familiar for Visual Studio Code 2.0 (E-44, US-155-173: the diff pill and one changes view, the shared command menu, one error row, the finished-while-away dot, continuing a session open elsewhere after SPK-50, rewind choices, the context-ring threshold, one effort list, the shared approval choices, the measured prompt-cache clock (SPK-51 passed), bookmark order, small transcript states, find in session, thinking rows, the task list, send to background, the suggested-prompt chip, the mode border rule and more Details; DEC-144..DEC-147) |
| Scope out | See §10 |

**Demo test (pass/fail).** It is deterministic and has the same setup as M1: Part A on the demo account with the stub,
Part B on the owner's account. The M1 demo steps 1.1-1.12, 1.15 and 1.16-1.22 are repeated first as a regression; then
these steps run. Steps 1.13 and 1.14 are not repeated: the update path and its traffic capture are covered once in this
demo, by step 2.9 (release N+2) and by the capture in step 2.21.

| # | Part, network | Fixture or trigger | Action | Observation | Pass |
|---|---|---|---|---|---|
| 2.1 | A, 4G | `demo-files/edit.txt`: 204,800 bytes, CRLF, Windows-1252, no final newline | Change line 10 and save | `sha256sum` before and after; `diff` | Only line 10 differs; CRLF, encoding and missing final newline kept |
| 2.2 | A | Same file. At T+0 open it on the phone; at T+5 s the host script `familiar-demo write edit.txt` changes one byte, keeping size and mtime | Save at T+10 s | Screen; file bytes | Conflict sheet; with "Save as copy" both versions exist byte-exact |
| 2.3 | A | `demo-files/page.html` with a script, a remote `<img>` and a `<form>` | Open; then edit the source and preview | `tcpdump` on the hotspot (run on Wi-Fi for this step); stub canary log | Renders; 0 requests leave the phone; the script did not run |
| 2.4 | A | `demo-files/data.csv`: 1,000 rows, `;` delimiter, quoted fields | Edit row 5, column 2 to `a;b` and save | `diff` on the host | Exactly one field changed, now `"a;b"` |
| 2.5 | A | `demo-files/repo/` git repository with 3 scripted edits | Open Changes | `git diff --stat` on the host | Same files and counts; the per-file diff equals `git diff` |
| 2.6a | A | Scenario `organise` | Rename a session; move another to `demo-files/other/` | `claude agents --json` on the host (name, cwd, id) | New name; new cwd; same id |
| 2.6b | A | Same scenario | Archive one session; turn on View › Background only; switch Group to Project | The phone only (phone-local, DEC-32) | The archived row is in the collapsed Archived section at the bottom; with Background only, only background rows show; Project grouping shows one group per folder with Archived still last (DEC-69) |
| 2.7 | A | The second test host of the demo kit (TE-160), with its own demo account and scenario `approve-rm` | Add it; wait for its request | Notification log | One Sessions list with both computers; the computer chip filters to either one; the request notifies with the second computer's label |
| 2.8 | A | Scenario `modes`: session `m1` accepts default, acceptEdits, plan and auto; session `m2` also accepts bypassPermissions (as reported by the SPK-28 mechanism) | In `m1` open the mode menu, switch to Edit freely and confirm, then to Plan only. In `m2` switch to Bypass and confirm; the stub then requests a tool | Stub log of `permission_mode`; screen recording; the app's approval history (US-040) | `m1` lists exactly its 4 modes in the order default, acceptEdits, plan, auto, with no bypass; `m2` lists 5 with bypass last. Edit freely and Bypass each show exactly one confirmation naming the effect and no biometric prompt; Plan only shows none. The stub's `permission_mode` equals each confirmed mode. In bypass the mode button reads "Bypass" in the warning colour, no card appears for the tool, and no approval is recorded (US-102, US-129; DEC-73) |
| 2.9 | B, **Wi-Fi through the workstation hotspot** (the Wi-Fi-only download default applies) | Release N+2 as a pre-release on the test update channel; "Receive pre-releases" on | Wait; tap Install | About version; data kept | Installed with at most one tap |
| 2.10 | A, Wi-Fi | Medium Tablet emulator at 1280 × 800 dp (large width class); scenario `states`; `demo-files/` | Open Computers and Settings; group by Project and open a project; tap a file path in the chat; tap the Files toggle | Screenshots at 1280, 1199/1200 and 839/840 dp | List-detail on each list screen at 840 dp and wider; the project opens in main; the file opens in the support pane at 70/30 beside the chat when the chat keeps at least 400 dp, otherwise it replaces the chat (US-125, US-133; DEC-71) |
| 2.11 | A | Same emulator at 1280 dp; scenario `long-work` with a full-screen TUI fixture | Tap the Terminal toggle; resize to 1199 dp and back; collapse the sidebar (Ctrl+B) | Screenshots; host log of `window-change` requests | The terminal sits beside the chat while the chat keeps at least 400 dp and the terminal gets 560 dp, otherwise it replaces the chat; collapsing the sidebar re-evaluates; one `window-change` per settled size; the TUI is not garbled (US-137; DEC-71) |
| 2.12 | A | Foldable emulator in book and tabletop posture; scenario `approve-rm` while a tool runs | Open the session and its card half-folded | Screenshot plus the reported fold bounds | No control within the fold bounds or within 24 dp of a tabletop fold; book: sidebar on the left screen, session on the right, and the card's detail sheet inside the right half; tabletop: transcript above, and below the fold the composer docked at the top with the session's live activity filling the rest, card buttons below the fold, no empty half; then open Files and Settings in tabletop: the lower half continues the upper list with no row lost or repeated (US-130; DEC-83, DEC-102, DEC-112) |
| 2.13 | A | Tablet emulator with a hardware keyboard and a mouse | Ctrl+. while working; Ctrl+K in the Sessions list (search) and in the message box (Command menu; DEC-89, DEC-104); Esc with no overlay open while working; Ctrl+N; Ctrl+B; Ctrl+` and Ctrl+Shift+E; Shift+Tab in the composer; right-click a session row; Ctrl+wheel on a diff; drag a file from Files into the composer | Stub log; screen | Each action works; Ctrl+K acts by focus; Esc stops the turn and answers no card; Shift+Tab cycles only the session's own modes and confirms as in 2.8; the drop inserts `@path` and sends nothing; no shortcut answers a card (US-126, US-132, US-138; DEC-71, DEC-73) |
| 2.14 | A | Scenario `echo` with 3 user turns; `claude agents --json` and `sha256sum` of the session JSONL taken first | Select text in an assistant message and tap Quote; then Rewind to here on turn 2 and confirm; then Fork from here on turn 1 | Composer text; `received.txt`; `claude agents --json`; `sha256sum` of the original JSONL | Quote inserts `> ` lines plus a blank line at the caret and sends nothing; Rewind shows a confirmation with Cancel focused, runs through the guarded driver (option picked by label), shows later entries as rewound from the `parentUuid` chain and pre-fills turn 2; Fork from turn 1 (an older message) creates one new session "Fork of …" with the transcript up to turn 1, and the original session keeps its id; with an unknown CLI version both items are hidden (US-139; DEC-87, DEC-127, DEC-136) |
| 2.15 | A | Scenario `states`; one working session in a project group | Delete the working session permanently and confirm; then delete its whole group and confirm | `claude agents --json`; `pgrep` on the host for the session processes | Each session is stopped before it is deleted; deleted sessions leave the list and `claude agents --json`; sessions outside the group are unchanged; 0 leftover processes; then View › Restore deleted session… brings the first one back with its transcript byte-identical (`sha256sum` before delete and after restore) (US-142, US-149; DEC-88, DEC-114) |
| 2.16 | A | Scenario `context`: one session at 62 % and one at 96 % of its context window, token counts from the SPK-43 source | Tap the context ring in the composer; tap "Compact now" in the 62 % session; send a prompt in the 96 % session | Stub log; screen; the transcript JSONL | The ring and its popover show the same share and token counts as the stub; orange from 80 %, red from 95 %; Compact now runs one compaction and adds the "Conversation compacted" divider with before and after counts; the popover's auto-compact label equals the stub's per-model window; the send at 96 % is sent once with no phone-side compaction step, and the stub's own compaction at turn start shows as a divider (US-145; DEC-90, DEC-135) |
| 2.17 | A | Scenario `agents` with one background shell task, while the SPK-44 route is available | In the agents panel stop the running subagent and confirm; open the finished agent's transcript; open the background task and stop it | Stub log; `pgrep` on the host; the guarded driver's key log | One confirmation per stop, sent through the guarded driver with the options picked by label and never the stop-all chord (DEC-127); only that agent or task stops and the session keeps working; the transcript opens read-only; 0 leftover processes for the stopped task (US-147; DEC-97) |
| 2.18 | A | Scenario `workflow`: one running run with 2 phases and one failed agent, one finished run | Tap the workflow group in the transcript; open an agent from the current phase; Stop workflow and confirm on the running run; Copy result on the finished run | Screen; stub log; clipboard | The run shows its phases, agents, elapsed time and status equal to the scenario; agents of a run are not repeated in the agents tree; Stop workflow marks its running agents Stopped after one confirmation through the guarded driver; the copied result equals the scenario's result; with the run-record probe failing, the call shows as a plain group and Stop is absent (US-148; DEC-98, DEC-127, DEC-132) |
| 2.19 | A | Scenario `echo` with 2 finished responses | Copy a response; bookmark one and open Bookmarks; Export session | Clipboard; screen | The copied text equals the response; the bookmark is listed and opens the response; the export holds the transcript text and leaves the app only as a copy or through the system save picker (US-146; DEC-92, P10) |
| 2.20 | A | Demo account with 2 MCP servers, 1 hook, a `CLAUDE.md` and permission rules in its settings | Open the Command menu; filter "hook"; open MCP servers, Hooks, Instructions, Permission rules, Usage and Status | Screen; host `sha256sum` of the settings and instruction files before and after | The menu is a centred popup with one scroller and one-line rows; each view shows the same entries as the files and the helper (user scope through its key allowlist); MCP rows show no tool count; Hooks have no switch; Usage shows tokens used today and no plan bars; Status shows no authentication or base-URL line; viewing changes nothing (hashes unchanged) and no permission rule can be added; the Account section offers no sign-in (US-032, US-143, US-144; DEC-89, DEC-94, DEC-128, DEC-130, DEC-133, DEC-135; P4) |
| 2.21 | C | Guardrails over steps 2.1-2.20 and 2.22-2.29; `tcpdump` on the hotspot runs live during 2.3 and 2.9 (2.9 is done on the hotspot Wi-Fi) | — | Capture summary, PSS log, `claude agents --json` | Destinations as in 1.14; below the hard cap of NFR-R1 at every sample; 0 sessions lost or forked by the app (the fork made in 2.14 by the user is expected) |
| 2.22 | A | Same demo account, with the SPK-46 routes recorded as available | Disable one MCP server and enable it again; disable one plugin and enable it again; choose an output style; switch the sandbox off and on; open Hooks | Screen; `claude mcp get` and `claude plugin list --json` on the host; `diff` of the project's `.claude/settings.local.json` after each step | The sandbox switch takes one confirmation (off in the danger tone) and no biometric; each change equals the documented change (MCP state reported by `claude mcp get`, plugin by `--scope local`, style and sandbox in the project's local settings) and the reverse action restores it; the style picker says "this project (local)"; Hooks show no switch and Familiar's row shows the lock (DEC-130, DEC-131, DEC-134, DEC-135); a control whose route SPK-42 or SPK-46 did not prove is absent (US-150; DEC-108, DEC-118; RK-23) |
| 2.23 | A | Scenario `long-work` running in the project of `demo-files/` | Open `edit.txt` and tap Edit; then run `familiar-demo write edit.txt` on the host and tap Save | Screen recording; file bytes | The editor opens at once with the toast "A session is working in this project and may change this file." and no dialog; Save then shows the conflict sheet and no bytes are lost (US-083, US-085; DEC-110) |
| 2.24 | A | Scenario `echo` with the routes of SPK-48 and SPK-49 recorded as available; `claude agents --json`, `sha256sum` of the session JSONL and of the user, project and local settings files taken first | Ask a side question with `/btw which file?` typed in the composer, while a turn works; Add folder `demo-files/other/` from ⋮; then Move the idle session to `demo-files/moved/` from ⋮ | Stub log; transcript and settings hashes before and after; `claude agents --json` | The question and answer are not in the transcript (JSONL byte-identical) and the working turn is not interrupted; the added folder is session-only: the settings hashes are equal and the stub log shows the answer "Yes, for this session" and never the remembering option; the move uses the live `/cd` (no stop), the id is unchanged, and 0 leftover processes; a control whose route SPK-48 or SPK-49 did not prove is absent (US-151, US-152, US-099.4, US-099.5; DEC-140..DEC-142) |
| 2.25 | A | Scenario `states` and `echo`; a git repository with 3 scripted edits | Open the pill in the session bar and review changes; remove one bookmark and Undo it from each of the five Bookmarks entry points; pick a code theme in Settings and in the viewer; find a word in a long session | Screen; `git diff --stat` on the host; `shasum` of the transcript | The pill counts equal `git diff --stat` and refresh within 2 s of the edit event; one Changes scroller lists the 3 files; every entry point opens the same list with the right scope; the theme applies to chat code, a diff and a Markdown file at once and keeps every role at 4.5:1; Find lands on each match and reads nothing from disk (US-155, US-146.6, US-153, US-167; DEC-139, DEC-144) |
| 2.26 | A | The fake host with 3 attach clients (the phone, a terminal `claude attach` stub, a stand-in for the Familiar 2.0 panel) and a second fixture held by a forking panel stand-in; SPK-50 recorded as passed | Open the session held by the Familiar panel stand-in; send 3 prompts from the phone; type a draft at the computer client and send again from the phone; open the forking-panel session | Stub log; `claude agents --json` ids; transcript prefix; the computer client's prompt text | No read-only line for the Familiar panel; each send lands once with 0 forks and 0 new ids; the draft typed at the computer is not wiped and the "typed elsewhere" notice shows; Ctrl+U is sent only when the last user record has no reply and no interrupt marker; the forking-panel session shows "Open in Visual Studio Code. You can read it here." and stays read-only; with SPK-50 failed every holder is read-only (US-159; DEC-123, DEC-147) |
| 2.27 | A | Scenario `echo` with 3 user turns and files the stub edits; `sha256sum` of the files and of the transcript taken first | Rewind to here on turn 2 and choose each of the three choices in turn (each on a fresh copy of the session); once while a turn works; once with an unknown CLI version | Screen; file and transcript hashes; the guarded driver's key log | "Code and conversation" restores both; "Conversation only" leaves the files byte-identical; "Code only" leaves the conversation as it was; the row is disabled with "Stop the turn first" while the turn works and hidden for the unknown version; every option is picked by label and no key goes while a dialog shows (US-160; DEC-127, DEC-136) |
| 2.28 | A | Scenario `cache` from the shared `cacheClock` corpus (TE-186): records with 5-minute and 1-hour cache writes at known times, a record without cache usage, a `compact_boundary`, a failed synthetic turn and a subagent file; the injected clock; a working turn that outlasts the TTL (DEC-156); the phone's clock set 5 min ahead | Look at the composer footer of an idle session at T+0, T+4 min and T+5 min (5-minute lifetime) and at T+51 min (1-hour lifetime); open the sessions with no cache usage and with a compaction after the last reply; start a turn | Screen; the scenario's timestamps | The clock reads ceil minutes left (TTL − age), is emphasised in the last 20 % (60 s of 5 minutes, 12 min of 1 hour), shows the cold glyph named "Prompt cache: cold" at 0 and never below; it is hidden with no cache usage, after a compaction until the next reply, and with only error replies; while a turn works it shows the full lifetime, warm (DEC-156); the failed turn and the subagent file change nothing; the phone's clock offset changes nothing (US-164, US-166.2; DEC-146) |
| 2.29 | A | Scenario `agents` with a running command and a running agent; the TE-185 screens recorded on the real CLI under the OB-18 rules | Tap Send to background under the running command and confirm; repeat for the agent; once with an unknown CLI version | Stub log; `claude agents --json`; `pgrep` on the host; the guarded driver's key log | The session keeps its id and keeps working; the option is picked by label; 0 stray keys; 0 leftover processes; with an unknown CLI version, or while the screens are not recorded, the action is absent (US-170; DEC-127) |

Exit: X1-X6, and all eight owner requirements are traced to accepted stories (`05-stories.md` §Summary).

## 7. M3: public Android beta

| Part | Content |
|---|---|
| Scope in | Attachments (US-103); full-text transcript search (US-104); Indonesian and the a11y audit (US-105, 106); beta package, problem reports (US-108, US-212, US-213), single updater, guided setup (US-107-110); macOS and Windows hosts where their checks pass (US-111, 112); Android 17 local-network permission (US-113); PDF, media, notebooks, zoom (US-114-117); Mermaid diagrams (US-154, proposed: after SPK-52 and the owner's risk call OB-22); compliance and OSS governance (E-28: licences, NOTICE, privacy notice, trademark guard, clean-room route record) |
| Scope out | iOS (M4); Later items (§10) |
| Owner and external inputs | Developer verification account and package registration (deferred owner item OB-10, SPK-32); counsel answers L-01, L-02, L-03, L-05, L-06, L-07 and L-09 (OB-07) |

**Demo test (pass/fail).**

| # | Step | Observation | Pass |
|---|---|---|---|
| 3.1 | Developer verification status of both package names | Android Developer Console status | Registered |
| 3.2 | 3 external testers, each with a fresh computer that has Tailscale and Claude Code, unaided (R6) | Moderator timer; on-device timestamps | 3 of 3 reach a first prompt in 15 min or less |
| 3.3 | Device language Indonesian; run the M1 steps 1.3-1.11 | Screenshots | 0 untranslated strings; 0 clipped strings |
| 3.4 | Report a problem after a failed send, with a canary in the prompt and a host name in the note | The preview and the GitHub draft | Redacted, with no canary present; the failed send is preselected; nothing is posted until I submit |
| 3.5 | Install the beta package next to stable | Launcher; both apps' About screens | Both installed; separate data |
| 3.6 | The host OS list | README support table | Each listed OS passed its US-111 or US-112 steps |
| 3.7 | Only if OB-22 chose Mermaid in M3: `demo-files/docs/architecture.md` with a valid diagram, an invalid one, a 250-node one and a hostile one (script in a label, a remote image); `tcpdump` on the hotspot | Screen; capture summary | The valid diagram draws and Source shows its text; the invalid one shows Source with a one-line error; the 250-node one waits for "Show preview"; the hostile one executes nothing and 0 requests leave the phone (US-154; DEC-143) |

Exit: X1-X6, the counsel gates of E-28 closed, and the published privacy notice matches the app.

## 8. M4: iOS

| Part | Content |
|---|---|
| Scope in | E-34: the iOS app (App Store and TestFlight route, DEC-20) |
| Scope out | Anything iOS-specific Later |
| Owner inputs | OB-11 (Apple account). The background-notification gap is a documented limitation (DEC-62), not an owner question |

**Demo test:** on an iPhone, the M1 steps 1.1-1.11 pass against the same demo account; any step the platform cannot do
is listed with its reason (DEC-62).
Exit: X1-X6. Dates: not set until OB-11 is answered.

## 9. Later

Unscheduled until the owner orders them: E-32 (share-in, saved prompts), E-33 (state shared with Familiar for Visual
Studio Code, panel hand-off), E-35 (second agent adapter), E-40 (faster approvals), E-41 (QR pairing, key import).
E-32, E-35 and E-40 are gated on counsel L-03 and DEC-45.

## 10. Scope deferred from M1-M2, with reason and target

| Item | Aspect IDs | Reason | Target |
|---|---|---|---|
| "Allow once" from a notification | UX-58 B, SEC-14 B | A notification cannot show the full command (P9); usability test R-01; counsel L-03 | Later (E-40, US-118) |
| "Always allow" rule | UX-52, SC-25 | Conflicts with SR-13 and DEC-06 | Later (E-40, US-119), session-scoped only |
| JavaScript in HTML preview | UX-68, RD-18 b | DEC-13 (SR-22) | Not planned |
| Silent install | UX-89, DI-04, SEC-49 B | DEC-17 (SR-40); needs SR-47 and SR-48 first | Later |
| "Open with another app", share a file | RD-36 a, UX-74 | DEC-14 (P10) | Not planned |
| Editing above 256 KiB | RD-11 b | DEC-12 | Later |
| Prompt attachments | PM-30 | Not an owner requirement | M3 (E-24) |
| Full-text transcript search | UX-50, AR-31 | Needs host-side search | M3 (E-37) |
| PDF, media, notebooks, image zoom | RD-26, RD-27, RD-30, RD-22 | Platform cost; decoding isolated from M1 (DEC-55, TE-140) | M3 (E-31) |
| SVG render, Office text, SQLite, fonts, ANSI logs | RD-24, RD-28, RD-32..34 | JS engine or decoder cost | Later |
| Mermaid diagram preview (blocks show as code until then) | RD-17 | JS engine and footprint; the owner asked for it on 2026-12-22 (DEC-143) | M3 (E-31, US-154), proposed: after SPK-52 and the owner's risk call (OB-22); else Later |
| Indonesian, full a11y audit | PM-49, UX-77 | Strings externalised and a11y in the DoD from M1 | M3 (E-26) |
| macOS verified, Windows | PM-40, AR-16, DEC-31 | No test host | M3 (E-29) |
| Developer verification, public beta, bug-report prefill | PM-46, DI-11, DI-23, PM-36 | Needed only for users other than the owner | M3 (E-27) |
| QR pairing, private-key import | UX-08 C, SEC-04 B | Host-side piece; DEC-10 | Later (E-41) |
| Jump hosts, Tailscale SSH | SR-46, SEC-13 | New threat model | Later |
| Hand-off of a panel session; shared groups, aliases and archive | UX-32 C, PM-24, AR-35 | Cross-product change; DEC-32 | Later (E-33) |
| Multi-instance, desktop default window size, resizable pane divider, cover-screen and external-display layouts, custom cursors and scrollbars, drag and drop across apps (images and files in, anything out), dragging a session onto a project | LS-18, LS-19, LS-26 (M3 part), LS-29 (M3 part), LS-32, LS-34 | Tier 1 differentiation with no owner demand yet; LS §7 | Later (no epic yet) |
| Picture-in-picture | LS-33 | Not a media app | Not planned |
| Tabletop lower half for screens without a dock | LS-11 | Two linked viewports need SPK-47 first (`prototype/CONTRACT.md:293`); M1 keeps the upper-half layout, a documented state | M2 (E-36, TE-175; DEC-112) |
| A real foldable and tablet for testing | QA-37 | Spending is the owner's call; emulators and a remote device lab (QA spike S13, SPK-40) first | Deferred owner item OB-21 (`07-decisions.md` B.2): it triggers on the first M1 or M2 large-screen AC that emulators plus a free remote lab cannot verify |
| Any of US-139, US-143..US-148, or a setup control, whose gating spike (SPK-41..SPK-46) fails | — | The user's `claude` does not expose what the story needs; the phone never scrapes the TUI for it | Later; "Open in Terminal" stays the route (fallback recorded in `06-spikes-raid.md`) |
| Quiet hours, batch actions beyond the section and group menus (deleting and restoring sessions are M2: US-142, US-149) | UX-49, PM-21, UX-61 B | Rare or covered by Android | Later |
| Share-in, saved prompts | PM-31, PM-32 | Not core; counsel L-03 | Later (E-32) |
| Second agent | AR-50 | Seam only now; counsel L-03 | Later (E-35) |
| iOS | PM-47, DI-46 | Needs a store (DEC-20) | M4 (E-34) |

## 11. Story map by milestone

| Activity | M1 | M2 | M3 | Later |
|---|---|---|---|---|
| Set up | US-001, 003, 005, 010, 011, 013 | US-002 | US-110, 111, 112 | US-127, 128 |
| Connect | US-004, 006, 007, 009, 012, 014-016 | US-008, 100, 101 | US-113 | Jump hosts |
| Pick project | US-044-047 | US-048 | | Git-root discovery |
| Run a session | US-017-024, 027-031, 049-053, 140, 195 | US-025, 032, 033, 098, 102, 139, 145-148, 151, 152, 156, 157, 159-162, 164, 166-174, 177-194, 196, 197 | US-103 | US-120, 121 |
| Respond | US-034-043, 129 | US-163 | | US-118, 119 |
| Stay informed | US-054-058 | US-101 | | Quiet hours |
| Inspect work | US-026, 059-068, 141 | US-069, 070, 083-092, 153, 155 | US-114-117, 154 | Office, SQLite |
| Organise | US-019 | US-093-097, 099, 142, 149, 158, 165 | US-104 | Batch, US-122, 123 |
| Maintain app | US-071-082 | US-143, 144, 150 | US-105-109 | Silent install |
| Every screen size | CAC-ADAPTIVE and CAC-COMPACT on every UI story; US-134, 135, 136 | US-125, 126, 130-133, 137, 138 | | LS-18, 19, 32, 34 |
