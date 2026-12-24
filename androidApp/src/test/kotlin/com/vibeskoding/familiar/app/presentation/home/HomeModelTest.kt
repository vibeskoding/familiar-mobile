package com.vibeskoding.familiar.app.presentation.home

import androidx.lifecycle.SavedStateHandle
import com.vibeskoding.familiar.app.presentation.computers.ComputersModel
import com.vibeskoding.familiar.app.presentation.computers.ComputersState
import com.vibeskoding.familiar.app.presentation.computers.PhoneKeyState
import com.vibeskoding.familiar.app.presentation.computers.SaveResult
import com.vibeskoding.familiar.app.presentation.sessions.Blocker
import com.vibeskoding.familiar.app.presentation.sessions.ConnectionUi
import com.vibeskoding.familiar.app.presentation.sessions.SessionPorts
import com.vibeskoding.familiar.app.presentation.sessions.SessionWatcher
import com.vibeskoding.familiar.app.presentation.support.FakeComputers
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.ComputerForm
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.transport.ConnectError
import com.vibeskoding.familiar.host.transport.HostKey
import com.vibeskoding.familiar.host.transport.PhonePublicKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class HomeModelTest {
    private val studio = Computer(1, "Studio", SshAddress("studio", 22, "user"))
    private val laptop = Computer(2, "Laptop", SshAddress("laptop", 22, "user"))
    private val key = HostKey("ssh-ed25519", byteArrayOf(1))
    private val dialled = mutableListOf<String>()

    @AfterTest
    fun resetMain() = Dispatchers.resetMain()

    private fun TestScope.model(computers: FakeComputers, saved: SavedStateHandle = SavedStateHandle()): HomeModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val ports = SessionPorts(
            connector = { address, pinned ->
                dialled += address.host
                val error = if (pinned == null) ConnectError.UnverifiedIdentity(key) else ConnectError.SignInRefused
                Outcome.Failure(error)
            },
            sources = { error("never signed in") },
            computers = computers,
        )
        return HomeModel(
            computers = ComputersModel(computers) { Outcome.Success(PhonePublicKey("line")) },
            saved = saved,
            watcherOf = { SessionWatcher(it, ports, Random(1)) { 0L } },
            fingerprintOf = { "SHA256:x" },
        ).also { runCurrent() }
    }

    @Test
    fun withoutAComputerNothingIsWatched() = runTest {
        val model = model(FakeComputers())
        val watch = launch { model.watch() }
        runCurrent()
        assertEquals(ComputersState.Loaded(emptyList()), model.ui.value.computers)
        assertNull(model.ui.value.sessions)
        assertEquals(emptyList(), dialled)
        watch.cancelAndJoin()
    }

    @Test
    fun aSavedComputerIsShownAndDialledWhileWatched() = runTest {
        val model = model(FakeComputers(studio))
        assertEquals(studio, model.ui.value.sessions?.computer)
        assertEquals(emptyList(), dialled)
        val watch = launch { model.watch() }
        runCurrent()
        assertIs<SaveResult.Saved>(model.save(ComputerForm("Laptop", "laptop", "", "user")))
        runCurrent()
        assertEquals(laptop, model.ui.value.sessions?.computer)
        assertEquals(listOf("studio", "laptop"), dialled)
        watch.cancelAndJoin()
    }

    @Test
    fun theSelectionSurvivesTheEndOfTheProcess() = runTest {
        val saved = SavedStateHandle()
        model(FakeComputers(studio, laptop), saved).select(laptop)
        assertEquals(laptop, model(FakeComputers(studio, laptop), saved).ui.value.sessions?.computer)
    }

    @Test
    fun trustingLeadsToTheKeyOfThisPhone() = runTest {
        val model = model(FakeComputers(studio))
        val watch = launch { model.watch() }
        runCurrent()
        assertIs<Blocker.VerifyIdentity>(model.ui.value.sessions?.blocker)
        model.trustIdentity()
        model.loadPhoneKey()
        runCurrent()
        assertEquals(Blocker.AllowPhone(1), model.ui.value.sessions?.blocker)
        assertIs<PhoneKeyState.Ready>(model.ui.value.phoneKey)
        model.refresh()
        runCurrent()
        assertEquals(Blocker.AllowPhone(2), model.ui.value.sessions?.blocker)
        assertEquals(ConnectionUi.Stopped, model.ui.value.sessions?.connection)
        watch.cancelAndJoin()
    }

    @Test
    fun removingTheComputerOnScreenShowsTheNextOne() = runTest {
        val model = model(FakeComputers(studio, laptop))
        model.remove(studio)
        runCurrent()
        assertEquals(laptop, model.ui.value.sessions?.computer)
        model.remove(laptop)
        runCurrent()
        assertNull(model.ui.value.sessions)
    }
}
