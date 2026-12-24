package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.host.terminal.GuardedAction

/**
 * What [version] turns off (US-012.5): every flow that is proven on some version and not on this one, read from the
 * table that gates the keys, never from a second one. A flow that is proven nowhere is no matter of the version.
 * O(versions), a handful.
 */
internal fun actionsOff(version: String): Set<GuardedAction> =
    PROVEN.values.flatten().toSet() - PROVEN[version].orEmpty()
