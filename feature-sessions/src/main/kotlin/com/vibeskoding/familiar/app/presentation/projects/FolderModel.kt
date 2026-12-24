package com.vibeskoding.familiar.app.presentation.projects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vibeskoding.familiar.core.project.KnownProject
import com.vibeskoding.familiar.core.project.NameSearch
import com.vibeskoding.familiar.core.project.nameOfPath
import com.vibeskoding.familiar.core.project.stepsOf
import com.vibeskoding.familiar.core.project.typedPath
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.Normalizer
import kotlin.time.Duration.Companion.milliseconds

/** How long the person must pause before the folder of a half-typed path is read. */
private val TYPING_PAUSE = 250.milliseconds

/** Keeps the state over a turn of the phone, and no longer. */
private const val KEEP_AFTER_LEAVING_MILLIS = 5_000L

private const val HOME = "~"

/** What was read: the open folder and its content. */
private data class OpenFolder(
    val folder: String? = null,
    val rows: List<FolderRow>? = null,
    val problem: FolderProblem? = null,
)

/**
 * Browses the folders of one computer (US-045, US-047). One text field does both jobs: a plain word filters the open
 * folder, and a text with a slash is a path, whose folder opens while it is typed, so its entries complete it. Work on
 * long lists runs on [compute].
 */
class FolderModel(
    private val reader: FolderReader,
    projects: Flow<List<KnownProject>>,
    private val startAt: String?,
    compute: CoroutineDispatcher,
) : ViewModel() {
    private val open = MutableStateFlow(OpenFolder())
    private val typed = MutableStateFlow("")
    private val showsHidden = MutableStateFlow(false)
    private var home: String? = null

    /** The folder that a relative path starts from: the last one opened by a tap, not by typing. */
    private var base: String? = null
    private var reading: Job? = null
    private var listing: Job? = null

    val state: StateFlow<FolderUi> = combine(open, typed, showsHidden, projects, ::shown)
        .flowOn(compute)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_AFTER_LEAVING_MILLIS), FolderUi())

    init {
        read {
            home = reader.home().getOrNull()
            goTo(startAt ?: HOME)
        }
    }

    /** Opens [folder] after a tap; the caller empties the text field. */
    fun open(folder: String) {
        typed.value = ""
        read { goTo(folder) }
    }

    fun toggleHidden() = showsHidden.update { !it }

    /** The text of the field changed. */
    fun type(text: String) {
        if (typed.value == text) return
        typed.value = text
        if (isPath(text)) {
            read {
                delay(TYPING_PAUSE)
                val folder = pathOf(if (text == HOME) text else text.substringBeforeLast('/') + '/')
                reader.folderAt(folder).getOrNull()?.takeIf { it != open.value.folder }?.let { show(it) }
            }
        } else {
            open.update { it.copy(problem = null) }
        }
    }

    /** Enter in the field: a path opens, a word opens the first folder it finds. [onOpened] empties the field. */
    fun submit(text: String, onOpened: () -> Unit) {
        val match = if (isPath(text)) null else state.value.rows?.firstOrNull { it.canOpen }
        read {
            if (goTo(match?.path ?: text)) {
                typed.value = ""
                onOpened()
            }
        }
    }

    private fun read(work: suspend () -> Unit) {
        reading?.cancel()
        reading = viewModelScope.launch { work() }
    }

    /** True when the folder opened; else the problem shows and everything else stays as it was. */
    private suspend fun goTo(text: String): Boolean = when (val folder = reader.folderAt(pathOf(text))) {
        is Outcome.Failure -> {
            open.update { it.copy(problem = folder.error) }
            false
        }

        is Outcome.Success -> {
            base = folder.value
            show(folder.value)
            true
        }
    }

    private fun pathOf(text: String): String {
        val start = home ?: "/"
        return typedPath(text, base ?: start, start) ?: base ?: start
    }

    /** Reads the content on its own, so that typing a filter does not stop a long list. */
    private fun show(folder: String) {
        open.value = OpenFolder(folder)
        listing?.cancel()
        listing = viewModelScope.launch {
            reader.content(folder).collect { page ->
                open.update { now ->
                    when {
                        now.folder != folder -> now
                        page is Outcome.Failure -> now.copy(rows = emptyList(), problem = page.error)
                        else -> now.copy(rows = page.getOrNull()?.rows)
                    }
                }
            }
        }
    }
}

private fun isPath(text: String): Boolean = '/' in text || text == HOME

/** The part of a typed text that filters: the last step of a path. */
private fun wordOf(text: String): String = if (text == HOME) "" else text.substringAfterLast('/')

private fun shown(open: OpenFolder, text: String, showsHidden: Boolean, projects: List<KnownProject>): FolderUi {
    val word = wordOf(text)
    val search = NameSearch(word) { Normalizer.normalize(it, Normalizer.Form.NFD) }
    val isHiddenWanted = showsHidden || word.startsWith('.')
    return FolderUi(
        folder = open.folder,
        steps = open.folder?.let(::stepsOf).orEmpty(),
        rows = open.rows?.filter { (isHiddenWanted || !it.name.startsWith('.')) && search.isIn(it.name) },
        projects = if (isPath(text)) emptyList() else projects.filter { matches(it, search) },
        problem = open.problem,
        query = word,
        showsHidden = showsHidden,
    )
}

/** Without a text every known project is offered at the start of the list. */
private fun matches(project: KnownProject, search: NameSearch): Boolean =
    search.matchesAll || search.isSpreadIn(nameOfPath(project.ref.folder)) || search.isIn(project.ref.folder)
