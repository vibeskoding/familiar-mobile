# conformance/

Golden corpus shared by Familiar for Mobile and familiar-vscode (DEC-65). Seeded from the familiar-vscode unit tests
(TE-08): `encodeProjectDir`, `cwdForProjectDir`, `parseAgents`, the argv builders (`newSessionArgs`,
`moveToBackgroundArgs`, `renameArgs`), `attachIdFrom`, `cleanName` and `stateOf`, including the raw `failed` and
`blocked` states and values observed on the real CLI in SPK-12. `cacheClock` (the prompt-cache clock) comes from the
familiar-vscode spike SPK-cache, and `shellRecord` (the CLI's `!` shell-mode records) from its spike panel-e4.

| Part | Where |
|---|---|
| Data format (read this first if you write a runner) | [FORMAT.md](FORMAT.md) |
| Cases and fixtures | `cases/`, `fixtures/` |
| Manifest for the pinned copy in familiar-vscode | `MANIFEST.json` |
| Node runner, loader, manifest tool, mutation self-checks | `runners/node/` |
| Reference implementation | `reference/model.js` |

```
node --test "conformance/runners/node/**/*.test.js"
```

Needs Node 22 or newer and no package install.

The Kotlin runner lives in the Gradle module `adapter-claudecode` (`src/commonTest/.../conformance/`; the folder and SHA-256
binding is `src/jvmTest/`), because it needs both `shared-core` and the adapter. It loads every case, checks `MANIFEST.json`,
and reports a function without a Kotlin port as skipped by name (`Ported.NOT_PORTED`), never as passed. The manifest check is a
consistency check (manifest and files agree); the pin is the `corpusSha256` that familiar-vscode records for its copy:

```
./gradlew :adapter-claudecode:jvmTest --tests '*ConformanceCorpusTest*'
```
