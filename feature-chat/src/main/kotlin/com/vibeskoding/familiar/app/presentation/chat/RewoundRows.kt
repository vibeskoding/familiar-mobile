package com.vibeskoding.familiar.app.presentation.chat

import com.vibeskoding.familiar.core.transcript.RewoundRun

/**
 * The rows of [lines] by their offset, with each run of [rewound] folded under one row that opens it. Both are in the
 * order of the file. O(rows + runs).
 */
internal fun withRewound(lines: Map<Long, List<ChatRow>>, rewound: List<RewoundRun>, open: OpenSteps): List<ChatRow> {
    val rows = mutableListOf<ChatRow>()
    val folded = mutableListOf<ChatRow>()
    var next = 0
    for ((offset, own) in lines) {
        while (next < rewound.size && offset >= rewound[next].before) {
            rows.addFolded(folded, open)
            next++
        }
        val isRewound = next < rewound.size && offset in rewound[next]
        (if (isRewound) folded else rows) += own
    }
    rows.addFolded(folded, open)
    return rows
}

/** Moves the [folded] rows of one run here, under the row that stands for them. */
private fun MutableList<ChatRow>.addFolded(folded: MutableList<ChatRow>, open: OpenSteps) {
    val line = folded.firstOrNull()?.let { lineOf(it.key) } ?: return
    val key = "$line/rewound"
    val isOpen = key in open[line].orEmpty()
    add(ChatRow.Rewound(key, folded.count { it.isMessage }, if (isOpen) Expansion.Open else Expansion.Closed))
    if (isOpen) {
        addAll(folded)
        add(ChatRow.Point("$key/end", PointKind.RewoundEnd))
    }
    folded.clear()
}
