package com.vibeskoding.familiar.app.approvals

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.withResumed
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.app.presentation.approvals.CardUi
import com.vibeskoding.familiar.app.presentation.approvals.CardsSetupModel
import com.vibeskoding.familiar.app.presentation.approvals.CardsUi
import com.vibeskoding.familiar.app.presentation.approvals.DecisionModel
import com.vibeskoding.familiar.app.presentation.approvals.HistoryModel
import com.vibeskoding.familiar.app.presentation.approvals.LockModel
import com.vibeskoding.familiar.app.presentation.approvals.LockUi
import com.vibeskoding.familiar.app.presentation.approvals.OutcomesUi
import com.vibeskoding.familiar.app.presentation.approvals.SessionDecisions
import com.vibeskoding.familiar.app.ui.approvals.ApprovalsButton
import com.vibeskoding.familiar.app.ui.approvals.CardWays
import com.vibeskoding.familiar.app.ui.approvals.CardsNotice
import com.vibeskoding.familiar.app.ui.approvals.CardsSetupScreen
import com.vibeskoding.familiar.app.ui.approvals.ConsentActions
import com.vibeskoding.familiar.app.ui.approvals.DecisionScreen
import com.vibeskoding.familiar.app.ui.approvals.HistoryActions
import com.vibeskoding.familiar.app.ui.approvals.HistoryScreen
import com.vibeskoding.familiar.app.ui.approvals.InstalledActions
import com.vibeskoding.familiar.app.ui.approvals.LockPage
import com.vibeskoding.familiar.app.ui.approvals.NewKeyActions
import com.vibeskoding.familiar.app.ui.approvals.OutcomeActions
import com.vibeskoding.familiar.app.ui.approvals.RemovalActions
import com.vibeskoding.familiar.app.ui.approvals.SessionCards
import com.vibeskoding.familiar.app.ui.approvals.SetupActions
import com.vibeskoding.familiar.core.approval.PersonAnswer
import com.vibeskoding.familiar.core.approval.cardLine
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.records.ApprovalLog
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** The screens of the approvals: one request in full, the cards of a computer, and the history. */
internal class ApprovalsFeature(
    private val decisions: () -> DecisionModel,
    private val setup: () -> CardsSetupModel,
    private val log: () -> ApprovalLog,
) : Feature {
    override fun owns(destination: Destination): Boolean = destination is Destination.Decision ||
        destination is Destination.ComputerCards || destination == Destination.ApprovalHistory

    @Composable
    override fun Content(destination: Destination, navigator: Navigator, modifier: Modifier) {
        when {
            destination is Destination.Decision -> DecisionPane(decisions(), destination.id, navigator, modifier)

            destination is Destination.ComputerCards -> SetupPane(setup(), destination.computerId, navigator, modifier)

            destination == Destination.ApprovalHistory ->
                HistoryPane(remember { HistoryModel(log()) }, navigator, modifier)
        }
    }
}

/** Sends the answer in the scope of the place that shows the card, so the prompt ends when the card goes away. */
@Composable
private fun rememberAnswer(model: DecisionModel): (CardUi, PersonAnswer) -> Unit {
    val scope = rememberCoroutineScope()
    val allow = stringResource(R.string.approvals_allow_once)
    val always = stringResource(R.string.approvals_always_confirm)
    val plan = stringResource(R.string.approvals_approve_plan)
    val deny = stringResource(R.string.approvals_deny)
    val send = stringResource(R.string.approvals_send_answer)
    return remember(model, scope, allow) {
        { card, answer ->
            val action = when (answer) {
                PersonAnswer.AllowOnce -> allow
                PersonAnswer.AlwaysAllow -> always
                PersonAnswer.ApprovePlan -> plan
                PersonAnswer.Deny, is PersonAnswer.DenyWithReason -> deny
                is PersonAnswer.Answers -> send
            }
            val reason = "$action: ${cardLine(card.request.tool)}"
            scope.launch { model.answer(card.request.decision.id, answer, reason) }
        }
    }
}

@Composable
internal fun SetupPane(model: CardsSetupModel, computerId: Long, navigator: Navigator, modifier: Modifier) {
    val reason = stringResource(R.string.approvals_setup_new_key)
    val ui by remember(model, computerId) { model.page(computerId) }.collectAsStateWithLifecycle(null)
    LaunchedEffect(model, computerId) { model.look(computerId) }
    val actions = remember(model, computerId, navigator, reason) {
        SetupActions(
            onBack = navigator::back,
            onLook = { model.look(computerId) },
            onPrepare = { model.prepare(computerId) },
            onConfirm = { model.confirm(computerId, it) },
            consent = ConsentActions(
                onInstall = { seen, confirmed -> model.install(computerId, seen, confirmed) },
                onDecline = { model.decline(computerId) },
                onClose = { model.close(computerId) },
            ),
            installed = InstalledActions(
                removal = RemovalActions(
                    onAsk = { model.removal.ask(computerId) },
                    onRemove = { model.removal.remove(computerId) },
                    onRestore = { model.removal.restore(computerId) },
                    onClose = { model.close(computerId) },
                    timeOf = ::localTime,
                ),
                newKey = NewKeyActions(
                    onAsk = { model.askNewKey(computerId) },
                    onRenew = { model.renewKey(computerId, reason) },
                    onClose = { model.close(computerId) },
                ),
            ),
        )
    }
    ui?.let { CardsSetupScreen(it, actions, modifier) }
}

/** The Approvals button of a session with its popup; nothing while the popup would be empty. */
@Composable
internal fun SessionOutcomesSlot(model: DecisionModel, session: SessionRef, navigator: Navigator, modifier: Modifier) {
    val ui by remember(model, session) { model.outcomes(session) }.collectAsStateWithLifecycle(OutcomesUi())
    val actions = remember(model, navigator) {
        OutcomeActions(model::markSeen, onDetails = { navigator.open(Destination.Decision(it.request.decision.id)) })
    }
    ApprovalsButton(ui, actions, modifier)
}

/** The open requests of a session, or why none can come. */
@Composable
internal fun SessionDecisionsSlot(
    model: DecisionModel,
    setup: CardsSetupModel,
    session: SessionRef,
    navigator: Navigator,
    modifier: Modifier,
) {
    val shown by remember(model, session) { model.session(session) }.collectAsStateWithLifecycle(SessionDecisions())
    val cards by remember(setup, session.computerId) { setup.cards(session.computerId) }
        .collectAsStateWithLifecycle(CardsUi.NotChecked)
    LaunchedEffect(setup, session.computerId) { setup.lookOnce(session.computerId) }
    Column(modifier) {
        val ways = CardWays(
            onOpenTerminal = { navigator.open(Destination.Terminal(session)) },
            onOpenCards = { navigator.open(Destination.ComputerCards(session.computerId)) },
        )
        SessionCards(shown, rememberAnswer(model), ways)
        if (shown.cards.isEmpty()) {
            CardsNotice(cards, { navigator.open(Destination.ComputerCards(session.computerId)) })
        }
    }
}

@Composable
private fun DecisionPane(model: DecisionModel, id: String, navigator: Navigator, modifier: Modifier) {
    val shown by remember(model, id) { model.card(id) }.collectAsStateWithLifecycle(null)
    val ways = CardWays(
        onOpenTerminal = { shown?.let { navigator.open(Destination.Terminal(it.request.decision.session)) } },
        onOpenCards = {
            shown?.let { navigator.open(Destination.ComputerCards(it.request.decision.session.computerId)) }
        },
    )
    DecisionScreen(shown, rememberAnswer(model), ways, navigator::back, modifier)
}

@Composable
private fun HistoryPane(model: HistoryModel, navigator: Navigator, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    val state by model.state.collectAsStateWithLifecycle()
    LaunchedEffect(model) { model.watch() }
    val actions = remember(model, navigator) {
        HistoryActions(
            onBack = navigator::back,
            onMore = { scope.launch { model.more() } },
            onRetry = { scope.launch { model.reload() } },
            onDelete = { scope.launch { model.clear() } },
            timeOf = ::localTime,
        )
    }
    HistoryScreen(state, actions, modifier)
}

private val TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm xxx")

private fun localTime(millis: Long): String = TIME.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

/** Shows [content] or the lock page. The state of the app is kept while it is locked, but nothing of it is drawn. */
@Composable
internal fun LockGate(lock: LockModel, content: @Composable () -> Unit) {
    val ui by lock.ui.collectAsStateWithLifecycle(LockUi.Unknown)
    val scope = rememberCoroutineScope()
    val kept = rememberSaveableStateHolder()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val reason = stringResource(R.string.approvals_prompt_unlock)
    LifecycleEventEffect(Lifecycle.Event.ON_START) { lock.shown() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { lock.hidden() }
    when (val shown = ui) {
        LockUi.Unknown -> Unit

        LockUi.Open -> kept.SaveableStateProvider(KEPT) { content() }

        is LockUi.Locked -> {
            LockPage(shown.problem, { scope.launch { lock.unlock(reason) } }, { scope.launch { lock.turnOff() } })
            LaunchedEffect(Unit) {
                // The system shows its prompt only for an app on the screen.
                lifecycle.withResumed { }
                lock.unlock(reason)
            }
        }
    }
}

private const val KEPT = "app"
