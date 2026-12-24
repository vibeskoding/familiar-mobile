package com.vibeskoding.familiar.core.session

/** One session of the merged list: what it is, what its icon says, and the word beside it. */
public data class OverviewCard(val entry: SessionEntry, val icon: SessionIcon, val activity: SessionActivity)

/** The cards of one section, in order; a section without cards is not in the overview. */
public data class OverviewSection(val section: SessionSection, val cards: List<OverviewCard>)

/**
 * The sessions of every computer in one list: "Needs you" with the longest wait first, then the others, newest first
 * (US-017.3, US-100). [projects] names the current project folder of a computer by its id. O(n log n) time and O(n)
 * space for n sessions.
 */
public fun overviewOf(entries: List<SessionEntry>, projects: Map<Long, String> = emptyMap()): List<OverviewSection> {
    val cards = entries.map { entry ->
        OverviewCard(entry, iconOf(entry.row, projects[entry.ref.computerId]), activityOf(entry.row))
    }.groupBy { sectionOf(it.activity) }
    return SessionSection.entries.mapNotNull { section ->
        cards[section]?.let { list ->
            OverviewSection(section, list.sortedWith(compareBy(orderOf(section)) { it.entry.row }))
        }
    }
}
