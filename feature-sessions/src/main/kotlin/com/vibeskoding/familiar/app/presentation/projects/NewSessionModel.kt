package com.vibeskoding.familiar.app.presentation.projects

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vibeskoding.familiar.core.project.KnownProject
import com.vibeskoding.familiar.core.project.ProjectRef
import com.vibeskoding.familiar.core.project.RememberedProjects
import com.vibeskoding.familiar.core.project.projectToStartIn
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.project.ProjectMemory
import com.vibeskoding.familiar.host.session.NewSessions
import com.vibeskoding.familiar.host.session.StartRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val DRAFT_NAMESPACE = "new-session"
private const val DRAFT_PROMPT = "prompt"
private const val KEEP_AFTER_LEAVING_MILLIS = 5_000L

/** What the New session screen shows. [projects] is null until the phone knows them. */
@Immutable
data class NewSessionUi(
    val projects: List<KnownProject>? = null,
    val target: ProjectRef? = null,
    val labels: Map<Long, String> = emptyMap(),
    val start: StartStage = StartStage.Ready,
) {
    val isBusy: Boolean get() = start == StartStage.Waiting || start == StartStage.Starting
}

/** What the screens about projects read. */
class ProjectSources(
    val known: Flow<List<KnownProject>>,
    val remembered: Flow<RememberedProjects>,
    val labels: Flow<Map<Long, String>>,
)

/** Chooses the project, keeps the half-written prompt, and starts the session (US-030, US-046). */
class NewSessionModel(
    sources: ProjectSources,
    private val memory: ProjectMemory,
    private val sessions: NewSessions,
    private val phoneState: PhoneState,
) : ViewModel() {
    val state: StateFlow<NewSessionUi> =
        combine(sources.known, sources.remembered, sources.labels, sessions.state) { known, remembered, labels, start ->
            NewSessionUi(known, projectToStartIn(known, remembered.last), labels, stageOf(start))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_AFTER_LEAVING_MILLIS), NewSessionUi())

    fun choose(project: ProjectRef) {
        viewModelScope.launch { memory.choose(project) }
    }

    fun remove(project: ProjectRef) {
        viewModelScope.launch { memory.remove(project) }
    }

    /** The prompt that was written and never started; empty when there is none. */
    suspend fun draft(): String = phoneState.entries(DRAFT_NAMESPACE).first().getOrNull()?.get(DRAFT_PROMPT).orEmpty()

    suspend fun keepDraft(prompt: String) {
        phoneState.write(DRAFT_NAMESPACE, mapOf(DRAFT_PROMPT to prompt.ifEmpty { null }))
    }

    /** A person's tap on Start. */
    fun start(prompt: String, name: String) {
        val target = state.value.target ?: return
        if (prompt.isNotBlank()) sessions.start(StartRequest(target.computerId, target.folder, prompt, name))
    }

    fun cancel() = sessions.cancel()

    /** The person goes to answer whether to trust [project]; it stays the chosen one, and Start is free again after. */
    suspend fun leaveForTrust(project: ProjectRef) {
        memory.choose(project)
        sessions.finish()
    }

    /** The started session is about to open: its prompt is no draft any more. */
    suspend fun finish() {
        keepDraft("")
        sessions.finish()
    }
}
