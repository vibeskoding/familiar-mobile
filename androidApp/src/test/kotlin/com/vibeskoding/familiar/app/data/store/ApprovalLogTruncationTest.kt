package com.vibeskoding.familiar.app.data.store

import com.vibeskoding.familiar.app.data.store.support.Fixtures
import com.vibeskoding.familiar.app.data.store.support.TestStore
import com.vibeskoding.familiar.app.feature.records.ApprovalDecision
import com.vibeskoding.familiar.app.feature.records.ApprovalEntry
import com.vibeskoding.familiar.app.feature.records.ApprovalOutcome
import com.vibeskoding.familiar.app.feature.records.AuthMethod
import java.sql.SQLException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** L-13: a deny reason over 1,024 characters is truncated for the history copy, never refused. */
class ApprovalLogTruncationTest {
    private val store = TestStore.inMemory()
    private val log = ApprovalLogStore(store.database)
    private val computerId = Fixtures.computer(store.database)

    @AfterTest
    fun close() = store.close()

    private fun record(reason: String?) = log.record(
        ApprovalEntry(
            computerId = computerId,
            sessionId = "s",
            tool = "Bash",
            inputHash = Fixtures.digest(),
            outcome = ApprovalOutcome(ApprovalDecision.Denied, reason, AuthMethod.None),
            decidedAtMs = 1,
        ),
    )

    private fun stored(): String? = log.page(null, 1).single().deny_reason

    /** Characters as SQLite counts them for the CHECK: code points. */
    private fun storedLength() = TestStore.scalar(store.driver, "SELECT length(deny_reason) FROM approval_log")

    private fun codePoints(text: String) = text.codePointCount(0, text.length)

    @Test
    fun aReasonOf1023CharactersIsStoredUnchanged() {
        record("a".repeat(MAX - 1))
        assertEquals("a".repeat(MAX - 1), stored())
    }

    @Test
    fun aReasonOf1024CharactersIsStoredUnchanged() {
        record("a".repeat(MAX))
        assertEquals("a".repeat(MAX), stored())
    }

    @Test
    fun aReasonOf1025CharactersIsCutToTheCapEndingWithAnEllipsis() {
        record("a".repeat(MAX + 1))
        assertEquals("a".repeat(MAX - 1) + "…", stored())
        assertEquals(MAX.toLong(), storedLength())
    }

    @Test
    fun aVeryLongReasonDoesNotThrow() {
        record("z".repeat(VERY_LONG))
        assertEquals(MAX.toLong(), storedLength())
    }

    @Test
    fun anEmojiPairAcrossTheCutIsKeptWholeOrDropped() {
        record("a".repeat(MAX - 2) + "🙅" + "tail")
        assertEquals("a".repeat(MAX - 2) + "🙅…", stored())
        assertEquals(MAX.toLong(), storedLength())
    }

    @Test
    fun anAllEmojiReasonIsCountedInCharactersNotUtf16Units() {
        record("🙅".repeat(MAX + 1))
        assertEquals("🙅".repeat(MAX - 1) + "…", stored())
        assertEquals(MAX.toLong(), storedLength())
    }

    @Test
    fun aCombiningSequenceAcrossTheCutIsNotSplit() {
        record("a".repeat(MAX - 2) + "é" + "xx")
        assertEquals("a".repeat(MAX - 2) + "…", stored())
    }

    @Test
    fun unicodeReasonsKeepTheirCharactersAndStayWithinTheCap() {
        val cjk = "日本語".repeat(VERY_LONG / 3)
        record(cjk)
        val kept = checkNotNull(stored())
        assertTrue(kept.endsWith("…"))
        assertTrue(cjk.startsWith(kept.removeSuffix("…")))
        assertEquals(MAX, codePoints(kept))
    }

    @Test
    fun aShortUnicodeReasonIsStoredUnchanged() {
        record("nicht jetzt 🙅 日本語 é")
        assertEquals("nicht jetzt 🙅 日本語 é", stored())
    }

    @Test
    fun anEmptyReasonIsStillRejectedAndANullReasonStaysNull() {
        assertFailsWith<SQLException> { record("") }
        assertEquals(0L, TestStore.scalar(store.driver, "SELECT count(*) FROM approval_log"))
        record(null)
        assertNull(stored())
    }

    @Test
    fun theCheckStillProtectsTheDatabaseDirectly() {
        val sql = "INSERT INTO approval_log (computer_id, session_id, tool, input_hash, decision, deny_reason, " +
            "auth_method, decided_at_ms) VALUES ($computerId, 's', 'Bash', x'${"ab".repeat(HASH_BYTES)}', " +
            "'denied', '${"r".repeat(MAX + 1)}', 'none', 0)"
        assertFailsWith<SQLException> { TestStore.execute(store.driver, sql) }
    }

    private companion object {
        const val MAX = 1024
        const val VERY_LONG = 30_000
        const val HASH_BYTES = 32
    }
}
