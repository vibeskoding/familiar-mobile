package com.vibeskoding.familiar.core.computer

import kotlin.test.Test
import kotlin.test.assertEquals

/** US-010.1: the order of the wizard, and that no event skips the identity check of the computer. */
class SetupStepTest {
    private fun walk(vararg events: SetupEvent): SetupStep =
        events.fold(SetupStep.Hello as SetupStep) { step, event -> step.after(event) }

    private fun reached(contact: SetupContact) = SetupEvent.Reached(contact)

    private val saved = arrayOf(SetupEvent.Start, SetupEvent.Saved(7))

    @Test
    fun theStepsComeInTheirOrder() {
        assertEquals(SetupStep.AddComputer, walk(SetupEvent.Start))
        assertEquals(SetupStep.Identity(7), walk(*saved))
        val asked = arrayOf(*saved, reached(SetupContact.AsksIdentity))
        assertEquals(SetupStep.Identity(7), walk(*asked))
        val withKey = arrayOf(*asked, reached(SetupContact.NeedsKey))
        assertEquals(SetupStep.Key(7), walk(*withKey))
        assertEquals(SetupStep.CheckUp(7), walk(*withKey, reached(SetupContact.Connected)))
        val checked = walk(*withKey, reached(SetupContact.Connected), SetupEvent.Checked)
        assertEquals(SetupStep.Approvals(7), checked)
        assertEquals(SetupStep.Done(7), checked.after(SetupEvent.ApprovalsSettled))
        val steps = listOf(
            SetupStep.Hello,
            SetupStep.AddComputer,
            SetupStep.Identity(7),
            SetupStep.Key(7),
            SetupStep.CheckUp(7),
            SetupStep.Approvals(7),
            SetupStep.Done(7),
        )
        assertEquals((1..SetupStep.COUNT).toList(), steps.map { it.position })
    }

    @Test
    fun aComputerThatKnowsThePhoneNeedsNoKeyStep() {
        assertEquals(SetupStep.CheckUp(7), walk(*saved, reached(SetupContact.Connected)))
    }

    @Test
    fun aChangedIdentityLeadsBackToTheCheck() {
        val changed = walk(*saved, reached(SetupContact.NeedsKey), reached(SetupContact.AsksIdentity))
        assertEquals(SetupStep.Identity(7), changed)
    }

    @Test
    fun backLeadsToTheFormAndThenToTheStart() {
        assertEquals(SetupStep.AddComputer, walk(*saved, SetupEvent.Back))
        assertEquals(SetupStep.AddComputer, walk(*saved, reached(SetupContact.NeedsKey), SetupEvent.Back))
        assertEquals(SetupStep.Hello, walk(SetupEvent.Start, SetupEvent.Back))
        assertEquals(SetupStep.Hello, walk(SetupEvent.Back))
    }

    @Test
    fun aComputerThatIsThereAlreadySkipsTheForm() {
        assertEquals(SetupStep.Identity(3), walk(SetupEvent.Saved(3)))
    }

    @Test
    fun fromTheApprovalsBackLeadsToTheCheckUp() {
        val approvals = SetupStep.Approvals(7)
        assertEquals(SetupStep.CheckUp(7), approvals.after(SetupEvent.Back))
        listOf(SetupEvent.Start, SetupEvent.Checked, SetupEvent.Saved(8), reached(SetupContact.NeedsKey))
            .forEach { assertEquals(approvals, approvals.after(it)) }
    }

    @Test
    fun theRowIsOneDotShorterWithoutTheApprovals() {
        assertEquals(SetupPlace(1, 7), SetupStep.Hello.place(hasApprovals = true))
        assertEquals(SetupPlace(1, 6), SetupStep.Hello.place(hasApprovals = false))
        assertEquals(SetupPlace(5, 6), SetupStep.CheckUp(7).place(hasApprovals = false))
        assertEquals(SetupPlace(7, 7), SetupStep.Done(7).place(hasApprovals = true))
        assertEquals(SetupPlace(6, 6), SetupStep.Done(7).place(hasApprovals = false))
    }

    @Test
    fun anEventWithoutMeaningChangesNothing() {
        assertEquals(SetupStep.Hello, walk(reached(SetupContact.Connected)))
        assertEquals(SetupStep.AddComputer, walk(SetupEvent.Start, reached(SetupContact.Connected)))
        assertEquals(SetupStep.Identity(7), walk(*saved, SetupEvent.Saved(8), SetupEvent.Start))
        assertEquals(SetupStep.Identity(7), walk(*saved, SetupEvent.Checked))
        val check = SetupStep.CheckUp(7)
        listOf(SetupEvent.Start, SetupEvent.Back, SetupEvent.Saved(8), reached(SetupContact.NeedsKey))
            .forEach { assertEquals(check, check.after(it)) }
        val done = SetupStep.Done(7)
        listOf(SetupEvent.Start, SetupEvent.Back, SetupEvent.Saved(8), reached(SetupContact.NeedsKey))
            .forEach { assertEquals(done, done.after(it)) }
    }
}
