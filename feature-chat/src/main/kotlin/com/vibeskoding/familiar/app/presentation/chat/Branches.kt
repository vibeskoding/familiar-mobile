package com.vibeskoding.familiar.app.presentation.chat

import com.vibeskoding.familiar.core.transcript.ActiveChain
import com.vibeskoding.familiar.core.transcript.LineLink
import com.vibeskoding.familiar.core.transcript.RewoundRun

/** Follows the branches of one conversation while it grows; an older page starts the walk again. */
internal class Branches {
    private var chain = ActiveChain()
    private var taken: List<LineLink> = emptyList()

    /** The rewound runs of [links]. O(new links) when they only grew at the end, else O(links). */
    fun rewoundIn(links: List<LineLink>): List<RewoundRun> {
        val hasGrown = links.size >= taken.size &&
            links.firstOrNull() === taken.firstOrNull() && links.getOrNull(taken.lastIndex) === taken.lastOrNull()
        if (!hasGrown) chain = ActiveChain()
        chain.take(if (hasGrown) links.subList(taken.size, links.size) else links)
        taken = links
        return chain.rewound
    }
}
