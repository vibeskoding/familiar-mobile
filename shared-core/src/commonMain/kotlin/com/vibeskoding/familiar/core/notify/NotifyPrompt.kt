package com.vibeskoding.familiar.core.notify

import kotlin.time.Duration.Companion.days

/** How long the line about missing notifications stays away after the person hid it (US-056.2). */
internal val HIDDEN_FOR = 7.days

/** What the app says about the permission to notify. */
public enum class NotifyPrompt {
    Nothing,

    /** Why it matters, before Android asks; once, when the person first opens or starts a session. */
    Explain,

    /** One line on the session list: what is lost while notifications are off. */
    Off,
}

/** What the person did so far: read the explanation, and hid the line at [hiddenAtMs] (epoch). */
public data class NotifyConsent(val wasExplained: Boolean = false, val hiddenAtMs: Long? = null)

/** What the person looks at. */
public data class NotifyPlace(val session: Boolean, val sessionList: Boolean)

/** The prompt at [nowMs] (US-056). A clock that was set back shows the line again rather than never. O(1). */
public fun promptOf(isAllowed: Boolean, consent: NotifyConsent, place: NotifyPlace, nowMs: Long): NotifyPrompt = when {
    isAllowed -> NotifyPrompt.Nothing
    !consent.wasExplained -> if (place.session) NotifyPrompt.Explain else NotifyPrompt.Nothing
    place.sessionList && !isHidden(consent.hiddenAtMs, nowMs) -> NotifyPrompt.Off
    else -> NotifyPrompt.Nothing
}

private fun isHidden(sinceMs: Long?, nowMs: Long): Boolean =
    sinceMs != null && nowMs - sinceMs in 0 until HIDDEN_FOR.inWholeMilliseconds
