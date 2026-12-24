package com.vibeskoding.familiar.core.approval

/** What the person decided on a card. Only [Deny] works without the fingerprint, face or screen lock (DEC-04). */
public sealed interface PersonAnswer {
    /** Allows this one use. */
    public data object AllowOnce : PersonAnswer

    /** Allows it and returns the computer's own rule proposal unchanged. */
    public data object AlwaysAllow : PersonAnswer

    /** Refuses, or skips a question, or keeps planning, with no text. */
    public data object Deny : PersonAnswer

    /** Refuses and tells the agent [reason], whole. */
    public data class DenyWithReason(val reason: String) : PersonAnswer

    /** The chosen labels or own words per question text. */
    public data class Answers(val byQuestion: Map<String, String>) : PersonAnswer

    /** Accepts the plan as it was shown. */
    public data object ApprovePlan : PersonAnswer
}
