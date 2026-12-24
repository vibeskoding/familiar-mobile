package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.adapter.cli.StrictJsonScanner
import com.vibeskoding.familiar.adapter.cli.string
import com.vibeskoding.familiar.core.approval.ProposedRule
import com.vibeskoding.familiar.core.approval.RuleDestination
import com.vibeskoding.familiar.core.approval.RulePlace
import com.vibeskoding.familiar.core.approval.RuleProposal
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** The most rules and folders of one proposal, and its most bytes: what a card can show in full (the hook's bounds). */
private const val MAX_RULES = 50
private const val MAX_PROPOSAL_BYTES = 16 * 1024
private val TOOL_NAME = Regex("[A-Za-z0-9_.:-]{1,200}")

/**
 * Reads the computer's own "don't ask again" proposal of a request, or null when any part of it may not be offered.
 * The rules are those of Familiar for Visual Studio Code (`permission-rules.js`) and of the hook, which checks them
 * again: only entries that add an allow rule or a folder, at least one allow rule, nothing unknown. O(n).
 */
internal object ProposalReader {
    fun read(raw: String?): RuleProposal? {
        val entries = raw?.let(::canonicalList) ?: return null
        val places = entries.map(::placeOf)
        val offered = places.filterNotNull()
        val rules = offered.flatMap { it.rules }
        val complete = offered.size == entries.size && rules.size <= MAX_RULES
        val allows = rules.any { it !is ProposedRule.Folder }
        return if (complete && allows) RuleProposal(joined(offered), raw) else null
    }

    /**
     * The entries, when [raw] is written exactly as a JSON writer writes it: that rules out a name that is there twice,
     * a name written with escapes and space between the parts, which the hook refuses too.
     */
    private fun canonicalList(raw: String): JsonArray? {
        if (raw.encodeToByteArray().size > MAX_PROPOSAL_BYTES || !StrictJsonScanner(raw).isValid()) return null
        return (Json.parseToJsonElement(raw) as? JsonArray)?.takeIf { it.toString() == raw }
    }

    private fun placeOf(entry: JsonElement): RulePlace? {
        val fields = entry as? JsonObject
        val destination = RuleDestination.entries.find { it.key == fields?.get("destination").string() }
        val rules = when (fields?.get("type").string()) {
            "addRules" -> fields?.takeIf { it.isAllowRule() }?.listOf("rules", ::ruleOf)
            "addDirectories" -> fields?.takeIf { it.keys == FOLDER_KEYS }?.listOf("directories", ::folderOf)
            else -> null
        }
        return if (destination == null || rules == null) null else RulePlace(destination, rules)
    }

    private fun JsonObject.isAllowRule() = keys == RULE_KEYS && get("behavior").string() == "allow"

    private fun JsonObject.listOf(key: String, read: (JsonElement) -> ProposedRule?): List<ProposedRule>? {
        val items = (get(key) as? JsonArray).orEmpty()
        val rules = items.mapNotNull(read)
        return rules.takeIf { it.isNotEmpty() && it.size == items.size }
    }

    private fun ruleOf(item: JsonElement): ProposedRule? {
        val rule = item as? JsonObject
        val tool = rule?.get("toolName").string()?.takeIf(TOOL_NAME::matches)
        val pattern = rule?.get("ruleContent").string()
        return when {
            tool == null -> null
            rule?.keys == setOf("toolName") -> ProposedRule.EveryUse(tool)
            rule?.size == 2 && !pattern.isNullOrEmpty() -> ProposedRule.Matching(tool, pattern)
            else -> null
        }
    }

    private fun folderOf(item: JsonElement): ProposedRule? =
        item.string()?.takeIf { it.startsWith('/') && '\u0000' !in it }?.let(ProposedRule::Folder)

    /** One group per destination, in the order in which each first appears. */
    private fun joined(places: List<RulePlace>): List<RulePlace> = places
        .groupBy(RulePlace::destination, RulePlace::rules)
        .map { (destination, rules) -> RulePlace(destination, rules.flatten()) }

    private val RULE_KEYS = setOf("type", "rules", "behavior", "destination")
    private val FOLDER_KEYS = setOf("type", "directories", "destination")
}
