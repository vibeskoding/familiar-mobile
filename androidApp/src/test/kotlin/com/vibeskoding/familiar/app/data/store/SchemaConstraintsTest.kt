package com.vibeskoding.familiar.app.data.store

import com.vibeskoding.familiar.app.data.store.support.Fixtures
import com.vibeskoding.familiar.app.data.store.support.TestStore
import java.sql.SQLException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Every invariant the schema expresses, at its boundary: one value inside is accepted, one outside is not. */
class SchemaConstraintsTest {
    private val store = TestStore.inMemory()
    private val driver = store.driver
    private val hash = "x'" + "ab".repeat(HASH_BYTES) + "'"

    @AfterTest
    fun close() = store.close()

    private fun run(sql: String) = TestStore.execute(driver, sql)

    private fun rejected(sql: String) {
        assertFailsWith<SQLException>(sql) { run(sql) }
    }

    private fun computer(
        id: Int = 1,
        label: String = "c$id",
        port: Int = 22,
        accent: Int = 0,
        host: String = "h",
        user: String = "u",
    ) = "INSERT INTO computer VALUES ($id, '$label', '$host', $port, '$user', $accent, 0)"

    private fun count(table: String) = TestStore.scalar(driver, "SELECT count(*) FROM $table")

    @Test
    fun computerLabelHasBetweenOneAndHundredCharacters() {
        run(computer(1, label = "x".repeat(100)))
        rejected(computer(2, label = "x".repeat(101)))
        rejected(computer(2, label = ""))
        run(computer(3, label = "日本語🚀"))
    }

    @Test
    fun computerLabelsAreUniqueIgnoringAsciiCase() {
        run(computer(1, label = "Workstation"))
        rejected(computer(2, label = "WORKSTATION"))
        run(computer(3, label = "Workstation 2"))
    }

    @Test
    fun theLabelIsUniqueOnlyForAsciiCaseSoOtherCaseFoldingIsTheDomainsJob() {
        run(computer(1, label = "Ärger"))
        run(computer(2, label = "ärger"))
        assertEquals(2L, count("computer"))
    }

    @Test
    fun portIsBetweenOneAndSixtyFiveThousand() {
        run(computer(1, port = 1))
        run(computer(2, port = 65535))
        rejected(computer(3, port = 0))
        rejected(computer(3, port = 65536))
        rejected(computer(3, port = -1))
    }

    @Test
    fun computerFieldsRejectEmptyAndNegative() {
        rejected(computer(1, host = ""))
        rejected(computer(1, user = ""))
        rejected(computer(1, accent = -1))
        rejected("INSERT INTO computer VALUES (1, 'c', 'h', 22, 'u', 0, -1)")
        rejected("INSERT INTO computer VALUES (1, NULL, 'h', 22, 'u', 0, 0)")
    }

    private fun hostKey(computer: Int, type: String = Fixtures.ED25519, blob: ByteArray = Fixtures.hostKeyBlob(type)) =
        "INSERT INTO host_key VALUES ($computer, '$type', ${Fixtures.hex(blob)}, 0)"

    @Test
    fun hostKeyBlobStartsWithItsTypeAndThereIsOnePerComputer() {
        run(computer())
        run(hostKey(1))
        rejected(hostKey(1))
        run(computer(2))
        run(hostKey(2, "ecdsa-sha2-nistp256"))
        run(computer(3))
        rejected(hostKey(3, type = Fixtures.ED25519, blob = Fixtures.hostKeyBlob("ssh-rsa")))
        rejected(hostKey(3, blob = ByteArray(0)))
        rejected(hostKey(3, type = "ssh-ed", blob = Fixtures.hostKeyBlob(Fixtures.ED25519)))
        rejected(hostKey(3, type = Fixtures.ED25519, blob = Fixtures.hostKeyBlob("ssh-ed")))
        rejected("INSERT INTO host_key VALUES (3, '', x'0000000001', 0)")
        val largest = Fixtures.hostKeyBlob(Fixtures.ED25519).let { it + ByteArray(PUBLIC_KEY_MAX - it.size) }
        run(hostKey(3, blob = largest))
        run(computer(4))
        rejected(hostKey(4, blob = largest + 0.toByte()))
    }

    @Test
    fun hostKeyBlobLengthPrefixMustEqualTheTypeLengthExactly() {
        val size = Fixtures.ED25519.length
        run(computer(1))
        run(computer(2))
        run(computer(3))
        run(hostKey(1, blob = Fixtures.hostKeyBlob(Fixtures.ED25519, declaredLength = size)))
        rejected(hostKey(2, blob = Fixtures.hostKeyBlob(Fixtures.ED25519, declaredLength = size - 1)))
        rejected(hostKey(3, blob = Fixtures.hostKeyBlob(Fixtures.ED25519, declaredLength = size + 1)))
    }

    @Test
    fun sessionStateIsOneOfTheEightFamiliarStates() {
        run(computer())
        listOf("panel", "waiting", "working", "done", "stopped", "saved", "interrupted", "rewound").forEachIndexed {
                i,
                state,
            ->
            run("INSERT INTO session_cache VALUES (1, 's$i', 't', '$state', 'f', 0, 0)")
        }
        rejected("INSERT INTO session_cache VALUES (1, 'x', 't', 'unknown', 'f', 0, 0)")
        rejected("INSERT INTO session_cache VALUES (1, 'x', 't', 'Working', 'f', 0, 0)")
    }

    @Test
    fun sessionTitleFolderAndIdAreSizeCapped() {
        run(computer())
        run(
            "INSERT INTO session_cache VALUES (1, '${"s".repeat(128)}', '${"t".repeat(1024)}', 'done', '${"f".repeat(
                4096,
            )}', 0, 0)",
        )
        rejected("INSERT INTO session_cache VALUES (1, '${"s".repeat(129)}', 't', 'done', 'f', 0, 0)")
        rejected("INSERT INTO session_cache VALUES (1, 'a', '${"t".repeat(1025)}', 'done', 'f', 0, 0)")
        rejected("INSERT INTO session_cache VALUES (1, 'b', 't', 'done', '${"f".repeat(4097)}', 0, 0)")
        rejected("INSERT INTO session_cache VALUES (1, '', 't', 'done', 'f', 0, 0)")
        run("INSERT INTO session_cache VALUES (1, 'empty', '', 'done', '', 0, 0)")
        rejected("INSERT INTO session_cache VALUES (1, 'nulls', NULL, 'done', 'f', 0, 0)")
    }

    @Test
    fun offsetsAreNotNegativeAndFingerprintsAreSha256Sized() {
        run(computer())
        run("INSERT INTO event_offset VALUES (1, 0, 0)")
        run(computer(2))
        rejected("INSERT INTO event_offset VALUES (2, -1, 0)")
        run("INSERT INTO transcript_offset VALUES (1, 's', 0, $hash, 0)")
        rejected("INSERT INTO transcript_offset VALUES (1, 't', -1, $hash, 0)")
        rejected("INSERT INTO transcript_offset VALUES (1, 't', 0, x'${"ab".repeat(HASH_BYTES - 1)}', 0)")
        rejected("INSERT INTO transcript_offset VALUES (1, 't', 0, x'${"ab".repeat(HASH_BYTES + 1)}', 0)")
    }

    @Test
    fun anEventIsKeyedByComputerAndId() {
        run(computer())
        run(computer(2))
        run("INSERT INTO host_event VALUES (1, 'e', 's', 'approval', 0, 0)")
        rejected("INSERT INTO host_event VALUES (1, 'e', 's2', 'approval', 0, 0)")
        run("INSERT INTO host_event VALUES (2, 'e', 's', 'approval', 0, 0)")
        rejected("INSERT INTO host_event VALUES (1, 'f', 's', '${"k".repeat(33)}', 0, 0)")
        run("INSERT INTO host_event VALUES (1, 'g', 's', '${"k".repeat(32)}', 0, 0)")
    }

    private fun approval(
        decision: String = "allowed",
        reason: String? = null,
        auth: String = "biometric",
        hash: String = this.hash,
    ) = "INSERT INTO approval_log (computer_id, session_id, tool, input_hash, decision, deny_reason, " +
        "auth_method, decided_at_ms) " +
        "VALUES (1, 's', 'Bash', $hash, '$decision', ${reason?.let { "'$it'" } ?: "NULL"}, '$auth', 0)"

    @Test
    fun approvalDecisionAuthAndHashAreChecked() {
        run(computer())
        listOf("allowed", "denied", "answered").forEach { run(approval(it)) }
        listOf("biometric", "device_credential", "none").forEach { run(approval(auth = it)) }
        rejected(approval("maybe"))
        rejected(approval(auth = "pin"))
        rejected(approval(hash = "x'${"ab".repeat(HASH_BYTES - 1)}'"))
        rejected(approval(hash = "x'${"ab".repeat(HASH_BYTES + 1)}'"))
        rejected(approval(hash = "NULL"))
    }

    @Test
    fun aDenyReasonIsOnlyKeptForADenial() {
        run(computer())
        run(approval("denied", reason = "not now 💥"))
        rejected(approval("denied", reason = ""))
        run(approval("denied", reason = "r".repeat(DENY_REASON_MAX)))
        rejected(approval("denied", reason = "r".repeat(DENY_REASON_MAX + 1)))
        run(approval("denied"))
        run(approval("allowed"))
        rejected(approval("allowed", reason = "why"))
        rejected(approval("answered", reason = "why"))
    }

    @Test
    fun aBookmarkIsUniquePerMessageAndKeyed() {
        run(computer())
        run("INSERT INTO bookmark (computer_id, session_id, message_key, created_at_ms) VALUES (1, 's', 'm', 0)")
        rejected("INSERT INTO bookmark (computer_id, session_id, message_key, created_at_ms) VALUES (1, 's', 'm', 1)")
        run("INSERT INTO bookmark (computer_id, session_id, message_key, created_at_ms) VALUES (1, 't', 'm', 0)")
        rejected("INSERT INTO bookmark (computer_id, session_id, message_key, created_at_ms) VALUES (1, 's', '', 0)")
    }

    private fun notification(computer: Int, kind: String) =
        "INSERT INTO notification_log (computer_id, session_id, kind, posted_at_ms) VALUES ($computer, 's', '$kind', 0)"

    @Test
    fun aNotificationHasOneOfTheFourKinds() {
        run(computer())
        listOf("needs_input", "approval", "completed", "failed").forEach { run(notification(1, it)) }
        rejected(notification(1, "info"))
    }

    @Test
    fun everyChildTableRejectsAMissingComputer() {
        listOf(
            hostKey(9),
            "INSERT INTO session_cache VALUES (9, 's', 't', 'done', 'f', 0, 0)",
            "INSERT INTO host_event VALUES (9, 'e', 's', 'approval', 0, 0)",
            "INSERT INTO event_offset VALUES (9, 0, 0)",
            "INSERT INTO transcript_offset VALUES (9, 's', 0, $hash, 0)",
            approval().replace("VALUES (1,", "VALUES (9,"),
            "INSERT INTO bookmark (computer_id, session_id, message_key, created_at_ms) VALUES (9, 's', 'm', 0)",
            notification(9, "failed"),
        ).forEach(::rejected)
    }

    @Test
    fun removingAComputerRemovesEverythingOfIt() {
        run(computer(1))
        run(computer(2))
        listOf(1, 2).forEach { id ->
            run(hostKey(id))
            run("INSERT INTO session_cache VALUES ($id, 's', 't', 'done', 'f', 0, 0)")
            run("INSERT INTO host_event VALUES ($id, 'e', 's', 'approval', 0, 0)")
            run("INSERT INTO event_offset VALUES ($id, 0, 0)")
            run("INSERT INTO transcript_offset VALUES ($id, 's', 0, $hash, 0)")
            run(approval().replace("VALUES (1,", "VALUES ($id,"))
            run("INSERT INTO bookmark (computer_id, session_id, message_key, created_at_ms) VALUES ($id, 's', 'm', 0)")
            run(notification(id, "failed"))
        }
        assertEquals(1L, run("DELETE FROM computer WHERE id = 1"))
        CHILD_TABLES.forEach { assertEquals(1L, count(it), "$it keeps only the rows of computer 2") }
        assertEquals(1L, count("computer"))
    }

    private companion object {
        const val PUBLIC_KEY_MAX = 16384
        const val DENY_REASON_MAX = 1024
        const val HASH_BYTES = 32
        val CHILD_TABLES = listOf(
            "host_key",
            "session_cache",
            "host_event",
            "event_offset",
            "transcript_offset",
            "approval_log",
            "bookmark",
            "notification_log",
        )
    }
}
