package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.host.agent.AdapterCopy

/** The only place the product names the agent it works with; plain text, no logo, per the trademark rule. */
public object CliAdapterCopy : AdapterCopy {
    override val worksWithLabel: String = "Works with Claude Code"

    override val commandName: String = "claude"
}
