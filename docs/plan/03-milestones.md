# Familiar for Mobile: milestones

- Owner: `plan-pm`. Revision: 2026-12-21, round 4. Status: plan. This file replaces `03-mvp.md`.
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
| M1 | Owner daily driver: watch, unblock and instruct sessions from the phone; preview files; self-update | E-03, E-04, E-15, E-05, E-06, E-11, E-07, E-10, E-08, E-09, E-12, E-13, E-14, E-17, E-16, E-18 | 78 |
| M2 (alias MVP) | Work on files and large screens: edit, HTML, CSV, changes, organisation, several computers, adaptive panes and fold postures | E-20, E-21, E-22, E-23, E-25, E-36, E-38, E-39 | 36 |
| M3 | Public Android beta | E-24, E-26, E-27, E-28, E-29, E-30, E-31, E-37 | 15 |
| M4 | iOS | E-34 | 1 (epic-level) |
| Later | After M4, unordered until scheduled | E-32, E-33, E-35, E-40, E-41 | 8 |

Large-screen rule (owner requirement 8; `aspects/ux-large-screens.md` §7):
- M1: every screen adapts to the window size class (CAC-ADAPTIVE: Tier 3 baseline, width caps, rail, hinge avoidance,
  keyboard and mouse basics). The Inbox and the session show side by side from 840 dp (US-134; DEC-63). A pending card
  is always visible (US-135). State survives fold, unfold, resize and process death (US-136). Hardware Enter sends
  (DEC-64).
- M2 (E-36): list-detail on every list screen, a supporting pane at 70/30, the terminal beside the chat from 1,200 dp,
  tabletop and book postures, app shortcuts, hover, right-click and zoom, and in-app drag and drop.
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
  T ≈ 6.3.
- **Risk:** 2027 Indonesian public holidays and collective leave are not counted. They can add about 1-2 weeks after
  February. Owner: plan-pm. Check against the published 2027 government holiday decree by M0 exit, then add the days
  as calendar adds.

| Milestone | Cumulative ideal days (low / mid / high) | Fast date | **Forecast** | Slow date | Earlier proposal |
|---|---|---|---|---|---|
| M0 | 27 / 40.05 / 52.25 | 2027-01-19 | **2027-02-08** | 2027-03-08 | 2027-01-08 |
| M1 | 98.25 / 157.5 / 214.5 | 2027-03-29 | **2027-06-21** | 2027-10-22 | 2027-01-29 |
| M2 (alias MVP) | 119 / 194.55 / 267.5 | 2027-04-19 | **2027-08-03** | 2028-01-06 | 2027-02-26 |
| M3 | 133 / 216.9 / 297.75 | 2027-05-10 | **2027-09-06** | 2028-02-25 | 2027-03-26 |
| M4 | E-34 top-down only | not dated | not dated (after DEC-20, DEC-62, OB-11) | — | — |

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
- **C** Keep M1 on 2027-01-29 (wd 27). That needs T ≈ 6.3 (157.5 ÷ (27 − 2)). Not credible.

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
| Inputs needed before M1 starts | The phone model and Android version read on M0 day 1 (DEC-51: minSdk 33, with a preset fallback); the trust-anchor conditions of DEC-52 proven by SPK-07; the owner's go for real-CLI spike runs by hand (OB-18); OB-05 (licence list); the owner's go before Familiar's hooks are installed on the owner's own account in M1 (OB-19, needed before L-03 is answered). Counsel is engaged at M1 acceptance, and L-03 is answered before M3 (DEC-45) |

**Demo test (pass/fail).** Run on the owner's workstation and the reference phone. Each step names the instrument that
observes it.

| # | Step | Observation | Pass |
|---|---|---|---|
| 0.1 | Approval round trip on a real `--bg` session (SPK-01; real CLI run by hand after the owner's go, OB-18) | SPK-01 report with the hook log and `claude agents --json` before and after | 10 of 10 per type (approval, question, plan) |
| 0.2 | 20 abrupt disconnects during working sessions (SPK-02; real CLI, OB-18) | Session ids from `claude agents --json` before and after | 0 lost, 0 new ids |
| 0.3 | Transcript write to render (SPK-10) | Host write timestamp (UTC) against the phone trace section, 30 samples | Within NFR-P7 over Tailscale on 4G |
| 0.4 | No-lease hook overhead (SPK-05) | `hyperfine`-style timing log, 100 runs | Within NFR-H1 |
| 0.5 | CI runs the fake-host E2E smoke on an emulator | CI run link | Green with 0 retries; 0 leftover processes on the fake host |
| 0.6 | Empty Compose shell footprint (SPK-16) | `dumpsys meminfo` and Macrobenchmark output | Recorded; CV 5 % or less |

Exit: X1, X3, X6, plus every M0 gate spike passed or its fallback recorded in `07-decisions.md`.

## 5. M1: owner daily driver

| Part | Content |
|---|---|
| Scope in | Add a computer safely (US-001, 003-007, 009) with a host check and hook consent (US-010-016). Inbox with Familiar states, and the Inbox and session side by side from 840 dp (US-017-019, 134). State kept across fold, resize and process death (US-136); the sticky "Needs you" bar (US-135); every screen adaptive (CAC-ADAPTIVE). Chat from the transcript, the composer, interrupt and end (US-020-024, 027-031). Signed approval, question and plan cards, approval log and mode indicator (US-034-040, 129). Terminal fallback and folder trust (US-041-043). Project picker and switch (US-044-047). Continuing Visual Studio Code and PC sessions, read-only while open elsewhere (US-049-053). Notifications with Deny and Open, and the background connection (US-054-058). Browse and preview any file by content (US-026, 059-068). App lock and screen privacy (US-071-072). One-tap self-update (US-073-077). Settings, About, usage, diagnostics and cache (US-078-082) |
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
  Familiar's hooks are installed on that account only after the owner's go (OB-19).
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
| 1.1 | A, 4G over Tailscale | Fresh install of the release APK; demo account with password auth on | Add the computer, compare the fingerprint, install the key with the password | `ssh-keygen -lf` on the host against the shown fingerprint; `grep familiar@ ~/.ssh/authorized_keys` | Fingerprints equal; the line starts with `restrict,pty` |
| 1.2 | A | Stub reports the floor version (DEC-15) | Host check, then hook consent | Screen; `diff` of `settings.json` against the backup | All rows pass; the diff equals the consent-sheet diff |
| 1.3 | A | Scenario `states`: 6 sessions in waiting, working, done, failed, stopped and saved | Open the Inbox | Screen compared with the US-017.2 table | Words, order and shapes match |
| 1.4 | A | Scenario `panel`: one session marked as open in a panel | Open it, then run `familiar-demo close-panel` on the host | Screen recording with the host clock in view | Read-only banner; composer active within 5 s after close |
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
| 1.16 | A, Wi-Fi | Medium Tablet emulator at 1280 × 800 dp (large width class); scenario `states` | Open the Inbox, then a session; resize the window to 839 dp and back to 840 dp | Screenshots at 1280, 840 and 839 dp | Inbox and session side by side at 840 dp and wider, with the row highlighted; at 839 dp the session alone; back at 840 dp both, same row (US-134) |
| 1.17 | A, Wi-Fi | Foldable emulator (4:3 inner, TE-155 profile); scenario `approve-rm`; draft "fold test ✓" typed, chat scrolled up | Fold, unfold, rotate, enter split-screen; then with "Don't keep activities" on, fold and unfold again | Screenshots; `received.txt` and the stub log; `ss` on the host for the SSH session | Draft, cursor, scroll anchor, pending card and the "Needs you" bar kept each time; no control in the hinge; the SSH connection is the same one (or one reconnect after process death); one `allow` after Allow (US-136, US-135, LR-1 run of US-134.7) |
| 1.18 | A, Wi-Fi | Tablet emulator with a hardware keyboard and a mouse attached | Type in the composer and press Enter; Shift+Enter; Tab to the card's Allow and press Esc, then Enter | Stub log | Enter sends; Shift+Enter inserts a newline; Esc gives no answer; Enter on the focused Allow asks for the biometric (DEC-64, US-035.7) |

Exit: X1-X6.

## 6. M2: work on files (alias MVP)

| Part | Content |
|---|---|
| Scope in | Text editing with a conflict guard (US-083-086); HTML static preview and source edit; CSV grid and cell edit; JSON and XML view (US-087-091); changes view (US-092); rename, archive, filter, groups, remove with restore, restart and kill, move to folder (US-093-099); ssh_config import, several addresses, one Inbox and notifications across computers (US-002, 008, 100, 101); permission-mode switch (US-102); images in chat, command palette, model chip, pin and alias, Quick Open, archive listing (US-025, 032, 033, 048, 069, 070); adaptive layouts for large screens: list-detail on every list screen and menus by size, tabletop and book postures, smooth resize, app shortcuts, hover, right-click and zoom, supporting pane at 70/30, terminal beside chat from 1,200 dp, in-app drag and drop (US-125, 126, 130-133, 137, 138; owner requirement 8) |
| Scope out | See §10 |

**Demo test (pass/fail).** It is deterministic and has the same setup as M1: Part A on the demo account with the stub,
Part B on the owner's account. The M1 demo steps 1.1-1.12, 1.15 and 1.16-1.18 are repeated first as a regression; then
these steps run. Steps 1.13 and 1.14 are not repeated: the update path and its traffic capture are covered once in this
demo, by step 2.9 (release N+2) and by the capture in step 2.14.

| # | Part, network | Fixture or trigger | Action | Observation | Pass |
|---|---|---|---|---|---|
| 2.1 | A, 4G | `demo-files/edit.txt`: 204,800 bytes, CRLF, Windows-1252, no final newline | Change line 10 and save | `sha256sum` before and after; `diff` | Only line 10 differs; CRLF, encoding and missing final newline kept |
| 2.2 | A | Same file. At T+0 open it on the phone; at T+5 s the host script `familiar-demo write edit.txt` changes one byte, keeping size and mtime | Save at T+10 s | Screen; file bytes | Conflict sheet; with "Save as copy" both versions exist byte-exact |
| 2.3 | A | `demo-files/page.html` with a script, a remote `<img>` and a `<form>` | Open; then edit the source and preview | `tcpdump` on the hotspot (run on Wi-Fi for this step); stub canary log | Renders; 0 requests leave the phone; the script did not run |
| 2.4 | A | `demo-files/data.csv`: 1,000 rows, `;` delimiter, quoted fields | Edit row 5, column 2 to `a;b` and save | `diff` on the host | Exactly one field changed, now `"a;b"` |
| 2.5 | A | `demo-files/repo/` git repository with 3 scripted edits | Open Changes | `git diff --stat` on the host | Same files and counts; the per-file diff equals `git diff` |
| 2.6a | A | Scenario `organise` | Rename a session; move another to `demo-files/other/` | `claude agents --json` on the host (name, cwd, id) | New name; new cwd; same id |
| 2.6b | A | Same scenario | Archive one session; filter by "Needs you" | The phone only (phone-local, DEC-32) | Archived row under Archived; the filter shows only waiting rows |
| 2.7 | A | The second test host of the demo kit (TE-160), with its own demo account and scenario `approve-rm` | Add it; wait for its request | Notification log | One Inbox with both computers; the request notifies with the second computer's label |
| 2.8 | A | Scenario `modes` | Switch to acceptEdits and confirm | Stub log of `permission_mode` | Confirmation shown; mode equals acceptEdits; bypass never offered |
| 2.9 | B, **Wi-Fi through the workstation hotspot** (the Wi-Fi-only download default applies) | Release N+2 as a pre-release on the test update channel; "Receive pre-releases" on | Wait; tap Install | About version; data kept | Installed with at most one tap |
| 2.10 | A, Wi-Fi | Medium Tablet emulator at 1280 × 800 dp (large width class); scenario `states`; `demo-files/` | Open Projects, Computers and Files; tap a file path in the chat | Screenshots at 1280, 1199/1200 and 839/840 dp | List-detail on each list screen at 840 dp and wider; the file opens as S at 70/30 beside the chat; L + D + S at 1,200 dp and wider (US-125, US-133) |
| 2.11 | A | Same emulator at 1280 dp; scenario `long-work` with a full-screen TUI fixture | Open "Terminal beside chat"; resize to 1199 dp and back | Screenshots; host log of `window-change` requests | Offered by default at 1,200 dp and wider; a toggle at 840-1199 dp; one `window-change` per settled size; the TUI is not garbled (US-137) |
| 2.12 | A | Foldable emulator in book and tabletop posture; scenario `approve-rm` | Open the card half-folded | Screenshot plus the reported fold bounds | No control within the fold bounds or within 24 dp of a tabletop fold; tabletop shows the conversation above and the composer and card buttons below (US-130) |
| 2.13 | A | Tablet emulator with a hardware keyboard and a mouse | Ctrl+. while working; Ctrl+K; Ctrl+1/2/3; right-click a session row; Ctrl+wheel on a diff; drag a file from Files into the composer | Stub log; screen | Each action works; the drop inserts `@path` and sends nothing; no shortcut answers a card (US-126, US-132, US-138) |
| 2.14 | C | Guardrails over steps 2.1-2.13; `tcpdump` on the hotspot runs live during 2.3 and 2.9 (2.9 is done on the hotspot Wi-Fi) | — | Capture summary, PSS log, `claude agents --json` | Destinations as in 1.14; below the hard cap of NFR-R1 at every sample; 0 lost or forked sessions |

Exit: X1-X6, and all eight owner requirements are traced to accepted stories (`05-stories.md` §Summary).

## 7. M3: public Android beta

| Part | Content |
|---|---|
| Scope in | Attachments (US-103); full-text transcript search (US-104); Indonesian and the a11y audit (US-105, 106); beta package, bug report, single updater, guided setup (US-107-110); macOS and Windows hosts where their checks pass (US-111, 112); Android 17 local-network permission (US-113); PDF, media, notebooks, zoom (US-114-117); compliance and OSS governance (E-28: licences, NOTICE, privacy notice, trademark guard, clean-room route record) |
| Scope out | iOS (M4); Later items (§10) |
| Owner and external inputs | Developer verification account and package registration (deferred owner item OB-10, SPK-32); counsel answers L-01, L-02, L-03, L-05, L-06, L-07 and L-09 (OB-07) |

**Demo test (pass/fail).**

| # | Step | Observation | Pass |
|---|---|---|---|
| 3.1 | Developer verification status of both package names | Android Developer Console status | Registered |
| 3.2 | 3 external testers, each with a fresh computer that has Tailscale and Claude Code, unaided (R6) | Moderator timer; on-device timestamps | 3 of 3 reach a first prompt in 15 min or less |
| 3.3 | Device language Indonesian; run the M1 steps 1.3-1.11 | Screenshots | 0 untranslated strings; 0 clipped strings |
| 3.4 | Report a bug | The GitHub draft body | Redacted, with no canary present |
| 3.5 | Install the beta package next to stable | Launcher; both apps' About screens | Both installed; separate data |
| 3.6 | The host OS list | README support table | Each listed OS passed its US-111 or US-112 steps |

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
| SVG render, Mermaid, Office text, SQLite, fonts, ANSI logs | RD-17, RD-24, RD-28, RD-32..34 | JS engine or decoder cost | Later |
| Indonesian, full a11y audit | PM-49, UX-77 | Strings externalised and a11y in the DoD from M1 | M3 (E-26) |
| macOS verified, Windows | PM-40, AR-16, DEC-31 | No test host | M3 (E-29) |
| Developer verification, public beta, bug-report prefill | PM-46, DI-11, DI-23, PM-36 | Needed only for users other than the owner | M3 (E-27) |
| QR pairing, private-key import | UX-08 C, SEC-04 B | Host-side piece; DEC-10 | Later (E-41) |
| Jump hosts, Tailscale SSH | SR-46, SEC-13 | New threat model | Later |
| Hand-off of a panel session; shared groups, aliases and archive | UX-32 C, PM-24, AR-35 | Cross-product change; DEC-32 | Later (E-33) |
| Multi-instance, desktop default window size, resizable pane divider, cover-screen and external-display layouts, custom cursors and scrollbars, drag and drop across apps (images and files in, anything out), dragging a session onto a project | LS-18, LS-19, LS-26 (M3 part), LS-29 (M3 part), LS-32, LS-34 | Tier 1 differentiation with no owner demand yet; LS §7 | Later (no epic yet) |
| Picture-in-picture | LS-33 | Not a media app | Not planned |
| A real foldable and tablet for testing | QA-37 | Spending is the owner's call; emulators and a remote device lab (QA spike S13, SPK-40) first | Deferred owner item OB-21 (`07-decisions.md` B.2): it triggers on the first M1 or M2 large-screen AC that emulators plus a free remote lab cannot verify |
| Delete to trash, batch actions, quiet hours | UX-49, PM-21, UX-61 B | Rare or covered by Android | Later |
| Share-in, saved prompts | PM-31, PM-32 | Not core; counsel L-03 | Later (E-32) |
| Second agent | AR-50 | Seam only now; counsel L-03 | Later (E-35) |
| iOS | PM-47, DI-46 | Needs a store (DEC-20) | M4 (E-34) |

## 11. Story map by milestone

| Activity | M1 | M2 | M3 | Later |
|---|---|---|---|---|
| Set up | US-001, 003, 005, 010, 011, 013 | US-002 | US-110, 111, 112 | US-127, 128 |
| Connect | US-004, 006, 007, 009, 012, 014-016 | US-008, 100, 101 | US-113 | Jump hosts |
| Pick project | US-044-047 | US-048 | | Git-root discovery |
| Run a session | US-017-024, 027-031, 049-053 | US-025, 032, 033, 098, 102 | US-103 | US-120, 121 |
| Respond | US-034-043, 129 | | | US-118, 119 |
| Stay informed | US-054-058 | US-101 | | Quiet hours |
| Inspect work | US-026, 059-068 | US-069, 070, 083-092 | US-114-117 | Mermaid, Office, SQLite |
| Organise | US-019 | US-093-097, 099 | US-104 | Trash, batch, US-122, 123 |
| Maintain app | US-071-082 | | US-105-109 | Silent install |
| Every screen size | CAC-ADAPTIVE on every UI story; US-134, 135, 136 | US-125, 126, 130-133, 137, 138 | | LS-18, 19, 32, 34 |
