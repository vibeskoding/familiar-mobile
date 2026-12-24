package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.driver.ModeCycle
import com.vibeskoding.familiar.core.driver.SessionMode

/**
 * The order seen on the screen of 2.1.348 on 2026-12-22, by Familiar for Visual Studio Code, in a session that had
 * every mode. The CLI's public page on permission modes (read 2026-12-24) says the same: bypassPermissions and auto
 * come last in the cycle, in that order. It names no version, so it does not add one here.
 */
private val BYPASS_BEFORE_AUTO = ModeCycle(
    listOf(
        SessionMode.AskFirst,
        SessionMode.EditFreely,
        SessionMode.PlanOnly,
        SessionMode.Bypass,
        SessionMode.Auto,
    ),
)

/** Only versions whose order was seen on the screen. */
private val CYCLES: Map<String, ModeCycle> = mapOf("2.1.348" to BYPASS_BEFORE_AUTO)

/** The recorded mode cycle of the CLI [version], or null: the order is then not known and must not be guessed. */
public fun modeCycleOf(version: String?): ModeCycle? = CYCLES[version]
