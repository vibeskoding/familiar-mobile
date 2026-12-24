package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.core.approval.ApprovalRequest
import com.vibeskoding.familiar.core.approval.CardDecision
import com.vibeskoding.familiar.core.approval.CardEvent
import com.vibeskoding.familiar.core.approval.CardState
import com.vibeskoding.familiar.core.approval.CardTransition
import com.vibeskoding.familiar.core.approval.isOpen
import com.vibeskoding.familiar.host.approval.ApprovalCard
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update

/** The cards in memory, oldest first. Every change is one atomic step of the card's state machine; O(n) for n cards. */
internal class CardList(private val clock: WallClock) {
    private val cards = MutableStateFlow<List<ApprovalCard>>(emptyList())

    val all: StateFlow<List<ApprovalCard>> = cards.asStateFlow()

    fun find(id: String): ApprovalCard? = cards.value.find { it.request.decision.id == id }

    /** Adds a request once; the closed cards beyond the newest [CLOSED_KEPT] go. */
    fun add(request: ApprovalRequest) = cards.update { all ->
        if (all.any { it.request.decision.id == request.decision.id }) {
            all
        } else {
            val old = all.filterNot { it.state.isOpen }.dropLast(CLOSED_KEPT).toSet()
            all - old + ApprovalCard(request, CardState.Pending)
        }
    }

    /** Takes the card for one answer. False when it is closed or already being answered, also by a second tap. */
    fun take(id: String, decision: CardDecision): Boolean {
        val before = cards.getAndUpdate { all ->
            all.changed(id, clock.nowMillis()) { if (it.isFree) CardState.Sending(decision) else it }
        }
        return before.any { it.request.decision.id == id && it.state.isFree }
    }

    /** Applies [event] and returns the state before it, or null for an unknown card. */
    fun apply(id: String, event: CardEvent): CardState? {
        val now = clock.nowMillis()
        return cards
            .getAndUpdate { all -> all.changed(id, now) { CardTransition.next(it, event) } }
            .find { it.request.decision.id == id }?.state
    }

    private val CardState.isFree: Boolean get() = this == CardState.Pending || this == CardState.Failed

    /** The time of closing is the time of the first change that leaves no answer to give. */
    private inline fun List<ApprovalCard>.changed(
        id: String,
        now: Long,
        next: (CardState) -> CardState,
    ): List<ApprovalCard> = map { card ->
        if (card.request.decision.id != id) return@map card
        val state = next(card.state)
        card.copy(state = state, closedAtMillis = card.closedAtMillis ?: now.takeUnless { state.isOpen })
    }

    private companion object {
        /** A card says for a while what became of it; older ones are in the history. */
        const val CLOSED_KEPT = 20
    }
}
