# FH-003 Conformance corpus: JSON cases, a reference implementation and a SHA-256 manifest

Status: Accepted, 2026-12-21. Decider: devops-platform-engineer (delegated). Related: TE-08, DEC-65, AR-03 (c), IS-01.

## Context
TE-08 needs one corpus that `node --test` (familiar-vscode) and Kotlin `commonTest` (mobile) both run, seeded from the
familiar-vscode tests, with a SHA-256 manifest so familiar-vscode can verify a pinned copy. Everything must go green now,
and the Kotlin side is written by another agent in a Gradle module that does not exist in this branch yet.

## Options
| Option | Trade-off | Cost |
|---|---|---|
| A. JSON case files (`input` array, `expect.ok` or `expect.error`) read by a small runner per language | Readable in review, trivial to parse in Kotlin (`kotlinx-serialization`), no code generation; needs two directives for big fixtures | Low |
| B. Generate test source (JS and Kotlin) from one spec | Fast tests; generated code to review and keep in sync; couples the corpus to two code generators | Medium |
| C. Share the tests as code (Kotlin/JS multiplatform) | One implementation, so no conformance | Not applicable: the point is two independent implementations |

**Recommendation: A.** The corpus must outlive both implementations and stay checkable by hash; data is the only form that does.

## Decision
- Suite per function: `cases/<function>.json`, schema 1, cases `{id, input[], expect{ok|error}}`; `null` means "no value".
- Errors are language-neutral codes (`invalid-json`, `not-array`, `invalid-session-id`, `empty-name`; `name-starts-with-dash` until 2026-12-22), mapped per runner.
- Two directives, `$file` (text) and `$json` (parsed), for large fixtures; the loader refuses traversal, absolute paths,
  directories and files over 1 MiB.
- `MANIFEST.json`: SHA-256 per file under `cases/` and `fixtures/`, plus one `corpusSha256`; `.gitattributes` turns off newline
  conversion for those paths so Windows checkouts hash the same bytes.
- A dependency-free reference implementation (`reference/model.js`, ported from familiar-vscode at 7e25a67) is the default
  node target, so the corpus is green with no sibling checkout. The adapter `vsc` runs the same cases against the real
  familiar-vscode functions (needs `FAMILIAR_VSC_MODEL`); both are green, which shows the corpus describes the extension.
- Mutation self-checks prove the corpus fails on seeded defects (code-point regex, ASCII-only whitespace, raw `failed`
  mapped wrong, unbounded attach id, dash name accepted, non-object entries kept) and that an error the corpus does not know is raised.
- Strings are UTF-16 code units. Two traps are encoded as cases because the Kotlin port would fall into them silently:
  `encodeProjectDir` on an astral character (two dashes) and `cleanName` with Unicode whitespace (JavaScript `\s`).

## Consequences
- Adding a function is: write the case file, add it to the reference, rebuild the manifest.
- Not in the corpus yet: `lastTurn`, `endStateOf`, `messageOf` (familiar-vscode uses them, `02-architecture.md` §3) and
  the transcript parser; they need the E-07 parser specification first.
- A defect of familiar-vscode 1.0.0 was not enshrined: `stateOf({kind:'interactive', endState:'constructor'})` returned a function because
  `END_STATE` is a plain object (`src/core/model.js:42-49`). familiar-vscode fixed it in its own repository (own keys only); the corpus now has
  seven cases (`constructor`, `toString`, `__proto__`, `hasOwnProperty`, empty, wrong case, null) that must map to `saved`, and the reference uses a
  `Map`. The adapter `vsc` passes all 161 cases on the fixed checkout and fails these 5 on the 7e25a67 release.

## Kotlin runner (2026-12-22)
Written by the backend-engineer. Ratified by tech-lead review, 2026-12-22 (`.cache/20261222_corpus-review.md`).
- Where: `adapter-claudecode` `commonTest` (loader, directives, manifest verifier, dispatch, runner) and `jvmTest` (folder
  reader and `MessageDigest` SHA-256). Common Kotlin has neither file access nor SHA-256, and iOS cannot run the corpus
  on this host anyway, so the platform binding is the only JVM code; the corpus folder reaches the test as the system
  property `familiar.conformance.dir`, set by Gradle from the project, and its files are task inputs.
- The manifest check is a **consistency check**: it proves that `MANIFEST.json` and the files agree (changed, missing and unlisted
  files, a path listed twice, a wrong `corpusSha256`). It does not pin the corpus: if a file and the manifest are both rebuilt it
  passes. The pin is the `corpusSha256` that familiar-vscode records for its copy (TE-08).
- Wrong types (FORMAT.md, "Wrong types", 2026-12-22): a field of the wrong JSON type reads as absent in both runners; the
  reference no longer uses truthiness and the corpus has a case per rule. The `vsc` adapter (the real familiar-vscode functions,
  which use truthiness) fails these cases until familiar-vscode adopts the rule.
- JSON: a strict test-only reader (`Json.kt`, covered by `JsonReaderTest`), because the plan has no JSON library yet.
- A corpus function without a port must be listed in `Ported.NOT_PORTED`; otherwise every case fails. Skipped cases show as
  skipped in the test report.
- Ported: `stateOf` and the row model (`shared-core`, `core.session`), `cleanName` (`shared-core`, `core.text`),
  `encodeProjectDir`, `cwdForProjectDir`, `attachIdFrom` and the three argv builders (`adapter-claudecode`, `adapter.cli`).
- `parseAgents` (`adapter-claudecode`, `internal`, typed `AgentsError`) uses kotlinx-serialization-json: see
  `dep-kotlinx-serialization-json.md`. The corpus runs with 0 skipped cases; `Ported.NOT_PORTED` stays as the mechanism.
- Grammar (review delta D1, 2026-12-22): the library's tree reader accepts bare words and raw control characters, so `parseAgents`
  first runs `StrictJsonScanner`, an O(n) RFC 8259 check, and answers `invalid-json` exactly where `JSON.parse` throws. The corpus has
  a case for each class (leading zero, hex, truncated literal, raw control character, bare word, trailing comma, comment, BOM, bad
  escape) and for the valid forms that a too-strict scanner would refuse (number forms, escapes, white space). A differential fuzz
  of 39,782 distinct inputs against the reference went from 8,055 mismatches to 0.
- Depth on the text (D8): the reference first counted the depth of the parsed value, which a duplicate key can hide; it now counts open
  brackets outside strings, as the Kotlin scanner does.
- Split object (D9, cacheClock): a `cache_creation` object with any key, known or not, ignores the aggregate, as the spike's
  `cache_clock.py` does; only an absent, non-object or empty one counts the aggregate as a 5m write. familiar-vscode pins the
  spike's behaviour, so the corpus follows it.
- Entries (D2): an array is not an object entry in either runner; the reference filters it (`parseAgents/drops-array-entries`).
  The real familiar-vscode `parseAgents` keeps nested arrays until it adopts the rule, like the other fixes recorded here.
- Size cap (D3, D5): the 1 MiB cap on `parseAgents` is a runner policy outside the corpus (`FORMAT.md`, "Runner policy outside the
  corpus"); no corpus error code was added, because a fixture cannot exceed 1 MiB, so no case could state it. The memory bound
  belongs to the exec-channel reader that feeds `parseAgents` (TE-30, the host-side feed loop): it must cap the bytes it reads
  before a `String` exists, and this check stays as the second line of defence.
- Continued sessions (2026-12-22): familiar-vscode 1.0.1 (`d542bb0`, `src/core/model.js` `stateOf`) shows a conversation that
  Claude Code continued in a new session after a compaction once. The old row carries `rewoundTo` (the new session) and
  `continued: true`; a background job record of it with no process reads as `rewound` unless it is waiting or working. The row
  gets `continued` from the host-side link (the new transcript opens with a copy of the old one's `compact_boundary` record, same
  `uuid`), which is not a corpus function. `SessionRow.continued` is a Boolean, read as JSON `true` only (FORMAT.md, "Wrong
  types"); 19 `stateOf` cases pin the rule, including the live states, the pid, the panel and a saved row. On d542bb0 the `vsc`
  adapter passes all of them except the two `wrong-type-continued-*` cases (it uses truthiness) and `parseAgents/drops-array-entries`.

## Prompt-cache clock (2026-12-22)
familiar-vscode finished the spike SPK-cache and asked for its corpus as the area `cacheClock` (`FORMAT.md`, "Prompt-cache clock").
- Seeded with its 28 cases (ids `c01` to `c28` kept, `reference/corpus.json` version 1) plus edge cases for clock skew and the host
  offset, ties, TTL switches, failed turns, a busy session, the cooling boundary, timestamps and wrong types.
- The function takes the parsed transcript lines, `now` and an optional context (`sessionState`, `hostOffsetMs`), so it stays a
  pure function and the corpus can state the offset and the busy rule. The reference works in whole milliseconds (the spike
  reference used floats, with the same results on the 28 cases) and reads untrusted lines by the "Wrong types" rule.
- Kotlin: `shared-core` `core.cache` (`cacheClock`, `TranscriptEntry`, `IsoUtc`), with `now` and the host offset injected; the
  test adapter parses the case JSON into `TranscriptEntry`. The transcript parser of E-07 must apply the same reading rules.
- Decided here, beyond the spike text: the busy rule hides with the reason `busy`; a record without a valid timestamp is skipped;
  only `Z` timestamps are accepted; the later record in file order wins a tie.

## Working-turn clock (2026-12-22)
familiar-vscode decided that the clock shows the full lifetime of the last real reply, warm, while a turn works, and counts down from
the last real reply when it ends (`FORMAT.md`, "Prompt-cache clock while a turn works").
- A new function `workingClock`, not a change of `cacheClock`: its 76 cases and the "busy hides" rule stay as they were. The new
  function takes `context.working` (JSON `true` only) and is exactly `cacheClock` when it is not true.
- Kotlin: `shared-core` `core.cache` `workingClock` (O(n) time, O(1) space) over the same `TranscriptEntry`; `isReply` is the qualifying
  rule without the timestamp, and `qualifies` is `isReply` with one. The working state is the sealed `TurnState` (`Working`, or
  `Idle(nowMs, hostOffsetMs)`), not a boolean flag.
- Decided here: a real reply needs no timestamp while working (the case "no record has a timestamp yet" is the default 5m, warm),
  which familiar-vscode follows since its commit 9ccb871 (it passes all the cases). Its code is on its own branch and not in this
  repository, so the `vsc` adapter marks the area **pending** until the sibling's module is available: set
  `FAMILIAR_VSC_WORKING_CLOCK` (or `FAMILIAR_VSC_CACHE_CLOCK`, whose module may also export `workingClock`) to run the suite.

## Shell records (2026-12-22)
familiar-vscode asked for the CLI's `!` shell-mode records as the area `shellRecord` (`FORMAT.md`, "Shell records").
- `shellRecord(content)` takes any JSON value as the content and returns an input record, an output record or `null`; the tags must
  be the whole string, and nothing is trimmed or decoded (the CLI strips only the `!`, observed on 2.1.348: `!echo x`, `! echo x`
  and `!  echo x` keep their spaces). Cases marked ASSUMED (entities) depend on facts not yet observed.
- Kotlin: `adapter.cli.shellRecord` in `adapter-claudecode` (CLI-specific, O(n)), with no size cap (owner rule 2026-12-22: no
  artificial limits); an oversized output still parses.
- The `vsc` adapter marks the area **pending** (skipped with a reason, `adapter.pending`) until familiar-vscode maps it; setting
  `FAMILIAR_VSC_SHELL_RECORD` to a module that exports `shellRecord` runs the suite.

## No artificial limits on session names (2026-12-22)
Owner rule, agreed with familiar-vscode, behaviour verified on the real CLI 2.1.348: `--name=<value>` as ONE argv element sets the name
intact even when it starts with `-`, and a 300-character name is accepted (the CLI stores the first 200 itself).
- `cleanName` keeps only the neutralising of control and bidi characters: no length cap (`MAX_NAME_CHARS` is gone from the reference and
  from `shared-core`), no truncation, no refusal of a leading `-`.
- `newSessionArgs` and `moveToBackgroundArgs` emit `--name=<clean name>` as a single element; the error code `name-starts-with-dash`
  and `ArgvError.NameStartsWithDash` no longer exist, and the Kotlin `newSessionArgs` now returns a plain list (it cannot fail).
- `renameArgs` sends `/rename <name>` as a prompt after `--`, so it has no flag to protect; it only loses the cap. Whether the CLI's
  `/rename` accepts a very long name was not checked here.
- `renameArgs` with a name that is empty after cleaning fails with the code `empty-name` (review finding 5, decided 2026-12-22).
  Options: pass `/rename ` through (what the code did; the CLI's reaction is unobserved, so a UI bug could send a no-op or a
  malformed command), refuse with a typed error, or fall back to a default name. **Chosen: the typed error**, because it makes the
  empty case impossible to send from any caller and costs one corpus code; `familiar-vscode` still passes it through until it adopts the rule.
- The cases that asserted the cap, the cut and the refusal are replaced (`cleanName/length-*`, `newSessionArgs/name-dash-is-kept`, ...).
  familiar-vscode's own functions still cap and refuse, so the `vsc` adapter fails those cases until it adopts the rule.
- Mobile UI follows separately: no length validation on rename; the display may truncate.

## Decision digest (2026-12-22)
familiar-vscode and mobile run the same cases for the decision digest (`FORMAT.md`, "Decision digest"): three suites, `digestBlock` (a reply to its
blocks and numbered list), `digestParse` (the JSON text of one block to items or "not a digest") and `digestRows` (replies and prompts in, the rows
out). The three familiar-vscode fixtures (`feat/digest-core` b1ea243) are converted with their names as descriptions; new cases cover the
reviewer's list (duplicate keys, `7.0` and `1e1`, Unicode white space, fences in lists and quotes, the whole `Default_Ignorable_Code_Point`
class, heuristic duplicates, the `@` mention rule).
- **Duplicate member names reject the whole block** (`invalid`), where `JSON.parse` keeps the last. Options: keep the last (what familiar-vscode
  does), keep the first, reject. **Chosen: reject**, because any other choice lets a reply show a reviewer one value and the app another;
  it costs one converted fixture (`duplicate JSON object key`) that changes from "last wins" to `invalid`, and a small strict reader in each client.
- **Routing is pinned as data**: each question row has `draft[]` (`needsReview` in familiar-vscode): a label over 200 code units, with a line feed,
  an `@` mention token, `[Image #n]`, or a leading `/` or `!` goes to the composer, never sent at once.
- `rev` (the id of a revision) is client-local and not pinned; no size cap is pinned (owner rule); the 256 nesting limit is.
- Kotlin: `shared-core` `core.digest` (commonMain, no JVM import), with its own strict JSON reader: the scanner in `adapter-claudecode` is
  `internal`, only validates and builds no tree, and `shared-core` may not depend on the adapter. Unicode properties come from generated tables
  (`conformance/tools/unicode-tables.js`), not from the platform, so the three runtimes agree. Linear time, O(depth) stack.
- The `vsc` adapter marks the three suites **pending** until familiar-vscode maps them (`FAMILIAR_VSC_DIGEST` runs them).
