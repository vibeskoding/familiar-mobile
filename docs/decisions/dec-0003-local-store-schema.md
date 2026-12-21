# dec-0003: local store schema v1, connection policy, query-plan and migration harness (TE-06, TE-124)

Date: 2026-12-22. Decided by: the M0 database engineer; to be ratified by the tech lead. Library: `dep-sqldelight.md`.
Sources of the stored data: `docs/plan/02-architecture.md` section 8 (profiles, session cache, offsets, events,
notification log, approval log, bookmarks), DEC-109, DEC-11, SR-44, US-001, US-004, US-018, US-040, US-082, US-146,
Proposal P-06.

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

## Schema v1 (3NF, SQLite 3.32 dialect; no secrets, no message text)
All times are epoch milliseconds (`INTEGER`, `>= 0`). Every child table has `computer_id` with `ON DELETE CASCADE`, so
removing a computer removes everything of it (US-009.4) in one statement.

| Table | Key | Invariants | Notes |
|---|---|---|---|
| `computer` | `id` AUTOINCREMENT | label 1..100 chars, unique ignoring ASCII case (US-001.4); host 1..255; port 1..65535; username 1..255; accent >= 0 | Primary address inside the row, so "at least one address" holds by construction. Further addresses (US-008, M2) are the first expected migration |
| `host_key` | `computer_id` (1:1) | type 1..64; public key 1..16384 B; fingerprint exactly `SHA256:` + 43 chars (50) | Pinned once: a second insert fails; replacement is a separate flow (US-006.5) |
| `session_cache` | (`computer_id`, `session_id`) `WITHOUT ROWID` | session id 1..128; state in the 8 Familiar states; title <= 1024; folder <= 4096 | List metadata only (US-018.2) |
| `host_event` | (`computer_id`, `event_id`) `WITHOUT ROWID` | ids 1..128; kind 1..32 | Dedupe ledger for notifications; metadata only |
| `event_offset` | `computer_id` | offset >= 0 | Where the event tail resumes |
| `transcript_offset` | (`computer_id`, `session_id`) `WITHOUT ROWID` | offset >= 0; head fingerprint exactly 32 B | Resume point and replaced-file check (section 6.3) |
| `approval_log` | `id` AUTOINCREMENT | decision in allowed/denied/answered; auth in biometric/device_credential/none; input hash exactly 32 B (the input text is never stored); deny reason only when denied | Cap 10,000 (P-06) kept by `ApprovalLogStore.record` in the same transaction |
| `bookmark` | `id` AUTOINCREMENT, unique (`computer_id`, `session_id`, `message_key`) | key 1..128 | Session id and message key only (DEC-109) |
| `notification_log` | `id` AUTOINCREMENT | kind in needs_input/approval/completed/failed | Last post per session for the 5 s coalescing |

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
| `deleteEventsReceivedBefore` | `host_event_received (received_at_ms<?)` |
| `approvalsBefore`, `approvalIdAtRank`, `deleteApprovalsUpTo` | `INTEGER PRIMARY KEY (rowid<?)` |
| `bookmarksBefore` | `INTEGER PRIMARY KEY (rowid<?)` |
| `removeBookmark`, `isBookmarked` | unique index on all three columns |
| `deleteBookmarksOf` | unique index prefix `(computer_id=?)` |
| `lastNotificationForSession` | `notification_log_session (computer_id=? AND session_id=?)`, no sorter |
| `deleteNotificationsPostedBefore` | `notification_log_posted (posted_at_ms<?)` |
| `deleteAllSessions`, `deleteAllBookmarks`, `deleteAllTranscriptOffsets`, `deleteAllApprovals` | whole-table purge (Clear cache, Delete history); `SCAN` by nature, allowed only with a `-- bounded:` reason |
| inserts and upserts | no plan rows |

## Gate TE-124 (tests in `androidApp/src/test/.../data/store`)
| Part | What it does |
|---|---|
| Query plans | `AppQueryPlanTest` reads every labelled statement of every `.sq`, runs `EXPLAIN QUERY PLAN` and fails on `full-scan`, `temp-sorter`, `automatic-index` or an `unbounded` `SELECT` without `LIMIT` or a reasoned `-- bounded:`. An unrecognised statement fails the parse instead of being skipped. Checker covered by 15 true and false positive or negative cases |
| Migrations | `MigrationHarness` builds the database at the previous version from `schemas/<n>.db`, loads seed rows, migrates, and fails on an empty seeded table, a lost table or column, lost or changed rows, a lower AUTOINCREMENT counter, a foreign key or integrity failure. `StoreMigrations` holds the seed of every released version and `AppMigrationTest` fails if one is missing. Version 1 has no predecessor, so the harness is proved on its own fixture (13 cases) and the v1 seed is checked against its snapshot |
| Drift | `verifyDebugFamiliarDatabaseMigration` (in `check`) fails when `.sq` changes without a migration |
| Transactions | `AuditingSqlDriver` records every statement with its transaction; `StoreOperationsTest` fails a multi-statement store operation whose writes are not in one outermost transaction, and shows each rolls back as a whole |
| Seeds | `unindexed-query` and `lossy-migration` in `tools/gates/seeds.tsv` each fail exactly one test |

## Deliberately not in v1
Message text, drafts and the offline outbox (US-028 stores the owner's own unsent text, US-136.2 drafts): SR-44 and
DEC-11 say "no message text on disk", so these need a decision first. Archive, groups and aliases (DEC-32, TE-32, TE-94)
follow the future host `state.json`, not yet defined. Several addresses, host key replacement history, settings (DataStore).

## Follow-ups
1. Run `AppQueryPlanTest` logic on a device against the platform SQLite (3.32 on API 33) in the instrumented job.
2. Repository ports in `shared-host` and `Outcome` mapping of SQL exceptions arrive with the first consumer story.
3. Retention of `host_event` (host spool keeps 30 days or 50 MB) and `notification_log` is not set by the plan;
   `pruneBefore` exists, no schedule.

## Undo
Revert the commits of this task; no released database exists yet, so no migration is needed. Schema change after
release: new `.sqm` file, new `<n>.db` snapshot, and a seed in `StoreMigrations`.
