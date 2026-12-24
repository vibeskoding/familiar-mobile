package com.vibeskoding.familiar.app.ui.composer

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.vibeskoding.familiar.app.composer.TestServices
import com.vibeskoding.familiar.app.composer.composerPorts
import com.vibeskoding.familiar.app.composer.testSession
import com.vibeskoding.familiar.app.data.composer.Drafts
import com.vibeskoding.familiar.app.data.composer.OutboxDesk
import com.vibeskoding.familiar.app.data.composer.OutboxStore
import com.vibeskoding.familiar.app.presentation.composer.ComposerPresenter
import com.vibeskoding.familiar.app.presentation.composer.MentionPresenter
import com.vibeskoding.familiar.core.compose.PromptLimits
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.host.composer.MentionSource
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.After
import org.junit.Rule

/** The box and the messages on their way, joined to the real outbox; only the computer is played by the test. */
@OptIn(ExperimentalCoroutinesApi::class, ExperimentalTestApi::class)
internal open class DockRig {
    protected val dispatcher = StandardTestDispatcher()
    protected val scope = CoroutineScope(dispatcher)
    protected val services = TestServices(scope, { dispatcher.scheduler.currentTime })
    protected val phone = services.platform.phoneState
    private val drafts = Drafts(phone, scope, dispatcher)
    protected val desk = OutboxDesk(services.composerPorts(), scope, OutboxStore(phone), drafts)
        .also(OutboxDesk::start)
    protected val presenter =
        ComposerPresenter(testSession, desk, services.composerPorts(), scope)
    protected val mentions =
        MentionPresenter(testSession, { MentionSource(services.connections) }, { services.sessions }, dispatcher)
    protected val field = TextFieldState()
    protected val opened = mutableListOf<String>()
    protected val places = ComposerPlaces({ opened += "sessions" }, { opened += "terminal" })

    @get:Rule
    val compose = createComposeRule()

    @After
    fun stop() = scope.cancel()

    protected fun show(turn: TurnState = TurnState.Idle, online: Boolean = true) {
        services.feed.turnState.value = turn
        services.connect(online)
        compose.setContent {
            FamiliarTheme {
                Column {
                    OutgoingList(presenter)
                    ComposerDock(presenter, mentions, { field }, places)
                }
            }
        }
        settle()
    }

    protected fun settle(millis: Long = PromptLimits.SETTLE_MILLIS) {
        compose.waitForIdle()
        dispatcher.scheduler.advanceTimeBy(millis)
        dispatcher.scheduler.runCurrent()
        compose.waitForIdle()
    }

    protected fun type(text: String) = compose.onNodeWithContentDescription("Message").performTextInput(text)

    protected fun tap(name: String) {
        compose.onNodeWithContentDescription(name).performClick()
        settle()
    }
}
