package com.vibeskoding.familiar.app.presentation.computers

import com.vibeskoding.familiar.app.presentation.support.FakeComputers
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.ComputerField
import com.vibeskoding.familiar.core.computer.ComputerForm
import com.vibeskoding.familiar.core.computer.FieldProblem
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.computer.AddComputerError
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
        assertEquals(Outcome.Success(Unit), model.remove(studio))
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
}
