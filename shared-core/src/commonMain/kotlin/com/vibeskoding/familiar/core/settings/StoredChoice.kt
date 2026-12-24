package com.vibeskoding.familiar.core.settings

/** One value of a [TextSetting] that offers a few choices; [key] is what the store keeps. */
public interface StoredChoice {
    public val key: String
}

/** The choice stored as [key]; a value that is none of these is [fallback], so a damaged store never breaks a screen. */
internal fun <C : StoredChoice> List<C>.stored(key: String, fallback: C): C = firstOrNull { it.key == key } ?: fallback
