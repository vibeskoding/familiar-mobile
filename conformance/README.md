# conformance/

Golden corpus shared by Familiar for Mobile and familiar-vscode (DEC-65). Seeded from the familiar-vscode unit tests
(TE-08): `encodeProjectDir`, `cwdForProjectDir`, `parseAgents`, the argv builders (`newSessionArgs`,
`moveToBackgroundArgs`, `renameArgs`), `attachIdFrom`, `cleanName` and `stateOf`, including the raw `failed` and
`blocked` states and values observed on the real CLI in SPK-12. `cacheClock` (the prompt-cache clock) comes from the
familiar-vscode spike SPK-cache (`workingClock` is its layer for a working turn), and `shellRecord` (the CLI's `!` shell-mode records) from its spike panel-e4.
The decision digest (`digestParse`, `digestBlock`, `digestRows`: a reply's `familiar-digest` block or numbered "Decided for you" list to
one-click rows) comes from familiar-vscode's `feat/digest-core` (spec, code and three fixtures, converted) plus the cases its review asked for.
`renderDetect` (which renderer a fence, file or tool output gets) and `transcriptView` (which chat items a transcript's lines draw)
come from familiar-vscode's `release/2.0.0`.

| Part | Where |
|---|---|
| Data format (read this first if you write a runner) | [FORMAT.md](FORMAT.md) |
| Cases and fixtures | `cases/`, `fixtures/` |
| Manifest for the pinned copy in familiar-vscode | `MANIFEST.json` |
| Node runner, loader, manifest tool, mutation self-checks | `runners/node/` |
| Reference implementation | `reference/model.js` (re-exports `cacheClock.js`, `workingClock.js`, `shellRecord.js`, `digest.js`, `renderDetect.js`, `transcriptView.js`) |

```
node --test "conformance/runners/node/**/*.test.js"
```

Needs Node 22 or newer and no package install. `node conformance/tools/unicode-tables.js` regenerates the Unicode tables of the Kotlin digest port
(`shared-core` `core/digest/UnicodeTables.kt`) from the Unicode data of the Node that runs it.

The Kotlin runner lives in the Gradle module `adapter-claudecode` (`src/commonTest/.../conformance/`; the folder and SHA-256
binding is `src/jvmTest/`), because it needs both `shared-core` and the adapter. It loads every case, checks `MANIFEST.json`,
and reports a function without a Kotlin port as skipped by name (`Ported.NOT_PORTED`), never as passed. The manifest check is a
consistency check (manifest and files agree); the pin is the `corpusSha256` that familiar-vscode records for its copy:

```
./gradlew :adapter-claudecode:jvmTest --tests '*ConformanceCorpusTest*'
```
