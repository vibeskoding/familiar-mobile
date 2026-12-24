package com.vibeskoding.familiar.app.presentation.computers

import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.ComputerForm
import com.vibeskoding.familiar.core.computer.SetupStep
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.connection.OfflineReason
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.computer.KeyReplacements
import com.vibeskoding.familiar.host.computer.SetupProgress
import com.vibeskoding.familiar.host.fake.FakeComputers
import com.vibeskoding.familiar.host.fake.FakeConnections
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import com.vibeskoding.familiar.host.transport.ConnectError
import com.vibeskoding.familiar.host.transport.HostKey
import com.vibeskoding.familiar.host.transport.PhonePublicKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** US-010: the wizard follows what the computer answers, and is done only when the person says so. */
@OptIn(ExperimentalCoroutinesApi::class)
class SetupModelTest {
    private val connections = FakeConnections()
    private val problems = MutableStateFlow<Map<Long, ConnectError>>(emptyMap())
    private val form = ComputerForm("Desk", "desk.lan", "2222", "user")

    private fun TestScope.wizard(
        stored: FakeComputers = FakeComputers(),
        hasApprovals: Boolean = false,
    ): SetupModel {
        val computers = ComputersModel(stored, { Outcome.Success(PhonePublicKey("key line")) })
        val model = SetupModel(
            computers,
            ConnectionsModel(computers, stored, connections, problems, trustRecord()),
            SetupProgress(InMemoryPhoneState()),
            hasApprovals,
        )
        backgroundScope.launch { model.run() }
        runCurrent()
        return model
    }

    private fun TestScope.answer(id: Long, state: ConnectionState, problem: ConnectError? = null) {
        problems.value = listOfNotNull(problem).associateBy { id }
        connections.current.value = mapOf(id to state)
        runCurrent()
    }

    @Test
    fun theComputerLeadsThroughIdentityAndKeyToTheEnd() = runTest {
        val model = wizard()
        assertEquals(SetupStep.Hello, model.step.value)
        model.start()
        val id = assertIs<SaveResult.Saved>(model.save(form)).computer.id
        runCurrent()
        assertEquals(SetupStep.Identity(id), model.step.value)
        val key = HostKey("ssh-ed25519", byteArrayOf(1))
        answer(id, ConnectionState.Offline(OfflineReason.SignInRefused), ConnectError.UnverifiedIdentity(key))
        assertEquals(SetupStep.Identity(id), model.step.value)
        answer(id, ConnectionState.Connecting)
        assertEquals(SetupStep.Identity(id), model.step.value, "nothing is known while it dials")
        answer(id, ConnectionState.Offline(OfflineReason.SignInRefused), ConnectError.SignInRefused)
        assertEquals(SetupStep.Key(id), model.step.value)
        answer(id, ConnectionState.Online(0))
        assertEquals(SetupStep.CheckUp(id), model.step.value)
        model.checked()
        assertEquals(SetupStep.Done(id), model.step.value)
        assertFalse(model.isDone.first(), "only the person ends the wizard")
        assertTrue(model.finish())
        assertTrue(model.isDone.first())
    }

    @Test
    fun aWrongFormStaysOnTheForm() = runTest {
        val model = wizard()
        model.start()
        assertIs<SaveResult.Invalid>(model.save(form.copy(host = "")))
        assertEquals(SetupStep.AddComputer, model.step.value)
    }

    @Test
    fun backForgetsTheComputerAndKeepsWhatWasTyped() = runTest {
        val stored = FakeComputers()
        val model = wizard(stored)
        model.start()
        model.save(form)
        runCurrent()
        model.back()
        runCurrent()
        assertEquals(SetupStep.AddComputer, model.step.value)
        assertEquals(form, model.typed)
        assertTrue(stored.computers().first().getOrNull().orEmpty().isEmpty())
        assertIs<SaveResult.Saved>(model.save(form))
    }

    @Test
    fun anEarlierStartOfTheAppIsTakenUp() = runTest {
        val model = wizard(FakeComputers(Computer(5, "Desk", SshAddress("desk.lan", 2222, "user"))))
        assertEquals(SetupStep.Identity(5), model.step.value)
        assertEquals(form, model.typed)
        answer(5, ConnectionState.Online(0))
        assertEquals(SetupStep.CheckUp(5), model.step.value)
    }

    @Test
    fun withAPageForThemTheApprovalsComeBeforeTheEnd() = runTest {
        val stored = FakeComputers(Computer(5, "Desk", SshAddress("desk.lan", 2222, "user")))
        val model = wizard(stored, hasApprovals = true)
        answer(5, ConnectionState.Online(0))
        model.checked()
        assertEquals(SetupStep.Approvals(5), model.step.value)
        model.back()
        assertEquals(SetupStep.CheckUp(5), model.step.value)
        assertEquals(listOf(5L), stored.computers().first().getOrNull()?.map { it.id }, "the computer stays")
        model.checked()
        model.approvalsSettled()
        assertEquals(SetupStep.Done(5), model.step.value)
    }
}

private fun trustRecord() = TrustRecord(KeyReplacements(InMemoryPhoneState())) { 0 }
