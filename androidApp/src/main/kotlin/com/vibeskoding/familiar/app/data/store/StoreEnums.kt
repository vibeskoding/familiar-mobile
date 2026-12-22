package com.vibeskoding.familiar.app.data.store

import app.cash.sqldelight.ColumnAdapter

/**
 * A closed set stored as a short text code; the code is what the `CHECK` constraint of its column lists. The closed-set
 * types of this file are public only because the generated query classes, which are public, take them as parameters.
 */
interface Coded {
    val code: String
}

/** What the owner decided on a card (US-040.1). */
enum class ApprovalDecision(override val code: String) : Coded {
    Allowed("allowed"),
    Denied("denied"),
    Answered("answered"),
}

/** How the owner proved the decision: a biometric, the device credential, or nothing (the deny key, SR-09). */
enum class AuthMethod(override val code: String) : Coded {
    Biometric("biometric"),
    DeviceCredential("device_credential"),
    None("none"),
}

/** The four kinds of the notification rule engine (`02-architecture.md` section 9). */
enum class NotificationKind(override val code: String) : Coded {
    NeedsInput("needs_input"),
    Approval("approval"),
    Completed("completed"),
    Failed("failed"),
}

/**
 * Maps an enum to its text column and back through [codeOf]; a code that no entry has fails loudly instead of
 * defaulting. The session state is the enum of `shared-core` (wire name `key`), the other closed sets are [Coded].
 */
internal class CodedAdapter<T : Enum<T>>(entries: Collection<T>, private val codeOf: (T) -> String) :
    ColumnAdapter<T, String> {
    private val byCode: Map<String, T> = entries.associateBy(codeOf)

    override fun decode(databaseValue: String): T =
        checkNotNull(byCode[databaseValue]) { "unknown code '$databaseValue' in a closed-set column" }

    override fun encode(value: T): String = codeOf(value)
}

/** The adapter of a [Coded] enum. */
internal fun <T> codedAdapter(entries: Collection<T>): CodedAdapter<T> where T : Enum<T>, T : Coded =
    CodedAdapter(entries) { it.code }
