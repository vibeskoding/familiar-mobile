package com.vibeskoding.familiar.core.notify

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds

private const val HIDDEN_AT = 1_800_000_000_000L

/** US-056: when the app asks for the permission to notify, and when it only says what is lost. */
class NotifyPromptTest {
    private val list = NotifyPlace(session = false, sessionList = true)
    private val session = NotifyPlace(session = true, sessionList = false)
    private val both = NotifyPlace(session = true, sessionList = true)
    private val asked = NotifyConsent(wasExplained = true)

    private fun prompt(
        consent: NotifyConsent,
        place: NotifyPlace,
        isAllowed: Boolean = false,
        nowMs: Long = HIDDEN_AT,
    ) = promptOf(isAllowed, consent, place, nowMs)

    @Test
    fun nothingIsAskedBeforeTheFirstSession() {
        assertEquals(NotifyPrompt.Nothing, prompt(NotifyConsent(), list))
        assertEquals(NotifyPrompt.Explain, prompt(NotifyConsent(), session))
        assertEquals(NotifyPrompt.Explain, prompt(NotifyConsent(), both))
    }

    @Test
    fun theExplanationComesOnceAndThenALineOnTheListSaysWhatIsLost() {
        assertEquals(NotifyPrompt.Nothing, prompt(asked, session))
        assertEquals(NotifyPrompt.Off, prompt(asked, list))
        assertEquals(NotifyPrompt.Off, prompt(asked, both))
    }

    @Test
    fun aPhoneThatMayNotifyIsLeftAlone() {
        listOf(NotifyConsent(), asked).forEach { consent ->
            assertEquals(NotifyPrompt.Nothing, prompt(consent, both, isAllowed = true))
        }
    }

    @Test
    fun aHiddenLineStaysAwayForSevenDays() {
        fun after(time: Duration) =
            prompt(asked.copy(hiddenAtMs = HIDDEN_AT), list, nowMs = HIDDEN_AT + time.inWholeMilliseconds)
        assertEquals(NotifyPrompt.Nothing, after(0.days))
        assertEquals(NotifyPrompt.Nothing, after(6.days))
        assertEquals(NotifyPrompt.Nothing, after(7.days - 1.milliseconds))
        assertEquals(NotifyPrompt.Off, after(7.days))
        assertEquals(NotifyPrompt.Off, after(8.days))
        assertEquals(NotifyPrompt.Off, after((-1).days), "the clock was set back")
    }
}
