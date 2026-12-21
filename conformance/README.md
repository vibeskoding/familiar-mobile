# conformance/

Golden corpus shared by Familiar for Mobile and familiar-vscode (DEC-65). Seeded from the familiar-vscode unit tests
(TE-08): `encodeProjectDir`, `cwdForProjectDir`, `parseAgents`, the argv builders (`newSessionArgs`,
`moveToBackgroundArgs`, `renameArgs`), `attachIdFrom`, `cleanName` and `stateOf`, including the raw `failed` and
`blocked` states and values observed on the real CLI in SPK-12.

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

Needs Node 22 or newer and no package install. The Kotlin runner (`commonTest`) is not in this directory yet: it belongs to
the Gradle modules (see `docs/decisions/FH-003-conformance-data-format.md`, "Remaining").
