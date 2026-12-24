package com.vibeskoding.familiar.core.computer

import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ComputerFormTest {
    private val valid = ComputerForm(label = "Workstation", host = "workstation", port = "", username = "user")

    private fun saved(form: ComputerForm) = validateComputer(form).getOrNull()

    private fun problems(form: ComputerForm) = validateComputer(form).errorOrNull()?.byField.orEmpty()

    @Test
    fun anEmptyPortIs22() =
        assertEquals(NewComputer("Workstation", SshAddress("workstation", 22, "user")), saved(valid))

    @Test
    fun portsAreCheckedAtTheirLimits() {
        assertEquals(1, saved(valid.copy(port = "1"))?.address?.port)
        assertEquals(65_535, saved(valid.copy(port = " 65535 "))?.address?.port)
        for (bad in listOf("0", "65536", "-1", "+22", "2 2", "22.0", "ssh", "99999999999999999999", "\u0662\u0662")) {
            assertEquals(mapOf(ComputerField.Port to FieldProblem.NotAPort), problems(valid.copy(port = bad)), bad)
        }
    }

    @Test
    fun addressesOfEveryKindAreAccepted() {
        val accepted = mapOf(
            "192.168.1.20" to "192.168.1.20",
            "fe80::1%wlan0" to "fe80::1%wlan0",
            "[::1]" to "::1",
            "studio.tail1234.ts.net." to "studio.tail1234.ts.net.",
            " studio " to "studio",
            "b\u00fcro.local" to "b\u00fcro.local",
        )
        for ((typed, stored) in accepted) assertEquals(stored, saved(valid.copy(host = typed))?.address?.host, typed)
    }

    @Test
    fun whatIsNotAnAddressIsRefused() {
        val pasted = listOf("my computer", "ssh://studio", "studio/home", "user@studio", "studio:22")
        for (bad in pasted + listOf("-oProxy=x", "[]", "stu\u0000dio", "[::1", "a;b")) {
            assertEquals(mapOf(ComputerField.Host to FieldProblem.NotAnAddress), problems(valid.copy(host = bad)), bad)
        }
    }

    @Test
    fun everyProblemIsReportedAtOnce() = assertEquals(
        mapOf(
            ComputerField.Host to FieldProblem.Missing,
            ComputerField.Port to FieldProblem.NotAPort,
            ComputerField.Username to FieldProblem.Missing,
        ),
        problems(ComputerForm(port = "x", username = "  ")),
    )

    @Test
    fun anEmptyLabelBecomesTheAddress() {
        assertEquals("::1", saved(valid.copy(label = " ", host = "[::1]"))?.label)
        assertEquals(100, saved(valid.copy(label = "", host = "h".repeat(255)))?.label?.length)
    }

    @Test
    fun textsLongerThanTheStoreHoldsAreRefused() {
        assertEquals(100, saved(valid.copy(label = "n".repeat(100)))?.label?.length)
        assertEquals(FieldProblem.TooLong, problems(valid.copy(label = "n".repeat(101)))[ComputerField.Label])
        assertEquals(FieldProblem.TooLong, problems(valid.copy(host = "h".repeat(256)))[ComputerField.Host])
        assertEquals(FieldProblem.TooLong, problems(valid.copy(username = "u".repeat(256)))[ComputerField.Username])
    }

    @Test
    fun aUserNameHasNoSpaces() {
        assertEquals("dev@corp", saved(valid.copy(username = "dev@corp"))?.address?.username)
        assertEquals(FieldProblem.NotAUsername, problems(valid.copy(username = "a b"))[ComputerField.Username])
    }

    @Test
    fun onlyTheRangeOfTailscaleIsNamedSo() {
        listOf("100.64.0.0", "100.127.255.255", " 100.100.1.2 ").forEach { assertTrue(isTailscaleAddress(it), it) }
        val others = listOf(
            "100.63.255.255",
            "100.128.0.0",
            "101.64.0.1",
            "100.64.0",
            "100.64.0.0.1",
            "100.64.0.256",
            "100.64.0.",
            "100.64.0.+1",
            "100.\u0666\u0664.0.1",
            "desk.lan",
            "",
        )
        others.forEach { assertFalse(isTailscaleAddress(it), it) }
    }
}
