package com.vibeskoding.familiar.host.records

/** A closed set stored as a short text code; the code is what the `CHECK` constraint of its column lists. */
public interface Coded {
    public val code: String
}

/** What the owner decided on a card (US-040.1). */
public enum class ApprovalDecision(override val code: String) : Coded {
    Allowed("allowed"),
    Denied("denied"),
    Answered("answered"),
}

/** How the owner proved the decision: a biometric, the device credential, or nothing (the deny key, SR-09). */
public enum class AuthMethod(override val code: String) : Coded {
    Biometric("biometric"),
    DeviceCredential("device_credential"),
    None("none"),
}

/** The four kinds of the notification rule engine (`02-architecture.md` section 9). */
public enum class NotificationKind(override val code: String) : Coded {
    NeedsInput("needs_input"),
    Approval("approval"),
    Completed("completed"),
    Failed("failed"),
}
