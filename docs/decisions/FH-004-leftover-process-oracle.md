# FH-004 Zero-leftover-process oracle: run marker, sshd session, zombies, scanned as the test user

Status: Accepted, 2026-12-21. Decider: devops-platform-engineer (delegated). Related: TE-132, TE-20, `CLAUDE.md` section 6, DEC-49, `02-architecture.md` 5.7.

## Context
After every integration test, and after a forced disconnect, the fake host must prove that nothing Familiar started is still running:
not an orphan `tail -F`, not a feed loop, not a process that called `setsid` to leave its group, and not a process of another test's run
(which must not be counted).

## Options
| Option | Trade-off | Cost |
|---|---|---|
| A. Run marker in `/proc/<pid>/environ` + descendants of the test's sshd session + zombies | Finds a `setsid` orphan (the marker survives reparenting), finds an unmarked child of a still-open session, ignores other runs; a process that is both unmarked and reparented is invisible | Low |
| B. Diff of the process table before and after | Finds everything new, including the unmarked orphan; counts other tests' processes, so tests cannot run in parallel in one container | Low |
| C. cgroup membership (one cgroup per test) | Exact, immune to `setsid`; needs a cgroup per test and privileges in the container | High |

**Recommendation: A**, because it is the contract of TE-132 and TE-20 (the wrapper puts `FAMILIAR_RUN=<id>` in the environment of every command),
and parallel tests stay possible. B is available as a cross-check in a single-test container.

## Decision
`fakehost/oracle/leftovers.js` (no dependency, Node) reads `/proc` and reports a process as a leftover when, among the processes of the test user:
1. its environment carries `FAMILIAR_RUN=<id>` (an orphan started with `setsid` in its own session is found; a different id is not counted);
2. it is a descendant of an sshd session of the test: the topmost non-listener `sshd`/`sshd-session` ancestor of a marked process, or one named by `--session-pid`;
   the session process itself counts (a session still open after the test is a leak);
3. it is a zombie whose parent is a leftover (scope `marked`, the default of the CLI and of `findLeftovers`), or any zombie of the test user whose parent is not PID 1 (scope `all`, which the harness passes inside the container).

The scan is linear in the number of processes (the review found a quadratic list copy; 30,000 children of init take 42 ms), and an environment block that filled the read cap loses its last, possibly cut, entry so that a cut `FAMILIAR_RUN=r1` is never taken for run `r1`.

`--wait <s>` polls every 100 ms for at most `s` seconds (at most 120), because a cut connection ends its sshd session only after the keepalive interval
(15 s with `ClientAliveInterval 5` x 2); the exit code is 0 (none), 1 (leftovers, listed), 2 (usage).

- **The scan runs as the test user.** Reading another user's `/proc/<pid>/environ` needs `CAP_SYS_PTRACE`; as root without it the marker is invisible
  (found on 2026-12-21: the first container run could not see the marker as root). The container therefore needs no extra capability.
- **Limit, on record and tested:** an unmarked process that was reparented away from its session cannot be tied to it. That is why TE-20 must put the
  marker in every command, and why the wrapper must kill the process group.
- `sshd` does not signal a command started without a terminal when the client disconnects: `ssh host 'sleep 600'`, then a forced kill of the client, leaves
  the `sleep` running. Observed on all three images (OpenSSH 8.9p1, 9.2p1, 10.3p1). A command that reads stdin ends with the channel.

## Evidence (2026-12-21)
- Unit tests, 17: marker true and false positives (other run, other user, unreadable environ, a longer id), the sshd tree for both process names, zombies in both
  scopes, the scanner's own pid, argument parsing, the wait bound, a `/proc`-shaped fixture tree, and a real `setsid` orphan on the development machine.
- Container test on each image: the orphan is found (its session id equals its pid), the process of the other run is not, both are gone after `kill -9`; the same
  scan ends every other step and finds nothing.

## Remaining
Toxiproxy cut (TE-9) drives the same scan after a cut: the harness exposes `host.leftovers({run, wait})`. The Kotlin integration tests call
`docker exec -u famtest <container> node /opt/familiar/fakehost/oracle/leftovers.js --marker FAMILIAR_RUN=<id> --user famtest --zombies all --wait 20 --json`.
