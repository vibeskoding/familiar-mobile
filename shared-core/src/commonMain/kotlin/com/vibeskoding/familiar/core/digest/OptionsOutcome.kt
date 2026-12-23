package com.vibeskoding.familiar.core.digest

import com.vibeskoding.familiar.core.digest.DigestJson.Arr
import com.vibeskoding.familiar.core.digest.DigestJson.Bool
import com.vibeskoding.familiar.core.digest.DigestJson.Obj
import com.vibeskoding.familiar.core.digest.DigestJson.Text
import com.vibeskoding.familiar.core.text.isBlankJs

/** The options of a question, or the failure that drops the whole item (no partial button set). */
internal sealed interface OptionsOutcome {
    data class Options(val options: List<DigestOption>) : OptionsOutcome

    data class Failed(val outcome: ItemOutcome) : OptionsOutcome
}

internal fun readOptions(raw: DigestJson?, index: Int): OptionsOutcome {
    val entries = when (raw) {
        null, DigestJson.Null -> emptyList()
        is Arr -> raw.items
        is Bool, is DigestJson.Num, is Text, is Obj -> null
    }
    return if (entries == null) {
        OptionsOutcome.Failed(dropped(index, "options", InvalidReason.Type))
    } else {
        readEntries(
            entries,
            index,
        )
    }
}

private fun readEntries(entries: List<DigestJson>, index: Int): OptionsOutcome {
    val members = entries.map { (it as? Obj)?.members }
    val labels = members.map { (it?.get("label") as? Text)?.value?.takeUnless(String::isBlankJs) }
    val bad = labels.indexOfFirst { it == null }
    var marked = false
    return if (bad >= 0) {
        OptionsOutcome.Failed(dropped(index, "options[$bad].label", InvalidReason.Label))
    } else {
        OptionsOutcome.Options(
            labels.indices.map { position ->
                val label = labels[position].orEmpty()
                val safe = !hasUnsafe(label)
                val says = members[position]?.get("recommended") == Bool(true)
                // Only the first option that says true owns the mark, even when it is unsafe (then nobody is
                // recommended).
                DigestOption(label, recommended = says && !marked && safe, safe = safe).also { marked = marked || says }
            },
        )
    }
}
