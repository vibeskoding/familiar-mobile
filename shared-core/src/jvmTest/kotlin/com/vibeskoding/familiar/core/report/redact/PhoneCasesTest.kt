package com.vibeskoding.familiar.core.report.redact

import kotlin.test.Test
import kotlin.test.assertEquals

private const val CONTROL_BEFORE_A_CODE = "pairing code\u0001ABCD-EFGH"

/** The phone's own classes: hosts, keys, push tokens, pairing secrets, paths, names, chat lines (US-212.2, .4). */
class PhoneCasesTest {
    @Test
    fun everyRecordedCaseComesOutTheSame() {
        val cases = ReportFixtures.json("phone-cases.json").items().map(::RedactionCase)
        assertEquals("", differences(cases.filterNot { it.input == CONTROL_BEFORE_A_CODE }).joinToString("\n"))
    }

    /** The prototype left the control byte in the text that is posted. */
    @Test
    fun aControlByteBetweenALabelAndItsSecretGoesToo() {
        assertEquals("pairing code[pairing secret]", Redactor().redact(CONTROL_BEFORE_A_CODE).text)
    }
}

internal fun differences(cases: List<RedactionCase>): List<String> = cases.mapNotNull { case ->
    val got = case.redactor.redact(case.input)
    val isSame = got.text == case.output && got.hidden == case.hidden
    listOf(
        "in   ${visible(case.input)}",
        "got  ${visible(got.text)} ${got.hidden}",
        "want ${visible(case.output)} ${case.hidden}",
    ).joinToString("\n  ").takeUnless { isSame }
}

private fun visible(text: String): String =
    text.map { if (it in ' '..'~') it.toString() else "\\u%04x".format(it.code) }.joinToString("")
