package com.vibeskoding.familiar.host.agent

/**
 * User-visible text that names the agent. Only the adapter supplies it, so no other module contains an agent name
 * (LC-29, TE-03). The app shows [worksWithLabel] where the plan says "works with ...".
 */
public interface AdapterCopy {
    /** Plain-text label such as "Works with <agent>". */
    public val worksWithLabel: String

    /** The command the agent installs on the computer, as the user types it. */
    public val commandName: String

    /** The name of the agent's command line in the features of a problem report. */
    public val agentName: String

    /** Settings files of the agent, below a home folder, that everybody has: their paths may stay in a report. */
    public val publicFiles: List<String>
}
