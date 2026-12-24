package com.vibeskoding.familiar.core.settings

/** A stored preference: its [key] in the phone's store and the [default] a fresh install starts with. */
public sealed interface Setting<T : Any> {
    public val key: String
    public val default: T
}

/** An on/off preference. */
public data class SwitchSetting(override val key: String, override val default: Boolean) : Setting<Boolean>

/** A preference with a text value: a choice key, a number as text, or a name. */
public data class TextSetting(override val key: String, override val default: String) : Setting<String>
