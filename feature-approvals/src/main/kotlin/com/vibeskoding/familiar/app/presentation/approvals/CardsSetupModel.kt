package com.vibeskoding.familiar.app.presentation.approvals

import com.vibeskoding.familiar.core.report.ProblemRecorder
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.host.approval.CardsState
import com.vibeskoding.familiar.host.approval.HookPackages
import com.vibeskoding.familiar.host.approval.InstallError
import com.vibeskoding.familiar.host.security.KeyError
import com.vibeskoding.familiar.host.security.PersonCheck
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** What the page needs beside the computer: the record of problems and the check of the person. */
class SetupTools(val record: ProblemRecorder, val person: PersonCheck)

/**
 * State holder of the page where the person installs, renews and removes the hook files (MVVM). Only [install] writes
 * anything new to a computer, and only for the very consent that is on the screen. [scope] lives as long as the
 * process, so a page that goes away does not cut a change of the computer in half.
 */
class CardsSetupModel(private val packages: HookPackages, private val tools: SetupTools, scope: CoroutineScope) {
    private val steps = SetupSteps(tools.record, scope)

    /** Taking everything off a computer again. */
    val removal = CardsRemoval(packages, steps)

    fun page(computerId: Long): Flow<CardsPageUi> =
        combine(cards(computerId), steps.of(computerId), ::CardsPageUi).distinctUntilChanged()

    fun cards(computerId: Long): Flow<CardsUi> = packages.state(computerId).map(::cardsOf)

    /** Looks at a computer that was not read yet, so that the line above a message box can say what is missing. */
    suspend fun lookOnce(computerId: Long) {
        if (packages.state(computerId).first() == CardsState.NotChecked) packages.check(computerId)
    }

    /** Looks at the computer when its page opens or the person tries again. An open question stays open. */
    fun look(computerId: Long) {
        if (steps.now(computerId) !is SetupStep.Overview) return
        steps.begin(computerId, SetupStep.Reading) { before ->
            val error = packages.check(computerId).errorOrNull()?.also { tools.record.cardFailed(reasonOf(it)) }
            val installed = (before?.step as? SetupStep.Overview)?.justInstalled == true
            SetupWork(SetupStep.Overview(error?.let { SetupProblem.NotReached }, justInstalled = installed))
        }
    }

    /** Works out what an install would change and asks. It writes nothing. */
    fun prepare(computerId: Long) = steps.begin(computerId, SetupStep.Reading) {
        when (val plan = packages.plan(computerId)) {
            is Outcome.Failure -> steps.overview(plan.error)
            is Outcome.Success -> SetupWork(SetupStep.Asking(consentOf(plan.value)), plan = plan.value)
        }
    }

    /** The person agreed to [seen] and says that the phones with the [confirmed] fingerprints are theirs. */
    fun install(computerId: Long, seen: ConsentUi, confirmed: Set<String>) =
        steps.begin(computerId, SetupStep.Installing) { before ->
            val plan = before?.plan?.takeIf { (before.step as? SetupStep.Asking)?.consent == seen }
            val error = if (plan == null) {
                InstallError.SettingsChanged
            } else {
                packages.install(plan, confirmed).errorOrNull()
            }
            if (error == null) SetupWork(SetupStep.Overview(justInstalled = true)) else steps.overview(error)
        }

    /** Asks before the approval key of this phone is replaced. */
    fun askNewKey(computerId: Long) = steps.begin(computerId, SetupStep.Reading) { SetupWork(SetupStep.AskingNewKey) }

    /**
     * The person agreed to a new key: after the check of the person, which [reason] names, the old key goes and the
     * consent to install this computer with the new one follows (US-035.8).
     */
    fun renewKey(computerId: Long, reason: String) = steps.begin(computerId, SetupStep.Reading) {
        val checked = tools.person.confirm(reason)
            .mapError { cause -> InstallError.Key(KeyError.NotConfirmed(cause)) }
        when (val plan = checked.flatMap { packages.renewApproveKey(computerId) }) {
            is Outcome.Failure -> steps.overview(plan.error)
            is Outcome.Success -> SetupWork(SetupStep.Asking(consentOf(plan.value)), plan = plan.value)
        }
    }

    /** "Not now": nothing changes on the computer. Where nothing is installed it is remembered as the answer. */
    fun decline(computerId: Long) = steps.begin(computerId, SetupStep.Reading) {
        if (packages.state(computerId).first() is CardsState.Off) packages.decline(computerId)
        steps.overview(error = null)
    }

    /** Closes an open question without an answer. */
    fun close(computerId: Long) = steps.close(computerId)

    /** The person says that all of these new phones are theirs. */
    fun confirm(computerId: Long, phones: List<PhoneUi>) = steps.begin(computerId, SetupStep.Reading) {
        val fingerprints = phones.map(PhoneUi::fingerprint).toSet()
        steps.overview(packages.confirmPhones(computerId, fingerprints).errorOrNull())
    }
}
