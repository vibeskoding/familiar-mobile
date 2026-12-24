package com.vibeskoding.familiar.core.approval

/** Where the computer keeps a rule. The card shows it in words above the rules that go there. */
public enum class RuleDestination(public val key: String) {
    Session("session"),
    LocalSettings("localSettings"),
    ProjectSettings("projectSettings"),
    UserSettings("userSettings"),
}

/** One thing that a proposal would allow from now on. The texts come from the computer and are untrusted. */
public sealed interface ProposedRule {
    /** Uses of [tool] that fit [pattern], written by the computer's program as `tool(pattern)`. */
    public data class Matching(val tool: String, val pattern: String) : ProposedRule

    /** Every use of [tool]. */
    public data class EveryUse(val tool: String) : ProposedRule

    /** Access to the folder [path]. */
    public data class Folder(val path: String) : ProposedRule
}

/** The [rules] that would be kept at one [destination]. */
public data class RulePlace(val destination: RuleDestination, val rules: List<ProposedRule>)

/**
 * What the computer's program itself proposes for "Always allow" on one request (owner decision 2026-12-24, as in
 * Familiar for Visual Studio Code). The app never writes a rule of its own and never offers a part: [raw] is the whole
 * proposal byte for byte as received and is what the signed answer returns, or nothing is offered at all. [places] are
 * all of its rules, for the card. A proposal is never preselected.
 */
public data class RuleProposal(val places: List<RulePlace>, val raw: String)
