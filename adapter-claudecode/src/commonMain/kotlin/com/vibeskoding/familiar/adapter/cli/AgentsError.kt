package com.vibeskoding.familiar.adapter.cli

/** Why the output of the agent list command could not be read. */
internal sealed interface AgentsError {
    /** The output is not JSON. */
    data object NotJson : AgentsError

    /** The output is JSON, but not an array. */
    data object NotArray : AgentsError

    /** The output is longer than [max] characters; it is refused before it is parsed. */
    data class TooLarge(val max: Int) : AgentsError
}
