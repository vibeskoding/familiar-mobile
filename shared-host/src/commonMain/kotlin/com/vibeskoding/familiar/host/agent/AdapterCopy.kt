package com.vibeskoding.familiar.host.agent

/**
 * User-visible text that names the agent. Only the adapter supplies it, so no other module contains an agent name
 * (LC-29, TE-03). The app shows [worksWithLabel] where the plan says "works with ...".
 */
public interface AdapterCopy {
    /** Plain-text label such as "Works with <agent>". */
    public val worksWithLabel: String
}
