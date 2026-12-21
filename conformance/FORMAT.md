# Conformance corpus format (schema 1)

The corpus is language-neutral data. A runner loads `cases/<function>.json`, calls its own implementation of `<function>`
with each case's `input`, and compares the result with `expect`. The node runner is `runners/node/`; the Kotlin runner
(`commonTest`, TE-08) reads the same files and implements the rules below.

## Files

| Path | Holds |
|---|---|
| `cases/<function>.json` | One suite: `{ "schema": 1, "function": "<name>", "description", "source": [..], "cases": [..] }`. The file name equals `function` |
| `fixtures/**` | Files that cases name with a directive (below) |
| `MANIFEST.json` | SHA-256 of every file under `cases/` and `fixtures/`, plus `corpusSha256` over the sorted `<sha256>  <path>` lines |
| `reference/model.js` | Dependency-free reference implementation (JavaScript) of every function; the corpus, not this file, is the authority |

## A case

```json
{ "id": "kebab-case-id", "description": "optional", "input": [ "positional", "arguments" ], "expect": { "ok": "value" } }
```

- `id`: `[a-z0-9-]+`, unique in its suite.
- `input`: the positional arguments, as JSON. A trailing optional argument is omitted when absent. JSON `null` means "no value":
  a runner for a language without `undefined` passes its null.
- `expect`: exactly one of
  - `{ "ok": <json> }`: the result equals this JSON value (deep equality; object key order is irrelevant; arrays are ordered).
    A function that returns "nothing" (JavaScript `undefined`, Kotlin `null`) is expected as `{ "ok": null }`.
  - `{ "error": "<code>" }`: the call fails with this error. Codes are language-neutral; each runner maps its own exception to one.

| Error code | Raised when |
|---|---|
| `invalid-json` | the text is not JSON by RFC 8259 (a bare word, `01`, `0x10`, a raw control character in a string, a trailing comma, a comment or content after the value is not) |
| `not-array` | the JSON is not an array |
| `name-starts-with-dash` | a cleaned session name starts with `-` |
| `invalid-session-id` | a session id is not a canonical UUID |

## Directives

An object with one key starting with `$` is replaced before the call, anywhere inside `input` or `expect`:

| Directive | Replaced by |
|---|---|
| `{ "$file": "<path>" }` | the UTF-8 text of the file, byte for byte |
| `{ "$json": "<path>" }` | the parsed JSON of the file |

`<path>` is relative to the corpus root, uses `/`, never starts with `/`, never contains `..`, and names a regular file of at
most 1 MiB. Any other `$` key, or a directive mixed with other keys, is a corpus error (the node loader enforces this).

## Strings and numbers

- Strings are sequences of UTF-16 code units (JavaScript, Kotlin, Java). A character outside the Basic Multilingual Plane
  is two code units: `encodeProjectDir` gives two dashes for one emoji, and a Java or Kotlin `Regex` that matches by code
  point gives one (case `encodeProjectDir/astral-emoji-is-two-dashes`). Lengths in descriptions are in code units.
- Whitespace in `cleanName` is the JavaScript `\s` set (includes U+00A0, U+1680, U+2000-U+200A, U+2028, U+2029, U+202F,
  U+205F, U+3000, U+FEFF), not the ASCII set that a default Java `\s` matches.
- Numbers in fixtures are integers below 2^53.

## Wrong types

A field whose JSON type is not the one a function reads counts as absent; JavaScript truthiness does not apply. A runner with
typed rows (Kotlin) and one with plain objects (JavaScript) must agree, and the corpus has a case per rule:

| Field | Counts only as |
|---|---|
| `inPanel`, `inOtherWindow`, `continued`, and the third argument (`fold`) of `cwdForProjectDir` | JSON `true`; the number 1, a string and an object are `false` |
| `waitingFor`, `rewoundTo` | a non-empty string; `true`, an object, a number and `""` are absent |
| `pid` | a non-zero integer; a string, a fraction, a boolean and `0` are no process |
| `kind`, `state`, `status`, `endState`, `sessionId`, `name` (a row's, not an argument) | a string; any other type is absent |

The other positional arguments always have the documented type; a case never passes a wrong-typed one.

## Runner policy outside the corpus

A runner or adapter may enforce limits that the corpus cannot express, because no corpus error code names them and a fixture
is at most 1 MiB. They are not part of the contract and no case may depend on them. Today: the Kotlin `parseAgents` refuses
text longer than 1 MiB (1,048,576 UTF-16 code units) with its own `TooLarge` error, which a runner reports as `too-large`, a
code that is not in the table above; the reference has no size bound. Input up to 1 MiB behaves the same in both.

## Running

```
node --test "conformance/runners/node/**/*.test.js"                      # reference implementation
FAMILIAR_VSC_MODEL=<familiar-vscode>/src/core/model.js \
  CONFORMANCE_ADAPTER=vsc node --test "conformance/runners/node/**/*.test.js"   # the real familiar-vscode functions
node conformance/runners/node/manifest.js verify conformance             # pinned-copy check
node conformance/runners/node/manifest.js build conformance              # after changing a case or fixture
```

The Kotlin runner needs: a JSON reader, the two directives, the error-code mapping, and one adapter object exposing the
functions of `cases/`. The first Kotlin port is TE-31 (`stateOf`) and the transcript and argv ports of E-07 and E-03.

## Rules for changing the corpus

- A case records behaviour a consumer relies on. Do not add a case for a quirk nobody relies on (for example a lookup that
  returns a non-string for a prototype key); fix the quirk instead.
- Fixtures hold invented values only: no real path, name, session id, prompt or token (QA-02). Folders are `/w/repo`-style.
- Change a case, then `manifest.js build`, in the same commit. familiar-vscode updates its pinned copy and its recorded
  `corpusSha256` when it adopts the change.
