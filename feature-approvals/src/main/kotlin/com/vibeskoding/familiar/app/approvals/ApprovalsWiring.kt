package com.vibeskoding.familiar.app.approvals

import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vibeskoding.familiar.adapter.cli.CliConversationReader
import com.vibeskoding.familiar.adapter.cli.hooks.DeskTools
import com.vibeskoding.familiar.adapter.cli.hooks.HOOK_FILE
import com.vibeskoding.familiar.adapter.cli.hooks.HookDesk
import com.vibeskoding.familiar.adapter.cli.hooks.HookRecords
import com.vibeskoding.familiar.adapter.cli.hooks.HookSource
import com.vibeskoding.familiar.adapter.cli.hooks.HostHookPackages
import com.vibeskoding.familiar.app.adapter.approvals.JvmSha256
import com.vibeskoding.familiar.app.adapter.approvals.KeystoreApprovalKeys
import com.vibeskoding.familiar.app.adapter.approvals.PersonPrompt
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.app.feature.SessionSlot
import com.vibeskoding.familiar.app.presentation.approvals.CardsSetupModel
import com.vibeskoding.familiar.app.presentation.approvals.DecisionModel
import com.vibeskoding.familiar.app.presentation.approvals.LockModel
import com.vibeskoding.familiar.app.presentation.approvals.SetupTools
import com.vibeskoding.familiar.core.computer.VersionVerdict
import com.vibeskoding.familiar.host.approval.ApprovalDesk
import com.vibeskoding.familiar.host.approval.DecisionCards
import com.vibeskoding.familiar.host.approval.HookPackages
import com.vibeskoding.familiar.host.computer.CliProfiles
import com.vibeskoding.familiar.host.security.AppLocker
import com.vibeskoding.familiar.host.security.PersonCheck
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * App lock, keys, the hook package and the decision cards.
 *
 * Package P3 of docs/build/parallel-plan.md. It must not read a port of [services] while it is built, so every part
 * that needs one is made on first use.
 */
class ApprovalsWiring(val services: AppServices, private val io: CoroutineDispatcher = Dispatchers.IO) {
    private val context get() = services.platform.context
    private val prompt by lazy { PersonPrompt(context, context.getString(R.string.approvals_prompt_title)) }
    private val keys by lazy { KeystoreApprovalKeys(prompt, io) }
    private val records by lazy { HookRecords(services.platform.phoneState) }

    private val hooks by lazy {
        val source = HookSource(
            hook = { context.assets.open(HOOK_FILE).use { it.readBytes() } },
            name = "${Build.MANUFACTURER} ${Build.MODEL}",
            newId = { UUID.randomUUID().toString() },
        )
        val profiles = CliProfiles(services.platform.phoneState)
        HostHookPackages(services.connections, records, keys, JvmSha256, source, supported = { computerId ->
            profiles.verdict(computerId).map { it !is VersionVerdict.BelowFloor }
        })
    }

    /** What is installed on the computers, for the check-up of another feature. Only the page here installs. */
    val packages: HookPackages get() = hooks

    private val setup by lazy {
        CardsSetupModel(hooks, SetupTools(services.problems, prompt), services.platform.scope)
    }

    private val cards: DecisionCards by lazy {
        val conversations = CliConversationReader(services.connections)
        val platform = services.platform
        val tools = DeskTools(records, keys, JvmSha256, platform.clock, platform.records.approvals, conversations)
        HookDesk(services.connections, hooks, tools).also { desk -> services.platform.scope.launch { desk.run() } }
    }

    private val model by lazy { DecisionModel(cards, services.problems) }
    private val lock by lazy {
        val platform = services.platform
        LockModel(platform.settings, platform.phoneState, prompt, SystemClock::elapsedRealtime)
    }

    /** The open requests of every computer. */
    val desk: ApprovalDesk get() = cards

    /** "Lock now" for a notification; it works while no screen of the app exists. */
    val appLocker: AppLocker get() = lock

    /** The biometric check for things that are not approvals. */
    val personCheck: PersonCheck get() = prompt

    /** The open requests of a session, drawn above the message box. */
    val decisions: SessionSlot = SessionSlot { session, navigator, modifier ->
        SessionDecisionsSlot(model, setup, session, navigator, modifier)
    }

    /** The Approvals button of a session for the message box, with what became of its requests (DEC-194). */
    val outcomes: SessionSlot = SessionSlot { session, navigator, modifier ->
        SessionOutcomesSlot(model, session, navigator, modifier)
    }

    /** The screens of this feature. */
    val feature: Feature = ApprovalsFeature({ model }, { setup }, { services.platform.records.approvals })

    /**
     * The step "Approvals on your phone" of the setup wizard (US-013): the cards page of [computerId]. [onDone] goes
     * on, whether the person set the cards up or not.
     */
    @Composable
    fun SetupStep(computerId: Long, navigator: Navigator, modifier: Modifier, onDone: () -> Unit) =
        WizardStep(setup, computerId, navigator, modifier, onDone)

    /** Shows [content] only while the app is unlocked (US-071). The shell puts the whole app into it. */
    @Composable
    fun Locked(content: @Composable () -> Unit) = LockGate(lock, content)
}
