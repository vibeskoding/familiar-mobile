# Familiar for Mobile: user stories and acceptance criteria

- Owner: `plan-pm`. Revision: 2026-12-22, round 9 (owner feedback batch and parity with Familiar for Visual Studio Code 2.0, DEC-138..DEC-181; round 8: real-CLI spike results, DEC-120..DEC-137; prototype accepted as the UX source of truth, DEC-100; owner design decisions DEC-69..DEC-99 and prototype alignment DEC-100..DEC-119). Status: plan. Grouped by the epic IDs in `04-epics.md` (plan-tl).
- UX source of truth: the HTML prototype in `prototype/` (SPEC.md screens SC-01..SC-98; SC-99, the side question, SC-100, the diagram viewer, and SC-101, the code theme picker, are on the prototype branches of 2026-12-22 that are being merged, DEC-138; ACCEPTANCE.md checks, PARITY.md
  deliberate differences), built in GitHub PR #2 of `vibeskoding/familiar-mobile` and accepted by the owner on 2026-12-21
  ("the prototype is good enough"). Where a story and the prototype differ, the story was amended to the prototype; the
  few open differences are listed with the story that carries them.
  Technical items (TE) are in `04-epics.md`, spikes (SPK-nn) in `06-spikes-raid.md`, decisions (DEC-nn) and owner
  questions (OB-nn) in `07-decisions.md`, NFR budgets in `02-architecture.md` §12. The milestones M0-M4 and Later are
  defined in `03-milestones.md`.
- Every story traces to aspect IDs (PM-, UX-, SC-, AR-, SEC-, RD-, QA-, DI-, LC-) and security requirements (SR-nn,
  `aspects/security.md` §4, including the 2026-12-21 deny-key update to SR-11/SR-12). Aspect files carry their own
  release tags; this plan maps them to milestone IDs and does not reuse them.

## 0. Conventions

### 0.1 Story template

| Field | Content |
|---|---|
| Header line | milestone, then size, aspect IDs, SR IDs, dependencies, test levels, each separated by "\|" |
| Statement | "As a … I want … so that …" |
| Out of scope | What the story does not do, with the story or milestone that does it |
| Acceptance criteria | `US-nnn.k`, Given/When/Then. Default gate `[story]`; tagged `[release]` (device gate, soak, OEM) or `[field]` (multi-day owner use) when it cannot run in the story's end-of-unit run |
| Common criteria | The CAC-nn rows of §0.2 that apply |
| Engineering standards | Implicit in every story: `familiar-mobile/CLAUDE.md` §"Engineering standards" §1-§7 (layering and patterns, tests, no bad logic, schema, no zombie processes, footprint). Checked by the DoD (§0.4), not repeated per story |

- **Sizes** (ideal days, agent-assisted; same scale as plan-tl): **S** 0.25-0.5, **M** 0.5-1.5, **L** 1.5-3. Anything
  above 3 d is split. Sizing rule (agreed with plan-tl 2026-12-21; `04-epics.md` §2): a story's size includes every TE
  that `04-epics.md` marks "Counted in US-nnn" for it. TEs marked "P" (platform, no story) are added at epic level.
  Epic size = sum of its story sizes + sum of its P TEs.
- **Order:** sections follow epic IDs. The build order is in `04-epics.md`. M0 is E-01, E-02, E-19. M1 is E-03, E-04,
  E-15, E-05, E-06, E-11, E-07, E-10, E-08, E-09, E-12, E-13, E-14, E-17, E-16, E-18. No story depends on a story or TE
  of a later epic in that order (DoR R3).
- **One milestone per epic:** an accepted epic is never reopened, so every story's milestone equals its epic's.
- **Test levels:** **U** unit (shared `commonTest` or JVM); **C** Compose UI test on the JVM; **I** integration on the
  fake host (embedded SSH server plus the pinned sshd container with the stub `claude`, TE-07); **E** E2E on emulators;
  **D** device checklist on the reference phone (the owner's phone, read on M0 day 1, DEC-51); **S** security negative test from `aspects/quality.md` §7
  (AC1-AC12). CAC-ADAPTIVE adds a C test to every UI story, whatever its header lists.
- **Default environment** (QA-33 R3), unless an AC says otherwise:
  - Emulators at minSdk 33 (DEC-51; the phone's level, at worst 31, if the preset fallback applies), 34 and 36, plus
    the reference phone.
  - The fake host is Linux.
  - Claude Code runs at the floor and the latest version of the compatibility table (DEC-15).
- **Units:** sizes in bytes use KiB and MiB (1 MiB = 1,048,576 bytes). Times are in ms or s with a percentile and a run
  count. Budgets cite NFR IDs from `02-architecture.md` §12 instead of repeating numbers.
- **Verification per AC** (QA-33 R8): each AC is verified at the story's listed levels. Where an AC names a level in
  brackets, for example "(I)", only that level verifies it.

### 0.2 Common acceptance criteria (CAC)

A story that lists a CAC must pass it in addition to its own ACs.

| ID | Rule (Given/When/Then) | Verified by |
|---|---|---|
| CAC-A11Y | Given the screen with TalkBack on, at font scale 100 %, 130 % and 200 %, in light and dark: every control has a spoken label and a role; focus order follows the visual order; no text or action is clipped (code and tables scroll sideways); touch targets are 48 dp or more in the Normal density; in Compact the rows of 32, 36 and 40 dp are a known exception the user chooses, never under the 24 dp of WCAG 2.2 AA (DEC-248); text contrast is 4.5:1 or more and UI contrast 3:1 or more; no state is shown by colour alone (UX-77, PM-54, QA-22, DEC-34) | C at 3 scales with the a11y and golden harness (E-02); D TalkBack walk-through `[release]` |
| CAC-STATES | Given the screen's remote data, then each state has a defined view: empty (first use and no results), loading (skeleton only after 300 ms), error (cause plus Retry), offline (cached data plus "Updated hh:mm"), reconnecting, stale and partial. No state shows a blank screen or a spinner longer than the operation timeout (UX-75, UX-76) | C per state |
| CAC-TEXT | Given names, paths, prompts and messages with NFC and NFD forms, emoji with ZWJ, CJK, Arabic and Hebrew, then they are stored, sent and shown byte-identical. In trusted chrome (titles, cards, labels, notifications) bidi overrides, zero-width and C0/C1 characters show as visible escapes; in prose, code and their copies a joiner (U+200C, U+200D) that spells a word of a joining script stays (UAX #31), in a tool input or a card it is always seen; and text longer than the view is truncated with an ellipsis and full text one tap away. RTL locales mirror the layout (SR-10, SR-27, QA-26) | U fixtures; C pseudo-locale and RTL |
| CAC-TIME | Given times from the host (UTC in data), then they show in the device time zone with relative age ("2 min ago"). Tests pass with an injected clock and the zone set to Asia/Jakarta (+07:00), America/New_York (on a DST change day) and UTC | U with the clock and zone harness (E-02) |
| CAC-HOST | Given more than one saved computer, then every screen, notification, terminal view and card shown outside its session, bound to a computer, shows its label and monogram (inside a session the card omits them, DEC-80; SR-43, UX-03) | C, E |
| CAC-LOG | Given the story's code paths run, then the local log contains no prompt text, tool input, file content or token-shaped string (SR-31) | U redactor test plus a canary run (QA-30) |
| CAC-BUDGET | Given a hot-path change, then the NFR gates of `02-architecture.md` §12 do not regress beyond tolerance (DEC-18). The PR-level APK size and 16 KB alignment gate applies from the first PR; device gates apply once their TE exists (QA-33 R11) | CI size gate; device gate `[release]` |
| CAC-ADAPTIVE | **Applies to every story with a UI, from M1 on, without being listed.** Given the screen at every width and height of the shared test set, in portrait and landscape, folded and unfolded, in split-screen and a desktop window, then rules (a)-(j) of §0.2.1 hold (owner requirement 8; `familiar-mobile/CLAUDE.md` §8) | A C test over the 16 cells of the shared test set (8 widths × 2 heights, §0.2.1), two kinds. The 12 matrix screens of TE-155 get golden screenshots (DEC-67). Every other UI screen gets a layout-assertion test with no golden: every control's bounds lie inside the window, no text node reports overflow, nothing lies in a fold, and navigation follows rule (d). Plus E resize and fold on the foldable emulators (TE-155, SPK-40) and a keyboard attach/detach and mouse test (TE-158) |
| CAC-COMPACT | **Applies to every story with a UI, from M1 on, without being listed.** (The name is historical: since DEC-240 it covers **both densities**.) Given any screen in **Normal** (the default) and in **Compact**, then: every size equals the active column of `docs/design/ui-standard.md` §3, and the two show the same content in the same places (Normal / Compact: body 16 / 14 sp, meta 14 / 12.5 sp; buttons 40 / 32 dp visual, both with a 48 dp hit area; text fields 56 / 48 dp; one-line list rows 48 / 36 dp, menu and picker rows 48 / 40 dp on touch and 40 / 32 dp with a pointer, sheet and popup heads 56 / 44 dp; toolbars 48 / 36 dp; one app bar height of 60 / 48 dp at every width and 48 / 40 dp at compact height; icons 20 / 16 dp in rows and menus, 24 / 20 dp in bars; card padding 16 / 12 dp; type, size and colour from tokens only; a selected item is marked once (DEC-247); 8 px radius on boxes only (cards, composer, popovers, chips, buttons), square list rows and square start-edge accent bars, `50%` only for dots and avatars of 8 px or less; no decorative chips and no letter badges; ghost icon buttons, no bordered icon boxes); below 840 dp a control is icon-only when the icon carries the meaning, with the word in its tooltip and accessible name, while values (counts, %, times, model) show whenever they fit; the same thing sits in the same place on every screen (back and title left; actions right as primary, view toggles, ⋮ last; every ⋮ named "More actions"); sticky means section headers and toolbars; in the session screen the app bar and the composer **float** over a full-height transcript (US-176, DEC-151, owner requirement 2026-12-22) and take no layout space, and besides them only the scroll buttons and snackbars float (no FAB); pickers are centred popup modals and short action menus anchored popovers; every menu item, settings row, option row and sheet action has a leading icon from the central map; every screen is a fixed app bar (floating in the session screen, US-176), at most one fixed sub-bar of 48 / 36 dp or less, and exactly one vertical content scroller in which every parent section header is sticky (horizontal scroll inside is allowed; overlays are their own layer); no visible scrollbars; a tap on the status bar or on the app-bar title or empty area scrolls a list or page to the top (the chat: US-140); at most one banner per pane, one quiet line of 40 dp or less directly under a bar, the rest behind "+N" (DEC-74, DEC-75, DEC-76, DEC-80, DEC-83..DEC-85, DEC-93, DEC-94, DEC-96, DEC-99, DEC-240..DEC-249; the 4 px radius of DEC-82 is superseded by DEC-93) | Layout-assertion C test per screen, in both densities: nested vertical scrollers = 0, only radius tokens, fixed chrome within budget (Normal / Compact: 60 / 48 dp on phone lists; 108 / 84 dp in the sidebar header, its 60 / 48 dp row plus the 48 / 36 dp search row, +40 / +32 dp while the not-connected footer line shows); icon lint fails any visible item without an icon (TE-165); TE-155 goldens |
| CAC-HUMAN | Given any code path that sends text to a session or answers a dialog, then it runs only because of a user action in that moment: a tap, a send or a biometric. Familiar has no scheduled, repeated, generated or rule-based prompts or approvals (LC-28, DEC-45). The one exception is the single `/compact` after "Prompt is too long" (DEC-199, US-218.5). Test: the host-command log of a 30-min idle run with sessions waiting shows 0 sends and 0 answers (I) | I, code review |

### 0.2.1 CAC-ADAPTIVE rules

**Width classes** (agreed with plan-tl; same as TE-154 and `02-architecture.md`):

| Class | Width |
|---|---|
| Compact | < 600 dp |
| Medium | 600-839 dp |
| Expanded | 840-1199 dp |
| Large | ≥ 1200 dp |

A compact height is < 480 dp. Two panes start at 840 dp everywhere.

**Shared test set** (CAC-ADAPTIVE and the TE-155 goldens): widths 360, 599, 600, 839, 840, 1199, 1200 and 1280 dp, by
heights 400 dp and the device default.

**Rules:**
- (a) Layout follows the window size class, never the device type (LS-01).
- (b) No letterboxing, and no orientation or resizability lock (LS-02).
- (c) Chat and forms are capped at 720 dp wide and bottom sheets at 640 dp, centred. Buttons are never full width and are as wide as their label plus padding (LS-03, DEC-163).
- (d) Navigation: the Sessions list is a permanent 320 dp sidebar from 840 dp (collapsible to a 64 dp icon rail with Ctrl+B)
  and the home screen below 840 dp, where it opens as a modal drawer inside a session by an edge swipe. There is no
  bottom bar and no rail of destinations at any width or height; Computers and Settings sit in the list header or its ⋮
  menu (DEC-69, superseding the former bottom bar and rail rule; LS-04; hand-rolled in M1).
- (e) No control lies within the bounds of a separating fold. A single-pane screen on a vertical separating fold uses the
  right side (LS-10).
- (f) The screen works at the 300 × 360 dp minimum window. Below 480 dp height the app bar is 40 dp and the composer shows
  one text line plus its footer: check it in the 400 dp screenshot (LS-17).
- (g) In split-screen and in an unfocused window, the screen keeps updating (LS-16).
- (h) A hardware keyboard reaches every action by Tab and arrows, with a visible focus ring of 3:1 contrast or more.
  Attaching or detaching it needs no relaunch, and basic editing shortcuts work (LS-21, LS-22, LS-23).
- (i) Mouse or trackpad click, select and scroll work (LS-26 basic). Touch targets stay 48 dp (LS-27).
- (j) A list pane collapses to one pane when it would be narrower than the width of 24 `0` glyphs of the body text style
  at the current font scale (LS-35).

State across size and configuration changes is US-136. Multi-pane layouts are US-134 (M1) and E-36 (M2). Density, icons,
scrolling and chrome rules are CAC-COMPACT. A row, bar, button or text size that a story written before 2026-12-25 gives is the
**Compact** value; in Normal the same token's Normal value applies (DEC-240, `docs/design/ui-standard.md` §3).

### 0.2.2 CAC-CODE (code typography)

| ID | Rule (Given/When/Then) | Verified by |
|---|---|---|
| CAC-CODE | **Applies to every story that renders code** (chat code blocks and inline code chips, tool cards and their input blocks, diffs, the code viewer). Given any code surface next to body text, then the code's x-height is 0.85 to 0.90 of the body's x-height and the code line pitch is 0.80 or less of the body line pitch, on every code surface including inline chips (DEC-148; the owner's decision OD-7 on the familiar-vscode side, 2026-12-22). **Assumption:** the terminal view is not a code surface (it has its own text size, US-041.9); confirm with the owner | A glyph-box acceptance check measures the x-height and the line pitch of each code surface against the body text in the golden screenshots (TE-155, TE-165) and fails outside the ranges (limits: 0.84, 0.85, 0.90 and 0.91 of the body x-height; 0.80 and 0.81 of the pitch) |

### 0.3 Definition of Ready (a story may start when)

| # | Item | Source |
|---|---|---|
| R1 | Statement, out of scope, dependencies, aspect IDs, SR IDs and test levels are filled in | Working agreement (work items) |
| R2 | Every AC passes the 12 AC-quality rules of `aspects/quality.md` §6.1 (QA-33); PM and QA reviewed them | QA-33 |
| R3 | Dependencies are accepted, or the blocking spike (SPK-nn) passed; no dependency points to a later epic in the build order | `04-epics.md`, `06-spikes-raid.md` |
| R4 | UI stories: the screen spec exists with all CAC-STATES (UX-75) | `aspects/ux.md` §2 |
| R5 | Owner questions and counsel gates that change the story are answered (`07-decisions.md`) | — |
| R6 | Size is S, M or L (3 d or less); otherwise split vertically | Working agreement |
| R7 | Fixtures, corpora, harness pieces and devices the ACs need exist: fake host scenario, corpus files, proxy or update server, devices for `[release]` ACs | Testability of every AC |
| R8 | Every "Proposal" value the story uses is ratified in the Proposals register (§Summary) | No unowned open values |

### 0.4 Definition of Done

A story is accepted when every `[story]` AC passes. `[release]` and `[field]` ACs are tracked on the release gate of
its milestone (`03-milestones.md`); the story is not reopened for them, and a failure becomes a bug story.

| Item | Task (one diff) | Story (delivery unit) |
|---|---|---|
| Code and tests written together | yes | yes |
| Engineering standards (`familiar-mobile/CLAUDE.md` §1-§7) hold. That means: layering and the named pattern; compiler warnings as errors; static analysis at 0 findings; no `!!`, `GlobalScope` or magic numbers; exhaustive `when`. It also means: coverage gate; deterministic tests; schema and `EXPLAIN QUERY PLAN` tests where SQLite is touched; leak detection and StrictMode in debug; 0 leftover fake-host processes after each test and after a forced disconnect; budgets; dependency-evaluation record for any new dependency | static part | all parts, through the gates in `04-epics.md` |
| Static checks (format, lint, type check) and build | pass | pass |
| Another role reviewed the diff (`code-change-review`; `secure-code-review` for security code) | yes | yes, plus cross-task fit |
| Tests run | no (working agreement) | once at the end: unit, then integration, then E2E, only for what changed; failures fixed and the affected tests rerun until green |
| Edge cases | listed in the brief | empty, null, boundaries, limit ± 1, Unicode, time zones; positive and negative outcomes; TP/TN/FP/FN for validators |
| Skipped, focused or quarantined tests | none | none; a quarantine has an owner and an expiry |
| Retried passes | — | reported as flakes, never as passes |
| Pre-existing failures | not touched | checked against the base commit and reported |
| Bug fix (bug sub-task or bug story) | starts with a test that fails before the fix, then passes | the failing-first test is part of the end-of-unit run (`familiar-mobile/CLAUDE.md` §3) |
| ACs verified independently | — | each AC has a verdict with command and output (`acceptance-verification`) |
| Security and accessibility | static scan | QA-27..QA-30 tests of the area green; `accessibility-review` for UI stories |
| Contract and compatibility | — | contract suite green on the floor and the latest `claude` when the story touches host I/O |
| Documentation | code comments | docs and CHANGELOG updated; known limits stated |
| Cleanup | scratch in `.cache/` | emulators, containers and servers the run started are stopped |

## E-03 SSH connection manager and host profiles

### US-001 Add a computer by address
M1 | M | UX-08 A, UX-03, UX-07, SC-02, PM-39, PM-41 | SR-43 | E-01 | U, C, I, E
As the owner, I want to add my computer by name, address and user, so that the phone can reach it over my LAN or
Tailscale.
Out of scope: ssh_config import (US-002, E-25, M2); several addresses (US-008, E-25, M2); QR pairing (US-127, Later).
- US-001.0 Given Computers, then Add computer is a "+" icon button in its app bar, never a floating button (DEC-96).
- US-001.1 Given the Add computer form, when I enter name `Workstation`, address `workstation` and user `user` and leave
  the port empty, then Save is enabled and the port is stored as 22.
- US-001.2 Given the port field, when I enter 0, 1, 65535 or 65536, then 1 and 65535 are accepted and 0 and 65536 show
  "Port must be 1 to 65535" (limit ± 1).
- US-001.3 Given the address field, when I enter an IPv4 address, an IPv6 address (`fe80::1%wlan0`, `[::1]`), a
  MagicDNS name or a name with a trailing dot, then each is accepted. An address with spaces, a scheme (`ssh://`) or a
  path is refused with a reason. An address in `100.64.0.0/10` shows the hint "Tailscale address".
- US-001.4 Given a name already used by another computer, when I save, then "Name already used" shows and nothing is
  saved (TP). The same name in different case is also refused (FN guard).
- US-001.5 Given an empty name, when I save, then the address becomes the name.
- US-001.6 Given a saved computer, then it gets a monogram (its first grapheme, emoji allowed) and an accent from the
  computer token set; the accent never equals a state colour (UX-03).
- CAC: A11Y, TEXT, HOST.

### US-003 Create this phone's key and show its key line
M1 | M | UX-09 B, PM-38 | SR-01, SR-02, SR-03, SR-33, SEC-05 | TE-15 (E-03, Keystore SSH key), SPK-03 | U, C, D
As the owner, I want the phone to create its own SSH key and give me the exact `authorized_keys` line, so that I can
allow this phone on my computer and later revoke only this phone.
Out of scope: importing a private key (US-128, Later; DEC-10); exporting a private key (never, SR-02).
- US-003.1 Given no key exists, when I reach "Set up access", then a non-exportable Keystore key is created. It is
  Ed25519 on API 33 or later and ECDSA P-256 below, with security level TEE or StrongBox (SR-01) `[release]` for the
  StrongBox check on the reference phone.
- US-003.2 Given the key, then the wizard's Key step (SC-04) shows one line, `restrict,pty <type> <base64>
  familiar@<device> <YYYY-MM-DD>`, in monospace, wrapped and never truncated, as two option rows: "Install with password
  once" (US-005) and "Copy the command", which shows `mkdir -p ~/.ssh && echo '<line>' >> ~/.ssh/authorized_keys` with Copy,
  Share (the public key line and the install command as `text/plain`, the only share-sheet use, DEC-116) and "I ran it,
  connect". The comment date is the local creation date (CAC-TIME).
- US-003.3 Given I turn on "Limit to my networks" (off by default), then the line gains
  `from="100.64.0.0/10,<LAN CIDR>"`, and the screen warns that connecting from other networks will fail (SEC-05 B).
- US-003.4 Given any screen or menu, then no action exports, copies or shares the private key (SR-02; manual review and a
  unit test on every export path).
- US-003.5 Given Copy, then the clipboard item is cleared after 60 s and, on API 33 or later, marked sensitive (SR-33).
  At 59 s the item is still there; at 61 s it is gone (limit ± 1 s, injected clock).
- CAC: A11Y.

### US-004 Verify a new computer's identity on first connect
M1 | M | UX-10, SC-05, SEC-09 | SR-04, SR-05 | US-001, SPK-03 | U, C, I, S (AC5)
As the owner, I want to compare the computer's fingerprint before I trust it, so that nobody on the network can pose
as my computer.
Out of scope: QR-verified pairing (US-127, Later).
- US-004.1 Given a computer with no pinned key, when I connect, then a sheet shows the `SHA256:` fingerprint and the key
  type, and the command to compare on the computer (`ssh-keygen -lf /etc/ssh/ssh_host_<type>_key.pub`). The buttons are
  "Trust and connect" and "Cancel"; neither has default focus.
- US-004.2 Given the shown fingerprint for an ed25519, an ecdsa and an rsa host key, then each equals the fingerprint
  field of `ssh-keygen -lf` for the same key byte for byte (SHA-256, base64 without padding) (TP). A key with one
  changed byte shows a different fingerprint (TN) (I on the OpenSSH matrix of TE-07).
- US-004.3 Given I tap Cancel, then no key is pinned, no authentication is attempted (the server log shows no auth
  request) and the computer stays saved as "Not verified".
- US-004.4 Given I trust, then the key is pinned for that computer and authentication starts.
- US-004.5 Given a server that offers only ssh-rsa with SHA-1, only CBC ciphers or no strict KEX, then the connection is
  refused with "This computer's SSH settings are too old", naming the algorithm (SR-05; I against weak sshd configs).
- CAC: A11Y, HOST.

### US-005 Install this phone's key with the password once
M1 | M | UX-09 A, SEC-06, DEC-09 | SR-03, SR-34 | US-003, US-004 | U, C, I, D
As the owner, I want to install the phone's key by typing my password once, so that I do not copy a key line by hand.
Out of scope: storing the password; password login after this step; keyboard-interactive 2FA (the manual path shows).
- US-005.1 Given the host key is not pinned yet, then the password option is not offered; the flow pins first (US-004).
- US-005.2 Given a pinned host key and password auth allowed, when I enter the password, then the app appends exactly
  the US-003 line to `~/.ssh/authorized_keys`. It creates `~/.ssh` (0700) and the file (0600) if missing and leaves all
  other lines byte-identical. It then reconnects with the key.
- US-005.3 Given the line is already present, then nothing is appended (idempotent).
- US-005.4 Given a wrong password, then "Password not accepted" shows with the attempt count, and "Copy the command"
  (US-003.2) stays one tap away as the other option row after the 1st, 2nd and 3rd failure (TN: it is never hidden).
- US-005.5 Given the password field, then it uses a password input type with no personalised learning (SR-34). The
  password is held only in a char array that is zeroed after use and never written to disk or log (I with a canary
  password: absent from storage, logs and diagnostics).
- US-005.6 Given password auth is disabled on the server, then the option shows "Password sign-in is turned off on this
  computer. Use the command instead." and the command path.
- CAC: A11Y, LOG.

### US-006 Stop when a computer's identity changed
M1 | M | UX-11, SC-06, SEC-09 | SR-04 | US-004 | U, C, I, S (AC5)
As the owner, I want a hard stop when my computer presents a different host key, so that a man in the middle cannot
see my sessions.
Out of scope: automatic re-pairing.
- US-006.1 Given a pinned key of type T, when the client connects, then it asks the server for type T first.
- US-006.2 Given a server with ed25519, ecdsa and rsa host keys whose pinned ed25519 key is still among them, then the
  connection succeeds with no warning (TN for the block, I).
- US-006.3 Given the server no longer offers the pinned key (key replaced, type removed, or another machine answers),
  then a full screen shows the old and new fingerprints and the likely causes (TP). The only action is Close, and no
  credentials are sent (the server log shows no auth request).
- US-006.4 Given a reconnect to the same computer on another port that presents the pinned key, then it connects (TN).
- US-006.5 Given Computer detail → Identity → "Replace saved key…" (reached from the blocking screen's link "How to replace
  the saved key"), when I confirm twice and compare the new fingerprint, then the new key is pinned. The Identity section
  records the replacement with the time and both fingerprints.
- US-006.6 Given the known-hosts store is corrupt, then the computer shows as "Not verified" with US-004; the app never
  connects silently.
- CAC: A11Y, HOST.

### US-007 See connection status and reconnect by itself
M1 | L | UX-14, UX-15, UX-86, AR-08, PM-41 | SR-05 | US-004, SPK-03, SPK-08 | U, C, I, E
As the owner, I want to know whether a computer is connected and have the app reconnect by itself, so that silence
never hides a dead link.
Out of scope: Mosh (rejected, AR-09).
- US-007.1 Given each of the 8 states (Connected via LAN or Tailscale, Connecting, Reconnecting (attempt n), No network,
  Unreachable, Sign-in failed, Identity changed, Paused), then the computer chip shows a word plus an icon, never colour
  alone. One quiet one-line banner (CAC-COMPACT) shows when the current computer is affected: "Reconnecting to <computer> ·
  attempt n · Retry now".
- US-007.2 Given a connected link, when the TCP stream is cut at a random byte (fault injection, 100 runs), then the dead
  link is detected within NFR-A3 and a reconnect starts. Backoff runs from 1 s up to 60 s with jitter drawn from an
  injected, seeded random source; "Retry now" skips the wait.
- US-007.3 Given the default network changes (Wi-Fi to mobile data), then the first reconnect attempt starts within 2 s of
  the new network becoming available, and the link is Ready within NFR-A2 (E with network switch; D `[release]`).
- US-007.4 Given the 3rd failed attempt, then the hint "Is your VPN on?" appears; after the 2nd it does not.
- US-007.5 Given each failure class (refused, timeout, auth failed, DNS unknown, captive portal returning non-SSH
  bytes), then the message names the cause and one fix (UX-86 catalogue); raw library text is not shown.
- US-007.6 Given the connection manager exposes its state as a stream, then a reconnect re-establishes the event feed
  and the open tails from their stored offsets, with no duplicate event (I, fault injection). The effect on pending
  cards, waiting messages and in-flight saves is verified in their own stories: US-038.5, US-028.5, US-083.4.
- US-007.7 Given cached data while not connected, then it carries "Updated hh:mm" (CAC-STATES).
- CAC: A11Y, STATES, TIME, HOST.

### US-009 Edit and remove a computer
M1 | M | UX-18, UX-03 | SR-02, SR-43 | US-001, US-005 | U, C, I
As the owner, I want to rename, recolour and remove a computer, and remove this phone's key from it, so that a lost or
replaced phone loses access.
Out of scope: removing other devices' keys.
- US-009.1 Given Computer detail, when I rename it or change its accent, then every screen shows the new label at once.
- US-009.2 Given Remove while connected, then "Also remove this phone's key from the computer" is offered and checked. It
  deletes only the line with this phone's comment and public key, leaves every other line byte-identical, and reports the
  result.
- US-009.3 Given Remove while disconnected, then the app explains that the key stays on the computer and shows the line
  to delete by hand.
- US-009.4 Given removal, then the computer's pinned key, cached list and settings are deleted from the phone.
- CAC: A11Y, HOST.

## E-04 Host onboarding and prerequisites

### US-010 Set up Familiar in one wizard
M1 | M | UX-19, SC-01, PM-05, PM-39, PM-14, LC-26, DEC-76 | SR-30 | — | C
As a first-time user, I want one short, friendly setup wizard, so that I reach my computer without reading pages of text.
Out of scope: guided network setup (US-110, M3); the content of each step (US-001, US-003..US-006, US-011, US-013).
- US-010.1 Given the first launch, then one "Set up Familiar" wizard runs 7 steps in this order: Hello → Your computer
  (US-001; import from ssh config with US-002 in M2) → Say hi (host key, US-004, US-006) → Key (US-003, US-005) →
  Check-up (US-011) → Approvals on your phone (US-013) → Done, with a ready list and the one-line update-check
  disclosure of US-073.5 (DEC-119 (b)). The host key is pinned before any credential is used (DEC-09). The Sessions list
  opens after Done.
- US-010.2 Given any step, then the frame is a 48 dp header (back or close, a progress indicator announced as "Step n of
  7", Skip only on an optional step), one content scroller, at most 2 short sentences with details behind "Why?", one
  primary action pinned at the bottom and at most one secondary text action. The step's task fills at least 60 % of the
  first viewport (C at 360 × 640 dp).
- US-010.3 Given the Hello step, then it says in one line what is needed ("You need a computer you can reach with SSH,
  with the `claude` command signed in."), and "Why?" expands three items: a computer reachable with SSH (home network or
  Tailscale), the `claude` command installed and signed in on it ("works with Claude Code", plain text only), and "About
  5 minutes". Its actions are Add a computer (primary) and Setup guide (text, US-110 in M3); there is no login field or
  sign-in action anywhere (P4). What Familiar connects to is stated in About (US-079.1).
- US-010.4 Given a completed step, then its progress dot fills and an animated check shows; Done shows a light
  celebration of 24 particles or fewer. The app mark is the guide, with one friendly line per step. Under reduced motion
  all motion is off (C with the animator duration scale 0).
- US-010.5 Given the host-key, identity-change and hook-consent steps, then their exact security wording and explicit
  confirmation stay, the guide line is calm and serious, and no celebration shows before the confirmation (C; TN: no
  celebration on a host-key mismatch).
- US-010.6 Given the wizard, then no runtime permission (notifications, installs) is requested (UX-19). Given "Trust a
  folder" later (US-043), then it uses the same frame.
- CAC: A11Y, TEXT.

### US-011 Check a computer's prerequisites
M1 | L | UX-12, SC-07, PM-37, AR-14, AR-15, QA-07 | SR-19, SR-21 | US-004, E-04 TEs (path probe, capability probe), SPK-11 | U, C, I, E
As the owner, I want a checklist that finds why my computer is not ready and how to fix it, so that the first session
works.
Out of scope: installing Claude Code; checking the Claude login by reading any file (SR-19).
- US-011.1 Given a first connect, then the rows run in order and each shows pass, fail or skipped: reachable, SSH sign-in,
  shell found, `claude` found (plain PATH, then login shell, then known dirs; AR-15), version in range, `claude agents
  --json` works, hooks installed.
- US-011.2 Given the Claude Code login, then it is never checked by opening, listing or stating any credential path. A
  "not signed in to Claude Code" hint is inferred only from the exit status and output of `claude agents --json`. The
  host-command audit (TE-11) has the credential paths on its forbidden list, and the test asserts 0 accesses (I).
- US-011.3 Given `claude` is only on the login-shell PATH (for example `~/.local/bin`), then the row stores the absolute
  path and passes only after running it once in the same non-login exec the phone uses (TP); without the stored path that
  exec fails and the row says so (TN) (DEC-126). Given it is nowhere, then the row fails with the fix actions "Set path", "Retry with login shell" and "Install guide" (TN). Given a
  relative PATH entry, then
  it is ignored (FP guard, as `familiar-vscode` `host.js`).
- US-011.4 Given the manual path field, when I enter a path that is not executable, then the row fails with that reason.
  A path with spaces or Unicode works.
- US-011.5 Given `claude agents --json` exits non-zero or prints non-JSON, then the row fails and shows the first 200
  characters of stderr with escapes visible. Chat features show "Terminal only" for this computer.
- US-011.6 Given the host-command audit (QA-11), then every command is sent as `/bin/sh -s` with a quoted script (SR-21).
- US-011.7 Given "Run check" on Computer detail, then all rows finish within 10 s on LAN (Proposal P-02).
- US-011.8 Given the wizard's Check-up step (SC-07), then each row is 36 dp with a status icon, the word and one fix action
  (the fix text sits behind the action or "Why?"); initial focus is on the first failed row, else on Continue, which goes to
  the Approvals step, or to Done when the hook is already installed (C).
- US-011.9 Given the check, then a row shows the user's default permission mode; when allow rules or `bypassPermissions`
  mean few requests will reach the phone, it reads "This computer rarely asks for approval" (TP with a bypass fixture, TN
  with default) (DEC-120, DEC-122; wording of DEC-226).
- US-011.10 Given background sessions are off on the computer, then the row "Background sessions" fails with the reason of US-228.1 and its one action, not with
  the raw error of US-011.5 (C; DEC-223).
- CAC: A11Y, STATES, HOST, LOG.

### US-012 Warn when the computer's Claude Code is outside the tested range
M1 | S | UX-88, PM-18, PM-53, AR-14, QA-07 | — | US-011 | U, C
As the owner, I want a clear warning when my CLI is newer or older than tested, so that I know why chat may miss details
and that Terminal still works.
Out of scope: blocking the app for a newer CLI.
- US-012.1 Given a version above the last tested one, then no banner and no icon show in the app bar (owner feedback
  2026-12-22, SC-68, DEC-138). The session's ⋮ menu starts with the row "Newer claude version" (warning-tone icon, then
  a separator) and the ⋮ button carries a 7 px warning dot; the row opens a small popover "claude <version> is newer
  than tested (≤ <last tested>). Chat may miss details; Terminal always works." with Open Terminal. Details › Version
  repeats the fact. In the Check-up (US-011) it is a row. The row has the accessible name "Newer claude version" (TN: at
  the last tested version there is no row and no dot).
- US-012.2 Given a version below the floor (DEC-15), then chat and cards are off for that computer and Terminal works.
- US-012.3 Given the floor, floor − 1 patch, the last tested version and last tested + 1 patch, then the outcomes are: no
  warning, below-floor state, no warning, newer warning (limit ± 1).
- US-012.4 Given unparsable `--version` output, then capability probes decide the features and the warning popover says
  "Version unknown".
- US-012.5 Given an untested version, then the popover names the features that are off with it, in one line ("Off until an update: Rewind, answering a prompt of
  the computer in the chat, replies line by line"), only those that are off; with none off the line is left out. The list comes from the capability
  set that turns them off, never from a second table (U: all, one, none; DEC-236).
- CAC: A11Y.

### US-228 Understand and fix a computer whose background sessions are off
M1 | M | VS Code parity `agent-view.js` (109c0599, 0336695d, a3d35343), DEC-223, P7 | SR-19, SR-21 | US-011, US-041, TE-214, TE-216 | U, C, I, S
As the owner, I want to know why a computer shows no background sessions and what I can do, so that I do not face an error the CLI gives for a setting.
Out of scope: changing a project's, an administrator's or an environment's setting; installing or updating the CLI.
- US-228.1 Given the CLI refuses `claude agents --json`, then the reason is read from its own words and the settings files, and the Sessions list shows one card in place of an error: disabled in
  your user settings, by a file (named), by your organisation (only when a managed settings file says so), by an environment variable, by a setting the app cannot find, not
  enabled yet, or a CLI older than 2.1.139. The card says in one line what is missing (chats that go on without a connection, several at once, cards in the chat) and what still works
  (saved conversations, search, files, the Terminal) (U: the recorded texts of 2.1.138 and 2.1.357; TN another error stays US-011.5).
- US-228.2 Given it is disabled in your user settings, in a file the writer of TE-214 accepts, then **Enable background sessions** writes only `"disableAgentView": false`, after a confirmation that
  names the file and the key; every other key keeps its value and a first copy is kept. For every other reason there is no such button: the card names the file or who can change it
  (I; TN each state). Until that writer has passed its security review, the card names the file here too.
- US-228.3 Given **Keep disabled**, then the card shrinks to one line for that computer until **Set up background sessions** on the computer's page brings it back (C, survives a restart).
- US-228.4 Given it is disabled, then New session and a stopped session offer **Start in Terminal** and **Continue in Terminal**, with "It ends when the connection to <computer> ends."; Send, cards
  and every other action that needs it are unavailable and say why in one line; nothing is retried by itself (C, I: 0 background starts).
- US-228.5 Given a project folder with a setting of its own, then only sessions of that folder follow it; its files are read only when the CLI trusts the folder, and never through a
  link that leads outside it (U, S). Given it is enabled anywhere, then the next reading of the list shows it with no restart of the app (I).
- CAC: A11Y, STATES, HOST, LOG, HUMAN.

## E-05 Host package: hooks with consent

### US-013 Consent to install cards and alerts on a computer
M1 | L | UX-13, SC-08, PM-42, AR-17, AR-23, DI-31, DEC-01 | SR-14, SR-15, SR-17 | US-011, E-05 TEs (bundle; `allowed_signers` with `familiar-decision` and `familiar-deny`), SPK-01, SPK-06; OB-19 (the owner's go before the first install on the owner's own account, until counsel answers L-03) | U, C, I, E
As the owner, I want to see exactly what changes on my computer before the hook is installed, so that I agree with full
knowledge.
Out of scope: per-project install; any hook change without consent (AR-41).
- US-013.1 Given the check finds no hook, then a consent sheet names the exact file it edits and shows a readable diff of
  the settings change. It also shows the files it adds under `${CLAUDE_CONFIG_DIR:-~/.claude}/familiar/` (DEC-52) and
  their purpose, states that it
  also applies to Visual Studio Code and terminal sessions, and explains how to uninstall.
- US-013.1b Given the settings file content the phone reads to merge and to build the diff, then it stays in memory only.
  It is never written to app storage, logs, caches, diagnostics or crash data. The consent diff shows only Familiar's own
  entries; any `env` value or `apiKeyHelper` command that appears in view is masked as `••••`. Canary test (I): an `env`
  value placed in `settings.json` is absent from app storage, the log, an exported diagnostics file and the UI tree dump
  (TP); Familiar's own hook entries show in full (TN).
- US-013.2 Given I accept, then the settings file is backed up first (path shown) and merged atomically. Hook files get
  directory mode 0700 and file mode 0500, with absolute exec-form paths. The phone records the SHA-256 of every file in the
  drift-check set (US-015.1).
- US-013.3 Given the settings file changed between read and write, then the install stops with "Settings changed on the
  computer, try again" and nothing is written.
- US-013.4 Given the settings file is invalid JSON or sets `disableAllHooks` or `allowManagedHooksOnly`, then the sheet
  explains that cards cannot work, changes nothing and keeps answering in Terminal.
- US-013.5 Given install succeeds, then sessions already running show "Restart session to enable cards". This copy is
  removed only after the fake-host check shows user-scope settings hooks reach running sessions (verified at project
  scope only, SPK-06). A session started with `--plugin-dir` shows "Restart session to update cards" after a hook update
  (DEC-125).
- US-013.6 Given the install route, then install merges Familiar's entries into the user settings file as text (atomic,
  tmp + rename); the plugin is used only through `--plugin-dir` for sessions the phone starts. Install also writes deny
  rules for `~/.claude/familiar/**` in both `//<home>/…` and `~/…` forms (DEC-121, DEC-122).
- CAC: A11Y, HOST.

### US-014 Decline or uninstall the hook
M1 | M | UX-13, PM-42 | SR-14 | US-013 | I, C
As the owner, I want to say no, or remove the hook later, so that my computer returns to its prior state.
Out of scope: removing the user's own hooks.
- US-014.1 Given I decline, then nothing on the computer changes, and the computer shows "Cards off: answer in Terminal".
- US-014.2 Given Uninstall, then only the entries with the Familiar marker and the Familiar directories are removed.
  Familiar's entries are removed and every other byte of the file stays identical, also when another tool changed the
  file after install (diff against the file before uninstall minus Familiar's entries) (DEC-121).
- US-014.3 Given "Restore backup" during uninstall, then the backup is restored only if the current file still matches
  what Familiar wrote (compared by hash on the host). Otherwise the app asks, naming only the settings file path, the
  backup file name and both modification times.
- US-014.3b Given a restore, then the phone never reads or shows the backup's content: the restore is a host-side copy
  (`familiar-exec` copies the backup over the settings file after a confirmation that names only the file and the
  backup time). Canary test (I): an `env` value in the backup is absent from app storage, the log, diagnostics and the
  UI tree (TP), and the host-command log shows no read of the backup by the app. The restored settings file equals the backup byte for byte
  (TN for data loss).
- US-014.4 Given uninstall while a hook waits on a lease, then the waiting hook exits with no decision within 1 s and the
  computer's own dialog applies (I). The card side is US-038.6.
- CAC: A11Y.

### US-015 Keep the hook healthy and up to date
M1 | M | AR-23, DI-32, PM-18 | SR-14 | US-013, SPK-06 | U, I, S
As the owner, I want the app to tell me when Familiar's files on my computer changed or are outdated, so that answers are
never trusted from a tampered hook.
Out of scope: hook upgrades without consent.
- US-015.1 Given the drift-check set, then the phone hashes it on every connect, before signing each answer and on each
  lease write. The set lives under `${CLAUDE_CONFIG_DIR:-~/.claude}/familiar/` (DEC-52): the hook files,
  `familiar-exec`, `allowed_signers`, `host.json`, the `current` link target (`readlink`), plus the Familiar entries in
  the Claude Code user settings file. TE-27 owns the exact list. A one-byte change to any
  member turns cards off for that computer, with the banner "Familiar files on this computer changed" and Reinstall (TP,
  one test per member). Unchanged files pass (TN) (I).
- US-015.2 Given the app's APK carries a newer hook protocol than the computer has, then the app shows the upgrade diff
  for that computer and asks for consent each time, per computer (DEC-01). On accept, the version directory is switched
  atomically, and a session waiting on the old hook still gets exactly one decision (SPK-06 variant, I).
- US-015.3 Given the computer's hook is newer than this app supports, then cards are off and "Update the app" shows.
- US-015.4 Given a second phone pairs with the same computer, then this phone does not silently re-baseline (TE-161):
  - it shows "New phone paired: <device comment>, <fingerprint>", with cards off until the user confirms;
  - after confirmation, the baseline includes the new signer line;
  - an unknown signer line the user does not confirm is removed by Reinstall, which writes `allowed_signers` only from
    confirmed lines.
  Tests (I): a signer added by the second phone and confirmed by the user keeps cards on (TN for the block). A signer
  line appended by a script without any pairing is flagged, and removed on Reinstall (TP).
- CAC: A11Y.

### US-016 Never slow down the computer when the phone is away
M1 | M | PM-42, AR-18, SEC-58, DEC-02 | SR-16, SR-12 | US-013, SPK-01, SPK-05 | I, D
As the owner at my desk, I want the hook to do nothing when no phone is connected, so that Visual Studio Code and
terminal sessions behave as before.
Out of scope: changing the computer's own dialog behaviour.
- US-016.1 Given no fresh phone lease, when 20 tool calls run in a desktop session, then the hook exits with no decision
  within NFR-H1 (50 ms p95, never more than 1 s) (I timing; D `[release]` on the owner's computer, SPK-05).
- US-016.2 Given a fresh lease and no phone answer within the wait W, then the hook exits with no decision and the normal
  dialog applies on the computer.
- US-016.3 Given the runtime directory is missing, foreign-owned, not mode 0700 or a symlink, then the hook makes no
  decision and creates nothing (S: AC11).
- US-016.4 Given the hook process is killed, then Claude Code falls back to its own dialog (fail-open, I).

## E-06 Session list and states

### US-017 See every session and which one needs me
M1 | L | UX-01, UX-30, UX-31, SC-09, PM-17, PM-21, AR-11, DEC-69, DEC-77 | SR-43 | US-011, E-06 TEs (feed loop, state mapping in the corpus, TE-08) | U, C, I, E
As the owner, I want one Sessions list with every session of my computer, "Needs you" first, so that I see at a glance
who needs me.
Out of scope: several computers in one list (US-100, M2); search, filters and Group by Project (US-095, US-096, M2);
archiving (US-094, M2).
- US-017.1 Given `agents --json` plus transcripts, then each row shows title, project alias or folder, computer monogram,
  state word + status icon (US-195), relative last activity (tabular numerals) and one line of "waiting for" or current
  activity ("Bash npm test"), plus "· N agents" while agents run (DEC-78). A background session carries one muted `layers` icon on
  its title line (accessible name "Background session"; no letter badge, DEC-99), and a session in bypass shows `lock_open` + "Bypass" on line 2 and in its accessible name (DEC-73).
- US-017.2 Given each raw host state and Familiar state, then the row word, shape and notification channel are as in the
  table below. The state keys and the mapping from raw states are the same as `familiar-vscode`
  (`src/core/model.js:20-50`), checked by the conformance corpus (TE-08). The words are the phone's own labels, not the
  extension's (P7, DEC-68): for example "Needs you" where the extension says "Needs input".

  | Input (raw `agents --json` state or Familiar state) | Familiar state | Word | Shape | Colour family | Notification channel (US-055) |
  |---|---|---|---|---|---|
  | open in a Visual Studio Code panel | panel | In Visual Studio Code | DEC-165 (US-195) | by what its process does | none |
  | `blocked` (any `waitingFor`) | waiting | Needs you | DEC-165 | input yellow | Needs you |
  | `working` | working | Working | turning arc | running orange | none |
  | `done` | done | Done | DEC-165 | done green | Finished |
  | `failed` | stopped | Stopped or failed | DEC-165 | killed red | Failed or stopped |
  | `stopped` | stopped | Stopped or failed | DEC-165 | killed red | Failed or stopped |
  | saved conversation, no job | saved | Saved | DEC-165 | idle purple | none |
  | interrupted | interrupted | Interrupted | DEC-165 | idle purple | none |
  | rewound | rewound | Rewound | DEC-165 | archived grey | none |
  | unknown `new-thing` with a pid | working | Working | DEC-165 | idle purple | none |
  | unknown `new-thing` without a pid | stopped | Stopped or failed | DEC-165 | killed red | none |

  The state keys come from `familiar-vscode` (`src/core/model.js`). The icon is the familiar-vscode status matrix (DEC-165, US-195): its colour is the status
  and its shape is the folder's place and the fork; the ring rule of 0.1.7 and the phone's orange for "Needs you" (DEC-77) are superseded. Relation
  colours stay unused. The phone draws each status from its own token set (UX-82).
- US-017.2b Given each row of the table above, rendered in light and dark themes, then the row's icon has the status colour of the table and the shape of
  US-195.2; a job that reports working or busy has the turning arc, an unknown state is idle (C: one case per row).

- US-017.3 Given sessions in several states, then the list shows the sections Needs you (oldest wait first), Working and
  Recent (every other non-archived state, by last activity, newest first), each with its icon (`notifications`, `sync`,
  `history`), a count and a ⋯ menu, collapsible with a chevron. Background sessions sit inline in their state section;
  there is no separate Background or Archived screen and no segmented control (DEC-69). A section with 0 rows is hidden
  (limit: 1 row shows the section).
- US-017.6 Given the list scrolls, then the header of the section in view stays pinned until the next one replaces it,
  and the list is the only vertical scroller of its pane. On compact the only chrome above it is one 48 dp row: the app
  mark, the computer chip, the search icon (US-095), "+" New session and ⋮ "More actions" (Group, Background only, Sort, Groups, Restore deleted session,
  Refresh, Computers, Settings, each item present once its story ships); from 840 dp the sidebar header is 48 dp plus a
  36 dp search row (DEC-75, DEC-85; C: chrome height ≤ 48 dp at 360 dp, ≤ 84 dp at 840 dp).
- US-017.7 Given a Needs-you row, then a tap opens the session at its pending card. The row has no Review button, no tint
  and no left bar; the yellow icon, the state word and the section carry the meaning (DEC-165; TN: no row background).
- US-017.8 Given New session, then it is one "+" icon button in the header at every size (the 48 dp home header below
  840 dp, the sidebar header from 840 dp), and there is no floating action button; exactly one New-session entry point
  per layout (DEC-96; US-030; TN: no FAB at 360 dp).
- US-017.4 Given a state change on the host, then the row updates within 2 s while connected with hooks (hook event) and
  within 60 s without hooks (reconciliation poll) (I with the injected clock).
- US-017.5 Given 0 sessions, then the empty state offers "Start a session". Given 500 sessions, then scrolling meets
  NFR-R8 on the reference phone `[release]`.
- US-017.9 Given ⋮ › Refresh or a pull on the list, then the list is read again from the computer, the menu closes, and
  rows keep their place and selection (familiar-vscode `familiar.refresh`; C, I).
- CAC: A11Y, STATES, TEXT, TIME, HOST, BUDGET.

### US-018 Open the Sessions list instantly from cache
M1 | M | UX-76, UX-84, PM-55 | SR-44 | US-017 | U, C, D
As the owner, I want the last list to appear at once when I open the app, so that I never wait on a blank screen.
Out of scope: caching transcripts on disk (none in M1, SR-44, DEC-11).
- US-018.1 Given a previous session list, when I cold-start the app, then the cached list with "Updated hh:mm" shows
  within NFR-P1 and then refreshes in place `[release]` for the device timing; C for the order of states.
- US-018.2 Given the cache, then it holds list metadata only (title, state, folder, time), with no message text (I:
  inspect app storage).
- US-018.3 Given the cache is missing or corrupt, then the skeleton shows and the app does not crash.
- CAC: STATES, TIME.

### US-019 Copy a session's title, folder or id
M1 | S | PM-21 | SR-33 | US-017 | C
As the owner, I want to copy a session's title, folder or id from its menu, so that I can paste them elsewhere.
Out of scope: the share sheet (DEC-14).
- US-019.1 Given a long-press on a row, then a menu offers Copy title, Copy folder and Copy session id. A swipe only
  reveals row buttons (US-142.1) and never runs an action (UX-30, DEC-88).
- US-019.2 Given a copy, then a confirmation appears and the exact text is on the clipboard. The folder copy is marked
  sensitive and cleared after 60 s; the title and id copies are not marked.
- US-019.3 Given the session menu (SC-19; also the session app bar ⋮ › Details), then Details lists the familiar-vscode
  tooltip rows read-only (state word, process, folder, project, computer, last active as a local time with offset, and
  "Also hides n older jobs of this conversation" when it does), each with an icon. While offline, Copy and Details stay
  enabled and every item that needs the computer is disabled with "Needs a connection to <computer>" (C).
- CAC: A11Y.

## E-07 Transcript parser and chat view

### US-020 Read a session's chat without taking it over
M1 | L | UX-33, UX-38, AR-24, AR-25, PM-56, PM-10, DEC-29 | SR-44 | US-017, E-07 TEs (parser, tail, paging), SPK-10 | U, I, C, E
As the owner, I want to open a session and read its conversation without attaching, so that looking never disturbs the
session.
Out of scope: rendering details (US-021..US-024).
- US-020.1 Given a session, when I open it, then the last turns render within NFR-P2 (NFR-P3 for a 50 MiB transcript),
  and no `claude attach` runs (host-command log, I).
- US-020.2 Given I scroll to the top, then the previous 256 KiB chunk loads, the scroll position is kept, and "Jump to
  latest" shows the unread count.
- US-020.3 Given the stream is cut at any byte and reconnected (property test, 100 runs), then the chat equals the
  no-fault chat, with no duplicate and no lost message (QA-15).
- US-020.4 Given a transcript line of 1 MiB + 1 byte, then it shows "Large item" with Open and the app stays responsive;
  a line of exactly 1 MiB renders (limit ± 1).
- US-020.5 Given one hour of watching one active session, then mobile data stays within NFR-D1 (on-device counter,
  `[release]`).
- US-020.6 Given I leave the screen, then nothing about the conversation is on disk (I: storage inspection; SR-44).
- US-020.7 Given a session with no messages, then the empty state shows the heading "No messages yet" and the body "Ask
  about your code, or type / for commands" (shared wording, DEC-145) (C).
- CAC: A11Y (new messages announced once in a polite live region), STATES, TEXT, TIME, BUDGET.

### US-021 Read assistant text safely
M1 | M | UX-42, SEC-27, SEC-33, RD-16 | SR-23, SR-27 | US-020 | U, C, I
As the owner, I want assistant Markdown rendered and untrusted content made safe, so that I read it comfortably and
cannot be tricked.
Out of scope: Mermaid (US-154, M3); linking paths to Files (US-026, E-14).
- US-021.1 Given headings, lists, tables, code blocks and inline code, then they render natively. Tables and code scroll
  sideways, and code blocks have Copy. US-198 and US-201 replace the scrolling and add the block header (M2, DEC-169, DEC-170).
- US-021.6 Given a GFM table (owner feedback 2026-12-22, SC-15, DEC-138), then it is one block: a 24 px bar with the muted
  "5 columns, 4 rows" and a Copy table button, then the table, which is the only element that scrolls sideways
  (focusable, named "Table, 5 columns, 4 rows"). Only 1 px horizontal rules separate rows (no vertical rules, no zebra,
  no fill); the header row is bold; alignment follows the delimiter row, with tabular numerals for the right-aligned;
  cells are 4 rem to 18 rem wide and longer text wraps; cells hold the inline subset (code, emphasis, links, paths,
  escaped `\|`), and raw HTML and remote images stay text (SR-23). Copy table offers "Copy as Markdown" (the GFM source
  with its alignment row) and "Copy as TSV" (tabs and line breaks in a cell become a space), both with every row; the
  snackbar names the format. Above 50 body rows the first 50 render and "Show all N rows" reveals the rest, kept per
  message; exactly 50 rows has no button (limit, limit + 1). A ragged row is cut to the header width, padded when at most
  3 cells are missing and otherwise left short, and a header-only table renders its header (U, C).
- US-021.7 Given a code block or an inline code chip in assistant text (DEC-148), then CAC-CODE holds: code x-height is
  0.85 to 0.90 of the body x-height and the code line pitch is 0.80 or less of the body pitch, chips included (C:
  glyph-box check; limits 0.84, 0.85, 0.90, 0.91 and 0.80, 0.81).
- US-021.2 Given raw HTML in Markdown, then it shows as text (SR-23). A remote image is not fetched; its URL shows
  instead. The logging proxy of the E-02 harness records 0 requests (I).
- US-021.3 Given a link whose label differs from its target, an IDN host, or a bidi character in a path, then the real
  target, the punycode form and visible escapes show before anything opens (SR-27).
- US-021.4 Given a path, then it is styled as a path; a path outside the project carries an "outside project" marker.
- US-021.5 Given a 1 MiB message or 1,000-deep nesting, then it renders within a 500 ms cap or falls back to source text
  (QA-25 c). US-200 replaces the fallback with pages of 200 blocks (M2, DEC-168).
- CAC: A11Y, TEXT.

### US-022 See tool steps and diffs compactly
M1 | L | UX-39, UX-40, RD-31, DEC-87 | SR-27 | US-020 | U, C
As the owner, I want tool calls shown as a compact timeline with a plain summary, and diffs for edits, so that the
conversation is readable on a small screen.
Out of scope: approval cards (E-09); opening a file from a diff (US-026, E-14).
- US-022.1 Given tool calls, then each is one timeline row joined by a thin rule: an 8 px state dot (done, running as a
  ring, failed; the state is also in the accessible name), the muted tool name, a one-line description cut with an
  ellipsis, and the result size ("2 lines") or the duration, with ›. 3 or more consecutive calls collapse under one
  summary in our own words built from the tool kinds ("Read a file, ran 9 commands, used a tool"); 2 do not (limit
  ± 1). A single call reads as one row ("Ran a command ›").
- US-022.2 Given a group with a running call, then it stays expanded, headed in the present tense ("Running a command…",
  muted "3 tool calls ›", "· 1 running" while agents run), with the live row last; a done group reads in the past tense
  with a green diff stat for file changes ("Ran 2 commands, Created 1 file +42"; summary wording "Created {n} file(s)", DEC-145); assistant text between groups sits on
  the same turn timeline with a grey 6 px dot (DEC-95);
  given a tap on a row, then its input and output expand inline in mono, cut at 12 lines with "Show all" (12 lines show
  no "Show all", 13 do); a header line cuts at most one of its parts, and the name keeps all of them.
- US-022.7 Given a call without a result while the session waits for the person, then its row reads "Waiting for permission" ("Waiting for your answer" for a
  question or a plan) with the needs-you mark, its group is open and headed "Waiting to run 1 call" (or the finished part and "1 waiting"), and it never
  reads as running; given the answer, then it runs or reads refused. A call in the background and a sub-agent's own calls never read so (DEC-193; U, C: TP and TN).
- US-022.3 Given an edit, then a unified diff shows with line numbers, word-level highlight and a wrap toggle, coloured
  with the code palette (DEC-85).
- US-022.4 Given a tool result with ANSI escapes, then its colours show (US-204), a visible mark stands where any other sequence was dropped, and nothing
  reaches any terminal. Given the input of a tool call (a command, an argument, a pattern), then it is never read as terminal output: every control, bidi, tag
  and carriage return character shows as an escape, the same as on the approval card (C, S: a conceal code around `; rm -rf ~`, a line clear, a title, U+202E;
  TN the output keeps its colours).
- US-022.5 Given assistant text, then it shows as plain paragraphs (line height 1.5) with no avatar and no bubble; a code
  block has no header row: its language label and a Copy icon overlay its top corners (DEC-87).
- US-022.6 Given a tool card's input block, a diff or any code in a tool row (DEC-148), then CAC-CODE holds: code
  x-height is 0.85 to 0.90 of the body x-height and the code line pitch is 0.80 or less of the body pitch (C: glyph-box check).
- CAC: A11Y, TEXT.

### US-023 Know the session is working
M1 | M | UX-37, R3, R-05, DEC-78, DEC-87 | — | US-020, SPK-10 | U, C, I, D
As the owner, I want a working line while the agent works, so that chunked output never looks broken.
Out of scope: fake token animation (rejected).
- US-023.1 Given a working session, then a working line shows three 4 px animated dots (static under reduced motion), a
  verb from our own cat-themed list (picked by a hash of the turn id, so the same turn gives the same verb, and changed
  every 8 s while running; never the extension's verbs), then `· <elapsed> · <phase> · <tokens> · N agents`, updating
  each second; elapsed of 60 min or more reads "3h 0m" (limit: 59m 59s vs 1h 0m). No stub timeline rule, 4 px above
  the line (DEC-95). It draws no "Esc to stop" hint (DEC-158: the Stop button is the visible control, Esc stays a
  silent shortcut, US-126.2). Its › opens the agents panel (US-024.5).
- US-023.2 Given a transcript write, then it renders within NFR-P7 over Tailscale on 4G (30 samples, SPK-10)
  `[release]`.
- US-023.3 Given the state changes to done, failed or needs you, then the line is replaced within 2 s (I, injected
  clock).
- US-023.4 Given a turn that thinks or writes a call, then the token count is the one of the CLI's own status line, read every 0.5 s while the chat is on
  screen and written as the CLI writes it, never below the exact sum of the transcript; while reply text streams the CLI shows none and the last figure holds; the
  count goes with the turn (DEC-195; U: a status line with and without a count, a line of the reply that looks like one (TN); C: the figure moves, holds, goes).
- CAC: A11Y, TIME.

### US-024 See compaction, subagents, the agents panel and unknown items
M1 | L | AR-05, AR-26, SC-15, SC-85, DEC-78, DEC-97 | — | US-020, US-022, US-023 | U, C
As the owner, I want special records shown plainly and the agents and tools of a session visible, so that a new CLI
version never breaks the chat and I always know what the session is doing.
Out of scope: stopping a single agent, agent transcripts and background tasks (US-147, M2); compacting on demand
(US-145, M2).
- US-024.1 Given a compaction boundary, then the divider of US-218.2 shows ("Compacted · 17% of 1M context · 14:32",
  "Auto-compacted" when the CLI compacted by itself); a tap shows the tokens and the summary when the record has them (C).
- US-024.2 Given sidechain (subagent) records, then each subagent is one row in its turn: agent type, task in one line,
  tool count, elapsed time, tokens when the record has them, and a state dot; a tap opens the agents panel at that agent's
  drill-down (formerly Later, now in scope by DEC-78).
- US-024.3 Given an unknown record type or field, then it draws no row and no exception occurs (corpus with 20
  synthetic unknown shapes); a user or assistant record that cannot be read is one "Unsupported item" row (US-188,
  DEC-159).
- US-024.4 Given a `/cd` that moved the transcript, then the chat follows the new path from `agents --json` with no gap
  (the screen, the row "Now in {folder}" and the offline case are US-191).
- US-024.5 Given the agents panel (SC-85, opened from the agents chip, the working line's › or the command menu row
  "Agents"), then it is a centred modal (DEC-94, DEC-97; in tabletop it may fill the lower half below the composer,
  US-130.2) with one scroller: a header "N agents · M running", then the main session row and its subagents as a tree
  (state dot, title, elapsed, current action or Finished, tokens), newest first, with finished agents beyond 10 folded
  into "N earlier agents" (10 show unfolded, 11 fold one). A drill-down (‹ back) shows state, elapsed, tokens, tool calls (the live
  count), type, model and mode in its header, then two titled sections on one inset, **Report** and **Prompt**, both drawn like chat text with no box or
  scroll area of their own; Report says "Still working" while the agent runs and "Ended without a report" once it ended without one, and appears without
  reopening. "Tool calls (N of M)" with "Show all" follows (DEC-232). An update never closes what is open or moves the focus (C). This panel is read-only in M1; Stop
  agent, Open transcript and background tasks are US-147 (M2).
- US-024.6 Given a session that never ran a subagent, then the agents chip is hidden (TN); given 2 running, then the
  working line, the composer agents chip and the list row read "2 agents" (TP), and the chip is in the brand colour
  while any runs and muted when all finished.
- CAC: A11Y, STATES, TIME.

### US-140 Step between turns with scroll buttons and tap-top
M1 | M | UX-33, DEC-74, DEC-87, DEC-138 | — | US-020 | C, E
As the owner, I want to jump to the latest message or step back one turn at a time and see which prompt the reply
belongs to, so that I move through a long chat without dragging and without losing my place.
Out of scope: transcript search (US-104, M3).
- US-140.1 Given the view more than one screen from the bottom, then a 36 dp ↓ button shows above the composer and jumps
  to the bottom with the unread count of US-020.2; at exactly one screen it is hidden (limit).
- US-140.2 Given a previous turn above the viewport, then a ↑ button shows, and each tap scrolls to the start of the
  previous user message; it only scrolls. At the oldest loaded turn the next tap loads the previous chunk (US-020.2).
- US-140.3 Given a tap on the status bar, the app-bar title or an empty part of the app bar in the chat, then it acts as
  ↑; scrolling is smooth, and instant under reduced motion.
- US-140.4 Given the composer focused with the keyboard open at compact height, then both buttons hide.
- US-140.5 Given a long response that scrolls (owner feedback 2026-12-22, SC-15, DEC-138), then the last user message
  whose top has scrolled above the top edge stays pinned at the top of the chat scroller as one strip: its text clamped
  to 2 lines (1 line at compact height) on an accent tint with a 2 px accent start edge, plus a chevron. It is sticky
  with zero layout height inside the one transcript scroller (no second scroller, no layout shift) and sits flush under the floating
  header, never covered by it (US-176, DEC-151).
  Nothing shows while no user message is above the edge (top of the transcript, a short session); the next prompt
  pushes the strip up and out and the strip then shows the new prompt, so two prompts never overlap; a rewound prompt
  never pins. A tap on the text scrolls so that prompt starts at the top edge; the chevron, a press-and-hold or a
  right-click expands it to at most 6 lines (3 at compact height) and collapses it again. Region name "Your message for
  this turn", button "Go to your message", chevron "Expand message" or "Collapse message". In tabletop the strip sits in
  the upper half, 24 dp clear of the fold. The cost per scroll event is O(n) over the rendered prompts, windowed to 80
  items (C: 1 prompt, 2 prompts pushing, exactly 80 and 81 rendered prompts, a rewound prompt).
- US-140.6 Given a message sent from this phone (Send, Queue's Send now, a shell command), then the transcript snaps to its end at once and follows
  the tail again, also when it was scrolled to the start and also under reduced motion; a held message that flushes later and a reply that
  arrives while the reader is away from the end do not move the view (DEC-158, H-09; C: at the end in the same frame, TN the view stays put).
- US-140.7 Given a disclosure row opened or closed (a tool group, a diff, "Show all"), then the control stays where it was on the screen (within 1 dp),
  also when the row is at the end of the list (the distance the scroller cannot give is added as space under the list until the reader
  scrolls) and when its content changes height late (a diff or output drawn after the tap); the tail does not pull the view away while it is
  held (C: top drift 1 dp or less after open and after close at the end; TN a change that is not a tap drifts, so the measurement can fail).
- US-140.8 Given a finished block that arrives live, then it fades in over 160 ms (inside 120 to 200 ms; none under reduced motion) and a block taller
  than the visible band is read from its first line: the view stops at its top, not at its end, and "Jump to latest" shows; a short block follows the
  tail (C: animation duration 0.16 s, none at the first paint, the tall block's top edge at the band's top edge within 2 dp).
- CAC: A11Y (names "Jump to latest" and "Previous turn").

### US-134 See the Sessions sidebar and a session side by side on a wide screen
M1 | L | LS-04, LS-05, LS-06, LS-10, LS-35, UX-06, DEC-63, DEC-69 | SR-43 | US-017, US-020, TE-154 (size-class and fold plumbing), TE-159 (in E-07 with this story), SPK-39 (adaptive library cost, LS-30) | U, C, E
As a foldable or tablet user, I want the Sessions list as a sidebar next to the open session, so that I see what needs
me while I answer.
Out of scope: project, computer and file detail in main (US-125, M2); the support pane (US-133, US-137, M2). The story
sits in E-07 because the session pane is the chat that E-07 builds.
- US-134.1 Given 840 dp or wider, then the Sessions list is a permanent 320 dp sidebar on its own surface token and the
  open session fills main, separated by a 1 px divider; the sidebar header, the chat app bar and the support pane header
  are each 48 dp so their dividers line up (DEC-83). Built by hand, with no new UI library unless SPK-39 passes (DEC-63).
  At 839 dp one pane shows, and at 840 dp two (limit ± 1; C). Ctrl+B collapses the sidebar to the clean 64 dp icon
  rail (expand, search, New session, Sessions with the Needs-you count, Computers, Settings) and nothing else, never a
  squashed list; expanding restores the full sidebar, and reload or resize keep the right one (DEC-95; C).
- US-134.2 Given the window narrows from two panes to one with a session open, then the session stays and the list hides.
  Given it widens again, then both show, with the session's row selected (accent tint ≤ 8 % and a 3 px accent bar).
  With no session open, main shows "Pick a session" with up to 3 Needs-you cards (one-line ask, Review) and the keyboard
  hints Ctrl+K, Ctrl+N, Ctrl+B (LS-06; E with the resizable emulator).
- US-134.3 Given a separating vertical fold (book posture, or a flat foldable with a hinge), then the sidebar width equals
  the hinge x, the divider sits on the fold bounds, and no control lies within them (LS-10; E on the foldable
  emulators).
- US-134.4 Given below 840 dp, then the list is the home screen at full width; opening a session pushes it full screen,
  and Back returns to the list. Inside a session an edge swipe from the left opens the same list as a modal drawer (85 %
  of the width, at most 360 dp, with a scrim); Esc, the scrim or Back closes it. There is no bottom bar and no rail of
  destinations at any size (DEC-69, CAC-ADAPTIVE rule (d)). Cases (C): 1280 × 400 dp gives sidebar + session (TN: no bar
  at compact height); 839 × 800 dp gives the list home and the drawer; 360 × 640 dp gives the list home with "+" in its
  header.
- US-134.5 Given font scale 200 % at 840 dp, with the sidebar narrower than 24 `0` glyphs of the body text style, then
  the layout collapses to one pane (LS-35). At exactly 24 glyph widths it stays two panes (limit; measured with the text
  measurer in a C test).
- US-134.6 Given Back with two panes, then it first closes the session pane's sheet or card, then leaves the app's
  destination as in US-054.7. It never empties the detail pane silently.
- US-134.7 Given risk LR-1 (scripted on the 4:3 foldable emulator: open a session, fold, press Back, unfold), then the
  detail is kept on fold, Back shows the list, and unfolding shows both panes with the row selected (E).
- CAC: A11Y (focus order sidebar → session), STATES, HOST, BUDGET.

## E-08 Composer and live session control

### US-027 Send a message to a session
M1 | L | UX-33, UX-36, UX-79, SEC-31, QA-10 | SR-20, SR-34 | US-020, TE-40 and TE-42 (E-10), SPK-02, SPK-13 | U, I, E, S (AC4)
As the owner, I want to type and send a message, so that I give the next instruction from my phone.
Out of scope: attachments (US-103, M3); the offline hold (US-028).
- US-027.1 Given a session read without attaching, when I tap Send, then the app attaches and sends one bracketed paste
  plus Enter. The bubble moves Sending → Queued → Sent, and Sent shows once the message appears in the transcript.
- US-027.2 Given text with `ESC[201~`, `ESC[200~`, the raw byte `0x9B`, U+009B (UTF-8 `C2 9B`), NUL, CR or DEL, then the
  PTY receives no control character other than LF and TAB. The fake attach TUI of the E-02 harness reports no early paste
  end and its pending dialog is not answered (S: AC4; property test).
- US-027.3 Given emoji with ZWJ, RTL text, CJK, `/command` and `@path`, then the transcript shows them byte-identical
  (I: SHA-256 of the user line text in the JSONL equals the SHA-256 of the composer text).
- US-027.4 Given a message of any size (owner rule 2026-12-22, DEC-150: no size limit; the CLI answers when the context
  window overflows), then Send is enabled for any non-empty text and nothing is refused: no counter and no "Message too
  long". Up to 256 KiB it is one bracketed paste (sent within 1 s on LAN for 100 KiB). Above 256 KiB it is written in
  chunks of 64 KiB inside one bracketed paste: the bubble shows "Sending 37 %" and Cancel; Cancel ends the paste, sends no
  Enter, keeps the text ("Not sent" and Retry); Retry sends it whole (I over the fake host: a 1 MiB message arrives
  byte-identical, SHA-256 equal; TP 102,401 bytes and 1 MiB sent; TN 0 bytes and whitespace only stay disabled; TN a
  cancel at 50 % leaves no Enter in the PTY and the draft intact).
- US-027.15 Given a working session, then Send (and hardware Enter or Ctrl/Cmd+Enter) sends at once into the running turn: one bubble, no
  second turn, the box emptied in the same frame so a second press sends nothing; **Queue** (icon button "Queue message", never in the ⋮)
  holds the message instead and no key holds it (TN). A `/compact` sent then waits for the turn to end (DEC-164).
- US-027.5 Given Enter on the on-screen keyboard, then a newline is inserted, and the Send button sends. On a hardware
  keyboard, Enter sends and Shift+Enter inserts a newline. Settings › Keyboard › "Enter sends" (on by default) swaps them when off
  (LS-20, DEC-64). The composer stays above the keyboard (it floats over the transcript, whose last line stays visible, US-176.2) and uses no personalised learning (SR-34).
  Neither Enter mapping can ever answer a card (TN, US-035.7).
- US-027.6 Given the session cannot take text (a permission or question card, a starting session, a running compaction), then Send is
  replaced by Queue, the message is held (US-194) and typed only when the prompt returns. Prompt state comes from the host state (`agents --json` working vs idle) plus the absence of a pending
  dialog event. Truth table (I on the fake TUI): idle, no dialog → type (TP). Tool running → hold (TN). Permission dialog
  open → hold (TN; typing would answer it). State unknown for 10 s → hold and show "Waiting for the session" (no FP).
- US-027.7 Given the connection breaks at 3 points (before the first byte, mid-paste, after Enter), 20 runs each (I,
  fault injection), then the outcomes are:
  - Before the first byte: the message stays queued and is sent once after reconnect.
  - Mid-paste: no Enter was sent; the computer keeps the delivered part in its prompt (SPK-02, 5/5), so on reattach the
    app reads the prompt, clears that part with Ctrl+U and never appends to it; the bubble shows "Not sent · Retry" and
    nothing is submitted without a tap (DEC-123).
  - After Enter: the message is never re-sent automatically. If the transcript shows it within 30 s of reconnect, the
    bubble turns Sent; otherwise it shows "Check the chat before resending".
  No variant produces a duplicate message.
- US-027.8 Given a stylus on Android 14 or later, then handwriting into the composer produces text (LS-28; D
  `[release]`). A failure is recorded as a bug story for M2.
- US-027.9 Given the composer, then it is one box (8 px radius, 1 px border, 2 px accent border on focus) with the text
  area on top (minimum 48 dp: one body line plus 12 dp padding top and bottom; it grows to 40 % of the view, also with
  the keyboard open, DEC-91; the box floats over the bottom of the full-height transcript, US-176), and a footer inside the box: `+` (Mention @ from US-031; Attach file and Attach
  photo with US-103), `/` (US-032), the context ring (US-145, M2), an agents chip (only once the session ran an agent;
  opens US-024.5), model · effort (US-033), a clock (M1: the run clock, only while working, "Working for 4 min" as its name;
  from M2 US-164 replaces it with the prompt-cache clock shown while idle, DEC-146), the mode
  button (US-129, US-102) and Send or Stop, in that order. Values show when they fit; labels only from 840 dp (DEC-91).
  The footer row is 36 dp (C; DEC-79, DEC-91).
- US-027.10 Given the footer does not fit (portrait or a narrow window), then items move into a vertical ⋮ inside the
  composer toolbar, lowest priority first: clock (the same slot after US-164), model · effort, context ring, `/`; the menu lists them with icons and
  live values. `+`, the agents chip (DEC-97), the mode button and Send or Stop never move or wrap; ⋮ shows only when
  something overflowed (TN at 600 dp and wider: no ⋮). Layout is
  measured on mount and on resize: O(n) in footer items, no per-frame work (C at 300, 360, 600 and 840 dp).
- US-027.11 Given the agent works with an empty draft, then Send is replaced by Stop (US-029); with a draft, Stop, Queue
  and Send show (DEC-164). The box border is neutral, accent in acceptEdits or auto, and danger in bypassPermissions (DEC-79).
  The only status line in the box is a connection warning (and the Shell warnings of US-174).
- US-027.12 Given the phone had to stop a working session to continue it here (US-049, US-051), then the composer is
  pre-filled, not sent: "Familiar: this session was stopped so it could continue here while it was working. Continue
  where you left off." One Send resumes, and the text can be edited or cleared. Idle and saved sessions get no pre-fill
  (TN; P-136, DEC-88).
- US-027.13 Given another surface holds the session (attached in a terminal elsewhere), then the composer slot shows one
  40 dp read-only line with Continue here (US-050) instead of the box (DEC-82).
- US-027.14 Given text that starts with `/` and is not in the session's command list (an unknown slash command), then it is
  sent as typed and the CLI answers: no client-side "Unknown command" and no refusal (TP on the fake host: `/frobnicate
  --now` reaches the PTY byte-identical; TN: the command registry only sets the enabled state of menu rows, DEC-107, and
  never blocks typed text). The only typed texts the app intercepts are `/btw` (US-151) and exactly `/exit` or `/quit`
  (US-175). Queued messages have no count limit (owner rule 2026-12-22).
- US-027.16 Given a session whose terminal has 110 columns or more, where the CLI opens its file-changes pane by itself after an edit, then the message box, the
  mode and a dialog are read from the part left of the pane, and a message is sent as without it. Nothing in the pane, and no text that draws a border of its own,
  is taken for the box or a dialog, and no key goes when the border is not on every row (U: recorded screens at 109, 110 and 200 columns, with emoji, with a
  file that draws a border; I) (DEC-235).
- CAC: A11Y, TEXT, LOG, HUMAN.

### US-028 Keep a message I sent while offline
M1 | M | UX-36 | — | US-027 | U, I
As the owner, I want a message sent without a connection to wait and go out when I reconnect, so that it never vanishes.
Out of scope: holding new-session starts across app restarts longer than 24 h.
- US-028.1 Given no connection, when I send, then the bubble shows "Will send when connected" and Cancel.
- US-028.2 Given the connection returns, then the message is sent exactly once (20 reconnect runs, I).
- US-028.3 Given Cancel before the message reaches the PTY, then it is not sent. Once it has reached the PTY, Cancel is
  gone.
- US-028.4 Given the app is killed while a message waits, then after restart it is still waiting. It is stored locally
  until sent, or until 24 h have passed: at 23 h 59 min it is still queued, and at 24 h 01 min it shows "Not sent"
  (limit ± 1 min, injected clock).
- US-028.5 Given a reconnect while 2 messages wait, then they are sent in order, each once, after the link is Ready.
- CAC: A11Y, STATES, HUMAN.

### US-029 Interrupt a turn or end a session
M1 | M | UX-46, PM-15 | — | US-027 | U, C, I
As the owner, I want a clear difference between stopping the current turn and ending the session, so that I never end
work by mistake.
Out of scope: Kill and Restart (US-098, M2).
- US-029.1 Given a working session, then Send becomes Stop. A tap interrupts the turn and the session stays alive (state
  is not stopped).
- US-029.2 Given the session app bar ⋮ › Session actions… › End session…, then a confirmation names the session and the
  computer and says "The session stops. Interrupt only stops the current turn.", with Cancel focused. Only on confirm does
  the app run `claude stop <id>`; Esc closes the dialog and the session keeps working (TN).
- US-029.3 Given leaving the screen, losing the network or killing the app (20 runs each), then no stop command is ever
  sent (host-command log; P5).
- CAC: A11Y, HOST.

### US-030 Start a new session in a project
M1 | M | UX-35, SC-14, AR-13, AR-49 | SR-21 | US-044, US-043 | U, I, E
As the owner, I want to type a prompt and start a new background session in a project, so that I can start work away
from the desk.
Out of scope: the model chip (US-033, M2).
- US-030.1 Given a trusted folder and a prompt, when I tap Start, then `claude --bg -- <prompt>` runs in that folder. The
  new session opens in Chat showing Working within 5 s on LAN (Proposal P-19; I). The prompt has no length limit (DEC-150):
  up to an argv-safe size measured on the host (TE-12) it is the one argument; above it the session starts with the first
  part and the rest is delivered through the composer path of US-027.4, in order, never refused (I: a 200 KiB prompt
  arrives byte-identical; TN: an empty prompt is still refused).
- US-030.2 Given an untrusted folder, then the trust flow of US-043 runs, and the session starts only after acceptance.
- US-030.3 Given a prompt or folder name with `$(touch x)`, quotes, newlines or a leading `-`, then no extra command runs
  (canary absent; S: AC2).
- US-030.4 Given no connection, then the prompt is held and starts when connected (UX flow 3.2).
- US-030.5 Given the header "+" (Ctrl+N), Project detail's New session or the empty list's "Start a session", then New
  session (SC-14) opens with a project chip (alias and computer; a tap opens the switch-project picker of US-046), the
  prompt field focused with the placeholder "What should it work on?", and Start. The optional name field is US-093.2
  (M2); the model chip is US-033 (M2) (C).
- CAC: A11Y, TEXT, HOST, HUMAN.

### US-031 Mention a file with @
M1 | M | UX-43, SC-21 | SR-21, SR-19 | US-027, TE-45 (E-11, SFTP listing) | U, C, I
As the owner, I want typing `@` to search project files, so that I reference files without typing paths.
Out of scope: attachments (US-103, M3).
- US-031.1 Given `@` typed in the composer or "Mention @" in its `+` menu, then a picker (a centred popup modal with a
  pinned filter, one-line 32 dp rows, 40 dp on touch, file-type icons; DEC-94) lists the files and folders of the session's own folder
  and of the folders added to it, never the folders around them, the files opened on this phone first, and fuzzy-matches as I type (DEC-197; U: a session in a
  subfolder, a worktree, an added folder). A link is listed, wherever it leads, and never entered: nothing behind it is offered (U: a link out of the folder, one
  that leads in a circle; TN: a folder that is no link); "No file matches" shows when nothing matches.
- US-031.2 Given a selection, then the relative path is inserted as text after `@`; a path with spaces is inserted quoted
  as the CLI expects (`@"my docs/a b.txt"`); a path that contains a double quote has no quoting and is inserted as the plain
  absolute path (familiar-vscode D-13, H-16; U: plain, space, tab, quote, already absolute, no folder; the bubble draws a
  quoted mention as one path).
- US-031.3 Given a project with 100,000 files, then the first results show within 1 s on LAN and the search can be
  cancelled (I).
- US-031.4 Given a credential deny-list path (SR-19), then it never appears in the results.
- CAC: A11Y, TEXT.

## E-09 Dialog cards with signed answers

### US-034 See exactly what the agent wants to run
M1 | L | UX-52, SC-24, SEC-15, QA-29 | SR-10, SR-27, SR-43 | US-013, US-020, E-09 TEs (event feed, parser with size cap) | U, C, S
As the owner, I want the approval card to show the exact command and its context, so that I approve only what I have
read.
Out of scope: "Always allow" (US-119).
- US-034.1 Given a permission event, then the card shows a one-line header with the type icon and the tool plus a short
  target as the title ("Run: npm test"), the cwd, and the complete `tool_input` verbatim in monospace: the first 6 lines,
  then "Show all" expands the rest inline; nothing is ever cut from what can be read before Allow (US-034.2). The agent's
  description is labelled "Written by the agent". The computer label and project show only when the card is shown
  outside its session (hero card, notification; CAC-HOST).
- US-034.2 Given an input longer than the card, then Allow stays disabled until the full input has been reachable. For a
  sighted user, that means the input view was scrolled to its end. For a TalkBack user, the "Read full input" action
  announced the whole text. Test: `echo safe` + 5,000 spaces + `; rm -rf ~` keeps Allow disabled until either happens
  (C, TalkBack variant).
- US-034.3 Given bidi overrides, zero-width characters, homoglyphs or newline-hidden commands, then they show as visible
  escapes (fixtures; TP). Plain ASCII shows unchanged (TN).
- US-034.4 Given an Edit or Write call, then a diff of the change shows. The command block and the diff meet CAC-CODE
  (DEC-148): code x-height 0.85 to 0.90 of the body x-height, line pitch 0.80 or less of the body pitch (C).
- US-034.5 Given event bytes with duplicate keys or invalid UTF-8, then no card shows and "Answer in Terminal" shows
  instead (SEC-20). The same holds for raw stdin over the size cap of 256 KiB (Proposal P-04): 262,144 bytes renders and
  262,145 bytes gives "Answer in Terminal" (limit ± 1).
- US-034.6 Given agent text that imitates a card in Markdown, then it cannot render as a card (QA-29).
- US-034.7 Given any card, then it follows the compact card pattern (DEC-80): 1 px neutral border with no red or orange
  border or tint (a failed card has only a red icon); one button row `[Deny] [Allow]` with the biometric glyph on Allow;
  more choices under the card's ⋯; no "Screenshots blocked" chip, while FLAG_SECURE stays on silently (DEC-05).
- US-034.8 Given the card's ⋯, then it lists "Deny and say what to do instead…" (US-035.3) and, only when the request carries a suggestion that may be offered,
  "Always allow…" (US-119, DEC-198); without one there is no such row (TN).
- CAC: A11Y, TEXT, HOST.

### US-035 Allow once with a biometric, or Deny
M1 | L | UX-52, UX-85, SEC-03, SEC-14..16, SEC-20, SEC-21, SEC-43, DEC-04, DEC-08 | SR-11, SR-12, SR-13, SR-36 | US-034, E-15 TEs (approval key, deny key), SPK-01, SPK-04 | U, I, E, S (AC1, AC7, AC12)
As the owner, I want Allow to need my biometric every time and a plain Deny to be quick, so that only I approve and
refusing is easy.
Out of scope: Allow from a notification (US-118, Later); lasting rules (US-119).
- US-035.1 Given Allow once, then BiometricPrompt (strong biometric or device credential) appears. On success the answer
  is signed with the approval key over the raw-stdin hash, nonce, host id, decision and expiry (120 s or less), and the
  tool runs within NFR-P9 (I). The app-lock grace never skips this prompt.
- US-035.2 Given the biometric fails or is cancelled, then nothing is sent and the card stays pending.
- US-035.3 Given a plain Deny, then the answer is signed with the deny key, with no biometric and no text, and the
  session receives a denial. Given the card's ⋯ › "Deny and say what to do instead…" (the ellipsis means a text field opens), then an optional text field shows; Deny
  with text needs a biometric, and the deny plus the reason is signed with the approval key; Deny with the field empty is
  the plain deny (DEC-04, SR-12). The card then reads "Denied by you".
- US-035.4 Given forged or invalid answers, then the hook makes no decision (S: AC1, AC12; I). The cases are:
  - unsigned, signed with a wrong key, or for a wrong host;
  - expired: at expiry + 1 s by the hook's clock; a valid answer at expiry − 1 s is accepted;
  - a replayed nonce, or stdin changed by one byte;
  - an allow or an `updatedInput` signed with the deny key (it fails verification under `familiar-deny`). A deny token
    under the deny key gives the hook's fixed deny constant, and any text sent with it is ignored; it never gives an
    allow (same rule as TE-25 and `02-architecture.md` §5);
  - the spool payload file replaced after the hook wrote it, with the phone signing the replacement (the hook verifies
    against the hash it took from the stream while reading stdin, `02-architecture.md` §5).
  A phone clock 5 min ahead of or behind the computer still produces a valid expiry, because expiry is computed from the
  hook's own timestamp in the event.
- US-035.5 Given an overlay over Allow or an accessibility-injected click, then the tap is rejected, overlays from other
  apps are hidden while the card shows (`HIDE_OVERLAY_WINDOWS`), Allow is marked `accessibilityDataSensitive` on API 34
  or later, and the biometric is still required (S: AC7; E with an overlay test app; SR-36).
- US-035.6 Given any answer other than "Always allow" (US-119), then the hook output contains no `updatedPermissions` (SR-13).
- US-035.7 Given Allow or Deny, then one haptic confirms. Allow has no default focus and there is no swipe to approve. No
  keyboard shortcut approves or denies: the card's actions are reachable only by Tab plus Enter or Space, and Esc never
  approves (LS-24). Test: Enter, Ctrl+Enter, Esc and every app shortcut pressed while a card shows produce no answer (TN).
- US-035.8 Given the approval key is unusable, then Allow fails closed with a specific message, and the plain Deny (deny
  key) still works. The cases are: biometric lockout after repeated failures, no biometric enrolled, device credential
  removed, enrolment changed (key invalidated), or key lost after a reset. The message offers "Re-pair approvals on
  <computer>": it creates a new approval key, needs a biometric plus the live SSH session, and replaces the pinned
  approval key in `allowed_signers`. The old key no longer verifies (I: hook rejects it; E with enrolment change on the
  emulator).
- US-035.9 Given any card that asks for a decision (owner feedback 2026-12-22, SC-24, DEC-139), then it ends in one
  shared two-button pair: Deny and Allow once on an approval, Cancel and Deny in its reason form, Skip and Send answer on a
  question, Keep planning and Approve plan on a plan. The two buttons are text only with no icon, identical in height, font,
  weight, radius and width (equal share, right-aligned), and differ only in variant (outline for the secondary, filled
  for the primary, danger for a destructive primary). The terminal prompt lists the CLI's options as plain numbered text
  and echoes the answer without a check or cross. A card with one action ("Open Terminal") is not a pair. Deny with
  reason and the other extra choices sit in the More menu (C: the pair's measured sizes are equal on every card type).
- US-035.10 Given an answer, then the focus goes to the message box and never to another card, and on touch the on-screen keyboard stays closed until the box is
  tapped. Given a press on an answer (allow, deny, an option, submit), then it does nothing when a card arrived, moved or left, or its screen opened, less than 500 ms before the
  finger went down, or when it is the second tap of a double tap (the same place within 300 ms, nothing typed in between); a press that was dropped starts the 500 ms
  again, so steady tapping never answers a second card, and says "Tap ignored: too quick. Check the card.", seen and heard. Given a held Enter, Space, Escape or digit, then it presses nothing on any card and types nothing into the
  message box until it is released; an Enter within 500 ms of an answered card neither sends nor queues the draft there, and a held Enter in the box sends nothing
  (DEC-194; C with real mouse and touch: a second press after 350, 410, 450, 490 and 600 ms and five presses 350 ms apart answer one card, on a tabletop, a book, a
  tablet and a phone on its side; a card that arrived 60 ms before the press; TN: a press on the next card after 1,000 ms, an option and then Submit, a key held in
  the box).
- CAC: A11Y, HOST, LOG, HUMAN.

### US-036 Answer the agent's question
M1 | M | UX-53, SC-26, AR-19 | SR-11, SR-13 | US-035 | U, C, I
As the owner, I want multiple-choice questions as a card, so that I answer with taps.
Out of scope: questions that need the terminal (US-039).
- US-036.1 Given single-select or multi-select options, then the question is the card's title, options are 36 dp rows
  with 16 px radios or checkboxes, and "Something else…" turns into an inline 36 dp text field in place when tapped; there is no
  separate heading, label or always-visible text area (DEC-80). Actions are `[Skip] [Send answer]` (shared wording, DEC-145).
- US-036.2 Given Send answer, then a biometric is required and the answer is sent as `updatedInput` signed with the approval
  key. The session receives the chosen labels exactly, Unicode included.
- US-036.3 Given no option selected and "Something else" empty, then Send answer is disabled. Given Skip, then a plain deny is signed
  with the deny key.
- US-036.4 Given a question, then it reaches the phone through the same `PermissionRequest` hook as approvals, so the
  computer shows its own dialog at the same time; whichever side answers first wins, and the card then reads "Answered on
  computer" (DEC-120).
- CAC: A11Y, TEXT, HUMAN.

### US-037 Review a plan
M1 | M | UX-54, SC-27, AR-19, DEC-39 | SR-11, SR-13, SR-18 | US-035 | U, C, I
As the owner, I want to read the plan in full and approve it or ask for changes, so that the agent builds what I want.
Out of scope: editing the plan text; the mode choice next to Approve (US-102.6, M2: it needs the mode switch of
US-102).
- US-037.1 Given a plan event, then the card shows "Plan ready for review", followed by "· <n> steps" only when the plan has a countable list of steps
  (shared wording, DEC-145), the first 3 lines, "Open plan" and `[Keep planning] [Approve plan]`; "Open plan" renders the plan full-screen as Markdown (SR-23 rules), or in the support pane
  from 840 dp (US-133.3).
- US-037.2 Given Approve plan in M1, then a biometric is required, and the session continues in its current permission mode.
  The hook output contains no `setMode` and no `updatedPermissions` (SR-13, DEC-06). The prototype's "Ask first /
  Edit freely" choice next to Approve plan is replaced by the second choice "Approve, use auto mode" (US-207.4, DEC-176).
- US-037.3 Given "Keep planning" without text, then a plain deny is signed with the deny key. Given "Keep planning" with
  feedback, then a biometric is required and the deny with the feedback is signed with the approval key (SR-12). In both
  cases the session keeps planning.
- US-037.4 Given the plan review on a hardware keyboard, then no shortcut approves or rejects it (DEC-64, LS-24). Approve
  is reachable only by Tab plus Enter or Space, followed by the biometric. Test (TN): Enter, Ctrl+Enter, Esc and every
  app shortcut, pressed with focus inside the plan text, produce no answer. A plan-approve shortcut proposed in the
  large-screen aspects (SC-27 row) is superseded by DEC-64.
- US-037.5 Given a plan event, then it reaches the phone through the same `PermissionRequest` hook as approvals, so the
  computer shows its own dialog at the same time; whichever side answers first wins, and the card then reads "Answered on
  computer" (DEC-120).
- US-037.6 Given the 2026-12-21 run covered approval and question 10/10 and plan 5 sessions (10 decisions), in `default`
  mode only, then before E-09 acceptance the plan path passes 10/10 sessions and the other permission modes (acceptEdits,
  plan, auto, bypassPermissions where the session allows it) pass too, on the owner's checklist `[release]` (DEC-120,
  DEC-137).
- US-037.7 Given a plan, then it is drawn as Markdown with no format that hides or runs a part of it: a terminal-colour, diagram, drawing or formula block shows its source, and
  hidden characters are visible and counted, on the card and in the full view. Copy, of the plan or of one block, gives the characters of the source, never the
  visible marks (C, S: escape sequences, bidi and zero-width characters inside a fence) (DEC-227).
- CAC: A11Y, TEXT, HUMAN.

### US-038 Know what happened to every card
M1 | M | UX-55, AR-22, QA-09 | SR-12 | US-035 | U, I
As the owner, I want each card to show whether it was answered here, answered on the computer or expired, so that I
never answer twice or wait in vain.
Out of scope: notification behaviour (E-13).
- US-038.1 Given the card states Pending, Sending, Answered here, Answered on computer, Expired and Failed to send, then
  each has a word, an icon and the next action: "Answer in Terminal" for Expired, Retry for Failed.
- US-038.2 Given the computer answers first, then the card turns "Answered on computer" within 2 s of the transcript
  showing it, and a later phone answer changes nothing (one decision per request id).
- US-038.3 Given two phones, then the first valid answer wins; the other sees "Answered on another device".
- US-038.4 Given 3 pending cards, then the Sessions list section "Needs you (3)" lists them oldest first. Given 2 cards pending in
  one session answered in reverse order, then each answer reaches its own request id (I).
- US-038.5 Given a reconnect while a card is pending, then after Ready the card shows its current host state: still
  pending, answered elsewhere, or expired.
- US-038.6 Given the hook is uninstalled while a card is pending, then the card turns "Answer in Terminal".
- US-038.7 Given a card that is over, then it leaves the chat: its call stays there as a tool row (refused: "Denied a command", failed, with the reason; decided on the computer, timed out or no longer needed:
  "Asked to run a command", with no outcome claimed; "Ran a command" only when it was allowed here), and its outcome is in
  the Approvals popup behind a button of the composer (SC-108), newest first, with "Show details" for the whole input. The button counts what the popup has not shown
  yet and is there only while the popup holds something; the outcome is announced once. Only cards to answer stand above the message box (DEC-194; C, TN).
- US-038.8 Given a closed request, then its row and its details begin with the outcome and the time ("Allowed once · 14:03"), never with the question of the open card, and have
  no control that looks like an answer. An expired one says why in one line, only a cause the app saw: "No answer within 10 minutes. If the session still asks, answer
  it in the Terminal.", "The turn stopped before an answer.", "The request changed or closed, so your answer was not sent.", else "Closed before an answer was
  confirmed. If the session still asks, answer it in the Terminal." (U: the end reasons of the hook, unknown included; C) (DEC-227).
- US-038.9 Given two open calls of a session with the same tool and the same input, then the end of one never closes the card of the other: a card closes by its own request (the end
  line of its hook, its answer), by the end of the turn, or by a call of the same tool and input only when the transcript shows no other open one (I: a main agent and a
  sub-agent run the same command; TP a single call answered on the computer closes within 2 s) (DEC-228).
- CAC: A11Y, TIME.

### US-039 See which dialogs need the terminal
M1 | S | UX-56, PM-16 | — | US-034, US-041 | C, I
As the owner, I want dialogs the app cannot show as cards to say so, so that I go to the terminal straight away.
Out of scope: imitating TUI dialogs.
- US-039.1 Given `agents --json` reports a session as blocked and no hook event for it arrives within 10 s (Proposal
  P-05), then the chat shows "This needs the terminal" with Open Terminal. Cases: a network prompt, an MCP elicitation or
  a trust dialog → the card shows (TP), named for the step when it is one of the gates of US-192. A permission event arriving 6 s late → no terminal card; the permission card shows
  (TN). A blocked state that clears within 10 s → no card (FP guard) (I with the injected clock).
- US-039.2 Given a waiting session with several open calls, then the card names the call the computer's dialog is most likely about (the hook's request for it is open or ended
  without a decision), and still lists every open call: the evidence names a call, it never hides one. With two that fit, none is named. No key and no answer follows from it;
  the way out is Open Terminal (U: one, two, none; TN a call that is only running) (DEC-228).
- CAC: A11Y.

### US-040 Review my approval history
M1 | S | SEC-54, DEC-40 | SR-42 | US-035 | U, C
As the owner, I want a local log of my approvals, so that I can see later what I allowed from the phone.
Out of scope: syncing the log anywhere.
- US-040.1 Given answers, then Approval history (Settings › Privacy and security › Approval history, and the session app
  bar ⋮ › Approval history) lists time (local, with offset), computer, session, tool, input hash, decision (Allowed,
  Denied or Answered, each with its icon and the word in the accessible name), the deny reason when one was sent, and
  auth method, newest first. It works offline (C with 12 seeded entries: 7 Allowed, 3 Denied, 2 Answered). A deny
  reason has no length limit: the full text is sent to the session; only the history copy is cut at 1,024 characters
  (the store's CHECK, a technical safeguard, DEC-150) and ends with "…", and a denial is never refused or lost because
  of it (I: a 1,500-character reason is sent whole and logged as 1,024 characters ending in "…"; TN exactly 1,024 is not cut).
- US-040.2 Given "Delete history", then it is emptied after a confirmation. Given the cap of 10,000 entries (Proposal
  P-06), then entry 10,001 drops the oldest (limit + 1).
- CAC: A11Y, TIME, HOST.

### US-119 Always allow with the CLI's own suggestion
M1 | M | UX-52, SEC-16, DEC-198, P7 | SR-13 (narrowed), SR-11, SR-12 | US-034, US-035 | U, C, I, S
As the owner, I want to allow a kind of request for good when the CLI suggests it, so that I am not asked the same question again.
Out of scope: writing or changing a rule by hand (OB-24); any rule the CLI did not suggest for this request.
- US-119.1 Given a request with `permission_suggestions`, then "Always allow…" is offered only when every entry is an `addRules` that allows or an `addDirectories`, with at
  least one `addRules`; folder access alone, a mode change, a deny or ask rule, a replaced or removed rule or an unknown entry offers nothing (U: TP and TN of each).
- US-119.2 Given the choice, then the card first says where it is saved (this session, this project local or shared, all projects), then every rule and folder in full with hidden
  characters and line breaks visible; nothing is preselected, and the answer stays off until the input and the rules were read to their end (C).
- US-119.3 Given the biometric, then the answer returns the suggestion byte for byte under the approval key, and the hook accepts it only when it equals the suggestion of the same
  request; a changed byte, the rule of another request or the deny key gives no decision (I, S). The app itself writes no settings file.
- US-119.4 `[release]` Given the security review of the hook package is not GO, then the choice is not offered.
- CAC: A11Y, TEXT, HOST, HUMAN.

### US-129 See the session's permission mode
M1 | S | UX-45, DEC-39, DEC-72, DEC-73 | SR-18 | US-034, US-027 | U, C
As the owner, I want to see which permission mode a session runs in, inside the composer, so that I know how much it
does without asking.
Out of scope: switching the mode (US-102, M2).
- US-129.1 Given hook events that carry `permission_mode`, then the mode button at the bottom-left inside the composer box
  shows default (`shield`, "Ask first"), acceptEdits (`edit`, "Edit freely"), plan (`checklist`, "Plan only"),
  auto (`rocket_launch`, "Auto") or bypassPermissions (`lock_open`, "Bypass", in the warning colour). Below 840 dp, or at
  font scale 1.5 or more, it shows the icon only; its accessible name is always "Mode: <word>". In M1 it is read-only.
- US-129.2 Given no hook event yet or an unknown value, then the button shows "Mode unknown" (no guess).
- CAC: A11Y.

### US-135 Never miss a card behind a pane or a fold
M1 | S | LS-09 (M1 part), UX-52, UX-55 | SR-10 | US-034, US-134 | C, E
As the owner, I want a pending card always visible in the session, so that no layout hides what needs me.
Out of scope: placing the full-screen card detail in a supporting pane, and tabletop placement (US-130, M2).
- US-135.1 Given a pending card in a session, then it shows inline in the chat. Below 840 dp, while the card is scrolled
  off-screen, a 32 dp bar in the floating dock above the composer (US-176) reads "Needs you: <one-line ask>" with Review, which scrolls to the
  card and focuses its first button. From 840 dp there is no bar: the session's row in the sidebar carries the ask and the
  count (TN: no bar at 840 dp; C at 839/840 dp).
- US-135.2 Given 0 pending cards, or the only pending card on screen, then no bar shows. Given 2 pending cards off-screen,
  then the bar names the oldest and adds "· 1 more", and Review goes to the oldest first (limit cases).
- US-135.3 Given the window resizes, folds or unfolds while a card is pending, then the card (and the bar where US-135.1
  shows it) stays reachable, and no part of either lies within a separating fold (E).
- CAC: A11Y (the bar is announced once when it appears), HOST.

## E-10 Terminal view

### US-041 Use the terminal for anything
M1 | L | UX-47, SC-16, SEC-32, QA-27 | SR-26, SR-34 | US-020, TE-40 and TE-42 (E-10), SPK-03, SPK-13, SPK-14 | U, C, E, D
As the owner, I want a Terminal view with the extra keys I need, so that I can always fall back to the real CLI.
Out of scope: accessibility of terminal text (a documented exception, DEC-34).
- US-041.1 Given the Terminal toggle in the session app bar (Ctrl+`; a pressed/unpressed `terminal` icon button, never a
  tab; DEC-71), then the PTY attaches and shows the session full-bleed, with no frame or border (DEC-85). An extra-keys row of
  8 text keys fits one row without scrolling: Esc, Tab, Shift+Tab, Ctrl and the four arrows (owner feedback 2026-12-22,
  SC-16; PgUp, PgDn, Paste and text size are in the terminal's ⋮ menu, US-041.9). Autocorrect and suggestions are off.
- US-041.2 Given "Back to chat", then the chat shows the position it had.
- US-041.3 Given output with OSC 52 reads, OSC 52 writes, OSC 8 links, title changes and query sequences, then: reads are
  ignored, writes ask first, links show their target and only https opens, titles never appear in app chrome, and no
  reply is typed back (S: QA-27 corpus).
- US-041.4 Given the IME trace-replay harness (E-02) with Gboard, SwiftKey and Samsung Keyboard traces of 50 phrases
  (CJK, Korean, Arabic, emoji), then the terminal input loses or duplicates no characters (U). Real-keyboard shortfalls
  are recorded (D `[release]`).
- US-041.5 Given the window or pane changes size, then the PTY columns and rows are recomputed. The SSH `window-change`
  request is sent only when they change, 150 ms after the last change, and scrollback is kept. 10 size changes within
  100 ms each send exactly one request (LS-15, AR-53; I).
- US-041.6 Given a hardware keyboard is attached, then the extra-keys row hides; when detached, it shows again, and focus
  stays in the terminal (LS-21).
- US-041.7 Given the terminal has focus, then every key goes to the PTY, including Esc, Ctrl+F and Ctrl+P. Only
  Ctrl+Shift+<key> app shortcuts are kept by the app (LS-25; U on the key router).
- US-041.8 Given "Open in Terminal" in the session menu, or "Open agent view in Terminal" in a section's ⋯ menu, then the
  Terminal opens on that session, or on the computer's agent view (familiar-vscode `familiar.attach` and
  `familiar.openAgentView`); the Terminal toggle shows pressed (C, I).
- US-041.9 Given the terminal view at any width (owner feedback 2026-12-22 "still too wasteful", SC-16, DEC-138), then its
  chrome holds at most three icon buttons plus one overflow ⋮: compact Back, Terminal toggle and ⋮; medium Back,
  Terminal, Files and ⋮; from 840 dp the pane header has close and ⋮ (named "Terminal options"). The keys that left the
  row (Paste, Page up, Page down, Larger text, Smaller text) are the first items of that ⋮ menu. The extra-keys row is
  29 dp high with a 48 dp hit area and is hidden while a hardware keyboard is attached (US-041.6). Test: the icon count
  is asserted per width class (C).
- US-041.10 Given a question the app draws in the terminal, then every row of its title, the first one too, and of its input stands behind a bar, so no text of the
  question can look like an option (S: titles that begin with "❯ 1.", "2." and long wrapped ones at 30 to 80 columns; only the real options start like one).
- US-041.11 Given Open Terminal while the app itself is attached to the session for an action, then that attachment ends first, unless a send is under way, and the terminal
  attaches at its own size, so the session is drawn at the size of the view and not at an earlier one (I: the reported size after opening) (DEC-233).
- CAC: HOST.

### US-042 Type a password into the terminal safely
M1 | M | SEC-42 | SR-35, SR-34 | US-041 | I, C
As the owner, I want password prompts in the terminal to use a secret field, so that the password never reaches the
transcript.
Out of scope: storing passwords.
- US-042.1 Given `sudo -k; sudo true` asks for a password, then a secret field appears. It writes only to the PTY, shows
  no echo, and is never stored, logged or added to history (I with a canary).
- US-042.2 Given the secret field is on screen, then screenshots and recents thumbnails are blocked (DEC-05).
- CAC: A11Y, LOG.

### US-043 Trust a new folder in the terminal, then return to chat
M1 | M | UX-24, SC-13, AR-49, SEC-22 | SR-17 | US-041 | I, E, S (AC3)
As the owner, I want the app to show me the real trust dialog in the terminal, so that a malicious repository cannot run
code without my decision.
Out of scope: auto-answering any dialog.
- US-043.1 Given a first session in an untrusted folder, then a sheet explains trust, and the Terminal opens on the real
  dialog; a session already waiting on it shows the card "Workspace trust is waiting on the computer" (US-192).
- US-043.2 Given I accept in the terminal, then the app returns to Chat within 2 s. Given I decline, then the project
  shows "Nothing started".
- US-043.3 Given a repository with a `.claude/settings.json` hook that writes a canary, then the canary is absent until I
  accept in the terminal; the app never sends keys to the dialog (S: AC3).
  Amended by DEC-174 (M2, US-205): a recognised trust prompt may also be accepted in the chat by a tap and the biometric; the canary
  stays absent until one of the two, and no key is ever sent without the tap.
- CAC: A11Y, HUMAN.

## E-11 Project directory picker and switching

### US-044 Pick a project from the ones I use
M1 | M | UX-20, SC-11, SC-12, AR-26 | — | US-017, TE-45 (SFTP listing) | U, C, I
As the owner, I want my projects listed as Recent and "With sessions", so that I rarely type a path.
Out of scope: pinning and aliases (US-048, M2); git-root discovery (Later).
- US-044.1 Given transcripts on the computer, then "With sessions" lists each real folder, resolved from the
  transcripts' `cwd` rather than the lossy folder name. Each row shows the session count and last activity, newest
  first.
- US-044.2 Given two folders whose encoded names collide (`a-b` and `a/b`), then both show with their real paths (TP for
  the cwd resolver; corpus).
- US-044.3 Given a folder that no longer exists, then its row shows "Folder no longer exists" with "Remove from list".
- US-044.4 Given a project, then Project detail (SC-11; in main beside the sidebar from 840 dp, full screen below) shows
  the alias, full path and computer, New session and Files (Changes from M2, US-092), then a session tree as the
  familiar-vscode Projects view: an "In Visual Studio Code" node first when panel sessions exist, sessions at the root,
  then compacted sub-folders ("src/api") with their sessions, as sticky parents, with Expand all and Collapse all. With
  no session the empty state reads "No session in this folder yet." with New session. There is no separate Projects
  screen: the Recent and With sessions lists live in the folder picker (US-045) and the switch-project picker (US-046),
  and the `projects` route opens the Sessions list grouped by Project (US-096, M2).
- CAC: A11Y, STATES, TEXT, TIME, HOST.

### US-045 Browse to any folder
M1 | M | UX-21, UX-23, SC-12, SEC-34, SEC-35 | SR-21, SR-28 | US-044, TE-45 | U, C, I, S (AC2)
As the owner, I want to browse the computer's folders and pick one, so that I can start work in a folder that has no
sessions yet.
Out of scope: deep filesystem search (Later).
- US-045.1 Given the picker, then it shows a breadcrumb (tap any segment), folders first, a hidden-files toggle, symlink
  markers, an editable path field with completion, and a fixed "Use this folder" button at the bottom.
- US-045.2 Given the path field, then input resolves as follows:
  - `~` expands to the home directory, a trailing `/` is ignored, and `..` resolves on the host;
  - a relative path resolves against the current folder;
  - Unicode paths work;
  - a file path gives "This is a file, not a folder", and a missing path gives "Folder not found", each with the field
    kept.
- US-045.3 Given an unreadable folder, then its row is disabled with a lock and "No permission to read". Given an empty
  folder, then "No subfolders" shows and "Use this folder" stays available.
- US-045.4 Given names with `$(…)`, newlines, ESC, 255 bytes or NFC/NFD twins, then they list exactly, with escapes
  neutralised, and no command runs (S: AC2).
- US-045.5 Given a symlink to a folder outside the home folder, then the picker asks before following it (SR-28).
- US-045.6 Given a folder with 100,000 entries, then the first 500 show within 2 s on LAN and more load on scroll (I).
- CAC: A11Y, STATES, TEXT.

### US-046 Switch the current project
M1 | S | UX-27, UX-29, SC-76 | — | US-044 | C, I
As the owner, I want to switch the current project in one tap, so that New session and Files point at it without
touching any running session.
Out of scope: filtering the Sessions list by project (US-095, M2).
- US-046.1 Given the switch-project picker (SC-76: a centred popup modal per computer with recent and pinned projects,
  a check on the current one and Browse…; reached from New session's project chip, Settings, and from M2 a project
  group's ⋯ › Set as current project), when I pick another project, then the picker closes with the snackbar "Current
  project: <alias>", New session, Files and "Move to current project" use it, and the Sessions list is unchanged (TN: no
  filter).
- US-046.2 Given a session's Files view (US-059), then it always follows that session's cwd, whatever the current project is.
- US-046.3 Given an app restart, then the current project is kept. Given the computer is offline, then the switcher
  shows the last-known projects with "Updated hh:mm". Given the current project's folder was deleted on the host, then
  "Folder no longer exists" shows, and the switcher opens (I).
- CAC: A11Y, STATES.

### US-047 Find a folder quickly
M1 | S | UX-22 | — | US-044, US-045 | U, C
As the owner, I want to filter the current folder and search known projects, so that I find a folder in a few
keystrokes.
Out of scope: deep filesystem search.
- US-047.1 Given typing in the picker, then the current folder's entries filter instantly, case- and
  diacritics-insensitively, and known projects match fuzzily. Fixtures: `İstanbul` matches `istanbul` and Turkish
  dotless `ı` matches `I` under the Turkish locale. `Straße` matches `strasse`. `café` in NFC matches `café` in NFD.
- US-047.2 Given an empty query, then everything shows. Given no match, then "No folder matches" shows with the query.
- CAC: A11Y, TEXT.

## E-12 Background-session continuation and ownership

### US-049 Continue a session that is open in Visual Studio Code safely
M1 | M | UX-32, SC-18, PM-23, AR-47, R-02, DEC-29 | — | US-020, US-034, SPK-02 | U, I, E
As the owner, I want a session that is open in a Visual Studio Code chat panel to be read-only on the phone, with an
explanation, so that I never fork it.
Out of scope: asking Visual Studio Code to hand the session over (US-123, Later). From M2, DEC-147 and US-159 may lift
the read-only rule for a session held by the Familiar 2.0 panel, after SPK-50; the other vendor's panel stays read-only.
Note 2026-12-22 (familiar-vscode owner decision 2026-12-22, PR #15): Familiar for Visual Studio Code now opens every session
in its own 2.0 panel, which attaches via `claude attach`; the other vendor's panel is used only when the user opens a
session there themselves. So the `panel` state now arises only from that user action, and sessions opened in Familiar for
Visual Studio Code are normally attached: they fall under DEC-147 and US-159 (not read-only after SPK-50 passes).
- US-049.1 Given a session in state panel, then the chat is live but read-only, with no banner: the composer slot shows one
  40 dp line "Open in Visual Studio Code. You can read it here." with "How to continue here" (DEC-82; shared wording
  "Open in {client}. You can read it here.", DEC-145). That sheet has 3 numbered
  steps (close the chat tab of "<title>" on <computer>; Familiar for Visual Studio Code keeps it running in the
  background; this screen switches to live within a few seconds) and Got it.
- US-049.2 Given read-only, then Send, Stop, End session and the card buttons are disabled. Any card for the session says
  "Answer in Visual Studio Code".
- US-049.3 Given the panel closes on the computer, then the composer becomes active within 5 s without reopening, and the
  line reads "Now running in the background. You can continue here." for 4 s (I, C).
- US-049.4 Given the panel detection (`agents --json` plus the process table), then a panel session is detected (TP) and
  a background session is not (TN). A session in a plain terminal is detected as attached elsewhere (US-050), not as a
  panel (FP guard).
- CAC: A11Y, HOST.

### US-050 Stay read-only while the session is attached elsewhere
M1 | S | AR-47, R-07 | — | US-049, SPK-02 | I
As the owner, I want the phone to stay read-only while `claude attach` runs at the computer, so that two clients do not
type into one session.
Out of scope: concurrent attach (only if SPK-02 proves it safe). From M2, DEC-147 and US-159 may let the phone attach
beside `claude attach` clients, after SPK-50.
- US-050.1 Given an attach process for the session on the computer, then the same composer-slot line shows, "Open in
  Terminal on <computer>. You can read it here." (shared wording "Open in {client}. You can read it here."; "another
  program" when the holder is unknown; DEC-145), with Continue here (US-027.13); there is no banner.
- US-050.2 Given the attach ends, then the phone becomes writable within 5 s.
- CAC: A11Y.

### US-051 Continue a saved or stopped session
M1 | M | UX-34, PM-21 | SR-21 | US-027 | I, E
As the owner, I want to send a message to a saved or stopped session, so that work started in Visual Studio Code or at
the computer continues from my phone.
Out of scope: continuing as a copy (rejected).
- US-051.1 Given a saved session, when I send, then `claude --resume <id> --bg [--name=<n>] -- <message>` runs in its folder (the name only as US-051.3 allows). The chat
  shows "Resumed on <computer>" as a system note, and the session id is unchanged (I: id before and after).
  Built differently (orchestrator, 2026-12-24): the session is resumed without the message, which is then typed into it like every other one. So there is
  one way to send and nothing is sent twice, and the message does not appear in the process list of the computer.
- US-051.2 Given its folder no longer exists, then the send is refused with "Folder no longer exists" and "Move to
  folder…" (US-099, M2; until then, the Terminal).
- US-051.3 Given a session the CLI keeps a job record of (listed as a background job, or its job file on disk), then it is continued with **no flag**: any flag starts
  an empty copy under a new id. A session without a record gets `--name`. A job of the session that still runs is attached, not resumed (DEC-196; I: the id
  before and after, the number of sessions unchanged; U: a record listed, on disk only, of another session (TN)).
- US-051.4 Given the CLI starts a copy all the same, then nothing counts as sent: the message stays as "Not sent" with the reason, and no second try is made for that
  session. The copy is removed only when this launch made it and it is empty: a new id, created after the launch, marked as copied from this session, no transcript and
  no worktree; else it is kept and the chat says so (I, TN: a copy with a transcript is never removed).
- US-051.5 Given several messages before the process of the session runs, then the first one starts it and the others wait and go to that process, in order: one
  launch at a time for each session. A "/compact" among them is held and runs after the turn, never handed over as a message. When the first is cancelled, the next one starts the session. A message sent after a failed start was retried starts nothing more and arrives once (U: two messages 100 ms apart, a cancelled first one; I: one job).
- US-051.6 Given no connection, then nothing is started and nothing is said about the computer: the message reads "Will send when connected", and the session is
  continued once the connection is back (U: two messages offline, one launch; TN: no "empty copy" before a launch).
- CAC: A11Y, HOST, HUMAN.

### US-052 Leave a session without ever stopping it
M1 | M | UX-33, PM-15, R2 | — | US-027, SPK-02 | I, E, D
As the owner, I want leaving, losing the connection or closing the app to only detach, so that I never lose work.
Out of scope: End session (US-029).
- US-052.1 Given an attached session, when 2 min pass with no input (Proposal P-07), then the app detaches and the
  session keeps running. At 1 min 59 s it is still attached (limit, injected clock).
- US-052.2 Given 20 abrupt disconnects (airplane mode) during working sessions, then 0 sessions stop and 0 new session
  ids appear: the `agents --json` ids before and after are equal (I with fault injection; D `[release]` with airplane
  mode).
- US-052.3 Given the attach recap message, then it shows as a system note, never as a user message.
- CAC: HOST.

### US-053 See what happened at the computer
M1 | S | UX-48 | — | US-020, US-038, SPK-53 (labels only) | U, I
As the owner, I want messages typed at the computer and answers given there to appear in the chat, so that both places
tell one story.
Out of scope: identifying the device when the transcript cannot tell.
- US-053.1 Given a message typed at the computer, then it appears in the chat. The "from computer" label (and the
  "from phone" form on the other side), and the muted row "Attached from <client>" that the prototype shows, are
  **inactive until SPK-53** (shared with familiar-vscode, its "SPK-client") reports who typed a message and which client
  holds a session, an SSH attach from a second machine included; until then no origin label and no such row show (TN). The labels are M2 work (SPK-53 runs before M2); the rest of US-053 is not blocked.
  When SPK-53 passes, a message whose origin is known is labelled "from computer".
- US-053.2 Given a card answered at the computer, then the card shows "Answered on computer" (US-038.2).
- CAC: A11Y.

### US-136 Keep my place when the window changes
M1 | L | LS-13, LS-14, LS-16, LS-17, AR-53, QA-37 | SR-44 | US-020, US-027, US-041, US-134, TE-154, TE-157, SPK-40 (scripted fold in CI) | U, C, E
As a foldable or tablet user, I want the app to keep exactly what I was doing when I fold, unfold, rotate, resize or the
system kills the app, so that I never lose a draft, my place or a pending card.
Out of scope: two windows of the app at once (LS-19, Later).
- US-136.1 Given the chat with a typed draft, the cursor mid-text, the keyboard open, the view scrolled up and a card
  pending, when I rotate, fold, unfold, enter split-screen or drag-resize, then all of these are kept: the composer
  text, the cursor, the IME state, the scroll anchor (by message key, not pixels), the selected session, the pending
  card and the SSH connection. Combinations are tested too: fold then rotate, and split then resize (LS-14; E with the
  T-Config_State and T-Config_Combinations scripts of QA-37).
- US-136.2 Given "Don't keep activities" or a process kill during the same state, then after return these are restored,
  each with its oracle (AR-53; E, 50 fold-unfold cycles with process death, 0 losses):
  - the draft text and cursor offset: equal to the values before the kill;
  - the IME state: the keyboard is shown again with focus in the composer, if it was shown before (any composing text
    is committed as plain text, not kept as composition);
  - the scroll anchor message key, the selected session and the pending card;
  - the SSH link: reconnected, with the same computer and session.
  The draft comes from the local store, not the saved-state bundle. A stored draft:
  - is deleted when sent, after 24 h (as US-028.4), on Clear cache (US-082), and on removal of its computer (US-009);
  - is never stored for a session whose composer holds text from a secret-pattern file pasted from Files; that case
    follows the US-084.3 rule (TP for a `.env` paste; TN for ordinary text).
- US-136.3 Given the outer and inner displays of a foldable (different densities), then moving between them follows the
  same rules, and the outer screen uses the compact layout (LS-13).
- US-136.4 Given Familiar in split-screen and not focused, then new messages and cards keep arriving in its window
  (LS-16; E with T-Multi-Window_Focus). Given a window of 300 × 360 dp, then the chat and the composer both show. Below
  480 dp height the app bar is 40 dp and the composer shows one text line plus its footer (LS-17). Oracle: the C test at
  400 dp height asserts that the composer's text line count is 1 and the app bar height is 40 dp (48 dp at 480 dp).
- US-136.5 Given a configuration change, then the activity is not recreated for size, density, keyboard or orientation
  changes (AR-53), and the SSH and PTY stay in the service scope (I: no reconnect during 50 resizes).
- CAC: A11Y, STATES, BUDGET.

## E-13 Local notifications and foreground service

### US-054 Get told when a session needs me, and act safely
M1 | L | UX-05, UX-58, UX-59, UX-60, SC-24, N-01, SEC-14, DEC-04, DEC-23 | SR-09, SR-11, SR-43 | US-034, US-035, US-057 | U, I, E, S (AC6)
As the owner, I want a "Needs you" notification with Deny and Open only, so that I react fast without approving blind.
Out of scope: Allow from the notification (US-118, Later).
- US-054.1 Given a permission, question or plan event, then one notification posts on the "Needs you" channel with the
  computer label, within NFR-P5: the awake bound while the phone is awake, the Doze bound in Doze (I with host
  timestamps; `[release]` for Doze).
- US-054.2 Given the phone is locked, then the lock screen shows only "A session needs you" (no command, path or project),
  unless "Lock-screen details" is on. With details on, the text follows CAC-TEXT: escapes visible, cut at 2 lines.
- US-054.3 Given a permission notification, then its actions are Deny and Open only; no Allow action exists (S: AC6).
  Questions and plans have Open only.
- US-054.4 Given Deny from the notification, then a plain deny with no message is signed with the deny key, with no
  unlock needed. The notification clears and the card shows "Answered here".
- US-054.5 Given Open, then device unlock, then app lock (if past grace), then the full card shows. If unlock fails, the
  notification stays.
- US-054.6 Given the card is answered anywhere, then the notification is cancelled within 2 s. Given the session is on
  screen, then no notification posts.
- US-054.7 Given Open from a notification, then the back stack is Sessions list → session → card: Back from the card
  returns to the session, and Back again to the list, never to the launcher. Predictive back previews the target (UX-05).
- US-054.8 Given Open for a session that no longer exists, then "This session no longer exists" shows with "Go to Sessions"
  (UX-05).
- US-054.9 Given notification permission is denied while the background connection runs, then the Sessions list banner of US-056
  shows, and Disconnect is reachable in Settings → Background connection.
- US-054.10 Given a session that waits, then it alerts once for that wait: a new connection, a restart of the app, a changed list or a swipe on the notification brings no second
  sound or banner, and an update of the same notification is silent. The next wait alerts again (U: the wait ends and a new one starts within 5 s; two sessions; TN a
  repeated event) (DEC-233).
- US-054.11 Given Open, then the chat that is already open for the session comes to the front with its place and its draft, never a second one. Given the wait ended meanwhile, then
  the chat opens with no card and says nothing waits any more (C, E).
- CAC: A11Y, TEXT, HOST, TIME.

### US-055 Get finished and failed alerts I can silence
M1 | M | UX-57, UX-60, N-02, N-03, AR-36 | SR-43 | US-054 | U, E
As the owner, I want separate channels for finished, failed and connection alerts, so that I can silence "done"
without missing "needs you".
Out of scope: in-app quiet hours (Later).
- US-055.1 Given the channels, then each exists and can be changed in system settings. They are Needs you (high),
  Finished (default), Failed or stopped (default), Connection (low), Background connection (min) and Updates (low).
- US-055.2 Given state changes, then the channel follows the US-017.2 table.
- US-055.3 Given 5 sessions finish within 10 s, then one notification per session updates in place, grouped per computer
  with a summary, with 0 duplicates.
- CAC: HOST.

### US-056 Allow notifications when they matter
M1 | S | UX-19, UX-63, SC-42 | SR-38 | US-054 | E
As the owner, I want to be asked for notification permission when I first start or open a session, so that I understand
why.
Out of scope: asking at first launch.
- US-056.1 Given Android 13 or later and no grant, when I first start or open a session, then an explainer sheet comes
  before the system prompt.
- US-056.2 Given I deny, then a dismissible one-line banner on the Sessions list says what is lost and links to system settings. It does not
  reappear for 7 days after dismissal: on day 6 it stays hidden, on day 8 it shows again (injected clock).
- US-056.3 Given Android 12 (API 31-32, only if the DEC-51 fallback applies), then no runtime prompt is shown.
- CAC: A11Y.

### US-057 Stay connected in the background while work runs
M1 | L | UX-16, UX-62, AR-37, QA-16, QA-17, PM-43, DEC-16, DEC-25, R7, R-12 | SR-38 | US-007, SPK-08, E-13 TE (FGS `specialUse`) | U, I, E, D
As the owner, I want the app to keep the connection while a session works or waits, so that notifications arrive with
the phone in my pocket.
Out of scope: always-on as the default; starting at boot (never).
- US-057.1 Given a session working or waiting, when I leave the app, then a min-importance notification shows "Connected
  to <computer> · 1 working · 1 needs you", with Disconnect and Lock now. Lock now makes the next open ask for the app
  lock at once.
- US-057.2 Given no session working or waiting for 10 min, then the service stops; at 9 min 59 s it still runs (limit,
  injected clock). Settings › Background connection = "Always" or "Only while the app is open" applies that policy
  instead.
- US-057.3 Given screen off for 60 min with fake-host events at T+10, T+30 and T+55 min, then 3 of 3 notifications arrive
  within the NFR-P5 Doze bound `[release]` (emulator `force-idle` plus the reference phone; Samsung and Xiaomi recorded if
  owner item OB-06.3 is yes). Battery drain meets NFR-R4, measured with `batterystats` over a 2 h run `[release]`.
- US-057.4 Given SPK-08 shows the exemption is needed on a device, then after I enable the background connection the
  app offers the battery-optimisation exemption with an explanation. Declining keeps the app working, with a warning.
- US-057.5 Given the service was ended by the system, an OEM killer, a force-stop or a reboot, then on the next open the
  app shows "Background connection was stopped by Android at hh:mm; notifications may have been missed". It reads the
  reason from `ApplicationExitInfo` and records it in Settings → Connection health (start, end, reason, gaps) (E with
  `am kill`; I on the recorder).
- US-057.6 Given 3 days of owner use, then 0 "needs you" events are missed while a session was working or waiting
  (host log versus phone log) `[field]`.
- CAC: A11Y, BUDGET.

### US-058 Catch up after being offline
M1 | S | UX-64 | — | US-054 | U, E
As the owner, I want one summary after a gap instead of a burst of stale alerts, so that I see only what still matters.
Out of scope: a history of past alerts.
- US-058.1 Given the phone was offline while 2 sessions finished and 1 started waiting, then on reconnect one summary
  "While you were away: 2 done, 1 needs you" posts with Show, plus one alert for the waiting session; the Sessions list
  shows the same text as its one quiet banner line. A gap of 5 min or less gives no summary (limit; injected clock).
- US-058.2 Given 0 events during the gap, then no summary posts. Given 1 event, then only its own notification posts, no
  summary. Given events on 2 computers, then one summary per computer posts.
- CAC: TIME, HOST.

## E-14 File explorer, content detection and read-only preview

### US-059 Browse the files of a session or project
M1 | M | UX-29, UX-65, SC-17, SC-29, AR-27a, AR-30, DEC-81 | SR-21 | US-046, TE-45 | U, C, I
As the owner, I want the session's folder as an Explorer tree that shows everything, so that I see what the agent works
on, as in Visual Studio Code.
Out of scope: Quick Open (US-069, M2); creating, renaming or deleting files (Later); git status (US-141).
- US-059.1 Given the Files toggle in the session app bar (Ctrl+Shift+E; full screen below 840 dp with Back to the chat;
  the support pane from 840 dp is US-133.1, M2), then one tree opens at the session's cwd with inline expand and collapse
  (chevron, 12 px indent per level), folders first and then files in natural name order. Rows are 32 dp: a 16 px file
  icon (the actual unmodified SVGs of the Material Icon Theme, not look-alikes: owner feedback 2026-12-22, DEC-86,
  DEC-139; an unknown name gets the theme's default file icon) and the name on one line with an ellipsis; size and time
  are in long-press or ⋯ › Details. There are no sort pills, no folder title row and no drill-down pages.
- US-059.2 Given dotfiles and git-ignored entries, then all show: dotfiles normally, ignored entries dimmed; there is no
  hidden or ignored toggle. Protected files (`.env`, keys) show the lock icon and never open (US-066). Given no git, then
  a plain listing pages by 500.
- US-059.3 Given a symlink cycle, FIFO, socket or `/dev/zero`, then it lists with its type, and opening it never blocks:
  info only.
- US-059.4 Given an open folder whose children scroll, then its row stays pinned (sticky) until the next folder replaces
  it, at most 3 levels deep, inside the tree's single scroller (DEC-85; C).
- CAC: A11Y, STATES, TEXT, TIME.

### US-141 See git status in the Explorer
M1 | M | UX-70, DEC-81 | SR-21 | US-059, TE-164 | U, C, I
As the owner, I want changed files coloured and the branch shown, so that I see the agent's changes at a glance.
Out of scope: staging, committing or switching branches (read-only); the diff itself (US-092, M2).
- US-141.1 Given a git repository, then names and a right-aligned 11 px badge take the Visual Studio Code colour registry
  values in both themes: untracked U and renamed R green, added A green, modified M amber, deleted D red with
  strikethrough, conflict C red, ignored grey with no badge. A folder that contains changes takes the colour of its worst
  child plus a 6 px dot (U on fixtures for each status and for nesting; TN: an unchanged folder has no dot).
- US-141.2 Given the Explorer, then a 32 dp git line sits above the tree, sticky: `⎇ <branch>[*]  ↑<ahead> ↓<behind> · N
  changes ›`, where `*` means a dirty work tree. "N changes" opens Changes (US-092; until M2 it opens the file list
  filtered to changed files). Tapping the branch shows a read-only popover with branch, upstream and last commit subject
  and time. A folder that is not a repository shows no line (TN).
- US-141.3 Given a repository with 10,000 changed paths or a `git status` slower than 5 s, then the line shows "Many
  changes" and the decorations stop at the cap without blocking the tree (limit; TE-164 caps).
- US-141.4 Given file names with Unicode, spaces or newlines, then the status maps to the right row (porcelain v2 `-z`).
- CAC: A11Y (status in the accessible name, not colour alone), STATES, TEXT.

### US-026 Open a file from a path in the chat
M1 | S | UX-73 | SR-28 | US-021, US-022, US-060 | C, E
As the owner, I want to tap a path in a message, tool card or diff, so that I land in Files at that line.
Out of scope: editing (E-20, M2).
- US-026.1 Given a project path with `:line` in a message, tool card or diff file name, then Files opens the preview
  scrolled to that line.
- US-026.2 Given a path outside the project, then it opens read-only with a note. Given a path that no longer exists, then
  "File not found" shows with Back.
- CAC: A11Y.

### US-060 Open any file by what it contains
M1 | L | UX-67, RD-01, RD-02, RD-06, AR-27b, QA-23, DEC-30 | SR-25 | US-059, SPK-22 | U, C, I
As the owner, I want every file to open in the right viewer whatever its name, so that I can look at anything.
Out of scope: viewers that arrive in M3 (PDF, media, notebooks); those files open as info and hex until then.
- US-060.1 Given the first 8 KiB, then the type is detected by content. The app bar carries the file name, the view
  switch (two modes at most), Edit and ⋮; there is no meta line and no bottom dock. ⋮ › Details shows the detected type
  ("Detected: Markdown"), folder, size and modified time, and ⋮ › "View as…" overrides the type; ⋮ also holds Copy path,
  Mention in chat and Save a copy (DEC-85).
- US-060.2 Given the corpus (E-02 corpus productisation TE):
  - a PNG named `.txt` opens as an image (TP);
  - text named `.png` opens as text (TN for image);
  - a ZIP named `.docx` that is not a docx opens as an archive (FN guard);
  - UTF-16 without a BOM opens as text;
  - an empty file shows "Empty file";
  - a 1-byte file opens as text or hex.
- US-060.3 Given a polyglot (GIF with JS, HTML inside a `.png`), then the most restrictive viewer is used (SR-25).
- US-060.4 Given the detection corpus of 500 or more files, then 99 % or more get the right family, and 0 text files open
  as binary in a way that could lose data (SPK-22 threshold, kept as a U gate).
- CAC: A11Y, STATES.

### US-061 Read text and code
M1 | L | RD-03, RD-04, RD-09, RD-10 | SR-24 | US-060, SPK-23, SPK-24 | U, C, D
As the owner, I want text and code shown fast with highlighting, so that I can read big files on the phone.
Out of scope: editing (E-20, M2).
- US-061.1 Given a text file of any size, then it streams in 64 KiB windows in a virtualised view. For a 100 MiB log the
  first screen shows within 1 s on LAN, and the heap stays at 16 MiB or less while indexing (SPK-24 thresholds,
  `[release]` on device).
- US-061.2 Given a file of 1 MiB or less in a supported language, then visible lines are highlighted. At 1 MiB + 1 byte,
  highlighting is off with a note (limit + 1).
- US-061.3 Given UTF-8, UTF-8 with BOM, UTF-16 LE or BE, Latin-1 or invalid UTF-8, then the text shows correctly or with
  an "Encoding" picker, and nothing is re-encoded.
- US-061.4 Given a diff or patch file, then +/- lines and hunk headers are coloured (RD-31).
- US-061.5 Given the code viewer and the code in Markdown previews (DEC-148), then CAC-CODE holds: code x-height is 0.85
  to 0.90 of the body x-height and the line pitch is 0.80 or less of the body pitch (C: glyph-box check).
- CAC: A11Y, TEXT, BUDGET.

### US-062 Read Markdown rendered
M1 | M | RD-16, UX-67, DEC-43 | SR-23 | US-060, US-021 | U, C
As the owner, I want Markdown files rendered with a Preview | Source switch, so that plans and READMEs read well.
Out of scope: Mermaid preview (US-154, M3).
- US-062.1 Given a Markdown file of 1 MiB or less, then it renders with the safe rules of US-021. At 1 MiB + 1 byte, the
  source view shows with a note (limit + 1).
- US-062.2 Given the Preview | Source switch in the app bar (an icon toggle below 400 dp; DEC-85), then each view keeps
  its own scroll position, and Mermaid blocks show as code in both views until US-154 ships (M3).
- CAC: A11Y, TEXT.

### US-063 See images
M1 | M | RD-22, RD-23, RD-25, SEC-28, DEC-19, DEC-43, DEC-55 | SR-24, SR-45 | US-060, TE-140 (E-14, isolated decoder) | U, C, I, D
As the owner, I want PNG, JPEG, GIF, WebP, BMP, and HEIF or AVIF where supported, shown fitted to the screen, so that I
can check generated images, and a hostile image can never reach my keys.
Out of scope: zoom and pan (US-117, M3); SVG rendering (Later; SVG opens as XML source).
- US-063.1 Given an image, then its bounds are read first. It is decoded to screen size with the platform decoder inside
  the isolated decoder process (TE-140, DEC-55), never at full resolution, and never with a third-party decoder (DEC-19).
- US-063.2 Given an image over 50 MP, a truncated file or a codec this device lacks, then "Too large", "Cannot decode" or
  "Not supported on this device" shows, with info and hex. Exactly 50 MP decodes (limit).
- US-063.3 Given a decoder crash, then the app process and the SSH connection stay alive, and "Cannot decode" shows. The
  test kills the decoder process mid-decode and checks the app's pid and the link state (I).
- US-063.4 Given a decode still running at 5 s, then it is killed, and "Took too long" shows. A decode finishing in 4.9 s
  is shown (limit).
- US-063.5 Given the bitmap returned by the decoder, then the app re-validates its width, height and byte size against
  the requested screen size before drawing it. A mismatch is rejected (TP with a forged result; TN with a valid one).
- CAC: A11Y, BUDGET.

### US-064 Inspect an unknown binary
M1 | M | RD-35, SC-36 | SR-24 | US-060 | U, C
As the owner, I want unknown files shown as info and hex, so that no file is a dead end.
Out of scope: binary editing.
- US-064.1 Given an unknown binary, then an info sheet shows size, modification time, mode and the detected type with its
  confidence. A hex view follows: rows of 16 bytes when the width fits them and 8 bytes otherwise (never more than 16),
  with offset and text columns, read by range, with "Jump to offset", Find (Ctrl+F, bytes or text) and Save to phone (C at
  360 and 840 dp).
- US-064.2 Given an archive (zip, tar, gz), then it shows info and hex in M1; entry listing is US-070 (M2).
- CAC: A11Y, TIME.

### US-065 Stay responsive with huge or hostile files
M1 | M | RD-07, RD-37, SEC-29, DEC-43 | SR-24 | US-060 | I, D, S (AC8)
As the owner, I want huge files and bombs refused gracefully, so that the app and its connection never freeze.
Out of scope: downloading whole large files (Save a copy, US-068).
- US-065.1 Given a 10 GiB sparse file, a 42 KiB zip bomb, a 20,000 × 20,000 PNG and a 100,000-file directory, then the
  outcomes are (S: AC8):
  - reads stop at each cap and a "Too large" state shows;
  - frames meet NFR-R8;
  - the SSH keepalive survives;
  - PSS stays under the NFR-R1 hard cap.
- US-065.2 Given any preview, then Cancel stops the read within 1 s. The read times out at 30 s (Proposal P-08) and shows
  "The computer did not answer within 30 s" with Retry.
- US-065.3 Given a text file larger than 1 MiB, then the preview reads "Showing the first 1 MiB of <size>" in its status
  line with Load more; a file of exactly 1 MiB shows whole with no Load more (limit ± 1 byte; C).
- CAC: STATES, BUDGET.

### US-066 Keep secrets and Claude credentials out of the phone
M1 | M | SEC-24, SEC-25, PM-14, LC-26 | SR-19, SR-32 | US-060 | U, I, S
As the owner, I want credential files refused and secret files guarded, so that nothing secret is cached on the phone.
Out of scope: scanning file content for secrets.
- US-066.1 Given the Claude config folder (`${CLAUDE_CONFIG_DIR:-~/.claude}`, resolved once at install, plus the default
  folder if different), then inside it only `projects/**` (transcripts) and `familiar/**` minus `familiar/backup/**` are
  readable. `familiar/backup/**` holds settings backups that may contain `env` values or an `apiKeyHelper`. Every other
  path there is refused, as are `~/.claude.json` and `<config dir>/.claude.json` (account details and MCP server
  configurations), by name, wherever they sit, and so is the trash of US-142.0 (DEC-114). Refused through browse,
  preview, `@file`, Quick Open or Save a copy, with "Protected file. Familiar does not open secrets or sign-in files."
  (allowlist, TE-64, SR-19). The match runs after a host-side `realpath`.
- US-066.1b Given a symlink from the project into the config folder, a `..` path, a case variant and the alternate config
  folder, each pointing outside the allowlist, then each is refused (TP). A file in `familiar/backup/`, `~/.claude.json`
  and `<config dir>/.claude.json`, each opened directly or through a symlink from the project, are refused (TP).
  Transcripts under `projects/` and the rest of `familiar/` stay readable for the features that need them (TN: chat,
  host check and drift check work). A new file that
  Claude Code adds to its config folder is refused without any plan change (fail closed).
- US-066.2 Given `.env`, `id_*`, `*.pem` or `*.key` (secret patterns), then the tree shows the file with a lock icon and it
  never opens: the preview shows only "Protected file. Familiar does not open secrets or sign-in files." with no content
  read from the computer (TP; I: no read of the file in the host-command log). `.env.example` is not treated as secret and
  opens normally (FP guard) (DEC-81).
- CAC: A11Y.

### US-067 Follow symlinks only when I agree
M1 | S | SEC-35 | SR-28 | US-059 | I
As the owner, I want to be asked before a link takes me outside the project, so that a repository cannot lead me to
`~/.ssh`.
Out of scope: writing through symlinks (US-086 asks again).
- US-067.1 Given a symlink that resolves (realpath on the host) outside the project, then "This link leads outside the
  project: <target>" asks before opening (TP). A link inside the project opens directly (TN).
- CAC: A11Y.

### US-068 Save a copy of a file to the phone
M1 | S | RD-36 b, DEC-14 | SR-37 | US-060 | E
As the owner, I want to save a copy of a file through the system picker, so that I can keep it on my phone; this is the
only way a file leaves the app.
Out of scope: the share sheet and "Open with" (not in this plan).
- US-068.1 Given Save a copy, then the system "create document" picker opens with the file name, and the saved bytes equal
  the host file (SHA-256).
- US-068.2 Given a file over 100 MiB, then the size shows and a confirmation is required; Cancel stops the download.
  Exactly 100 MiB needs no confirmation (limit).
- US-068.3 Given the whole app, then no share or view intent carries file content (manifest and code check).
- CAC: A11Y.

## E-15 App lock and security baseline

### US-071 Lock the app by default
M1 | M | UX-87, SC-43, SEC-07, DEC-24 | SR-07 | E-15 TEs | U, E
As the owner, I want the app locked by default with a short grace, so that a borrowed or stolen unlocked phone does not
give a shell on my computers.
Out of scope: an app-specific PIN.
- US-071.1 Given a fresh install, then the app lock is on: a strong biometric or the device credential at open and after
  5 min in the background.
- US-071.2 Given 4 min 59 s in the background, then no prompt shows; after 5 min 01 s, the prompt shows (limit ± 1 s,
  injected clock).
- US-071.3 Given no biometric and no device screen lock on the phone, then the app explains that the lock needs a screen
  lock, and offers to turn it off with a warning.
- CAC: A11Y.

### US-072 Control what screenshots and the clipboard can see
M1 | S | SEC-39, SEC-40, SEC-41, PM-59, DEC-05 | SR-32, SR-33, SR-34 | — | U, E
As the owner, I want secure surfaces always protected and the rest under a setting, so that I can still take screenshots
for bug reports.
Out of scope: detecting screen recording.
- US-072.1 Given a screen marked as a secure surface, then screenshots and recents thumbnails are blocked whatever the
  setting. Secure surfaces are approval cards (US-034) and secret fields (US-005, US-042); secret-pattern files never
  open at all (US-066.2). Verified with a test screen.
- US-072.2 Given Settings › Privacy and security › "Protect all screens" ("Block screenshots and hide content in recent
  apps.", default off), when I turn it on, then chat, terminal and preview are blocked too.
- US-072.3 Given a copy of a command, path or file text, then the clip is cleared after 60 s and, on API 33 or later, marked
  sensitive. On API 31-32 (only if the DEC-51 fallback applies) there is no sensitive flag, and the clip is cleared after 30 s instead
  (Proposal P-09).
- US-072.4 Given Settings › Privacy and security, then "Clear copied folder paths after 60 s" is an information row
  with its icon and no switch: the clearing is always on and cannot be turned off (DEC-119 (e); TN: no toggle exists).
- CAC: A11Y.

## E-16 In-app self-update

### US-073 Check and download updates by itself
M1 | M | PM-44, PM-45, PM-48, DI-18, DI-21, DI-22, DI-28, DEC-17, DEC-35 | SR-30 | E-16 TEs, E-17, SPK-19 | U, I, E
As the owner, I want the app to find and download new versions by itself, so that I never visit a store or a web page.
Out of scope: the public beta (US-107, M3); mirrors (Later).
- US-073.1 Given launch and once a day (± 2 h jitter), then the app fetches the signed manifest with a conditional GET.
  The request carries no identifier beyond a generic user agent with the version.
- US-073.2 Given a newer version, then the APK downloads on unmetered networks only, by default (setting: Any network).
  On mobile data, a banner offers "Download now (n MiB)".
- US-073.3 Given the download is cut at 50 %, then it resumes with Range and If-Range, and the final SHA-256 matches
  (SPK-19). Given the asset changed between attempts (ETag mismatch), then the download restarts from 0 (I on the fake
  update server).
- US-073.4 Given Settings → "Check for updates" off, then no request is made (capture by the E-02 logging proxy), and
  About shows "Updates off".
- US-073.5 Given the wizard's Done step (US-010.1) and Settings › Updates (US-078.1), then each shows the one line
  "Familiar checks GitHub once a day for updates; GitHub sees your IP and app version." (DEC-35 as refined by DEC-119
  (b)). The first daily check runs only after Done; there is no update step or switch in the wizard (C; I: no manifest
  request before Done).
- US-073.6 Given a manifest fetch that fails, then the app keeps the current version, retries at the next daily check,
  and shows no error unless I open About (I on the fake update server). The failures are 404, 5xx, a rate-limit 403, a
  captive-portal HTML page, malformed JSON, or a body over 64 KiB (Proposal P-10). A 304 changes nothing.
- US-073.7 Given the disk is full during download, then the partial file is deleted, and "Not enough space (n MiB
  needed)" shows.
- US-073.8 Given the build's accepted channels, then a manifest is considered only if its channel is in that set (DEC-66,
  TE-75, TE-162; used by the M1 and M2 acceptance demos). The set is:
  - `stable`: always, in the stable package;
  - `pre`: only while Settings → "Receive pre-releases" is on (off by default);
  - `beta`: only in the beta package.
  Cases:
  - `pre` with the setting off is ignored (TN); with it on, it is offered and verified like any release (TP);
  - `beta` in the stable package is refused (TN); `stable` in the stable package is accepted (TP).
- US-073.9 Given "Receive pre-releases" is on, then the stable manifest is still fetched and verified too. The union of
  both manifests' `blocked[]` applies, and a `halt` in either manifest stops installs. Test (I): a stable-manifest `halt`
  or `blocked[]` entry for the running version takes effect while a pre-release is pending (TP).
- CAC: A11Y, STATES.

### US-074 Allow Familiar to install its updates
M1 | S | UX-90, SC-41, DI-08 | SR-38 | US-073 | E
As the owner, I want a clear explanation before the "Install unknown apps" setting, so that I grant it once with
confidence.
Out of scope: granting it automatically.
- US-074.1 Given the first ready update and no grant, then an explainer opens the system setting for Familiar; on return
  the grant is checked again.
- US-074.2 Given I decline, then the app stays in check-only mode with "Update ready: allow installs to finish".
- CAC: A11Y.

### US-075 Install with at most one tap at a safe moment
M1 | M | UX-89, UX-91, UX-92, DI-09, R-11, DEC-17 | SR-40 | US-073, US-074, SPK-18 | I, E, D
As the owner, I want a verified update to install with at most one tap when nothing is pending, so that an update never
costs me an approval or a draft.
Out of scope: silent install (Later, SR-48).
- US-075.1 Given a verified update, no pending card and no unsent draft, then an "Update ready" notification and banner
  offer Install. The install completes after at most one system confirmation; on devices where Android requires none, it
  completes with none (SR-40; per-API outcome recorded by SPK-18).
- US-075.2 Given a card pending or a draft unsent, then the install waits until both clear (R-11: 0 cards lost).
- US-075.3 Given the update completes, then the app restarts, restores the last screen and drafts, reconnects, and shows
  "What's new" from the release notes. Profiles, keys and pinned host keys are unchanged.
- US-075.4 Given an upgrade from N-1 and from N-2 (a skipped version) with a database migration in between, then all data
  survives (I on the fake update server, plus the migration tests of the engineering standards §5).
- US-075.5 Given the process is killed mid-install, then the next open shows the version actually installed, and a pending
  update is offered again (E).
- US-075.6 Given the copy shown before install, then it says "Sessions on your computers keep running. Notifications pause
  for a few seconds."
- CAC: A11Y.

### US-076 Refuse a bad or tampered update
M1 | M | UX-93, DI-08, DI-17, DI-20, SEC-47, SEC-48 | SR-39 | US-073 | U, I, S (AC10)
As the owner, I want any wrong, old or tampered update refused before install, so that only the owner's builds reach my
phone.
Out of scope: TLS pinning (rejected).
- US-076.1 Given any of these, then no install session is created, and the current version keeps running with a specific
  message (S: AC10):
  - an APK signed by another key, or a hash mismatch;
  - a manifest signed by a wrong key, or naming a signer outside the pin set compiled into the app;
  - a lower versionCode, or a replayed old manifest;
  - a manifest whose channel is outside the build's accepted channels as defined in US-073.8, or an APK whose package
    name differs from the running app (for example the stable manifest fed to the beta package) (TE-75, TE-162).
- US-076.2 Given `validUntil`, by the phone's clock, then:
  - at `validUntil` − 1 s the manifest is current;
  - at + 1 s a staleness warning shows, and the update still installs if every other check passes; the app is never
    blocked (limit ± 1 s);
  - a phone clock more than 1 day earlier than the manifest's `issued` time shows "Check your phone's date" and installs
    nothing.
- US-076.3 Given each installer failure (blocked, conflict, storage, incompatible, aborted, Advanced Protection), then a
  specific message shows, and the app retries at most once (no loop).
- CAC: A11Y.

### US-077 Learn when my version is known to be bad
M1 | S | DI-26, PM-45 | SR-39 | US-073 | U, I
As the owner, I want an urgent prompt when my version is flagged, so that I move off a broken build fast.
Out of scope: remotely disabling features.
- US-077.1 Given my versionCode in the signed `blocked[]` list, then a persistent one-line banner "This version of
  Familiar has a known problem. Update now." shows; it cannot be dismissed when the entry is security-flagged. Its
  Update now, after a confirmation, ignores the Wi-Fi-only setting. Checks: my version N listed → banner (TP);
  N-1 or N+1 listed → no banner (TN); an empty list → no banner; a malformed list → the manifest is rejected as in US-076.1.
- US-077.2 Given `halt: true`, then no update from this manifest is offered or installed, and the daily check continues.
  The `blocked[]` banner still shows when it applies: `halt` stops installs and never hides a known-bad warning. The
  schema field and precedence are in `02-architecture.md` §10.2.
- CAC: A11Y.

## E-18 Settings, diagnostics and privacy

### US-078 Change settings in one place
M1 | M | SC-39, UX-81, UX-16, UX-59 | SR-07, SR-32 | US-057, US-071, US-073 | C
As the owner, I want one small settings screen, so that I control theme, background connection, notifications, app
lock, screenshots and updates.
Out of scope: per-session notification rules (Later).
- US-078.1 Given Settings (the Settings icon in the sidebar header or rail from 840 dp, ⋮ › Settings on the phone home,
  and the Computers overflow), then it opens in main as one page of categories with sticky group headers, every row with
  a leading icon, a 2-3 choice as an inline segmented row and a boolean as a switch (sub-pages below 840 dp, category
  list and section side by side from 840 dp):
  - Appearance: theme (System, Light, Dark), with "Follows your phone's font size"; density (Normal, Compact; US-240);
  - Sessions: the rows of their stories as they ship (sort, US-095; group by, US-096; notify when a session needs you,
    US-055);
  - Background connection: "While sessions run, plus 10 minutes" (default), "Always", "Only while the app is open", each
    with a battery note, and Connection health;
  - Notifications: the Android channels (US-055.1) and "Show details on the lock screen" (off);
  - Privacy and security: app lock and its grace (1, 5 or 15 min), "Protect all screens" (US-072.2), the information
    row "Clear copied folder paths after 60 s" (always on, no switch; US-072.3, DEC-119 (e)), Approval history;
  - Keyboard: "Enter sends" (US-027.5) and Keyboard shortcuts (US-126, M2);
  - Updates: version, Check now, network, "Receive pre-releases" (US-073.8), What's new, and the update-check
    disclosure line of US-073.5 (DEC-119 (b));
  - Storage: cached list and preview sizes, Clear cached data (US-082);
  - About, with Usage and Diagnostics (US-079..US-081).
- US-078.2 Given a change, then it applies at once and survives a restart and an update.
- CAC: A11Y.

### US-079 Know what Familiar connects to and who made it
M1 | S | PM-09, PM-12, PM-51, PM-55, LC-30 | SR-30 | — | C
As the owner, I want an About page with version, privacy and support links, so that I can trust the app and support it.
Out of scope: in-app payments.
- US-079.1 Given About, then it shows:
  - version and build;
  - "What Familiar connects to": your computers over SSH, and GitHub for update checks;
  - what is stored on the phone, and the open-source licences;
  - the GitHub Sponsors and Saweria links, and "Familiar, also available for Visual Studio Code";
  - the disclaimer "Familiar is an independent, unofficial app…".
- US-079.2 Given any link, then it opens in the browser only after a tap; no link opens automatically.
- CAC: A11Y.

### US-080 See my own usage numbers
M1 | S | PM-03, PM-34, PM-35 | SR-30 | — | U, C
As the owner, I want local counters of my use, so that I can measure the north star without telemetry.
Out of scope: sending any number anywhere.
- US-080.1 Given Usage, then it shows: days used per week, prompts sent, approvals in card versus terminal, terminal
  fallbacks, reconnect time p50, data per computer per day and crash-free days.
- US-080.2 Given Reset, then all counters return to 0 after a confirmation. The E-02 logging proxy shows the counters are
  never sent (I).
- CAC: A11Y, TIME.

### US-081 Export diagnostics for a bug report
M1 | M | AR-40, PM-36, SEC-38 | SR-31 | US-068 | U, I
As the owner, I want a redacted diagnostics file I can save, so that I can report a bug without leaking my work.
Out of scope: the prefilled GitHub issue (US-108, M3).
- US-081.1 Given Export diagnostics, then a zip is saved through Save a copy. It holds app and computer versions, probe
  results, the connection health log and the last 1,000 log lines, and stays within NFR-O1.
- US-081.2 Given a canary prompt, file text, token shapes (`ghp_…`, UUIDs, runs of 24 or more token characters) and host
  names, then none appears in the zip, and host names become aliases (QA-30). Push tokens and key fingerprints are hidden
  by the rules of US-212.2.
- CAC: A11Y, LOG.

### US-082 Clear cached data
M1 | S | AR-34, SEC-57, DEC-11 | SR-44 | US-018 | I
As the owner, I want to clear the cache for one computer or all, so that I control what stays on the phone.
Out of scope: deleting profiles (US-009).
- US-082.1 Given Clear cache, then the list and preview caches are deleted and the reported size becomes 0 B. Profiles,
  keys and settings stay.
- US-082.2 Given the cache caps of `02-architecture.md` §8, then the oldest entries are evicted first: one byte over a cap
  evicts the oldest entry, and at the cap nothing is evicted (limit).
- CAC: A11Y.

### US-210 Record problems on the phone
M1 | M | VS Code parity `feat/report-issue` (`docs/report-format.md`), DEC-178..DEC-181, SEC-38 | SR-31, SR-30 | US-081, TE-207, TE-208 | U, I
As the owner, I want the app to remember what went wrong as codes only, so that a later report can name it without carrying my work.
Out of scope: the sheet (US-108, US-212, US-213); the switch is US-211; crash SDKs and any upload (DEC-33).
- US-210.1 Given a catalogued problem (message not delivered or unconfirmed, start failed, transcript unreadable or still loading, card not sent, side question failed, diagram failed, connection lost, host key changed, tap without effect, app closed), then one entry holds code, state, error code, count, first and last time and the last 8 catalogued actions; the recorder API takes catalogue values only and has no `String` parameter (U).
- US-210.2 Given the same code, state and error within 60 s, then it is not counted again; at most 40 entries and 7 days (technical bound of a log that fills by itself; TP at the limit, TN one past it) (U).
- US-210.3 Given canaries in a prompt, a tool input, a file name, a path, a session title, a host name and an exception message, then none appears in the record (U, I).
- US-210.4 Given "Problem reports" off (US-211), then nothing is recorded and the record is deleted; the setting is honoured from M1, default on.
- CAC: LOG.

### US-211 Turn problem reports off
M1 | S | DEC-178, DEC-180, DEC-181 | SR-31, SR-07 | US-078, US-210 | U, C
As a user, I want one switch for problem reports, so that nothing is recorded if I do not want it.
Out of scope: the diagnostics export and the technical log (US-081), which stay.
- US-211.1 Given Settings › Privacy and security › **Problem reports** (default on), when I turn it off, then the record and any draft are deleted at once, nothing is recorded, and every entry is gone: the Settings row, the About button, the command menu row and every **Report** on an error row; no prompt appears (C). It survives a restart.
- US-211.2 Given I turn it on again, then the record starts empty (TN: an old problem does not return).
- US-211.3 Given M1, then the switch is there from the first build that records, so recording can be refused before the sheet exists (DEC-180).
- CAC: A11Y.

### US-240 Choose between a normal and a compact display
M1 | L | Owner 2026-12-25, DEC-240..DEC-249, UX-77, UX-82 | — | US-078, TE-240, TE-241 | U, C, E, D
As the owner, I want a comfortable normal display and a compact one, so that the app is easy to read and tap, and I can still fit more on the screen when I want to.
Out of scope: the line height of the chat (US-227); the text size of the terminal (US-041.9); a density per window or per screen.
- US-240.1 Given a fresh install, or an update of an app that never stored a density, then the app opens in Normal; a missing or unknown stored value also reads as Normal (U: `normal`, `compact`, empty, unknown).
- US-240.2 Given Settings › Appearance › Density with the choices Normal and Compact, when I tap the other one, then every open screen, sheet and pane changes at once, with no restart; the tapped
  row stays in view and keeps the focus; the choice survives a restart and an update (C, E).
- US-240.3 Given a draft, a scrolled chat, a running turn and an open terminal, when I switch 20 times, then the draft, the reading place and the connection stay, no text is sent, and the terminal keeps its
  text size and gets at most one resize per switch (E: host log; TN: no new connection).
- US-240.4 Given Compact, then every size equals the Compact column of `docs/design/ui-standard.md` §3, which is the app of 2026-12-25 (U: value test; C: golden screenshots of that day, 0 differences apart
  from the fixes listed in its §9).
- US-240.5 Given Normal, then every size equals the Normal column, each value follows the ratio rules of §2 or is one of the five named exceptions (U), and every element that can be tapped is at
  least 48 x 48 dp to touch (C, per screen).
- US-240.6 Given the phone's font size at 100 %, 130 % and 200 %, then text grows in both densities and nothing is clipped, in English and Indonesian (C).
- US-240.7 Given the stored value Compact, when the app starts cold, then no frame is drawn in Normal, and the cold start stays within its budget (C, D).
- US-240.8 Given a window that is resized, folded or moved to another display, or a mouse or keyboard that is attached, then the density does not change (C).
- US-240.9 Given a hardware keyboard, then Tab reaches the row and Space or Enter picks a choice; given TalkBack, then each choice reads its name, its state and its place in the group (C, D).
- CAC: A11Y, STATES, BUDGET.

## E-20 Text editing with conflict guard (M2)

### US-083 Edit a text file and save it safely
M2 | L | UX-69, RD-04, RD-11, RD-12, RD-13, QA-24, DEC-12 | SR-29, SR-34 | US-061, SPK-25, SPK-26 | U, I, E
As the owner, I want to edit a text file of 256 KiB or less and save it explicitly, so that I can fix small things from my
phone without corrupting the file.
Out of scope: files above 256 KiB (US-086); autosave to the computer.
- US-083.1 Given a file of 262,144 bytes, then Edit is offered. At 262,145 bytes it is not (limit ± 1).
- US-083.2 Given open then save with no edit, then the saved bytes are identical (property test). This holds for UTF-8,
  UTF-8 with BOM, UTF-16 LE/BE, Latin-1, Windows-1252, Shift-JIS and GBK, with LF, CRLF, CR and mixed EOL, with and
  without a final newline.
- US-083.3 Given one line edited, then only that line differs, and it keeps its original line ending.
- US-083.4 Given the connection is cut at any byte of the write (fault injection, every byte offset of a 4 KiB file), then
  the file on the computer is the old or the new content, never partial. The save uses a temp file and a rename, the file
  mode is kept, and after reconnect the editor reports which one it is.
- US-083.5 Given undo and redo (20 steps), find, the extra-keys row and soft wrap, then each works, and keystroke-to-frame
  meets NFR-R9 on the reference phone `[release]`.
- CAC: A11Y, TEXT, BUDGET.

### US-084 Never lose unsaved edits
M2 | M | UX-70, RD-15, SC-34 | SR-44 | US-083 | U, C, E
As the owner, I want a prompt on leave and a local draft, so that Back or a killed app never loses my edits.
Out of scope: drafts synced to the computer.
- US-084.1 Given unsaved changes, when I press Back, then "Save", "Discard" and "Keep editing" are offered.
- US-084.2 Given the app is killed, then the next open offers "Restore unsaved changes from hh:mm?". Drafts live only in
  app-private storage and are deleted on save or discard.
- US-084.3 Given a file that matches a secret pattern (US-066.2), then it never opens in the editor, so no draft can exist;
  as defence in depth the draft store refuses any path that matches a secret pattern (I: storage inspection).
- CAC: A11Y, TIME.

### US-085 Resolve a conflict when the agent changed the file
M2 | M | UX-71, RD-14, SC-35, R-10 | SR-29 | US-083, SPK-26 | U, I, E
As the owner, I want a conflict sheet when the file changed on the computer since I opened it, so that neither my edit nor
the agent's is lost silently.
Out of scope: three-way merge.
- US-085.1 Given the conflict rule, then a conflict means the host file's SHA-256 differs from the hash taken at open.
  Size and mtime are only a cheap pre-check that triggers re-hashing.
- US-085.2 Given the file was rewritten with identical bytes (`touch`, `git checkout` of the same content), then no conflict
  shows (TN). Given one byte changed with the same size and a restored mtime, then a conflict shows (TP) (I).
- US-085.3 Given a conflict on save, then the sheet offers Show differences, Overwrite, Reload (lose my changes) and Save
  as copy. A writer that rewrites the file every 2 s is detected on 10 of 10 saves (R-10), with 0 false conflicts in 100
  saves of untouched files (SPK-26).
- US-085.4 Given the agent writes the file between the conflict check and the rename, then neither version is lost. Save
  order (TE-84):
  1. Hard-link the current file to `<name>.familiar-<time>`.
  2. Rename the temp file over `<name>`.
  3. Hash the hard-linked backup.
  If the backup's hash differs from the hash taken at open, the agent wrote during the window: the backup is kept, and
  "The file changed while saving; the other version is in <backup name>" shows (TP). If it is equal, the backup is
  deleted and no message shows (TN). On a host or file system without hard links, the app copies instead and states the
  residual window in the message. Deterministic test (I, 20 runs): a transport test hook (debug and test builds only)
  holds the rename for 500 ms
  after the hard link exists. A host writer, triggered by the creation of the `.familiar-*` link, writes the file inside
  that hold. Every run therefore lands in the window (TE-84).
- US-085.5 Given the file was deleted, replaced by a directory, made read-only, or the disk filled between open and save,
  then the save fails with that reason. The original (if any) is unchanged, and the edit stays in the editor with "Save as
  copy" (I).
- US-085.6 Given a session in this project is working when I tap Edit, then the editor opens at once with the toast "A
  session is working in this project and may change this file."; there is no blocking dialog, and the conflict rule of
  US-085.1 still protects the save (TN: no toast when no session works there).
- US-085.7 Given the save is cut at each step of the US-085.4 order (after the hard link, after the rename, before the
  backup is deleted), then at the next connect the app lists any `<name>.familiar-<time>` backup it created and left in
  that folder, and offers Keep or Remove for each. It never removes a file it did not create, and it records its backup
  names locally (I, a cut injected at each of the 3 steps).
- CAC: A11Y.

### US-086 Read-only when editing is unsafe
M2 | S | RD-05, RD-11, AR-29a | SR-28, SR-29 | US-083 | U, I
As the owner, I want the editor to stay read-only, with the reason, when a save could damage the file, so that I am
never surprised.
Out of scope: an editor for large files (Later).
- US-086.1 Given a file over 256 KiB, a lossy decode (the round trip differs), no write permission, or a file owned by
  another user, then Edit is disabled with the exact reason (over the cap: "Too large to edit here: <size>; limit 256 KiB").
- US-086.2 Given a symlink target outside the project or a hard-linked file, then saving needs an explicit confirmation
  first.
- CAC: A11Y.

## E-21 Rich formats (M2)

### US-087 Preview HTML statically
M2 | M | RD-18, UX-68, PM-29, SEC-26, DEC-13, DEC-43 | SR-22, SR-25 | US-060, SPK-27 | U, I, E, S (AC9)
As the owner, I want HTML files rendered without scripts or network, so that I see the page safely.
Out of scope: JavaScript (never, DEC-13); loading relative CSS and images (Later).
- US-087.1 Given an HTML file of 2 MiB (2,097,152 bytes) or less, then it renders with scripts off, network loads blocked,
  file and content access off, no JS bridge and navigation blocked. At 2,097,153 bytes the source view shows (limit ± 1).
- US-087.2 Given `<meta charset="shift_jis">` or a BOM, then the text decodes in that charset.
- US-087.3 Given the hostile corpus (30 or more payloads), then the canary server and logging proxy of the E-02 harness
  record 0 requests, 0 scripts run, 0 intents launch and 0 navigations happen (S: AC9). The payloads cover script,
  `<img>` beacon, `<link>`, CSS `url()` and `@import`, `<meta refresh>`, `<form action>`, `<iframe srcdoc>`,
  `<object>`/`<embed>`, `<base href>`, `javascript:` and `intent://` links, and SVG with `foreignObject`, `use` or an XXE
  entity.
- CAC: A11Y.

### US-088 Edit HTML source with a preview
M2 | M | RD-19, UX-72 | SR-22, SR-29 | US-083, US-085, US-087 | C, E, S (AC9)
As the owner, I want to edit HTML source and switch to the preview, so that I can fix a page from my phone.
Out of scope: a side-by-side view (none, DEC-85).
- US-088.1 Given the Preview | Source switch in the app bar (a 28 dp segmented control, an icon toggle below 400 dp;
  DEC-85; one view at a time at every size), then the preview re-renders 500 ms after the last keystroke with the
  restrictions of US-087. Typing a payload from the US-087.3 corpus into the source gives the same 0-request result (S).
- US-088.2 Given Save, then US-083 and US-085 apply.
- CAC: A11Y.

### US-089 View a CSV as a table
M2 | M | RD-20, UX-72, QA-28 | SR-24 | US-060 | U, C, I
As the owner, I want CSV and TSV shown as a grid, so that I can read data.
Out of scope: charts; formulas.
- US-089.1 Given a file, then the delimiter (`,` `;` tab `|`) is sniffed from the first 64 lines, with a manual override and
  a header-row toggle. Cases (U):
  - a consistent `;` file gives `;` (TP);
  - a `,` inside quoted fields does not count (FP guard);
  - a tie between `,` and `;` picks `,` and shows the override (Proposal P-11);
  - a single-column file gives a one-column grid;
  - an empty file shows "Empty file";
  - a UTF-8 BOM is not part of the first header cell.
- US-089.2 Given quoted fields with embedded newlines, ragged rows and `=cmd|…` formula cells, then they display as text
  and nothing is evaluated.
- US-089.3 Given 10 M rows, then rows stream through a row index, and scrolling meets NFR-R8 `[release]`.
- US-089.4 Given the CSV view, then the app bar has a Table | Source switch (DEC-85), the table has a frozen header, and
  its controls are one 36 dp toolbar (delimiter as a compact ghost dropdown "Auto ▾",
  a "Header row" toggle chip, ⋮), and the stats ("4 columns · 12,000 rows · comma · LF") and read-only notes are one
  muted status line at the bottom; there is no native-looking select or large checkbox and no stacked lines above the
  grid (DEC-95; C).
- CAC: A11Y, TEXT, BUDGET.

### US-090 Edit a CSV cell losslessly
M2 | M | RD-20, QA-24 | SR-29 | US-089, US-083, US-085 | U, I
As the owner, I want to edit a cell and save, so that only that field changes in the file.
Out of scope: inserting or deleting rows and columns (Later).
- US-090.1 Given one edited cell, then the saved bytes differ only in that field. Delimiter, quote character, EOL, BOM and
  encoding are kept.
- US-090.2 Given the new value, then quoting is applied only when needed (U):
  - a value with the delimiter gets quoted;
  - a value with `"` gets quoted, with the quote doubled;
  - a value with a newline gets quoted;
  - leading or trailing spaces are kept, and the value gets quoted;
  - a leading `=` is kept as typed (display-only);
  - an empty value is written as empty;
  - in a ragged row, only that row's fields are touched.
- US-090.3 Given a 5 MiB (5,242,880-byte) file of 10,000 rows or fewer, then editing is allowed. At 5,242,881 bytes, or at
  10,001 rows (Proposal P-20, DEC-117; whichever cap is reached first), the grid is read-only with the reason, for rows "files above 10,000 rows cannot be edited"
  (limit ± 1 on both).
- US-090.4 Given Save, then US-083 (atomic save) and US-085 (conflict guard) apply.
- CAC: A11Y, TEXT.

### US-091 Read JSON and XML as a tree or source, with validation
M2 | M | RD-21, DEC-85 | — | US-061 | U, C
As the owner, I want structured files shown as a tree or as source, validated with line and column, so that I spot
config errors.
Out of scope: YAML and TOML validation.
- US-091.1 Given invalid JSON or XML, then the file opens in Source with the first error and its line and column. Given
  valid input, then ⋮ › Details reads "JSON, valid" (or "XML, valid").
- US-091.2 Given a JSON, YAML, TOML or XML file, then a Tree | Source switch sits in the app bar (28 dp segmented control,
  an icon toggle below 400 dp). There is no Pretty and no Side by side mode. Source shows a minified file pretty-printed,
  read-only, with the original bytes under ⋮ › Show original; it never rewrites the file. There is no bottom dock: Edit
  is an app-bar icon, Save a copy, Copy path and Details are in ⋮ (DEC-85).
- US-091.3 Given a tree, then nodes expand inline, parent keys stay sticky as in US-059.4, and an invalid file opens in
  Source with the error.
- CAC: A11Y.

## E-22 Changes view (M2)

### US-092 See what the agent changed
M2 | M | PM-33, UX-40, RD-31 | SR-21 | US-059, US-022 | U, I, E
As the owner, I want a read-only list of changed files with their diffs, so that I review the agent's work like the
Source Control view.
Out of scope: staging, commit and push (non-goal).
- US-092.1 Given a git repository, then changed, added, deleted and untracked files list with counts as the **second source** of the Changes view (the
  first is the session's own edits, DEC-155, US-155). A tap shows the diff, equal to `git diff` for that file (I).
- US-092.2 Given a folder that is not a git repository, then the git list says "Not a git repository" and the session list still shows. Given git is
  missing on the computer, then "git not found" shows in the git list.
- US-092.3 Given a binary file change, then "Binary file changed" shows with both sizes.
- US-092.4 Given a per-file diff (DEC-148), then CAC-CODE holds: code x-height 0.85 to 0.90 of the body x-height and
  line pitch 0.80 or less of the body pitch (C: glyph-box check). The same holds for the Changes view of US-155.
- CAC: A11Y, STATES, TEXT.

## E-23 Session organisation (M2)

### US-093 Rename a session
M2 | S | UX-49, PM-21 | SR-21 | US-017 | I, C
As the owner, I want to rename a session, so that I recognise it.
Out of scope: renaming the project folder.
- US-093.1 Given a new name, then `claude --resume <id> --bg -- "/rename <name>"` runs, and the Sessions list shows the name within
  5 s. An empty or blank name is refused ("Enter a name"); there is no other rule: no length limit and any first character,
  including "-"; control and bidi characters are removed on save with "Removed n hidden character(s)". Unicode and quotes pass through exactly
  (S: AC2 corpus). The rename dialog (SC-54) opens from the session menu with the field prefilled and selected.
- US-093.2 Given New session's optional "Name (optional)" field (US-030.5), when I start with a name, then the new session
  carries that name by the US-093.1 rules; with the field empty it keeps the CLI's own title (TN).
- CAC: A11Y, TEXT, HUMAN.

### US-094 Archive and unarchive
M2 | S | UX-49, PM-21, DEC-32 | — | US-017 | U, C
As the owner, I want to archive sessions I am done with, so that the Sessions list stays short.
Out of scope: archive marks shared with Visual Studio Code (US-122, Later); auto-archive after N days.
- US-094.1 Given Archive, then the session leaves its state section and appears in the Archived section (`archive` icon),
  which is collapsed by default and always at the bottom of the list, in both groupings (phone-local, DEC-32, DEC-69).
  Unarchive (menu, or the first revealed row button, US-142.1) restores it. A session that needs me returns to Needs you
  even when archived; its status icon stays the archived grey (DEC-165).
- US-094.2 Given the Archived section's ⋯ menu, then it holds Unarchive all and the batch actions of US-142.2.
- CAC: A11Y.

### US-095 Search and filter sessions
M2 | M | UX-04, UX-50, DEC-69 | — | US-017 | U, C
As the owner, I want to search and filter the one Sessions list, so that I find a session quickly.
Out of scope: full-text search in transcripts (US-104, E-37, M3).
- US-095.1 Given the search icon (or Ctrl+K with focus in the list; in the message box Ctrl+K opens the command menu,
  US-032.1), then the list's header row turns into a search field with ← to close, and
  the list filters in place with matches highlighted. Title and project match case- and diacritics-insensitively
  (US-047.1 fixtures). An empty query shows everything. A query has no length limit (DEC-150; a longer query only matches
  less). From 840 dp the field is a pill in the sidebar's search row.
- US-095.2 Given "Background only" (a switch in the ⋮ View menu) and the computer chip (US-100), then they combine with
  the query by AND, and the sections keep their order. "Needs you" items stay counted in the rail and launcher badge even
  when filtered out. The View menu lists no computers and no Needs you / Working filters, because the chip and the
  sections already show them (DEC-76).
- US-095.3 Given the former routes `inbox`, `background`, `archived`, `search` and `projects` (deep links and
  notification intents), then they open the Sessions list unfiltered, with Background only, with Archived expanded and
  scrolled to, with the search field focused, and grouped by Project (C; DEC-69).
- US-095.4 Given ⋮ › Sort… (SC-52, an anchored popover with a check on the current choice; also Settings › Sessions ›
  Sort), then the six familiar-vscode sorts are offered as Name A → Z, Name Z → A, Last active newest first, Last active
  oldest first, Status: needs you first (phone default, PARITY D-14) and Status reversed; the choice applies to every
  section except Needs you, which always stays oldest wait first (US-017.3). Name A → Z reorders the Recent section (C).
- US-095.5 Given a query with matches, then search results start with every section expanded, each hit row is square with
  the matched words highlighted, and the section ⋯ offers Expand all and Collapse all; ← or Esc clears the query (C).
- CAC: A11Y, TEXT.

### US-096 Group sessions my way
M2 | M | PM-21, PM-24, DEC-32 | — | US-017 | U, C
As the owner, I want phone-local groups, so that I organise sessions as in Familiar for Visual Studio Code.
Out of scope: sharing groups with Visual Studio Code (US-122, Later).
- US-096.1 Given Group (a Status | Project segmented row in the ⋮ View menu), then Status (default) shows the sections
  of US-017.3, and Project shows one collapsible group per project folder (the familiar-vscode Projects view; the
  current project uses `root-folder`), each sorted by state then age, with its own ⋯ menu (New session here, Open
  folder…, and the batch actions of US-142.2). Archived stays one collapsed group at the bottom. Both groupings use the status
  icon (DEC-165); relation colours are not used. Group headers are sticky (DEC-85).
- US-096.2 Given "Groups…", then custom groups (`layers` icon) can be created, renamed and deleted; deleting one moves its
  sessions back to ungrouped (no confirmation; the snackbar "Group deleted. Its n sessions are now ungrouped." offers
  Undo). Until the owner decides how custom groups show, they appear as extra groups in Project grouping with the
  `layers` icon. Move to group… (SC-78, a centred picker with Ungrouped and New group…) and Remove from group are in the
  session menu. The View menu offers only Status | Project and Groups…: the former phone-only groupings None and
  Computer are superseded (the computer chip filters by computer; PARITY D-15 is replaced by DD-R1).
- US-096.3 Given a session that is in no custom group, then its menu has no "Remove from group" (TN); given one that is, then it has (TP) (C).
- CAC: A11Y.

### US-097 Remove a session from the list, with a restore window
M2 | M | PM-21 | SR-21 | US-017 | I, C
As the owner, I want to remove a finished session from the list with 60 s to undo, so that a mis-tap costs nothing.
Out of scope: delete permanently (US-142) and restore from the trash (US-149).
- US-097.1 Given Remove from Background on a session with no worktree of its own, then the row hides and a persistent
  snackbar "Removed "<title>". It will be deleted from the list in 60 s." shows Restore and a visible countdown ("59 s");
  at 0 s `claude rm <id>` runs and the snackbar says "Removed" for 4 s. At 59 s Restore still works; at 61 s it is gone
  (limit ± 1, injected clock). Using the session meanwhile (open, rename, move, restart, delete) cancels the removal with
  "Removal cancelled: you used this session". Several pending removals stack into one snackbar "n removals pending ·
  Restore all · Show" (PARITY D-09).
- US-097.2 Given a session with its own worktree, or one that is working, then Remove is shown disabled with the reason
  ("It has its own worktree; remove it from the computer", "Stop it first").
- US-097.3 Given a running background session's menu, then "Show recent output" opens a read-only, full-bleed monospace
  view of the job's last 200 output lines with ANSI stripped, Copy and Open in Terminal (familiar-vscode `familiar.logs`;
  full screen below 600 dp, side sheet at medium, support pane from 840 dp). It is not offered for a saved session (TN).
  Empty: "No output yet".
- CAC: A11Y.

### US-098 Restart or kill a session
M2 | S | PM-21 | SR-21 | US-029 | I
As the owner, I want Restart and Kill, so that I recover a stuck session.
Out of scope: batch restart.
- US-098.1 Given Restart, then `claude respawn <id>` runs and the session id is unchanged. Given Kill, then a confirmation
  names the session and `claude stop <id>` runs. A swipe only reveals the Stop and Kill buttons (US-142.1); neither runs
  on a swipe.
- CAC: A11Y.

### US-099 Move a session to another folder
M2 | M | UX-28, SC-20, AR-13 | SR-21 | US-045, US-049, SPK-49 (live move only) | U, I, E
As the owner, I want to move a session to another folder, so that a session started in the wrong place continues in the
right one.
Out of scope: batch move (Later).
- US-099.1 Given a session in a Visual Studio Code panel or attached in a terminal, then the move is refused with the
  reason. Given a working session, then "Move when idle" shows.
- US-099.2 Given an idle session with a process, then the app asks to stop it first. Then
  `claude --resume <id> --bg -- "/cd <folder>"` runs and waits up to 20 s. The result is Moved (same id) or Not moved,
  with Retry and Open Terminal.
- US-099.3 Given the target needs trust, then US-043 applies.
- US-099.4 Given a live, idle session that this phone can type into (owner feedback 2026-12-22, DEC-141), then Move
  sends `/cd <folder>` to the live session as typed text, with no stop and no resume, and the session keeps its id; the
  progress, Moved, Not moved and trust states of US-099.2 apply unchanged. Given a session that is not live, the route
  of US-099.2 applies. Given the SPK-49 check fails on the installed CLI version, then only the US-099.2 route is used
  (I: id unchanged, 0 leftover processes; TN: a working session is never moved).
- US-099.5 Given the session's ⋮ menu (SC-15, SC-12 move mode), then "Move to current project" (shown only for a session
  outside the current project) and "Move to folder…" appear with the names, rules and disabled reasons of the Sessions
  list's long-press menu ("It is working. Move it when it is idle."); both names equal familiar-vscode's
  (`familiar.moveToCurrentProject`, `familiar.moveToFolder`; C).
- CAC: A11Y, HOST.

### US-142 Delete a session or a whole group permanently
M2 | M | PM-21, UX-30, DEC-88 | SR-21 | US-097, US-098 | U, I, C
As the owner, I want to delete sessions permanently from a row or a whole group, with running ones stopped first, so
that I clean up as in Familiar for Visual Studio Code 0.1.7.
Out of scope: deleting sessions open in Visual Studio Code or attached in a terminal (refused); restoring from the trash
(US-149).
- US-142.0 Given Delete permanently… on a stopped session, then a plan lists what moves to the trash on the computer (only
  existing items: transcript, session folder, background job folder, session environment, file history, tasks), the
  trash folder and its manifest, and the note "Your shared prompt history is not edited. Nothing is erased: you can
  restore it from Restore deleted session."; Cancel has focus and Delete is the danger button. After "Moving n items to
  the trash…" the snackbar reads "Deleted. Restore from ⋮ › Restore deleted session…" (familiar-vscode 0.1.7 deletion).
  The trash is `<config dir>/trash/familiar-<UTC>/` with `manifest.json`, the root familiar-vscode 0.1.7 uses. It lies
  outside the browse allowlist of US-066.1 and is read and written only by the fixed host script, never by the Explorer,
  preview, SFTP browse or search (DEC-114; TN: browsing the trash path is refused).
- US-142.1 Given a touch swipe left on a row, then it reveals the familiar-vscode 0.1.7 inline buttons, icon-only, in
  this order: Stop · Kill · Delete for a running background job (also a running archived one); Delete only for a stopped
  job, a saved conversation or an archived session without a process; Unarchive first on archived rows; none on an "In
  Visual Studio Code" row. The swipe only reveals: a full swipe runs nothing (TN). With a pointer the buttons show on
  hover. The same items stay in the session menu (long-press, Shift+F10) as the alternative to the swipe (P-129,
  WCAG 2.5.1).
- US-142.2 Given a section, project group or custom group with sessions, then its ⋯ menu has Delete all…, plus Stop all
  and Kill all… while a session below runs, destructive last (P-131). Not on the "In Visual Studio Code" node or search
  hits.
- US-142.3 Given Delete on a running background session, then one question "Stop and delete "<title>" permanently?"
  shows the plan and what stopping ends, with one danger button "Stop and Delete" and Cancel focused. Nothing stops
  before the button. On confirm the app cancels a waiting Remove, stops the session, waits until it ended, lists and
  plans again, then deletes. If it still runs, a new job appeared or the plan grew, nothing is deleted and the reason
  shows (P-133; I on the fake host: the session is gone from `claude agents --json` and 0 processes are left).
- US-142.4 Given Delete all… on a group of 5 with 2 running and 1 open in Visual Studio Code, then one question names how
  many are stopped first and which, the open one is skipped and counted, and the result reads "Deleted 4 · skipped 1
  (open in Visual Studio Code)" (P-134; limit cases 0 running and all skipped).
- US-142.5 Given a chat-panel process with no conversation (no transcript), then no section, group, count or search
  shows it (P-135; TN).
- CAC: A11Y, HOST, HUMAN.

### US-149 Restore a deleted session from the trash
M2 | M | PM-21, DEC-88, SC-57 | SR-21 | US-142 | U, I, C
As the owner, I want to bring back a session I deleted permanently, so that a mistaken delete costs nothing, as in
Familiar for Visual Studio Code 0.1.7.
Out of scope: emptying the trash from the phone; restoring as a copy.
- US-149.1 Given ⋮ › "Restore deleted session…" on the Sessions list, then a page lists the trash entries per computer:
  title, folder, "Deleted <local time with offset>" and the item count, newest first. Empty: "Trash is empty".
- US-149.2 Given a tap on an entry, then a confirmation lists the items it puts back, with Cancel focused and Restore; on
  Restore the items move back by the entry's manifest, the session appears in its section as before (saved or
  background), and its row is outlined once (I on the fake host: the session is listed by `claude agents --json` again,
  0 processes left).
- US-149.3 Given an entry whose manifest is unreadable or corrupt, then it shows disabled with "Could not read the trash
  manifest" (TP), and the other entries still restore (TN). Given a session with the same id exists again, then Restore is
  refused with "A session with this id exists again. Remove the newer one first." and nothing moves.
- US-149.4 Given no connection to that computer, then its entries are shown disabled with "Connect to restore".
- CAC: A11Y, STATES, TIME, HOST, HUMAN.

## E-25 Multi-host overview and computer import (M2)

### US-002 Import computers from an ssh_config file
M2 | M | UX-08 B, SC-03 | SR-37, SR-38 | US-001 | U, C, E
As a user with an `~/.ssh/config`, I want to import its entries, so that I do not retype them.
Out of scope: `IdentityFile`, `ProxyJump` and `Match` handling (SR-46, Later); any network call during import;
receiving files from other apps (SR-37).
- US-002.1 Given a file chosen in the system picker, when it holds `Host`, `HostName`, `User` and `Port`, then the sheet
  lists each concrete `Host` with those four values, and nothing else in the file is used.
- US-002.2 Given `Host *` or another wildcard pattern, then it is not offered as a computer (TN). `Host a b` yields two
  entries (TP).
- US-002.3 Given an `IdentityFile`, `ProxyJump` or `Include` line, then the entry imports without it and shows "Ignored:
  IdentityFile, ProxyJump". No key file is opened.
- US-002.4 Given a 0-byte file or a binary file, then the import shows "No entries found". A file of 262,144 bytes is
  parsed; a file of 262,145 bytes shows "File too large" (limit ± 1). The app does not crash.
- US-002.5 Given the app manifest, then the import is reachable only through the system picker. Familiar declares no
  inbound file or share intent filter (SR-37 manifest allowlist, MI check in CI).
- CAC: A11Y, TEXT.

### US-008 Reach one computer at several addresses
M2 | M | UX-17 | SR-04 | US-001, US-006 | U, I
As the owner, I want one computer with a LAN and a Tailscale address, so that the same sessions appear at home and away
without duplicates.
Out of scope: Wi-Fi-SSID-based switching (needs location, rejected in SEC-45).
- US-008.1 Given two addresses in order, when both answer, then the first reachable one is used and the chip names the
  route.
- US-008.2 Given address 1 times out after 3 s, then address 2 is tried without waiting for the backoff.
- US-008.3 Given address 2 presents a key other than the pinned one, then US-006.3 applies, with no silent fallback.
- US-008.4 Given 0 addresses, then Save is disabled. Given any number of addresses (owner rule 2026-12-22, DEC-150: no
  count limit), then Save works, the order is kept and each address is tried in turn with the timeout of US-008.2 (TP 6 and
  20 addresses saved; TN 0).
- CAC: A11Y, HOST.

### US-100 See all my computers in one Sessions list
M2 | M | UX-04, PM-25 | SR-43 | US-017, US-008 | U, C, I
As a multi-machine user, I want one Sessions list across computers, so that I see who needs me anywhere.
Out of scope: filters (US-095); groups shared with Visual Studio Code (Later).
- US-100.1 Given 2 or more computers, then the sections of US-017.3 hold the sessions of all computers, each row with its
  computer label, and the computer chip in the header ("● All ▾", a status dot plus the name, dot only below 360 dp)
  narrows the list to one computer. Disconnected computers keep their last-known rows with age, and a 32 dp footer line
  (sidebar) or one-line banner (compact) says which are not connected; with all connected it is hidden (DEC-75).
- US-100.2 Given 1 computer, then the chip shows that computer and offers no choice (same layout as US-017).
- CAC: A11Y, STATES, TIME, HOST.

### US-101 Get notified from several computers
M2 | M | PM-25, UX-62 | SR-43 | US-057, US-100 | I, D
As a multi-machine user, I want the background connection to cover every computer with a watched session, so that no
alert is missed.
Out of scope: always-on connections to idle computers (policy "Always" covers that).
- US-101.1 Given sessions working on 2 computers, then both stay connected under one service notification ("Connected to
  2 computers…"). A computer with nothing working or waiting disconnects after 10 min.
- US-101.2 Given 2 computers connected in the background with one working session each, then battery drain is 3 %/h or
  less (Proposal P-13), measured by the NFR-R4 method (`batterystats`, 2 h) `[release]`.
- CAC: HOST, BUDGET.

## E-36 Adaptive layouts: panes, fold postures, keyboard and mouse (M2)

Owner requirement 8 (2026-12-21). From M1, every screen adapts through CAC-ADAPTIVE; US-134 (Sessions sidebar and session
side by side), US-135 (sticky "Needs you" bar) and US-136 (continuity) are also in M1. The stories below add the M2 large-screen
layouts. Sources: `aspects/ux-large-screens.md` (LS-nn, pane model §1, per-screen table §3, shortcuts §4, test matrix §5,
QA-37), plus UX-06, UX-80 and PM-58. Pane names (prototype: sidebar, main, support pane): L = the Sessions sidebar or a
list screen, D = main (the chat or a detail), S = support pane (files, a file, editor, terminal or plan).

### US-125 Use list and detail on every list screen, with menus that fit the screen
M2 | M | LS-05 (M2 part), LS-06, LS-31, LS-04 (M2 part), PM-58 | SR-43 | US-134, US-044, US-059, US-060 | U, C, E
As a tablet or foldable user, I want project, computer and file details to open beside the Sessions sidebar on a wide
screen, so that every list shows its detail beside it.
Out of scope: Sessions → session (US-134, M1); a resizable divider (LS-32, Later). Projects are a grouping of the
Sessions list (US-096.1), not a separate screen (DEC-69).
- US-125.1 Given an expanded or wider window, then project detail, Computers, Computer detail and Settings open in main
  beside the sidebar, and the file tree and the preview pair as L + D, with the LS-06 resize rules of US-134 (C at
  839/840 dp).
- US-125.2 Given any width, then pickers (mode, command menu, model and effort, @file, Quick Open, switch project, move
  to group, output style) are centred popup modals (DEC-94), and short action menus (row ⋮, app-bar ⋮, composer ⋮,
  section ⋯) are the compact anchored popover of DEC-76 (no title bar, 40 dp touch or 32 dp pointer rows per DEC-99, at
  most 280 dp wide and 70 % high); they fall back to a bottom sheet only without an anchor or with more than 10 items on
  compact. Content-heavy surfaces (plans, diffs, forms) are a bottom sheet on compact, a dialog at medium and a side
  sheet from expanded; confirmations are centred dialogs 560 dp or narrower (LS-31; C at 599/600 and 839/840 dp).
- US-125.3 Given the LS-30 spike passed, then navigation may use the platform's adaptive navigation scaffold. The
  layouts and screenshots equal the hand-rolled M1 version (LS-04; C screenshot diff = 0).
- CAC: A11Y (focus moves L → D in order), STATES, HOST, BUDGET.

### US-130 Use the app half-folded
M2 | M | LS-09 (M2 part), LS-10 (M2 part), LS-11, LS-12 | — | US-134, US-135, US-133 | C, E
As a foldable user, I want layouts that respect the fold, so that nothing hides in the hinge and half-folded use works.
Out of scope: dual-screen devices with a physical gap wider than the platform's reported hinge.
- US-130.1 Given book posture (half-opened, vertical fold), then L sits on the left half and D on the right; in a session
  Chat is left and S right when each half has the least width of its pane (US-133.1, US-137.1); otherwise S takes the
  place of the chat. The divider sits on the fold bounds (LS-12; E on the foldable emulators).
- US-130.2 Given tabletop posture (half-opened, horizontal fold), then the transcript or terminal output is in the upper
  half. The composer docks at the top of the lower half (full pane width, 24 dp below the fold), followed by the agents
  panel content of US-024.5 as compact rows filling the rest; card buttons and the extra-keys row are in the lower half too, and there is no floating card or
  empty half (DEC-83). Nothing
  interactive lies within 24 dp of the fold (LS-11; the 24 dp value is an LS assumption, Proposal P-18).
- US-130.3 Given a pending card in tabletop posture, then its buttons are in the lower half. In two panes with S open,
  the pending card stays in D, never in S; the "Needs you" bar shows only below 840 dp (US-135.1) (LS-09).
- US-130.4 Given a fold or unfold during a session, an open card or an edit, then US-136 holds, and the approval in
  progress is not cancelled. Oracle: after the fold, the card is still Pending, and the BiometricPrompt reported by
  `dumpsys window` is on the display that now hosts the app (E on the foldable emulator).
- CAC: A11Y.

### US-131 Use the app in split-screen and resizable windows
M2 | M | LS-01, LS-16, LS-17 | SR-32 | US-125, US-136 | C, E
As a user who multitasks, I want resizing and split-screen to stay smooth and safe, so that I can keep the app next to
another app all day.
Out of scope: two Familiar windows at once (LS-19, Later); the desktop default window size (LS-18, Later).
The M1 basics (split-screen works, unfocused updates, minimum size) are in CAC-ADAPTIVE and US-136; this story adds the
M2 performance and safety checks.
- US-131.1 Given split-screen at 1/3, 1/2 and 2/3 of a tablet and a phone, then each layout follows its window width
  class, not the device; 1/3 of a tablet is compact.
- US-131.2 Given a freeform window resized from 320 dp to full screen in 10 dp steps, then the outcomes are:
  - at every step, a C test lays the screen out at that width and asserts that every control's bounds lie inside the
    window and that no text node reports overflow (the instrument for "no clipped control");
  - the layout changes only at the 600, 840 and 1200 dp boundaries (screenshot diff between neighbouring steps is 0
    except at those boundaries);
  - frame timing during a continuous drag-resize on the emulator meets NFR-R8 `[release]`.
- US-131.3 Given FLAG_SECURE surfaces (US-072.1) in split-screen, then the protection still applies to Familiar's window.
- CAC: A11Y.

### US-126 Work from a hardware keyboard
M2 | M | LS-22, LS-23 (M2 part), LS-24, LS-25, UX-80, DEC-64 | — | US-125, US-027, US-041, TE-158 | U, C, E
As a tablet user with a keyboard, I want app shortcuts that I can discover, so that I work without touching the screen.
Out of scope: user-defined key bindings. Enter sends from M1 (US-027.5). Focus navigation is in CAC-ADAPTIVE from M1.
- US-126.1 Given a hardware keyboard, then this set works and is published to the system helper (Meta+/) and to the
  in-app Keyboard shortcuts sheet (Ctrl+/ or Settings › Keyboard; grouped, with the note "No shortcut ever approves a
  card"):
  - Ctrl+. interrupts the running turn;
  - Ctrl+K works by focus: in the Sessions list it searches sessions (US-095.1), in the message box it opens the command
    menu (US-032.1); Ctrl+N starts a new session; Ctrl+B collapses or expands the sidebar;
  - Ctrl+` toggles the Terminal and Ctrl+Shift+E toggles Files; Shift+Tab cycles the session's permission modes (US-102);
  - Ctrl+[ and Ctrl+] go to the previous and next session;
  - Ctrl+P opens Quick Open;
  - Ctrl+F finds, Ctrl+H replaces and Ctrl+S saves in the editor;
  - Ctrl+= and Ctrl+- change the terminal font size;
  - Esc closes the top overlay, then the support pane, and clears search.
  There are no Ctrl+1/2/3 view shortcuts: Chat, Terminal and Files are not tabs (DEC-71).
- US-126.2 Given Esc in the composer from 840 dp with a hardware keyboard and no overlay or support pane open, while a
  turn runs, then Esc stops the turn; no hint is drawn (DEC-158, TN: the text "Esc to stop" appears nowhere). In every other case Esc never interrupts a turn
  (TN at 839 dp, TN with a sheet open), and Esc never answers a card (TN). Ctrl+. while idle does nothing (TN).
- US-126.3 Given an approval card, then no shortcut answers it (US-035.7, LS-24). Each of the above shortcuts, pressed
  while a card shows, produces no answer (TN, U on the key router).
- US-126.4 Given the terminal has focus, then app shortcuts work only as Ctrl+Shift+<key> (Ctrl+Shift+E still toggles
  Files), and every other key, Ctrl+` included, goes to the PTY (LS-25).
- CAC: A11Y, HUMAN.

### US-132 Use a mouse or trackpad
M2 | M | LS-26 (M2 part), LS-27 | — | US-125 | C, E
As a user with a mouse or trackpad, I want hover, right-click and zoom, so that the app feels native on a tablet setup.
Out of scope: custom cursors and scrollbars (LS-26 M3 part, Later); drag and drop (US-138). Basic click, select and
scroll are in CAC-ADAPTIVE from M1.
- US-132.1 Given a pointer over a row, button, link or file item, then it shows a hover state, and icon buttons show
  tooltips.
- US-132.2 Given right-click on a session row, file or message, then the same menu as long-press opens, placed next to
  the item.
- US-132.3 Given the scroll wheel or two-finger scroll, then lists, the chat, the terminal scrollback and the CSV grid
  scroll; horizontal scroll works in code blocks and tables.
- US-132.4 Given a text selection by drag in the chat or a preview, then it can be copied, and the clipboard rules of
  US-072.3 apply.
- US-132.5 Given Ctrl+wheel or a pinch on a file preview, a diff or the terminal, then the content zooms; in the terminal
  the font size changes and the PTY is resized (US-041.5).
- US-132.6 Given these ACs, then hover, right-click, wheel and pinch run as C tests with injected mouse events on the JVM
  (TE-155 input injection). On the emulator, hover and right-click run in SPK-40's pointer check; any pointer case it
  cannot script runs as the recorded manual procedure of TE-155 `[release]`.
- CAC: A11Y.

### US-133 See a file, the editor or the plan beside the chat
M2 | M | LS-07, LS-09 (S placement), UX-02, DEC-71 | — | US-134, US-026 | C, E
As a tablet user, I want files, a file, the editor or a plan next to the chat, so that I review the agent's work while it
explains it.
Out of scope: the terminal beside the chat (US-137); a resizable divider (LS-32, Later).
- US-133.1 Given the Files toggle in the session app bar (Ctrl+Shift+E; a `folder_open` icon button with
  `aria-pressed`, never a tab), a tap on a file path in the chat (US-026), "Open plan" or Edit, then the content opens as
  the support pane S with a 48 dp header (icon, title, ×). S sits beside the chat only when the chat keeps 400 dp or
  more and S gets its 320 dp minimum (in practice from about 720 dp of main width); otherwise, and always in tabletop
  posture, S replaces the chat in main and Back returns. In book posture the chat takes the left half and S the right
  half under the same two minimums, at any window width (US-130.1). Below 840 dp, flat, it opens full screen. Below 400 dp of
  width the Files toggle moves into ⋯ (DEC-71; C at 399/400, 719/720, 839/840 dp; collapsing the sidebar re-evaluates).
- US-133.2 Given S is open, then × or Esc closes it, and the chat keeps its scroll position. Terminal and Files share S;
  the last one toggled wins.
- US-133.3 Given the full-screen card detail or the plan review at expanded width, then it opens in S, while the inline
  card stays in D (LS-09). With focus in S, the US-035.7 and US-037.4 no-shortcut tests pass
  unchanged (TN).
- CAC: A11Y (focus order D → S).

### US-137 See the terminal beside the chat
M2 | M | LS-08, LS-15 | SR-26 | US-133, US-041 | C, E, I
As a power user on a large screen, I want the terminal next to the chat, so that I never switch blind between them.
Out of scope: two terminals at once.
- US-137.1 Given the Terminal toggle (US-041.1) at 840 dp or wider, then the terminal opens in the support pane beside
  the chat only when the chat keeps 400 dp or more and the terminal gets its 560 dp minimum (in practice from about
  960 dp of main width); otherwise, and always in tabletop posture, it replaces the chat. In book posture the chat takes
  the left half and the terminal the right half under the same two minimums (US-130.1). Below 840 dp, flat, the
  toggle swaps the main view between chat and terminal, and the same button switches back (DEC-71; LS-08; C at 839/840,
  959/960 and 1199/1200 dp).
- US-137.2 Given the terminal pane opens, resizes or closes, then the PTY columns and rows follow the pane (US-041.5); the
  TUI is not garbled (E with a full-screen TUI fixture on the fake host).
- US-137.3 Given the terminal pane focused, then keys go to the PTY per US-041.7; given the chat composer focused, then
  Enter sends per US-027.5.
- CAC: A11Y, HOST.

### US-138 Drag a file into the prompt
M2 | M | LS-29 (M2 part) | SR-37, SR-20 | US-031, US-059, US-133 | C, E
As a tablet user, I want to drag a file from Files into the composer and drop text from other apps, so that I build
prompts quickly.
Out of scope: uploading a dropped image or file (that is the Attach flow of US-103, M3); dragging a session onto a project (Later);
dragging out to other apps (Later).
- US-138.1 Given a file dragged from the Files list or S into the composer, then `@<relative path>` is inserted at the
  drop point, as US-031.2 does.
- US-138.2 Given plain text dropped from another app, then it is inserted into the composer and never sent (SR-37,
  CAC-HUMAN). Control characters are stripped as in US-027.2 (TP with an `ESC[201~` payload).
- US-138.3 Given an image or file dropped from another app, then it is not refused: it goes through the same Attach path
  as the + menu (US-103: picker-less upload with progress and Cancel, then `@path` in the message). Until US-103 ships the
  drop is left to the system (nothing is intercepted, nothing is lost) (TP the Attach flow opens with the file; TN a
  text drop still inserts, US-138.2).
- CAC: A11Y (drop target announced), HUMAN.

## E-38 Permission-mode switch (M2)

### US-102 Change the permission mode from the composer
M2 | M | UX-45, SEC-23, DEC-39, DEC-72, DEC-73 | SR-18, SR-13 | US-129, SPK-28 | U, I, E
As the owner, I want to switch a session to any mode that session allows, from the composer, with one confirmation for
the modes that skip asking, so that the phone works as a remote with no restrictions of its own.
Out of scope: launching a session with bypass allowed that was not allowed at the computer; changing approval cards
(they keep the biometric on every approval).
- US-102.1 Given the mode button of US-129, then a tap opens the mode picker, a centred popup modal (DEC-94), listing
  exactly the session's own `permissionModes`, as reported by the SPK-28 mechanism, in the CLI order default →
  acceptEdits → plan → auto → bypassPermissions (labelled Ask first, Edit freely, Plan only, Auto and Bypass; DEC-145), one line each with a muted effect hint (full text in the tooltip), the
  current one checked with a check icon and no radio circles. With a hardware keyboard Shift+Tab cycles the same list (C). Cases: a session with
  4 modes lists 4 and no bypass (TN); a session launched with bypass allowed lists 5 (TP); an unknown set shows the
  Terminal path.
- US-102.2 Given acceptEdits, auto or bypassPermissions, when I pick it, then one confirmation names the effect (for
  bypass: "Runs every tool without asking. No approval cards appear.") and no biometric is asked (DEC-73). Default
  and plan need no confirmation (TN). Cancel leaves the mode unchanged.
- US-102.3 Given the mechanism SPK-28 chose, then after the switch the hook's `permission_mode` equals the confirmed mode
  in 20 of 20 runs (I). If SPK-28 failed, the switch is hidden and the Terminal path shows.
- US-102.4 Given the mechanism, then it never emits `updatedPermissions` from a phone answer unless a decision record
  narrows SR-13 first (`setMode` is only reachable through `updatedPermissions`).
- US-102.5 Given a session in bypassPermissions, then the mode button shows `lock_open` + "Bypass" in the warning colour,
  the composer border is danger, the row shows "Bypass" on line 2, and nothing else is blocked; no card appears because
  the CLI asks nothing (DEC-73).
- US-102.6 Given the full plan review (US-037), then the two approvals are the ones of the CLI dialog: manual edits (default) and auto mode (US-207.4, DEC-176).
- CAC: A11Y, HUMAN.

## E-39 Chat, composer and explorer extras (M2)

### US-025 View images in the chat
M2 | M | UX-41, RD-22 | SR-24 | US-020, US-063 | U, C, D
As the owner, I want screenshots in the conversation shown as thumbnails, so that I see what the agent saw.
Out of scope: attaching images (US-103, M3); zoom (US-117, M3).
- US-025.1 Given an image entry, then a thumbnail decoded to screen width shows; a tap opens it full screen. The images
  of a user message are tiles with a 56 dp thumbnail and the name (US-190).
- US-025.2 Given an image over 50 MP or a truncated image, then "Image too large" or "Cannot show image" shows, and PSS
  stays within NFR-R1.
- CAC: A11Y (each image has a text label), BUDGET.

### US-032 Open everything from the command menu
M2 | L | UX-44, SC-22, DEC-89, DEC-94, DEC-108 | — | US-027, SPK-46 | U, C, I
As the owner, I want one filterable command menu in the composer, so that every session, model, setup and help action is
one tap away without remembering commands.
Out of scope: running a command without sending it; any sign-in, account switch or sign-out (P4).
- US-032.1 Given `/` in the composer footer, `/` typed at the start of the box, or Ctrl/Cmd+K with a hardware keyboard
  and focus in the message box (in the Sessions list Ctrl+K searches instead, US-095.1), then a centred modal (520 dp
  wide at most) opens with "Search commands…" (DEC-145) pinned on top (autofocus with a keyboard,
  never on touch) and one list as its only scroller. Sections, each header with an icon: Context (Attach file, Mention
  a file), Session (Agents, Workflow runs, Rewind, Bookmarks, Export session, Compact conversation with "{pct}% of context
  used", Start fresh (hint "Clears this session") with one confirmation), Model (Model, Effort; the Fast mode and "Fall back when a
  message is flagged" switches only as US-032.5 allows; no Workflows switch, DEC-135), Customize (US-143), Settings (App settings, Focus view switch "Hide tool
  calls", default off), Account (Usage, US-144, and a muted line "Sign-in is managed by the command line tool on your computer · Open
  Terminal"), Support (Status, Help docs, Report a problem, a version footer "Familiar {version} · agent {agentVersion}"; shared wording, DEC-145).
- US-032.2 Given a filter, then it matches labels, hints and the session's own slash commands (custom commands and skills
  found on the computer), which show as a "Commands" section, also in a new chat and for a stopped session (US-032.6); ↑/↓, Enter and Esc work; free typing in the composer
  always works. What each command does on the phone (opens here, belongs to the terminal, is sent) is US-226.
- US-032.3 Given a row whose story or spike is not shipped (for example Customize before SPK-42), then the row is absent,
  never a dead entry (TN). Each row is one 32 dp line (40 dp touch) with icon, label, muted hint and a right-side value,
  switch, slider or ›; a source such as "Built-in", "Project" or "Skill" is muted text, never a tag box.
- US-032.4 Given a row that opens another screen (for example Bookmarks or Status), then the menu hides while that screen
  is open and returns when its back button closes it. Given Focus view on, then tool groups, diffs and thoughts collapse to
  one-line headers until it is turned off (phone-local, DEC-183, US-217; TN: assistant text and cards still show).
- US-032.5 Given the command menu's Model section, then it has no Workflows switch (it would write the user's settings;
  DEC-135), and the Fast mode and "Fall back when a message is flagged" switches are hidden until a spike lists a
  documented route for each (SPK-46 did not test them; orchestrator decision 2026-12-21, option (a)). Once a route is
  listed, a tap applies the change by typing the CLI's documented slash command through the PTY as one user action
  (CAC-HUMAN), and the switch shows the new state once the transcript or the CLI confirms it, else "Not confirmed" after
  10 s (TN today: none of the three switches is shown; DEC-108).
- US-032.6 Given a chat that has not started or a session without a process, then the list holds the user's own and the folder's commands and skills too. It is read
  only for a folder the CLI trusts (the read runs the CLI in it); another folder shows the built-in and the user's own ones. Given a command or skill added while the
  chat is open, then it is listed the next time the menu opens: a cheap fingerprint of the command and skill folders and the enabled plugins decides whether the CLI
  runs again, once for each folder, and a failed read is tried again after 60 s at the earliest. The menu and a send never wait for it (I: 10 openings without a
  change start 0 processes, one with a new skill starts 1; TN an untrusted folder starts 0) (DEC-230).
- CAC: A11Y, HUMAN.

### US-033 Choose the model and effort
M2 | S | UX-45, SC-23, DEC-79 | — | US-027 | C, I
As the owner, I want a model · effort chip in the composer footer, so that I switch models without typing.
Out of scope: listing models from an API.
- US-033.1 Given the chip (or "Model: <name> · <effort>" in the composer ⋮ when the chip overflowed, the command menu's
  Model and Effort rows, or `/model`), when I pick a model or an effort in the model picker (a centred modal with two
  sections, Model and Effort (Low, Medium, High, Extra high), a check on each current choice; DEC-94), then
  `/model <name>` (and the effort command the CLI documents) is sent as a message, and the chip shows the choice once the
  transcript confirms it (an effort level at once, as pending: US-033.2). If no confirmation arrives within 10 s, the chip shows "Not confirmed". The chip shows the
  CLI-reported model name as data, never as our branding.
- US-033.2 Given a chosen effort level, then it stays chosen and reads "<level>, applying…" in the picker, the chip and the command menu until the CLI took it,
  whatever else changes meanwhile; "<level>, queued" while a card waits, the computer is not connected or no process runs the session, and it is sent once that ends. During a turn the
  CLI's own line on the screen confirms it and a row says "It applies from your next message; the running turn keeps the old level." A level that cannot be set goes
  back with the reason (DEC-195; U: confirmed by a record, by the screen, by neither; C: applying, queued, an unrelated update in between).
- CAC: A11Y, HUMAN.

### US-048 Pin a project and give it a short name
M2 | S | UX-20, UX-25, PM-24, DEC-32 | — | US-044 | U, C
As the owner, I want to pin projects and give them aliases on the phone, so that long paths stay readable.
Out of scope: sharing aliases with Visual Studio Code (US-122, Later).
- US-048.1 Given Pin, then the project appears in a Pinned section at the top; Unpin removes it.
- US-048.2 Given an alias, then every row and title uses it, and the real path stays visible in details. An empty alias
  reverts to the folder name. An alias has no length limit (DEC-150): any length is stored whole; rows and titles shorten it with an ellipsis, the details show it whole (TP 200 graphemes kept; TN an alias of hidden characters only reverts to the folder name).
- CAC: A11Y, TEXT.

### US-069 Open a file by name
M2 | M | UX-66, SC-30 | SR-21, SR-19 | US-059 | U, C, I
As the owner, I want fuzzy search over the project's files, so that I open a file in a few keystrokes.
Out of scope: searching file contents (US-104, M3).
- US-069.1 Given Quick Open (Ctrl+P, or the search icon in Files), then a picker (a centred popup modal with the filter on
  top and one-line rows with file-type icons; DEC-94) shows recent files first, and fuzzy matches update as I type.
  Git-ignored files are listed last and dimmed, with no toggle (DEC-81). Credential deny-list paths never appear; Enter
  opens the file.
- US-069.2 Given 100,000 files, then the first results show within 1 s on LAN (I).
- CAC: A11Y, TEXT.

### US-070 See what is inside an archive
M2 | M | RD-29 | SR-24 | US-060 | U, I
As the owner, I want zip, tar and gz entries listed without extracting, so that I can see what a build produced.
Out of scope: extracting files; 7z and rar listing.
- US-070.1 Given a zip, then entries list from the central directory by range read, with no full download, each with
  path, size and compressed size, and "Encrypted entry" where the entry is encrypted. Names with
  `..`, absolute paths or escapes show as data (marked) and are never followed.
- US-070.2 Given a truncated archive, then the entries found so far show, with "Archive is incomplete".
- CAC: A11Y, TEXT.

### US-139 Quote a selection, fork or rewind from a message
M2 | L | UX-33, UX-36, DEC-87 | SR-20 | US-027, US-020, SPK-41 | U, C, I
As the owner, I want to quote part of the chat into my next message and to fork or rewind from one of my messages, so
that I steer the agent as in the extension's chat.
Out of scope: merging forks; restoring changes made by shell commands, subagents or through symlinks (the CLI's code
rewind does not cover them, US-139.6).
- US-139.1 Given a text selection in any transcript block (assistant text, code, tool output), then a small Quote chip
  (`format_quote`) shows beside it; a tap inserts the selection at the caret as a Markdown quote (`> ` per line, then a
  blank line) and focuses the composer, without sending (CAC-HUMAN; U for empty lines, CRLF and RTL text).
- US-139.2 Given a user message, then a muted ↶ button beside the bubble (50 % opacity, 100 % on hover or focus) opens
  Rewind to here · Fork from here · Edit and resend · Copy, each with its icon. The timestamp sits under the bubble, and
  attachment chips sit inside it above the text.
- US-139.3 Given Rewind to here, then the question of US-160.1 opens with Cancel focused; on confirm the session goes back through the guarded driver (options
  chosen by label, CLI version in the known-good set); later entries show as Rewound, derived from the `parentUuid` chain
  because the CLI writes no marker; a rewind cannot be undone forward and is lost if the session ends before the next
  prompt (the dialog says so); and the composer is pre-filled with this message's text, not sent. Edit and resend is
  Rewind plus that pre-fill (DEC-127, DEC-136).
- US-139.4 Given Fork from here, then a new session "Fork of <title>" with the transcript up to this message is created
  by `/branch` for the latest message, and by the guarded driver (`/branch` then rewind) for an older message, opens,
  appears in the Sessions list, and has the message text in its composer. Invariant (I): for the latest message by
  `/branch` the original transcript gains one bookkeeping line, so the old file is a byte prefix of the new one; with
  `--resume --fork-session` on a session that has exited, the original SHA-256 is unchanged (DEC-136).
- US-139.5 Given the CLI version is not in the driver's known-good set, or the screen does not match, then Rewind, Fork
  from an older message and Edit and resend are hidden and "Open Terminal" is offered (TN: no key is sent into an unknown
  dialog) (DEC-127).
- US-139.6 Given the command menu's Session › Rewind or a typed `/rewind`, then every message of the conversation is listed, newest first, 50 at a time
  with "Show 50 more" and a search over all of them (DEC-191; C: 50, 51, 120 messages), and it offers the CLI's own rewind of the code and the conversation
  to a chosen earlier message, with one confirmation that names what goes back; code rewind is offered (SPK-41: 6/6 by
  SHA-256), and the confirmation says that changes made by shell commands, subagents and through symlinks are not
  restored (DEC-136).
- CAC: A11Y, TEXT, HUMAN.

### US-143 See the computer's setup from the command menu
M2 | M | UX-44, DEC-89, SC-89..SC-95 | SR-19, SR-21 | US-032, SPK-42 | U, I, C
As the owner, I want to see the MCP servers, plugins, hooks, instructions, memory, output style, permission rules and
sandbox that my `claude` uses on the computer, so that I understand a session's behaviour from my phone.
Out of scope: the switches and edits the prototype shows on these screens (US-150); reading credentials.
- US-143.1 Given the Customize section of the command menu, then Connected tools (hint "MCP servers"), Plugins, Slash
  commands, Hooks, Instruction files (the CLAUDE.md files in scope), Memory, Output style, Permission rules and Sandbox
  (shared wording, DEC-145) each open a read-only
  list or document view, built only from the documented sources SPK-42 found; Familiar's own hook entries are marked as
  Familiar's (U on fixtures; I on the fake host). Each is one scroller of one-line rows with a leading icon: MCP servers
  with transport and a status dot (no tool count: only the CLI's interactive view has it); plugins with name, version and source;
  hooks grouped by event, a user-scope hook showing only its executable name (never its matcher or full command,
  DEC-128); instruction and memory files with path and size (a tap opens the file in the preview, US-060, except the
  user's own CLAUDE.md below); permission rules with their scope (user, project, local), filterable by scope; sandbox
  state with its write paths and network allow-list. They are bottom sheets on compact and dialogs from 600 dp.
  User-scope hooks, permission rules and sandbox come from Familiar's host read helper through a key allowlist; the
  user's own CLAUDE.md shows path and size only; Status never shows the authentication variable or the base URL
  (DEC-128, DEC-135).
- US-143.2 Given a source that is missing, unreadable or of an unknown format, then that row shows "Not available on this
  computer" with Open in Terminal, and no other row is affected (TN).
- US-143.3 Given any value that looks like a secret (token shapes, `env` values of MCP servers, `apiKeyHelper` output),
  then it is never fetched or shown: only its name with "hidden" (SR-19; TP and TN with a token-shaped fixture and a
  plain value).
- US-143.4 Given a transcript, then instruction and system-prompt attachments it carries (the user's CLAUDE.md, the
  prompt snapshot, the environment) never reach the phone's screen, log or memory dump (TN with a canary; the host
  helper drops them) (DEC-128).
- US-143.5 Given Permission rules, then a section **Directories** follows the mode: the working folder, marked, then each added folder with where it comes from (user, project or local
  settings, or this session). A tap opens the folder in Files, a missing one says so, and **Add directory…** opens the picker of US-152 when the session can take one.
  Project settings count only in a folder the CLI trusts. Nothing is written to a settings file (I on the fake host; TN: an untrusted project adds none) (DEC-230).
- CAC: A11Y, STATES, TEXT, LOG.

### US-144 See usage and status
M2 | S | DEC-89 | SR-19 | US-032, SPK-42 | U, I
As the owner, I want plan usage and the versions in play on this computer, so that I know my limits and what to report.
Out of scope: sign-in, account switch or sign-out (P4); any request to an Anthropic service from the phone.
- US-144.1 Given Account › Usage (SC-96), then the usage the computer's `claude` reports through the SPK-42 mechanism
  shows the tokens used today (summed from the session transcripts); the session and weekly plan bars stay hidden until
  they are proven on a computer signed in with a subscription (DEC-133). It shows "Updated hh:mm" and Refresh; a muted line says sign-in is managed by `claude` on the computer, with Open
  Terminal. If none is available, "Usage is not available on this computer · Open Terminal" (TN).
- US-144.2 Given Support › Status (SC-97), then Familiar's version, the `claude` version, the session's model, the
  computer's name and host, the connection state, an MCP summary and the state of Familiar's hook show read-only, with
  Copy details; the command menu's version footer reads "Familiar <version> · claude <version>".
- CAC: A11Y, STATES, TIME.

### US-150 Change the computer's setup from the command menu
M2 | M | UX-44, DEC-89, DEC-108, SC-89..SC-95 | SR-13, SR-19, SR-21 | US-143, SPK-42, SPK-46, US-083 | U, I, C
As the owner, I want to switch an MCP server or plugin on or off, pick an output style and turn a project's sandbox on
or off from my phone, so that I adjust a session's setup without going back to the desk.
Out of scope: installing plugins or MCP servers (done in the computer's terminal, and a muted line says so); adding or
changing permission rules from the phone (Familiar never adds a rule of its own; SR-13, OB-24, DEC-237); editing credentials or `env` values.
Gate: SPK-42 reads each source, and SPK-46 (the write question) must find a documented, reversible route to apply each
change; a control without a route is absent and its view stays read-only (TN; DEC-108, which narrows the read-only
clause of DEC-89) (results 2026-12-21: 4 of 5 controls proven; the per-hook switch has no route, DEC-130).
- US-150.1 Given MCP servers (SC-89), then each server row has an enabled switch, and a failed server offers Reconnect;
  given Plugins (SC-90), then each plugin has an enabled switch. A switch applies on the computer and the row shows the
  new state once the computer reports it; if it does not within 10 s, the row shows "Not applied" and the switch returns
  (I on the fake host: config before and after). The MCP state is kept by the CLI in its own file and the undo is the
  reverse switch (Familiar's settings backup does not cover that file); for servers from the project's `.mcp.json` the
  fallback is `disabledMcpjsonServers` in the project's local settings; plugins switch with `--scope local` (DEC-131).
- US-150.2 Given Hooks (SC-91), then hooks are listed without a switch (the CLI cannot disable one hook); Familiar's own
  hook shows the lock with "Required for approvals; cannot be removed" (TP for the lock; TN: no switch on any hook)
  (DEC-130).
- US-150.3 Given Output style (SC-93, a centred picker with a check on the current style: Default, Explanatory, Learning
  and any custom style), then a choice applies to this project (local) and the picker says so; for a session the phone
  starts, the choice can be given to that session only at launch; the picker closes (DEC-134).
- US-150.4 Given Sandbox (SC-95), then its switch asks one confirmation ("Turn the sandbox on?" / "Turn the sandbox
  off?", the off case in the danger tone) and then applies to this project (the project's local settings,
  `sandbox.enabled`); Cancel changes nothing (TN) (DEC-135). The sandbox switch shows only when the computer has the
  sandbox's dependencies (bubblewrap, socat and an AppArmor profile that allows them); otherwise it is absent and the
  view states why (TN).
- US-150.5 Given Permission rules (SC-94) › "Edit in settings file", then the project's `.claude/settings.json` opens in
  the text editor (US-083 rules); the user's own config folder stays refused (US-066.1, TN). Given an instruction or
  memory file opened from SC-92, then Edit is offered by US-083.
- US-150.6 Given any change in this story, then it starts only from a tap in that moment (CAC-HUMAN), and the local log
  records which control changed, never a value (CAC-LOG).
- CAC: A11Y, STATES, HOST, LOG, HUMAN.

### US-146 Copy, bookmark and export responses
M2 | M | UX-39, DEC-92 | SR-33 | US-020, US-139 | U, C
As the owner, I want to copy a response, bookmark it and see when it came, so that I keep and reuse what matters.
Out of scope: syncing bookmarks to the computer or to Visual Studio Code.
- US-146.1 Given a finished assistant response, then one 24 px row under its last block holds Copy (snackbar "Copied"),
  Bookmark (a toggle, filled when saved; named "Bookmark this reply" when not set and "Remove bookmark" when set, DEC-145) and the local time on the right; icons only below 840 dp; with a pointer it
  shows on hover, on touch always. A running response has no row (TN).
- US-146.2 Given Bookmarks (command menu, Session), then saved responses list by session and time and open the chat at
  that response; bookmarks are phone-local, hold the session id and message key only (no message text on disk, SR-44),
  and are removed with Clear cache (US-082).
- US-146.3 Given Export session (SC-87), then exactly two actions show with the export size: "Copy as text" (sensitive
  clipboard, US-072) and "Save as Markdown file" (the system save picker, named after the session; DEC-14), under the hint
  "Copy or save to a file" (shared wording, DEC-145); there is no Share (TN).
- US-146.4 Given a quote (US-139.1), then the text lands in the composer text itself as `> line` lines, the caret on the next line,
  never as an attachment chip, on phone and tablet (C).
- US-146.5 Given Bookmarks (SC-86), then each row shows the response's first line, its session and time, newest first;
  the row's end button removes the bookmark with an Undo snackbar. Empty: "No bookmarks yet" with "Use the bookmark
  icon under a reply to keep it here."; empty in one session while others exist: "No bookmarks in this session yet" (shared
  wording, DEC-145; "reply", never "response") (C).
- US-146.6 Given a saved bookmark (owner feedback 2026-12-22, SC-86, SC-09, SC-15, DEC-138), then the same list opens
  from five places: the Bookmarks control of the Sessions sidebar (a fixed icon button in the header on the compact
  home and in the drawer, in the search row from 840 dp and in the collapsed rail, with a muted count such as "4",
  no count at 0, accessible name "Bookmarks, 4 saved"); the session's ⋮ › Bookmarks (starts on "This session" with a
  one-tap switch to "All sessions"); the snackbar "Saved to Bookmarks" with View, shown after bookmarking a response;
  the command menu's Session section; and the Sessions list's View menu. The control opens all sessions, the others
  start on the current session. Removing a bookmark shows the Undo snackbar of US-146.5 and no other (C: each entry
  point opens SC-86 with the right scope).
- CAC: A11Y, TEXT, TIME.

### US-151 Ask a side question without adding it to the conversation
M2 | M | UX-37, DEC-142 | SR-31 | US-027, US-032, TE-176, SPK-48 | U, I, C
As the owner, I want to ask a quick question about the current session without it entering the conversation, so that I
check a detail without disturbing the agent or the history.
Out of scope: forking the answer into a background agent (the CLI documents it; not built); tools in the answer; storing
answers on disk. Owner feedback 2026-12-22 (SC-99, the side question dialog).
- US-151.1 Given a session that is live and writable here, idle or working, then three entry points open the Side
  question dialog (SC-99): the composer's + menu "Side question" (after a separator); text that starts with `/btw ` and
  is sent from the composer, which opens the dialog with that question asked at once, clears the draft and is never
  sent to the conversation or queued; and the command menu, either Session › Side question or "btw <question>" typed in
  its filter (the row reads "Ask: <question>" with the hint "Not added to the conversation"). A message that only
  contains the word "btw" is a normal message (TN) (C, I).
- US-151.2 Given the dialog (a centred popup, one scroller, a pinned question row "Ask about this session…" with Ask),
  then these states show. Empty: "It is not added to the conversation, uses no tools and does not interrupt the agent."
  and three example questions. Asking: the question on an accent tint, "Answering…", Ask disabled. Answer: the Markdown
  answer (tables and code as in US-021), the note "From this conversation only. Not saved in it." and Copy answer, which
  copies the raw Markdown. Error: "Could not get an answer", the cause and Retry (disabled while offline). Offline or
  read-only: the reason as one line, the field disabled, earlier answers readable (C per state).
- US-151.3 Given a question, then it has no upper length bound (DEC-150): an empty or blank question is refused, 1
  character and 100,000 characters are accepted. Given one question open, then a second is refused as busy (U, TP and TN).
- US-151.4 Given a question asked while a turn runs, then the turn is not interrupted (same turn, no stray key) and the
  answer runs no tool: the CLI itself refuses every call, whatever the rules, hooks and modes of the user or the folder allow (US-151.10). After 20 questions the session transcript is byte-identical to before (I on the SPK-48 route).
- US-151.5 Given earlier exchanges, then every one is kept in memory only (never on disk, DEC-11, SR-44; no count cap, DEC-150: the former limit of
  20 was not a technical safeguard, DEC-142), the newest 5 earlier ones show dimmed above the current answer with a button "Show N older" for the rest,
  Clear side questions empties them, and reopening shows the latest exchange (U: 25 asked, 25 kept, 24 reachable).
- US-151.6 Given SPK-48 failed or the CLI version is outside the capability set, then every entry point is hidden (TN);
  `/btw` typed in the Terminal still works as the CLI's own command.
- US-151.7 Given any entry, then it starts only from a user action (CAC-HUMAN), and the log holds no question or answer
  text (CAC-LOG).
- US-151.8 Given a side-question answer with code (DEC-148), then it meets CAC-CODE like the chat's code blocks (C).
- US-151.9 Given the session's folder is not trusted on the computer, then nothing is asked: "Side questions need a trusted folder. Earlier answers stay
  readable.", the typed question stays in the box, and Open Terminal leads to the computer's own question, after which the dialog is back (DEC-193). The
  answer runs the CLI in that folder without its trust question, which would start the folder's hooks and MCP servers. Trusted means that the CLI has
  accepted the folder on that computer, as SPK-48 records it; unknown counts as not trusted: an empty path, a folder nobody opened, a folder only added, picked or listed as a project, one below a trusted one (C, I: 0 processes started; TN a trusted folder, also
  written with a slash more).
- US-151.10 Given a question, then the CLI answers it in a copy of the session that is never saved, with the settings that refuse every tool (an ask rule for all tools under a mode that
  never asks, and a hook that blocks every call), and the tool list and the system prompt stay those of the session. The question goes to the CLI through its input, never as an
  argument, so it is in no process list and has no length limit. The run has a time limit and its own process group, and leaving the screen ends it (I, S on the fake host and
  once on the real CLI: allow rules and an allowing hook for a shell, a write, a web and an MCP tool, 0 of them run; 0 processes left) (DEC-229).
- US-151.11 Given this route is not built or did not pass US-151.10 on the installed CLI version, then `/btw <text>` is not sent into the session: the box keeps it and says "Side questions
  are not available here. Use /btw in the Terminal." (TN: 0 bytes typed).
- CAC: A11Y, STATES, TEXT, LOG, HUMAN.

### US-152 Add a folder to a session for this session only
M2 | M | UX-28, DEC-140 | SR-19, SR-21 | US-045, US-049, TE-176, SPK-49 | U, I, C
As the owner, I want to give a running session access to another folder for this session only, so that the agent can read
and change files outside its working folder without any setting changing on the computer.
Out of scope: a remembered folder (never persisted); removing an added folder; editing settings files. Owner feedback
2026-12-22 (SC-12 add mode, SC-15 ⋮ menu); equal to familiar-vscode's planned `familiar.addFolder` (DEC-140).
- US-152.1 Given a session that is live and writable here, then the session's ⋮ › "Add folder…" opens the folder picker
  in add mode (SC-12: title "Add a folder to this session", button "Add folder", no computer chip, starting at the
  session's folder). The dock line reads "For this session only. Nothing is saved to settings." (C).
- US-152.2 Given a folder is chosen, then the app sends `/add-dir <absolute path>` to the live session. For a folder
  outside the working folder, the CLI's "Add directory to workspace" prompt is answered "Yes, for this session" by label
  through the guarded driver (DEC-127), and never with the option that remembers it (I: a shifted option order still
  picks by label (TP); a screen with a permission or question dialog gets no key (TN)).
- US-152.3 Given the add completes, then the user, project and local settings files are byte-identical to before (I:
  sha256 before and after; TN: nothing persisted), the snackbar says "Added <name> for this session", and the transcript
  gets a system row "Added <path> for this session". ⋮ › Details lists "Folders": the working folder first, each added
  folder tagged "added", read from the transcript's folder records and never stored by the app; from 600 dp the
  subtitle shows "+N folders" (U, C).
- US-152.4 Given the CLI refuses or the connection drops during the add, then the dock line reads "The session did not
  accept this folder. Try again." or "The connection was lost before the session answered." and the button is back (I
  with the fault-injection harness).
- US-152.5 Given a root folder, then "Choose a folder below the root"; given the working folder or an added one, then
  "Already part of this session" (U, limit cases). Given a session that is not live, open elsewhere or on an offline
  computer, then the menu row is disabled with its reason ("Continue the session first: adding a folder needs the
  running session." or "Read-only here: this session is open elsewhere. Continue it here first.") (C).
- US-152.6 Given SPK-49 failed on the installed CLI version, then the row is hidden and Open in Terminal stays the route.
- CAC: A11Y, HOST, STATES, HUMAN.

### US-153 Choose a code theme
M2 | M | RD-05, RD-10, DEC-85, DEC-138, DEC-139 | — | US-061, US-078 | U, C
As the owner, I want to pick the colour theme of code, so that code in chat, diffs and files reads the way I am used to.
Out of scope: following an editor theme (the phone has none; DEC-139); custom or imported themes. Owner feedback
2026-12-22 (the code theme picker, SC-101, renumbered from SC-99 on the icons branch; DEC-138).
- US-153.1 Given Settings › Appearance › Code theme (a row whose value is the current theme) or the code viewer's ⋮ ›
  Code theme (shown for files drawn with the code palette: code, diff, log, Markdown, JSON, YAML, TOML, XML, HTML, SVG,
  notebook; hidden for the others), then a picker opens as a centred popup with the filter field "Find a theme", one-line
  rows each with an icon and a 4-colour swatch on the theme's own background, and the footer Done (C).
- US-153.2 Given "Follow app light and dark" on (the default), then the picker lists 16 families ("Light · Dark", "Dark
  only" or "Light only", and "· N styles") and the family's first variant of the app's mode is used; a family with one
  mode (for example Dracula, Monokai, Nord and Tokyo Night) keeps it in both app modes. Given it is off, then "Light
  themes" and "Dark themes" list all 40 variants and the picked one is fixed (C, U).
- US-153.3 Given a tap on a row, then the theme applies at once to the viewer, diffs, Markdown, tree views, editors and
  chat code blocks behind the picker, which stays open. The live preview (4 lines of TypeScript and a 2-line diff, drawn
  by the app's own renderers) follows the highlighted row, otherwise the current theme; the check mark marks the current
  one and TalkBack announces "Code theme: <name>" (C).
- US-153.4 Given any theme, then every colour role reaches 4.5:1 on the theme's code background; a role below is
  adjusted by the TE-181 rule and the adjustment is recorded. A role that already passes is unchanged (U: all 40
  variants in both app modes; TN: a seeded 4.4:1 role fails the build).
- US-153.5 Given no choice made, then the look is VS Code Light+ in a light app and Dark+ in a dark one (DEC-85).
- US-153.6 Given each family, then its source licence is MIT, BSD or Apache-2.0 and is listed in NOTICE; a family that
  fails the check is dropped, not shipped (S: TE-181).
- CAC: A11Y, STATES.

## E-42 Agents, context and workflow visibility (M2)

### US-145 See context use and compact the conversation
M2 | M | UX-37, AR-05, DEC-90 | — | US-027, US-024, SPK-43 | U, I, C
As the owner, I want to see how full the context window is and compact it, so that a long session never stalls by
surprise.
Out of scope: choosing the auto-compact window (US-229).
- US-145.1 Given token counts from the SPK-43 source, then the composer footer shows the context share as the pie of US-197;
  accessible name "{pct}% of context used" (shared wording, DEC-145; the number follows the locale). Without counts it is hidden (TN).
- US-145.2 Given a tap on the ring, then a small popover shows "{pct}% of context used · used of limit tokens", a thin bar,
  the CLI's auto-compact window for the session's model (read from the CLI, not a fixed 95 %; DEC-135) and "Compact
  now"; the command menu row "Compact conversation" shows the same value.
- US-145.3 Given Compact now (ring, command menu or `/compact` typed), then a compaction turn runs by the SPK-43
  mechanism: the working line reads "Compacting conversation" with elapsed and the falling token count, and a message
  sent meanwhile is held (US-194). At the end the divider of US-218.2 shows and the ring drops (I on the fake host).
  Asked during a turn it is held until the turn ends (US-218.1, DEC-186).
- US-145.4 Given a send in a session at or above the threshold, then the phone sends it once and adds no compaction step
  of its own; the CLI compacts at turn start and the divider shows it (I: exactly one send, TN: no phone-side
  compaction; CAC-HUMAN: the send is the user's tap) (DEC-135).
- US-145.5 Given a running turn, then the ring and the open popover follow its records within 0.5 s of the write, not a slower clock (DEC-195; C, I).
- US-145.6 Given the popover, then **Compact now** is a button with its icon, and one line under it says what a tap does or why it cannot: "Summarises the conversation to free up
  context.", "Runs when this turn ends.", "Runs after the queued messages.", "Waiting in the queue. Remove it there to cancel.", "Compacting. Messages you send now wait until
  it ends.", "Reading the session…" while the state is not known yet, "<computer> cannot be reached.", or "<holder> has this session open. Compact it there." A tap
  while the state is being read is kept and decided by that reading, never answered with "no session" (U: each state; C) (DEC-234).
- CAC: A11Y, STATES, HUMAN.

### US-147 Stop an agent, open its transcript, manage background tasks
M2 | M | AR-26, UX-37, DEC-97 | SR-21 | US-024, SPK-44 | U, I, C
As the owner, I want to stop a single agent, read its own transcript and see background tasks with their output, so that
I control a busy session without stopping all of it.
Out of scope: starting agents from the phone; editing an agent's prompt.
- US-147.1 Given an agent's drill-down (US-024.5), then "Stop agent" asks once and stops only that agent through the
  guarded driver (agents panel keys chosen by label); the stop-all chord is never sent (DEC-127); the agent shows Stopped and the main session keeps running (I on the fake host: the other agents and the
  main turn continue; 0 leftover processes for that agent).
- US-147.2 Given "Open transcript", then that agent's own transcript opens read-only with the chat renderers (US-020 rules:
  no attach, nothing on disk).
- US-147.3 Given background tasks, then a "Background tasks" section lists each shell task with state, command, elapsed
  and ›; its drill-down shows "Running · shell · elapsed", a live tail of its output (mono, capped as US-022.2) and Stop
  with one confirmation; Stop runs through the guarded driver (`/tasks`, keys chosen by label) and never sends the
  stop-all chord (DEC-127).
- US-147.4 Given the guarded driver does not recognise the screen, or the CLI version is not known-good, then that
  control is absent and "Open in Terminal" is offered; nothing is typed into the TUI blindly (TN; DEC-127; SPK-44
  proved per-subagent stop 5/5 on 2026-12-21, each run after the main turn had ended; a stop while the main turn still
  runs is not yet proven).
- US-147.5 Given an agent reported completed while its own shell task still runs, then the agents panel shows it as
  waiting, not finished (TP), and as finished once the task ends (TN) (TE-171).
- US-147.6 Given an agent's or a task's detail, then its actions are one row: **Open transcript** and, while it runs, **Stop**; where US-147.4 leaves Stop out, the row has "Stop in
  Terminal" instead, whose description says why, and never a disabled Stop beside it (C, TN) (DEC-232).
- CAC: A11Y, STATES, HOST, HUMAN.

### US-148 Watch a workflow run
M2 | M | AR-26, DEC-98, DEC-127, DEC-132, DEC-135 | — | US-022, US-024, SPK-45 | U, I, C
As the owner, I want to watch a multi-agent workflow run live, so that I know which phase it is in and what it returned.
Out of scope: starting or editing workflows from the phone, and the Workflows switch (hidden, US-032.5, DEC-135).
- US-148.1 Given a workflow call in the transcript, then it renders as one timeline group: running "Running workflow
  <name> · <phase> (k of n) · N agents" with the three dots; done "Ran workflow <name> · n phases · N agents · <duration>";
  › opens the run view (SC-98).
- US-148.2 Given the run view (a centred modal, one scroller), then it shows name, description and status (Running /
  Done / Failed / Stopped with elapsed and tokens), phases as a vertical stepper ("3 of 4 agents done"), the current
  phase's agents as one-line rows that open the agent drill-down (US-024.5), and the result when done (collapsible),
  with Stop workflow (one confirmation; it runs through the guarded driver, DEC-127), Open transcript and Copy result.
- US-148.3 Given the agents panel, then a Workflows section above the tree lists each run once, and its agents are grouped
  under it, never repeated (TN: an agent of a run is not also a top-level row).
- US-148.4 Given the CLI version's run-record layout fails the probe, then the call renders as a plain group from the
  main transcript and the run view, the Workflows section and Stop workflow are hidden (TN) (DEC-132).
- CAC: A11Y, STATES, TIME, HUMAN.

## E-44 Parity with Familiar for Visual Studio Code 2.0 (M2)

Source: the parity diff of 2026-12-22 between this plan and the Familiar for Visual Studio Code 2.0 chat panel (contract
rows P2-nnn, rules FC-xxx-nn). It made 17 gap proposals (G-01..G-18; G-10 is not used); all 17 are adopted or adapted
and become the 19 stories below (G-15 gives three); G-09 keeps the owner's two-button layout and only maps its choices;
G-17 adopts the border rule and skips the starting-mode setting. The size
classes come from the product designer and are **not yet verified by the tech lead** (IS-06). Placement, copy and the
shared items are in DEC-144, DEC-145 and DEC-146. Every story needs the gates of the stories it extends.

### US-155 See the size of the change in the app bar and review every changed file in one scroller
M2 | M | VS Code parity G-01 (P2-003..005, 117, 118), UX-40, RD-31 | SR-21 | US-092, US-022, DEC-105 | U, I, C
As the owner, I want a small "+357 −77" pill in the session bar and one view of every changed file, so that I see how
much the agent changed and review it without leaving the chat.
Out of scope: staging, commit and push (non-goal).
- US-155.1 Given a session that edited files (Edit, MultiEdit or Write tool calls in its transcript), then from 600 dp a text pill "+357 −77" sits
  right after the title in the session app bar; below 600 dp the first row of ⋮ is "Changes +357 −77". **The counts are the session's own edit lines
  taken from the transcript, per call, not git** (DEC-155, familiar-vscode D-18, owner Q-1: the folder may not be a repository, and an ignored folder has
  no diff), formatted by DEC-105 (925, 5.5k; limits 999 and 1,000); a call that ended in an error is left out; an edit that was undone later still
  counts (the figure is per call, the net of a file can differ, U with a fixture of 3 Write, 4 Edit and 1 failed call). With no edit calls neither the
  pill nor the row shows. Accessible name "{added} lines added, {removed} lines
  removed. Open changes" (U, C).
- US-155.2 Given tool events, then the counts refresh on the PostToolUse hook event with a minimum gap of 2 s between
  runs, and are never polled while the app is in the background (I: 10 events within 1 s start at most one run).
- US-155.3 Given a long-press on the pill, then a tooltip reads "2 files changed in api: 12 added, 3 removed" (C).
- US-155.4 Given a tap on the pill or the row, then the Changes view opens as one scroller with one collapsible section
  per file the session edited (a second list "Git changes", shown only when the folder is a git repository, holds the working-tree diff of US-092 as a second
  source, DEC-155; its file rows are the ones below) (chevron, file icon, name, muted folder, status letter, +n −n) and its diff body below. The app bar reads
  "Changes · 2 files" with ↑ and ↓ for the previous and next change and a Files button: a jump sheet on compact, a 280 dp
  list on the right from 840 dp (C).
- US-155.5 Given the states, then loading, offline with the stale time, "Binary file changed (12 KiB → 14 KiB)" (git list) and, for the
  git list only, "Not a git repository" and "git not found on <computer>" each have a view; a folder that is not a repository still shows the session list
  and the pill (C, TN: the pill never depends on git).
- CAC: A11Y, STATES, TEXT.

### US-156 Keep the command menu's structure and words equal to the shared menu
M2 | S | VS Code parity G-02 (P2-093, 094, 096), UX-41 | — | US-032 | C
As the owner, I want the command menu to hold the same sections and labels in both products, so that I find the same
thing in the same place.
Out of scope: new rows (the three mobile-only Session rows stay: Compact conversation, Agents, Workflow runs; Side question
is US-151).
- US-156.1 Given the command menu (SC-22), then its 7 sections keep the order of the shared menu, every row label follows
  DEC-145, and the filter placeholder reads "Search commands…". The Model section has no Workflows switch (DEC-135) and
  the Settings section has no "previous design" row (it exists only in Visual Studio Code) (C: the row list equals a
  fixture; TN: no "Filter commands…" text anywhere).
- CAC: A11Y.

### US-157 Show every transcript failure in one error row
M2 | S | VS Code parity G-03 (P2-066, 110), UX-75, UX-76 | — | US-020, US-027, US-028 | C
As the owner, I want a failure to look the same wherever it happens, so that I know what failed and what to do.
Out of scope: a card's send failure ("Not sent" with Retry stays on the card) and a bubble's ("Not sent" with Retry stays
on the bubble); Add folder keeps its dock line (US-152.4).
- US-157.1 Given a failure inside the transcript, then one component shows: a 16 px `error` icon in the danger colour,
  one plain sentence and exactly one action, as a muted row at least 40 dp high, on one line with a chevron when it is
  longer (US-157.4), and never a banner (C).
- US-157.2 Given the connection ended before a message finished, then the row reads "The connection ended before your
  message finished. It may not have been sent." with Send again. Given the transcript cannot be read, then "This session
  could not load." with Retry (I with the fault-injection harness).
- US-157.3 Given a connection state change, then it uses the one banner of its pane (CAC-COMPACT), never this row.
- US-157.4 Given a notice (a background task, a slash command, its output), an error, an interrupted or an "Unsupported item" row, then its text is one line that ends in "…" when it does
  not fit, with a chevron that shows the whole selectable text and closes it again; a row that fits has no chevron, worked out again when the width or the text size changes. A failed
  notice and an error have the red exclamation icon, named "Error", in place of the info icon. The action of US-157.1 stays in view (C at 320, 600 and 840 dp and
  at 200 %) (DEC-231).
- CAC: A11Y, STATES.

### US-158 See which sessions finished while I was away, and cycle recent sessions
M2 | S | VS Code parity G-04 (P2-018, 113), UX-31 | — | US-017, US-126 | C
As the owner, I want a quiet marker on sessions that finished while I looked elsewhere and a quick way to switch, so that
I return to finished work without a tab row.
Out of scope: tabs (the single blended list stays, owner feedback on the sidebar).
- US-158.1 Given a session that reached Done after I last opened it, then its row ends with a 6 dp accent dot named
  "Finished while you were away" until I open the session; a waiting session stays orange "Needs you" (TN: a session that
  finishes while it is open gets no dot).
- US-158.2 Given a hardware keyboard, then Ctrl+Tab and Ctrl+Shift+Tab cycle the recently opened sessions, most recent
  first; from 840 dp the sidebar highlights the target. No shortcut answers a card (LS-24; TN).
- CAC: A11Y, TIME.

### US-159 Continue a session that is open elsewhere, with one wording for every holder
M2 | M | VS Code parity G-05 (P2-111, 112), UX-32, DEC-123, DEC-147 | SR-20 | US-049, US-050, TE-183, SPK-50 | I, C
As the owner, I want to read a session that is open on the computer and continue it here when that is safe, so that I am
not locked out by a window I forgot.
Out of scope: starting a second chat panel; the other vendor's chat panel stays read-only here.
- US-159.1 Given a session held by another client, then the composer slot shows one line "Open in <client>. You can read
  it here." with Continue here (C).
- US-159.2 Given the holder is a terminal attach, then Continue here attaches (US-050). Given the holder is the other
  vendor's chat panel in Visual Studio Code, which forks a session, then it stays read-only until US-221 closes that
  tab (DEC-184); where it cannot, "How to continue here" opens the steps sheet (US-049). Given the holder is the Familiar 2.0 panel and SPK-50 passed (DEC-147), then there is no
  read-only state: the phone attaches live, a muted system row says "Also open in Visual Studio Code", and text typed at
  the other client shows the "typed elsewhere" notice (I: 3 clients, 20 sends rotating, each lands once, 0 forks).
- US-159.3 Given a holder whose heartbeat is older than 10 min (PP-24), then Continue here is enabled after the
  confirmation "It looks idle there. Continue here?".
- US-159.4 Given a session attached by more than one client, then the shared prompt draft is kept and never wiped: the
  app shows a "typed elsewhere" notice when text typed at another client is in the prompt (DEC-147, PP-25). The app
  sends Ctrl+U before a paste only when the last user record has no reply and no interrupt marker, because the CLI then
  restores the unsent prompt into the box and the paste would be appended to it (TP: Ctrl+U then paste gives the exact
  text; TN: with a reply or an interrupt marker present, or a draft typed elsewhere, no Ctrl+U is sent) (I).
- US-159.5 Given the Familiar 2.0 panel holds the session, then the app injects no continue prompt (PARITY P-136 is dropped for
  this holder). Given SPK-50 failed, then every holder keeps the read-only rule of US-050 (TN).
- CAC: A11Y, HOST, HUMAN.

### US-160 Choose what a rewind restores
M2 | M | VS Code parity G-06 (P2-023), UX-39, DEC-127, DEC-136 | — | US-139, TE-176 | U, I, C
As the owner, I want to choose whether a rewind restores files, the conversation or both, so that I undo only what I
mean to.
Out of scope: undoing a rewind forward (the CLI cannot, DEC-136).
- US-160.1 Given "Rewind to here" (the `undo` icon, a long-press on the user bubble, or a pick in the list of US-139.6), then one dialog, "Rewind the
  conversation?", shows the message, how many later messages of yours leave with it, and "What to restore": "Conversation only" (chosen), "Code and
  conversation", "Code only" (the words, order and default of familiar-vscode, DEC-193), with Cancel focused. Given no file was changed from the message on,
  then the two choices with code are off with the reason; else a note says that shell changes are not undone (C: TP and TN).
- US-160.2 Given a choice, then the matching flow of TE-176 runs with the option picked by label; an unknown CLI version
  hides the row (I: 20 of 20 per choice; TN: no key sent).
- US-160.3 Given a turn is working, then the row is disabled with "Stop the turn first"; given a card waits, the computer is offline or the rewind cannot
  start, then the dialog says why with "Open Terminal" and nothing changes (C: each TN). Given "Code only", then the conversation and the box stay as
  they are. A failed rewind shows the error row of US-157.
- CAC: A11Y, STATES, HUMAN.

### US-161 Show the context ring only when it matters
M2 | S | VS Code parity G-07 (P2-079), UX-37 | — | US-145 | U, C
As the owner, I want the context ring to appear once the window is filling, so that the footer keeps its room for
things I use all the time.
- US-161.1 Given the setting "Show context use from" (0 to 90 %, default 0 % = at every level, DEC-167; PP-22), then the ring is hidden
  below the value and shown at or above it (U: 49 % and 50 % at 50; 0 % at 0).
- US-161.2 Given a tap on the ring, then SC-88 shows the figure line and "Compact conversation", off with its reason
  when the session is read-only or unreachable and held while it works (US-218). The ring colours stay as in US-145.1. The command menu's "Compact
  conversation" row stays available at every level (C).
- CAC: A11Y.

### US-162 Use one list of effort levels in the model picker and the menu
M2 | S | VS Code parity G-08 (P2-074), UX-45 | — | US-033 | U, C
As the owner, I want the model picker and the command menu to offer the same effort levels, so that they never disagree.
- US-162.1 Given a model, then SC-23 and the menu's Effort slider list the levels the CLI reports for that model (U: a
  model with 3 levels, with 5 levels and with none).
- US-162.2 Given a model without effort support, then "Effort is not available for this model" shows as a muted line and
  no control. The picker is titled "Model and effort", checks the current model and has no Workflows switch (DEC-135; TN).
- CAC: A11Y.

### US-163 Map the approval choices to the shared four
M2 | S | VS Code parity G-09 (P2-058, 059), UX-52, DEC-06, DEC-115, DEC-139 | SR-11, SR-13 | US-035, US-102, SPK-28 | U, I, C
As the owner, I want every choice the extension offers on an approval to exist here, behind my two-button layout, so that
both products read as one model.
Out of scope: "Always allow…" (US-119); number keys and Esc as decisions (no shortcut decides a card).
- US-163.1 Given an approval card, then Allow once is the right button (biometric) and Deny the left. The More menu holds
  "Deny and say what to do instead…" (the optional reason field, sent as the deny message and signed with the approval key
  as in US-035.3) (C, I).
- US-163.2 Given an edit or write card and a session whose modes include Edit freely, then More also holds "Allow and
  edit freely for this session" (shared wording, DEC-145): it signs Allow once, then switches the mode through the SPK-28 mechanism with the
  confirmation of DEC-73, never as `updatedPermissions` (DEC-06, SR-13; I). Without the mode in the session's list the row
  is absent (TN).
- CAC: A11Y, HOST, HUMAN.

### US-164 Show how long the prompt cache stays warm
M2 | S | VS Code parity G-11 (P2-080), DEC-146 | — | US-027, TE-184, TE-186, SPK-51 (passed 2026-12-22) | U, C
As the owner, I want to see how many minutes my next message is still cheap and fast, so that I know when waiting costs me.
Out of scope: choosing the cache lifetime (US-219, DEC-185). The shared, measured definition is DEC-146.
- US-164.1 Given an idle session, then a clock in the composer footer shows the minutes left, such as "4m", named "Prompt
  cache: 4 minutes left". The elapsed-time clock that used the same slot is removed (elapsed time stays in the working
  line) (C).
- US-164.2 Given the latest qualifying assistant record of the main transcript (not a sidechain, not an API-error
  record, model not `<synthetic>`), then its TTL is read from the split of its cache writes (1 hour if only 1-hour
  writes; 5 minutes if only 5-minute writes or both; a read-only record uses `promptCacheRequested`, else the nearest
  earlier record with writes, else 5 minutes), and minutes left = ceil((TTL − elapsed) ÷ 60), with elapsed = max(0,
  host now − the record's timestamp) (DEC-146; SPK-51 passed). The clock shows: hidden (no qualifying record; the record
  has no cache tokens; a `compact_boundary` record follows it, until the next qualifying record; or only error replies
  exist), warm (more than one fifth of the TTL left, the minutes), cooling (up to one fifth, i.e. 60 s of 5 minutes and 12 min
  of 1 hour; the minutes, emphasised) and cold (0, the cold glyph named "Prompt cache: cold") (U on the shared
  `cacheClock` corpus of 28 cases; limits: remaining 300 s and 299.999 s for 5 minutes, 3,600 s for 1 hour, the
  record 30 s in the future, a record with an aggregate of 0 but a non-zero split, a failed synthetic turn after a good
  one, 5 and 1-hour writes in one record, a TTL switch between records).
- US-164.3 Given the transcript is written on the computer's clock, then "now" is that clock: the phone measures
  `host now − phone now` once per connection over the open SSH channel (the midpoint of the round trip) and applies it;
  a phone clock 5 min ahead or behind still gives the same minutes (U with the injected clock and offset). Subagent
  transcripts are never read (TN).
- US-164.4 Given a turn that works (DEC-156, replaces "hide while busy"; VS Code `workingClock`, `fix/cache-clock` 9450310), then the clock shows the full
  lifetime of the last real reply's TTL (60 or 5 minutes; five when unknown), state warm, never cooling or cold, even when the turn outlasts the TTL (the
  turn's own requests refresh the cache and their record is written only when each ends). Given the turn ends (done, failed or stopped), then the
  countdown starts from the timestamp of the last real reply (an assistant record that refreshed the cache: not a sidechain, not an API-error reply, not
  synthetic; an error reply of a failed or stopped turn does not count, so it falls back to the last real reply before it), not from the turn's
  start and not from when the app noticed. Given a working turn with no counting reply, no cache tokens, a compaction or only error replies, then the
  clock is hidden. Between turns it is as US-164.2. No `status: busy` mapping is needed (IS-05 closed). (U on the corpus function `workingClock`, TE-192:
  working with a 1 h TTL and a reply 2 h old = 60 m warm; unknown TTL = 5 m warm; a 90-minute turn on a 1 h TTL = 60 m warm; the turn ends at
  T + x = TTL - x left, warm above one fifth, cooling in the last fifth, cold at 0; a failed turn ends the same way; no record = hidden; working with
  no timestamp yet = the default's full lifetime, warm.)
- CAC: A11Y, TIME.

### US-165 Open bookmarks by scope and order
M2 | S | VS Code parity G-12 (P2-008, 114, 115), DEC-109 | — | US-146 | C
As the owner, I want a session's bookmarks in the order I read them and all bookmarks newest first, so that each list
follows one rule.
- US-165.1 Given Bookmarks opened from a session (⋮ or the snackbar), then it shows "This session" in transcript order,
  oldest first (PP-21), with the first entry selected; a tap shows it in the chat; the last row "All sessions ›" switches
  to all sessions, newest first. Given it opened from the sidebar control, then it shows all sessions, newest first.
  Removing keeps the Undo snackbar of US-146.5 (C).
- CAC: A11Y, TIME.

### US-166 Show the small transcript states both products show
M2 | S | VS Code parity G-13 (P2-031, 032, 121, 122), UX-39 | — | US-020, US-022, US-029 | C
As the owner, I want the end of a session, a long idle and a long message to look right in the transcript, so that nothing
surprises me.
- US-166.1 Given End session (US-029), then a "Session ended" divider closes the transcript.
- US-166.2 Given the prompt cache is cold (US-164.2), then a row under the last item reads "Idle for <duration>. Your next
  message may be slower and use more of your quota." **Assumption:** the idle threshold equals the cache lifetime of
  DEC-146; confirm with the shared rule.
- US-166.3 Given a long user message, then it clamps to 4 lines on compact and 2 lines from 600 dp (PP-23) with the chevron
  "Show the full message".
- US-166.4 Given a tool group with blocked or stopped calls, then its summary ends with "{n} blocked" (warning tone) or
  "{n} stopped" (muted hollow ring).
- CAC: A11Y, TEXT, TIME.

### US-167 Find text in this session
M2 | M | VS Code parity G-14 (P2-039), UX-50 | — | US-020 | U, I, C
As the owner, I want to search the conversation I am in, so that I find a command or a decision in a long session on a
small screen.
Out of scope: searching all sessions (US-104, M3).
- US-167.1 Given ⋮ › "Find in this session" (Ctrl+F with a hardware keyboard), then a search field replaces the app bar,
  "3 of 12" and ↑ ↓ step through the matches, and matches are highlighted. No match shows "Nothing matches "<query>"".
- US-167.2 Given a query of 1 or more characters (no upper limit, DEC-150; 0 is refused), then it searches the loaded
  window, case-insensitive with NFC and NFD equal (CAC-TEXT); a "Search earlier" row loads earlier chunks one at a time
  through the paging of US-020.2 and scrolls to the hit. Nothing is copied to disk (DEC-11). Offline, it searches the
  loaded window and says so (U, I, C).
- CAC: A11Y, STATES, TEXT.

### US-168 Show the agent's thinking as a collapsed row
M2 | S | VS Code parity G-15 (P2-053), UX-39 | — | US-022 | U, C
As the owner, I want to open the agent's thinking when I want it, so that the transcript stays short.
- US-168.1 Given thinking content in the transcript, then a collapsed "Thinking" row appears in the timeline and a tap
  expands it, with the safe text rules of US-021. Empty or redacted thinking shows no row (TN) (U, C).
- CAC: A11Y, TEXT.

### US-169 Keep the task list in view
M2 | S | VS Code parity G-15 (P2-051), UX-39 | — | US-022, US-027 | U, C
As the owner, I want the agent's task list pinned above the composer, so that I see progress without scrolling.
- US-169.1 Given a task list in the session, then a one-line bar above the composer reads "Task list · 3 of 7" and a tap
  opens a sheet with each item and its state (done, in progress, pending). The bar stays in focus view and is absent
  without a list (U, C).
- CAC: A11Y, STATES.

### US-170 Send a running command or agent to the background
M2 | M | VS Code parity G-15 (P2-050), DEC-127, DEC-144 | — | US-022, US-024, TE-176, TE-185 (its recorded screens come first: no spike has run this flow) | U, I, S
As the owner, I want to send a running command or agent to the background from the phone, so that the session stays free.
- US-170.1 Given a running command or agent row on a CLI version of the known-good set, then the text action "Send to
  background" shows under it; a tap asks one confirmation and the flow runs through the guarded driver with the option
  picked by label (DEC-127). On an unknown version, or until the screens of TE-185 are recorded on the real CLI, the action is hidden (TN).
- US-170.2 Given the flow, then the session keeps its id and keeps working, and no key is sent while a permission or
  question dialog is on screen (I: 20 of 20; TN: 0 stray keys; 0 leftover processes).
- CAC: A11Y, HUMAN.

### US-171 Offer the suggested prompt as a chip
M2 | S | VS Code parity G-16 (P2-069), UX-41 | — | US-027 | C
As the owner, I want to accept the CLI's suggested next prompt with one tap, so that I type less on a phone.
- US-171.1 Given the CLI offers a suggested prompt (**Assumption:** readable from the session; hidden where it is not), then
  one chip "Use: <suggestion>" shows above the composer; a tap fills the box and sends nothing (CAC-HUMAN); with a hardware
  keyboard Tab fills it the same way; typing dismisses it; a setting "Suggested prompts" turns it off (C).
- CAC: A11Y, TEXT, HUMAN.

### US-172 Colour the composer border by mode as the shared rule says
M2 | S | VS Code parity G-17 (P2-086, 082), DEC-73 | — | US-102, US-129 | C
As the owner, I want the composer border to mean the same in both products, so that a risky mode is recognisable.
Out of scope: a starting-mode setting (not built: a session starts in its own mode, DEC-73).
- US-172.1 Given the composer, then its border is danger-coloured in Bypass, accent-coloured only in Auto, and neutral in
  every other mode, Edit freely included (C per mode).
- CAC: A11Y.

### US-173 Show more facts in a session's Details
M2 | S | VS Code parity G-18 (P2-103, 203), UX-39 | — | US-020, US-152 | U, C
As the owner, I want a session's cost, time and changes in its Details, so that I see what it used.
- US-173.1 Given ⋮ › Details, then it adds "Cost", "Model time", "Elapsed" and "Lines changed: {added} added, {removed}
  removed", each shown only when the transcript carries it (U: present and absent).
- US-173.2 Given added folders (US-152.3), then the "Folders" list shows at most 5 added folders with middle-cut paths and
  "and {n} more" for the rest (U: 5 and 6 folders).
- CAC: A11Y, TEXT.

### US-174 Run a shell command from the composer
M2 | M | Owner requirement 2026-12-22 (via familiar-vscode), P7, DEC-149, DEC-148 | — | US-027, US-032, US-151, TE-187, SPK-53 (origin labels only) | U, I, C
As the owner, I want to type `!` in the message box and run a shell command on my computer from the phone, so that both
products share one mental model and I can check something without leaving the chat.
Out of scope: a terminal-like session (US-041 is the Terminal); running a command while the session waits on a card;
any exit-status display (the record carries none); a claim about the sandbox (its state is not readable). The CLI
documents the `!` prefix: the command and its output go into the context and the model replies to the output.
- US-174.1 Given an empty composer on a live, writable session, when `!` is typed, then the box enters Shell state: the
  `!` is consumed, a `$ Shell` chip and "on <computer>" show above the field, the field is monospace, Send is named
  "Run command" and the placeholder is "Command to run…". A `!` typed in a non-empty box, or inside text, is an
  ordinary character (TN). Text pasted or dropped into an empty box that starts with `!` enters Shell with one leading
  `!` removed (TP); the same text pasted into a non-empty box does not (TN) (U on the entry rule, C).
- US-174.2 Given Shell state, then Backspace on the empty box, Esc with a hardware keyboard and a tap on the chip each
  leave it, and the typed text stays as the draft; Backspace with text only deletes a character and Esc without a
  hardware keyboard does not leave (TN). A message that starts with `!` (reachable by editing) is never sent: Send is off
  and the line says to use Shell command (TN) (C, U).
- US-174.3 Given a quote of a selection, a bookmark or continue pre-fill, a "Mention in chat" insert or any programmatic
  insert, then none of them enters Shell or leaves a leading `!` in an empty box, the draft is untouched, and nothing
  is sent without the user's Send (CAC-HUMAN; TN for each source, including a quoted text that starts with `!`, which
  becomes `> !…`) (U, C).
- US-174.4 Given the Command menu and the composer's `+` menu, then both carry a row "Shell command" (hint "! runs a
  command on <computer>") that enters Shell without putting `!` in the box. The `+` menu row is kept because the `!`
  key sits on a second keyboard layer on a phone, so touch users would not find the entry otherwise. Both rows are
  disabled, with the reason as their hint, wherever Send is refused (C).
- US-174.5 Given Shell state and Send, then the command goes through the same send path as a message: the same
  sanitiser (control and bidi characters dropped, line breaks normalised, trailing whitespace trimmed), no size limit
  of its own (owner rule 2026-12-22: no artificial limits; the context window is the only limit), Enter or Send, and Shell ends after the command is sent. An empty command is refused. It
  is refused, with the reason, where Send is: read-only (no box), offline ("A shell command is never queued offline"),
  and while the session waits on a card (the command can be typed, not sent: "nothing is sent to a session that waits
  on a card") (U, C, TN for each refusal).
- US-174.6 Given a turn that works, then the command is queued, never run at once: the line under the field reads
  "Runs when the turn ends", Send is named "Queue command", the queue row reads `$ cmd`, and the command is sent once
  when the turn ends (TP) and not before (TN) (I on the fake host). The record the CLI writes for a queued `!` is most
  likely a `queue-operation` record **[UNVERIFIED]** (IS-09): until it is recorded the app keeps its own queue and shows
  no row for the command before it starts.
- US-174.7 Given a pasted command of more than one line, then an inline warning reads "These N lines run as a shell
  command on <computer>. Check them before you send." (TP); a one-line command shows none (TN) (C).
- US-174.8 Given the transcript, then a command is the pair of `type:"user"` records recorded by familiar-vscode on CLI
  2.1.348: one whose whole content is `<bash-input>cmd</bash-input>` and one whose whole content is
  `<bash-stdout>…</bash-stdout><bash-stderr>…</bash-stderr>` (both tags always present), followed by an assistant reply
  that comments on the output; there is no `tool_use`, no `isMeta` and no exit status. The pair renders as one
  user-initiated shell row, never as a tool call (no timeline dot, no tool name), not as a message bubble, and not as a
  prompt for the sticky prompt, turn stepping, history or the side question: `$ cmd`, stdout and stderr as two parts
  each folded after 6 lines with Show all, stderr marked, "Running" while the output record is missing and "No output"
  when both parts are empty. No exit status is shown (U on the parser, C).
- US-174.9 Given records, then parsing is strict: a message that only contains `<bash-input>` mid-string, lacks its
  closing tag, repeats the element or has one output element is a plain message (TN); a record whose whole content
  matches is a shell row (TP). Control, escape and bidi characters inside the tags are shown visibly, as in approvals,
  and never interpreted (U: look-alikes, bidi override, ANSI escape, Unicode, a 1 MiB output parsed in full; folded in the view, never cut).
- US-174.10 Given a row, then "from phone" shows only for a command this app sent and "from computer" only when SPK-53
  has reported the origin of a record (DP-11); an unknown origin shows no label (TN). The "from computer" label is
  inactive until DP-11 closes.
- US-174.11 Given any Shell surface (box, queue row, transcript row), then no "runs outside the sandbox" claim is made:
  the sandbox state of a session is not readable from the transcript or the record (familiar-vscode, 2026-12-22), so
  parity means saying nothing (TN) (C).
- US-174.12 Given the Shell field, the queue row and the transcript row, then CAC-CODE holds: code x-height 0.85 to 0.90
  of the text beside it and line pitch 0.80 or less (C: glyph-box check; the normal field fails the same bands).
- CAC: A11Y, STATES, TEXT, LOG, HUMAN, CODE.

### US-175 Detach with /exit, /quit or Ctrl+D
M2 | S | Owner rule 2026-12-22 (via familiar-vscode), DEC-150, DEC-149 | — | US-027, US-041, US-052, US-174 | U, C
As the owner, I want `/exit`, `/quit` and Ctrl+D at an empty prompt to detach instead of ending the session, so that a
habit from the desk never stops a session that keeps working in the background, and both products behave the same.
Out of scope: the explicit End session action (US-029); closing the Terminal view (US-041.7); any exit-status display.
- US-175.1 Given the composer text is exactly `/exit` or `/quit` (trimmed, lower case as the CLI), when I send it, then
  the session is detached: nothing is written to the PTY or queued, the draft is cleared, and a system row reads
  "Detached. The session keeps running." (TP both commands; TN `/exit now`, `/exits`, `say /exit` and `/EXIT` are sent as
  typed, US-027.14; TN a Shell command `!/exit` is a shell command, US-174).
- US-175.2 Given the Terminal (SC-16) and an empty prompt, when I press Ctrl+D or enter `/exit` or `/quit`, then the same
  row shows and no byte reaches the PTY; Ctrl+D on a prompt that holds text does nothing (TN: no row, no byte).
- US-175.3 Given a detached session, then it keeps its state: a working session still works and shows Working, and the
  idle detach of US-052.1 is not shortened or lengthened (I on the fake host: the process is alive after `/exit`).
- US-175.4 Given the row, then it is announced politely and carries a text, not only an icon (CAC-A11Y); it is an
  app-made row and is never written to the transcript on the host.
- CAC: A11Y, STATES, TEXT, HUMAN.

### US-176 The chat uses the full height, with floating bars
M2 | M | Owner requirement 2026-12-22 (typed in the mobile session, confirmed in the familiar-vscode session), P7, P13, DEC-151 | — | US-020, US-027, US-130, US-135, US-140, TE-169 | C, E
As the owner, I want the chat text to fill the whole screen and the header and the composer to float over it, so that I
read more of the conversation at once, and when I scroll to the bottom the last line is never blocked by the message box.
Out of scope: floating bars on any other screen; blurring what lies under a bar; moving the composer to the top.
- US-176.1 Given the session screen at every width and posture (phone, book, tablet, split-screen), then the transcript is
  the one vertical scroller and runs the full height of the screen; the app bar (with its sub-bar and banner line) floats
  over its top and the composer, with its toolbar, status rows, queue and the "Needs you" bar, floats over its bottom; no bar
  reserves layout space (C: the transcript's top and bottom edges equal the screen's; N: a layout that reserves a band fails).
- US-176.2 Given the session screen at every width and posture, then (R1) the transcript's bottom padding always equals the
  measured height of the whole bottom bar group (text box, toolbar, status rows, notices, cards, queue bar, "Needs you" bar),
  updated in the same frame as that group resizes, with no polling, and a view at the end stays at the end; (R2) its top padding
  equals the header height, so at the top the first line is fully below the header; (R3) it scrolls until the last line is fully
  above the bottom bars and the first line fully below the header, and no further: a further scroll at the end moves nothing.
  This holds at the 320 dp and the 360 dp phone, in book, tablet landscape and tabletop, at 100 % and 200 % font (C: the content
  padding equals the bar's measured height after each resize; TP the last line is clear by 0 dp or more and by at most the list
  padding plus the fade; TN a padding forced 8 dp too small fails the check; limits: a one-line and a 12-line composer, 0 and 1
  banners).
- US-176.3 Given the composer grows (multi-line text up to 40 % of the view, a queued message, the Shell state, the
  context chips) or a banner appears or goes, while the view is at the bottom, then the view stays at the bottom and the
  last line stays fully visible; while the view is scrolled up, its position does not jump (C, E).
- US-176.4 Given the on-screen keyboard opens on the phone, then the window shrinks (the IME inset), the composer rides on
  its top edge and the last line stays fully visible; given it closes, then the layout returns without a jump (E on the
  phone and a foldable; TN the composer is never hidden by the keyboard).
- US-176.5 Given tabletop posture, then the transcript fills the upper half and ends 24 dp above the fold, the composer is
  the lower half and overlaps nothing, and no control lies within 24 dp of the fold (US-130.2; E on the foldable
  emulator). Given book posture, no control lies on the hinge.
- US-176.6 Given a long response, then the pinned prompt of US-140.5 sits flush against the solid edge of the header with nothing of the transcript between them, is not covered by it, and
  the "Needs you" bar of US-135.1 stacks with the composer without covering the last line; Review, message search and
  "jump to" land clear of both bars (C: the target's edges lie inside the visible band).
- US-176.7 Given the bars over scrolling text, then (R4) each bar is opaque (DEC-190: no text shows through) and the fade is a 12 dp gradient strip at its free edge, never a blur over the scrolling surface (no `RenderEffect` blur or `graphicsLayer` blur over the scroller), and it costs no
  extra frame time: median and 95th-percentile frame time and janky-frame count on the reference device are within 5 % of the
  previous layout (TE-169 budget; E; TN a blur is not accepted without a measurement). The title and muted text keep 4.5:1 on the
  bar (light and dark), and no line rests in the fade zone when the view is still.
- US-176.8 Given a screen reader and a hardware keyboard, then the reading and focus order stay header, transcript,
  composer; a focused control scrolled under a bar is brought clear of it (CAC-A11Y, CAC-ADAPTIVE).
- US-176.9 Given the bars, then (R5) they take the pointer and the fade strips do not (a touch in a fade strip reaches the
  transcript), there is no horizontal overflow, and the layout adds one wrapper element: the header group (app bar, sub-bar,
  banner line) in one container over the transcript, the dock unchanged (C: a hit test per strip; the node count grows by 1).
- US-176.10 Given the dock (cards, task list, status row, queue and box together) on a phone, a landscape phone or with the on-screen keyboard open,
  then it takes at most 60 % of the window height, so the transcript keeps at least 40 %; the part above the box scrolls inside itself and the box never
  shrinks or is clipped (DEC-158, H-08; C: 12 queued messages give a ratio of 0.6 or less at 360 x 800, 800 x 360 and 1280 x 800 and with the keyboard
  open; TN with no queue the dock is below 40 % and nothing scrolls; not in tabletop, where the dock is the fixed lower half, US-176.5).
- CAC: A11Y, ADAPTIVE, COMPACT, STATES, TEXT.

### US-177 Read the decision digest from the transcript
M2 | M | Owner request 2026-12-22 (via familiar-vscode), P7, DEC-152, DEC-154 | — | US-022, US-176, TE-188, TE-189, SPK-54 | U, I
As the owner, I want the questions and decisions in an agent's reply drawn as rows instead of a block of JSON, so that I see
at once what the agent asks me and what it decided for me, without reading code.
Out of scope: answering a row (US-178), the chip and the sheet (US-180), a notification or a sidebar count for waiting items, multi-select
questions (a later version of the format), a `resolved` item kind.
- US-177.1 Given an assistant reply of the main thread that holds one fenced block tagged exactly `familiar-digest` with `{"v":1,"items":[...]}`
  (questions with `id`, `text` and options; decisions with `n`, `text`, `choice`, `evidence`, `undoable`), when the chat shows it, then the block is replaced by a card
  (header "Decisions" with a summary and **Open all**, one row per item) and the text before and after it stays; the fence is not shown as code.
- US-177.2 Given a block that is not readable (`v` other than 1, not JSON, nested deeper than 256 levels, or a fence that never closes), then it stays an ordinary code block
  followed by a note ("This list uses a newer format. Update Familiar to use it" or "This list could not be read."); given one item that fails the schema, then that item
  is dropped and counted ("N items could not be read") and the others stay; a key used twice in a reply drops both items; kinds other than question and decision are skipped; only the
  first `recommended: true` of a question counts; an `id` must match `^[A-Za-z0-9][A-Za-z0-9._:-]*$` and `n` must be 1 to 2^53-1.
- US-177.3 Given a reply with no fence and a numbered list after the heading "Decided for you" (outside any code fence), then its entries become decided items tagged
  "Read from text" and never a question; given a fence in the same reply, then the fence wins; fences are found as CommonMark finds them (tilde, four backticks, indent of at most 3,
  a closing fence at least as long, a fence inside a fence is text). SPK-54 decides whether the chat's Markdown tokenizer is reused for this.
- US-177.4 Given the 153 shared cases of the corpus area `digest` (digestBlock 67, digestParse 43, digestRows 43), when the Kotlin core and the node runner run them, then 153 of 153
  pass (TE-188, TE-189); a case changes in familiar-vscode first or in the corpus first, never in one repo only (DEC-154).
- US-177.5 Given a user prompt, a shell record, a tool result, file contents or a subagent's text that contains a `familiar-digest` fence, then it is never read as a digest: only the
  assistant's own text blocks of the main thread are.
- US-177.6 Given a later reply with the same key, then it supersedes an item that is still open and an item that was answered stays answered; given a prompt that starts (after blanks) with
  the exact id of an open question, blanks and a colon, or with `undo`, blanks, an optional `#` and the number of a decision, then that item is answered (by this app or elsewhere, "Answered in the session"),
  and a prompt that merely contains the id does not answer it.
- US-177.7 Given a text the assistant wrote (a question, a label, a choice, an evidence line, an undo note), then it is shown as plain text in full with control, bidi, zero-width and tag
  characters made visible as `<U+200B>` chips; evidence is never a link; nothing runs, opens or fetches from it.
- CAC: A11Y, ADAPTIVE, COMPACT, STATES, TEXT.

### US-178 Answer a digest question with one tap
M2 | L | Owner request 2026-12-22 (via familiar-vscode), P7, DEC-152 | — | US-027, US-135, US-174, US-177, TE-190, TE-191, SPK-55 | U, I, E
As the owner, I want to answer an agent's question by tapping one of its options, so that I never type an id or a sentence on a phone keyboard.
Out of scope: answering a permission or a question card (US-035, US-036), a biometric for a digest answer, multi-select.
- US-178.1 Given an open question row, when I tap an option, then the app sends exactly `{id}: {label}` as a visible user message (for example `O-4: Yes`) and the row reads "Answered: Yes";
  the string is built from the visible parsed fields, there is no biometric, and a digest tap never answers a permission or a question card.
- US-178.2 Given I press an option, then after 150 ms a bubble above the finger shows the exact string with "Sends"; sliding off the button before release cancels and nothing is sent.
- US-178.3 Given I long-press an option (the system timeout, a haptic tick), then the bubble reads "Put in the composer", and on release the text is put in the composer after a blank line when a draft
  exists (never replacing it) and the box takes focus; nothing is sent.
- US-178.4 Given a hardware keyboard or a mouse, then Enter or a click sends, Shift+Enter or Shift+click puts the text in the composer, and a right-click opens "Send" and "Put in the composer"; given TalkBack or a switch,
  then every option has the custom actions "Send" and "Put in the composer", and its name reads "Yes, recommended. Sends O-4: Yes".
- US-178.5 Given a label with a control, bidi, zero-width, tag or other default-ignorable character, then the label is shown with visible chips, the option is **not a button**, and it is **never marked
  Recommended**, also when the assistant marked it; given a long label, then the button wraps it in full and never truncates what it sends.
- US-178.6 Given a label that is longer than 200 characters, holds a newline, an `@` mention token or an `[Image #n]` token, or starts with `/` or `!`, then a tap, a long press and every other gesture put it
  in the composer and never send it, and the button says "Opens in the box first".
- US-178.7 Given a row whose item changed after I opened it (a newer reply carries the same key), when I tap the old row, then nothing is sent, the rows redraw from the latest revision, and a snackbar and a polite
  announcement say "This changed. Review it again."; a queued tap whose item went stale lands as my message, does not answer the newer revision and shows "This changed. Review it again." (or "Answered in the session").
- US-178.8 Given a double tap, then one message is sent (one flight per item); given **Something else…** (or **Reply…** for a question without options), then the quoted question and `{id}: ` are put in the composer
  and nothing is sent.
- US-178.9 Given the first card, then a one-time hint under its first row says "Touch and hold to edit before sending" and does not show again after I use a row.
- CAC: A11Y, ADAPTIVE, COMPACT, STATES, TEXT.

### US-179 Undo a decision and mark it Seen
M2 | S | Owner request 2026-12-22 (via familiar-vscode), P7, DEC-152 | — | US-178 | U, I
As the owner, I want to ask the agent to undo a decision it made for me, or to dismiss one I accept, so that nothing I did not choose stays unexamined.
Out of scope: an "Accept" button, a server-side Seen, undoing from outside the session.
- US-179.1 Given a decided row that can be undone, when I tap **Undo**, then `undo #{n}` is put in the empty composer (a whitespace-only draft counts as empty and is replaced, so the box holds exactly `undo #{n}`) and nothing is sent (step one); when I send it from the composer (step two), then the row reads
  "Undo requested"; the verb is fixed and not translated, and the tap never sends.
- US-179.2 Given the composer holds a draft with text, when I tap Undo, then it is refused with "Send or clear your message first, then Undo.", nothing is written to the composer and the draft is untouched (the sent text is only `undo #{n}`); once the box is empty the same tap puts it there.
- US-179.3 Given a decision with `undoable` false, then there is no Undo button and its `undoNote` shows; given the composer cannot take text (Shell state, read-only), then Undo is refused with the reason.
- US-179.4 Given I tap **Seen**, then its check turns green, the row stays (DEC-177) and the decided count goes down, nothing is sent to the session, and the mark is stored on this phone only as the item key and the reply id, never the text.
- CAC: A11Y, ADAPTIVE, COMPACT, STATES, TEXT.

### US-180 Open everything that waits from a chip and a sheet
M2 | M | Owner request 2026-12-22 (via familiar-vscode), P7, P13, DEC-153 | — | US-177, US-027, US-176, TE-190 | U, I, E
As the owner, I want one place that lists every open question and every decision of a session, so that after being away I answer them in one pass instead of scrolling back through the chat.
Out of scope: a count in the sidebar, the app bar or a notification, a bell, opening the sheet by itself.
- US-180.1 Given a session with an open question, then a chip sits in the composer footer after the agents chip: a checklist glyph and the count (`99+` above 99; the word "waiting" from 840 dp), a 7 px warning dot, the name
  "{n} decisions waiting. Open the list"; given only unseen decisions, then the chip is quiet ("decided", no dot); given neither, then it is hidden.
- US-180.2 Given a footer that is too narrow, then the overflow order is clock, model, ring, the mode word, the chip, `/`; a chip that moved is the composer ⋮ menu row "Decisions · {n} waiting" and the ⋮ button carries a 7 px dot
  while something waits.
- US-180.3 Given the Command menu, then the row **Decisions** (hint "{n} waiting", "{m} decided" or "None") opens the sheet, also while the chip is hidden, and then shows "No decisions yet" and "When the agent asks you something or decides for you,
  it appears here."
- US-180.4 Given the sheet SC-102, then it is a bottom sheet (at most 85 % of the window height) below 840 dp and a centred modal from 840 dp, in the right half in book posture and the lower half, 24 dp clear of the fold, in tabletop; it never sits across a hinge;
  Esc, Back and the scrim close it and return the focus to the chip (or the Command menu's opener).
- US-180.5 Given the sheet, then it shows a summary ("2 decisions waiting · 6 decided", or "Nothing waiting · 6 decided") and three sections, Waiting for you, Decided for you and Earlier (collapsed), newest first, each row the same component as the card;
  a section shows 50 rows and **Show 50 more** (render cost only; nothing is dropped).
- US-180.6 Given the sheet is open and a new item arrives, then it is counted in a "N new. Show" bar and no row moves under the finger; the bar inserts the new rows; a state change (an answer, Seen, a newer revision) happens in place.
- US-180.7 Given a screen reader or a keyboard, then initial focus is the first waiting item's options, sections are headings, a polite announcement "{n} decisions waiting" is debounced to 1 s, and after a send the focus moves to the next waiting item's options and never into the composer.
- US-180.8 Given a digest question, then it never counts as "Needs you": not in the Needs you count, section, sticky bar, sidebar bell or a notification, because it blocks nothing.
- CAC: A11Y, ADAPTIVE, COMPACT, STATES, TEXT.

### US-181 Keep a digest tap from sending where a session cannot take a message
M2 | M | Owner request 2026-12-22 (via familiar-vscode), P7, DEC-152 | — | US-178, US-135, US-174, US-027, TE-191 | U, I, E
As the owner, I want a digest button never to send what I could not send by typing, so that a tap cannot answer a permission, jump a read-only session or start an action in bypass mode.
Out of scope: guessing which option is destructive from its text (the assistant is asked to use the normal approval for that).
- US-181.1 Given a session that waits on a card, then a digest tap is refused and nothing is sent: the buttons are `aria-disabled` and one line says "A card is waiting for your answer. Answer it first; nothing is sent to a session that waits on a card."; a long press still puts
  the text in the composer; given the card is answered, then the same tap sends.
- US-181.2 Given the computer is not connected, then the buttons are disabled with "Not connected to <computer>. You can put the answer in the composer.", a tap sends nothing and is **never held in the offline outbox** (its revision cannot be checked), and the draft route still works.
- US-181.3 Given a read-only session (open elsewhere), then both routes are off and one line reads "Read-only: attached in Terminal on <computer>. Continue it here first."; no banner.
- US-181.4 Given a working session, then a tap is queued (a queue row `O-4: Yes`, tag Queued; the row says "Queued until the agent is free") and sent when the turn ends with the revision it was bound to.
- US-181.5 Given the composer is in Shell state, then a tap still sends and leaves the shell draft and the Shell state untouched, and putting text in the composer (long press, Undo, Something else…) is refused with "Leave shell mode to put this in the box."; a digest string never starts with `!`.
- US-181.6 Given a session in **bypass-permissions mode**, then a tap puts the text in the composer as a draft instead of sending, a line says so, and the same tap sends in any other mode.
- US-181.7 Given the digest next to a signed question card, then a digest row says "Message to the agent" and never uses Allow or Deny, so it cannot be taken for a card that needs a biometric.
- CAC: A11Y, ADAPTIVE, COMPACT, STATES, TEXT.

### US-182 Choose whether an answer button sends or only fills the box
M2 | S | Owner request 2026-12-22 (via familiar-vscode), P7, DEC-152 | — | US-178, SPK-55 | U, I
As the owner, I want to choose whether a tap sends an answer at once or puts it in the box for me to check first, so that I can pick speed or care.
Out of scope: a per-session setting, a per-option setting.
- US-182.1 Given Settings > Sessions > **Answer buttons send at once** (on by default), when I switch it off, then a tap puts the text in the composer and a long press sends it (the two gestures swap), the press bubble and the hint ("Touch and hold to send now")
  name the swapped gesture, and the TalkBack actions "Send" and "Put in the composer" are the same in both modes.
- US-182.2 Given either setting, then the review rule (US-178.6) and bypass mode (US-181.6) still send the text only through the composer.
- CAC: A11Y, ADAPTIVE, COMPACT, STATES, TEXT.

### US-183 See whether approval cards can reach this phone
M2 | S | VS Code parity H-01 (R-37, `feat/approvals-icon`), DEC-157, P7 | — | US-013, US-015, US-135 | C
As the owner, I want to see at a glance whether an approval from this session can reach my phone, so that I never wait for a card that cannot come.
Out of scope: the install itself (US-013); a new icon in the app bar (no icon budget; VS Code made it a header button); changing a permission rule.
- US-183.1 Given a session, then Session ⋮ › Details has an **Approvals** row after State with one sentence: "Watching. Approval cards from this session reach this phone." when the
  computer's cards-and-alerts hook is installed and current, "Not watching. Approval cards from this session cannot reach this phone; answer them in Terminal." when it is missing or declined, and
  "Not checked yet. Reading this computer’s settings." until the first host read (C: the three states; TN no state shows another's sentence).
- US-183.2 Given not watching, then the row has **Set up approvals**, which opens the consent sheet of US-013.1 for that computer, and the ⋮ in the app bar carries the small warning dot of
  version drift with the sentence as its accessible description; given watching or not checked yet, neither shows (C, TN: no dot for "not checked yet").
- US-183.3 Given a request waits, then the existing Needs you bar and card show (US-135); this story adds no second indicator (TN).
- CAC: A11Y, STATES, TEXT.

### US-184 Send a held message now, edit it or remove it
M2 | M | VS Code parity H-06 (R-67), F-080, DEC-158, DEC-164, P7 | — | US-027, US-194, TE-176, TE-195 | U, I, C
As the owner, I want to send a message I held while the agent works right away, correct it or drop it, so that the queue is not write-only.
Out of scope: reordering the queue.
- US-184.1 Given a held message, then its block shows the text and, on one line under it, "Queued" and three text buttons, **Send now**, **Edit** and **Remove**, 32 dp
  tall with a 48 dp touch area (CAC-COMPACT, DEC-190), with accessible names that name the message (C).
- US-184.2 Given Send now, then the message leaves the queue and goes through the guarded driver at once (TE-176): the turn keeps running, the phone starts no second turn, the bubble reads Sending then Sent,
  and a failure reads "Not sent" with Retry; a second tap sends nothing (I on the fake host: only the text and Enter are sent, no interrupt key).
- US-184.3 Given Edit, then a dialog "Edit queued message" opens with the text, **Save** and **Cancel**: Save is disabled for empty or blank text, Cancel keeps the old text,
  and a shell command stays a shell command. Given the message was sent while the dialog is open, then the dialog says "This message was already sent.", cannot save
  and keeps the text copyable (U, C). The draft in the composer is never touched.
- US-184.4 Given a card waits, then only Send now is disabled, with "Answer the card first." in place of "Queued", and Edit and Remove work (they write nothing into
  the session); given the computer is offline, Send now is disabled
  with "Not connected to <computer>." and the block reads "Will send when connected", while Edit and Remove work; a read-only session shows no queue (C, TN).
- US-184.5 Given a queued command line the CLI already holds (TE-195), then Edit and Remove withdraw it through the guarded driver first; when that cannot be confirmed the
  message stays and says why (U, I).
- CAC: A11Y, ADAPTIVE, STATES, TEXT.

### US-185 Say Running only when it is true
M2 | S | VS Code parity H-10 (R-26, `fix/agents-state`), DEC-157, P7 | — | US-024, TE-171 | U, C
As the owner, I want an agent to read Running only when something shows it runs, so that a finished or lost agent never looks busy.
Out of scope: the content of an agent's transcript; stopping an agent (US-024.5).
- US-185.1 Given the Agents panel, then a row says **Running** only on evidence (a sign of life: the session works on a connected computer and the agent has no result; for a background agent
  also that its own file grew in the last 10 minutes **[UNVERIFIED mapping, the same rule as familiar-vscode]**); an agent that has no result and no sign of life reads **No result** (hollow dot, muted), never Running
  (U on the state function: working and connected = Running; idle = No result; offline = No result; a result present = Done).
- US-185.2 Given a finished agent, then it reads **Done** (Stopped or Failed when it ended so), and finished and no-result rows are muted; only a running row keeps the full colour (C).
- US-185.3 Given the composer's agents chip and the panel header, then they say "{n} agents, {m} running" ("1 agent, 1 running"), the main agent is not counted, the chip's accessible name is the same sentence, and
  the chip is hidden when the session never ran an agent (C: 14 agents with 3 running; 14 with 0 running after the session stopped).
- CAC: A11Y, STATES, TEXT.

### US-186 Copy, quote or ask about a selection
M2 | S | VS Code parity H-11 (R-32), DEC-158, P7 | — | US-020, US-027, US-151 | C
As the owner, I want to select text in the conversation and copy it, quote it or ask about it, so that I do not retype what I am looking at.
Out of scope: selection in the message box (the system menu keeps it); selecting across several messages into one quote.
- US-186.1 Given text selected inside the transcript, then a floating menu next to it shows **Copy**, **Quote** and **Ask about this**, each at least 44 dp tall; with no selection, or a selection in the message box, no menu shows (C, TN).
- US-186.2 Given Copy, then the selection is copied as plain text with the toast "Copied"; given Quote, then it is inserted as `> line` per line at the caret, the caret on the next line, and the box takes focus (US-027); given
  **Ask about this**, then the side question (US-151) opens with its input starting "About “<selection>”: " and the caret at its end, so the user types the question; nothing is asked until Ask is pressed (C, U).
- US-186.3 Given a block that arrives while a selection stands, then the selection survives and the menu follows it (C). Given US-151.6 (side questions unavailable), then **Ask about this** is hidden (TN).
- CAC: A11Y, ADAPTIVE, TEXT.

### US-187 Say what a stop did and why no card comes
M2 | S | VS Code parity H-12 (R-72) and H-13 (R-40), DEC-157, P7 | — | US-029, US-102, US-135 | C
As the owner, I want a stopped turn to say so, and a mode that never asks to say so, so that an empty place is not a puzzle.
Out of scope: a Resume action on the row; changing what a mode does (US-102).
- US-187.1 Given the interrupt marker of a stopped turn (a Stop in this app, or the transcript record "[Request interrupted by user]"), then one muted system row reads "You stopped this turn." at that place, with no action,
  and it is not repeated; a Stop in this app announces it once, politely (C; the wording is ours **[UNVERIFIED against VS Code]**).
- US-187.2 Given a session in Bypass permissions, then the title line of the Approvals popup (US-038.7) says "Bypass mode: rarely asks", with "Claude Code rarely asks in this mode, but a request can still appear here." as its
  description for a screen reader and on a long press; Auto has no note, because nobody measured how often it asks. While a request waits, the popup says so first. No text of the app says that a mode never asks or that no card appears
  (U: a search of the string tables; DEC-226), and nothing shows above the composer (DEC-194). It goes when the mode changes, and modes that ask (Ask before edits, Edit automatically, Plan mode) show none (C, TN). VS Code also lists the accept-edits mode as prompt-less; mobile's own text for it says commands still ask, so it shows no line (DEC-157, open).
- CAC: A11Y, STATES, TEXT.

### US-188 Draw only what the transcript means, and count what it cannot draw
M2 | M | VS Code parity H-03 (R-56, `feat/panel-polish`), DEC-159, P7 | SR-21 | US-020, US-024, TE-196 | U, C
As the owner, I want the chat to show only the records that are part of the conversation, so that bookkeeping the CLI writes for itself never clutters it and a new CLI version never adds rows I cannot read.
Out of scope: showing bookkeeping in a debug view; changing how a failure is drawn (US-157).
- US-188.1 Given a transcript, then only user, assistant and compaction-boundary records are drawn (with the tool, agent, thinking, diff and image rows that belong to them). Every other record type (titles, file snapshots,
  queue operations, API requests, cost state, hooks, modes, links, and any type a later CLI adds) draws **no row**, with or without a message field, and a sidechain record is never drawn (U: the 20 synthetic unknown shapes of
  US-024.3 give 0 rows and no exception; TN: a user record is never skipped for looking like bookkeeping).
- US-188.2 Given a user or assistant record whose content cannot be read, then it is **one muted "Unsupported item" row each**, never collapsed with its neighbours and never counted into a run; a run of skipped bookkeeping records
  may stay collapsed (the prototype draws nothing for them) (C: three in a row give three rows, skipped records between them change nothing; TN: a failure row (US-157) is never hidden).
- US-188.3 Given an assistant record, then its **first block** decides: text, thinking, redacted_thinking, tool_use, server_tool_use and mcp_tool_use are known; any other first-block type is "Unsupported item"; a record with no
  block is skipped, and a text reply with nothing to show draws nothing, like a blank prompt (corpus case `a-blank-reply-text-draws-nothing`) (U: each of the six, an image or document first, a known first block with an unknown second one, no block). A meta user record whose text is `[Image: source: <path>]` is not drawn.
- US-188.4 Given the rule, then it is one function of the shared corpus, so both products draw the same rows from the same file (the corpus area is TE-196, DEC-189; the prototype shows it in the session "Explore caching"). These rules
  are the ones familiar-vscode sent on 2026-12-22 (CONVERSATION_TYPES, assistantKind).
- CAC: A11Y (the row is read as plain text), STATES, TEXT.

### US-189 Never show text the CLI injected, and keep what a tool result hid
M2 | S | VS Code parity H-03 (R-57, `feat/panel-polish`), DEC-159, P7 | SR-21 | US-188, TE-196 | U, C
As the owner, I want text the CLI put into my turns to be cleaned up, so that I see my own words and a short line for what the CLI did, and I can still read a hidden note when I want to.
Out of scope: editing or deleting a hidden block; HTML rendering of any of it (the text stays inert).
- US-189.1 Given a prompt that holds a system reminder, a local-command caveat or editor-context blocks, then those blocks are cut from the bubble; a prompt that held nothing else draws no row; Copy and the message details of a bubble show the record as written, so a block the person pasted is not lost (DEC-189) (C, U).
- US-189.2 Given a task notification, a slash-command record or a local command's output, then each is **one compact muted line**: "Background task: {summary}", "Ran /cmd args", and the first line of the output with " …" when it
  has more (C: the three; U: a very long summary is clipped at 160 characters with an ellipsis, and the full text stays one tap away in the computer's session, not here).
- US-189.3 Given a tool result that contains a hidden-tag block, then the block is never deleted: it leaves the output and stays under the row as a collapsed **System note** (a 48 dp toggle) that shows it whole as inert text
  (C; TN: a result without one has no such row).
- US-189.4 Given text that only names a tag, an unclosed tag, or a block outside the fixed tag list, then it stays exactly as written (U: false-positive guard).
- CAC: A11Y, TEXT.

### US-190 See and open the images of a message, and attach them with a token
M2 | M | VS Code parity H-04 (R-46, `fix/image-preview`, `fix/image-viewer`), DEC-160, DEC-150, P7 | SR-24 | US-025, US-103, US-117, TE-197 | U, C, I
As the owner, I want a sent image shown as a small picture with its name and opened full screen with a tap, and an image I attach to show as a token in my text, so that I know which picture a sentence is about.
Out of scope: editing images; pasting from the clipboard (the system photo picker is the way in, US-103).
- US-190.0 Given a message with pictures, then it is **one user record** whose content is the image blocks first, then the text; the tokens `[Image #N]` mean picture N, numbered from 1 (the image blocks, else the trailing `@path`
  lines in order); the bubble drops the trailing image `@path` lines and the `<pasted_content ...>` wrapper lines, and the transcript itself is unchanged; a meta user record `[Image: source: <path>]` is not drawn (U, C).
- US-190.1 Given a sent message with the token `[Image #N]` whose image is known, then the bubble shows a tile above the text: a **56 dp thumbnail and the file name** (one line, ellipsis), at least 48 dp tall, one tile per
  number, in order of appearance; a token whose image is not known, or whose file is missing on the computer, draws **no tile** and stays in the text (C at 360 and 1,200 dp; TN: the missing one).
- US-190.2 Given a tap on a tile, then the image opens full screen in the viewer of US-063 (the title is the file name; pinch zoom to 8× from US-117; Back closes it and returns to the same place); "Mention in chat" is not
  offered for it (C).
- US-190.3 Given Attach photo in the composer, then the photo puts `[Image #N]` at the caret (N counts in the draft from 1 and is not reused inside it, also after a removal) and a **chip with a 32 dp thumbnail** shows above the
  box with "[Image #N] name" and a 48 dp remove button that removes the chip and the token; deleting the token by hand drops the chip; a chip never exists without its token (C; U for the counting).
- US-190.4 Given any number of images of any size (DEC-150), then none is refused and each gets its token; a huge image is decoded for its thumbnail in tiles, never whole (I: 12 images including 24 MiB; PSS within NFR-R1).
- US-190.5 Given Send, then the tokens are renumbered 1.. by first appearance and the app **appends one trailing line per picture, `@path` or `@"path with space"`** (the upload path of US-103.1); the CLI reads the lines, the
  bubble draws its tiles from the record (TE-197; U: renumbering, the quoting, a token with no image left alone). A message taken mid-turn is recorded by the CLI as `attachment` / `queued_command`; its shape with pictures is
  **not verified** (IS-12).
- CAC: A11Y (the tile and chip have names and the token is part of them), ADAPTIVE, COMPACT, STATES, TEXT.

### US-191 Follow the session when it is cleared or moved
M2 | M | VS Code parity H-05 (R-09, `fix/e9-a`), DEC-161, P7 | — | US-024.4, US-099, US-141, TE-198 | I, C
As the owner, I want the screen I am looking at to follow a session that the computer cleared or moved, so that I never keep reading a dead transcript.
Out of scope: showing the earlier conversation of a cleared session (it stays on the computer); moving a session by hand (US-099).
- US-191.1 Given `/clear` run at the computer or from the phone, then the open screen **stays** (same route, same sidebar row and place), the session continues with its new id, and its transcript starts with one muted row
  **"Moved to the new session"**; the draft, the queued messages and the attachments of the box are kept (I with the fake host; C).
- US-191.2 Given `/cd` run at the computer or from the phone, then the same session lists under the new folder: the open screen shows one muted row **"Now in {folder}"** (the last path segment), the subtitle and Details
  follow, and the sidebar row moves to the group of that folder (a folder no project has is added as a project) (C, I).
- US-191.3 Given the computer cannot be reached when either happens, then nothing is shown and nothing is guessed; at the next connection the change is applied once (two of the same kind count once) (I: offline, then
  reconnect; TN: no row while offline).
- US-191.4 Given another session, then it is not touched (TN), and each row is announced once, politely.
- US-191.5 Given `/clear` leads to a session that already has a chat open, then the two become one: the open one stays, the other place leaves the back stack, and its draft and held
  messages go to the one that stays, after what is there (U, C) (DEC-233).
- CAC: A11Y, STATES.

### US-192 Name the step when a session waits for the terminal before it starts
M2 | M | VS Code parity H-07 (N-01, `feat/e5b-hook`; owner orders O-2 and O-3 of familiar-vscode), DEC-162, P7 | SR-17 | US-039, US-043, US-041, TE-199 | I, C, S
As the owner, I want a session that is stuck before it starts, or a page open on the computer, to say what it is, so that I know why nothing moves and go to the terminal with one tap.
Out of scope: answering a gate or page that is not recognised (US-205 answers a recognised workspace-trust prompt, DEC-174); the install flow (US-013).
- US-192.1 Given a gate that exists before a session does (workspace trust, first-run setup, a custom API key, sign-in), then the needs-terminal card is **named for the step**: "Workspace trust is waiting on the computer"
  with the folder, "First-run setup is waiting on the computer", "The API key question is waiting on the computer" (never shows or reads the key), "Sign-in is waiting on the computer" (never handles sign-in) (C: the four).
- US-192.2 Given such a card, then it has only **Open Terminal** and **Details**: Open Terminal opens the terminal view of that session; Details lists the step, the folder or page, "Nothing is sent from this phone for this
  step." and why; no other button, no field (C; S: the app sends 0 keys for a gate).
- US-192.3 Given an interactive page open on the computer (for example `/config`), then the card shows a **read-only copy** of its lines as plain monospace text that scrolls inside itself, with Open Terminal and Details and no
  Close (C; U: markup and bidi characters in a line stay inert text). The copy comes from the terminal view when it already renders the page (spike, IS-12).
- US-192.4 Given an ordinary needs-terminal card (US-039), then it is unchanged (TN).
- US-192.5 Decided 2026-12-23 (option B, DEC-174): "Answer here" is US-205, for recognised prompts only. This story stays without it: an
  unrecognised gate and the page mirror have Open Terminal and Details only, and the mirror has no Close (TN).
- CAC: A11Y, STATES, TEXT.

### US-193 See the git branch of a session
M2 | S | VS Code parity H-14 (R-30, `feat/header-dir-git`), DEC-159, P7 | — | US-055, US-155, TE-200 | C
As the owner, I want to see which branch a session works on, so that I do not mix up two sessions of one project.
Out of scope: the pull-request tag (US-196); switching branches.
- US-193.1 Given a session in a git repository whose branch is known, then Session ⋮ › Details has a **Branch** row after Folder, and the line under the title shows it at every width (US-196, DEC-166).
- US-193.2 Given a folder that is not a repository, a detached head or an unknown branch, then no Branch row and no branch tag show, and the words "null" and "undefined" appear nowhere (TN).
- CAC: A11Y, COMPACT, TEXT.

### US-194 See held messages at the end of the chat and have them sent by themselves
M2 | M | VS Code parity F-080, F-093..F-098 (parity batch B1), DEC-164, P7 | — | US-027, US-028, US-176, TE-176, TE-201 | U, I, C
As the owner, I want a held message to sit where it will appear and to go out by itself, so that I can read the chat and forget about it.
Out of scope: a starting state for new sessions on screen; holding a message across an app restart beyond US-028.4.
- US-194.1 Given held messages, then they are the last blocks of the transcript (never part of the dock), right-aligned with a dashed outline, oldest first, the full
  text, folded after 6 lines with "Show more" (TP 7 lines, TN 6 lines); a screen reader hears "Queued message 1 of 2: <text>" and, on holding, "Message queued." (C).
- US-194.2 Given the turn ends, the card is answered, the session has started, a compaction ends or fails, or the connection returns, then the oldest held message is
  sent once, also while another screen is shown; the next one waits for the next turn; while anything blocks, none is sent (TN, 20 runs each, I).
- US-194.6 Given a starting session, then a shell command and a decision-digest tap are held like a message (TN: nothing runs before it started).
- US-194.3 Given a held message is sent, then its block becomes the bubble in one step: never both, no fade and no jump (C).
- US-194.4 Given one transcript record that joins several held or mid-turn messages, then each of them is marked delivered and none is sent again (U: TN a task
  notification marks nothing).
- US-194.5 Given any number of held messages of any size (DEC-150), then none is refused and the dock keeps its height (C with 12).
- CAC: A11Y, ADAPTIVE, STATES, TEXT.

### US-195 See a session's state and place in one status icon
M1 | M | VS Code parity status matrix (familiar-vscode `docs/status-icons.md`, owner decision 2026-12-22), DEC-165, P7 | — | US-017, TE-31, TE-202 | U, C
As the owner, I want one icon that says what a session is doing and where it lives, so that I read the list the same way on the phone as in Visual Studio Code.
Out of scope: a session status in the decision digest (it shows none); the tab-title dot (a phone has no editor tabs).
- US-195.1 Given a session, then its icon's colour is its status: idle purple (saved, interrupted, a live process with nothing pending, a job with no or an
  unknown state), working orange (the CLI reports working or busy), needs you yellow, done green, stopped or failed red, archived grey (archived or
  superseded). An archived session that needs you is grey too and stays listed under Needs you, with "Needs you" in its name (US-094.1) (U: truth table;
  TN: an unfinished turn of a live process that has not reported idle is not red).
- US-195.2 Given the current project of the session's computer, then the shape is a disc for that folder, a ring with its lower left half filled for a folder
  below it, and a hollow ring for anything else (a parent folder and no current project included); a forked conversation adds a diagonal gap or two breaks;
  working is one turning arc for every place, still under reduced motion (U, C: all 36 cells; TN: "/w-old" is not inside "/w").
- US-195.3 Given any icon, then it has the accessible name "<status>[, <state word>], <place>[, forked]" and the same tooltip, and the list still shows the
  state word or its section header, so colour and shape are never the only carriers (C).
- US-195.4 Given light and dark themes, then each colour is at least 3:1 against every surface it sits on and none is blue (C).
- US-195.5 Given the session header, the Agents panel and the Needs you section, then they use the same colours and icons (an agent takes its session's place and
  fork and the full name); a waiting card keeps its card-type icon, in the needs-you colour (C).
- US-195.6 Given a running session, then its mark is one bright arc of three quarters of the circle over the same circle at 30 %, turning, and standing still with reduced motion; the context
  pie draws the same mark while a compaction runs (C).
- CAC: A11Y, TEXT.

### US-196 See the folder, worktree, branch, changes and pull request under the title
M2 | M | VS Code parity F-082, F-083 (`fix/header-groups`), DEC-166, P7 | SR-17 | US-193, US-155, TE-203 | U, I, C
As the owner, I want to see where a session works and what it changed without opening anything, so that I do not send to the wrong branch.
Out of scope: switching branches; tags that act on a tap (reveal the folder, copy the branch); opening the pull request (the web-link sheet of a later batch).
- US-196.1 Given a session, then one line under the title, at every width, shows in order: folder, "wtree" (a linked worktree only), branch, "+N −M" of the
  session's own edits (opens Changes) and the pull request "#n" with a glyph and colour for its status (open, draft, review required, approved, changes
  requested, merged, closed) and the status words in its name (C: 7 of 7); the tags have no edge and no fill, so they do not read as buttons (DEC-190). In the terminal view the diff is plain
  text (the icon budget of US-041; ⋮ › Changes opens it).
- US-196.2 Given a folder that is not a repository, an unknown branch, no `gh`, an untrusted folder or no pull request, then no branch, worktree or pull request
  tag shows and nothing reads "null" (TN).
- US-196.3 Given too little width, then the pull request goes first, then "wtree", then the branch keeps its glyph; the folder is cut and the diff stays; the
  bar stays 48 dp (C at 320 and 360 dp).
- US-196.4 Given the header of familiar-vscode, then the app bar keeps Terminal, Files and ⋮, and from 600 dp Chat history (US-214.1), ⋮ holds Decisions, Bookmarks, Approval history and New
  session here, and no context figure shows in the header (C).
- US-196.5 Given text at 200 %, then the line is hidden, Details lists Worktree, Branch and Pull request, and the Changes row carries the counts (C).
- CAC: A11Y, ADAPTIVE, TEXT.

### US-197 See the context share as a pie at every level
M2 | S | VS Code parity FC-CMP-07 and FC-CMP-14 (`fix/context-pie`), DEC-167, P7 | — | US-145, US-161 | U, C
As the owner, I want to read the context share at a glance, from the first turn on, so that I never wonder whether it is filling.
- US-197.1 Given token counts, then the footer shows a 16 px pie at every level: a 2 px purple ring (`#8B6CF0` dark, `#6A45D9` light) and the same purple at
  40 % clockwise from 12 o'clock, the same colour at every level; from 80 % its name and the popover say "The context is filling up", from 95 % "The
  context is almost full" (DEC-190) (U, C: 0, 1, 79, 80, 94, 95, 100).
- US-197.2 Given a value between 0 and 100 %, then the drawn wedge stays within 4 to 96 %; 0 % draws no wedge and 100 % a full one; the name and the popover
  give the exact figure (TN).
- US-197.3 Given light and dark themes, then the ring is at least 3:1 against the composer. The 40 % wedge has no contrast requirement of its own: the percentage
  text (where the footer has room), the accessible name and the popover carry the value (C).
- US-197.4 Given an auto-compact window in effect that is smaller than the model's context (US-229), then the share, the pie and the figures count against it ("<used> of <window> tokens before
  compacting"); with Auto they count against the model's context (U: smaller, equal, larger, Auto, unknown model) (DEC-224).
- CAC: A11Y.

### US-198 Read code blocks with their name, wrap and viewer
M2 | M | VS Code parity F-135, DEC-169, P7 | SR-23 | US-021, US-062 | U, C
As the owner, I want code in a reply shown whole as a block I can copy, wrap and open, so that I read it comfortably on a phone.
Out of scope: running or saving code; rendering HTML or any other source.
- US-198.1 Given a fence, then a header shows the file name from the fence (a link when the file exists) or else the language, with Copy, Wrap (soft wrap,
  on by default, kept per block) and Open in the code viewer (SC-103); the header stays in view while the block scrolls (C).
- US-198.2 Given a block of any length, then every line shows with no fold and no "Show more", and it is highlighted at any size: at once for the first piece,
  each further piece when it comes near the view, with the colours it would have when read whole (DEC-191; U: every cut of a mixed source in 8 languages;
  C: 30,000 lines drawn within 250 ms).
- US-198.3 Given any code surface of a reply, inside headings and bold text too, then it is never bold and never larger than the body text (CAC-CODE) (C).
- US-198.4 Given HTML, JavaScript, Go, Python, Bash, script or text blocks, then they are highlighted source only: nothing is drawn, run or written to disk
  (S: a hostile source with a script and an event handler creates no element) (C, S).
- US-198.5 Given a fence or a drawn block (CSV, TSV, JSON, Mermaid, draw.io, Excalidraw, SVG, notebook), then all use the same header: the file name, language or format at the left, the actions
  at the right. A drawn block has **Show source** or **Show preview** there as one quiet text action, first of the group, in place of a two-part switch; Wrap shows only where source shows.
  Tool output, diffs and the command of an approval card use the same box without a header (C) (DEC-238).
- CAC: A11Y, ADAPTIVE, TEXT, CODE.

### US-199 Tell inline code, file paths and web addresses apart, and open them safely
M2 | M | VS Code parity F-132, F-133, DEC-168, P7 | SR-23, SR-27 | US-021, US-026 | U, C, I, S
As the owner, I want only real files to be links and every address to show where it goes, so that a tap never surprises me.
Out of scope: opening anything while a reply is drawn; links inside tool output and diffs.
- US-199.1 Given a path in inline code, plain text, a code block or a Markdown link target, then it is a link only when it exists on the session's computer
  (checked in one bounded batch per reply); a missing or unchecked path stays plain; "and/or" and "v1.2.3" are never links (U, I).
- US-199.2 Given a tap on a path link, then it is checked again and opens the viewer or the folder; a file gone since says "File not found on <computer>."
  and opens nothing (TN) (C, I).
- US-199.3 Given a tap on an http(s) or mailto address, then a dialog shows the real host, the full address, hidden characters as visible escapes and a
  warning for an IDN host or a user name, with "Cancel" and "Open in browser"; other schemes are never links (U, C, S).
- US-199.4 Given a long press, a right click or Shift+F10 on a link, in the chat, the plan review or a preview, then a menu names the real target and offers Open, and for an address **Copy link**, for a
  path **Copy path**, **Copy relative path** (only when it lies inside the session's folder) and Show in folder. Copying never opens or checks anything: an address is copied as its real target,
  never its label, a path as the absolute path with `:line` or `:line:column` when the link names one. "Copied" confirms it, and Ctrl+C on a focused link with nothing selected does the same
  (U: a label that names another site, a path outside the folder (TN), line 0 and 2,147,483,648 (TN); C). The dialog of US-199.3 has Copy link too, for every address it shows (DEC-221).
- US-199.5 Given light and dark themes and every code theme, then inline code (its own colour on a faint tint), a path (dotted underline) and an address
  (solid underline and arrow) differ without colour alone and read at 4.5:1 or more (C).
- CAC: A11Y, TEXT, STATES.

### US-200 Read very long replies and large items on the phone
M2 | S | DEC-168, DEC-150, F-125 | SR-23 | US-021, US-062 | U, C
As the owner, I want a long reply or a large item readable here, so that I never have to go to the computer for it.
Out of scope: streaming; search inside a reply.
- US-200.1 Given a reply of more than 200 blocks, then 200 show with "Show 200 more blocks"; no reply is cut or turned into unformatted text because of its
  length (limit, limit + 1) (U, C).
- US-200.3 Given a hostile or very dense reply of 64,000 characters (unclosed brackets and marks, one huge list, quote, alert or paragraph, thousands of
  links, formulas or pictures), then the first page and every further page are on screen within 200 ms on the reference desktop, a page holding about
  50 ms of drawing; every part stays reachable by paging, or shows as source, and Copy takes the whole reply (U, C).
- US-200.2 Given a large item, then Open shows it in the phone's code viewer, paged, with no "open on the computer" notice (C).
- CAC: A11Y, TEXT, BUDGET.

### US-201 Read tables, CSV and TSV
M2 | S | VS Code parity F-144, F-146, DEC-170, P7 | SR-23 | US-021 | U, C
As the owner, I want tables that fit my phone with figures lined up, so that I can compare values without scrolling.
Out of scope: editing; sorting; PDF or Office files in chat.
- US-201.1 Given a table, then cells wrap first and the table scrolls sideways only when 6-character columns do not fit (C: 3 columns at 360 dp do not scroll).
- US-201.2 Given a column with no written alignment, then its header is centred and its cells follow their content: numbers and amounts right; short
  values (a status, an id, a date, a type that repeats) centred; names, paths and sentences left; right and centred values never break. A written
  alignment holds for the header and the cells (U: true and false cases of the shared rule) (C).
- US-201.3 Given a `csv` or `tsv` fence, then it is a table with Show source (US-198.5) (quotes, line breaks in a cell, Unicode), its cells plain text;
  a file that cannot be read shows Source and one line "Table error: …" (TN) (U, C).
- US-201.4 Given 100,000 rows, then 50 show and the rest come 500 at a time (U, C).
- US-201.5 Given more than 50 columns, or a wide header over short rows (2,000 by 2,000), then 50 columns show, the rest come 50 at a time, Copy holds
  every cell and drawing takes under 100 ms; past 1,000,000 shown positions the table shows its source (U, C).
- CAC: A11Y, TEXT, ADAPTIVE, BUDGET.

### US-204 See terminal colours, alerts and my own quotes
M2 | S | VS Code parity F-115, F-116, F-140, F-141, DEC-172, P7 | SR-23 | US-021, US-022 | U, C
As the owner, I want colours, notes and quotes shown as such, so that output and my own messages read the way they were meant.
Out of scope: cursor movement and other terminal sequences (removed); editing a sent message.
- US-204.1 Given SGR colour sequences in the output of a program or an `ansi` block (never in what a tool was asked to do, US-022.4), then the 16, 256 and true colours show at 4.5:1 or more on every code theme;
  bold is the bright colour, never weight; other sequences are removed (U, C).
- US-204.2 Given `> [!NOTE]`, TIP, IMPORTANT, WARNING or CAUTION with text, then a note with an icon and that word shows; a marker alone, escaped or later in
  the quote stays a quote (TN) (U, C).
- US-204.3 Given my message with lines that start with ">", then they are quote blocks; Quote inserts the lines without a blank line; Copy keeps ">" (U, C).
- US-204.4 Given thousands of nested quote or list marks, then the reply is drawn and nesting stops at 32 levels (technical safeguard) (U).
- CAC: A11Y, TEXT.

### US-205 Answer a recognised prompt of the CLI in the chat
M2 | M | VS Code parity F-124, F-126, F-127, owner decision 2026-12-23 (option B), DEC-174, P7 | SR-17 | US-041, US-043, US-192, TE-205, SPK-56 | U, I, C, S
As the owner, I want to answer the prompts the computer shows (folder trust, a new MCP server, a sandbox network connection, and a permission,
plan or question without a hook card) from the chat, so that I do not have to type in the terminal.
Out of scope: any prompt the recorded table does not hold; a choice that grants for later ("don't ask again", all future servers); typed answers; answering from a notification.
- US-205.1 Given a prompt of a recorded screen on a CLI version of the known-good set, then the card shows the folder, server, host, command or plan **verbatim**, with control and bidirectional
  characters made visible and counted, and one button per offered choice; no button is preselected and no timer or notification answers. A plan offers manual edits only; a new MCP
  server shows its command or URL from the session's own project-scoped configuration and has no "use" button unless that project defines the name exactly
  once (a computer or user server of that name never supplies the command, and one with another command has a warning row); a server or host name with letters outside ASCII, a
  punycode host or a look-alike of a configured server has a warning row; a trust prompt for another folder than the session's is unrecognised (C, S).
- US-205.2 Given a tap, then a **strong biometric** (no device credential) is asked for every choice, a refusal included, on a prompt that shows the option number and label; then the screen is read
  again and **one key** is sent: the number the tapped label has in that read, only for the same instance of the prompt (U: label moved to another number; I: fake TUI oracle sees exactly one key, and
  none when an identical prompt took its place).
- US-205.3 Given an unrecognised prompt (unknown version, layout, label, order or casing; a wrapped or injected subject; a dialog quoted above the input box; a command or plan that is not the one unresolved call),
  then the card says "Answer in Terminal." with Open Terminal only and **0 keys** are sent by any path (U and I with hostile screens, S).
- US-205.4 Given the prompt changes or leaves before the key, then 0 keys are sent; a changed one is shown with "This prompt changed. Nothing was sent.", a gone one says "No longer waiting. Nothing was sent." (I).
- US-205.5 Given a wrong finger, a lock-out, a cancel or no biometric, then 0 keys are sent and the card stays; given offline, another open request of the session or "Answer in chat" off, then there is no usable
  button; a send the host reports as not written asks the biometric again on Retry; **when delivery is unknown there is no Retry**: the card says so and offers Open Terminal (C, I).
- US-205.6 Given the computer has the hook package, then a permission, plan or question is answered through its hook card and no prompt card is made for it (TN).
- US-205.7 `[release]` Given the security review of DEC-174 (RK-35) is GO and SPK-56 passed, then the table holds only the recorded screens; without both, US-205 ships as US-192 (no button).
- CAC: A11Y, STATES, TEXT, HUMAN.

### US-206 See a waiting dialog, and why a card is missing
M2 | S | VS Code parity F-153, DEC-174, P7 | SR-17 | US-039, US-013, US-192 | U, C
As the owner, I want a session stuck on a dialog to say so and to tell me how to get cards, so that I never watch a session that only looks busy.
Out of scope: installing the hook package without consent (US-013).
- US-206.1 Given `agents --json` reports `waitingFor: "dialog open"`, then the chat shows the card "A dialog is open on the computer" with Open Terminal and the session reads Needs you, never Working; when the dialog leaves the card closes (I, C).
- US-206.2 Given a computer without the hook package (missing or declined), then a waiting session's dialog card, and a permission, plan or question prompt card, say "Cards are not set up on <computer>,
  so approvals, questions and plans wait in the Terminal." with **Set up cards**, which opens the consent sheet (C).
- US-206.3 Given the hook package is installed, then no such line shows and a waiting permission adds no card of this story (TN).
- CAC: A11Y, STATES, TEXT.

### US-207 Comment on a plan and send feedback
M2 | M | VS Code parity `feat/plan-review` 3a6dbc9 (not yet tested there), DEC-176, P7 | SR-11, SR-13 | US-037, US-102, TE-206 | U, C, I
As the owner, I want to comment on the parts of a plan I disagree with, so that the agent revises exactly those.
Out of scope: editing the plan text; comments kept after the card is answered.
- US-207.1 Given the full plan, when I select text and tap **Comment**, or move to a line with Up and Down and press Enter, then a field shows the excerpt and **Add comment**; comments list with Edit and Remove (C).
- US-207.2 Given comments and a **General note**, when I tap **Send feedback** and confirm with the biometric, then the deny message is "Feedback on the plan (keep planning, revise it and present it again):",
  the comments numbered in the order of the quoted text as "On:\n> excerpt\n\ncomment", then "General note:\n<note>", byte for byte the string familiar-vscode builds (U: the shared cases of TE-206).
- US-207.3 Given nothing written, then **Keep planning** is a plain deny without a biometric; given Enter in a note or comment field, then nothing answers the card (TN).
- US-207.4 Given the plan review, then **Approve, ask before edits** and **Approve, use auto mode** (only when the session offers auto, hook card only) both need the biometric and **each states its
  mode**: the first applies `default`, also to a session in auto or acceptEdits (TP: start in auto, approve with ask, the mode reads default), the second `auto`; an approval without a mode is refused (C, I).
- CAC: A11Y, TEXT, HUMAN.

### US-208 Act on decisions with one tap and find them
M2 | S | VS Code parity F-106, `fix/decisions-compact`, DEC-177, P7 | — | US-179, US-180, TE-206 | U, C
As the owner, I want icon actions, an explanation on request and a search on the decisions, so that the list stays short and I understand before I decide.
Out of scope: marking found words; searching other sessions.
- US-208.1 Given a decided row, then **Undo**, **Explain** and **Seen** are icon buttons of 48 dp with names; Seen turns its check green and the row stays (C).
- US-208.2 Given **Explain** on a decision or a waiting question, then one visible message is sent, the string familiar-vscode's `explainText` builds, and the row says "Asked" until the agent replies; a second tap sends nothing (U, C).
- US-208.3 Given a query in "Search decisions", then rows whose number, id, text, choice, reason or answer hold every word show, ignoring case and accents, with "n of total"; none says "No decisions match" (U: 200,000-character rows within 500 ms).
- US-208.4 Given a long item text, then it ends in "…" followed by **Show more** in the same paragraph (C).
- CAC: A11Y, COMPACT, TEXT.

### US-209 See who asks, answer in the chat by default, and read agents at a glance
M2 | S | VS Code parity F-117, F-118, F-123, owner decision 2026-12-22 ("approvals on by default"), DEC-175, DEC-177, P7 | — | US-034, US-035, US-185 | U, C
As the owner, I want a card to name the sub-agent that asks and the agents list to be short and correct, so that I know what I approve and what still runs.
Out of scope: stopping an agent from a card.
- US-209.1 Given a request of a sub-agent, then its card and announcement say "From sub-agent <name>", the name verbatim with hidden characters visible; a request of the main session has no such line (C).
- US-209.2 Given a new install, then cards answer in the chat without a further setting; given "Answer approvals and prompts in chat" off, then cards show what waits with Open Terminal and nothing answers (C, TN).
- US-209.3 Given the Agents panel, then each row is one line (state mark, name, time) with the state word in its accessible name, done agents fold behind "<n> done", and a background task carries a shell icon instead of the word (C).
- US-209.4 Given running agents and background tasks, then the composer chip counts both and the header says "<a> agents, <r> running, <k> background task(s)"; stopped and finished tasks are not counted (U, C).
- CAC: A11Y, COMPACT.

### US-214 Search the messages of this chat and jump to one
M2 | M | VS Code parity F-087, F-100, DEC-188 | — | US-020, US-023, TE-213 | U, C
As the owner, I want a history of this chat that I can search, so that I find what was asked or answered without scrolling.
Out of scope: searching other sessions (US-104).
- US-214.1 Given a chat, then **Chat history** is the first chat item of the ⋮ and, from 600 dp, a button of the app bar; it opens a sheet titled "Chat history" with "Search this chat" (C).
- US-214.2 Given an empty query, then my messages show newest first with their time (HH:mm today, else the age) and a picture mark; given words, then messages of both sides that hold every word show, ignoring case and accents, each with "You" or "AI" and the words marked; thoughts, tool input and output and compaction summaries are never searched (U: true and false matches, Unicode, empty query).
- US-214.3 Given a row, then the sheet closes, the chat draws and scrolls to the message, also one far up, tints it for 1.5 s (a still tint) and gives it the focus (C).
- US-214.4 Given 120 matches, then they come in pages of 50 with "Show more" and no cap (U: limit - 1, limit, limit + 1).
- US-214.5 Given no match, no message, a read in progress or no connection, then it says "No matches.", "No messages yet.", "Loading..." or "Needs a connection to <computer>." (C).
- CAC: A11Y, COMPACT.

### US-215 Bring back a message I sent
M2 | S | VS Code parity F-089, DEC-188 | — | US-214, US-027 | U, C
As the owner, I want my earlier messages back in the box, so that I can send one again or change it without typing it anew.
Out of scope: recalling attachments of a sent message.
- US-215.1 Given a hardware keyboard, then Up on the first drawn line or an empty box walks my messages newest first, a message sent twice in a row once, and Down on the last line walks back and past the newest gives the draft back; with a modifier, during composition, on a later line or without a keyboard the arrows are the box's own (U, C: TP and TN).
- US-215.2 Given touch, then "Previous prompts" in "+" and a long press on the empty box open the same list; a tap puts the text in the box, after a draft when there is one, and never sends (C).
- US-215.3 Given a recalled text, then the stored draft is unchanged until I type; text the app adds goes into the draft; sending or queueing the recalled text drops the draft, as familiar-vscode does (U, C).
- CAC: A11Y.

### US-216 Use one session menu and manage its directories
M2 | M | VS Code parity F-090, F-101, F-102, F-119, DEC-182 | — | US-015, US-099, US-152 | U, C
As the owner, I want the same session menu and words in both products, so that I find an action without opening a second menu.
Out of scope: removing a directory from the phone.
- US-216.1 Given the chat ⋮ or a row's long press, then the session's actions are one flat list labelled "Open in Terminal", "Rename session...", "Change directory...", "Add directory...", "Manage directory...", "Compact conversation", "Restart", "Dismiss background...", "Copy title", "Copy session ID", "Copy directory", "Delete session..." in that order, the phone's own actions between, destructive ones last in red; "Dismiss background..." keeps the 60 s Restore (D-09) (C).
- US-216.2 Given **Manage directory**, then "Primary", "Added in this session" and "From settings" show and follow changes, with "To remove a directory, run /permissions in the terminal." and **Open Terminal** (C).
- US-216.3 Given a session that is not running or is open elsewhere, then "Add directory..." is off with the reason; given a directory name with a control or invisible character, then it is refused (U: true and false positives and negatives).
- CAC: A11Y, COMPACT.

### US-217 Read a chat in Focus view and see when I wrote
M2 | S | VS Code parity F-112, F-114, DEC-183 | — | US-022 | C
As the owner, I want tool calls folded and not gone, so that I can read the conversation and still open what was done.
Out of scope: a separate setting per tool.
- US-217.1 Given Focus view on (hint "Collapse tool calls"), then tool groups, diffs and thoughts are one-line headers, closed, also while running, and a tap opens one; given it is turned off, then the view is as before (C).
- US-217.2 Given my message, then its time stands above the bubble and what happened to it below (C).
- CAC: A11Y.

### US-218 Compact without waiting and see that it happened
M2 | M | VS Code parity F-084, F-085, F-086, DEC-186 | — | US-145, US-194, TE-178 | U, C, I
As the owner, I want to ask for compaction at any moment and see where it happened, so that a long chat never stops me.
Out of scope: compacting before a send (DEC-135).
- US-218.1 Given a turn that runs or a card that waits, then "Compact now" says "Compacts when this turn ends.", is held once as a queued item that can only be removed, and runs when the turn ends without a `/compact` bubble; with queued messages ahead of it, it says "Compacts after the queued messages are sent or removed." and runs after them (U, C).
- US-218.2 Given a compaction, then the divider reads "Compacted · <pct>% of <window> context · <HH:mm>", "Auto-compacted" when the CLI did it, with the tokens and the summary under it; a record without the numbers says what it has and never "null" (U).
- US-218.3 Given the error "Prompt is too long", then its row offers "Compact now"; another error does not (C: TP and TN).
- US-218.4 Given a read-only or unreachable session, then nothing is sent and the reason is shown (U).
- US-218.5 Given "Prompt is too long" on a message the person typed, as the last word of the conversation, and "Compact automatically" on (the default), then after 2 s without a compaction of
  the CLI's own `/compact` goes out once, and the failed message waits as a visible item that can be edited or removed and goes after it. One error gives one compaction, also over a
  restart; "Compaction failed", "single exchange" and a second failure are reported and send nothing; off, only US-218.3 applies (U, I: TP, the CLI first (TN), the setting off (TN),
  injected text (TN)) (DEC-199).
- CAC: A11Y, HUMAN.

### US-219 Choose how long the prompt cache lives
M2 | M | VS Code parity F-046, DEC-185 | SR-21 | US-164, TE-214 | U, C, I, S
As the owner, I want to switch between a five minute and a one hour cache from the clock, so that a pause does not cost me the cache.
Out of scope: the lifetime of sub-agents (`subagentPromptCacheTtl`).
- US-219.1 Given a tap on the cache clock, then a popover "Cache lifetime" shows "5 min | 1 hour" with the current one marked and "Applies from the next request, in every session on <computer>." (C).
- US-219.2 Given a choice, then `promptCacheTtl` is written to the user settings of the computer by the writer of TE-214 (CLI 2.1.242 or later), with "Saving...", "Saved" or "Could not save."; every other setting keeps its value (I: fake host; U: limit cases of the file).
- US-219.3 Given no connection, a CLI before 2.1.242 or an environment variable that sets the lifetime, then the choices are off and say why (U).
- CAC: A11Y, HOST.

### US-220 See one quiet state while a chat loads or starts
M2 | M | VS Code parity F-091, F-107, F-109 | — | US-030, US-194 | U, C
As the owner, I want a chat that is not there yet to say so calmly and to take my messages, so that I do not wait or type twice.
Out of scope: progress in percent.
- US-220.1 Given a load under 150 ms, then nothing shows; longer, then one 2 dp bar and "Loading this session...", after 10 s also "This is taking longer than usual." (U: 149 ms and 150 ms).
- US-220.2 Given a new session that is starting, then "Starting the session..." shows, a message I send is held and sent once (C).
- US-220.3 Given a failed start, then "Could not start the session." with **Retry** shows, typed text and held messages stay, and Retry sends each once (C, E).
- CAC: A11Y, STATES.

### US-221 Take over a chat that is open in Visual Studio Code
M2 | M | VS Code parity F-108, DEC-184 | SR-20 | US-159, SPK-58 | C, I, E
As the owner, I want **Continue here** to close the tab on the computer for me, so that I do not have to walk to it.
Out of scope: closing a terminal attach or a panel of another window.
- US-221.1 Given SPK-58 passed and a session held by a panel of this computer's Visual Studio Code, then **Continue here** asks "Continue here? The tab on <computer> closes." (and says that a running turn stops), and only a confirmation closes it and makes the chat writable; nothing is sent by it, and queued messages stay held until "Send now" (C, I: 0 forks).
- US-221.2 Given the tab cannot be closed (another window, a terminal attach, no connection, or SPK-58 failed), then the how-to sheet of US-049 shows and nothing changes (C: TN).
- CAC: A11Y, HUMAN.

### US-222 Read a reply while it is written
M2 | M | VS Code parity F-130, DEC-187 | — | US-023, TE-215, SPK-59 | U, C, I
As the owner, I want the reply to appear line by line, so that I can stop a wrong turn early.
Out of scope: formatting a line before the reply is complete.
- US-222.1 Given "Show replies as they are written" on (default), then a reply appears line by line and the final message replaces it; the turn is over only then (C).
- US-222.2 Given the setting off, then the reply appears when it is complete (C: TN).
- US-222.3 Given Stop, then the lines already there stay; a reply of 20,000 lines is drawn in at most 40 steps (U: linear).
- CAC: A11Y.

### US-223 See in the open chat what was done elsewhere
M2 | S | VS Code parity F-150, F-151 | — | US-097, US-098, US-191 | U, C
As the owner, I want a delete or another action from any place to reach the open chat, so that I never write into something that is gone.
Out of scope: undoing a delete from the chat.
- US-223.1 Given held messages, then the delete question says "<n> queued messages will be discarded."; a deleted or dismissed session drops them (C, U: 0, 1, 2).
- US-223.2 Given a session deleted or dismissed from anywhere, then its chat says it no longer exists, its pane and the screens that name it close (never the app lock or a prompt that cannot be dismissed); a restore opens the chat again (C: TP and TN).
- US-223.3 Given no custom group, then loose sessions are not headed "Ungrouped" (U).
- US-223.4 Given a job listed as working with no state and nothing busy, then it reads "Idle" wherever its icon is idle (U: conformance `stateOf`).
- CAC: A11Y.

### US-224 Trust that a queued message is sent once
M2 | S | VS Code parity F-095, F-098 | — | US-194, TE-201 | U, I
As the owner, I want what I queued to survive and to arrive once, so that nothing is lost or said twice.
Out of scope: ordering across two phones.
- US-224.1 Given one transcript record that joins several held messages, then each of them is marked delivered (U: shared cases).
- US-224.2 Given held messages of a new session, then they survive its getting an id; given a compaction that fails, then the queue is released in order; given the app restarts, then each held message is sent at most once (U, I).
- CAC: HOST.

### US-225 Stop, move and read without being tricked or stuck
M2 | S | VS Code parity F-119, F-125 | SR-19 | US-099, TE-176, TE-201 | U, I
As the owner, I want stop and move to see everything that still runs and long text never to freeze the app, so that I act on the truth.
Out of scope: stopping one sub-agent.
- US-225.1 Given a background command started by a sub-agent, then Stop and Change directory see it and say so before they act (I: fake host; TP and TN).
- US-225.2 Given a hostile reply or record of 200,000 characters, then reading it on the computer and on the phone takes time linear in its length (U: the budgets of 02-architecture §12).
- CAC: HOST.

### US-226 Get an answer to a slash command on the phone
M2 | M | VS Code parity F-148, DEC-192, SC-22, SC-107 | SR-19, SR-21 | US-032, US-041, US-143, TE-174, TE-176 | U, C, I
As the owner, I want a slash command to show its result on the phone when that is possible, so that I do not have to open the terminal to read a list or a setting.
Out of scope: writing settings (US-219, US-229); signing in; running a command that has an argument in any other way than sending it.
- US-226.1 Given a bare command of the shared table (familiar-vscode `command-routes`) that has a view or control on the phone, then sending it, queueing it or
  picking it in the "/" list opens that view and sends nothing: message list, model, sessions, agents, context, changes, export, add directory, usage, status, permission
  rules, memory, MCP servers, hooks, plugins, skills, sandbox, auto-compact window, settings. `/resume` and `/continue` open the Sessions list with its search
  focused, not the history of this chat; `/plugin`, `/skills` and `/sandbox` open the views of US-143 (DEC-230) (C: each; TN: the transcript and the queue stay as they were).
- US-226.2 Given a command that has a meaning in the terminal only, then a sheet says why in one sentence, with Open Terminal; it never offers a sign-in (C).
- US-226.3 Given an argument, a file or a picture with it, a command the table does not know, or a project command or skill of the same name, then it is sent as
  typed and the CLI answers: no command is refused (U: TP and TN, `/constructor` and `//mcp` included).
- US-226.4 Given `/config`, then the settings files of the session show read only, by file; a key outside the closed list of plain values reads "Set, not shown", and its
  value never leaves the computer (S: a token-shaped canary in `env` and in an unknown key); a file that cannot be read or no file says so.
- US-226.5 Given `/autocompact` with no size, then the context popover opens at the auto-compact window (US-229) and nothing is sent; with a size it is sent as typed (C, TN).
- US-226.6 Given a session that has not started, then a command that needs it says so (C).
- CAC: A11Y, STATES, TEXT, HUMAN, LOG.

### US-227 Choose the line height of the chat
M2 | S | VS Code parity `familiar.chatLineHeight` (bc6fd9b4), DEC-222, P7 | — | US-020, US-078 | U, C
As the owner, I want to set how far apart the lines of a chat stand, so that long replies read well on my screen.
Out of scope: the text size (it follows the phone); the density of the app (US-240).
- US-227.1 Given Settings › Appearance › Chat line height, then a slider from 1.2 to 1.8 in steps of 0.1 with a sample starts at 1.5, in both densities (DEC-246), and a reset
  brings 1.5 back; a picked value survives a change of the density (C).
- US-227.2 Given a value, then every line and every vertical gap of the conversation follows in the same proportion, in open chats at once, and the reading place stays; text sizes do not change
  and no row a finger can tap gets a smaller touch target (U: 1.2, 1.5, 1.8; C at 100 and 200 % text size).
- US-227.3 Given a stored value that is missing, not a number or outside the range, then 1.5 applies (U: 1.19, 1.2, 1.8, 1.81, text).
- CAC: A11Y, ADAPTIVE.

### US-229 Choose when the conversation is compacted by itself
M2 | M | VS Code parity `compact-window.js` (94ccf7fc, daa59aea), DEC-224, P7 | SR-19, SR-21 | US-145, US-218, US-226, TE-214 | U, C, I, S
As the owner, I want to set how full the context gets before the CLI compacts, so that a long session compacts when it suits me.
Out of scope: a size for one session only; changing a project's or an administrator's value.
- US-229.1 Given the context popover, then **Auto-compact window** shows the size in effect and where it comes from (an environment variable, managed settings, this project's local or shared settings,
  your user settings, or "tuned for the model"), read in that order; a source that wins over the user settings is named, and the choice then warns that it does not apply (U: every layer, the
  model's own entry over the general one; I). The environment is the one a command of the phone sees on the computer; the session's own may differ and is not claimed.
- US-229.2 Given the choices Auto, 200k, 400k, 600k, 1M and a size of my own ("500k", "1.5M", "250000"), then the current one has a check; an empty text, no number, less than 100k or more than
  1,000,000,000 is refused with the reason under the field (U: 99,999, 100,000, "1.5M", "0.1M", "5e5" (TN)).
- US-229.3 Given a choice, then it is saved for the session's model where `/autocompact` saves it (`modelSettings.<model>.autoCompactWindow` in the user settings) by the writer of TE-214, with
  "Saving…", "Saved 400k" or the reason it could not; while the model is not known the choices are unavailable and say so (I: every other key unchanged; S).
- US-229.4 Given a running session, then a line says that it keeps its window, with **Apply to this session**, which types `/autocompact <size>` once as one user action, held like a message while a
  turn runs; a new session has it from its start (I, HUMAN).
- US-229.5 Given the writer of TE-214 has not passed its security review, then a choice only runs `/autocompact <size>` in a session that can take text, which saves the same key, and is
  unavailable with the reason elsewhere.
- CAC: A11Y, STATES, HOST, HUMAN.

### US-230 Read a letter, a mail or Markdown as a document and copy it formatted
M2 | M | VS Code parity F-142 (`5850507c`, `d137a1a0`, `291a8795`; left open in batches C and D1), DEC-220, DEC-238, P7 | SR-23 | US-021, US-198, US-201 | U, C, S
As the owner, I want a text that is meant for a document shown and copied as one, so that a mail or a table keeps its form where I paste it.
Out of scope: sending a mail; Office files.
- US-230.1 Given an `email`, letter, Markdown or prose fence, then it is a card that shows the rendered text first, with Show source (US-198.5); inside a plan it stays source (US-037.7) (C, TN).
- US-230.2 Given Copy on a reply, a card or a table, then the clipboard holds formatted text and its plain form together, and a menu beside it offers Markdown, plain text and, for a table, CSV;
  a table is copied whole, also the rows not shown (U: the forms agree; C).
- US-230.3 Given a table cell that starts with `=`, `+`, `-` or `@`, also after blanks or quotes, and is neither a plain number nor one lone sign, then every copied form puts an
  apostrophe before it, so no spreadsheet runs it (U, S: `-2+3+cmd`, `+1+1`; TN `-12.5`, `-`).
- US-230.4 Given any Copy button, then it shows a check for a moment, or says that copying failed (C).
- CAC: A11Y, TEXT.

### US-231 See JSON, notebooks and linked pictures of a reply
M2 | M | VS Code parity F-143, F-144, N-03 (left open in batches C and D1), DEC-220, P7 | SR-19, SR-22, SR-23 | US-198, US-190, US-116 | U, C, S
As the owner, I want data and pictures in a reply readable without the computer, so that I understand the answer here.
Out of scope: running cells; HTML and script outputs; a picture from the internet.
- US-231.1 Given a `json` fence that parses, then Show preview draws it as a tree that opens level by level, a page of children at a time; one that does not parse stays source with one
  line why (U: 100,000 values, nesting of 256 and 257, equal keys; C).
- US-231.2 Given a notebook fence, then a tap draws its cells by the rules of US-116.1 (C, S).
- US-231.3 Given a picture whose target is a file on the computer, then a tap reads it by the rules of US-066 and US-067 and draws it with the decoder of US-063; an address on the internet is
  never loaded and shows as a link (S: 0 requests; TN a refused path).
- CAC: A11Y, STATES, BUDGET.

## E-24 Prompt attachments (M3)

### US-103 Attach a photo, screenshot or file to a prompt
M3 | M | PM-30, UX-41, AR-46, SC-72 | SR-21, SR-24 | US-027, US-068 | U, I, E
As the owner, I want to attach a photo, a screenshot or a file from my phone to a message, so that the agent sees what I
see.
Out of scope: uploading into the project folder.
- US-103.0 Given the composer's `+` menu (Attach file, Attach photo, Mention @) or the command menu's Context › Attach
  file, then Attach photo opens the system photo picker and Attach file the system document picker; the picked item
  shows as a chip on top of the composer box (a thumbnail for images, else the name) with its size; an image also puts
  the token `[Image #N]` in the text (US-190.3), and after sending
  the chip sits inside the user bubble above the text (C). Files follow the same path, modes, name and size rules as
  images below.
- US-103.1 Given an image picked with the system photo picker (no storage permission, SR-38), when I send, then it is
  uploaded over SFTP to `${XDG_CACHE_HOME:-~/.cache}/familiar/uploads/<sessionId>/<utc-ts>-<sanitised-name>`. The
  directory mode is 0700 and the file mode 0600, and the message carries `@<absolute path>` in place of its `[Image #N]`
  token (I: path, modes, bytes equal; US-190.5).
- US-103.2 Given a name with `$(…)`, `/`, newline or 255 bytes, then the sanitised name keeps only safe characters and the
  original extension, and no command runs (S: AC2).
- US-103.3 Given an image or file of any size (DEC-150: no size limit; the CLI answers when its context cannot take it),
  then it uploads, and nothing is refused for its size. The upload shows progress ("Uploading name · 37 %") and Cancel;
  Cancel and a cut connection delete the partial file on the host (I: a 24 MiB image uploads byte-identical; TN Cancel at
  50 % leaves no file and adds nothing to the message).
- US-103.4 Given uploads older than 7 days, or a total over 200 MiB on a computer, then the oldest are deleted at the next
  connect: an upload of 6 days 23 h is kept, and one of 7 days 1 h is deleted (I, injected clock).
- CAC: A11Y, HOST, HUMAN.

## E-26 Accessibility and localisation (M3)

### US-105 Use the app in Indonesian
M3 | M | PM-49, QA-26, UX-83 | — | all M1-M2 UI stories | U, C
As an Indonesian-speaking user, I want the app in Indonesian, so that I use it in my language.
Out of scope: other languages; translating host output or transcripts.
- US-105.1 Given the device language Indonesian, then 100 % of the app strings show in Indonesian; a CI check fails on any
  untranslated string.
- US-105.2 Given dates, times and numbers, then they follow the device locale (for example `1.234,5` in id-ID), and times
  keep the zone rule of CAC-TIME.
- US-105.3 Given the pseudo-locale (+40 % length, accents) and the Indonesian locale at 200 % font, then 0 strings are
  clipped on the screens of the 5 critical journeys (C screenshots).
- US-105.4 Given "Claude Code", "Visual Studio Code" and product names, then they are not translated (glossary check).
- CAC: A11Y, TEXT.

### US-106 Pass a full accessibility audit
M3 | M | UX-77, QA-22, DEC-34 | — | all M1-M2 UI stories | C, D
As a user who relies on TalkBack or large fonts, I want every journey to work for me, so that I can use the app fully.
Out of scope: the terminal text (documented exception, DEC-34).
- US-106.1 Given the 5 critical journeys (connect, choose a project, chat with a background session, answer a card from a
  notification, browse and edit a file), then `accessibility-review` finds 0 Critical and 0 High issues, with TalkBack,
  switch access and 200 % font `[release]`.
- US-106.2 Given every Medium finding, then it is fixed or recorded with an owner and a date.
- CAC: A11Y.

## E-27 Public Android distribution (M3)

### US-107 Join the beta
M3 | M | DI-16, DI-23, PM-45, DEC-38 | SR-39, SR-40 | US-073..US-077, E-17 | I, E
As an early user, I want a beta app next to the stable one, so that I can try new builds without risking my daily app.
Out of scope: switching one installed app between channels (DEC-38).
- US-107.1 Given the beta package `com.vibeskoding.familiar.beta`, then it installs side by side with the stable app,
  shows "Familiar Beta" with a distinct badge, and keeps its own profiles and keys.
- US-107.2 Given the beta updater, then it reads only the beta manifest and accepts only the beta signing key. A
  stable-signed APK or the stable manifest is refused before install (I, AC10 variants).
- US-107.3 Given a beta and a stable install on one phone, then each app's notifications and background connection stay
  separate, and each shows its computer label (CAC-HOST).
- CAC: A11Y, HOST.

### US-108 Report a problem with a prefilled issue
M3 | M | PM-36, PM-50, DEC-33, DEC-178, DEC-179 | SR-31, SR-30 | US-081, US-210, US-212, TE-211 | U, C, E
As a user, I want "Report a problem" to prepare a GitHub issue I can review, so that I report problems without leaking my
work.
Out of scope: any automatic upload; crash SDKs (DEC-33); an entry in the session ⋮.
- US-108.1 Given Settings, About › Diagnostics, the command menu or **Report** on an error row, then the sheet opens (the row's problem selected); it lists recorded problems newest first with "None of these", a note that is optional, and "Issues are public" and "Nothing is sent from the app" (C).
- US-108.2 Given the preview is ticked and I tap **Open issue page**, then the browser opens `github.com/vibeskoding/familiar-mobile/issues/new` (no other host or path) with the fixed layout of familiar-vscode: title `[feature] cause → effect`, one field per section and the fingerprint line; the same problem gives the same fingerprint on both products (U: the shared vectors).
- US-108.3 Given an address over 6,000 characters, then nothing is cut: the whole body goes to the clipboard and can be saved as a file, and the link holds title, feature, summary and a request to paste (U: limit - 1, limit, limit + 1; ASCII, CJK, emoji, newlines). The limit is a technical safeguard: GitHub answers 414 or 500 above it (measured by familiar-vscode, 2026-12-22).
- US-108.4 Given offline, no browser or a failed clipboard, then I can save the report or copy the link, and my note is still there after a close, a resize or a fold (C, E).
- US-108.5 Given the US-081.2 canaries, then none appears in the URL, the clipboard or the file (U).
- CAC: A11Y, ADAPTIVE, LOG, STATES, TEXT.

### US-109 Let only one updater handle updates
M3 | S | DI-07, DI-29, DEC-37 | SR-40 | US-073 | U, E
As a user who installed Familiar through Obtainium, I want to choose who updates the app, so that two updaters never race.
Out of scope: other store clients.
- US-109.1 Given the installer of record is not Familiar itself, then the first update offer asks "Leave updates to
  <installer>?". Yes turns the in-app updater into check-only mode; No keeps in-app updates.
- US-109.2 Given check-only mode and a new release, then the app shows "Update available" and never creates an install
  session (I: no session).
- US-109.3 Given the installer of record is Familiar or ADB, then the question is not asked (TN).
- CAC: A11Y.

### US-110 Set up without help
M3 | M | PM-38, UX-19, R6, R-03 | — | US-010, US-011 | C, D
As a new user, I want guided setup with network help, so that I reach my first prompt alone.
Out of scope: setting up Tailscale for the user.
- US-110.1 Given the "Set up Familiar" wizard (US-010), then its Setup guide offers "Reach your computer": LAN on the same Wi-Fi, or Tailscale with a link to
  its install page. It also offers a "Test connection" step that names the failing part (network, SSH, key).
- US-110.2 Given 3 external testers on a fresh computer with Tailscale installed, then 3 of 3 reach a first prompt in 15 min
  or less, unaided (R6) `[release]`. A failure is recorded with the step where they stopped.
- CAC: A11Y, STATES.

### US-212 Preview a redacted report
M3 | L | DEC-178, DEC-179 | SR-31, SR-30 | US-210, TE-209, TE-210 | U, C
As a user, I want to see exactly what will be posted with private values hidden, so that I decide with my eyes open.
Out of scope: detecting private prose; redacting pictures (US-213).
- US-212.1 Given the preview, then it shows the title and body as they will be sent, every hidden value a labelled chip, a count by kind, and **Text to hide** for what a rule missed; **Open issue page** stays disabled until "I checked the preview and the images", and any change clears the tick (C).
- US-212.2 Given any text, typed text included, then the shared redaction classes of familiar-vscode run unchanged (their vectors pass; a difference is allowed only where the phone also hides a host) and the phone classes hide: hosts and addresses, `user@host`, key fingerprints and keys, paths and `content://` addresses, push tokens and endpoints, pairing secrets, the names this phone knows (computers, projects, session titles, device) and pasted chat lines (U: true and false positives and negatives per class).
- US-212.3 Given 200,000 hostile characters, then redaction is linear, the sheet stays responsive and the note is whole (U).
- US-212.4 Given text written to slip past a rule (terminal escapes, default-ignorable and control characters, full-width or look-alike letters,
  percent escapes, a token split over a space or a line), then every rule reads the text as it is and in its plain forms and the redactions are
  united, so normalising only adds; the secret rules run before the hidden texts and the known names; a pasted or reflowed chat line is
  recognised by 5 words in a row (U: fail-before cases of the security review of 2026-12-23).
- US-212.5 Given I type a note or a text to hide, then it is kept in memory only, never stored, and forgotten once the issue page opens (U, C).
- CAC: A11Y, ADAPTIVE, COMPACT, TEXT.

### US-213 Attach diagnostics and screenshots
M3 | M | VS Code parity "Attachments", DEC-14, DEC-179 | SR-31, SR-32 | US-108, TE-212, SPK-57 | U, C, I
As a user, I want to add the diagnostics file and pictures I have blacked out, so that the maintainer sees the problem and not my data.
Out of scope: automatic capture; automatic redaction of pictures; upload by the app.
- US-213.1 Given the sheet, then **Save a copy** writes `familiar-diagnostics.md` (environment table and recorded codes) through the system picker; cancel saves nothing and says nothing (I).
- US-213.2 Given **Add a screenshot**, then the Photo Picker (no storage permission) opens and every picture passes the blackout editor before it is listed: boxes by drag or keyboard, undo, burned into the pixels, re-encoded as PNG with no metadata, the original untouched (U: EXIF and marker bytes absent, boxed pixels black).
- US-213.3 Given a listed picture, then it reads "Check before attaching" and the sheet states that screenshots are not hidden automatically; with "Protect all screens" on it says screenshots of Familiar are blocked and links to the setting (C).
- CAC: A11Y, ADAPTIVE.

## E-29 Host OS expansion (M3)

### US-111 Use a macOS computer
M3 | M | PM-40, AR-16, DI-33, DEC-31 | SR-15, SR-21 | M1 stories, a macOS test host (DEC-31) | I, D
As a macOS user, I want the same features as on Linux, so that I can use my Mac.
Out of scope: macOS versions older than the floor recorded in the support list.
- US-111.1 Given a macOS host with Remote Login on, then the M1 demo steps of `03-milestones.md` pass:
  - the host check finds `claude` through the login shell and `path_helper`;
  - the hook runs with `shasum -a 256` in place of `sha256sum`;
  - the spool falls back from `XDG_RUNTIME_DIR` to the state directory, mode 0700 `[release]`.
- US-111.2 Given a step fails, then macOS stays "expected, untested" in the support list, and the failure is recorded
  (DEC-31).
- CAC: HOST.

### US-112 Use a Windows computer
M3 | L | PM-40, R12, DEC-31 | SR-21 | SPK-33, a Windows test host (DEC-31) | I, D
As a Windows user, I want to use Familiar with my Windows PC, if it can be supported safely.
Out of scope: WSL-only setups; Windows versions without ConPTY.
- US-112.1 Given SPK-33 passed, then the M1 demo steps pass on a Windows OpenSSH host, with PowerShell quoting, a ConPTY
  attach and the PowerShell hook twin `[release]`.
- US-112.2 Given SPK-33 failed or any step fails, then Windows is listed as unsupported, and the host check says so with
  the failing row (TN: no partial support is offered).
- CAC: HOST.

## E-30 Target SDK 37 and local-network permission (M3)

### US-113 Grant local-network access on Android 17
M3 | S | AR-10, LC-16, DEC-26 | SR-38 | SPK-34 | E
As a user on Android 17, I want to be asked for local-network access only when a LAN computer needs it, so that Tailscale
keeps working without it.
Out of scope: changing VPN behaviour.
- US-113.1 Given target API 37 and a computer with a LAN address, then before the first connect an explainer comes before
  the `ACCESS_LOCAL_NETWORK` prompt.
- US-113.2 Given the permission is denied, then LAN addresses fail with "Local network access is off" and a settings link.
  Tailscale `100.x` addresses connect if SPK-34 showed they need no grant (TP). If SPK-34 showed they do need one, they
  show the same message (TN).
- US-113.3 Given only Tailscale computers, then no prompt is ever shown.
- CAC: A11Y.

## E-31 Extra previews (M3)

### US-114 Read PDFs
M3 | M | RD-26, DEC-19, DEC-55 | SR-24, SR-45 | US-060, TE-140 | U, I, D
As the owner, I want PDFs shown page by page, so that I can read generated reports.
Out of scope: text selection, search, annotation.
- US-114.1 Given a PDF of 100 MiB or less, then it downloads to the cache and renders one page at a time at screen width,
  keeping 3 pages in memory. Exactly 100 MiB needs no confirmation; 100 MiB + 1 byte needs one (limit ± 1).
- US-114.2 Given an encrypted, truncated or malformed PDF, then "Cannot open this PDF" shows with info and hex, and the
  app does not crash. Pages render in the isolated decoder process (TE-140), with the US-063.3-.5 rules.
- CAC: A11Y, BUDGET.

### US-115 Play audio and video
M3 | M | RD-27, DEC-19 | SR-24 | US-060, SPK-35 | I, D
As the owner, I want to play media files from the project, so that I can check recordings the agent produced.
Out of scope: editing media; casting.
- US-115.1 Given MP4 (including moov at the end), MKV, FLAC or MP3, then playback starts within 3 s on LAN and seeks within
  2 s, streaming over SFTP (SPK-35 thresholds, `[release]`).
- US-115.2 Given an unsupported codec, then "Not supported on this device" shows with info. Leaving the screen stops
  playback and closes the SFTP handle (I: 0 open handles).
- CAC: A11Y.

### US-116 Read notebooks
M3 | M | RD-30 | SR-23 | US-062 | U, C
As the owner, I want `.ipynb` notebooks shown as cells, so that I can read data work.
Out of scope: running cells; HTML or JS outputs.
- US-116.1 Given a notebook, then Markdown cells render with the US-021 rules, code cells show highlighted, and outputs show
  only text and PNG. HTML and JS outputs show as "Output not shown (HTML)".
- US-116.2 Given invalid notebook JSON or a notebook over 1 MiB, then the source view shows with a note (limit ± 1 byte).
- CAC: A11Y, TEXT.

### US-117 Zoom and pan images
M3 | S | RD-22 | SR-24 | US-063 | C, D
As the owner, I want to pinch-zoom images, so that I can read details in screenshots.
Out of scope: image editing.
- US-117.1 Given an image, then pinch and double-tap zoom up to 8× (Proposal P-16). Detail tiles are decoded for the
  visible region only, and PSS stays within NFR-R1 at maximum zoom on a 50 MP image `[release]`.
- CAC: A11Y, BUDGET.

### US-154 See Mermaid diagrams as pictures
M3 | M | RD-17, DEC-143, OB-22 | SR-22 | US-021, US-062, SPK-52 | U, C, S
As the owner, I want a fenced `mermaid` block drawn as a diagram with a switch to its source, so that architecture notes
and plans read as pictures.
Out of scope: Mermaid inside HTML files (the HTML preview keeps JavaScript off, DEC-13); editing diagrams; any other
diagram language. Owner feedback 2026-12-22 (SC-100 diagram viewer; the block in SC-15 and SC-31). The milestone is
proposed: it waits for the owner's risk call (OB-22) and for SPK-52.
- US-154.0 The renderer is Mermaid 12.4.1, the version familiar-vscode ships (DEC-171), and the block is the box of US-202 with the one header of US-198.5.
- US-154.1 Given a fenced `mermaid` block in a chat message or a Markdown file, then it is one block with Show source / Show
  preview (US-198.5) and a Copy button that copies the source, not the picture. The default is Preview when the source parses. A
  block of any other language is untouched (TN) (C).
- US-154.2 Given a source that does not parse, then Source shows with the one-line "Diagram error: <message>" of at most
  140 characters and no preview (U, C).
- US-154.3 Given a small, plain diagram of a measured kind (at most 50 lines or statements, 3,000 characters, 300 in one line, 80 links, 8 `&`, 10 line breaks and
  tags in labels, 400 words of any kind, separated by spaces or punctuation; no directive, front matter, `@`, formula (four `$`), control character or character
  written as a reference (`&dollar;`, `&#36;`, `#36;`); styles that only paint, with whole dashes), then it draws without a
  tap. Given any other source, a kind that is not measured (gantt, packet, block and every unknown one), or a source that took more than 500 ms to draw before
  (PP-26), then the block shows why with "Show preview", and it is neither parsed nor drawn until it is tapped (U: an ordinary diagram of each measured kind, limit
  ± 1, each setting that asks). No diagram is refused for its size: the renderer's own limits (50,000 characters, 500 links) are lifted (DEC-191; U, C: 600 links and
  60,000 characters draw). A YAML alias in its front matter or data is refused where the renderer reads it, and shows the error and the source as it was written (U:
  25 aliases of aliases fail at once, also joined by a directive; TN an anchor, `&` and `*` in a label). A drawing that was tapped shows Cancel, which ends the
  renderer's process (I).
- US-154.4 Given a preview, then zoom and pan stay inside its box: pinch, drag, and Ctrl or Cmd with the wheel; a plain
  wheel scrolls the page; +, − and 0 act only inside the focused box. The box is 120 to 320 dp high and zooms up to 8×.
  A tap or Enter opens the full-screen viewer (SC-100) with zoom out, zoom in, fit and Close. The box is named "Diagram,
  <type>. Press Enter to open it full screen" (C).
- US-154.5 Given the app theme changes, then the diagram redraws in the matching light or dark theme (C).
- US-154.6 Given a hostile source (a script in a label, HTML labels, click callbacks, a remote image, a `javascript:`
  link), then nothing executes, no request leaves the phone, and no intent or navigation starts; the renderer ships
  inside the app and nothing is downloaded (S: the LAN-canary run of SPK-52; TE-182).
- US-154.7 Given the last diagram has been drawn, then the renderer's isolated view is gone within 30 s (I: 0 leftover
  processes; TE-182).
- CAC: A11Y, STATES, BUDGET.

### US-202 See draw.io, Excalidraw and SVG blocks as pictures
M3 | M | VS Code parity F-143, F-145, DEC-171, DEC-173, OB-22 | SR-22, SR-23 | US-154, SPK-52, TE-182 | U, C, S
As the owner, I want a drawing in a reply shown as a picture, so that I can read a design without the computer.
Out of scope: editing; drawings that are files on the computer; draw.io stencil libraries; Excalidraw's own fonts.
- US-202.1 Given a `drawio` or `excalidraw` fence (also `xml` or `json` with that content) or an `svg` fence, then it is one box with Show source / Show preview (US-198.5), Copy
  source and full screen; a draw.io file with several pages has a page picker; the picture follows light and dark (C).
- US-202.2 Given a source of another format or a broken one, then the source shows with one line "Diagram error: …" or stays a code block (TN) (U, C).
- US-202.3 Given a drawing past its size or time budget (a compressed page that inflates to 40 MB, millions of lines), then "it is too large to draw" shows
  with the source and the app stays responsive (U, S).
- US-202.4 Given scripts, event handlers, `javascript:` or remote references, `foreignObject` or external hrefs, then nothing runs, nothing is fetched and no
  link opens (S: the LAN-canary run of US-154.6).
- CAC: A11Y, STATES, BUDGET.

### US-203 Read math as formulas
M3 | M | VS Code parity F-139, DEC-172, OB-22 | SR-23 | US-021, SPK-52, TE-182 | U, C, S
As the owner, I want formulas in a reply typeset, so that I can check them.
Out of scope: editing formulas; chemistry and drawing packages.
- US-203.1 Given `$…$`, `\(…\)`, `$$…$$`, `\[…\]` or a `math` fence, then the formula is typeset offline; money ("$5 and $10"), code and `\$` stay text
  (U: true and false cases, C).
- US-203.2 Given TeX that cannot be read or a macro that expands without end, then the source shows with the error and the app stays responsive (TN) (U, S).
- US-203.3 Given a formula, then it can hold no link, image or raw attribute, and it cannot grow past the message column without scrolling (S, C).
- US-203.4 Given formulas that would produce more than the budget of one drawing (2,000 table cells, 30,000 elements or 20,000 macro tokens, counted while
  typesetting, however the source reaches them) or a source of more than 8,000 characters, then typesetting stops and the source and the reason show;
  2,000 cells and 8,000 characters are typeset, and ordinary macros with parameters are too (limit, limit + 1; TP and TN) (U, C).
- CAC: A11Y, TEXT, BUDGET.

## E-37 Full-text transcript search (M3)

### US-104 Search session transcripts by text
M3 | L | UX-50, AR-31 | SR-21, SR-19 | US-020, US-095 | U, I, E
As the owner, I want to search the text of all sessions, so that I find last week's conversation.
Out of scope: regex search; searching file contents.
- US-104.1 Given a query of 2 or more characters, then the host searches transcripts with the first tool found (`rg`,
  `git grep` or `grep`). Results show the session, a snippet and the time, newest first. A 1-character query does not
  search (limit).
- US-104.2 Given the bounds of 1,000 results, 2 MiB of output and a 10 s timeout, then the search stops at each bound and
  shows "More results not shown". Cancel closes the channel, and 0 search processes remain on the host (I).
- US-104.3 Given a query with `$(…)`, quotes or a leading `-`, then it is searched literally and no command runs (S: AC2).
- US-104.4 Given a result, when I tap it, then the chat opens at the matching message.
- CAC: A11Y, STATES, TEXT, TIME.

## M4 and Later stories: not Ready by design

**Waiver (orchestrator decision, 2026-12-21; the owner may undo):** the stories below are **not Ready by
design**. US-125 and US-126 left this table for E-36 (M2) with full ACs, after owner requirement 8, and US-119 left it for E-09 (M1) by DEC-198, so 8 remain. Their
acceptance criteria are written when the story is scheduled (DoR R2). Until then each row states the
outcome that the full criteria must prove. No story here may start before its full ACs pass DoR.

| ID | Epic | Milestone | Story | Outcome the full ACs must prove | Aspects / SR | Dependencies and gates | Levels | Size |
|---|---|---|---|---|---|---|---|---|
| US-118 | E-40 | Later | Allow once from a notification | Offered only when the full command fits the notification; keyguard plus biometric | UX-58 B, SEC-14 B / SR-09 change | **Counsel L-03 and DEC-45**; usability test UX R-01 (4 of 5 deny both dangerous prompts) | U, E, S | M |
| US-120 | E-32 | Later | Share text or a link into the composer | Fills the composer, never sends (SR-37) | PM-31 / SR-37 | E-32 counsel gate (plan-tl) | C, E | S |
| US-121 | E-32 | Later | Save and reuse prompts | Inserted as text only on a tap; never scheduled or sent automatically | PM-32, LC-28 | **Counsel L-03 and DEC-45** | U, C | S |
| US-122 | E-33 | Later | Share groups, aliases and archive with Familiar for Visual Studio Code | Host file `~/.config/familiar/state.json`, last-writer-wins per entry | PM-24, AR-35 | E-33; `familiar-vscode` change | U, I | L |
| US-123 | E-33 | Later | Ask Visual Studio Code to send a panel session to the background | The session continues on the phone with the same id | UX-32 C | OB-12 | I, E | L |
| US-124 | E-34 | M4 | Chat with my computer from an iPhone | The M1 demo steps on iOS | PM-47, DI-46, AR-42 | DEC-20, DEC-62, OB-11 | E, D | epic-level |
| US-127 | E-41 | Later | Pair by QR code from the computer | The fingerprint arrives in the QR; no TOFU sheet is needed | UX-08 C, SEC-09 B | host-side generator | I, E | M |
| US-128 | E-41 | Later | Import an existing private key | Software-wrapped key with a warning; never exportable | SEC-04 B / SR-02 | DEC-10 | U, I | M |

E-35 (second agent adapter) has no user story until its spike. It is gated on counsel L-03 and DEC-45 (`04-epics.md`).

## Summary

### Stories per epic and milestone

| Epic | M1 | M2 | M3 | M4 / Later | Total |
|---|---|---|---|---|---|
| E-03 Connection and profiles | 7 (US-001, 003-007, 009) | | | | 7 |
| E-04 Host onboarding | 4 (US-010-012, 228) | | | | 4 |
| E-05 Hooks with consent | 4 (US-013-016) | | | | 4 |
| E-06 Session list | 4 (US-017-019, 195) | | | | 4 |
| E-07 Chat view | 7 (US-020-024, 134, 140) | | | | 7 |
| E-08 Composer | 5 (US-027-031) | | | | 5 |
| E-09 Dialog cards | 10 (US-034-040, 119, 129, 135) | | | | 10 |
| E-10 Terminal | 3 (US-041-043) | | | | 3 |
| E-11 Directory picker | 4 (US-044-047) | | | | 4 |
| E-12 Continuation | 6 (US-049-053, 136) | | | | 6 |
| E-13 Notifications | 5 (US-054-058) | | | | 5 |
| E-14 Files and preview | 12 (US-026, 059-068, 141) | | | | 12 |
| E-15 App lock | 2 (US-071, 072) | | | | 2 |
| E-16 Self-update | 5 (US-073-077) | | | | 5 |
| E-18 Settings and privacy | 8 (US-078-082, 210, 211, 240) | | | | 8 |
| E-20 Text editing | | 4 (US-083-086) | | | 4 |
| E-21 Rich formats | | 5 (US-087-091) | | | 5 |
| E-22 Changes view | | 1 (US-092) | | | 1 |
| E-23 Organisation | | 9 (US-093-099, 142, 149) | | | 9 |
| E-25 Multi-host and import | | 4 (US-002, 008, 100, 101) | | | 4 |
| E-36 Adaptive layouts | | 8 (US-125, 126, 130-133, 137, 138) | | | 8 |
| E-38 Permission mode | | 1 (US-102) | | | 1 |
| E-39 Extras | | 14 (US-025, 032, 033, 048, 069, 070, 139, 143, 144, 146, 150, 151-153) | | | 14 |
| E-42 Agents, context, workflows | | 3 (US-145, 147, 148) | | | 3 |
| E-44 Parity with Familiar for Visual Studio Code 2.0 | | 69 (US-155-194, 196-201, 204-209, 214-227, 229-231) | | | 69 |
| E-24, E-26, E-27, E-29, E-30, E-31, E-37 | | | 20 (US-103-117, 154, 202, 203, 212, 213) | | 20 |
| E-32, E-33, E-34, E-40, E-41 | | | | 8 (US-118, 120-124, 127, 128) | 8 |
| **Total** | **86** | **118** | **20** | **8** | **232** |

Platform epics E-01, E-02, E-17, E-19 and E-35 carry technical items only (`04-epics.md`). E-28 is mostly TE; its
user-visible part is US-079.

Story sizes (mid points S 0.4, M 1.0, L 2.25 ideal days):
- M1, 86 stories = 22 S, 46 M, 18 L ≈ 95.3 d mid (US-119, moved from Later by DEC-198, US-228 and US-240 added on 2026-12-25; US-140 grew from S to M for the sticky prompt, 2026-12-22; US-195, the status icon, added 2026-12-23; US-210, the problem record, and US-211, its switch, 2026-12-23);
- M2, 118 stories = 43 S, 71 M, 4 L ≈ 97.2 d mid (US-227, US-229, US-230 and US-231 added with the parity audit of 2026-12-25; recounted from `tools/sizes.py` on 2026-12-23; US-226 added with parity batch C on 2026-12-24; US-214..US-225 added with parity batches B4 and B6; US-205..US-209 added with parity batch B5) (US-149 and US-150 added on 2026-12-21 for prototype screens SC-57 and
  SC-89..SC-95; US-151..US-153 from the owner feedback of 2026-12-22; US-155..US-173 from the parity diff of 2026-12-22 and US-174 from the shell-mode
  requirement of 2026-12-22 and US-175 from the no-limits rule of 2026-12-22 and US-176 from the floating-layout requirement of 2026-12-22 and US-177..US-182 from the decision-digest request of 2026-12-22 and US-183..US-187 from the parity batch A of 2026-12-22 (sweep 3, H-01, H-06, H-10..H-13) and US-188..US-193 from the parity batch B (sweep 3, H-03, H-04, H-05, H-07, H-14) and US-194 from parity batch B1 (DEC-164) and US-196 and US-197 from parity batch B2 (2026-12-23, DEC-166, DEC-167) and US-198..US-201 and US-204 from parity batch B3 (2026-12-23, DEC-168..DEC-173), sizes not yet verified by the tech lead, IS-06);
- M3, 20 stories = 3 S, 14 M, 3 L ≈ 21.95 d mid (US-154 added 2026-12-22; US-202 and US-203, and US-212 and US-213 with US-108 grown from S to M for problem reports, on 2026-12-23).

The milestone sums in `04-epics.md` add the P TEs and the spike boxes to these (`04-epics.md` §2 sizing rule).

### Proposals register (DoR R8)

Each value is a proposal until its owner role ratifies it, before the story that uses it is Ready.

| ID | Value | Used in | Owner role to ratify |
|---|---|---|---|
| P-01 | Withdrawn 2026-12-22 (DEC-150): no limit on addresses per computer | US-008.4 | plan-pm |
| P-02 | Host check re-run 10 s or less on LAN | US-011.7 | tech lead |
| P-03 | Withdrawn 2026-12-22 (DEC-150): no message size limit; chunks of 64 KiB, progress above 256 KiB | US-027.4 | plan-pm with tech lead |
| P-04 | Hook event size cap 256 KiB | US-034.5 | security with tech lead |
| P-05 | 10 s window before "needs the terminal" | US-039.1 | tech lead (after SPK-01) |
| P-06 | Approval log cap 10,000 entries | US-040.2 | plan-pm |
| P-07 | Detach after 2 min without input | US-052.1 | plan-pm with UX |
| P-08 | Preview read timeout 30 s | US-065.2 | tech lead |
| P-09 | Clipboard clear after 30 s on API 31-32 | US-072.3 | security (only if the DEC-51 fallback applies) |
| P-10 | Update manifest body cap 64 KiB | US-073.6 | tech lead |
| P-11 | CSV delimiter tie resolves to `,` | US-089.1 | plan-pm |
| P-12 | Withdrawn 2026-12-22 (DEC-150): no query length limit | US-095.1 | plan-pm |
| P-13 | Battery 3 %/h or less with 2 computers | US-101.2 | QA with tech lead |
| P-14 | Withdrawn 2026-12-22 (DEC-150): no attachment size limit; progress and Cancel | US-103.3 | plan-pm |
| P-15 | Superseded 2026-12-23 (DEC-179): nothing is cut; the link is limited to 6,000 characters and a longer report goes to the clipboard | US-108.3 | tech lead |
| P-16 | Image zoom up to 8× | US-117.1 | UX |
| P-17 | Metric targets marked "Proposal" in `01-product.md` §8 | north star, time to first prompt, crash-free days, update reach | plan-pm, with the owner at the M1 demo |
| P-18 | No interactive control within 24 dp of a fold in tabletop posture | US-130.2 | UX (tune on the foldable emulators, SPK-40) |
| P-19 | New session shows Working within 5 s on LAN | US-030.1 | tech lead |
| P-20 | CSV cell editing up to 5 MiB (5,242,880 bytes) and 10,000 rows, whichever is reached first (shown by the accepted prototype; recorded in DEC-117) | US-090.3 | plan-pm with tech lead |
| PP-21 | Bookmarks opened from a session list that session's bookmarks oldest first (transcript order); the prototype builds newest first for every scope | US-165.1 | plan-pm with UX |
| PP-22 | Context ring shown from 50 % used; the setting runs 0 to 90 % | US-161.1 | plan-pm |
| PP-23 | A long user message clamps to 4 lines on compact and 2 lines from 600 dp | US-166.3 | UX |
| PP-24 | A holder heartbeat older than 10 min counts as stale | US-159.3 | tech lead |
| PP-25 | In a session several clients attach to, keep the shared draft and show a "typed elsewhere" notice; send Ctrl+U before a paste only when the last user record has no reply and no interrupt marker (the extension side's recommendation, DEC-147) | US-159.4 | security with tech lead (RK-30, SPK-50) |
| PP-26 | Mermaid draws without a tap only a small, plain diagram of a measured kind (50 lines, 3,000 characters, 80 links; the whole rule in SPEC "Mermaid blocks", shared with familiar-vscode); everything else, and a source that took more than 500 ms before, asks (measured in the prototype, DEC-191) | US-154.3 | tech lead (after SPK-52) |

Ids `PP-nn` are plan proposals made from round 9 on; the prototype's own parity items are always written "PARITY P-nn".

### Owner requirement coverage

| # | Requirement | Stories |
|---|---|---|
| 1 | Connection and profile management | US-001, 003-016, 071, 002, 008, 100, 101 |
| 2 | Choosing and switching a directory | US-044-047, 030, 048, 099 |
| 3 | Seamless chat with background sessions, including sessions started in Visual Studio Code | US-017-024, 027-031, 034-043, 049-053, 129, 025, 032, 033, 102 |
| 4 | Local notifications | US-054-058, 101 |
| 5 | Files: preview every type by content, edit text, render and edit HTML and CSV | US-026, 059-068, 069, 070, 083-091, 092 |
| 6 | Auto-update outside the stores | US-073-077 |
| 7 | Like VS Code but for prompting | `01-product.md` §6 capability map: US-032 (command menu), US-143 and US-150 (the computer's setup), US-069 (Quick Open), US-092 (Source Control view), US-100 (multi-root), US-041 (terminal), US-078 (settings), US-126 (keybindings), US-133 (split editor); parity with the extension's 2.0 chat panel: US-155-173 and US-205-209 (E-44), plus US-151 (side question) and US-152 (add folder) |
| 8 | Big screens: foldables and tablets with proper layouts | M1: CAC-ADAPTIVE on every UI story, US-134, 135, 136, plus US-027.5, US-035.7, US-041.5-.7. M2: US-125, 126, 130, 131, 132, 133, 137, 138. LS trace below |

### Large-screen aspect coverage (LS-01..LS-35, `aspects/ux-large-screens.md`)

| LS | Their milestone | Covered by |
|---|---|---|
| LS-01, LS-02, LS-03, LS-22, LS-27, LS-35 | M1 | CAC-ADAPTIVE (a), (b), (c), (h), (i), (j); LS-35 also US-134.5 |
| LS-04 | M1 (hand-rolled), M2 (scaffold) | CAC-ADAPTIVE (d), US-134.4; US-125.3 |
| LS-05, LS-06 | M1 (Sessions sidebar, DEC-69), M2 (others) | US-134 (DEC-63); US-125.1 |
| LS-07 | M2 | US-133 (70/30 support pane) |
| LS-08 | M2 | US-137 (terminal beside chat when the chat keeps 400 dp and the terminal 560 dp, about 960 dp of main width) |
| LS-09 | M1, M2 | US-135 (inline card and sticky bar); US-130.3, US-133.3 |
| LS-10 | M1, M2 | CAC-ADAPTIVE (e), US-134.3; US-130 |
| LS-11, LS-12 | M2 | US-130 (tabletop, book) |
| LS-13, LS-14 | M1 | US-136 (incl. process death, AR-53) |
| LS-15 | M1 | US-041.5; US-137.2 |
| LS-16, LS-17 | M1 | CAC-ADAPTIVE (f), (g); US-136.4; US-131 (M2 performance) |
| LS-18, LS-19 | Later (M3 in the LS file) | Deferred: `03-milestones.md` §10 |
| LS-20 | M1 | US-027.5 (DEC-64) |
| LS-21 | M1 | CAC-ADAPTIVE (h); US-041.6 |
| LS-23 | M1 basic, M2 app shortcuts | CAC-ADAPTIVE (h); US-126 |
| LS-24 | M1 | US-035.7; US-126.3 |
| LS-25 | M1 | US-041.7; US-126.4 |
| LS-26 | M1 basic, M2 hover/zoom, M3 cursors | CAC-ADAPTIVE (i); US-132; cursors and scrollbars deferred (§10 of 03) |
| LS-28 | M1 test, M2 fix | US-027.8 (a failure becomes an M2 bug story) |
| LS-29 | M2 in-app, M3 cross-app | US-138; the rest deferred (§10 of 03) |
| LS-30 | M0 spike | SPK-39 (plan-tl); used by US-134 and US-125.3 |
| LS-31 | M2 | US-125.2 |
| LS-32, LS-34 | Later (M3 in the LS file) | Deferred: `03-milestones.md` §10 |
| LS-33 | Rejected | Non-goal (no picture-in-picture) |

### Security requirement coverage (M1-M2)

| SR | Stories | SR | Stories |
|---|---|---|---|
| SR-01-03 | US-003 | SR-24 | US-063, US-065, US-061 |
| SR-04, SR-05 | US-004, US-006 | SR-25 | US-060 |
| SR-06 | E-03 TE (no forwarding code) | SR-26 | US-041 |
| SR-07 | US-071 | SR-27 | US-021, US-034 |
| SR-08 | E-15 TE | SR-28 | US-067, US-045, US-086 |
| SR-09 | US-054 | SR-29 | US-083, US-085, US-090 |
| SR-10 | US-034 | SR-30 | US-073, US-080 |
| SR-11-13 | US-035, US-036, US-037, US-102, US-163 | SR-31 | US-081, US-151, CAC-LOG |
| SR-14 | US-013, US-015 | SR-32 | US-072, US-042, US-066 |
| SR-15, SR-16 | US-016 | SR-33 | US-003, US-019, US-072 |
| SR-17 | US-043, US-205 | SR-34 | US-005, US-027, US-041 |
| SR-18 (confirmation part; the bypass clause is superseded by DEC-73) | US-037, US-129, US-102 | SR-35 | US-042 |
| SR-19 | US-066, US-011, US-031, US-069, US-152 | SR-36 | US-035.5 |
| SR-20 | US-027, US-159 | SR-37 | US-002, US-068 |
| SR-21 | US-011, US-030, US-045, US-152, US-155 | SR-38 | US-056, US-074 |
| SR-22 | US-087, US-088 | SR-39, SR-40 | US-076, US-077, US-075 |
| SR-23 | US-021, US-062 | SR-41 | E-17 TE |
| SR-42 | US-040 | SR-43 | CAC-HOST |
| SR-45 (M1 by DEC-55) | US-063, US-114, TE-140 | | |
| SR-44 | US-018, US-020, US-082, US-084 | | |

Abuse cases:

| Abuse case | Stories |
|---|---|
| AC1 | US-035.4 |
| AC2 | US-030, US-045, US-093, US-103, US-104 |
| AC3 | US-043 |
| AC4 | US-027 |
| AC5 | US-004, US-006 |
| AC6 | US-054 |
| AC7 | US-035.5 |
| AC8 | US-065 |
| AC9 | US-087, US-088 |
| AC10 | US-076, US-107 |
| AC11 | US-016 |
| AC12 | US-035.4, US-038 |
