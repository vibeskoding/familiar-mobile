package com.vibeskoding.familiar.core.compose

/**
 * The model aliases and effort levels of the program's documented `/model <alias>` and `/effort <level>`
 * (familiar-vscode `composer-protocol`, 94ccf7fc; US-033). They are shown as the program names them.
 */
public val MODEL_ALIASES: List<String> = listOf("default", "opus", "fable", "sonnet", "haiku")

public val EFFORT_LEVELS: List<String> = listOf("low", "medium", "high", "xhigh", "max")

public fun modelCommandOf(alias: String): String = "/model $alias"

public fun effortCommandOf(level: String): String = "/effort $level"
