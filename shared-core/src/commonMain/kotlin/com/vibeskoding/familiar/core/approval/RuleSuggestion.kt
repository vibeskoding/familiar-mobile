package com.vibeskoding.familiar.core.approval

/** Where the computer keeps a rule. The card shows it in words next to the rule. */
public enum class RuleDestination(public val key: String) {
    Session("session"),
    LocalSettings("localSettings"),
    ProjectSettings("projectSettings"),
    UserSettings("userSettings"),
}

/**
 * One rule the computer's program itself suggested for a request (owner decision 2026-12-24, "Always allow"). The app
 * never writes a rule of its own: [raw] is the suggestion byte for byte as received and is what the signed answer
 * returns. [rules] are its exact rule texts for the card. No suggestion is ever preselected.
 */
public data class RuleSuggestion(val rules: List<String>, val destination: RuleDestination, val raw: String)
