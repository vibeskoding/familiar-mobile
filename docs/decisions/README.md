# Decision records of the test infrastructure (E-02)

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
