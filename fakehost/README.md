# fakehost/

The "computer" of the tests: an OpenSSH server in three versions, a stub of the `claude` CLI, and the assertion that nothing is left running
afterwards. Plan: E-02, tasks TE-07 and TE-132. Decisions: [FH-001](../docs/decisions/FH-001-fake-host-images.md) images,
[FH-002](../docs/decisions/FH-002-stub-design.md) stub, [FH-004](../docs/decisions/FH-004-leftover-process-oracle.md) oracle,
[FH-005](../docs/decisions/FH-005-stub-contract-schema.md) contract schema.

| Folder | Holds |
|---|---|
| `images/` | Three Dockerfiles (`ubuntu-22.04`, `debian-12`, `alpine-3.24`), `variants.json`, and the shared `sshd_config` and `entrypoint.sh` |
| `stub/` | The fake `claude`: `bin/claude`, `src/`, `scenarios/*.json` (event scripts), its unit tests |
| `lib/` | `wait.js`: the one bounded wait (`pause`, `poll`, `pollUntil`) used by the stub, the oracle, the harness and the tests |
| `oracle/` | `leftovers.js`: the zero-leftover-process scan (TE-132), and `procscan.js` (reads `/proc`) |
| `contract/` | `validate.js`: checks `agents` rows, hook payloads and transcript rows against `../conformance/schema/claude-contract.json` |
| `harness/` | `host.js`: start, ssh into and remove containers from tests; `cli.js`: build the images |
| `test/` | Image checks, stub tests on this machine, and the container tests |
| `demo/` | The demo kit (TE-160): `familiar-demo` on a demo computer, `computer.js` for demo containers, `provision.sh` for the demo Unix account |
| `net/` | `faultproxy.js`: latency, cut and half-open between the phone and a computer (TE-9) |
| `capture/` | `canary.js` (canary and logging proxy), `pcap.js` (destinations of a capture), `hotspot-capture.sh` (TE-125) |
| `update/` | The fake update server (TE-126) |

Needs Node 22 or newer, `docker`, and an `ssh` client. No package install: nothing here has a dependency.

## Commands (from the repository root; each verified on 2026-12-21)

```
node fakehost/harness/cli.js build              # the three images, once (about 3 minutes on a slow network)
node fakehost/harness/cli.js list
node --test "fakehost/stub/test/*.test.js" "fakehost/oracle/test/*.test.js" "fakehost/lib/test/*.test.js" "fakehost/contract/test/*.test.js" fakehost/test/images.static.test.js fakehost/test/support.test.js fakehost/test/harness.test.js
node --test --test-concurrency=3 fakehost/test/stub-session.test.js    # real stub processes on this machine, no container
node --test fakehost/test/fakehost.docker.test.js                      # every scenario over ssh to 127.0.0.1 on the three images, and TE-132
```

Every container is named `fam-fakehost-<variant>-<random>` and labelled `fam-fakehost.run=<run id>`; each test removes its own, and a final check lists any left.
No network and no volume is created. Test ssh keys are generated per run under `.cache/fakehost-keys/` (git-ignored) and never committed.

## The image contract (for Testcontainers and the Kotlin integration tests)

| Item | Value |
|---|---|
| Images | `fam-fakehost/ubuntu-22.04:openssh-8.9p1`, `fam-fakehost/debian-12:openssh-9.2p1`, `fam-fakehost/alpine-3.24:openssh-10.3p1` (built locally; never pushed) |
| Port, user | sshd on 22 inside; user `famtest` (uid 1000), key login only |
| `FAKEHOST_AUTHORIZED_KEY` | The public key line of the test user (not a secret). Or mount a file at `/etc/fakehost/authorized_keys` |
| `FAKEHOST_CLAUDE_PATH_MODE` | `login` (default): `claude` is `~/.local/bin/claude`, on the PATH of a login shell only. `plain`: also on the PATH of a plain ssh command |
| `/etc/fakehost/hostkeys` | Mount to keep host keys; missing keys are generated at start |
| Run marker | `AcceptEnv FAMILIAR_*`: send `FAMILIAR_RUN=<id>` with the command (ssh `SetEnv` or `SendEnv`) |
| PID 1 | `tini`, which reaps every orphan |
| Capabilities | Drop all, add AUDIT_WRITE (a terminal needs it on Debian and Ubuntu), CHOWN, DAC_OVERRIDE, FOWNER, SETUID, SETGID, SYS_CHROOT, KILL, NET_BIND_SERVICE (see `harness/host.js`) |

Note: a cut connection ends its sshd session within 15 s (`ClientAliveInterval 5` x 2), so scan with a wait.

## The stub

`claude --version` | `agents [--json] [--all]` | `--bg [--name=<n>] -- prompt` | `--resume <id> --bg [--name=<n>] [-- prompt]` | `attach <id>` | `logs <id>` | `stop <id>` | `respawn <id>` | `rm <id>`.
Anything else is a usage error (exit 2). Slash commands sent as a prompt: `/rename <name>`, `/cd <folder>`, `/compact`.

On a terminal `attach` draws whole screens: the conversation, the message box with its mode, dialogs and the Rewind dialog
(`stub/src/screen.js`). Keys: Enter, Ctrl+U, Shift+Tab, Esc twice, and arrows, digits, Enter and Esc in Rewind. Into a pipe it writes
line by line. Not modelled: stopping a turn with Esc, and what a `Restore code` changes in the files.

| Variable | Meaning | Default |
|---|---|---|
| `FAKE_CLAUDE_STATE` | State folder: job records, `received.txt`, `calls.jsonl`, `hooks.jsonl`, `tui-events.jsonl`, `trusted-folders`, `scenario` | `~/.fake-claude` |
| `CLAUDE_CONFIG_DIR` | Config folder: `settings.json` (hooks), `projects/<encoded cwd>/<session>.jsonl` | `~/.claude` |
| `FAKE_CLAUDE_PTY` | `1`: a session runs in a terminal of 100 x 40, as the real one does; the driver of the phone needs it. A file `terminal` in the state folder does the same for sessions the app starts. Needs `script`: the Debian and Ubuntu images have it, Alpine does not | off |
| `FAKE_CLAUDE_SCENARIO` | Scenario of new turns; else the `scenario` file in the state folder; else `echo` | |
| `FAKE_CLAUDE_MODES` | Modes Shift+Tab steps through, comma separated: any of default, acceptEdits, plan, bypassPermissions, auto | the first three |
| `FAKE_CLAUDE_SCENARIO_DIR` | Absolute folder of extra scenario files | the shipped ones |
| `FAKE_CLAUDE_TIME_SCALE` | Multiplier of every scripted delay (0 = none) | 1 |
| `FAKE_CLAUDE_SEED` | Makes ids and timestamps repeat exactly | random |
| `FAKE_CLAUDE_TRUST_GATE` | `1`: a session starts in a trusted folder only, as with the real CLI: `--bg` is refused ("Workspace not trusted") and `claude` without a verb on a terminal asks first. A file `trust-gate` in the state folder does the same | off |
| `FAKE_CLAUDE_VERSION` | Printed by `--version` | 2.1.348 |
| `FAKE_CLAUDE_DIALOG_TIMEOUT_S`, `FAKE_CLAUDE_MAX_LIFETIME_S` | An unanswered dialog is denied; a worker ends itself | 300, 900 |

| Scenario | What it does |
|---|---|
| `echo` | The prompt reaches `received.txt` (verbatim, one `\n` after each) and the transcript; answers `ok` |
| `approve-rm` | `Bash rm -rf build` needs approval: PermissionRequest, then a dialog (`waitingFor: permission prompt`) |
| `question` | AskUserQuestion; a hook with `updatedInput.answers` or the terminal answers (`input needed`) |
| `plan` | ExitPlanMode in plan mode |
| `compaction` | A compaction boundary and summary row mid-turn |
| `disconnect` | Three numbered messages, an approval, three more |
| `long-work` | Forty numbered messages |
| `edit` | An edit, then a command that asks; the pane of changed files on wide terminals |
| `agents` | Tool calls, two subagents with their own files, a background shell task |
| `context-62`, `context-96` | A context 62 % or 96 % full |
| `busy` | A turn of one hour |

A dialog is answered on the fake `attach` terminal: `1` or `y` or Enter allows, `n` or Esc denies, a digit picks a question option. The terminal honours
bracketed paste; every event (`paste-begin`, `paste-end`, `submit`, `dialog-input`, `paste-incomplete`, `eof`) is a line of `tui-events.jsonl`.
The stub needs Linux and refuses to run elsewhere. The state folder is 0700 and its logs 0600. Project hooks (`<cwd>/.claude/settings.json`) run only in a trusted folder (`trusted-folders`, or a scenario with `trustsCwd` for the folder a session starts in).
A job is a detached worker that outlives the ssh session; `claude stop`, a lifetime cap, or the end of the container ends it.

## Demo computers (end-to-end stage)

```
node fakehost/demo/computer.js up states panel           # a debian container, seeded; prints address, password, fingerprint
node fakehost/demo/computer.js demo <name> close-panel    # `familiar-demo` on it: seed, close-panel, write <file>, reset, list
node fakehost/demo/computer.js down                       # removes every demo container and its keys
node fakehost/net/faultproxy.js --to 127.0.0.1:<port>     # the emulator then connects to 10.0.2.2:8022
node fakehost/capture/canary.js --log <file>              # canary on 8477, logging proxy on 8476
node tools/device/doze.js enter|leave --serial <id>
```

| Scenario of `familiar-demo seed` | State it leaves | Demo steps |
|---|---|---|
| `states` | Sessions waiting, working, done, failed, stopped and one saved only | 1.3 |
| `panel` | A session held by an editor window, until `close-panel` | 1.4 |
| `echo` | One conversation with three turns | 1.5 |
| `approve-rm`, `question`, `plan` | A session that waits for the person | 1.6 to 1.8 |
| `untrusted` | The trust gate on and `~/demo/untrusted-project` | 1.9 |
| `long-work` | Forty messages, one every 3 s | 1.10, 1.20 |
| `organise` | Three named sessions; `demo-files/other/` | 2.6 |
| `modes` | `m1` with default, acceptEdits, plan, auto; `m2` also bypass | 2.8 |
| `agents` | Four tool calls, a finished and a running agent, a background shell task | 1.19, 2.17 |
| `context` | Contexts at 62 % and 96 %; the fuller compacts before its next turn | 2.16 |
| `setup` | Permission rules, a hook, two MCP servers and a CLAUDE.md to read | set-up views |

Every seeded session lives in `~/demo/demo-files/` (made by `demo/files.js`, byte-identical each time, with
`PROVENANCE.json`). Not there: the `workflow` scenario of step 2.18 (no transcript format of a workflow run is recorded),
and the CLI verbs `mcp` and `plugin list` of the set-up views.

## The zero-leftover assertion

```
docker exec -u famtest <container> node /opt/familiar/fakehost/oracle/leftovers.js --marker FAMILIAR_RUN=<id> --user famtest --zombies all --wait 20 --json
```

Exit 0 and `"ok":true`: nothing of the run is left. Exit 1 lists each leftover with the reason: the marker found in `/proc/<pid>/environ` (also for a process that called `setsid`),
a descendant of the run's sshd session, or a zombie. A process of another run is not counted. Details and limits: FH-004.

## Not here yet

IME replay, the `workflow` scenario, `StopFailure`, shells other than bash, ash and dash (TE-129), and the CI jobs (need a push).
Faults are made by our own `net/faultproxy.js` rather than Toxiproxy: it needs no image and no dependency.
