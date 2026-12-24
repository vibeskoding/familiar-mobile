package com.vibeskoding.familiar.app.presentation.approvals

import com.vibeskoding.familiar.app.adapter.approvals.ID
import com.vibeskoding.familiar.app.adapter.approvals.Phone
import com.vibeskoding.familiar.app.adapter.approvals.SETTINGS
import com.vibeskoding.familiar.app.adapter.approvals.ShellComputer
import com.vibeskoding.familiar.core.report.ProblemReason
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.approval.CardsState
import com.vibeskoding.familiar.host.security.AnswerKey
import com.vibeskoding.familiar.host.security.PersonCheckError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** The page of the cards over the real scripts in a scratch home: what the person presses, and what it changes. */
class CardsSetupModelTest {
    private val computer = ShellComputer(SETTINGS)
    private val phone = Phone(computer)
    private val record = RecordedProblems()
    private var checked: Outcome<Unit, PersonCheckError> = Outcome.Success(Unit)
    private val reasons = mutableListOf<String>()
    private val tools = SetupTools(record) { reason ->
        reasons += reason
        checked
    }

    @AfterTest
    fun close() = computer.delete()

    private fun page(test: suspend CoroutineScope.(CardsSetupModel) -> Unit) = runBlocking {
        withTimeout(LIMIT) { test(CardsSetupModel(phone.packages, tools, this)) }
    }

    /** The page once the computer is done with the last press. */
    private suspend fun CardsSetupModel.settled(): CardsPageUi = page(ID).first { !it.step.isBusy }

    private suspend fun CardsSetupModel.asked(): ConsentUi {
        prepare(ID)
        return assertIs<SetupStep.Asking>(settled().step).consent
    }

    private suspend fun CardsSetupModel.installed() {
        install(ID, asked(), emptySet())
        assertEquals(CardsPageUi(CardsUi.On, SetupStep.Overview(justInstalled = true)), settled())
    }

    @Test
    fun nothingIsWrittenBeforeThePersonAgrees() = page { model ->
        val before = computer.contents()
        model.look(ID)
        assertEquals(CardsPageUi(CardsUi.Off(declined = false)), model.settled())
        val consent = model.asked()
        assertEquals("${computer.settingsFile}", consent.settingsPath)
        assertTrue(consent.lines.isNotEmpty() && consent.lines.all { it.change == LineChange.Added })
        assertEquals(FileUse.entries, consent.files.map { it.use })
        assertEquals(10, consent.waitMinutes)
        assertFalse("CANARY" in "$consent")
        model.close(ID)
        assertEquals(SetupStep.Overview(), model.settled().step)
        assertEquals(before, computer.contents())
    }

    @Test
    fun aNewKeyNeedsThePersonAndReplacesTheOldOne() = page { model ->
        model.look(ID)
        model.settled()
        model.installed()
        val before = phone.keys.public(AnswerKey.Approve).keyFileFields()
        checked = Outcome.Failure(PersonCheckError.Cancelled)
        model.askNewKey(ID)
        assertEquals(SetupStep.AskingNewKey, model.settled().step)
        model.renewKey(ID, "why")
        assertEquals(SetupStep.Overview(SetupProblem.NotConfirmed), model.settled().step)
        assertEquals(before, phone.keys.public(AnswerKey.Approve).keyFileFields())
        checked = Outcome.Success(Unit)
        model.renewKey(ID, "why")
        val asked = model.settled()
        assertEquals(listOf("why", "why"), reasons)
        assertEquals(CardsUi.Off(declined = false), asked.cards)
        // The old key of this phone is not offered as the key of another phone, and the install drops it.
        val consent = assertIs<SetupStep.Asking>(asked.step).consent
        assertEquals(emptyList(), consent.otherPhones)
        model.install(ID, consent, emptySet())
        assertEquals(CardsUi.On, model.settled().cards)
        val signers = computer.config.resolve("familiar/allowed_signers").readText()
        assertFalse(before in signers)
        assertTrue(phone.keys.public(AnswerKey.Approve).keyFileFields() in signers)
        assertEquals(2, signers.lines().count { it.endsWith(" Phone") })
    }

    @Test
    fun aComputerThatIsNotInReachKeepsTheOldKey() = page { model ->
        model.look(ID)
        model.settled()
        model.installed()
        val before = phone.keys.public(AnswerKey.Approve).keyFileFields()
        phone.connections.links.clear()
        model.renewKey(ID, "why")
        assertEquals(SetupStep.Overview(SetupProblem.NotReached), model.settled().step)
        assertEquals(before, phone.keys.public(AnswerKey.Approve).keyFileFields())
    }

    @Test
    fun aNoIsRememberedAndChangesNothing() = page { model ->
        val before = computer.contents()
        model.look(ID)
        model.settled()
        model.asked()
        model.decline(ID)
        assertEquals(CardsPageUi(CardsUi.Off(declined = true)), model.settled())
        assertEquals(before, computer.contents())
        val later = phone.restarted(computer).packages
        later.check(ID)
        assertEquals(CardsState.Off(declined = true), later.state(ID).first())
    }

    @Test
    fun onlyTheConsentOnTheScreenInstalls() = page { model ->
        val consent = model.asked()
        val another = consent.copy(lines = consent.lines.drop(1))
        model.install(ID, another, emptySet())
        assertEquals(SetupStep.Overview(SetupProblem.SettingsChanged), model.settled().step)
        // The question is closed now, so a late press on the same button installs nothing either.
        model.install(ID, consent, emptySet())
        assertEquals(SetupStep.Overview(SetupProblem.SettingsChanged), model.settled().step)
        assertEquals(SETTINGS, computer.settingsFile.readText())
        assertFalse(computer.config.resolve("familiar").exists())
    }

    @Test
    fun aSecondPressWhileTheComputerWorksChangesNothing() = page { model ->
        val consent = model.asked()
        model.install(ID, consent, emptySet())
        model.removal.ask(ID)
        model.close(ID)
        model.removal.remove(ID)
        assertEquals(SetupStep.Installing, model.page(ID).first().step)
        assertEquals(CardsUi.On, model.settled().cards)
    }

    @Test
    fun aRenewalShowsWhatStaysAndWhatGoes() = page { model ->
        model.installed()
        assertTrue(model.asked().lines.all { it.change == LineChange.Same })
        model.close(ID)
        // An older version waited for another time.
        computer.settingsFile.writeText(computer.settingsFile.readText().replace("\"600\"", "\"45\""))
        val lines = model.asked().lines.groupBy { it.change }
        assertTrue("\"45\"" in assertNotNull(lines[LineChange.Removed]).first().text)
        assertTrue("\"600\"" in assertNotNull(lines[LineChange.Added]).first().text)
        assertNotNull(lines[LineChange.Same])
    }

    @Test
    fun aRemovalOffersTheOldFileOnlyWhenItIsAnotherOne() = page { model ->
        model.installed()
        model.removal.ask(ID)
        assertNull(assertIs<SetupStep.AskingRemoval>(model.settled().step).backup)
        model.close(ID)
        computer.settingsFile.writeText(computer.settingsFile.readText().replace("\"theme\": 1", "\"theme\": 2"))
        model.removal.ask(ID)
        val backup = assertNotNull(assertIs<SetupStep.AskingRemoval>(model.settled().step).backup)
        assertEquals("${computer.settingsFile}", backup.settingsPath)
        model.removal.restore(ID)
        assertEquals(CardsPageUi(CardsUi.Off(declined = false)), model.settled())
        assertEquals(SETTINGS, computer.settingsFile.readText())
    }

    @Test
    fun withoutAQuestionNothingIsPutBack() = page { model ->
        model.installed()
        val before = computer.settingsFile.readText()
        model.removal.restore(ID)
        assertEquals(SetupStep.Overview(SetupProblem.SettingsChanged), model.settled().step)
        assertEquals(before, computer.settingsFile.readText())
    }

    @Test
    fun anotherPhoneIsShownAndAnswersOnlyAfterTheConfirmation() = page { model ->
        model.installed()
        val other = Phone(computer, name = "Tablet")
        val plan = assertNotNull(other.packages.plan(ID).getOrNull())
        other.packages.install(plan, plan.otherPhones.map { it.fingerprint }.toSet())
        model.look(ID)
        val phones = assertIs<CardsUi.NewPhones>(model.settled().cards).phones
        assertEquals(listOf("Tablet" to true), phones.map { it.name to it.known })
        model.confirm(ID, phones)
        assertEquals(CardsPageUi(CardsUi.On), model.settled())
    }

    @Test
    fun aComputerThatDoesNotAnswerSaysSoAndKeepsWhatIsKnown() = page { model ->
        model.installed()
        phone.connections.links.clear()
        model.look(ID)
        assertEquals(SetupProblem.NotReached, assertIs<SetupStep.Overview>(model.settled().step).problem)
        model.prepare(ID)
        assertEquals(SetupStep.Overview(SetupProblem.NotReached), model.settled().step)
        assertEquals(List(2) { ProblemReason.Offline }, record.reasons)
    }

    @Test
    fun theLineInAChatLooksOnlyOnce() = page { model ->
        assertEquals(CardsUi.NotChecked, model.cards(ID).first())
        model.lookOnce(ID)
        assertEquals(CardsUi.Off(declined = false), model.cards(ID).first())
        model.installed()
        computer.scripted = "nothing"
        model.lookOnce(ID)
        assertEquals(CardsUi.On, model.cards(ID).first())
    }

    private companion object {
        val LIMIT = 40.seconds
    }
}
