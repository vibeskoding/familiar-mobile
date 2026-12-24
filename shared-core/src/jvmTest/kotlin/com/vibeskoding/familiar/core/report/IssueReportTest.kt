package com.vibeskoding.familiar.core.report

import com.vibeskoding.familiar.core.digest.DigestJson
import com.vibeskoding.familiar.core.report.redact.HiddenKind
import com.vibeskoding.familiar.core.report.redact.KnownName
import com.vibeskoding.familiar.core.report.redact.KnownNames
import com.vibeskoding.familiar.core.report.redact.NameKind
import com.vibeskoding.familiar.core.report.redact.Redactor
import com.vibeskoding.familiar.core.report.redact.ReportFixtures
import com.vibeskoding.familiar.core.report.redact.get
import com.vibeskoding.familiar.core.report.redact.items
import com.vibeskoding.familiar.core.report.redact.text
import com.vibeskoding.familiar.core.report.redact.textOf
import java.io.File
import java.net.URI
import java.net.URLDecoder
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val AGENT = "Claude Code"
private const val PAGE = "https://github.com/vibeskoding/familiar-mobile/issues/new?"

/** The layout and the link that both products share (US-108, TE-211). */
class IssueReportTest {
    private val problem = Problem(
        ProblemCode.SendFailed,
        ProblemState.Working,
        ProblemReason.Timeout,
        count = 2,
        firstAtMillis = 1_766_627_045_004,
        lastAtMillis = 1_766_630_000_000,
        listOf(ReportAction.OpenSession, ReportAction.Send),
    )

    private fun report(
        note: String = "",
        problem: Problem? = null,
        environment: String = "Familiar: 0.4.0",
        redactor: Redactor = Redactor(),
        files: List<String> = emptyList(),
    ) = issueReportOf(ReportForm(problem, ReportFeature.Composer, note, AGENT, environment, files), redactor)

    private fun fieldsOf(url: String): Map<String, String> = URI(url).rawQuery.split('&')
        .associate { it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), Charsets.UTF_8) }

    @Test
    fun theFingerprintIsThatOfTheSharedVectors() {
        ReportFixtures.json("report-vectors.json")["fingerprint"].items().forEach { vector ->
            val id = vector.textOf("feature")
            val feature = ReportFeature.entries.firstOrNull { it.key == id } ?: ReportFeature.Other
            val code = vector["code"].takeUnless { it == DigestJson.Null }?.text()
            assertEquals(vector.textOf("out"), IssueText.fingerprint(feature, code))
        }
    }

    @Test
    fun aRecordedProblemFillsEverySectionFromTheCatalogue() {
        val body = report("It stopped.", problem, files = listOf("screenshot-1.png")).body
        assertEquals(
            """
            ### Summary

            <!-- familiar-report v=1 feature=composer code=send.failed -->

            | Item | Value |
            |---|---|
            | Feature | Message box and sending |
            | Severity | error |
            | Code | send.failed |
            | First seen | 2025-12-25T01:44:05.004Z |
            | Count | 2 |

            ### Cause

            Send clicked while the session was working

            ### Effect

            The message was not delivered (timeout)

            ### Expected

            The message is delivered to the session, or the reason it cannot be is shown.

            ### Steps to reproduce

            1. Opened a session
            2. Clicked Send

            ### User notes

            ```text
            It stopped.
            ```

            ### Environment

            | Item | Value |
            |---|---|
            | Familiar | 0.4.0 |

            ### Attachments

            - [ ] `screenshot-1.png` (check it, then attach it to this issue)
            """.trimIndent(),
            body,
        )
    }

    @Test
    fun withoutAProblemTheReportSaysSoAndNamesTheChosenFeature() {
        val report = report(environment = "")
        assertEquals("[Message box and sending] Reported by the user → No failure was recorded", report.title)
        assertContains(report.body, "feature=composer code=none")
        assertContains(report.body.lines().joinToString("|"), "### Environment||Not provided|")
        assertContains(report.body, "Not provided")
    }

    @Test
    fun noTextCanLeaveItsSectionOrTellAnybody() {
        val hostile = "# Heading~### Effect~@octocat~```~````js~<!-- x~| a | b |~password=hunter2".replace("~", "\r\n")
        val report = report(hostile, environment = "a | b: c\n@team\n<img src=x>: `y`")
        val outside = report.body.replace(Regex("""(`{3,})text\n[\s\S]*?\n\1(?=\n|$)"""), "FENCE")
        val headings = outside.lines().filter { it.startsWith("### ") }
        assertEquals(ReportSection.entries.map { "### ${it.heading}" }, headings)
        assertContains(report.body.lines().joinToString("|"), "`````text|# Heading|### Effect|")
        assertFalse("hunter2" in report.body)
        assertFalse(Regex("@(octocat|team)|(?<!\\\\)<img").containsMatchIn(outside))
        assertContains(outside, "| a \\| b | c |")
        assertEquals(mapOf(HiddenKind.Secret to 1), report.hidden)
    }

    @Test
    fun theLinkHoldsTheReportUpToTheLimitAndNothingIsCutAboveIt() {
        val room = IssueLink.MAX_URL_LENGTH - IssueLink.of(report("ab")).url.length
        listOf(room - 1, room).forEach { extra ->
            val link = IssueLink.of(report("ab" + ".".repeat(extra)))
            assertEquals(IssueLink.MAX_URL_LENGTH - room + extra, link.url.length)
            assertNull(link.clipboard)
        }
        val long = listOf("漢字 ".repeat(900), "🚀 ".repeat(900), "ab\n".repeat(2_000))
        (long + ("ab" + ".".repeat(room + 1))).forEach { note ->
            val report = report(note, problem)
            val link = IssueLink.of(report)
            assertTrue(link.url.length <= IssueLink.MAX_URL_LENGTH)
            assertEquals(report.body, link.clipboard)
            assertContains(report.body, note.trim())
            val fields = fieldsOf(link.url)
            assertEquals(setOf("template", "title", "feature", "summary", "cause"), fields.keys)
            assertContains(fields.getValue("summary"), "familiar-report v=1")
            assertContains(fields.getValue("cause"), "too long for a link")
        }
    }

    @Test
    fun theLinkOpensTheFormOfThisRepositoryAndReadsBackWhole() {
        val report = report("a+b & c=d? #1 é 🚀\ttab", problem)
        val url = IssueLink.of(report).url
        assertTrue(url.startsWith(PAGE))
        val fields = fieldsOf(url)
        assertEquals("bug_report.yml", fields["template"])
        assertEquals(report.title, fields["title"])
        assertEquals("Message box and sending", fields["feature"])
        ReportSection.entries.forEach { assertEquals(report.sections[it], fields[it.id]) }
    }

    @Test
    fun theFormHasAFieldForEverySectionAndTheFeaturesOfTheApp() {
        val form = File("../.github/ISSUE_TEMPLATE/bug_report.yml").readText()
        val ids = Regex("(?m)^ {4}id: ([a-z]+)$").findAll(form).map { it.groupValues[1] }.toList()
        assertEquals(listOf("feature") + ReportSection.entries.map { it.id }, ids)
        val features = Regex("(?m)^ {8}- \"(.+)\"$").findAll(form).map { it.groupValues[1] }.toList()
        assertEquals(ReportFeature.entries.map { it.label(AGENT) }, features)
    }

    @Test
    fun noCanaryReachesTheLinkTheClipboardOrAFile() {
        val names = KnownNames(
            listOf(KnownName("Studio desktop", NameKind.Computer), KnownName("kirana-srv", NameKind.Host)),
        )
        val note = "Studio desktop at kirana-srv: ghp_Canary0123456789abcdef in /srv/canary/app " +
            "3f2a9c1e-7b4d-4e0a-9a1c-00000000cafe zQ7canaryRun0aB9xYw12Lm8"
        val report = report(note, problem, "Computer system: Linux on kirana-srv", Redactor(names))
        val link = IssueLink.of(report)
        val all = URLDecoder.decode(link.url, Charsets.UTF_8) + report.file + report.diagnosticsFile(listOf(problem))
        listOf("Canary", "canary", "kirana", "Studio", "cafe").forEach { assertFalse(it in all, it) }
        assertContains(
            report.diagnosticsFile(listOf(problem)),
            "| send.failed | The message was not delivered (timeout)",
        )
        assertTrue(report.diagnosticsFile(emptyList()).trimEnd().endsWith("None"))
    }
}
