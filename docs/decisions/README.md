# Decision records

Short records of technical choices made while building the code. The plan's settled choices stay in
`docs/plan/07-decisions.md` (DEC-nn); this folder holds the choices that the plan left to the build.

| File pattern | Holds |
|---|---|
| `dep-<name>.md` | A dependency choice: at least two candidates compared on fit, maintenance, licence, size and RAM (gate TE-122) |
| `dec-<nnnn>-<topic>.md` | Any other technical decision: context, options, the one chosen, consequences, how to undo |

Every record carries an absolute date and who decided. Records written by the build agent are marked
"to be ratified by the tech lead".

| Record | Decision |
|---|---|
| [dec-0001-build-and-module-structure](dec-0001-build-and-module-structure.md) | Toolchain versions, module set, KMP targets, dependency verification, release shrinking |
| [dec-0002-design-tokens](dec-0002-design-tokens.md) | Token data in `shared-core`, the Compose binding in `ui-system`, contrast results and the one value changed |
| [dec-0003-local-store-schema](dec-0003-local-store-schema.md) | Local store schema v1, connection policy (foreign keys, WAL), access-pattern table, query-plan and migration harness |
| [dec-0004-robolectric-runtime-source](dec-0004-robolectric-runtime-source.md) | One test-only jar comes from Google's mirror of Maven Central, checked against Maven Central's own checksum |
| [dep-detekt](dep-detekt.md) | Static analysis and formatter |
| [dep-pmd-cpd](dep-pmd-cpd.md) | Duplicate-code detector |
| [dep-konsist](dep-konsist.md) | Architecture test tool |
| [dep-leakcanary](dep-leakcanary.md) | Leak detection in debug builds |
| [dep-kotlin-test](dep-kotlin-test.md) | Test framework for shared and Android code |
| [dep-kotlinx-serialization-json](dep-kotlinx-serialization-json.md) | JSON tree reader for host output (`parseAgents`) |
| [dep-sqldelight](dep-sqldelight.md) | Local store library: SQLDelight vs Room KMP |
| [dep-m0-m3-batch](dep-m0-m3-batch.md) | Terminal, Markdown, code colours, lifecycle, WorkManager and JVM screen tests for the parallel build |
| [dep-sshj](dep-sshj.md) | SSH client library: sshj vs ConnectBot sshlib vs JSch (SPK-03, desk part) |

## Test infrastructure (E-02)

Short records for choices made while building the fake host, the conformance corpus and the leftover-process oracle.
They sit beside, and never renumber, the plan decisions `DEC-nn` in `docs/plan/07-decisions.md`; these carry the prefix
`FH-`. Decider for all of them: devops-platform-engineer on the owner's instruction of 2026-12-21 ("start building now,
decide with evidence, record the decisions"); the owner can overturn any of them by saying so.

| Id | Decision | Status |
|---|---|---|
| [FH-001](FH-001-fake-host-images.md) | Three OpenSSH server images, pinned by version and digest | Accepted 2026-12-21 |
| [FH-002](FH-002-stub-design.md) | `claude` stub: Node, per-session worker, scenario selection, the fake attach TUI | Accepted 2026-12-21 |
| [FH-003](FH-003-conformance-data-format.md) | Conformance corpus data format and reference implementation | Accepted 2026-12-21 |
| [FH-004](FH-004-leftover-process-oracle.md) | Zero-leftover-process oracle | Accepted 2026-12-21 |
| [FH-005](FH-005-stub-contract-schema.md) | One contract schema for the stub and the real CLI (SPK-12) | Accepted 2026-12-21 |
