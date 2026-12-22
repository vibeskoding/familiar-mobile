# dec-0003: local store schema v1, connection policy, query-plan and migration harness (TE-06, TE-124)

Date: 2026-12-22. Decided by: the M0 database engineer; to be ratified by the tech lead. Library: `dep-sqldelight.md`.
Sources of the stored data: `docs/plan/02-architecture.md` section 8 (profiles, session cache, offsets, events,
notification log, approval log, bookmarks), DEC-109, DEC-11, SR-44, US-001, US-004, US-018, US-040, US-082, US-146,
Proposal P-06.

Revised 2026-12-22 after the tech lead's review (M-1, m-1 to m-9, n-1 to n-3) and the delta reviews (D-1 to D-6, E-1 to E-5): changes are marked "review" below.

## Placement
The SQL lives in `androidApp/src/main/sqldelight/com/vibeskoding/familiar/app/data/store/db/` and the stores in
`com.vibeskoding.familiar.app.data.store` (the data layer of the architecture test; `02-architecture.md` section 3 puts
"Room/SQLDelight store" in `androidApp`). The `.sq` files hold no Android code, so for iOS they move to a shared module
and only `AndroidStoreDriver` stays behind. No new Gradle module.

## Connection policy
Set in one place per platform and asserted in tests.

| Setting | Android (`AndroidStoreDriver.onConfigure`) | JVM tests (`TestStore`) | Asserted by |
|---|---|---|---|
| Foreign keys on | `setForeignKeyConstraintsEnabled(true)` | `foreign_keys=true` | `PRAGMA foreign_keys` = 1 (`StoreConnectionTest`); a connection without the policy returns 0 and accepts an orphan row, which is why the assertion matters; `AndroidStoreDriverTest` (instrumented, compiled, **not run here**) asserts it on a device |
| WAL | `enableWriteAheadLogging()` | `journal_mode=WAL` | `PRAGMA journal_mode` = `wal` on a file database, kept after reopening |
| Schema version | SQLDelight `user_version` | same | equals `Schema.version` |
| Downgrade (review D-6, coordinator decision #116: option b) | `AndroidStoreDriver.open` reads `user_version` read-only first; a newer file returns `StoreDowngradeDetected` and is **not opened for writing** (untouched) | `StoreVersionGuard` is pure and tested at the limits (file version = app, app + 1, 99, 0, app - 1) | `StoreDowngradeTest`; `AndroidStoreDriverTest` asserts the file bytes are unchanged on a device (compiled, **not run here**) |

## Schema v1 (3NF; build-time dialect `sqlite-3-30` as resolved from minSdk 33, device SQLite 3.32; no secrets, no message text)
All times are epoch milliseconds (`INTEGER`, `>= 0`). Every child table has `computer_id` with `ON DELETE CASCADE`, so
removing a computer removes everything of it (US-009.4) in one statement.

| Table | Key | Invariants | Notes |
|---|---|---|---|
| `computer` | `id` AUTOINCREMENT | label 1..100 chars, unique ignoring ASCII case (US-001.4); host 1..255; port 1..65535; username 1..255; accent >= 0 | Primary address inside the row, so "at least one address" holds by construction. Further addresses (US-008, M2) are the first expected migration |
| `host_key` | `computer_id` (1:1) | type 1..64; public key 1..16384 B and it **starts with its own type name** (the SSH blob is a 4-byte length, then the type): the length prefix must equal the type length exactly and the whole name must match (review D-5: a prefix such as `ssh-ed` of `ssh-ed25519` is refused; limit ± 1 tested) | Pinned once: a second insert fails; replacement is a separate flow (US-006.5). Review m-2: the fingerprint column is dropped, because it is a function of the key and a mismatched pair could be stored; `HostKeyFingerprint.of(blob)` computes it and equals `ssh-keygen -lf` for two real keys (tested) |
| `session_cache` | (`computer_id`, `session_id`) `WITHOUT ROWID` | session id 1..128; state is the enum `SessionState` (8 states); title <= 1024; folder <= 4096 | List metadata only (US-018.2) |
| `host_event` | (`computer_id`, `event_id`) `WITHOUT ROWID` | ids 1..128; kind 1..32 | Dedupe ledger for notifications; metadata only |
| `event_offset` | `computer_id` | offset >= 0 | Where the event tail resumes |
| `transcript_offset` | (`computer_id`, `session_id`) `WITHOUT ROWID` | offset >= 0; head fingerprint exactly 32 B | Resume point and replaced-file check (section 6.3) |
| `approval_log` | `id` AUTOINCREMENT | decision (`ApprovalDecision`) and auth (`AuthMethod`) are enums; input hash exactly 32 B (the input text is never stored); deny reason only when denied, 1..1024 characters (review m-1; the cap is proposed). Audit L-13 (owner rule 2026-12-22, no artificial limits): a longer reason is never refused. The full reason goes to the CLI; `ApprovalLogStore.record` stores a truncated copy (`truncateDenyReason`): at most 1,024 characters counted as code points, as SQLite `length` does, ending with `…`, cut on a grapheme boundary so a surrogate pair or combining sequence is never split; 1,024 characters or fewer are stored unchanged; an empty reason is still rejected. The CHECK stays as a technical safeguard (`ApprovalLogTruncationTest`) | Cap 10,000 (P-06) kept by `ApprovalLogStore.record` in the same transaction, by **rank** (`approvalIdAtRank`, O(cap) walk). Review D-1 reverted n-3: "newest id - cap" assumes gap-free ids, and removing a computer cascades its entries away and leaves gaps, so the log fell below the cap (8 rows instead of 10 in the reviewer's repro). The repro is a test (`theCapHoldsAfterRemovingAComputerLeavesAGapInTheIds`) and failed first (8 vs 10) |
| `bookmark` | `id` AUTOINCREMENT, unique (`computer_id`, `session_id`, `message_key`) | key 1..128 | Session id and message key only (DEC-109) |
| `notification_log` | `id` AUTOINCREMENT | kind is the enum `NotificationKind` (4 kinds) | Last post per session for the 5 s coalescing |

**Length CHECKs are technical safeguards, not product limits (DEC-150, owner rule 2026-12-22: no artificial limits).** They keep the
store's rows well-formed; the UI never cuts typed text silently because of them. What the UI does at each:
- `computer.label` 1..100 and `username` 1..255: the form's limits equal the CHECKs (prototype and SPEC SC-02) and the message at the
  limit gives the reason ("Use 100 characters or fewer, the longest name the app can store"); nothing is cut.
- `approval_log` deny reason 1..1024: the full reason is always sent to the CLI. Only the log copy is shortened to 1,024 characters,
  ending in an ellipsis; an insert never fails and a denial is never lost because of the log (`ApprovalLogStore` must truncate before
  insert; the Kotlin change is a follow-up, today a 1,025-character reason throws at insert).
- `session_cache` title 1,024 and folder 4,096 (PATH_MAX): cache copies of host data, shortened on write; the session list shows the
  host's own value on open.
- Ids, kinds and key blobs (128, 32, 64, 16,384): validated at the host boundary; a value outside them is rejected as untrusted input
  with a typed error, never stored cut.

Closed sets (review m-8) are Kotlin enums with SQLDelight column adapters (`CodedAdapter`, wired once in
`StoreDatabase.create`), so a wrong value is a type error, not an `SQLException` at insert; `StoreEnumsTest` stores and
reads back every entry, and the `CHECK` lists stay as the second line of defence. The enums are public only because the
generated query classes are. They belong in the domain once it exists.

Known limits: the unique `label` folds ASCII case only (`NOCASE`), so `Ärger` and `ärger` are both stored (review m-3;
`SchemaConstraintsTest` pins it). The add-computer flow must fold with NFC and Unicode case folding before it saves,
and US-001's acceptance tests need a non-ASCII case.

Why these choices: `CHECK` on closed sets (states, decisions, kinds of the rule engine) and on every length that
untrusted input could inflate; no `CHECK` on open sets (`event.kind`, `key_type`) because changing a `CHECK` in SQLite
means rebuilding the table. Surrogate `id` on the logs gives a gap-free keyset order and cheap pruning; natural keys
elsewhere. `AUTOINCREMENT` where an id must never be reused. `OR IGNORE` is not used: it also swallows `CHECK` and
`NOT NULL` violations (found by `aBrokenEventRollsBackTheWholeBatchAndTheOffset`); dedupe uses `ON CONFLICT ... DO
NOTHING`. Schema tests forbid columns named after secrets or message text and allow `BLOB` in exactly three columns.

## Access patterns, each query served by an index
Plans from SQLite 3.53.1 on the committed schema (`EXPLAIN QUERY PLAN`; the test runs on `sqlite-jdbc` 3.53.4.0).
Paging is by key range, never `OFFSET` over rows; the first page passes `Long.MAX_VALUE`.

| Query | Plan (access path) |
|---|---|
| `computerById`, `updateComputer`, `deleteComputer` | `SEARCH computer USING INTEGER PRIMARY KEY (rowid=?)` |
| `computerByLabel` | `computer_label_unique (label=?)` |
| `computersAfter` | `INTEGER PRIMARY KEY (rowid>?)` |
| `pinnedHostKey`, `eventOffset` | `INTEGER PRIMARY KEY (rowid=?)` |
| `deleteComputer` cascade | one `SEARCH` per child: PK prefix, `approval_log_computer`, `notification_log_session`, the `bookmark` unique index |
| `sessionsBefore` | `session_cache_recent (computer_id=? AND (last_activity_at_ms,session_id)<(?,?))`, no sorter |
| `deleteSessionsCachedBefore`, `deleteSessionsOf` | PK prefix `(computer_id=?)` |
| `transcriptOffset`, `deleteTranscriptOffsetsOf` | PK `(computer_id=? AND session_id=?)` / `(computer_id=?)` |
| `expiredEventBoundary`, `deleteEventsBeforeKey`, `deleteExpiredEvents` (retention, review D-4) | `host_event_received` covering index: `(received_at_ms<?)` for the boundary and the remainder, `((received_at_ms,computer_id,event_id)<(?,?,?))` for the batch; no subquery, so the plan does not depend on how an older SQLite plans one |
| `approvalsBefore`, `deleteApprovalsUpTo` | `INTEGER PRIMARY KEY (rowid<?)` |
| `approvalIdAtRank` | `INTEGER PRIMARY KEY (rowid<?)` |
| `bookmarksBefore` | `INTEGER PRIMARY KEY (rowid<?)` |
| `removeBookmark`, `isBookmarked` | unique index on all three columns |
| `deleteBookmarksOf` | unique index prefix `(computer_id=?)` |
| `lastNotificationForSession` | `notification_log_session (computer_id=? AND session_id=?)`, no sorter |
| `deleteExpiredNotifications` (retention batch) | outer `INTEGER PRIMARY KEY`, inner `notification_log_posted (posted_at_ms<?)` |
| `deleteAllSessions`, `deleteAllBookmarks`, `deleteAllTranscriptOffsets`, `deleteAllApprovals` | whole-table purge (Clear cache, Delete history); `SCAN` by nature, allowed only with a `-- bounded:` reason |
| inserts and upserts | no plan rows |

## Gate TE-124 (tests in `androidApp/src/test/.../data/store`)
| Part | What it does |
|---|---|
| Query plans | `AppQueryPlanTest` reads every labelled statement of every `.sq`, runs `EXPLAIN QUERY PLAN` and fails on `full-scan`, `temp-sorter`, `automatic-index` or an `unbounded` `SELECT` without `LIMIT` or a reasoned `-- bounded:`; review m-6: a `-- bounded:` is accepted only when the plan shows one row (constant row, aggregate without `GROUP BY`, or `SEARCH` fixing every column of a primary or unique key), else `bounded-not-unique`. Review D-2 and E-3: `OR`, `UNION`/`INTERSECT`/`EXCEPT`, `IN` with several elements in any form (nested calls included) or a subquery, and a unique index with an expression column are never one row; string literals are blanked before these tests; both plan spellings `SEARCH t` and `SEARCH TABLE t` are read, so the same test can run on an older SQLite. An unrecognised statement fails the parse instead of being skipped. Checker covered by 20 true and false positive or negative cases |
| Migrations | `MigrationHarness` builds the database at the previous version from `src/main/sqldelight/databases/<n>.db`, loads seed rows, migrates, and fails on a thin seeded table, a lost table or column, lost or changed rows, a lower AUTOINCREMENT counter, a foreign key or integrity failure. `StoreMigrations` holds the seed of every released version (3 rows per table, `deny_reason` both null and filled; review m-7) and `AppMigrationTest` fails if one is missing. Version 1 has no predecessor, so the harness is proved on its own fixture (13 cases) and the v1 seed is checked against its snapshot |
| Snapshots (review M-1) | One location, `androidApp/src/main/sqldelight/databases/<n>.db`, read by both the SQLDelight verify task and the harness. The verify task does not declare the `.db` files as inputs, so `androidApp/build.gradle.kts` does: removing the snapshot now fails with the build cache on and with `--rerun --no-build-cache`. `generateDebugFamiliarDatabaseSchema` writes it and must run alone |
| Drift | `verifyDebugFamiliarDatabaseMigration` (in `check`) fails when `.sq` changes without a migration |
| Transactions | `AuditingSqlDriver` records every statement with its transaction. `StoreAuditCoverageTest` (review m-5) finds every public or `internal` method (reported under its source name) of every class with a `FamiliarDatabase` constructor parameter, whatever else the constructor takes, by reflection (review D-3; probed in `StoreDiscoveryTest`), plus classes with a `SqlDriver` constructor parameter and extension functions on the database through their `...Kt` file facade (review E-4), fails when one has no audited entry, and fails an entry whose writes are not in one outermost transaction; `StoreOperationsTest` shows each rolls back as a whole |
| Seeds | `unindexed-query`, `lossy-migration` and `unaudited-store-operation` in `tools/gates/seeds.tsv` each fail exactly one test |

## Deliberately not in v1
Message text, drafts and the offline outbox (US-028 stores the owner's own unsent text, US-136.2 drafts): SR-44 and
DEC-11 say "no message text on disk", so these need a decision first. Archive, groups and aliases (DEC-32, TE-32, TE-94)
follow the future host `state.json`, not yet defined. Several addresses, host key replacement history, settings (DataStore).

## Retention (review m-4, provisional)
`host_event` and `notification_log` keep **30 days** (the host spool keeps 30 days or 50 MB). The plan sets no period, so
this is provisional until the product owner confirms. `StoreRetention.purgeExpiredBatch(now)` removes up to 500 rows per
log per call through an indexed range (events: boundary key, then a range delete over the whole key `(received_at_ms, computer_id, event_id)`, which is exact even when many events share one timestamp); a periodic job calls it until it returns 0. A row exactly 30 days old stays.
Nothing calls it yet: the job and its schedule belong to the first consumer (AR-36, US-055), which must not merge without it.

## Downgrade policy: option (b), decided by the coordinator (#116, 2026-12-22, replaces the earlier "wipe all")
The file holds computers, **pinned host keys** and the approval history. Wiping it on a downgrade would put every computer
back to trust-on-first-use and silently drop the audit trail, and an attacker who can make the device run an older
signed build would get a pin-replacement window. So:
1. `AndroidStoreDriver.open` reads `user_version` without writing (an unreadable or corrupt file reads as 0, so Android's
   own recovery runs and a corrupt file never crashes the start; review E-1, device test
   `aCorruptFileDoesNotCrashTheStartAndBecomesANewStore`, compiled, not run here). If the file is newer it returns the typed
   `StoreOpenResult.StoreDowngradeDetected(fileVersion, appVersion)` and leaves the file untouched (the open helper would
   otherwise stamp the lower version into it, or throw on every start). No exception, no crash loop (US-018.3).
2. The UI (later story) shows "Update Familiar" and, as an explicit choice, "Reset local data", which warns that pinned
   keys must be verified again. That calls `AndroidStoreDriver.reset`, which runs `StoreDowngrade.reset` in one transaction:
   `PRAGMA defer_foreign_keys = ON` (so a newer child table without `ON DELETE CASCADE` cannot block it; the device probe
   showed a crash loop without it), then it drops every trigger, view, index and table of the newer schema, creates the
   current schema and sets `user_version`. On Android it runs inside the open helper's own `onDowngrade`, so the version
   stamp and the reset commit or roll back together: a failed reset leaves the newer file at its newer version, the next
   `open` reports the downgrade again and the reset can be retried (review E-2; the JVM test
   `aResetThatFailsHalfwayChangesNothingAndKeepsTheNewerVersion` forces the failure).
3. Nothing resets automatically. Tested on the JVM with a newer schema holding a non-cascading child, a view, an index
   and a trigger, and a control showing the plain drop fails; the Android path is in `AndroidStoreDriverTest` and needs
   the emulator job.

## Device plans (review D-4)
The query-plan test runs on `sqlite-jdbc` 3.53; devices run 3.32 on API 33. The tech lead's device run (3.32.2) found
no scan, sorter or automatic index in the 35 queries and one plan that differed in cost, which is why the event purge now
uses plain index ranges.

**Decision (coordinator, 2026-12-22): no older `sqlite-jdbc` in the unit tests.** Every 3.32.x release of it is affected
by CVE-2023-32697 (remote code execution through the JDBC URL, CVSS 8.8, fixed in 3.41.2.2), which conflicts with the
dependency gate (TE-122); it would also ship SQLite 3.32.3 with upstream compile options, not Android's 3.32.2, and
cover one version only. The proof for the platform planner is the emulator job: the same `QueryPlanChecker` over the
same `.sq` statements on API 33 (and 36), with the statements bundled as an androidTest asset (follow-up 1). The checker
already reads the `SEARCH TABLE` spelling of older SQLite.

## Follow-ups
1. Run `AppQueryPlanTest` logic on a device against the platform SQLite (3.32 on API 33) in the instrumented job.
2. Repository ports in `shared-host` and `Outcome` mapping of SQL exceptions arrive with the first consumer story.
3. Schedule the retention job (above) and confirm the 30 days.
4. Pass `input_hash` to the TE-54 `secure-code-review`: an unsalted SHA-256 of a short command can be confirmed by a
   dictionary; an HMAC with a Keystore key is the usual fix (tech lead, 2026-12-22).

## Undo
Revert the commits of this task; no released database exists yet, so no migration is needed. Schema change after
release: new `.sqm` file, new `<n>.db` snapshot, and a seed in `StoreMigrations`.
