package com.vibeskoding.familiar.host.agent

/**
 * What an agent adapter can do on a given host. Behaviour follows capability probes, not version numbers, and a control
 * that needs a capability is hidden or disabled with a reason while the adapter does not declare it (plan section 15).
 * Every capability is absent until its spike records a mechanism.
 */
public enum class AgentCapability {
    JSON_SESSION_LIST,
    QUEUE_MESSAGE,
    APPROVAL_HOOKS,
    TRANSCRIPT_FORMAT,
    CONTEXT_COUNTS,
    AGENT_STOP,
    AGENT_TRANSCRIPT,
    BACKGROUND_TASKS,
    WORKFLOW_RUNS,
    WORKFLOW_STOP,
    FORK_REWIND,
    SETUP_READ,
    SETUP_WRITE,
}

/** Immutable set of capabilities. Membership is O(1) and the set never changes after construction. */
public class CapabilitySet private constructor(private val present: Set<AgentCapability>) {
    /** True when the adapter declares [capability]. */
    public operator fun contains(capability: AgentCapability): Boolean = capability in present

    /** The declared capabilities, in declaration order. */
    public val all: List<AgentCapability> get() = AgentCapability.entries.filter { it in present }

    /** A set with every capability of this one plus [capability]. */
    public fun with(capability: AgentCapability): CapabilitySet = CapabilitySet(present + capability)

    override fun equals(other: Any?): Boolean = other is CapabilitySet && other.present == present

    override fun hashCode(): Int = present.hashCode()

    override fun toString(): String = "CapabilitySet($all)"

    public companion object {
        /** No capability declared: the state of every adapter before its probes run. */
        public val NONE: CapabilitySet = CapabilitySet(emptySet())

        /** A set of exactly the given capabilities. */
        public fun of(vararg capabilities: AgentCapability): CapabilitySet = CapabilitySet(capabilities.toSet())
    }
}
