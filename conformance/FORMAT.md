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
| `invalid-json` | the text is not JSON by RFC 8259 (a bare word, `01`, `0x10`, a raw control character in a string, a trailing comma, a comment, content after the value, or nesting deeper than 256 arrays and objects is not) |
| `not-array` | the JSON is not an array |
| `invalid-session-id` | a session id is not a canonical UUID |
| `empty-name` | `renameArgs` gets a name that is empty after `cleanName` (null, blank, only control or bidi characters); the session id is checked first |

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

## Session names (`cleanName` and the argv builders)

No artificial limits (owner rule, 2026-12-22; behaviour verified on the real CLI 2.1.348):

- `cleanName` only neutralises: whitespace runs collapse to one space, control, bidi and invisible characters are removed, the
  ends are trimmed. It never cuts a name (no length cap: 300 and 5,000 characters come back whole, surrogate pairs included) and
  never refuses a leading `-`. The CLI itself stores the first 200 characters of a name it is given; that is its business.
- `newSessionArgs` and `moveToBackgroundArgs` pass a name as ONE argv element, `--name=<clean name>`, and nothing for an empty one.
  The CLI splits at the first `=` only, so a name that starts with `-` (`--name=-x`) or holds `=` (`--name=a=b=c`) reaches it
  intact and cannot be read as another flag. These builders never fail on a name; only a bad session id is an error.
- `renameArgs` builds no name flag: it sends `/rename <clean name>` as the prompt after `--`. A leading `-` was always safe there;
  it now also keeps the whole name. A name that is empty once cleaned is the error `empty-name` (2026-12-22): `/rename ` with nothing
  after it is not a rename, so the builder refuses it instead of leaving each caller to remember (the display layer shows "Enter a name").
- A display layer may truncate a name; the data never is.

## Wrong types

A field whose JSON type is not the one a function reads counts as absent; JavaScript truthiness does not apply. A runner with
typed rows (Kotlin) and one with plain objects (JavaScript) must agree, and the corpus has a case per rule:

| Field | Counts only as |
|---|---|
| `inPanel`, `inOtherWindow`, `continued`, and the third argument (`fold`) of `cwdForProjectDir` | JSON `true`; the number 1, a string and an object are `false` |
| `waitingFor`, `rewoundTo` | a non-empty string; `true`, an object, a number and `""` are absent |
| `pid` | a positive safe integer (1 to 2^53 - 1); a string, a fraction, a boolean, `0`, a negative number and 2^53 or more are no process |
| `kind`, `state`, `status`, `endState`, `sessionId`, `name` (a row's, not an argument) | a string; any other type is absent |
| `isSidechain`, `isApiErrorMessage` of a transcript record (`cacheClock`) | JSON `true` |
| Token counts of a transcript record's usage (`cacheClock`) | a non-negative integer; any other value counts as 0 |
| `promptCacheRequested` of a transcript record | the string `5m` or `1h`; anything else is absent |
| `sessionState` and `hostOffsetMs` of the `cacheClock` context | a string equal to a `stateOf` key; an integer. Compared exactly (`Working` is not `working`) |

The other positional arguments always have the documented type; a case never passes a wrong-typed one.

## Prompt-cache clock (`cacheClock`)

`cacheClock(records, now, context?)` returns `{ "state", "reason", "ttl", "minutes" }`: the clock of the host's prompt cache for
one session. Source: the familiar-vscode spike SPK-cache (MIT); its 28 cases keep their ids (`c01` to `c28`). The reading rules:

- Input: `records` are the parsed lines of the **main** transcript in file order (a runner never passes subagent files); a
  non-object line is ignored. `now` is an ISO 8601 UTC timestamp on the caller's clock. `context` is optional:
  `sessionState` (a `stateOf` key) and `hostOffsetMs` (host clock minus caller clock, whole milliseconds, default 0), so the
  host's "now" is `now + hostOffsetMs`.
- A timestamp is `YYYY-MM-DDTHH:MM:SS[.f]Z` with 1 to 9 fraction digits (cut to milliseconds, never rounded). An offset instead
  of `Z`, a number, an impossible date or time (February 30, second 60) is not a timestamp, and a record without one cannot
  set the clock.
- A qualifying record has `type` `assistant`, is not a sidechain, is not a failed turn (`isApiErrorMessage` true, or
  `message.model` equal to `<synthetic>`), and has a timestamp. `t_last` is the latest qualifying record **in file order**
  (a tie in time goes to the later record).
- Tokens of a record: `cache_read_input_tokens` plus the two writes `cache_creation.ephemeral_5m_input_tokens` and
  `ephemeral_1h_input_tokens`. Only a record whose `cache_creation` is absent, not an object, or an empty object (older shape)
  counts `cache_creation_input_tokens` as a 5m write. A `cache_creation` object with any key is the split, even when neither key
  is known (a bucket added by a newer CLI): the aggregate is ignored and the record has only its reads, so it is hidden
  (`no_cache_tokens`) when it has none. This follows the spike's `cache_clock.py`, which familiar-vscode pins (cases
  `split-object-with-only-unknown-keys-*`, `empty-split-object-uses-the-aggregate`).
- `ttl`: both or only 5m written gives `5m`; only 1h written gives `1h`; a read-only record uses `promptCacheRequested`, else
  the nearest earlier qualifying record that wrote, else `5m`.
- `remaining = ttl - max(0, host_now - t_last)`, in whole milliseconds. `minutes` is `remaining` in minutes rounded up.
  `cold` at `remaining <= 0` (minutes 0); `cooling` at `remaining <= 20%` of the ttl; else `warm`.
- `hidden` (ttl and minutes `null`), by precedence: `busy` (`sessionState` is `working`: the request in flight has refreshed
  the cache but the transcript has no record yet); `compacted` (of the qualifying records and the `system` records with subtype
  `compact_boundary`, the last in file order is a boundary, even when no qualifying record precedes it); `no_usage` (no qualifying record);
  `no_cache_tokens` (the latest qualifying record has 0 tokens).
- Not in the corpus: the 20% threshold is a presentation choice, and the host-side facts the spike left **[UNVERIFIED]** (idle
  compaction after one hour, a fork refreshing the parent's cache) are not rules here.

## Shell records (`shellRecord`)

`shellRecord(content)` classifies the `message.content` of a `type: "user"` transcript record written by the CLI's `!` shell mode.
Source: familiar-vscode's spike panel-e4 (CLI 2.1.348, input `! echo famspike`). One command gives two records, neither with
`tool_use` or `isMeta`: first `<bash-input> echo famspike</bash-input>`, then
`<bash-stdout>famspike</bash-stdout><bash-stderr></bash-stderr>`. Both output tags are always present, even when empty, and the
records carry no exit status.

- Argument and result: `content` is **any JSON value** (an ordinary user turn has an array of blocks). The result is
  `{ "kind": "input", "command": <text> }`, `{ "kind": "output", "stdout": <text>, "stderr": <text> }`, or `null` for plain user
  text (expected as `{ "ok": null }`).
- Only a string counts, and it must be exactly one record: the tags are the **whole** content. Text before or after them (a
  newline included), a missing or repeated tag, nesting, a different tag order, a different case (`<BASH-INPUT>`) and an
  attribute are all `null`.
- Input: `<bash-input>` TEXT `</bash-input>`. TEXT may not contain `<bash-input>` or `</bash-input>` (a command that does is
  `null`: it cannot be told from two records). `command` is **exactly TEXT, never trimmed**: the CLI strips only the `!` the user
  typed and keeps the rest verbatim (CLI 2.1.348: `! echo famspike` gives `<bash-input> echo famspike</bash-input>`, `!echo nospace`
  gives `<bash-input>echo nospace</bash-input>`, `!  echo two` gives `<bash-input>  echo two</bash-input>`). So a leading space,
  two spaces, a tab and a trailing space all stay, and an empty command is `""`. The display layer may trim; the data may not.
  Other tags inside TEXT, including the output tags, are text.
- Output: `<bash-stdout>` OUT `</bash-stdout><bash-stderr>` ERR `</bash-stderr>`, stdout first, then stderr, both present and
  nothing between. OUT and ERR may contain none of the four output tags (else `null`); `<` and `>` otherwise are text. Neither is
  trimmed: leading and trailing whitespace and newlines are kept.
- Text is verbatim: control characters, escape sequences, bidi controls, entities (`&lt;`, `&amp;`) and emoji pass through
  unchanged and nothing is decoded; the display layer makes them visible. **ASSUMED:** whether the CLI escapes `<` and `&` in
  the text is not observed, so the corpus keeps entities literal (cases `*-entities-are-kept-literal`).
- Not in the corpus: the pairing of an input record with the output that follows it (a caller's job) and the `parseAgents` size cap below.

## Runner policy outside the corpus

A runner or adapter may enforce limits that the corpus cannot express, because no corpus error code names them and a fixture
is at most 1 MiB. They are not part of the contract and no case may depend on them. Today: the Kotlin `parseAgents` refuses
text longer than 1 MiB (1,048,576 UTF-16 code units) with its own `TooLarge` error, which a runner reports as `too-large`, a
code that is not in the table above; the reference has no size bound. Input up to 1 MiB behaves the same in both.
`shellRecord` has no size bound in any runner: an oversized shell output still parses (O(n)); a line-length limit belongs to the transcript reader.

The nesting limit is **not** a policy but a corpus rule (`parseAgents/nesting-at-the-limit-is-valid`, `.../nesting-beyond-the-limit-is-invalid-json`):
256 nested arrays or objects are JSON, 257 are `invalid-json`, in every runner. A library's own stack limit (kotlinx stops at
about 400, node has none) must never decide the answer, so a runner checks the depth itself. Depth is counted **on the text**:
the number of `[` and `{` open at once outside strings, not the depth of the parsed value, so a deep value that a duplicate key
discards still counts (`parseAgents/nesting-hidden-by-duplicate-key-is-invalid-json`).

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
