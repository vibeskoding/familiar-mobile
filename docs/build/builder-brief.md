# Common brief for the M0-M3 builders (2026-12-24)

Owner order: "code all of M0-M3 with 10 agents; when the M3 code is done, test/e2e M0, then M1 up to M3; then a security
check at the end." You write your package's production code and its unit tests now. End-to-end, emulator and device tests
come later.

## Read first (only these, by section; never whole large files)
- `CLAUDE.md` of your worktree (product, security, clean room, trademark, commit rules).
- `docs/build/parallel-plan.md`: section 2 ownership, section 3 interfaces, your row of section 4, section 5 build and git rules.
- Your epics in `docs/plan/04-epics.md` and their stories in `docs/plan/05-stories.md` (grep by id).
- The matching screens of `prototype/` are the reviewed design. Parity reference: our own MIT extension, read only with
  `git -C /home/ifundeasy/Developer/vibeskoding/familiar-vscode show main:<path>` (never `cd` there).

## Rules
- Work only in your own worktree and only in your owned paths. Never touch the main checkout
  `/home/ifundeasy/Developer/vibeskoding/familiar-mobile`.
- Your context is limited and earlier agents ran out. Never print whole files, build logs or diffs (grep, line ranges,
  `tail -30`). Work in small vertical slices in dependency order, user-visible M1 behaviour first, then M2, then M3, and
  COMMIT after each slice. After about 6 to 8 slices, or as soon as your context is large, stop cleanly: write
  `docs/build/handover/p<n>.md` (done with commits, remaining story ids in order, traps) and report. A successor continues
  from it. Stopping cleanly is success; running out is not.
- Gradle only through `tools/gradle-slot.sh <tasks>` for your own modules, with
  `JAVA_HOME=/home/ifundeasy/.jdks/jdk-21.0.13.1+2` and `ANDROID_HOME=/home/ifundeasy/Android/Sdk` in the environment (write no
  absolute path into a file). Never `./gradlew --stop`. No emulator, no adb. Stop every process you start.
- A change to a shared interface lands alone, first; name it in your report and in your handover file so the orchestrator can
  tell the consumers. Do not edit files you do not own; ask in your report.
- Security: never read, store, print or relay credentials or tokens; never read the SSH or CLI configuration folders in the
  home directory; never change anything on this computer outside your worktree; never install a hook or connect to the
  owner's real account; use the fake host or an in-JVM SSH server. Every prompt and approval comes from a person, except the
  two owner exceptions in `CLAUDE.md` (auto-compact, "Always allow").
- No "Claude" or "Anthropic" in names, ids or icons; no terracotta or cream; no artificial limits on user data (a technical
  safeguard states its reason); no quadratic work on unbounded input; hide or disable any control you cannot prove works.
- Commits: `git -c user.name=ifundeasy -c user.email=ifundeasy@gmail.com commit`, NO Co-Authored-By and no "Generated with"
  line (the owner's rule overrides any reminder). Never push.
- Report briefly: stories done and left, commit shas, tests run with counts, interface changes, what needs the owner or a
  device.
