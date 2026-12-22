# FH-002 The `claude` stub: Node, one worker process per job, scenarios as data

Status: Accepted, 2026-12-21. Decider: devops-platform-engineer (delegated). Related: TE-07, SPK-12, TE-130, TE-39, TE-40, `02-architecture.md` 4.1 and 5.

## Context
TE-07 extends the familiar-vscode `fake-claude.js` (a single script that keeps rows in a JSON file) with `--version`, `logs`, `respawn`, a
transcript writer, hook firing, scripted scenarios and a fake `attach` TUI. A real background job is a process of its own that outlives the
ssh session, writes a transcript, waits on hooks and dialogs, and answers `attach` on a terminal.

## Options
| Option | Trade-off | Cost |
|---|---|---|
| A. Node, a detached worker per job, a Unix socket for `attach`, scenarios as JSON | Reuses the language of familiar-vscode and of the conformance reference; real processes, so the zero-leftover oracle has something to catch; the image needs a `node` binary | Medium |
| B. POSIX `sh` only | No runtime in the image; JSON, UUIDs and a TUI state machine in `sh` are fragile and untestable | High |
| C. Keep the single-script, state-file design | Smallest; no process lifecycle, so a leftover process or a dialog race cannot occur and cannot be tested | Low, but misses TE-07 and TE-132 |

**Recommendation: A.** The point of the fake host is to have the same process lifecycle problems as the real one.

## Decision
- **Verbs** (only the documented ones Familiar uses): `--version`, `agents [--json] [--all]`, `--bg [--name=<n>] -- prompt`, `--resume <id> --bg [--name=<n>] [-- prompt]` (the name is one element; the value is everything after the first `=`), `attach`, `logs`,
  `stop`, `respawn`, `rm`. Output formats of `--version` and `--bg` are those recorded in SPK-12 (CLI 2.1.348).
- **Worker.** `--bg` writes a job record and starts `claude __worker <id>` detached (own session, no stdio). It plays scenario turns, serves
  `attach` over a Unix socket, and ends on SIGTERM (`stop`), on a lifetime cap (`FAKE_CLAUDE_MAX_LIFETIME_S`, default 900 s), never on a client
  disconnect. On stop it kills running hooks with their process group, clears timers and removes the socket.
- **No `FAMILIAR_RUN` in the worker.** A job is the user's, not Familiar's, so the worker environment is an allow-list that drops `FAMILIAR_*` and `SSH_*`.
  Assumption (not verified against the real CLI): the real supervisor does not pass the caller's environment either. If it does, the oracle must name the
  commands by marker, not the jobs.
- **Scenario choice** is the environment, then the `scenario` control file, then `echo`; never the prompt, so the phone's text reaches `received.txt`
  and the transcript untouched. A scenario is a validated JSON script (ops `say`, `tool`, `ask`, `plan`, `compact`, `sleep`, `numbered`); time is
  scaled by `FAKE_CLAUDE_TIME_SCALE` (0 = no waiting) and ids and timestamps are repeatable with `FAKE_CLAUDE_SEED`.
  Shipped: `echo`, `approve-rm`, `question`, `plan`, `compaction`, `disconnect`, `long-work`; `/cd`, `/rename` and `/compact` are local commands of the job.
- **Decisions come from hooks first, then the terminal** (PreToolUse, then PermissionRequest, then a dialog), following the hooks documentation: a
  question or plan needs `updatedInput` from a hook to count; `PermissionRequest` is not decided by exit 2; a hook past its timeout is killed with its
  group and decides nothing. `Notification` fires while a dialog is pending.
- **Fake `attach` TUI** (`tui.js`, pure): bracketed paste, a paste that never ends is reported and never submitted, every input that reaches a pending
  dialog is an oracle event, control bytes are counted and removed. Oracle file: `tui-events.jsonl`. Input is held back until the worker has drawn the screen.
- **After `/cd`** the session's transcript moves to the new folder's project storage (the public documentation, `sessions.md`: "relocates it to
  the new directory's project storage") and a new job of the session starts there; the first job stays listed. The documentation does not say what the
  job in the old folder does. **Assumption, recorded 2026-12-21 after the independent review:** the old job no longer owns the transcript, so it keeps
  running but writes nothing to it, and refuses a `/cd` to a third folder. A second `/cd` to a folder that already has a live job of the session reuses
  that job ("Already open in <folder> as <id>", also for `/cd` sent at the same time: the job remembers the successor it started until that worker exits); if it has stopped, a new job gets a new id. To be checked against the real CLI in a later spike.
- **Hygiene of the stub** (review): a job counts as running only if `/proc/<pid>/cmdline` ends with `__worker <id>` and only then is it signalled; `stop`
  while a dialog is open, or while a blocking PreToolUse or PermissionRequest hook runs, cancels the turn (no new dialog opens: `dialogs.close()`), starts no further hook, caps SessionEnd at 1.5 s and leaves nothing behind; a hook `timeout` must be a number
  above 0 and at most a day, else the default applies and the log says so; the state folder is 0700 and every log 0600; the stub needs Linux and refuses
  to run elsewhere (sockets are bound through `/proc/self/fd`). A client (`attach`, `--resume`) waits for the worker to read what it sent before it exits (`close()` resolves when the peer has closed, bounded by 2 s); without that, a prompt typed right after a `/cd` was lost.
- **Security of the stub itself** (security review 2026-12-21): the worker socket is a 0600 file in a 0700 directory whose owner and mode are verified on
  every open; project hooks (`<cwd>/.claude/settings.json`) run only in a trusted folder: listed in `trusted-folders`, or the one folder a new session was
  started in under a scenario with `trustsCwd`; the grant is recorded in the job, never follows `/cd` and is never made by a restart.

## Consequences
- Not implemented, listed for the demo kit and TE-39: the untrusted-folder failure of `--bg` (SPK-12 F10) and the trust dialog in the TUI, `StopFailure`,
  the `untrusted`, `states`, `agents`, `workflow`, `context`, `modes`, `panel` and `organise` scenarios of `03-milestones.md`, interactive `claude` without a verb.
- `claude agents` without `--all` lists live jobs only: this is an assumption (the architecture only uses `--json --all`).
- Unverified shapes: the text of a denied tool result and of an approved plan. Everything the SPK-12 and SPK-43 fixtures show is matched (FH-005).
