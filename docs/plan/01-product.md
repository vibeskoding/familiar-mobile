# Familiar for Mobile: product definition

- Owner: `plan-pm`. Revision: 2026-12-22, round 9 (owner feedback batch and parity with Familiar for Visual Studio Code
  2.0, DEC-138..DEC-163; round 8: real-CLI spike results, DEC-120..DEC-137; prototype accepted as the
  UX source of truth, DEC-100; owner design decisions DEC-69..DEC-99 and prototype alignment DEC-100..DEC-119). Status:
  plan.
- UX source of truth: the interactive HTML prototype in `prototype/` (`SPEC.md` screens SC-01..SC-98 (SC-99, the side question, SC-100, the diagram viewer, and SC-101, the code theme picker, are on the prototype branches of 2026-12-22 that are being merged; DEC-138), `ACCEPTANCE.md`,
  `PARITY.md`, `CONTRACT.md`). It is done: built in GitHub PR #2 of `vibeskoding/familiar-mobile` and accepted by the
  owner on 2026-12-21 ("the prototype is good enough"). The plan describes what it shows; no milestone schedules
  building it.
- Inputs: the phase-1 planning context (C) and these aspect registers, written by the planning roles on 2026-12-21 and
  kept in the planning workspace, not in this repository. They are cited here by their stable IDs:

  | File | IDs |
  |---|---|
  | `product.md` | PM- |
  | `ux.md` | UX-, SC- |
  | `architecture.md` | AR- |
  | `security.md` | SEC-, SR-, AC1-AC12 |
  | `quality.md` | QA- |
  | `rendering.md` | RD- |
  | `distribution.md` | DI- |
  | `compliance.md` | LC- |
  | `ux-large-screens.md` | LS-, LR- |

  The aspect files carry their own release tags; this plan maps them to milestone IDs.
- Companion files:
  - `02-architecture.md` (§12 NFR budgets) and `04-epics.md` (E-nn), both by plan-tl;
  - `03-milestones.md` (M0-M4) and `05-stories.md` (stories);
  - `06-spikes-raid.md` and `07-decisions.md` (DEC, OB), by plan-tl.
- Labels: **Assumption** = not verified; **Proposal** = a value a named role ratifies (`05-stories.md` Proposals
  register). Dates are proposals with ranges; delivery dates belong to the engineering manager.

## 0. Glossary

| Term | Meaning |
|---|---|
| Computer | A machine the user owns and reaches over SSH, where their own `claude` runs ("host" only in SSH docs) |
| Session | A Claude Code session on a computer, usually a background session (`claude --bg`) |
| Card | An approval, question or plan dialog shown in the app and answered with a signed answer |
| Sessions list | The one home list of sessions, with the sections Needs you, Working, Recent and Archived (collapsed), grouped by Status or by Project; Background is a filter. From 840 dp it is the sidebar beside the open session. It replaces the separate Inbox, Background and Archived screens (DEC-69) |
| Sidebar, main, support pane | The three panes of every layout. Sidebar = the Sessions list (permanent 320 dp from 840 dp, collapsible to a 64 dp icon rail; the home screen below 840 dp and an edge-swipe drawer inside a session). Main = the open session, project, computer or settings page. Support pane = Terminal or Files (or a file, editor or plan) beside the chat when both fit, else replacing it. There is no bottom bar, nav rail of destinations, tab row or floating button |
| Command menu | The filterable menu the composer's `/` opens (also `/` typed at the start of the box, or Ctrl/Cmd+K in the message box): sections Context, Session, Model, Customize, Settings, Account and Support (DEC-89) |
| Agents panel | The centred popup that lists a session's main agent, subagents, background tasks and workflow runs; opened from the composer's live agent count, the working line or the command menu (DEC-97) |
| Workflows | The label for multi-agent workflow runs (a timeline group in the chat and a run view); no product name (DEC-98) |
| Permission mode | The session's own `claude` permission mode. The phone offers exactly the modes that session accepts, bypass included when the session allows it (DEC-73) |
| Milestone | A dated, cumulative outcome the owner can see working: M0, M1, M2, M3, M4; **Later** is anything after M4 (`03-milestones.md`) |
| **MVP** | **Alias of M2**: the first milestone at which all eight owner requirements are met. Defined here and in `03-milestones.md` §1 only |
| Epic (E-nn), technical item (TE-nn), story (US-nnn) | Delivery units, see `04-epics.md` and `05-stories.md` |
| Owner's workstation | The owner's main Linux computer used for demos and device gates (no host name in this public repo) |
| Test host | A computer or container used only for tests, including the demo account with the fake-host stub |

## 1. Vision

**Keep prompting when you leave the desk.** Familiar for Mobile is a prompting workspace on the phone. It connects
straight to the user's own computer over SSH. There, the user's own Claude Code keeps working in background sessions.
The phone shows each session as a chat, not a terminal, and lets the user approve, answer and steer it. The user can also
look at and fix the files the agent works on. No server sits in between (PM-06, C §1).

"Like VS Code, but for prompting" (owner requirement 7) means the VS Code capabilities that serve prompting, each in a
mobile form, and nothing that only serves coding (capability map in §6).

## 2. Problem and outcome

| | Statement | Evidence |
|---|---|---|
| Problem | A developer who runs Claude Code background sessions must go back to the desk for three things: to see which session needs them, to approve a tool or answer a question, and to give the next instruction. Phone TUIs are painful. The official phone client needs a claude.ai plan, keeps a flat list and routes the transcript through a third-party server | PM-01, PM-04; OF:41-43 and MK:135-140 cited in `product.md` |
| Outcome (owner, M1-M2) | The owner runs their day's prompting from the phone on at least 5 of 7 days, with no session lost or forked by the app | PM-34 north star, R4 |
| Outcome (public, M3) | Developers whom Remote Control does not serve, or serves poorly, reach a first prompt from the phone in 15 min or less, unaided: API-key, Bedrock, Vertex and ZDR users, multi-machine users, privacy-sensitive users | PM-01, R6 |

## 3. Personas

| ID | Persona | Top jobs (PM-02) | Wins them | First milestone |
|---|---|---|---|---|
| U0 | Owner: a Linux workstation and a second Linux computer, an Android phone (model and version read on M0 day 1, DEC-51; OEM battery behaviour handled per PM-43), Tailscale, many background sessions, uses Familiar for Visual Studio Code daily | J1-J5 daily, J6 weekly | Chat, approvals and notifications from the phone | M1 |
| U1 | Solo developer away from the desk, with one computer and a subscription | J1, J2, J3 | Background-session model, files, no third-party server | M1-M3 |
| U2 | Multi-machine power user: 2 or more computers, 5 or more concurrent sessions | J1 across computers, J7 | One Sessions list across computers, "Needs you" first | M2 |
| U3 | API key, Bedrock, Vertex, Foundry or ZDR user | J1-J4 | Works with any auth, because it drives their own `claude` | M3 |
| U4 | Privacy-sensitive developer | J1-J5 | Direct SSH, open source, no backend | M3 |
| U5 | SSH and tmux user (Termius, Moshi) | J2, J3 | Chat over the same SSH, no new daemon | M3 |

Jobs:

| Job | Meaning |
|---|---|
| J1 | See who needs me |
| J2 | Unblock: approve, answer, review a plan |
| J3 | Give the next instruction |
| J4 | Start a task away from the desk |
| J5 | Look at what it produced: files, preview, diff |
| J6 | Fix a small thing by hand (edit) |
| J7 | Find and organise sessions: search, archive, group |

Anti-personas (PM-05), stated in the README and in onboarding: non-developers; people who use only cloud sessions;
people with no computer that stays on; team admins who want central management; shared multi-user hosts (PM-13).

## 4. Positioning

**Product family (owner decision, 2026-12-21; context.md §4):** Familiar is two products. **Familiar for Mobile is the
main product.** Familiar for Visual Studio Code is its companion on the computer: it shares the session model and state
words (P7) and is where a session started at the desk lives. There is no separate shared-library or web product; shared
Kotlin code lives inside `familiar-mobile`. The parity baseline is `familiar-vscode` 0.1.7 (DEC-88); the phone keeps its session
menu, states and status icons (DEC-165), with recorded deliberate differences (one Sessions list instead of separate views,
no folder-relation colours) (DEC-69, DEC-165).

**The phone is a remote (owner decision, 2026-12-21, DEC-73).** It offers what the session itself allows and adds
no restriction of its own on the session's settings: "it depends on the session; mobile is the remote version, so no
restrictions." Its own safeguards cover only what the phone itself does: verbatim cards, a biometric for every approval,
no approval from a notification, and a person behind every prompt (P9, P11).

**Look and feel (owner decisions, 2026-12-21; two densities since 2026-12-25, DEC-240):** clean and proportional everywhere (P13), in the visible layout of the
Claude Code extension for Visual Studio Code where that helps (composer footer, tool-call timeline, Explorer tree with git colours),
built from public docs and observed UI only, with our own icons and copy (clean room). The accepted prototype is the
reference for every screen; `05-stories.md` maps each story to its screens.

**Category:** a prompting workspace on your phone, connected straight to your own computer (PM-06).
**Public line (draft):** "Keep prompting when you leave the desk. Familiar connects your phone straight to your own
computer, where your own Claude Code keeps working. No server in between. Works with Claude Code."
**"Like VS Code"** stays internal. Public copy uses only "Familiar, also available for Visual Studio Code", with the
first mention spelled out (PM-07, LC-30; not legal advice).

| Alternative | Familiar's difference (PM-04, `product.md` §2.2) |
|---|---|
| Anthropic Remote Control + Claude app | Any auth method; no third-party server; several computers in one list; background-session model; files |
| Happy | No wrapper, no relay, no account |
| Paseo | No daemon to install; Android-native and light |
| Moshi (closest) | Open source and free; hook events stay on the SSH link; Familiar session model; files |
| Termius | Chat instead of a TUI; session model |
| CloudCLI | No server process on the computer; native app |

Price: free, MIT; About links GitHub Sponsors and Saweria (PM-09).

## 5. Product principles (release gates)

Each principle is a pass/fail gate at every milestone. A failing gate blocks the release.

| # | Principle | Gate (pass/fail) | Source |
|---|---|---|---|
| P1 | Prompting first | Every session opens in Chat. Terminal and Files are icon toggles in the session app bar of every session (Files moves into the app-bar menu below 400 dp); there is no tab row (DEC-71) | PM-10, UX-02 |
| P2 | Light | The NFR gates in `02-architecture.md` §12 pass on the reference phone | PM-11, C §2, DEC-18 |
| P3 | No backend | A traffic capture during a scripted session shows only the configured computers and the update source (SR-30) | PM-12, SEC-37 |
| P4 | Your own computer, your own `claude` | No login UI; the host-command audit shows no credential path touched (SR-19, QA-11) | PM-13, PM-14, LC-26 |
| P5 | Never lose work | 20 abrupt disconnects during working sessions: 0 lost, 0 new session ids (R2); disconnect = detach | PM-15 |
| P6 | Terminal is the 100 % fallback | Every state the chat cannot handle shows "Open in Terminal" | PM-16, UX-56 |
| P7 | One mental model with Familiar for Visual Studio Code | Same 8 state keys and the same state mapping as `familiar-vscode` (`src/core/model.js:20-50`, checked in the shared state corpus, TE-08). Same status icon matrix: colour is the status, shape is the folder's place and the fork, with the phone's current project standing for the open folders (DEC-165); folder-relation colours are not used. Labels are per surface: the phone says "Needs you" and "In Visual Studio Code" where the extension says "Needs input" and "In chat panel" (DEC-68, agreed with ux-aspects) | PM-17, UX-31 |
| P8 | Honest about preview dependencies | A CLI outside the tested range shows the version warning (the first row of the session's ⋮ menu, with a dot on the ⋮ button, that opens the tested range and "Open Terminal"; no banner and no icon in the app bar, DEC-138); the terminal still works | PM-18, PM-53, UX-88 |
| P9 | A human sees exactly what the phone asks them to approve | Cards show the full verbatim input and need a biometric for every approval; notifications cannot approve. The mode menu offers exactly the session's own permission modes, bypass only when the session allows it; switching to Edit freely, Auto or Bypass takes one confirmation that names the effect and no biometric. In bypass no cards appear, by the session's own setting; the owner accepted that risk (DEC-73) | PM-19, SEC-14..16, SEC-23 |
| P10 | Nothing leaves the app silently | Files leave only through "Save a copy" (system picker); no implicit share or open-with intent, except the one text share of DEC-116 (public key line and install command, as `text/plain`) | DEC-14, DEC-116 |
| P11 | A person behind every prompt and approval | Every prompt and every answer starts from a user action in that moment; the host-command log of an idle run shows 0 sends and 0 answers (CAC-HUMAN) | LC-28, DEC-45 |
| P12 | Every screen size | Every screen passes CAC-ADAPTIVE: compact, medium, expanded and large widths, compact height, portrait and landscape, folded and unfolded, split-screen, keyboard and mouse; no letterboxing, no orientation lock, nothing across a hinge | Owner requirement 8; `familiar-mobile/CLAUDE.md` §8; UX-06 |
| P13 | Clean, proportional and consistent, in two densities: Normal (default) and Compact (DEC-240) | Every screen passes CAC-COMPACT in both densities: one app bar height at every width (60 dp in Normal, 48 dp in Compact; 48 and 40 dp at compact height), at most one quiet banner line under it, one vertical scroller per pane with sticky parent headers; the same control in the same place on every screen; one button and row scale from tokens; 8 px corners on boxes and square list rows; nothing floats except the scroll buttons, snackbars and, in the session screen only, the app bar and the composer over the full-height transcript (US-176, DEC-151; no FAB; "+" sits in the header); labels only from 840 dp where an icon is enough, values whenever they fit; every menu item with an icon | Owner design decisions, 2026-12-21 (DEC-74, DEC-75, DEC-80, DEC-84, DEC-93, DEC-96, DEC-99) |

## 6. "Like VS Code, but for prompting": capability map (requirement 7)

| VS Code capability | Familiar for Mobile | Milestone | Epic |
|---|---|---|---|
| Remote-SSH | Core: computers, keys, host check | M1 | E-03, E-04 |
| Explorer | Project file tree: everything shown, ignored entries dimmed, git colours, badges and a git info line (US-059, US-141) | M1 | E-14 |
| Quick Open | Fuzzy file open | M2 | E-39 |
| Open editors / preview | Preview any file by content | M1 | E-14 |
| Markdown preview | Native renderer; Mermaid diagrams with a Source \| Preview switch proposed for M3 (US-154; DEC-143, OB-22) | M1 (Mermaid M3, proposed) | E-14, E-31 |
| Integrated terminal | Terminal view, the fallback | M1 | E-10 |
| Chat panel | Chat view from the transcript: tool-call timeline, agent rows and the read-only agents panel (US-022, US-024), turn stepping (US-140), composer with the mode inside and the live agent count (US-027); quote a selection, rewind and fork (US-139); context gauge and compaction (US-145); copy, bookmark and export responses (US-146); agent actions and background tasks (US-147); workflow runs (US-148); side question (US-151); add a folder for this session (US-152); the extension's 2.0 panel items: diff pill and changes view, find in session, thinking rows, task list, send to background, suggested prompt, prompt-cache clock (US-155-173; DEC-144), the composer's `!` shell mode (US-174; DEC-149) | M1, M2 (US-139, US-145..148, US-151, US-152, US-155..174) | E-07, E-08, E-39, E-42, E-44 |
| Notifications | Local notifications | M1 | E-13 |
| Settings UI, themes | Small settings screen; light and dark follow the system; a code theme picker of 16 families and 40 variants (US-153; DEC-139) | M1 (code themes M2) | E-18, E-39 |
| Text editor | Plain-text editing, 256 KiB or less, with a conflict guard | M2 | E-20 |
| Custom editors | HTML static preview and source edit; CSV cell edit up to 5 MiB and 10,000 rows (DEC-117); JSON view | M2 | E-21 |
| Command Palette | Command menu from the composer: context, session, model and effort, the computer's setup (view, US-143; switches for MCP servers, plugins, output style and the project's sandbox, US-150; hooks are view-only, DEC-130), settings, usage and status, plus the session's slash commands (US-032, US-144; DEC-89) | M2 | E-39 |
| Multi-root workspace | Several computers and projects in one Sessions list, grouped by Status or Project | M2 | E-25 |
| Source Control view | Read-only changes: the session's own edits (the pill), git as a second source in a repository (DEC-155) | M2 | E-22 |
| Search in files | Full-text transcript search (host-side) | M3 | E-37 |
| Keybindings, split editor | Hardware-keyboard shortcuts; the Sessions list as a sidebar beside the session (M1); file, editor, plan or terminal in a support pane beside the chat | M1 (sidebar), M2 | E-07, E-36 |
| Extensions, LSP, debugger, build tasks, git commit UI | Non-goals | — | — |

## 7. Non-goals (PM-20)

| Area | Non-goal |
|---|---|
| Infrastructure | Own backend, relay or push server |
| Claude account | Claude login or API proxy; cloud sessions |
| Other agents | None in the first milestones (seam only; E-35 Later, gated on counsel) |
| Extensibility | Plugin or extension store |
| General SSH client | Port, agent or X11 forwarding (SR-06); SFTP manager; snippets |
| IDE features | LSP, debugger, build, git write UI |
| Voice | Own voice engine (system dictation works) |
| Organisations and money | Team or multi-user features; payments; shared multi-user hosts |
| Preview and files | JavaScript in HTML previews (SR-22, DEC-13); "Open with another app" (P10); picture-in-picture (LS-33) |
| Approvals | "Allow" from a notification in M1-M3 (SR-09). The bypass permission mode is no longer a non-goal: the phone offers it for sessions that allow it (DEC-73, P9) |
| Keys | Exporting private keys (SR-02) |
| **Automation (LC-28, DEC-45)** | No scheduled or recurring prompts, no generated or auto-sent prompts, no auto-approve rules, no rule that answers a dialog without a person. Every prompt and every approval comes from a user action. Two owner exceptions of 2026-12-24: one `/compact` after "Prompt is too long" (DEC-199) and the CLI's own suggested rule that a person picks (US-119, DEC-198). Features near this line (US-118, US-121, E-32, E-35) are gated on counsel L-03. A person switching a session into a mode the session allows, bypass included, is a user action and not an auto-approve rule; Familiar adds no rule of its own (DEC-73; counsel L-03 reviews this line) |

## 8. Success metrics (measured without telemetry)

All counters are on-device. The user sees them, can reset them, and they are never sent (PM-34, PM-35; US-080).
Footprint, latency and data budgets are the NFR rows of `02-architecture.md` §12 (one table, target and hard cap,
DEC-18). This table cites their IDs and does not repeat their values.

| Metric | Type | Definition | How measured | Target | From |
|---|---|---|---|---|---|
| Phone-prompting days | North star (M1-M2) | Days per week with 1 or more prompts or approvals sent from the phone | On-device counter (US-080) plus the owner's weekly 5-line diary (the dogfood loop, PM-03) | 5 or more of 7 days, 4 weeks in a row after M1 (Proposal) | M1 |
| Active installs proxy | North star (M3) | Downloads of release N's APK within 14 days of publication | GitHub Releases `download_count` (public API, no user data) | Trend; baseline after 2 releases | M3 |
| Time to first prompt | Input | From install to the first prompt sent, network already set up | On-device timestamps; 3-5 moderated testers | 10 min or less for the first computer, 3 min or less for each next one (Proposal) | M1, M3 |
| Approvals answered in card | Input | Card answers ÷ (card + terminal answers) | On-device counter | 90 % or more (guardrail for the per-approval biometric, PM-59) | M1 |
| Terminal fallback rate | Input | Sessions where the terminal was opened ÷ sessions opened | On-device counter | Falls release over release | M1 |
| Resume to fresh list | Input | App to foreground until the list is current | On-device timing | NFR-P1 plus NFR-P4 | M1 |
| Notification latency | Input | Host event to phone notification | QA timestamped test | NFR-P5 (awake and Doze bounds) | M1 |
| Card latency | Input | Hook fires to card visible on a connected phone | QA timestamped test | NFR-P8 (UX-84) | M1 |
| Footprint | Guardrail | Foreground and background RAM, idle CPU, battery, APK size | QA `dumpsys` and Macrobenchmark on the reference phone (E-19) | NFR-R1..NFR-R7 pass | M1 |
| Mobile data | Guardrail | MB per hour while watching one active session | On-device per-computer counter | NFR-D1 | M1 |
| Sessions lost or forked by the app | Guardrail | Count; a session the user creates with "Fork from here" (US-139) is not counted | Owner diary, issues, the R2 test | 0 | M1 |
| Files corrupted by a save | Guardrail | Saves that produced partial or re-encoded content | Owner diary, issues, QA-24 property tests | 0 (NFR-S1) | M2 |
| Crash-free days | Guardrail | Days without a crash in the local log ÷ active days | On-device | 95 % or more (Proposal) | M1 |
| Update reach | Input | Days from release to install on the owner's phone | On-device update log (US-073..US-075) | 2 days or less, p50 (Proposal) | M1 |

## 9. Milestones

The milestones are defined in `03-milestones.md`: scope in and out, demo test, exit criteria and date range for each.
Summary of the forecast in `03-milestones.md` §2. It uses an assumed T (slow / mid / fast = 1.0 / 1.25 / 1.5 ideal days
per working day) until M0 measures it. The owner commits dates at M0 exit (OB-01).

| Milestone | Outcome | Forecast | Range (fast to slow) |
|---|---|---|---|
| M0 | Foundation and spikes | 2027-02-09 | 2027-01-19 to 2027-03-09 |
| M1 | Owner daily driver, adaptive and compact on every screen, Sessions list and session side by side | 2027-07-12 | 2027-04-07 to 2027-11-29 |
| M2 (alias MVP) | Work on files and full large-screen layouts, parity with Familiar for Visual Studio Code 2.0; all eight owner requirements met | 2027-11-24 | 2027-06-11 to 2028-07-21 |
| M3 | Public Android beta | 2028-01-05 | 2027-07-07 to 2028-09-26 |
| M4 | iOS | not dated | after DEC-62 and OB-11 |

## 10. Owner requirements: where each is met

Story-level trace: `05-stories.md` §Summary, "Owner requirement coverage".

| # | Owner requirement (C §3) | Epics | Milestone |
|---|---|---|---|
| 1 | Connection and profile management | E-03, E-04, E-05, E-15, E-25 | M1 (one computer active), M2 (several in one list, import) |
| 2 | Choosing and switching a directory | E-11, E-23 (move a session), E-39 (pin and alias) | M1 (pick, switch), M2 (move, pin) |
| 3 | Seamless chat with background sessions, including sessions started in Visual Studio Code | E-06, E-07, E-08, E-09, E-10, E-12 | M1 |
| 4 | Local notifications | E-13, E-25 | M1, M2 (several computers) |
| 5 | File explorer: preview every type by content, edit text, render and edit HTML and CSV | E-14, E-20, E-21 | M1 (preview), M2 (edit, HTML, CSV) |
| 6 | Auto-update outside the stores | E-16, E-17 | M1 |
| 7 | Like VS Code but for prompting | §6 map; E-22, E-25, E-36, E-39 | M1-M2 |
| 8 | Big screens: foldables and tablets with proper layouts (owner, 2026-12-21) | Every UI epic (CAC-ADAPTIVE, TE-154, TE-155, TE-157, TE-158); E-07 (US-134), E-09 (US-135), E-12 (US-136); E-36 | M1 (every screen adapts; Sessions list and session side by side, DEC-63; continuity; Enter sends, DEC-64), M2 (all list screens, supporting pane, terminal beside chat, postures, shortcuts, pointer) |
