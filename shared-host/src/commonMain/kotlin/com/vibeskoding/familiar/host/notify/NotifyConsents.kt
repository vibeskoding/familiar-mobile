package com.vibeskoding.familiar.host.notify

import com.vibeskoding.familiar.core.notify.NotifyConsent
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.repository.RepositoryError
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private const val NAMESPACE = "computers.notify"
private const val EXPLAINED = "explained"
private const val HIDDEN_AT = "hidden_at"

/** Remembers on the phone what the person did about the permission to notify (US-056). */
public class NotifyConsents(private val store: PhoneState, private val clock: WallClock) {
    public val current: Flow<NotifyConsent> = store.entries(NAMESPACE).map { read ->
        val values = read.getOrNull().orEmpty()
        NotifyConsent(wasExplained = EXPLAINED in values, hiddenAtMs = values[HIDDEN_AT]?.toLongOrNull())
    }

    /** The person has seen why it matters, whatever they chose. */
    public suspend fun explained(): Outcome<Unit, RepositoryError> =
        store.write(NAMESPACE, mapOf(EXPLAINED to clock.nowMillis().toString()))

    /** The person hid the line on the session list. */
    public suspend fun hide(): Outcome<Unit, RepositoryError> =
        store.write(NAMESPACE, mapOf(HIDDEN_AT to clock.nowMillis().toString()))
}
