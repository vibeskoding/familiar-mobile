# dep-sqldelight: local store library (TE-06, IS-02)

Date: 2026-12-22. Decided by: the M0 database engineer; to be ratified by the tech lead. Compared on the criteria of
`docs/plan/04-epics.md` TE-06 (Room KMP vs SQLDelight) and `familiar-mobile/CLAUDE.md` section 5. All versions and dates
were read from the live source on 2026-12-22.

## Candidates

| | **SQLDelight 2.4.1** | Room 3.0.3 (Room 2.8.5 is the last `androidx.room` line) |
|---|---|---|
| Released | 2026-10-06 (2.4.0 on 2026-09-18, 2.3.2 on 2026-03-16) | 3.0.3 on 2026-09-09; 3.1.0-rc01 on 2026-12-18; 3.0.0 on 2026-07-01 |
| Fit for KMP `commonMain` | `.sq` files generate `commonMain`-clean queries; drivers per platform (`android-driver`, `native-driver-iosarm64`, `sqlite-driver` for the JVM). No annotation processor | KMP since 2.7.0; Room 3 is KSP-only (KAPT and Java generation removed), needs the `room3` plugin and one `ksp<Target>` configuration per target, `expect object ... : RoomDatabaseConstructor` |
| Schema invariants | Plain `CREATE TABLE` SQL: `CHECK`, `NOT NULL`, `UNIQUE`, `WITHOUT ROWID`, foreign keys with `ON DELETE`, partial and collated indexes are all written as they are | `@Entity` accepts only `tableName`, `indices`, `primaryKeys`, `foreignKeys`, `ignoredColumns`, `withoutRowId` (https://developer.android.com/reference/kotlin/androidx/room3/Entity): **no `CHECK` constraint**, which TE-06 requires |
| SQLite version guard | The dialect follows `minSdk` ("For Android projects, the SQLite version is automatically selected based on your `minSdk`"). minSdk 33 is SQLite 3.32 (https://developer.android.com/reference/android/database/sqlite/package-summary) and resolves to the `sqlite-3-30` dialect, so a `STRICT` table (3.37) fails the build: seeded and shown, `Scratch.sq:1:49 WITHOUT expected, got 'STRICT'` | Room recommends bundling SQLite (`BundledSQLiteDriver`) so every device has the same version; the platform SQLite stays possible. No build-time check against the oldest device |
| Migration testing | `.sqm` files, `Schema.migrate(driver, from, to)` with `AfterVersion` callbacks; `<n>.db` snapshots; `verifyDebugFamiliarDatabaseMigration` runs in `check` and failed on a seeded column drift: `fresh database looks different from migration database: notification_log.seeded_drift - ADDED` | `@AutoMigration`, manual `Migration`, exported JSON schemas and `room3-testing` `MigrationTestHelper` (`createDatabase`, `runMigrationsAndValidate`); strong support, the documented examples are instrumented tests |
| `EXPLAIN QUERY PLAN` access | The SQL of every query is a labelled statement in a source file, so a test reads them all and plans each one (35 queries today, no list to keep in step) | Queries are `@Query` strings inside Kotlin DAO interfaces: the test must parse Kotlin or hook KSP to see all of them; a runtime `RoomRawQuery` or `useReaderConnection` can run the plan of a given string |
| Kotlin 2.5 / AGP 9.5 | Built with Kotlin 2.3.10 and AGP 9.4.1 (`gradle/libs.versions.toml` at tag 2.4.1); 2.3.2 added "full compatibility with AGP 9.0's new DSL" and AGP built-in Kotlin. **Proved on our toolchain** (Kotlin 2.5.0, AGP 9.5.3, Gradle 9.9.4): code generation, compile, 95 unit tests, lint, detekt, `verifyMigrations` all green | 3.1.0-alpha04 (2026-11-18) dropped `watchosArm32` "which Kotlin 2.5 no longer supports", so Kotlin 2.5 is in its test matrix; KSP 2.3.16 (2026-12-16) fixes an AGP built-in Kotlin dependency problem. **Not built here** [UNVERIFIED on AGP 9.5.3] |
| Maintenance | Repository pushed 2026-12-21; 6,907 stars; 368 open issues; not archived (GitHub API) | Google AndroidX release train; five releases between 2026-07-01 and 2026-12-18 |
| Licence | Apache-2.0 (POM, repository `LICENSE.txt`); no NOTICE file in the repository or the runtime jar. Owner per POM: Square, Inc. | Apache-2.0 |
| APK size (before shrinking) | runtime-jvm 63,132 B + android-driver 21,808 B; uses the platform SQLite, so **no native library** | room3-runtime-android 534,151 B + room3-common-jvm 68,488 B; with the recommended bundled driver, sqlite-bundled-android 2,551,019 B of native code for several ABIs |
| RAM | Thin wrapper over `androidx.sqlite` framework; no reflection, no runtime schema parsing. Page cache is the platform's [UNVERIFIED on a device] | Room's invalidation tracker and connection pool; a bundled SQLite adds its own copy of the engine in memory [UNVERIFIED on a device] |

Both libraries share `androidx.sqlite:sqlite` 2.7.1 and `sqlite-framework` 2.7.1 on Android (60,286 B for the
framework), so those do not separate them.

## Decision
**SQLDelight 2.4.1**, with the platform SQLite on Android and `sqlite-jdbc` 3.53.4.0 for JVM tests only.

| Reason | Evidence |
|---|---|
| The plan asks for `CHECK` invariants and Room cannot express them | `@Entity` parameters above |
| `EXPLAIN QUERY PLAN` over every query is a gate (TE-124); SQL as source makes "every query" true by construction | `AppQueryPlanTest` reads 35 queries from the `.sq` files |
| A build-time SQLite floor for the oldest supported device (API 33, SQLite 3.32) | `STRICT` rejected at generation |
| Schema drift without a migration fails `check` | `verifyDebugFamiliarDatabaseMigration` seeded failure |
| Lightest footprint (top non-functional priority, CLAUDE.md section 7): 85 KB of jars, no native code | sizes above |

## Costs and limits
- Android's platform SQLite is 3.32 on API 33 and 3.42 to 3.50 on newer releases, while tests run on `sqlite-jdbc`
  3.53.4.0. The dialect guard keeps the SQL inside what 3.32 parses, but the query planner may choose differently on a
  device. The plan test is therefore also written to run on a device later (follow-up in `dec-0003`).
- The store is placed in `androidApp` (`com.vibeskoding.familiar.app.data.store`), where the plan and the architecture
  test put the data layer. The `.sq` files are KMP-neutral: for iOS they move to a shared module and only
  `AndroidStoreDriver` stays (`dec-0003`).
- Room could still be adopted later: the SQL is standard, so tables map to entities, but the `CHECK` constraints would
  have to be dropped or moved into code.

## Undo
Remove the `app.cash.sqldelight` plugin and the three catalog entries, and re-declare the tables as Room entities. The
schema and the queries are plain SQL and carry over; the harness in `androidApp/src/test/.../harness` reads SQL files
and would read the Room-exported schema instead.

## Sources (read 2026-12-22)
- https://github.com/sqldelight/sqldelight/releases (2.3.2, 2.4.0, 2.4.1), https://github.com/sqldelight/sqldelight (GitHub API: stars, push date, licence)
- https://raw.githubusercontent.com/sqldelight/sqldelight/2.4.1/gradle/libs.versions.toml (Kotlin 2.3.10, AGP 9.4.1)
- https://raw.githubusercontent.com/sqldelight/sqldelight/2.4.1/docs/common/gradle.md and `docs/common/migrations.md`, `docs/android_sqlite/foreign_keys.md`
- https://repo1.maven.org/maven2/app/cash/sqldelight/ (artifact list, POM licence, jar and aar sizes)
- https://developer.android.com/jetpack/androidx/releases/room3 and https://developer.android.com/jetpack/androidx/releases/room
- https://developer.android.com/kotlin/multiplatform/room and https://developer.android.com/training/data-storage/room/migrating-db-versions
- https://developer.android.com/reference/kotlin/androidx/room3/Entity
- https://developer.android.com/reference/android/database/sqlite/package-summary (SQLite version per API level)
- https://kotlinlang.org/docs/ksp-quickstart.html and https://github.com/google/ksp/releases (2.3.16)
- https://dl.google.com/android/maven2/androidx/room3/ (artifact versions and sizes)
- Context7 was not available in this session; the vendor documentation above was read directly instead.
