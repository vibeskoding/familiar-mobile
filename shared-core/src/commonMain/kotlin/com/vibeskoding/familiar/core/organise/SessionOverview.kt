package com.vibeskoding.familiar.core.organise

import com.vibeskoding.familiar.core.project.ProjectRef
import com.vibeskoding.familiar.core.project.tidyPath
import com.vibeskoding.familiar.core.session.ArchiveMark
import com.vibeskoding.familiar.core.session.SessionActivity
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionIcon
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.SessionSection
import com.vibeskoding.familiar.core.session.activityOf
import com.vibeskoding.familiar.core.session.iconOf
import com.vibeskoding.familiar.core.session.sectionOf

/** One session of the merged list: what it is, what its icon says, the word beside it, and the person's marks. */
public data class OverviewCard(
    val entry: SessionEntry,
    val icon: SessionIcon,
    val activity: SessionActivity,
    val mark: ArchiveMark = ArchiveMark.Listed,
    val group: SessionGroup? = null,
)

/** What a part of the list holds. */
public sealed interface ListHeading {
    /** The sessions in one state. */
    public data class State(val section: SessionSection) : ListHeading

    /** The sessions of one folder; a session without one is under an empty folder. */
    public data class Project(val project: ProjectRef, val isCurrent: Boolean) : ListHeading

    /** The sessions the person put into [group]. */
    public data class Group(val group: SessionGroup) : ListHeading

    /** The sessions the person archived; always the last part. */
    public data object Archived : ListHeading
}

/** The cards of one part of the list, in order; a part without cards is not in the overview. */
public data class OverviewSection(val heading: ListHeading, val cards: List<OverviewCard>)

/** What the list shows now: the kept [view], and the [search] and the computer ([computerId]) chosen for the moment. */
public data class ListFilter(
    val view: ListView = ListView(),
    val search: SessionSearch? = null,
    val computerId: Long? = null,
) {
    internal fun lets(entry: SessionEntry): Boolean = (computerId == null || entry.ref.computerId == computerId) &&
        (!view.isBackgroundOnly || entry.row.kind == SessionRow.KIND_BACKGROUND) &&
        (search == null || search.matches(entry.row))
}

/**
 * The sessions of every computer in one list (US-017.3, US-094 to US-096, US-100). [projects] names the current project
 * folder of a computer by its id. O(n log n) time and O(n) space for n sessions.
 */
public fun overviewOf(
    entries: List<SessionEntry>,
    projects: Map<Long, String> = emptyMap(),
    marks: SessionMarks = SessionMarks(),
    filter: ListFilter = ListFilter(),
): List<OverviewSection> {
    val groups = marks.groups.associateBy { it.id }
    val cards = entries.filter(filter::lets).map { entry ->
        val mark = marks.markOf(entry.ref)
        OverviewCard(
            entry = entry,
            icon = iconOf(entry.row, projects[entry.ref.computerId], mark),
            activity = activityOf(entry.row),
            mark = mark,
            group = marks.member[entry.ref]?.let(groups::get),
        )
    }
    return cards.groupBy { headingOf(it, filter.view.grouping, projects) }
        .map { (heading, inside) -> OverviewSection(heading, inside.sortedWith(orderOf(heading, filter.view))) }
        .sortedWith(partOrder(marks.groups))
}

/** A session that needs the person is never hidden in the archive (US-094.1). */
private fun headingOf(card: OverviewCard, grouping: ListGrouping, projects: Map<Long, String>): ListHeading {
    val needsYou = card.activity == SessionActivity.NeedsYou
    return when {
        card.mark == ArchiveMark.Archived && !needsYou -> ListHeading.Archived
        grouping == ListGrouping.Status -> ListHeading.State(sectionOf(card.activity))
        card.group != null -> ListHeading.Group(card.group)
        else -> projectOf(card.entry, projects[card.entry.ref.computerId])
    }
}

private fun projectOf(entry: SessionEntry, current: String?): ListHeading.Project {
    val folder = tidyPath(entry.row.cwd.orEmpty())
    val isCurrent = current != null && folder.isNotEmpty() && tidyPath(current) == folder
    return ListHeading.Project(ProjectRef(entry.ref.computerId, folder), isCurrent)
}

/** The states in their own order, or the person's groups, the current projects and the others by their last use. */
private fun partOrder(groups: List<SessionGroup>): Comparator<OverviewSection> {
    val places = groups.withIndex().associate { (place, group) -> group.id to place }
    return compareBy<OverviewSection> { rankOf(it.heading) }
        .thenBy { (it.heading as? ListHeading.State)?.section }
        .thenBy { part -> (part.heading as? ListHeading.Group)?.let { places[it.group.id] } }
        .thenByDescending { part -> part.cards.maxOf { it.entry.row.lastActiveAt ?: Long.MIN_VALUE } }
        .thenBy { (it.heading as? ListHeading.Project)?.project?.folder }
}

/** The kinds of parts, in the order they are shown. */
private enum class PartRank { State, Group, CurrentProject, OtherProject, Archived }

private fun rankOf(heading: ListHeading): PartRank = when (heading) {
    is ListHeading.State -> PartRank.State
    is ListHeading.Group -> PartRank.Group
    is ListHeading.Project -> if (heading.isCurrent) PartRank.CurrentProject else PartRank.OtherProject
    ListHeading.Archived -> PartRank.Archived
}

private val newestFirst: Comparator<OverviewCard> =
    compareByDescending { it.entry.row.lastActiveAt ?: Long.MIN_VALUE }

/** A row without a time comes last. */
private val oldestFirst: Comparator<OverviewCard> = compareBy { it.entry.row.lastActiveAt ?: Long.MAX_VALUE }

/** A session without a name comes last, in both directions. */
private val namedFirst: Comparator<OverviewCard> = compareBy { nameOf(it.entry.row).isEmpty() }

private fun orderOf(heading: ListHeading, view: ListView): Comparator<OverviewCard> = when {
    heading == ListHeading.State(SessionSection.NeedsYou) -> oldestFirst

    view.sort == ListSort.NameUp ->
        namedFirst.thenBy { nameOf(it.entry.row).lowercase() }.then(newestFirst)

    view.sort == ListSort.NameDown ->
        namedFirst.thenByDescending { nameOf(it.entry.row).lowercase() }.then(newestFirst)

    view.sort == ListSort.OldestFirst -> oldestFirst

    view.sort == ListSort.NeedsYouLast -> compareByDescending<OverviewCard> { it.activity }.then(newestFirst)

    // The parts are the states already, so inside one the newest is first (US-017.3).
    view.sort == ListSort.NewestFirst || heading is ListHeading.State -> newestFirst

    else -> compareBy<OverviewCard> { it.activity }.then(newestFirst)
}
