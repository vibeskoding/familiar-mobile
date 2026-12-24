# 02 Architecture outline: Familiar for Mobile

Owner: `plan-tl` (tech lead). Revision: 2026-12-22, round 9 (owner feedback batch and parity with Familiar for Visual Studio Code 2.0, DEC-138..DEC-163; round 8: real-CLI spike results applied, DEC-120..DEC-137). Status: plan, phase 2. Inputs: the phase-1 aspect analyses (IDs AR-,
SEC-/SR-, QA-, DI-, RD-, LC-, UX-, PM-, LS-), kept as planning inputs outside this repository. Settled choices and their
evidence are in `07-decisions.md` (DEC-nn); epics in `04-epics.md` (E-nn); spikes in `06-spikes-raid.md` (SPK-nn).

Conventions: **[U]** = unverified, to be closed by the named spike. Paths on the host are POSIX. "VSC" = `familiar-vscode`.

## 1. Shape in one paragraph

A Kotlin Multiplatform app (Android first, Compose UI) holds **one SSH connection per host** (key auth, LAN or
Tailscale), multiplexed into at most 8 channels: a PTY per attached session (the real `claude attach`), exec channels
for the session-state feed, transcript tails and the hook event tail, and one lazy SFTP subsystem for files and for
writing signed decisions. On the host, the user's unmodified `claude` runs sessions as background sessions; a small
POSIX `sh` hook package, installed globally after consent, turns approvals, questions and plan reviews into events in a
spool and accepts only decisions signed by the phone's biometric-bound key. No backend, no relay, no remote push. Every prompt and every approval starts from a person (DEC-45). The
only non-host network call is the update check against GitHub Releases (context.md §2, PM-12, SR-30).

## 2. Component view

```mermaid
flowchart LR
  subgraph Phone
    UI[Compose UI]
    DS[ui-system]
    Core[shared-core]
    Host[shared-host ports]
    Adp[adapter-claudecode]
    Conn[Connection manager]
    FGS[Foreground service]
    Sec[Keystore and app lock]
    Upd[Updater]
  end
  subgraph Computer
    SSHD[OpenSSH server]
    CLI[claude CLI and sessions]
    Hook[familiar-hook sh]
    Spool[Spool and lease]
    Tx[Transcripts]
    Files[Project files]
  end
  GH[GitHub Releases]
  UI --> DS
  UI --> Core
  DS --> Core
  Core --> Host
  Adp --> Host
  Host --> Conn
  Conn -->|one SSH connection| SSHD
  SSHD -->|PTY| CLI
  SSHD -->|exec tails| Tx
  SSHD -->|exec tail| Spool
  SSHD -->|SFTP| Files
  CLI -->|fires| Hook
  Hook -->|events, decisions| Spool
  FGS --> Conn
  Sec --> Core
  Upd -->|manifest, APK| GH
```

## 3. Module layout (AR-01, AR-02, AR-50, DI-48)

| Module | Holds | May depend on | Must not |
|---|---|---|---|
| `shared-core` (KMP `commonMain`) | Models, ids, text helpers (port of VSC `model.js`, `ids.js`, `text.js`), new transcript parser and the session read models (§6.6), command registry, file-type detector and charset ladder, `ShellQuote`, `HostCommand` builder, connection and session state machines, notification `EventNormalizer` and `RuleEngine`, update-manifest verifier, decision-message builder, redactor, the measured token table as data, the layout policy and the formatters (§3.4) | Kotlin stdlib, kotlinx (coroutines, serialization) | Import `java.*`, `android.*`, or any adapter |
| `shared-host` (KMP) | Ports: `HostTransport`, `PtyChannel`, `ExecChannel`, `RemoteFs`, `Clock`, `SecretStore`, `Signer`, `KvStore`, `Notifier`, `AgentHost` + capability set | `shared-core` | Contain implementations |
| `adapter-claudecode` (KMP) | `AgentHost` for Claude Code: command contract (§4.1), transcript source, hook protocol client, capability probes | `shared-core`, `shared-host` | Leak Claude Code names into UI strings or ids |
| `ui-system` (Android library, Compose) | Design system (§3.4): the Compose binding of the token table, themes, icons (TE-165), overlay, scaffold and list primitives (TE-168, TE-169); stateless components only | `shared-core` | Hold screen state, call a repository or adapter, or define a token value of its own |
| `androidApp` | Compose UI, SSH library adapter, Keystore `Signer`, FGS, notifications, SFTP adapter, PackageInstaller, WorkManager, Room/SQLDelight store | all above | Put business rules in ViewModels beyond mapping |
| `host-package` (repo folder, shipped as an app asset) | `familiar-hook` (sh), `familiar-exec` (sh), `install.sh`, `uninstall.sh`, `host.json` manifest template | POSIX `sh`, coreutils, `ssh-keygen` | Parse JSON, need node/python |
| `conformance/` (in this repo, `familiar-mobile/conformance/`; familiar-vscode consumes a pinned, SHA-256-verified copy; DEC-65) | Language-neutral golden corpus: `.jsonl` transcripts, argv cases, expected outputs; run by `node --test` (VSC) and Kotlin `commonTest` | none | Contain real user data (QA-02) |
| `iosApp` (Later, E-34) | SwiftUI UI, Citadel/SwiftNIO SSH adapter, SwiftTerm, Keychain `Signer` | KMP framework of `shared-*` | Re-implement shared rules |

Enforcement: `commonMain` has no JVM target dependency, so the compiler rejects `java.*`; an architecture test in CI
checks the dependency direction (TE-02; tool chosen by `dependency-evaluation`, Konsist licence [U]); an `iosArm64`
compile job in CI from M0 (TE-04, SPK-17) keeps the shared modules portable.

### 3.1 Layers (owner engineering standards, `familiar-mobile/CLAUDE.md` §1)

Dependencies point inward only: UI → presentation → domain → data → adapters. The adapters implement interfaces that
the inner layers define.

| Layer | Holds | Module | Must not |
|---|---|---|---|
| UI | Stateless Compose components; state and events as parameters (state hoisting); styling from design tokens only | `androidApp` (later `iosApp`) | Hold business state; hard-code colours, sizes or strings |
| Presentation | State holders (ViewModels) exposing one immutable UI state and accepting events | `androidApp` | Call adapters directly |
| Domain | Use cases, pure models, FSMs, parsers, host protocol, rules | `shared-core` | Import Android/JVM types or adapters |
| Data | Repositories over the store, the host and the update source | `shared-host` interfaces, implementations in `androidApp` | Expose adapter types upward |
| Adapters | SSH, SFTP, Keystore, notifications, FGS, file system, update installer, SQLite | `androidApp`, `adapter-claudecode` | Throw past their boundary (map to typed errors) |

### 3.2 Patterns (named in every code review, enforced by TE-121)

| Concern | Pattern | Where |
|---|---|---|
| Screens | Unidirectional data flow / MVVM: immutable UI state, events in, state out | every screen |
| Host and agent access | Ports and adapters: `AgentHost`, `HostTransport`, `RemoteFs` … | §4, §15 |
| Data access | Repository | profiles, sessions, approval log, settings |
| Lifecycles | Explicit FSMs with sealed states, exhaustive `when` without `else` | connection (§6.1), session, hook lease and card (§5.3, §5.5), update (§10.3) |
| Renderers and editors | Strategy, selected through a registry keyed by detected content type | §7 |
| Streams | Kotlin `Flow`; cold by default, shared only when measured | feeds, tails, UI state |
| Wiring | Constructor injection; manual DI baseline, alternative by `dependency-evaluation` | all modules |
| Errors | Typed results with sealed error types; exceptions only at adapter boundaries, never swallowed | all layers |

### 3.3 Every screen size (owner requirement 8, `familiar-mobile/CLAUDE.md` §8)

| Concern | Design | Gate |
|---|---|---|
| Window state | Jetpack WindowManager supplies width class (compact < 600, medium 600-839, expanded 840-1199, large ≥ 1200 dp), height class and posture (flat, tabletop, book, hinge bounds) as one `WindowInfo` state passed down from the root; screens never query the window or the device type themselves | TE-154 architecture test, boundary widths ± 1 dp |
| Layouts | Hand-built adaptive scaffold in M1 (DEC-63): the Sessions list is a permanent 320 dp sidebar from **840 dp** (collapsible to a 64 dp icon rail, never a squashed list; DEC-95) beside the session, and below 840 dp the home screen plus a modal drawer inside a session; no bottom bar and no rail of destinations (DEC-69, E-07); the session view switches Terminal and Files by app-bar icon toggles into a support pane or in place of the chat (DEC-71); one app bar, at most one sub-bar and one content scroller per pane with sticky parent headers (DEC-74, DEC-85); readable width caps (720 dp chat and forms, 640 dp sheets, 560 dp dialogs, pickers per §3.4); minimum window 300 × 360 dp; a separating fold aligns the pane divider to its bounds and no control sits in it (TE-156); every sheet, dialog and picker sits inside one screen half (right in book, lower in tabletop) and tabletop splits each screen as DEC-102 and DEC-112 state, computed by the one layout policy (TE-167). Supporting panes, terminal beside chat and tabletop/book postures in M2 (E-36); `material3-adaptive` only if SPK-39 shows ≤ 1.0 MB APK and ≤ 3 MB PSS | TE-155: the screenshot matrix in `04-epics.md` (E-02), continuity scripts, fold postures |
| Continuity | One activity handles size, layout, orientation, density and keyboard configuration changes itself (AR-53), so a fold recomposes instead of recreating; UI state lives in state holders plus SavedState (survives process death); connection and PTY live in the service scope; terminal size recomputed per change and SSH `window-change` sent only when columns or rows change, 150 ms after the last change; no orientation lock, no letterboxing | TE-157; TE-155 continuity scripts |
| Input | Design-system primitives (TE-158, DEC-64): hardware Enter sends, Shift+Enter newline, swappable; focus order and a 3:1 focus ring; terminal focus sends keys to the PTY except Ctrl+Shift app shortcuts; hover, tooltips, right-click = long-press menu; 48 dp touch targets (40 dp with a fine pointer from 840 dp, DEC-101); Ctrl/Cmd+K and Esc act by focus (DEC-104); **no shortcut ever approves a card** | TE-158 key-event tests; TE-155 keyboard and mouse journeys |

### 3.4 Design system and measured tokens (DEC-100..DEC-105, DEC-111)

The accepted prototype is the UX source of truth (DEC-100). Its measured values live **once**, as data in `shared-core`
(TE-166), so Android and a later iOS app read the same numbers; `ui-system` binds them to Compose. Screens never hold a
literal size, colour or duration (TE-05 lint). This table is the one the TE-166 value test compares against.

**Two densities since 2026-12-25 (DEC-240..DEC-249, TE-240):** the bar, row, control, icon and type values below are the **Compact** set.
The app opens in **Normal**; both sets, the ratio between them and the values that never change are in `docs/design/ui-standard.md`
§2 and §3. The chrome budget is 60 and 108 (48 + 60) in Normal, with a 40 status line.

| Token group | Values (dp unless stated) | Source |
|---|---|---|
| Shape | radius 8 on boxes (cards, composer, popovers, chips, buttons, bubbles); switch thumb 6; list rows and start-edge accent bars square; `50%` only for dots and avatars ≤ 8 | DEC-93; `prototype/CONTRACT.md:274` |
| Bars | app bar 48 at every width, 40 at compact height (≤ 480 dp tall); toolbars and sub-bars 36; sheet and popup heads 44; support-pane header = app bar height | DEC-99; `prototype/css/components.css:139` |
| Rows | one-line 36; two- and three-line 52 / 68 (session rows 60 / 76 below 840 dp); Explorer tree 32; menu and picker 32 pointer / 40 touch; card option rows 36 | DEC-99, DEC-81, DEC-80 |
| Controls | icon button 32 visual, hit 48 on touch and 40 with a fine pointer from 840 dp; buttons 32 visual, 48 hit; chips 28; text input 36; composer text area ≥ 48, footer 36 | DEC-83, DEC-91, DEC-101 |
| Icons | 16 px in rows and menus, 20 px in bars; Material Symbols and Material Icon Theme (TE-165) | DEC-86, DEC-99 |
| Caps | content 720; bottom sheet 640; dialog 560; picker min(100 % − 32, 400), 520 for the Command menu and Agents panel, height min(70 %, 560) (Agents panel 80 %); menu ≤ 280 wide, ≤ 70 % high | DEC-94, DEC-97, DEC-103 |
| Panes | sidebar 320; rail 64; drawer 85 % up to 360; support minimum Terminal 560, Files 320 (the Agents panel is a modal, DEC-97); chat keeps ≥ 400 beside a support pane | DEC-69, DEC-71, DEC-102 |
| Chrome budget | ≤ 48 above the compact list; ≤ 84 in the sidebar (48 + 36), + 32 status line only while a computer is offline; session view = app bar + composer; one banner line ≤ 40 under a bar | DEC-75, DEC-101 |
| Type | body 14 px, meta 12.5 px, line height 1.35 (assistant text 1.5); roles fixed by one visual pass before the first screen merges | DEC-80 |
| Colour | neutral surfaces, accent (VS Code blue), status tokens of the familiar-vscode matrix (DEC-165), `brand` moon-amber for the mark, working dots and running agents chip only (DEC-111), `code` and diff tokens (VS Code Light+ / Dark+ by default, DEC-85; the picker of US-153 switches the whole set to one of 40 variants, every role at ≥ 4.5:1 on the theme's background, TE-181); text ≥ 4.5:1, non-text ≥ 3:1 | DEC-70, DEC-85, DEC-111, DEC-139, DEC-165 |
| Motion | durations from tokens; all 0 under reduced motion; working dots static then | DEC-70, DEC-95 |
| Formats | tokens, durations, bytes, ages and times through one formatter (TE-170) | DEC-105 |

Primitives (`ui-system`, DEC-103): menu, picker, content sheet, confirm, banner slot, snackbar queue (TE-168); app bar,
sub-bar, single scroller with sticky parent headers, tap-top, scroll ↓/↑ buttons, ghost icon button, chip, segmented
row, select, checkbox row (TE-169). Each overlay is placed by the layout policy (TE-167): one half under a hinge, the
anchor's half for a popover. The prototype's smoke gates become Compose checks in TE-169: CHROME-BUDGET, NESTED-SCROLL,
DUP-CONTROL, MENU-ICON and HINGE.

## 4. Host contract

### 4.1 Commands (AR-13, grounded in VSC; only documented CLI verbs)

| Purpose | argv (`--` before free text) | Channel | Capability probe |
|---|---|---|---|
| List sessions | `claude agents --json --all` | exec, inside the feed loop (§6.2) | Array with `sessionId`, `state`, `cwd` |
| New session | `claude --bg [--name=<n>] -- <prompt>` in `<cwd>` | PTY when the folder may be untrusted (AR-49), else exec | Attach id parsed by `claude attach ([0-9a-f]{6,64})` |
| Continue saved | `claude --resume <sessionId> --bg [--name=<n>] [-- <prompt>]`; **no flag** when the CLI keeps a job record of the session, listed or on disk (DEC-196) | exec | as above; a returned id of another session is a copy |
| Rename | `claude --resume <sessionId> --bg -- "/rename <name>"` | exec | M2 (E-23) |
| Move to folder | `claude --resume <sessionId> --bg -- "/cd <folder>"` | exec | M2 (E-23) |
| Open session | `claude attach <id>` | PTY | only to act (§6.4) |
| Recent output | `claude logs <id>` | exec | |
| Stop / restart / remove | `claude stop <id>`, `claude respawn <id>`, `claude rm <id>` (no own worktree) | exec | |
| Delete permanently (US-142, DEC-88) | `claude stop <id>` first when running, wait until ended, then one fixed `familiar-exec` script plans again and moves the session's own files into `<config dir>/trash/familiar-<UTC>/` with a `manifest.json`, as familiar-vscode 0.1.7 does (`src/vscode/deletion.js`, `src/core/trash.js:2`, our MIT code, checked 2026-12-21); nothing is erased; a grown plan or a new job aborts with the reason; paths resolved with `realpath` and constrained to that session [U: file layout per CLI version, checked by the contract job TE-130] | exec | M2 (E-23) |
| Restore a deleted session (US-149, DEC-114) | The same fixed script lists `<config dir>/trash/familiar-*/manifest.json`, reads each manifest as untrusted input (size cap, schema, every path inside the session's original locations) and moves the files back; refuses when the id exists again; the trash is never browsable (TE-64 allowlist unchanged) | exec | M2 (E-23) |
| Capability-gated routes (spike results 2026-12-21, CLI 2.1.348) | Fork from the latest message: `/branch` typed as text (SPK-41). Token counts, limit and compaction: transcript `usage` and `compact_boundary`, the window from `/autocompact` (SPK-43). Agent transcripts: `subagents/agent-<id>.jsonl`; shell task output files (SPK-44). Workflow runs: run record + journal + main transcript, version-gated (SPK-45, DEC-132). Setup reads: files, `claude plugin list --json`, `claude mcp get/list`, init fields, the helper (§5.2) and the warm session (DEC-129). Setup writes: `/mcp enable\|disable\|reconnect`, `claude plugin enable\|disable --scope local`, `/output-style`, `sandbox.enabled` in the project's local settings (SPK-46, DEC-131, DEC-134, DEC-135). Each fills one capability flag (§15) | exec, SFTP, PTY | the control is hidden while its flag is false |
| Typed slash routes (DEC-140..DEC-142, TE-179, TE-180; each hidden until SPK-48 or SPK-49 passes) | Side question: `/btw <question>` typed as plain text, the answer read from the source SPK-48 finds, kept in memory only. Add folder: `/add-dir <absolute path>`, the CLI's prompt answered "Yes, for this session" by label (guarded driver), settings files never written. Live move: `/cd <folder>` typed into an idle live session, id unchanged (DEC-141) | PTY | hidden when the flag is false |
| Guarded PTY routes (DEC-127, TE-176, TE-178, TE-185) | Rewind (conversation, code, both), fork from an older message (`/branch` then `/rewind`), edit and resend, stop one agent (agents panel keys), stop one shell task (`/tasks`), stop a workflow run (`/workflows`), send a running command or agent to the background (US-170; screens recorded first, DEC-127): screen parsed before every key, options chosen by label, CLI version in the recorded known-good set, refused while a permission or question dialog shows, never the stop-all chord | PTY | hidden when the version or the screen does not match |
| Version | `claude --version` | exec, once per connection | output format [U] |
| Never used | `~/.claude/jobs/*/state.json` beyond optional summaries; credential store paths (SR-19) | n/a | n/a |

### 4.2 Running commands without injection (AR-51, SR-21)

1. Before the host package is installed: the exec request string is always the fixed `/bin/sh -s`; the script goes on
   stdin; every argument is POSIX single-quoted by the one `ShellQuote` function in `shared-core`; an argument with NUL
   is rejected. This parses the same under bash, zsh, fish and tcsh login shells.
2. After install: exec `${CLAUDE_CONFIG_DIR:-~/.claude}/familiar/bin/familiar-exec` (absolute path resolved at install), which reads NUL-separated argv from stdin and `exec`s
   it (no quoting at all). Its SHA-256 is in the host manifest check (§5.6).
3. File I/O only through SFTP; no file content or secret in any argv (visible in `ps`).

### 4.3 Discovery and compatibility (AR-14, AR-15, PM-37, PM-53, QA-07)

- `claude` path: probe `command -v claude` in plain exec, then in `$SHELL -lc`, then known install dirs; store the
  absolute path and the login-shell `PATH` in the host profile; later commands run as `env PATH=<stored> <abs> …`;
  "Re-detect" and a manual override in the host screen (SPK-11). The host check passes only after the stored command
  ran once in the same non-login exec environment the phone uses (DEC-126; SPK-02 found `~/.local/bin` missing there).
- The host check also shows the user's default permission mode and "No approvals needed" when allow rules or
  `bypassPermissions` mean no `PermissionRequest` fires (DEC-120, DEC-122).
- Compatibility: `claude --version` for messages; **capability probes decide behaviour**. The app ships a
  `knownGood` range and a floor = the oldest version on which the contract suite and SPK-01/SPK-02 pass (DEC-15).
  Outside the range: warn, keep the terminal view working.
- Host OS: Linux supported at M1; macOS "expected, untested"; Windows Later (E-29, SPK-33).

## 5. Hook protocol (AR-17..AR-23, AR-52, SEC-16..SEC-21, SEC-58, DI-31, DI-32)

### 5.1 Events and outputs

| Need | Hook event and matcher | Blocking | Output the hook may print (only after a valid signature) |
|---|---|---|---|
| Tool approval | `PermissionRequest` | yes, only with a fresh lease | `decision.behavior` = `allow` or `deny`; no `updatedInput`; `updatedPermissions` only for "Always allow", and only equal, byte for byte, to a suggestion of the same request that does nothing but allow (SR-13 as narrowed by DEC-198, US-119) |
| Question | `PermissionRequest` for `AskUserQuestion` (DEC-120) | yes, only with a fresh lease | `decision.behavior: "allow"` + `decision.updatedInput` with `answers` |
| Plan review | `PermissionRequest` for `ExitPlanMode` (DEC-120) | yes, only with a fresh lease | `allow` + `decision.updatedInput`, or deny with feedback ("keep planning"); the next mode is applied afterwards by the mode switch (DEC-115) |
| State | `SessionStart`, `Stop`, `StopFailure`, `SessionEnd`, `Notification` | no (`async`) | nothing |

Correlation: `PermissionRequest` has no `tool_use_id` (F7), so the key is `session_id` + `tool_name` + SHA-256 of the
raw stdin bytes for all three kinds. An answer goes to the waiting hook itself, by its request id, so it never depends on which call the dialog shows. Tool and input only join a
request to a row of the chat; two open calls can be equal, so this join
closes a card only when no other open call is equal (US-038.9), never hides a call and never offers an answer (DEC-228). `PreToolUse` is never used to wait: it blocks the tool call, so the computer's
dialog stayed hidden for the whole wait in SPK-01, while under `PermissionRequest` it appeared in 29-45 ms (DEC-120).

### 5.2 Files on the host

| Path | Mode | Holds | Lifetime |
|---|---|---|---|
| `$XDG_RUNTIME_DIR/familiar/` (macOS: the state dir) | 0700, owner checked every run | `lease`, `nonce/<id>`, `payload/<id>` (raw stdin), `decision/<id>`, `cancel/<id>` | Payload deleted when the hook exits or after 1 h; if the dir is missing the hook makes no decision and never recreates it elsewhere (SR-15) |
| `${XDG_STATE_HOME:-~/.local/state}/familiar/events.jsonl` | 0700/0600 | Metadata only: `v`, event id, kind, session id, nonce, input hash, decision, UTC time; never `tool_input` or text; lines < PIPE_BUF | 30 days or 50 MB |
| `${CLAUDE_CONFIG_DIR:-~/.claude}/familiar/hooks/<bundleSha256>/` + `current` symlink | dir 0700, files 0500 | Immutable hook bundle versions; `current` flipped atomically (DI-31); the link and every target must resolve inside `familiar/`, otherwise the hook refuses | Previous version kept for rollback |
| `${CLAUDE_CONFIG_DIR:-~/.claude}/familiar/bin/familiar-exec` | 0500 | Fixed argv helper (§4.2) | Until uninstall |
| `${CLAUDE_CONFIG_DIR:-~/.claude}/familiar/bin/familiar-read` | 0500 | Reviewed read helper (DEC-128, TE-177): user-scope settings through a key allowlist; transcript reads with the attachment allowlist, original offsets kept | Until uninstall; hashed by the drift check |
| `${CLAUDE_CONFIG_DIR:-~/.claude}/familiar/host.json` | 0600 | `hookVersion`, `protocol`, file SHA-256s, `installedAt`, host id | Until uninstall |
| `${CLAUDE_CONFIG_DIR:-~/.claude}/familiar/allowed_signers` | 0600 | Phone approval key (`namespaces="familiar-decision"`) and deny key (`namespaces="familiar-deny"`) per paired phone | Until unpaired |
| `${CLAUDE_CONFIG_DIR:-~/.claude}/trash/familiar-<UTC>/` + `manifest.json` | as the moved files had | A deleted session's own files, moved by the fixed delete script (DEC-114); the same trash familiar-vscode 0.1.7 uses; not browsable (outside the TE-64 allowlist) | Until restored (US-149); Familiar never empties it |
| `${XDG_CACHE_HOME:-~/.cache}/familiar/uploads/<sessionId>/` | 0700/0600 | Prompt attachments (E-24, M3) | 7 days or 200 MB |

**Trust anchors in the protected path (DEC-52).** The documented outcomes per permission mode are: prompted in
`default` and `acceptEdits`; routed to the classifier in `auto` and, per the docs, possibly in `plan`; denied in
`dontAsk`; **allowed in `bypassPermissions`**; and a user may grant "allow edits in the config folder for this
session" at a prompt. So a session in bypass mode, or one granted that permission, can change the anchors: the drift
check (below) is the control for those cases. Since DEC-73 the phone can itself switch a session into bypass when
that session allows it (one confirmation, no biometric; owner risk acceptance), so the residual is Claude Code's own
for `settings.json` plus that phone-initiated window (RK-03).
SPK-07 records every row.

 Every host trust anchor (bundle, `current`, `familiar-exec`,
`host.json`, `allowed_signers`) lives under `${CLAUDE_CONFIG_DIR:-~/.claude}/familiar/`, inside Claude Code's protected `.claude` directory:
writes there are prompted in default and acceptEdits modes, sent to the classifier in auto, denied in dontAsk, and
cannot be pre-approved by allow rules (https://code.claude.com/docs/en/permission-modes.md#protected-paths, read
2026-12-21 by the owner-batch challenge and `sec-aspects`). `CLAUDE_CONFIG_DIR` is resolved once at install and absolute paths go
into the hook entry in exec form. SPK-07 checks the protection per mode and that the anchors survive `claude update`
and transcript cleanup. The spool and lease stay in `$XDG_RUNTIME_DIR` (above) because they change every 15 s.

Files are created with `O_EXCL`/`O_NOFOLLOW` semantics (`set -C` and no-follow checks in `sh`), written tmp + rename.

### 5.3 Lease (AR-18, SR-16, NFR-H1)

The phone rewrites `lease` (expiry epoch inside) over SFTP every 15 s while connected. The hook checks the lease
**first**, with shell built-ins; without a fresh lease it drains stdin and exits (6.5 ms p95 in SPK-05, DEC-124). The hook blocks only when the
lease is fresh; it then waits at most `W` (600 s, decided 2026-12-25; hook `timeout` = `W` + 60 s) for a decision, while the
computer shows its own dialog. With no fresh
lease it exits 0 with no output in ≤ 50 ms p95 (target; SR-16 sets 1 s as the hard ceiling). Every error path is
"exit 0, no output", so Claude Code shows its normal dialog (fail-open, F8); never `onFailure: "block"`.

### 5.4 Signed decision (AR-52, SR-11, SR-12, DEC-03)

```mermaid
sequenceDiagram
  participant C as claude session
  participant H as familiar-hook
  participant P as Spool
  participant A as App
  C->>H: Event JSON on stdin
  H->>H: Hash stdin while writing it once
  H->>P: Payload copy, nonce, index line
  H->>H: Lease fresh? else exit 0
  P-->>A: Index line via exec tail
  A->>P: SFTP read payload
  A->>A: Parse, render card, biometric
  A->>P: Signed decision, tmp then rename
  H->>P: Read decision once
  H->>H: Check with in-memory hash, nonce, expiry, host id
  H->>H: ssh-keygen -Y verify
  H-->>C: Decision JSON on stdout, exit 0
```

**Stdin hash.** The hook reads stdin exactly once and computes its SHA-256 while writing the payload copy
(`tee "$payload" | sha256sum` or `shasum -a 256`), keeping the digest in a shell variable. It never reads
`payload/<id>` back for verification. The payload file exists only so the phone can render the card; if a same-UID
process swaps it, the phone signs the swapped bytes' hash, which differs from the in-memory digest, so no decision is
made. Negative test (TE-24): payload replaced after write, phone signs the replacement ⇒ no decision.

Signed message (SSHSIG) under `familiar-decision`: `v1 · sha256(raw stdin bytes) · nonce · host id · decision ·
sha256(updatedInput) or "-" · sha256(decision stdout bytes) · expiry (≤ 120 s)`. Under `familiar-deny`: `v1 ·
sha256(raw stdin bytes) · nonce · host id · "deny" · expiry`, with no stdout bytes. Keys and namespaces:

| Key | Where | Auth | Namespace | What the hook prints after a valid signature |
|---|---|---|---|---|
| Approval key | Android Keystore, non-exportable | Biometric or device credential **per use** (SEC-03) | `familiar-decision` | The phone-signed stdout (allow, deny with reason, answers, plan approve, keep planning with feedback), only if a byte check finds no `updatedPermissions`, or, for the token `always`, finds exactly the offerable suggestion of this request (second control for SR-13; DEC-198) |
| Deny key | Android Keystore, non-exportable | none (so Deny works from a notification without unlock) | `familiar-deny` | The signed token must be exactly `deny`; any other token fails verification and gives **no decision**. A `deny` token makes the hook print **its own fixed `PermissionRequest` deny constant** (DEC-120); any text is ignored; never an allow (DEC-04) |

The hook checks the in-memory stdin digest, nonce single use, expiry and host id, runs
`ssh-keygen -Y verify -f allowed_signers -I familiar-phone -n <namespace>`, and only then prints. One changed byte in
stdin, a swapped payload file, nonce, namespace, host id or expiry, or a replayed nonce ⇒ no decision; a non-deny token
signed with the deny key ⇒ no decision. Verification cost ≤ 100 ms p95 on the decision path only
(NFR-H3, SPK-04).

### 5.5 Races and lifecycle of a card (AR-22, UX-55)

First writer wins at the hook. The card resolves to "Answered on computer" when the transcript shows the result, a
`PostToolUse`/`PermissionDenied` record lands, or the hook stops waiting; the app writes `cancel/<id>`. When `W` ends
the card becomes "Open in terminal". A computer answer does not end a waiting hook (SPK-01): the hook polls
`cancel/<id>` and traps TERM (sent by `claude stop`); a late decision is discarded and never runs twice (SPK-01 2a).

### 5.6 Install, upgrade, uninstall (AR-23, DI-31, DI-32, SEC-17, SR-14, UX-13, PM-42)

| Step | Rule |
|---|---|
| Consent | A screen lists exactly what changes (files, settings entries), with a dry-run preview; nothing is written before "Install" |
| Backup | The config dir (`${CLAUDE_CONFIG_DIR:-~/.claude}`) is resolved once at install over the SSH session and compared with the login-shell value; a mismatch is shown in the host check and blocks install until the user picks one (test: the SSH session and the login shell export different `CLAUDE_CONFIG_DIR` values ⇒ mismatch shown, no write; equal values ⇒ no warning; TE-28). The phone reads `<config dir>/settings.json` only into memory to merge Familiar's entries: never written to app storage, logs, caches or diagnostics; the consent diff shows only Familiar's entries, and any `env` value or `apiKeyHelper` command in view is masked (canary test in TE-28). The backup `<config dir>/familiar/backup/settings.<UTC>.json` (0600) is written on the host before any edit and is never readable from the phone (TE-64); every later path uses the resolved dir |
| Packaging | Atomic text-level merge into user settings (DEC-121; SPK-06 failed the plugin route): read, insert entries whose command path contains `familiar-hook` as text without re-serialising the rest, write tmp + rename, refuse if the file changed between read and rename. The plugin is used only through `--plugin-dir` for sessions the phone starts. Install also writes the user-scope deny rules for the anchors in both forms `//<home>/.claude/familiar/**` and `~/.claude/familiar/**` (DEC-122) |
| Paths | Absolute paths in exec form; bundle dir 0700, files 0500; SHA-256 recorded in `host.json` |
| Drift | Trust anchors: every bundle file, the `current` symlink target (`readlink`), `familiar-exec`, `familiar-read`, `allowed_signers`, `host.json`, and the Familiar entries in `<config dir>/settings.json`. One `familiar-exec` call hashes all of them (about 6 small files) on connect, **before every approval signature** and on every lease write. Any mismatch blocks cards and signatures for that host and offers reinstall. Second control after the protected path (DEC-52); detection, not prevention |
| Versioning | Every event carries `"v": <protocol>`; the app supports protocol N and N-1; every hook upgrade asks consent per host, showing the diff (AR-41) |
| Uninstall | Removes our entries only and verifies: **our entries removed, every other byte identical** (DEC-121); keeps the backup; one tap from host settings |
| Several phones | `allowed_signers` holds one approval line and one deny line per paired phone, each with a device comment. Pairing another phone shows "New phone paired: <comment>, <fingerprint>" on the existing phones; the drift baseline updates only after the user confirms; reinstall writes only the signer lines the user confirms by fingerprint (TE-161) |
| Session scope | Settings-file hooks reached a running session at project scope (SPK-06); user scope, which the merge route uses, is pending a fake-host check before E-05. Until it passes, the UI keeps "Restart session to enable cards"; sessions started with `--plugin-dir` need a restart after a hook update (DEC-125) |
| Fallback | User declines the global install: per-session `--settings` for sessions the phone starts (AR-48); otherwise terminal view |

Rollback: flip `current` to the previous bundle, or uninstall, which restores Claude Code's normal dialogs at once.

### 5.7 Remote process lifecycle (owner standards §6)

Every command the phone starts on the host runs through one wrapper (TE-20): its own process group (`setsid` where
present, else `set -m` job control in `sh`), a timeout per command class (probes 10 s, search 30 s, feed loop and
tails unbounded but bound to the channel), and a trap that kills the group when stdin (the channel) closes or the phone
disconnects. No orphan `tail -F`, feed loop or search survives a disconnect. The hook exits within NFR-H1 (no lease)
or `W` + 60 s (waiting). The fake host asserts zero leftover processes after every integration test and after a forced
disconnect (TE-132).

## 6. Connection, sessions and transcripts

### 6.1 Connection manager (AR-06..AR-09, AR-12, SEC-09..SEC-11, UX-14, UX-15)

```mermaid
stateDiagram-v2
  [*] --> Idle
  Idle --> Connecting
  Connecting --> Authenticating
  Authenticating --> Ready
  Ready --> Degraded
  Degraded --> Ready
  Degraded --> Backoff
  Connecting --> Backoff
  Backoff --> Connecting
  Ready --> Suspended
  Suspended --> Connecting
  Ready --> Idle
```

| Rule | Value |
|---|---|
| Topology | One SSH connection per host; channels: 1 PTY per attached session, exec for feeds and tails, 1 lazy SFTP |
| Channel cap | 8 per connection (sshd `MaxSessions` default 10, F13); priority PTY > event tail > state feed > visible-session tails > SFTP > search; evict least-recently-viewed tail; "channel limit reached" is a diagnostic |
| Keepalive | `keepalive@openssh.com` every 15 s foreground, 30 s background; dead after 3 missed keepalives (NFR-A3) |
| Reconnect | On `NetworkCallback` loss/gain reconnect at once; else backoff with full jitter 1 s → 60 s; resume PTY, tails from stored offsets, event tail from offset |
| Suspended | Explicit state for iOS and process death; everything is rebuilt from host offsets and spool |
| Auth | Per-device SSH key in Keystore (not auth-bound, so background reconnect works while locked); host key pinned on first use with fingerprint, hard stop on change, no bypass (SR-04); strict KEX, no ssh-rsa SHA-1 or CBC (SR-05); no agent, port or X11 forwarding code path (SR-06) |
| Library | ConnectBot sshlib or sshj, chosen by SPK-03 |
| Bulk transfer | Same connection; a second "bulk" connection only if SPK-09 shows head-of-line blocking |

### 6.2 Session-state feed (AR-11, F4)

One long exec channel runs a host loop (via `familiar-exec`) that calls `claude agents --json --all` every 15 s
foreground / 60 s background and prints a line only when the output hash changes; hook state events in the spool give
sub-second wakeups; a 60 s reconciliation covers hosts without hooks. Host CPU ≤ 0.5 % of one core (NFR-H2).

### 6.3 Transcript (AR-24..AR-26, AR-05, F1, F11)

| Concern | Design |
|---|---|
| Open | SFTP ranged reads backwards in 256 KiB chunks; drop the partial first line; render the last N turns; "load earlier" |
| Live | `tail -c +<offset> -F <file>` on exec through `familiar-read` once installed, which drops non-allowlisted attachment records and keeps the original offsets (DEC-128); commit the offset after the last complete `\n` |
| Replaced file | On reconnect compare SFTP size and a 4 KiB head fingerprint; reload the tail window if changed |
| Path | Resolved from `agents --json` `cwd` + `sessionId` on every feed change (handles `/cd`, forks) |
| Parser | New, tolerant: attachment records only from an allowlist (DEC-128); the active chain is derived from `parentUuid`, and an abandoned branch after a rewind is shown as rewound (the CLI writes no marker, DEC-136); known record types typed, unknown records as a collapsed "unsupported item" chip, unknown fields kept, compatibility table per CLI version; sidechains as subagent rows with type, task, tool count, elapsed and tokens, feeding the read models of §6.6 (Agents panel SC-85, DEC-97); consecutive tool calls grouped with a summary built from tool kinds (DEC-87); compaction as a divider and a context-state event; 1 MiB per-line render cap; O(new bytes), memory O(window) |
| Lag | The transcript may lag the PTY (F11); the PTY is the truth for "now" |
| At rest | No transcript on disk in M1 (SR-44, DEC-11); memory window cache only |

### 6.4 Ownership and attach policy (AR-47, PM-23, UX-32, UX-33)

Read the transcript without attaching. Attach (PTY) only to send, interrupt, use the dialog fallback or open the
terminal. A session open in a VS Code panel or attached elsewhere (detected by `agents --json` + a host `ps` table, as
VSC does) is read-only on the phone, shown as one 40 dp line in the composer slot, not a banner (DEC-82); the phone never stops another client. Concurrent attach is SPK-02. From M2, DEC-147 (conditional on SPK-50) lifts the read-only rule for sessions held by `claude attach` clients, the Familiar 2.0 panel included; the other vendor's panel stays read-only.

### 6.5 Composer (SEC-31, SR-20, UX-36)

Text is typed into the PTY as one bracketed paste + Enter after stripping C0/C1 controls except LF and TAB. `/` and
`@` are typed as text. The composer is one box whose footer holds `+`, `/`, the context ring, the agents chip, model · effort, the clock
(the run clock in M1; the prompt-cache clock from US-164, DEC-146 and DEC-156), the permission mode (the session's own `permissionModes`, DEC-72, DEC-73) and Send or Stop; items overflow into a
vertical ⋮ inside the composer toolbar by priority (clock, model · effort, context ring, `/`; the agents chip never),
measured on mount and resize in O(n) (DEC-79, DEC-91). The text area is at least 48 dp and grows to 40 % of the view, also with the keyboard open. The `/` button, `/` typed at the start of the box, Ctrl/Cmd+K in the box and the ⋮ overflow read one command registry (§6.6); Esc follows DEC-104. Context counts and compaction, per-agent stop and transcript,
workflow runs and the read-only setup views each depend on a spike (SPK-42..SPK-45; DEC-89, DEC-90, DEC-97, DEC-98). Fork from the latest message types `/branch`; rewind, older fork and edit-and-resend use the guarded driver (DEC-127, DEC-136). Bubble states Sending → Queued → Sent (seen in transcript) → Not sent; offline outbox until the
text reaches the PTY. Outbox after a cut (SPK-02, DEC-123): before any byte, the queued text is sent once after reconnect; mid-paste, the computer keeps the delivered prefix in its prompt, so on reattach the app reads the prompt and clears our prefix (Ctrl+U), never appends, and shows "Not sent · Retry" (nothing submits without a tap); after Enter, never resent, marked Sent when the transcript shows it. Password prompts use a secret field that writes only to the PTY (SR-35).

### 6.6 Session read models and registries (DEC-106, DEC-107)

All live in `shared-core`, are fed by the parser and the host feed, update in O(new records) and keep bounded memory.

| Model | Holds | Feeds | Bound |
|---|---|---|---|
| Tool-group timeline | Consecutive tool calls with a summary in our words; a running group stays expanded | Chat (DEC-87, DEC-95) | Window of the chat list (§6.3) |
| Agent registry (TE-171) | Main session and subagents as a tree: status, title, elapsed, current action, tokens; background shell tasks | Composer agents chip (live count), row line 3 "· N agents", Agents panel SC-85 | Finished agents beyond 10 folded; at most 200 agents kept per session, oldest finished dropped first |
| Workflow registry (TE-172) | Runs with phases and their agents (an agent of a run is never a top-level row), status, result | Workflow group, Agents panel Workflows section, SC-98 | At most 20 runs per session |
| Context state (TE-172) | Used, limit and threshold tokens; compaction FSM below | Context ring, SC-88, compaction divider | O(1) |
| Command registry (TE-173) | Sections, the session's slash commands, icon and enabled state per entry | Command menu SC-22, composer ⋮ | O(entries); filter O(n) per keystroke |

```mermaid
stateDiagram-v2
  [*] --> Idle
  Idle --> Compacting
  Compacting --> Compacted
  Compacting --> Failed
  Compacted --> Idle
  Failed --> Idle
```

While the state is Compacting nothing can be queued behind it (DEC-90). The phone adds no compact-before-send step: the
CLI compacts at turn start (SPK-43, DEC-135). The threshold shown is the CLI's own auto-compact window, read per model. Every control that acts on these models appears only when its capability flag (§15) is true.

## 7. Files (AR-27..AR-31, RD-01..RD-40, SEC-24..SEC-30, SEC-35, SEC-36)

| Concern | Design |
|---|---|
| Transport | SFTP for list/stat/read/write/rename; exec accelerators (`git ls-files -co --exclude-standard`, `rg`, `sha256sum`) only after a capability probe (RD Q5 b) |
| Listing | One Explorer tree that shows everything (DEC-81): dotfiles shown, git-ignored entries dimmed (from `git ls-files -co --exclude-standard` vs the readdir), no hidden or ignored toggle; paginated readdir (500 per page); symlink loop guard; locked entries shown; git status, branch and ahead/behind from TE-164 |
| Detection | Phone-side, first 64 KiB: in-house magic-byte table, NUL ratio and UTF-8 validity, charset ladder (BOM → UTF-8 → UTF-16 heuristics → platform detector [U] → Latin-1 read-only); extension only as tiebreaker; most restrictive renderer for polyglots (SR-25) |
| Caps | Text view range-read and virtualised (any size); highlight ≤ 1 MiB; **edit ≤ 256 KiB** (read-only above, DEC-12); Markdown ≤ 1 MiB; HTML preview ≤ 2 MiB; CSV edit ≤ 5 MiB and ≤ 10,000 rows (read-only grid above either, DEC-117); image decode bounds first, reject > 50 MP; hex of the first 64 KiB for unknown binaries |
| Decoding | Every native decode of untrusted bytes (images from M1; PDF, media thumbnails, notebook PNG from M3) runs in an on-demand `android:isolatedProcess` service behind `ImageDecoderPort` (SR-45, DEC-55, TE-140): input only as a size-capped `ParcelFileDescriptor` or `SharedMemory`, bounds first, > 50 MP rejected in the service, 5 s decode limit, dimensions re-validated in the app, service unbinds after idle (0 idle memory; cost measured by SPK-37) |
| HTML/SVG | WebView with JavaScript off, network blocked, file/content access off, no JS interface, every request intercepted and denied, navigation blocked (SR-22); no "allow scripts" toggle (DEC-13) |
| Markdown | Native renderer, raw HTML as text, no remote images (SR-23) |
| Save | Precondition size + mtime + SHA-256 at open; re-check before save; conflict sheet on change; temp file in the same dir, `fsync@openssh.com`, copy mode bits, `posix-rename@openssh.com` (SPK-26); encoding, BOM, EOL and final newline preserved |
| Scope | Config-dir allowlist (SR-19): inside the config dir only `projects/**` (transcripts) and `familiar/**` **except `familiar/backup/**`** are readable; everything else there is refused in list, preview, transfer and search; `~/.claude.json` and `<config dir>/.claude.json` are refused by name (account details, MCP configuration); matched on the host-side `realpath` after resolving symlinks and `..`, for both the resolved and the default config dir (TE-64); ask before following a symlink outside the project (SR-28). User-scope settings are read only through the helper's key allowlist, and transcript attachment records outside the allowlist (`instructions`, `prompt_snapshot`, environment) are dropped on the host and again in the parser (DEC-128) |
| Leaving the app | Only "Save a copy" through the system picker (DEC-14); session export as "Copy as text" (≤ 1 MiB) or "Save as Markdown file" through the same picker, streamed in chunks (DEC-109); no `ACTION_VIEW`, no share sheet through M3 except the one text share of DEC-116 (public key line and its install command) |
| Edit while a session works | Edit opens at once with a toast; the save-time conflict check is the guard, no blocking dialog (DEC-110) |

## 8. Phone data, keys and lock (AR-32..AR-34, SEC-01..SEC-08, SEC-39..SEC-44, SEC-57)

| Item | Design |
|---|---|
| Store | One DB (Room KMP or SQLDelight, chosen in E-01 by `dependency-evaluation`) for profiles, session cache, offsets, events, notification log, approval log and bookmarks (session id, message key, created time; no message text, DEC-109); DataStore for settings |
| Keys | SSH key (no user auth), approval key (auth per use), deny key (no auth, deny-only); all generated in Keystore, non-exportable; algorithm per minSdk (Ed25519 on API 33+ subject to the Android 13-16 alias bug, else ECDSA P-256; SPK-03); **no private-key import or export in M0-M3** (DEC-10; import is E-41, Later) |
| Pairing | `authorized_keys` line with `restrict,pty` and a device/date comment (SR-03); optional one-time password bootstrap that appends it, host key pinned first, password never stored (DEC-09, SEC-06) |
| App lock | BiometricPrompt (strong or device credential), on by default, 5 min grace (SR-07); every approval needs its own biometric |
| Screens | FLAG_SECURE always on approval cards and secret fields; a setting (default off) for chat, terminal, preview (DEC-05); recents screenshot off on API 33+ |
| Backup | `allowBackup=false`, `dataExtractionRules` exclude all (SR-08) |
| Caches | Under `cacheDir`: previews 100 MB LRU, thumbnails 20 MB, logs 5 MB ring (≤ 1 MiB per SR-31 for the redacted ring); transcript memory only in M1 |
| Other | Sensitive clipboard flag + 60 s clear (SR-33); no-personalised-learning IME flag (SR-34); obscured-touch filter on approval screens (SR-36); only the launcher activity exported (SR-37); permission allowlist checked in CI (SR-38) |

## 9. Notifications and background (AR-36..AR-38, SEC-14, SEC-46, UX-57..UX-64)

Pipeline: spool events + feed diffs + end-of-turn → `EventNormalizer` → dedupe by event id, coalesce per session 5 s →
`RuleEngine` (per host/session mute, kinds needs-input/approval/completed/failed) → `Notifier` (channels:
Approvals high, Completed default, Connection low/ongoing). Approval notifications carry **Deny** (deny key, no unlock)
and **Open** (unlock → app lock → full card); never Allow (SR-09). The FGS type is `specialUse` with a subtype
explanation, started only from a user action, kept while a session is working or waiting plus 10 min (default policy B,
DEC-16), never at boot, `onTimeout` handled. Doze survival and OEM killers are SPK-08.

## 10. Update pipeline (DI-01..DI-44, SEC-47..SEC-51, SR-39..SR-41, PM-44..PM-48)

### 10.1 Release

```mermaid
sequenceDiagram
  participant O as Owner
  participant G as GitHub
  participant B as Build job
  participant V as Verify job
  participant T as Offline signing keys
  O->>G: Push tag v*
  G->>B: Build unsigned APK, SBOM, tests
  G->>V: Rebuild on second runner, compare
  B->>G: Attest unsigned APK and SBOM
  O->>G: Download unsigned APK and attestation
  O->>O: Verify attestation repo, workflow, commit, digest
  O->>T: Sign APK and manifest offline
  O->>G: Upload signed APK and update.json
  G->>G: Publish immutable release
```

Two offline keys (DEC-21, DI-19): the **APK signing key** (an algorithm `apksigner` supports) and a separate
**Ed25519 manifest key**, each generated offline and kept in 2 encrypted offline backups. The second-runner rebuild
runs in the same CI trust domain, so it is a consistency check, not independent evidence; the owner's script (TE-72)
therefore verifies the attestation against this repository, the signer workflow file and the tag's commit, and checks
that commit equals the tag the owner reviewed. The owner first installs the exact signed build on the
owner's own phone (local-deploy-first rule), then publishes.

### 10.2 Manifest `update.json` (signed, DEC-17)

| Field | Meaning |
|---|---|
| `schema`, `channel` | Format version; channel `stable`, `pre` (GitHub pre-releases for acceptance demos; DEC-66) or `beta` (the separate beta package, DEC-38). **One acceptance rule:** a build accepts a manifest only if its channel is in the build's accepted set: the stable package accepts `stable` always and `pre` only while Settings → "Receive pre-releases" is on; the beta package accepts `beta`. With `pre` on, the app fetches and verifies the stable manifest too and applies the union of both `blocked[]` lists and either manifest's `halt`. A manifest whose APK package differs from the running app is refused (TE-75) |
| `versionCode`, `versionName`, `minSdk` | Target release |
| `apks.<processor type>` with `url`, `size`, `sha256`, `signerCertSha256`, `packageName` | One file per processor type (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`; `universal` in debug builds), changed on 2026-12-25; the phone takes the first type it supports. Download and checks; `signerCertSha256` must equal one pin **embedded in the app**; the manifest can never add a pin |
| `issuedAt`, `validUntil` | `validUntil` ≤ issuedAt + 90 days; expired = staleness warning, never a block; a stale manifest still allows install of a newer verified APK |
| `halt` | `true` stops all installs until a later manifest clears it; precedence `halt` > `blocked[]` > normal |
| `blocked[]` | versionCodes known bad; running one triggers an urgent update prompt |
| `notesUrl` | Release notes |
| `signature` | Detached Ed25519 signature by the manifest key; the app embeds the manifest key set {current, next} for rotation (TE-100 drill); format chosen in E-17 (SPK-36) |

### 10.3 On the phone

Update FSM (sealed states): Idle → Checking → Downloading → Verified → WaitingForSafeMoment → Installing → Done, or
Failed(typed reason). "Updater enabled" is a persisted setting whose default comes from the build flavour (GitHub flavour:
on, disclosed in onboarding and the privacy notice, with a switch; DEC-35, DEC-61). The app holds an ordered list of
manifest URLs (one entry, GitHub, until a mirror is approved; DEC-57) and tries them in order; every manifest is
verified the same way. Check at launch and daily (WorkManager, `If-None-Match`); verify the manifest signature against
the embedded key set, `halt`, `validUntil`, higher `versionCode`, `blocked[]`; download resumably (Range/If-Range;
Wi-Fi only by default); verify SHA-256 and the embedded signer pin; wait until no approval card is pending and no
draft is unsent; open a `PackageInstaller` session that needs **at most one system confirmation** (SR-40; never silent
through M3); after `MY_PACKAGE_REPLACED` restart the FGS, reconnect, check the host hook protocol. Rollback = forward
hotfix plus `blocked[]`/`halt` (Android refuses downgrades). Silent install stays designed but off until reproducible
builds and a hardware-held key are proven (SR-47, SR-48).

## 11. Observability without a backend (AR-40, PM-34..PM-36, SR-31)

Structured local log ring (JSON lines, UTC, correlation ids per connection, channel and event), host hook log (1 MB
ring), on-device usage counters (PM-35), `ApplicationExitInfo` reasons, and a user-initiated "Export diagnostics" zip
(≤ 2 MB, delivered through "Save a copy") with versions, probe results and the last 1,000 redacted lines: no prompt
text, file content or tool input; paths removed; host names as aliases; token shapes masked; no logcat in release builds.

Problem record (US-210, DEC-178): a second, smaller store for "Report a problem", holding catalogue codes, counts and
times only (40 entries, 7 days). Never recorded: chat or prompt text, tool input or output, file names or contents,
paths, session titles, computer labels, host names or addresses, user names, keys, fingerprints, passphrases, tokens,
push endpoints, pairing codes, Wi-Fi or device names, exception messages (class names only) and URLs. The report is
built on the phone and leaves it only through a link, the clipboard or a file the user chooses.

## 12. NFR budget: the only budget table in the plan

Other files cite these IDs; where a file restates a number for readability it must equal this table. **Target** is the
design goal; **Hard cap** is the gate that fails a change on the real reference device (TE-81, TE-133). Both columns
use the same conditions as the Attribute column. Once SPK-16 gives a stable baseline, each gate freezes at measured
baseline + 10 % or the hard cap, whichever is lower (DEC-18). Numbers marked [U] are confirmed by the named spike on
the reference device (the owner's phone, read on M0 day 1; DEC-51).

| ID | Attribute | Target | Hard cap | Measured by |
|---|---|---|---|---|
| NFR-P1 | Cold start to host list | ≤ 500 ms median | ≤ 800 ms p95 | Macrobenchmark `StartupTimingMetric`, baseline profile |
| NFR-P2 | Tap session to first chat render (connected, LAN) | ≤ 1.0 s p50 | ≤ 2.0 s p95 | Trace sections, 30 runs |
| NFR-P3 | Same with a 50 MB transcript | ≤ 1.0 s p50 | ≤ 2.0 s p95 | SPK-10 synthetic transcript |
| NFR-P4 | Cold connect to first exec, p50 (LAN; Tailscale over LTE) | ≤ 1.5 s LAN; ≤ 2.0 s Tailscale over LTE [U] | ≤ 2.0 s LAN; ≤ 3.0 s Tailscale over LTE [U] | Connection-manager phase timestamps |
| NFR-P5 | Host event to approval notification | ≤ 2 s p95 awake | ≤ 10 s p95 in Doze with FGS [U, SPK-08] | Host `ts` vs `Notification.when`, clock offset per connection |
| NFR-P6 | PTY echo during a 50 MB download | ≤ 100 ms p95 | ≤ 150 ms p95 | SPK-09 |
| NFR-P7 | Transcript write on the host to render on the phone (connected, awake) | ≤ 1 s p95 | ≤ 2 s p95 | Host write timestamp vs render trace, 30 samples |
| NFR-P8 | Hook event written to approval card shown (connected, awake) | ≤ 1 s p95 | ≤ 2 s p95 | Spool `ts` vs card first frame |
| NFR-P9 | Signed decision written to tool run started on the host | ≤ 2 s p95 | ≤ 5 s p95 | Decision file mtime vs `PostToolUse` timestamp |
| NFR-R1 | Foreground RAM, one session attached | ≤ 80 MB PSS | ≤ 120 MB PSS | `dumpsys meminfo` after 5 min |
| NFR-R2 | Background RAM with FGS, 3 watched sessions | ≤ 40 MB PSS | ≤ 45 MB PSS | same, 10 min after backgrounding |
| NFR-R3 | Background idle CPU with FGS | ≤ 0.5 % over 10 min | ≤ 1 % over 10 min | `dumpsys cpuinfo` sampling |
| NFR-R4 | Battery with FGS, screen off (idle connected; one working session) | ≤ 0.7 %/h idle; ≤ 1.5 %/h working [U] | ≤ 1.0 %/h idle; ≤ 2 %/h working [U] | `batterystats`, 2 h runs |
| NFR-R5 | Background network when idle | ≤ 50 KB/h | ≤ 100 KB/h | `dumpsys netstats` per UID |
| NFR-R6 | Frames while chat streams 20 lines/s | P90 ≤ 12 ms, P99 ≤ 20 ms, janky ≤ 1 % | P90 ≤ 16 ms, P99 ≤ 32 ms, janky ≤ 2 % | `FrameTimingMetric` with fake-host stream |
| NFR-R7 | APK size | ≤ 12 MB per-ABI download (DEC-19) | ≤ 15 MB per-ABI | `apkanalyzer` in CI (TE-74) |
| NFR-R8 | List scroll frames (Sessions list, file tree, CSV grid, diffs) | P90 ≤ 16 ms | P99 ≤ 32 ms, janky ≤ 2 % | `FrameTimingMetric`, scripted fling |
| NFR-R9 | Editor keystroke-to-frame at 256 KiB | ≤ 33 ms p95 | ≤ 50 ms p95 | SPK-25 method |
| NFR-R10 | Widest layout (1280 dp, two panes, one session attached) | RAM and frames within NFR-R1 and NFR-R6 targets | within NFR-R1 and NFR-R6 hard caps | TE-155 widest-layout check |
| NFR-H1 | Hook overhead, no lease | ≤ 50 ms p95 | ≤ 1 s (SR-16) | 100 invocations on the owner's workstation (SPK-05) |
| NFR-H2 | Host CPU of the feed loop | ≤ 0.25 % of one core | ≤ 0.5 % of one core | `pidstat`, 10 min |
| NFR-H3 | Hook decision path | ≤ 50 ms p95 | ≤ 100 ms p95 | SPK-04 |
| NFR-A1 | Event delivery | 0 lost metadata records across disconnects ≤ 30 days | same | Fault-injection suite |
| NFR-A2 | Reconnect after network change | Ready ≤ 2 s p50 | Ready ≤ 5 s p95 | SPK-08 |
| NFR-A3 | Dead-link detection | 3 missed keepalives | ≤ 45 s foreground, ≤ 90 s background | Toxiproxy half-open cut (TE-09) |
| NFR-S1 | Save safety | 0 torn writes; 100 % conflicts detected | same | 200-iteration concurrent-writer test |
| NFR-O1 | Logs | ≤ 5 MB ring, export ≤ 2 MB | 0 secrets in exports | `sensitive-data-scan` patterns on exports |
| NFR-D1 | Mobile data watching one active session | ≤ 2 MB/h | ≤ 5 MB/h | on-device per-host counter |

## 13. Test strategy (QA §2, QA-01..QA-37)

| Level | Covers | Runs |
|---|---|---|
| Static | format, lint, warnings as errors, complexity, licence and dependency records, pinned action SHAs, `iosArm64` compile, APK size, 16 KB alignment, permission allowlist (TE-119, TE-122, TE-74) | every task |
| Unit (shared) | parser, state mapping, detector, encoding/EOL, `ShellQuote` fuzz, manifest verifier, decision builder, escape filter, redactor; productised corpora (TE-129); coverage gate (TE-123) | end of epic |
| Unit (Android) + Compose UI | ViewModels, services, every screen state at 3 font scales, RTL, dark (TE-128); the screenshot matrix (TE-155: shared width set, 304 goldens at M1, 384 at M2) | changed screens on PR, all nightly; end of epic |
| Integration | SSH client vs 3 pinned sshd versions + extended `fake-claude.js` and fake attach TUI (TE-07); canary/proxy (TE-125); fake update server (TE-126); zero leftover processes (TE-132) | end of epic |
| Contract | `agents --json` and hook payloads vs pinned real `claude` floor and latest; docs watch; stub drift (TE-130) | nightly, standing |
| E2E | 5 journeys on emulators at API 33/34/36 (DEC-51) with phone, foldable and tablet profiles (TE-10), Toxiproxy chaos and Doze variants; resize/fold and keyboard/mouse journeys (TE-155) | end of epic for its journey; nightly matrix |
| Device | start, frames, PSS, battery, 60 min screen off, OEM, IME, TalkBack | release gate on the reference device, run from the owner's workstation (TE-133) |
| Security | escape corpus, hostile HTML/SVG canary, spoofed cards, payload swap, deny-key misuse, secret canary, update tamper | end of the owning epic; repeated at the release gate |

## 14. iOS-readiness rules (AR-42, DI-46..DI-48, RD-39, E-34)

1. No Android or JVM type in `shared-core`/`shared-host`; `iosArm64` compile in CI from M0 (TE-04).
2. Android FGS is an optimisation, not a correctness dependency: every state is rebuildable from host offsets, the
   spool and the feed after `Suspended`.
3. Signing, secrets, notifications, file picking and installing updates are ports; the iOS app supplies Keychain
   (Secure Enclave P-256 for the approval key), local notifications, and no updater (App Store/TestFlight, DEC-20).
4. Approval notifications on iOS while backgrounded are a documented limitation without remote push (follows from
   "no backend, no push"; DEC-62).
5. UI strings, layouts and icons are not shared; copy keys are (E-26).

## 15. Agent-adapter seam (AR-50; second adapter is Later, E-35)

M0 builds only the seam (TE-03, TE-23; 0.5 – 1 ideal day): `AgentHost` in `shared-host` with `listSessions`,
`attach`, `transcriptSource` + parser, `approvalChannel`, `sendMessage`, `stop`/`remove`/`resume`, and a capability
set (`jsonSessionList`, `queueMessage`, `approvalHooks`, `transcriptFormat`; from the prototype acceptance also `contextCounts`, `agentStop`, `agentTranscript`, `backgroundTasks`, `workflowRuns`, `workflowStop`, `forkRewind`, `setupRead`, `setupWrite`, each false until its spike SPK-41..SPK-46 records a mechanism; DEC-106; per the 2026-12-21 results all are filled, `agentStop`, `workflowStop` and `forkRewind` (older messages) through the guarded driver and only for a known-good CLI version, `workflowRuns` behind a layout probe, and plan-usage bars stay off until proven, DEC-133). Identifiers (modules, packages, classes,
resource ids) never name an agent; user-visible copy such as "works with Claude Code" comes from strings supplied by
the adapter (LC-29). One implementation, `adapter-claudecode`, holds the §4.1 contract and its conformance corpus. A
second adapter is E-35 with its own spike (Codex CLI has no documented JSON session list, AR-50) and is gated by
DEC-45 and counsel L-03.

## 16. Rollback by component

| Component | Rollback |
|---|---|
| Host hooks | Flip `current` to the previous bundle, or uninstall (restores normal dialogs at once); settings backup kept |
| App release | Forward hotfix + `blocked[]` in the manifest; no downgrade on Android |
| Manifest | Re-publish the previous signed manifest with a new `issuedAt` (signature valid, versionCode check prevents downgrade) |
| Phone data migrations | Versioned DB migrations with tested down paths before each release; profiles and keys never migrated off-device |
| Shared corpus | Pinned by commit in both repos; a corpus change lands with both runners green |
