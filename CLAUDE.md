# Familiar for Mobile — project instructions

Familiar for Mobile (bundle id `com.vibeskoding.familiar`) is a Termius-style SSH
client focused on prompting. The user's own, unmodified `claude` CLI runs on the user's computer; the phone shows a chat
view built from the session transcript, approval and question cards, a terminal fallback, and a file explorer. Kotlin +
Jetpack Compose on Android first; the code is laid out for Kotlin Multiplatform so iOS can follow. Open source, MIT,
copyright "Vibeskoding". The plan lives in `docs/plan/` (start with `03-milestones.md` and `04-epics.md`); "MVP" is only an alias of milestone M2.

Never hard-code an absolute path of this checkout in any file; the folder may be renamed.

## Engineering standards (owner rule, 2026-12-21: applies to every line of code)
Every piece of code (UI, business logic, adapters, host scripts, build logic, tests) must be **reusable, tested, built
on standard design patterns, free of bad logic, bad schema and zombie processes, and optimized**. A task is not done
until each rule below holds and its gate passes. These rules add to the working agreement in `~/.claude/CLAUDE.md`
(Engineering quality), they do not replace it.

### 1. Reusable
- Layers, one responsibility each, dependencies pointing inward only:
  UI (Compose) → presentation (state holders) → domain (use cases, pure models) → data (repositories) → adapters
  (SSH, SFTP, Keystore, notifications, foreground service, file system, update installer).
- `shared` (Kotlin `commonMain`) holds domain models, parsers, state machines and the host protocol, with **no Android
  or JVM imports**; platform code lives in `androidMain` (later `iosMain`) behind interfaces defined in `shared`.
- Compose components are stateless and take state and events as parameters (state hoisting); styling comes from our
  own design tokens, never from hard-coded values.
- Search for an existing module before writing a new one. Duplicated logic is extracted, not copied.

### 2. Standard design patterns (use the established one, name it in the code review)
| Concern | Pattern |
|---|---|
| Screens | Unidirectional data flow / MVVM: immutable UI state, events in, state out (official Android architecture guidance) |
| Host and agent access | Ports and adapters (hexagonal): `AgentHost` interface, Claude Code adapter first (agent-adapter seam) |
| Data access | Repository |
| Connection, session, hook lease, update lifecycle | Explicit finite state machines with sealed states and exhaustive `when` |
| File renderers and editors | Strategy, selected through a registry keyed by detected content type |
| Streams | Kotlin `Flow` (observer); cold by default, shared only when measured to be needed |
| Wiring | Constructor injection; the DI mechanism is chosen with `dependency-evaluation` (manual DI is the baseline) |
| Errors | Typed results (sealed error types); exceptions only at adapter boundaries, never swallowed |

### 3. Tested
- Tests are written with the code: unit tests for every public function of `shared`, domain and data; integration tests
  against the fake host (sshd container + `claude` stub, image pinned by version and digest); UI tests for every screen
  state (empty, loading, error, offline, reconnecting, stale, content); E2E on a real device for the flows in
  `docs/plan/03-milestones.md`.
- Cover edge cases: empty, null, limit ± 1, Unicode/RTL/emoji, time zones, huge inputs; and true and false positives
  and negatives for anything that validates, matches, filters or authorises (approvals, host keys, signatures, content
  detection, search).
- Every bug fix starts with a test that fails before the fix.
- Coverage gate on `shared`, domain and data (threshold set in `docs/plan/` by the tech lead); a coverage number never
  replaces asserting behaviour.
- Tests are deterministic: no sleeps, no real network outside the fake host, injected clocks and dispatchers.

### 4. No bad logic
- Kotlin compiler warnings are errors; static analysis (formatter, linter, complexity limits, Android Lint) runs as a
  gate with zero findings, or a written, reviewed suppression with a reason.
- No `!!`, no unchecked casts, no `GlobalScope`, no blocking calls on the main thread (StrictMode on in debug builds),
  no magic numbers (named constants with units), no dead or commented-out code, no flag arguments.
- Every `when` over a sealed type is exhaustive without `else`. Every input from the host, a file, a transcript, a hook
  event or an update manifest is untrusted: validated, size-capped and parsed defensively.
  Owner exception (2026-12-22): no artificial limits on user-facing data (names, labels, texts, answers); a safeguard on untrusted
  host input stays only as a technical safeguard with a stated reason (for example the JSON nesting depth of 256).
- Every task diff is reviewed by another role (`code-change-review`); security-sensitive code also gets
  `secure-code-review`.

### 5. No bad schema (whenever local persistence needs SQLite)
- The SQLite library is chosen with `dependency-evaluation` (KMP-capable); the schema is designed with `schema-design`
  and reviewed by `database-engineer`.
- Normalised (3NF) unless a measured access pattern justifies otherwise, recorded in a decision record. Every table
  has a primary key; foreign keys are enforced; `NOT NULL` and `CHECK` constraints encode invariants; types are explicit.
- Every query used by the app has an index that serves its `WHERE`/`ORDER BY`, proven by an `EXPLAIN QUERY PLAN` test.
  No unbounded queries: paginate or stream.
- Multi-statement writes run in one transaction. WAL mode. Versioned migrations, each tested on a database built at the
  previous version; no data loss on upgrade.
- Secrets never go into SQLite (keys live in the Android Keystore).

### 6. No zombie processes, leaks or orphans
- On the phone: every coroutine runs in a structured scope tied to a lifecycle (ViewModel, service, connection); every
  SSH session, channel, SFTP handle, socket, stream and file is closed in `use {}` or an equivalent `finally`; the
  foreground service stops as soon as no session needs it; every listener, callback and timer is unregistered.
  Leak detection runs in debug builds.
- On the host: every remote command runs with a timeout and in its own process group, and is ended when the channel
  closes or the phone disconnects (no orphan `tail -F`); hook scripts exit within their stated time budget; nothing
  Familiar starts outlives its purpose.
- Integration tests assert zero leftover processes on the fake host after every test and after a forced disconnect.

### 7. Optimized
- The lightest runtime footprint is the top non-functional priority. The budgets in `docs/plan/02-architecture.md`
  (RAM foreground and background, idle CPU, battery per hour, cold start, frame time, APK size) are gates on a real
  device; a regression fails the change.
- State the time and space complexity of non-trivial code; nothing quadratic or worse on unbounded input; stream or page
  transcripts, files and listings instead of loading them whole; caches have size caps.
- Release builds use code shrinking and baseline profiles; Compose state is stable and lazy lists have keys.
- No new runtime dependency without a recorded comparison of at least two candidates (fit, maintenance, licence,
  size and RAM impact). Shipped licences: MIT, BSD, Apache-2.0, and ISC (owner decision, 2026-12-24); others only after
  an owner decision.

### 8. Every screen size (owner rule, 2026-12-21)
- Phones, foldables and tablets are all first-class. Every screen is specified, built and tested at the compact,
  medium and expanded window widths, in portrait and landscape, folded and unfolded, in split-screen and freeform
  windows, and with a hardware keyboard and a mouse or trackpad.
- Layouts adapt by window size class, never by device type. They never letterbox, never lock orientation, and keep
  their state across resizes, folds and configuration changes. Content never sits across a hinge.
- The large-screen layouts and gates are defined in `docs/plan/` (see the large-screen aspects and stories).

## Product and security rules (from the plan; must hold everywhere)
- Never read, store, print or relay Claude credentials or tokens; never offer a Claude login. The user's own
  unmodified `claude` binary does the work. Every prompt and every approval comes from a person.
  Owner exception (2026-12-24): the app may send `/compact` by itself while the auto-compact setting is on (default on).
- Clean room: never open the code of Anthropic's VS Code extension, CLI or SDK; use public docs only. Our own UX, names,
  copy and icons.
- Trademarks: no "Claude", "Claude Code" or "Anthropic" in product names, ids, prefixes or icons; plain-text "works with
  Claude Code" only; no spark or asterisk shapes; no terracotta `#D97757` or cream palette.
- Approvals: full verbatim tool input with control and bidi characters made visible; biometric for every approval;
  signed answers; the hook never blocks the computer user and never adds permission rules.
  Owner exception (2026-12-24): a rule the person picks through "Always allow" is the one permission rule the app may add.
  Only the CLI's own suggestions are offered, the card shows the exact rule and where it is saved, none is preselected,
  and the biometric is still required.

## Commits and releases
- Commits are authored `ifundeasy <ifundeasy@gmail.com>`, small and descriptive (imperative subject, body explaining
  why), with **no** Claude/AI `Co-Authored-By` trailer and no "Generated with" line.
- Never commit secrets, keystores, `.env`, `*.apk`, `*.aab`, build output, `.cache/`, `trash/`.
- Never push, tag, publish a release or change a GitHub setting without the owner's explicit go for that action.

## Housekeeping (owner rule, 2026-12-25)
Keep this project free of its own leftovers. Clean up without asking, adapting to the situation:

| When | What to remove |
|---|---|
| After every integration round | Merged and clean worktrees (copy `.claude/agent-memory` out first); superseded APKs (keep the published one and the one an upgrade test needs) |
| A task or agent that owns scratch has finished | Its review and acceptance copies in `.cache/`; containers and emulators it started |
| Free disk below 50 GiB, before a heavy build | All of the above, plus build output of idle worktrees |
| Dead Claude sessions of this workspace appear | Delete them for good (`ccrew sessions list`, then `delete`), and report which |

Never remove, and ask instead: live sessions; anything a running process or agent uses; unmerged or uncommitted work;
files this project's own work did not create.
