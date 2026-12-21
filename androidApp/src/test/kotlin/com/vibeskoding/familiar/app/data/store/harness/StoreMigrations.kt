package com.vibeskoding.familiar.app.data.store.harness

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.Properties

/** The app database for the migration harness: old schemas come from the `<n>.db` snapshots SQLDelight writes. */
internal object AppMigrationSubject : MigrationSubject {
    override val latestVersion: Int get() = FamiliarDatabase.Schema.version.toInt()

    /** The snapshot file of schema [version], or null when it was never generated. */
    fun snapshot(version: Int): Path? = SqlSources.snapshot(version)?.toPath()

    override fun createAt(version: Int, file: Path) {
        val source = checkNotNull(snapshot(version)) {
            "no schema snapshot $version.db: run generateDebugFamiliarDatabaseSchema"
        }
        Files.copy(source, file, StandardCopyOption.REPLACE_EXISTING)
    }

    override fun migrate(file: Path, from: Int, to: Int) {
        val properties = Properties().apply { setProperty("foreign_keys", "true") }
        JdbcSqliteDriver("jdbc:sqlite:$file", properties).use { driver ->
            FamiliarDatabase.Schema.migrate(driver, from.toLong(), to.toLong())
        }
    }
}

/**
 * The seeded database of each released schema version: every table of that version holds at least one row, with
 * Unicode, an empty string and boundary values, so a migration that drops or rewrites any of it is seen. A new schema
 * version adds the case that fills its tables here; `AppMigrationTest` fails until it exists.
 */
internal object StoreMigrations {
    private const val APPROVAL_COLUMNS =
        "(computer_id, session_id, tool, input_hash, decision, deny_reason, auth_method, decided_at_ms)"

    private val version1 = listOf(
        "INSERT INTO computer VALUES (1, 'Werkstation 🚀', 'workstation.local', 22, 'dev', 0, 1700000000000)",
        "INSERT INTO computer VALUES (2, 'عمل', 'fe80::1', 65535, 'ünïcode', 3, 0)",
        "INSERT INTO host_key VALUES (1, 'ssh-ed25519', x'0102030405', 'SHA256:${"A".repeat(43)}', 1700000000001)",
        "INSERT INTO session_cache VALUES " +
            "(1, 's-1', '日本語 title', 'working', '/home/dev/プロジェクト', 1700000000002, 1700000000003)",
        "INSERT INTO session_cache VALUES (1, 's-2', '', 'done', '', 0, 0)",
        "INSERT INTO host_event VALUES (1, 'e-1', 's-1', 'approval', 1700000000004, 1700000000005)",
        "INSERT INTO event_offset VALUES (1, 4096, 1700000000006)",
        "INSERT INTO transcript_offset VALUES (1, 's-1', 123456789012, x'${"ab".repeat(32)}', 1700000000007)",
        "INSERT INTO approval_log $APPROVAL_COLUMNS " +
            "VALUES (1, 's-1', 'Bash', x'${"cd".repeat(32)}', 'denied', 'not now: 💥', 'biometric', 1700000000008)",
        "INSERT INTO bookmark (computer_id, session_id, message_key, created_at_ms) " +
            "VALUES (1, 's-1', 'm-1', 1700000000009)",
        "INSERT INTO notification_log (computer_id, session_id, kind, posted_at_ms) " +
            "VALUES (1, 's-1', 'needs_input', 1700000000010)",
    )

    /** The case that migrates a database of schema [version] to the latest, or an error when nobody wrote it. */
    fun caseFor(version: Int): MigrationCase = when (version) {
        1 -> MigrationCase(fromVersion = 1, seed = version1)
        else -> error("no seeded migration case for schema version $version: add it to StoreMigrations")
    }
}
