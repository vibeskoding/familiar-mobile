package com.vibeskoding.familiar.app.data.store.harness

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase
import com.vibeskoding.familiar.app.data.store.support.Fixtures
import com.vibeskoding.familiar.app.feature.records.ApprovalDecision
import com.vibeskoding.familiar.app.feature.records.AuthMethod
import com.vibeskoding.familiar.app.feature.records.NotificationKind
import com.vibeskoding.familiar.core.session.SessionState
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
 * The seeded database of each released schema version: every table of that version holds at least
 * [ROWS_PER_TABLE] rows, with Unicode, an empty string, boundary values and the one nullable column (`deny_reason`)
 * both null and filled, so a migration that drops, filters or rewrites any of it is seen. A new schema version adds
 * the case that fills its tables here; `AppMigrationTest` fails until it exists.
 */
internal object StoreMigrations {
    const val ROWS_PER_TABLE: Int = 3

    private val labels = listOf("Werkstation 🚀", "عمل", "Ärger")
    private val keyTypes = listOf("ssh-ed25519", "ecdsa-sha2-nistp256", "ssh-rsa")
    private val ports = listOf(22, 65535, 1)
    private val decisions = listOf(ApprovalDecision.Denied, ApprovalDecision.Allowed, ApprovalDecision.Answered)
    private const val APPROVAL_COLUMNS =
        "(computer_id, session_id, tool, input_hash, decision, deny_reason, auth_method, decided_at_ms)"

    /** The nth row (1-based) of every table of schema version 1; computers 1..3 are the parents. */
    private fun version1Rows(n: Int): List<String> {
        val i = n - 1
        val at = 1_700_000_000_000L + n
        val hash = Fixtures.hex(Fixtures.digest(n.toByte()))
        val keyBlob = Fixtures.hex(Fixtures.hostKeyBlob(keyTypes[i]))
        val reason = if (n == 1) "'not now: 💥'" else "NULL"
        return listOf(
            "INSERT INTO computer VALUES ($n, '${labels[i]}', 'h$n.local', ${ports[i]}, 'ünïcode', $i, ${i * at})",
            "INSERT INTO host_key VALUES ($n, '${keyTypes[i]}', $keyBlob, $at)",
            "INSERT INTO session_cache VALUES ($n, 's-$n', '${if (n == 2) "" else "日本語 title"}', " +
                "'${SessionState.entries[i].key}', '${if (n == 2) "" else "/home/dev/プロジェクト"}', $at, $at)",
            "INSERT INTO host_event VALUES ($n, 'e-$n', 's-$n', '${NotificationKind.entries[i].code}', $at, $at)",
            "INSERT INTO event_offset VALUES ($n, ${i * 4096}, $at)",
            "INSERT INTO transcript_offset VALUES ($n, 's-$n', ${123_456_789_012L * n}, $hash, $at)",
            "INSERT INTO approval_log $APPROVAL_COLUMNS VALUES ($n, 's-$n', 'Bash', $hash, " +
                "'${decisions[i].code}', $reason, '${AuthMethod.entries[i].code}', $at)",
            "INSERT INTO bookmark (computer_id, session_id, message_key, created_at_ms) " +
                "VALUES ($n, 's-$n', 'm-$n', $at)",
            "INSERT INTO notification_log (computer_id, session_id, kind, posted_at_ms) " +
                "VALUES ($n, 's-$n', '${NotificationKind.entries[i].code}', $at)",
        )
    }

    private val version1 = (1..ROWS_PER_TABLE).flatMap(::version1Rows)

    /** The nth row of the table that version 2 added; the last value is longer than Android's default row window. */
    private fun version2Row(n: Int): String {
        val value = listOf("''", "'こんにちは 🚀 عمل'", "printf('%.*c', 3000000, 'x')")[n - 1]
        return "INSERT INTO phone_state VALUES ('composer', 'draft/$n/ünï', $value)"
    }

    private val version2 = version1 + (1..ROWS_PER_TABLE).map(::version2Row)

    /** The case that migrates a database of schema [version] to the latest, or an error when nobody wrote it. */
    fun caseFor(version: Int): MigrationCase = when (version) {
        1 -> MigrationCase(fromVersion = 1, seed = version1, minimumRowsPerTable = ROWS_PER_TABLE)
        2 -> MigrationCase(fromVersion = 2, seed = version2, minimumRowsPerTable = ROWS_PER_TABLE)
        else -> error("no seeded migration case for schema version $version: add it to StoreMigrations")
    }
}
