package com.vibeskoding.familiar.app.presentation.computers

import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.ComputerField
import com.vibeskoding.familiar.core.computer.ComputerForm
import com.vibeskoding.familiar.core.computer.FieldProblem
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.computer.AddComputerError
import com.vibeskoding.familiar.host.fake.FakeComputers
import com.vibeskoding.familiar.host.repository.RepositoryError
import com.vibeskoding.familiar.host.transport.PhoneKeyError
import com.vibeskoding.familiar.host.transport.PhoneKeys
import com.vibeskoding.familiar.host.transport.PhonePublicKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

private const val TOO_LONG_NAME = 10_000

class ComputersModelTest {
    private val studio = Computer(1, "Studio", SshAddress("studio", 22, "user"))
    private val form = ComputerForm("Studio", "studio", "", "user")
    private val key = PhoneKeys { Outcome.Success(PhonePublicKey("restrict,pty t AAAA familiar@x 2026-12-24")) }
    private val full = RepositoryError.Unavailable("full")

    private fun model(computers: FakeComputers = FakeComputers(), keys: PhoneKeys = key) =
        ComputersModel(computers, keys)

    @Test
    fun aValidFormIsSavedAndListed() = runTest {
        val model = model()
        assertEquals(SaveResult.Saved(studio), model.save(form))
        assertEquals(ComputersState.Loaded(listOf(studio)), model.state.first())
        assertEquals(Outcome.Success(Unit), model.remove(studio.id))
        assertEquals(ComputersState.Loaded(emptyList()), model.state.first())
    }

    @Test
    fun anInvalidFormNamesItsFieldsAndSavesNothing() = runTest {
        val model = model()
        val invalid = SaveResult.Invalid(mapOf(ComputerField.Port to FieldProblem.NotAPort))
        assertEquals(invalid, model.save(form.copy(port = "0")))
        assertEquals(ComputersState.Loaded(emptyList()), model.state.first())
    }

    @Test
    fun whatTheStoreRefusesIsReported() = runTest {
        assertEquals(SaveResult.LabelTaken, model(FakeComputers(addError = AddComputerError.LabelTaken)).save(form))
        val broken = FakeComputers(addError = AddComputerError.Storage(full))
        assertEquals(SaveResult.StorageFailed, model(broken).save(form))
        broken.stored.value = Outcome.Failure(full)
        assertEquals(ComputersState.Unavailable(full), model(broken).state.first())
    }

    @Test
    fun theCommandHoldsTheLineOfTheKey() = runTest {
        val ready = assertIs<PhoneKeyState.Ready>(model().phoneKey())
        assertTrue(ready.line in ready.command)
        val noKey = model(keys = { Outcome.Failure(PhoneKeyError.KeyStoreFailed("x")) })
        assertEquals(PhoneKeyState.Unavailable, noKey.phoneKey())
    }

    @Test
    fun aComputerTakesAnotherNameUnlessItIsTaken() = runTest {
        val desk = Computer(1, "Desk", SshAddress("desk.lan", 22, "user"))
        val laptop = desk.copy(id = 2, label = "Laptop")
        val stored = FakeComputers(desk, laptop)
        val model = ComputersModel(EditableComputers(stored), key)
        assertEquals(SaveResult.Saved(desk.copy(label = "Büro 🖥")), model.rename(desk, "  Büro 🖥  "))
        assertEquals(SaveResult.LabelTaken, model.rename(desk, "laptop"))
        assertEquals(SaveResult.Saved(desk.copy(label = "desk.lan")), model.rename(desk, "   "), "as when added")
        assertIs<SaveResult.Invalid>(model.rename(desk, "n".repeat(TOO_LONG_NAME)))
        assertEquals(listOf("desk.lan", "Laptop"), stored.computers().first().getOrNull()?.map { it.label })
    }

    @Test
    fun aRemovedComputerIsForgottenEverywhere() = runTest {
        val forgotten = mutableListOf<Long>()
        val stored = FakeComputers(Computer(3, "Desk", SshAddress("desk.lan", 22, "user")))
        ComputersModel(stored, key) { forgotten += it }.remove(3)
        assertEquals(listOf(3L), forgotten)
        assertEquals(emptyList(), stored.computers().first().getOrNull())
    }
}
