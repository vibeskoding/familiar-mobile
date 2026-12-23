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
| `reference/model.js` | Dependency-free reference implementation (JavaScript) of every function, some in files it re-exports; the corpus, not this code, is the authority |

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
| `working` of the `workingClock` context | JSON `true`; the strings `"true"` and `"working"`, the number 1, `null`, an object and an array are a turn that is not working |
| `lang`, `mime`, `name`, `head` of the `renderDetect` input | a string; any other type is absent |
| `isSidechain`, `isMeta`, `isCompactSummary`, `isApiErrorMessage` of a `transcriptView` record | JSON `true` |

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

## Prompt-cache clock while a turn works (`workingClock`)

`workingClock(records, now, context?)` returns the same `{ "state", "reason", "ttl", "minutes" }` as `cacheClock` and is a layer
above it: **`cacheClock` and its cases are unchanged** (it still hides the clock for a working session). Source: the owner decision of
2026-12-22 and familiar-vscode's `workingClock` (MIT, `fix/cache-clock`, commit 9ccb871 and newer). `records` and `now` are read as for `cacheClock`;
`context` is optional: `working` and `hostOffsetMs` (as for `cacheClock`).

- `working` is JSON `true` only: absent, `false`, a string, a number, `null`, an object or an array is **not working** (the same
  "Wrong types" rule as the other flags). `sessionState` is not read, so `workingClock` never returns the reason `busy`.
- Not working: the result is exactly `cacheClock(records, now, { hostOffsetMs })`: the countdown from the timestamp of the last real
  reply. A failed or stopped turn's error reply (`isApiErrorMessage` true, or model `<synthetic>`) is not a real reply, so the count
  falls back to the last real reply before it. A sidechain reply is ignored. Every rule of "Prompt-cache clock" applies.
- Working: the clock is `warm`, `reason` null, `ttl` the lifetime of the **last real reply in file order**, `minutes` the full lifetime
  (60 or 5). The lifetime follows the same rule as the countdown (its own writes, else `promptCacheRequested`, else the nearest earlier
  real reply that wrote, else `5m`). It is never cooling or cold, however old the reply is: the turn's own requests keep refreshing the
  cache and their records arrive only when each request ends. `now` and `hostOffsetMs` are not read.
- Hidden while working, with the `cacheClock` reasons: `compacted` (the last of the real replies and the `compact_boundary` records is a
  boundary), `no_usage` (no real reply: no records, only error replies, only sidechain replies, non-assistant records), `no_cache_tokens`
  (the last real reply has 0 tokens; an earlier warm reply does not help).
- A real reply **needs no timestamp while working** (a full lifetime has no age): `[reply without timestamp]` while working is `warm`
  with the default `5m` (cases `working-without-any-timestamp-*`), while the same records between turns are `hidden` / `no_usage`.
  familiar-vscode follows this rule since commit 9ccb871 (its `workingClock` passes all the cases of this suite); the case was asked
  for explicitly ("working but no record has a timestamp yet: the default full lifetime, warm").
- Not in the corpus: what a product shows for a session whose turn just ended before the first record of the next one arrives; how
  often the caller re-reads the transcript; the 20% threshold (a presentation choice, as for `cacheClock`); a lifetime inherited from
  a write that itself has no timestamp (a reply without a timestamp inherits from earlier real replies, but the corpus pins only the
  case where that write has a timestamp); a `context` that is not an object.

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

## Decision digest (`digestParse`, `digestBlock`, `digestRows`)

The "decision digest" turns an assistant reply's fenced `familiar-digest` JSON block (or a fallback numbered "Decided for you" list)
into one-click rows. Source: familiar-vscode (MIT), branch `feat/digest-core` tip b1ea243: `docs/chat-panel/design/decision-digest.md`,
`digest-vectors.md`, `src/core/digest-*.js` and its three fixtures, which are converted here with their names as case
descriptions (the case id is the name as a slug). Rules beyond that source are marked **[corpus]**. No error code is used: every
outcome is a value, and a function never fails. An argument that is not of the expected JSON type is "nothing" (below).

| Function | Argument | Result |
|---|---|---|
| `digestParse(text)` | the text of ONE block (a string; any other value is not a digest) | `{ status, version?, items, invalid, skipped }` |
| `digestBlock(text)` | one assistant reply (a string; any other value is an empty reply) | `{ items, invalid, skipped, notes, source }` |
| `digestRows(events)` | the events of a session in transcript order (array) | `{ counts: { waiting, decided }, rows }` |

### JSON of a block (`digestParse`)
- The text is JSON by RFC 8259 (only space, tab, CR and LF are white space; BOM, comments, trailing commas, bare words, raw control
  characters in strings, `01`, `1.`, `+1` are refused) plus two rules. **[corpus]** An object that holds the same member name twice
  is not accepted anywhere in the document, nested or in a field nobody reads (names are compared after unescaping: `"id"` and
  `"\u0069d"` are the same name); the standard only says names SHOULD be unique and a reader that keeps the last lets a
  reply hide a member from a reviewer who reads the first. familiar-vscode's `JSON.parse` keeps the last, so its fixture
  `duplicate JSON object key: the last value wins` is changed here to `status: invalid`. Nesting deeper than 256 arrays and
  objects (the top-level object is level 1) is not accepted; depth is counted on the text, so a value that a duplicate key
  discards still counts. A deeper block is simply not a digest.
- Numbers are doubles, as in JavaScript. `v` must be an integer: `1`, `1.0`, `1e0` and `10e-1` are all 1; `1.5`, `1e400`, `"1"`,
  `true` and `null` are not. `n` must be a safe integer of at least 1 (at most 2^53-1 = 9007199254740991 after rounding to a
  double): `7.0` and `1e1` are 7 and 10, `9007199254740993` rounds to 2^53 and is refused, `-0` is below 1. A `version` that
  a runner cannot hold as an integer (`1e30`) is not pinned; `-0` is reported as 0.
- `status`: `ok` (an object whose `v` is the integer 1 and whose `items` is an array, maybe empty), `version` (`v` is an integer
  other than 1: the block is not read, `version` says which, `items` is `[]`), `invalid` (anything else, `items` `[]`). `invalid`
  (the list) and `skipped` are `[]` and `0` unless `status` is `ok`.
- An item that is not an object, or whose `kind` is not a string, is dropped (`kind`). A `kind` other than `question` or `decision`
  is skipped and counted in `skipped` (a later minor version may add kinds); kinds are case sensitive.
- Question: `id` matches `[A-Za-z0-9][A-Za-z0-9._:-]*` (ASCII; no size cap); `text` is a string that is not blank; `multi: true`
  drops it; `options` is absent or `null` (no options), or an array in which every entry is an object with a `label` that is a
  string and not blank, else the whole item is dropped (no partial button set). Each option is read as
  `{ label, recommended, safe }`: `safe` is false when the label holds a hidden character (below); only the FIRST entry that says
  `recommended: true` is the recommended one, even when it is unsafe (then nobody is recommended); only the boolean `true` counts.
- Decision: `n` (above), `text` a string that is not blank, optional strings `choice`, `evidence` and `undoNote` (absent or `null`
  is absent; another type drops the item, in that order), `undoable` (absent is true; a value that is not a boolean, `null`
  included, drops the item). Output `{ kind, key: "d:<n>", n, text, undoable, choice?, evidence?, undoNote? }`; a question is
  `{ kind, key: "q:<id>", id, text, options }`. Other members are ignored.
- Two items with the same key (`q:<id>` or `d:<n>`; a question and a decision never collide) are ambiguous: both are dropped
  (`key`/`duplicate`) and the rest of the block stays. `invalid` is ordered by item index.
- **Blank** and **trimmed** use the white space of "Strings and numbers" (JavaScript `\s`): U+0085 and U+180E are not white space, U+FEFF is.
- **Hidden characters** (`safe: false`): C0 controls, DEL and C1 controls (so a line feed and a tab), U+2028, U+2029, a lone surrogate,
  the Braille blank U+2800, the annotation marks U+FFF9 to U+FFFB, every code point with the Unicode property
  `Default_Ignorable_Code_Point` (soft hyphen, fillers, zero-width and bidi controls, word joiner, invisible operators, variation
  selectors, tag characters, and the unassigned code points of those blocks), and the selector U+FE0E or U+FE0F unless it directly
  follows an `Extended_Pictographic` code point (a heart, a check mark; so a second selector, one after a digit, or the keycap
  `1` U+FE0F U+20E3 is hidden). A label that holds one is shown but never clickable and never recommended. Unicode version:
  the tables of the Kotlin port come from Unicode 17 (`conformance/tools/unicode-tables.js`); no case depends on a code point assigned
  after Unicode 15.0, and the three properties only grow by assignment.

### A reply (`digestBlock`)
- Lines end at CRLF, LF or a lone CR. A fence is CommonMark's: an opening line of at most 3 SPACES (a tab or U+00A0 does not count)
  then 3 or more backticks or tildes; the info string (trimmed with the white space above) is the rest of the line, may not hold a
  backtick after a backtick fence, and a line that holds U+2028 or U+2029 is not a fence opening; the closing line is the same
  character, at least as long, up to 3 spaces before it, only spaces or tabs after it. A fence inside another fence is text.
  **A fence inside a list item or a block quote is not looked for**: `> ```familiar-digest`, `- ```familiar-digest` and a fence
  indented 4 or more spaces are not fences; a fence indented 1 to 3 spaces under a list item is.
- A block is a fence whose info string is exactly `familiar-digest` (case sensitive). One that never closes gives the note
  `{ status: "open" }`. A closed one is read by `digestParse`: `ok` adds its items, `invalid` and `skipped`; `version` gives
  `{ status: "version", version }`; `invalid` gives `{ status: "invalid" }`. Notes are in block order.
- The same key in two blocks of one reply: none of its items is kept; each such item adds `{ index: -1, field: "key", reason: "duplicate" }`
  after the others. `source` is `fence` when at least one block was present (even an unreadable one: it beats the list), `text` when
  there is no block and the reply mentions the words "decided for you" in any ASCII case anywhere (even when no list follows),
  else `none`.
- The numbered list (no block only): a heading line, then numbered lines. Heading: up to three white-space characters, optionally 1 to 6
  `#` and white space, or `**`, then "Decided for you" in any ASCII case (U+0130 and U+212A do not fold), optionally `**`, optionally
  `:`, then white space only. Numbered line: white space, then `#N` followed by `.`, `)`, `:` or white space, or `N.`, `N)`, `N:`; N is
  1 to 9 ASCII digits; then one or more white-space characters and a text that holds no U+2028 or U+2029 (they may be part of the white
  space). The text is trimmed; a number below 1 or a blank text skips the line and the list goes on; any other line (also blank) ends the
  list. A repeated number keeps its LAST line and moves to the place of that line. The first heading outside a fence that gives at least
  one item is the list; a heading in a quote or list item is not a heading. Items are
  `{ kind: "decision", key, n, text, undoable: true, source: "text" }`: never a question.

### Rows (`digestRows`)
Events: `{ role: "assistant", id, text }` (a reply; `text` may be any JSON value, a non-string holds nothing); `{ role: "user", id,
text, own }` (a prompt; `own` is true only for the boolean `true`: this client sent it by a click); `{ sent: { key, msg } }` (a click of
this client is on its way; `msg` is the reply whose revision the user clicked); `{ seen: [{ key, rev }] }` (decisions marked Seen on this
client; `rev` is the id of the reply, a row's `msg`). An event that is not an object or has none of these shapes is ignored. Timestamps
are not part of a case. Malformed inputs of this kind are outside the corpus (no case has one), and both runners treat them the same way:
an argument that is not an array is an empty session; an event whose required strings are not strings (`id` of a reply, `key` and `msg` of
`sent`, `key` and `rev` of a `seen` entry) is ignored, as is a `seen` entry that is not an object. Nothing throws.
- A reply with items makes the latest revision of each of its keys. A revision that is still open when a later reply carries the same key
  becomes `superseded`; one that was answered stays answered, and the later one is open again.
- A prompt answers at most one item, the LATEST revision of a key and only while it is open. A **question** by `{id}:` at the start of the
  prompt after white space: the longest open id wins, spaces and tabs (only those) may stand between the id and the colon, and the
  answer is the rest after the colon with its leading spaces and tabs removed (other white space, a trailing one and line feeds stay).
  The match is case sensitive and exact (`O-4` is not `O-44`, an id may end with `:`). A **decision** by `undo`, in any case, then white
  space, an optional `#`, and digits: all the digits count, leading zeros are fine, the number must be a safe integer of at least 1 (`undo
  #9007199254740993` is not an undo), `undo3` and `undo #` are not; the answer is the prompt from its first non-white-space character.
  An id stops matching once its question is answered.
- `state`: `open`; `answered` (a prompt with `own` true) or `elsewhere` (another) for a question; `undone` for a decision; `seen` (an open decision
  with a `seen` record for its key and its reply: it leaves the counts and the Decided section; Seen means nothing for a question or a settled
  decision); `superseded`. `section`: `waiting` (open question), `decided` (open decision), else `earlier`. `counts`: open questions;
  open decisions that are not Seen. Rows: newest reply first, the items of one reply in block order.
- `sent`: when a prompt matches an open revision, and a click is recorded for that key naming another reply than the revision's, the prompt
  does NOT answer it and the row says `stale: true` while it is open. Whether it answered or was refused, the record is then forgotten.
- A row pins `key`, `kind`, `section`, `state`, `msg`, `text`, `answer` (only when settled), `stale` (only when true), `tag` (`text` for an item read from
  the list). A question row adds, one entry per option: `safe`, `rec` (recommended), `sends` (`{id}: {label}`, `""` for an option that is not
  clickable: unsafe), and **[corpus]** `draft`. A decision row adds `undoText` (`undo #{n}`; `""` when `undoable` is false).
- **Routing [corpus]**: `draft[i]` is true when the label of option i may not be sent at once but must go to the composer for the user to
  read and send, because the CLI would read it as something else: the label is LONGER than 200 UTF-16 code units (200 is sent at once; a
  reading threshold, never a cut), holds a line feed, holds an `@` mention token, holds `[Image #` followed by an ASCII digit, or starts (after
  white space) with `/` (a slash command) or `!` (a shell line). Mention: an `@` followed by a character that is not white space, at the start of
  the label or after a code point that is not a letter (`\p{L}`), a number (`\p{N}`), `_` or `.` (so `yes,@file`, `(@file)`, `"@file"`, `-@x` and an emoji
  before the `@` count; `user@host`, `a@b.com`, `x.@file`, `1@x`, a bare `@` and `@ x` do not; a letter or digit outside the BMP is
  one code point). `draft` follows the label even when `sends[i]` is `""` (a label with a line feed is never clickable and is still a draft).
  A client sends `sends[i]` at once only when it is not `""` and `draft[i]` is false, else it puts it in the composer.

### What is NOT pinned
- `rev`, the id of a revision (the id of the reply plus a fingerprint of the item): client-local; each client hashes its own serialisation and
  never compares it with another's. The vectors pin `msg`, the state and the sent text, as familiar-vscode's `digest-vectors.md` says.
- Timestamps (`at`), the delivery states `sending`, `queued` and `failed`, `canSend` and its reason, which option an answer matched
  (`option`, `custom`), the text that "Something else..." puts in the composer (`quoteForComposer`), page protocol, copy, layout and paging.
- No size cap of any kind (owner rule 2026-12-22): ids, labels, texts, answers, items and options are never cut or refused. The only
  structural limit is the nesting depth of 256, a parser safeguard (a recursive reader of another client could overflow its stack).
- Unicode data newer than 15.0 (see above); a `version` beyond what an integer holds.

## Renderer detection (`renderDetect`)

`renderDetect(input)` names what draws a fence, a file or a tool output. Source: familiar-vscode (MIT), `release/2.0.0`,
`src/webview/renderers/detect*.js` and `test/fixtures/render/renderDetect.json`, whose 137 cases come first and in order.

- `input` is `{ lang, mime, name, head }`, all optional strings: `lang` the whole info string of a fence, `mime` a MIME type,
  `name` a file name or path (`/` or `\`), `head` the first characters of the content (bytes of a file are read as ISO-8859-1,
  one character per byte). The result is one of `ansi`, `csv`, `diff`, `drawio`, `excalidraw`, `graphviz`, `image`, `json`,
  `math`, `mermaid`, `notebook`, `source`, `svg`, `tsv`; `source` (the escaped text) when nothing matches. It never fails.
- **Language**: the first word of `lang` (white space of "Strings and numbers") when it is 1 to 24 characters of
  `[A-Za-z0-9_+#.-]`, lower-cased, else none. **A named language decides alone**: the other clues are not read, and an unknown
  language is `source`. Two container exceptions: an `xml` fence whose head is draw.io XML is `drawio`, a `json` fence whose head
  is an Excalidraw scene is `excalidraw`. The MIME type `application/json` with such a head is `excalidraw` too.
- **Else**, in this order: MIME type (before the first `;`, trimmed, lower-cased), the head, the extension (of the part after the
  last `/` or `\`, after its last dot, lower-cased; a leading dot alone is no extension). A generic MIME type falls through.
- **Head**: only the first 512 UTF-16 code units are read (a clue is how a document starts; nothing is cut from what is shown).
  `diff`: starts with `diff --git `. `image`: the PNG, JPEG, GIF87a, GIF89a or RIFF/WEBP signature at the start. `ansi`: an SGR
  sequence `ESC [ digits-and-semicolons m` anywhere. `excalidraw`: after white space a `{`, later `"type"`, `:`,
  `"excalidraw"` or `"excalidraw/clipboard"`. `svg` and `drawio`: after white space, an optional `<?xml ...>` and an optional
  comment, the root `<svg` then white space or `>` (ASCII case ignored: a long s is not an s), or `<mxfile` / `<mxGraphModel`
  (exact case) then white space, `/` or `>`. The comment may close at any later `-->`, so several comments in a row pass.
  Prose is never guessed: CSV, JSON, Mermaid, math, Graphviz and notebooks have no head clue.
- A tie between equal clues goes to the earlier of: diff, mermaid, math, drawio, excalidraw, svg, image, ansi, csv, tsv, json,
  notebook, graphviz.
- Not pinned: a `lang` and a JSON MIME type given together with a scene head (today `excalidraw`, although a named language is
  otherwise alone); an input that is not an object. Which renderers a product draws (familiar-vscode shows Graphviz as source)
  is not detection.

## Transcript view (`transcriptView`)

`transcriptView(records)` turns the parsed lines of one session's transcript, in order, into the items a chat view draws.
Source: familiar-vscode (MIT), `release/2.0.0`: `src/core/transcript-index.js`, `transcript-items.js`, `message-images.js`,
`notice.js`, `queued-command.js`, restated per record; familiar-mobile DEC-159 and DEC-189. Every item has `kind` and `record`
(the index of its line; a line gives at most one item of a kind, so `record` and `kind` identify an item). It never fails,
and no text is cut or refused for its size.

| `kind` | Other fields | Drawn for |
|---|---|---|
| `user` | `text`, `images`, `imagePaths`, `files` | a prompt, typed or taken mid-turn |
| `assistant` | `block`: `text` (with `text`), `thinking` or `tool` | a reply record |
| `compaction` | | a `system` record with subtype `compact_boundary` |
| `unsupported` | | a user or assistant record that cannot be read, or a prompt with a block that cannot be shown: **one for each line, never merged** |
| `notice` | `variant`: `task`, `command`, `output` | a user record that starts with the tag of an injected notice |
| `shell` | `stream`: `input`, `output` | a user record that is one shell record ("Shell records") |
| `interrupted` | | the stop marker |
| `error` | | an assistant record with `isApiErrorMessage` |

**Which lines.** Only `user`, `assistant`, `system` (the boundary) and a mid-turn `attachment` can be drawn. A line that is not
an object, a sidechain, and every other `type` give nothing; so does a run of them: a view may show a collapsed row for a run of
skipped records, the function never emits one.

**User records**, the first rule that applies:
1. `isMeta` (this hides the `[Image: source: ...]` line a picture pasted in the terminal leaves) or `isCompactSummary`: nothing.
2. `message.content` neither a string nor an array: `unsupported`.
3. A string starting `<bash-` that `shellRecord` accepts: `shell`.
4. An array holding a `tool_result` block: nothing (it belongs to the row of its call).
5. The string, or the first block when that is text, starts (after white space) with `<task-notification>` (`task`),
   `<command-name>` or `<command-message>` (`command`), `<local-command-stdout>` or `<local-command-stderr>` (`output`): `notice`.
6. Else a prompt.

**A prompt's text**, in this order:
- **Hidden blocks** `<system-reminder>`, `<local-command-caveat>`, `<ide_opened_file>`, `<ide_selection>` are cut from the
  string, or from each text block (the non-empty ones are then joined with a blank line). The tag is matched exactly; a block ends
  at the first closer of its tag; an unclosed opener stays. Only when something was cut: runs of 3 or more line feeds become 2
  and the text is trimmed (white space of "Strings and numbers"). A block a person pasted cannot be told from an injected one and
  is cut too: the transcript keeps it, and Copy and the message details of a view take the record as written, not `text`.
- **Attachment lines.** Blank lines and one `<pasted_content ...>` wrapper line at each end are dropped. A mention line is, once
  trimmed, `@path` (no white space) or `@"path"`. In the trailing run of mention lines, a name ending `.png`, `.jpg`, `.jpeg`,
  `.gif` or `.webp` (any ASCII case) is a picture, and a file Familiar wrote or an absolute path without a `#L3-5` or `#12` suffix
  is a file; another name with a folder or extension stays, and any other line ends the run. A file Familiar wrote
  (`.../attachments/paste-<16 hex>.<ext>`, `.../attachments/drop-<16 hex>/<name>`) is taken out **wherever** it stands: the program
  may join queued messages into one record, each numbering its pictures from 1, so after such a run `[Image #N]` in later lines
  is raised by the pictures taken out so far (a number above 2^53 - 1 is left as written).
- **The bubble**: lines that are only `<pasted_content id="...">` or its closer (1 to 16 letters or digits) are emptied, then
  blank lines at both ends go. For the emptying a line ends at LF, CR, U+2028 or U+2029; for the blank lines at the ends only at
  LF or CRLF (a lone CR does not end one).
- `imagePaths` are the pictures named by lines, `files` the other files, `images` the image blocks plus `imagePaths`.
- No picture and the text (before the bubble step, trimmed) is exactly `[Request interrupted by user]` or
  `[Request interrupted by user for tool use]`: `interrupted`.
- Nothing to show (blank text, no picture, no file): no bubble.
- **A block that cannot be shown** (neither a text block with a string nor an image, a document for example) gives one
  `unsupported` item for the line, after the bubble when there is one: it is never dropped in silence.

**Assistant records**: `isApiErrorMessage` is `error`. A string content is a text reply. Content that is neither a string nor an
array is `unsupported`. An array: no block is nothing; else the **first block decides**: `text` (the text of every text block,
joined with a blank line, not cleaned), `thinking` and `redacted_thinking`, `tool_use`, `server_tool_use` and `mcp_tool_use`
(`tool`); any other first block, one without a string `type` included, is `unsupported`.

**Mid-turn**: an `attachment` record whose `attachment` has `type` `queued_command`, `commandMode` `prompt` and no `origin` object
or `origin.kind` `human` is a prompt made from `attachment.prompt` (rules 1 to 5 do not apply); a prompt that is neither a string
nor an array is `unsupported`.

**Where familiar-vscode differs today** (its own code on the cases, 2026-12-23; to align when it maps the area): it draws an
empty bubble for unreadable or empty user content and skips an unreadable reply or a first block without a type; it drops a
block that is neither text nor picture sent with text; its Copy cuts hidden blocks too; it rounds a token number above 2^53; its page splits the attachment lines a second time, which can drop one more line; its `viewText` is
quadratic on a long run of blank lines (40,000 take 5 s), so a port must scan instead.

**Not pinned**: which lines form the conversation after a rewind; grouping of consecutive thinking and tool items; pairing a
shell input with its output; the text of notice, error and compaction rows; a tool result's content and its hidden blocks;
a record too large for a reader to parse; blocks tagged `ide_diagnostics` and hidden tags written with attributes (familiar-vscode
and this rule keep both; the mobile prototype cuts them).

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
FAMILIAR_VSC_DIGEST=<module exporting digestParse, digestBlock, digestRows> \
  CONFORMANCE_ADAPTER=vsc ...                                                       # the digest area is pending until this is set
FAMILIAR_VSC_RENDER_DETECT=<familiar-vscode>/src/webview/renderers/detect.js \
  CONFORMANCE_ADAPTER=vsc ...                                                       # renderDetect, pending until this is set
FAMILIAR_VSC_TRANSCRIPT_VIEW=<module exporting transcriptView> \
  CONFORMANCE_ADAPTER=vsc ...                                                       # transcriptView, pending until this is set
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
