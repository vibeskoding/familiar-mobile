package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.core.approval.ProposedRule
import com.vibeskoding.familiar.core.approval.RuleDestination
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** The same accepted and refused proposals as in `host-package/test/hook.test.js`: phone and hook must agree. */
class ProposalReaderTest {
    private val add = NPM_RULE.removeSurrounding("[", "]")
    private val folder = """{"type":"addDirectories","directories":["/srv/a b"],"destination":"session"}"""

    private val allow = """"behavior":"allow""""
    private val ask = """"behavior":"ask""""

    private fun denying() = add.replace(allow, """"behavior":"deny"""")

    private fun rules(count: Int) = (1..count).joinToString(",") { """{"toolName":"T$it"}""" }

    private fun wholeTools(count: Int) =
        """[{"type":"addRules","rules":[${rules(count)}],"behavior":"allow","destination":"userSettings"}]"""

    private fun sized(bytes: Int): String {
        val frame = "[${add.replace("npm test:*", "")}]".length
        return "[${add.replace("npm test:*", "x".repeat(bytes - frame))}]"
    }

    @Test
    fun offersTheWholeProposalUnchanged() {
        val raw = "[$folder,$add,${folder.replace("/srv/a b", "/b")}]"
        val two = assertNotNull(ProposalReader.read(raw))
        assertEquals(raw, two.raw)
        assertEquals(listOf(RuleDestination.Session, RuleDestination.LocalSettings), two.places.map { it.destination })
        assertEquals(listOf(ProposedRule.Folder("/srv/a b"), ProposedRule.Folder("/b")), two.places[0].rules)
        assertEquals(listOf(ProposedRule.Matching("Bash", "npm test:*")), two.places[1].rules)
        val whole = assertNotNull(ProposalReader.read("[${add.replace(""","ruleContent":"npm test:*"""", "")}]"))
        assertEquals(listOf(ProposedRule.EveryUse("Bash")), whole.places.single().rules)
        assertNotNull(ProposalReader.read(wholeTools(50)))
        assertNotNull(ProposalReader.read(sized(16_384)))
        assertNotNull(ProposalReader.read("[${add.replace("npm test:*", """echo \"}]\\ 日本""")}]"))
    }

    @Test
    fun offersNothingWhenAnyEntryDoesMoreThanAllow() {
        val refused = listOf(
            null,
            "",
            "null",
            "[]",
            "[$folder]",
            """[{"type":"setMode","mode":"acceptEdits","destination":"session"}]""",
            """[$add,{"type":"setMode","mode":"bypassPermissions","destination":"session"}]""",
            "[${denying()}]",
            "[${add.replace(allow, ask)}]",
            "[$add,${denying()}]",
            "[${add.replace("addRules", "replaceRules")}]",
            "[${add.replace("addRules", "removeRules")}]",
            "[${add.replace("addRules", "addEverything")}]",
            "[$add,${folder.replace("addDirectories", "removeDirectories")}]",
        )
        refused.forEach { assertNull(ProposalReader.read(it), it) }
    }

    @Test
    fun offersNothingWhenTheFormIsNotTheDocumentedOne() {
        val refused = listOf(
            "[$add,${folder.replace("/srv/a b", "../a")}]",
            "[$add,${folder.replace("\"/srv/a b\"", "")}]",
            "[${add.replace("localSettings", "managedSettings")}]",
            "[${add.replace(""","destination":"localSettings"""", "")}]",
            "[${add.replace(""""behavior":"allow",""", "")}]",
            "[$add,${folder.replace(""""destination"""", """"behavior":"allow","destination"""")}]",
            "[${add.replace(""""behavior"""", """"mode":"auto","behavior"""")}]",
            "[${add.replace(""""ruleContent"""", """"x":"y","ruleContent"""")}]",
            "[${add.replace("behavior", """behavi\u006fr""")}]",
            "[${add.replace(""""behavior":"allow"""", """"behavior":"allow","behavior":"allow"""")}]",
            "[${add.replace("npm test:*", "")}]",
            "[${add.replace(""""toolName":"Bash",""", "")}]",
            "[${add.replace("Bash", "Bash(*)")}]",
            "[${add.replace("\"npm test:*\"", "1")}]",
            "[ $add ]",
            "[$add,]",
            wholeTools(51),
            sized(16_385),
        )
        refused.forEach { assertNull(ProposalReader.read(it), it) }
    }
}
