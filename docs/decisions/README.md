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
| [dep-detekt](dep-detekt.md) | Static analysis and formatter |
| [dep-pmd-cpd](dep-pmd-cpd.md) | Duplicate-code detector |
| [dep-konsist](dep-konsist.md) | Architecture test tool |
| [dep-leakcanary](dep-leakcanary.md) | Leak detection in debug builds |
| [dep-kotlin-test](dep-kotlin-test.md) | Test framework for shared and Android code |
| [dep-sqldelight](dep-sqldelight.md) | Local store library: SQLDelight vs Room KMP |
