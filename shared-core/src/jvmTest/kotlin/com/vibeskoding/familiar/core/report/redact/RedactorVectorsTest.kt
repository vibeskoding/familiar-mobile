package com.vibeskoding.familiar.core.report.redact

import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

private const val PINNED = "00c84ad34224962cb4f6c6b1b36995b98e0d52374436bc425d83da03cc520741"

/** The phone hides a host too, so these two differ from the shared output by the host only; the secret still goes. */
private val alsoHidesTheHost = mapOf(
    "db.internal:5432:app:svc:Zq7canaryh8" to "[host]:5432:app:svc:[redacted]",
    "bob:Zq7!kR9w@tcp(db.example.test:3306)/app" to "bob:[redacted]@tcp([host]:3306)/app",
)

/** The Kotlin redactor against the vectors that Familiar for Visual Studio Code tests its own with (TE-210). */
class RedactorVectorsTest {
    private val vectors = ReportFixtures.json("report-vectors.json")
    private val redactor =
        Redactor(KnownNames.none, hide = emptyList(), cliFiles, deviceOf(requireNotNull(vectors["context"])))

    private fun redacted(text: String) = redactor.redact(text).text

    @Test
    fun theVectorsAreThePinnedOnes() {
        val digest = MessageDigest.getInstance("SHA-256").digest(ReportFixtures.bytes("report-vectors.json"))
        assertEquals(PINNED, digest.toHexString())
    }

    @Test
    fun everySecretGoesAndTheWordsAroundItStay() {
        val names = Regex("""canary|\bada\b|workbench""", RegexOption.IGNORE_CASE)
        val wrong = vectors["redact"].items().mapNotNull { vector ->
            val input = vector.textOf("in")
            val got = redacted(input)
            val expected = alsoHidesTheHost[input] ?: vector.textOf("out")
            val isClean = !names.containsMatchIn(got) && vector["gone"].items().none { it.text() in got }
            "${vector.textOf("class")}: $input\n  got  $got\n  want $expected".takeUnless { got == expected && isClean }
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    @Test
    fun aSecondPassChangesNothing() {
        vectors["redact"].items().map { redacted(it.textOf("in")) }.forEach { assertEquals(it, redacted(it)) }
    }

    @Test
    fun versionsTimesCodeNamesAndPlainWordsStay() {
        val kept = vectors["keep"].items().map { it.text() }
        assertFalse(kept.isEmpty())
        kept.forEach { assertEquals(RedactedText(it, emptyMap()), redactor.redact(it)) }
    }
}
