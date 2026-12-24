package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.approval.InstallError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SettingsTextTest {
    private val entries = listOf(
        SettingsEntry(listOf("hooks", "PermissionRequest"), """{"hooks":[{"command":"OURS 1"}]}"""),
        SettingsEntry(listOf("hooks", "Stop"), """{"hooks":[{"command":"OURS 2"}]}"""),
        SettingsEntry(listOf("permissions", "deny"), "\"OURS deny\""),
    )
    private val pretty = """
        {
          "env": { "TOKEN": "a\"}],b" },
          "hooks": {
            "Stop": [
              { "matcher": "", "hooks": [ { "type": "command", "command": "mine" } ] }
            ]
          },
          "permissions": {
            "allow": ["Bash(ls:*)", "Read"],
            "deny": [
              "Read(./.env)",
              "Edit(/x)"
            ]
          },
          "n": [1, 2.5e3, true, null]
        }
    """.trimIndent() + "\n"

    private fun isOurs(list: List<String>, json: String): Boolean = "OURS" in json && list.size == 2

    private fun merge(text: String?): MergedSettings = assertNotNull(SettingsText.merged(text, entries).getOrNull())

    @Test
    fun installAndUninstallLeaveEveryOtherByte() {
        val files = listOf(
            pretty,
            "{}",
            "{ }\n",
            """{"hooks":{}}""",
            """{"hooks":{"Stop":[]},"permissions":{"deny":[ ]}}""",
            """
            {
              "a" : 1
            }
            """.replace("\n", "\r\n"),
            """{"a":{"hooks":{"Stop":["OURS nested"]}}}""",
        )
        files.forEach { before ->
            val merged = merge(before)
            assertTrue(isJson(merged.text), merged.text)
            assertEquals(entries.toSet(), SettingsText.ours(merged.text, ::isOurs)?.toSet())
            assertEquals(before, SettingsText.removed(merged.text, merged.created, ::isOurs))
        }
    }

    @Test
    fun aMissingFileStartsAsAnEmptyObject() {
        val merged = merge(null)
        val all = listOf("hooks", "hooks.PermissionRequest", "hooks.Stop", "permissions", "permissions.deny")
        assertEquals(all, merged.created)
        assertEquals("{}", SettingsText.removed(merged.text, merged.created, ::isOurs))
    }

    @Test
    fun whatOthersAddedLaterStays() {
        val merged = merge("{}")
        val touched = merged.text
            .replace("""{"hooks":[{"command":"OURS 2"}]}""", """{"hooks":[{"command":"OURS 2"}]}, {"hooks":[]}""")
            .replace(""""OURS deny"""", """"theirs","OURS deny","too"""")
        assertEquals(
            """{"hooks":{"Stop":[{"hooks":[]}]},"permissions":{"deny":["theirs","too"]}}""",
            SettingsText.removed(touched, merged.created, ::isOurs),
        )
    }

    @Test
    fun newLinesFollowTheOnesThatAreThere() {
        val lines = merge(pretty).text.lines()
        assertTrue("      \"OURS deny\"" in lines, lines.joinToString("\n"))
    }

    @Test
    fun aFileThatCannotBeReadSafelyIsLeftAlone() {
        val unreadable = listOf(
            "[]",
            "{",
            "// note\n{}",
            """{"a":1,"a":2}""",
            """{"hooks":[]}""",
            """{"hooks":{"Stop":{}}}""",
            """{"permissions":{"deny":"x"}}""",
            """{"hooks":null}""",
        )
        unreadable.forEach {
            assertEquals(InstallError.SettingsUnreadable, SettingsText.merged(it, entries).errorOrNull(), it)
        }
        assertNull(SettingsText.removed("{", emptyList(), ::isOurs))
        assertEquals(
            InstallError.HooksDisabled,
            SettingsText.merged("""{"disableAllHooks": true}""", entries).errorOrNull(),
        )
        assertNotNull(SettingsText.merged("""{"disableAllHooks":false}""", entries).getOrNull())
    }
}
