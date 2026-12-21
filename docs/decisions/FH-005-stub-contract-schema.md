# FH-005 One contract schema for the stub and the real CLI (SPK-12, TE-130)

Status: Accepted, 2026-12-21. Decider: devops-platform-engineer (delegated). Related: SPK-12, SPK-43, TE-07, TE-130.

## Context
SPK-12 passed on the real-CLI side with its own validator (`tools/validate12.py` in the spike folder) and left "compare against the actual stub" open
because no stub existed. The stub must not drift from what the real CLI prints, and the check must be repeatable nightly (TE-130).

## Options
| Option | Trade-off | Cost |
|---|---|---|
| A. The schema as data (`conformance/schema/claude-contract.json`) with a validator in Node, run on the stub's output and on recordings of the real CLI | One definition for both sides; no Python in the repository; the spike's tables are ported | Low |
| B. Keep the Python validator of the spike and call it from the tests | No port; adds a Python dependency to a Node and Kotlin repository, and the script has an absolute path | Low |
| C. Generate the stub's output from the real recordings | No drift by construction; ties the stub to one CLI version and to recorded values | High |

**Recommendation: A.**

## Decision
`conformance/schema/claude-contract.json` holds the agents row, the hook payload (common fields and by event) and the transcript row
(by type) as required fields, types and enums; extra fields are additive. `fakehost/contract/validate.js` applies it to files (`agents`, `hook`, `transcript`).

## Evidence (2026-12-21)
| Check | Result |
|---|---|
| Real recordings of SPK-12 against the ported schema (`fixtures/agents-json.spk12.json`, `fixtures/hooks/*.json`, `fixtures/transcript-sample.spk12.jsonl`) | 9 rows, 17 payloads, 48 transcript rows: **0 mismatches** |
| The stub's output against the same schema, in the tests (agents rows, every hook event, every transcript row of every scenario, on the three images) | **0 mismatches** |
| Validator can fail: the four SPK-12 negative controls (missing field, wrong type, renamed field, unknown state), a float for an integer, a missing required field of a background row | each detected (`fakehost/contract/test/validate.test.js`) |
| Key sets of hook payloads, stub against the SPK-12 fixtures | equal for PermissionRequest, PreToolUse, PostToolUse, Stop; Notification and SessionEnd aligned in this change (Notification carries the prompt id and no turn context; SessionEnd carries the prompt id); SessionStart has `model`, which the spike lists among the observed extras |
| Compaction rows against SPK-43 (`fixtures-4x/compaction-*`) | aligned: boundary row with no parent and `logicalParentUuid`, `level`, `compactMetadata` with `postTokens`, `cumulativeDroppedTokens`, `durationMs`; summary row `isCompactSummary` and `isVisibleInTranscriptOnly` |
| Hook decision outputs against `fixtures/hook-decisions/*.json` | the stub reads exactly those shapes (PermissionRequest allow and deny, PreToolUse AskUserQuestion answers, ExitPlanMode approve) |

## Remaining
- `StopFailure` payload: needs an API failure on the real CLI (SPK-12 listed it as not run); the stub does not emit it yet.
- The nightly job (TE-130) is a CI pipeline and needs a push; the command is `node fakehost/contract/validate.js agents|hook|transcript <files>` on a recording of each side.
- Not in the schema, observed in the real rows and left additive: `permission_suggestions` contents, `effort`, `context_window`, `agent_type`, `session_title`.
