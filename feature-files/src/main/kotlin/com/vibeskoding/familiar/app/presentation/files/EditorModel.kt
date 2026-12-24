package com.vibeskoding.familiar.app.presentation.files

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vibeskoding.familiar.core.document.TextCodec
import com.vibeskoding.familiar.core.files.TextEncoding
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.host.files.Draft
import com.vibeskoding.familiar.host.files.DraftKey
import com.vibeskoding.familiar.host.files.DraftStore
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** A pause in the typing this long keeps a draft. */
private val DRAFT_DELAY: Duration = 500.milliseconds

/** How often the app looks whether a save that was cut has arrived. */
private val LOOK_EVERY: Duration = 5.seconds

/** What turns the text of a file into bytes and proves them. */
class TextTools(val codec: TextCodec, val digest: (ByteArray) -> String)

/** What the editor works with, built by the wiring. */
class EditorTools(
    val open: suspend () -> Outcome<OpenProject, FileError>,
    val text: TextTools,
    val drafts: DraftStore,
    val clock: WallClock,
    val consents: Consents,
    /** True while a session works in the project. */
    val agentWorks: suspend () -> Boolean,
)

/** State holder of the editor of the file [key]. [encoding] is the one the viewer shows it in. */
class EditorModel(private val key: DraftKey, encoding: TextEncoding?, private val tools: EditorTools) :
    ViewModel() {
    private val current = MutableStateFlow(EditorState())
    val state: StateFlow<EditorState> = current.asStateFlow()

    private val opener = TextOpener(tools.text)
    private val open: suspend () -> Outcome<OpenedText, FileError> = {
        tools.open().flatMap { opener.open(it.files, key.path, tools.consents, encoding) }
    }
    private var document: EditedDocument? = null
    private var draft: Draft? = null
    private var leaving = false
    private var watching: Job? = null

    init {
        viewModelScope.launch { load() }
    }

    fun onEvent(event: EditorEvent) {
        when (event) {
            EditorEvent.Leave -> if (document?.changed == true) {
                current.update { it.copy(question = EditorQuestion.Leave) }
            } else {
                close()
            }

            EditorEvent.Dismiss -> {
                leaving = false
                current.update { it.copy(question = null, notice = null) }
            }

            EditorEvent.RestoreDraft -> restore()

            EditorEvent.SaveAndLeave -> {
                leaving = true
                save { it.save() }
            }

            EditorEvent.SaveLinked -> {
                document?.acceptLink()
                save { it.save() }
            }

            EditorEvent.Save -> save { it.save() }

            EditorEvent.Overwrite -> save { it.overwrite() }

            EditorEvent.SaveBeside -> viewModelScope.launch { saveBeside() }

            EditorEvent.Retry -> viewModelScope.launch { load() }

            EditorEvent.DropDraft -> viewModelScope.launch {
                forgetDraft()
                current.update { it.copy(question = null) }
            }

            EditorEvent.Discard -> viewModelScope.launch {
                forgetDraft()
                close()
            }

            EditorEvent.Reload -> viewModelScope.launch {
                forgetDraft()
                load()
            }
        }
    }

    /** The screen closes, and the text is let go of. */
    private fun close() {
        watching?.cancel()
        document = null
        current.value = EditorState(closed = true)
    }

    private suspend fun load() {
        watching?.cancel()
        current.value = EditorState()
        when (val opened = open()) {
            is Outcome.Failure -> current.value = EditorState(EditorPhase.Problem(opened.error.toProblem()))

            is Outcome.Success -> when (val text = opened.value) {
                is OpenedText.Blocked -> current.value = EditorState(EditorPhase.Blocked(text.block))
                is OpenedText.Ready -> edit(EditedDocument(text.file, text.version, tools.text.codec, open))
            }
        }
    }

    private suspend fun edit(opened: EditedDocument) {
        document = opened
        draft = tools.drafts.find(key)?.takeIf { it.text != opened.input.text.toString() }
        current.value = EditorState(
            phase = EditorPhase.Ready(opened.input),
            question = draft?.let { EditorQuestion.Restore(it.savedAtMillis) },
            agentWorks = tools.agentWorks(),
        )
        watching = viewModelScope.launch {
            snapshotFlow { opened.input.text.toString() }.collectLatest { text -> track(opened, text) }
        }
    }

    /** Keeps the draft in step with the text; the offered draft of an earlier run waits for its answer. */
    private suspend fun track(opened: EditedDocument, text: String) {
        current.update { it.copy(changed = opened.changed) }
        delay(DRAFT_DELAY)
        when {
            draft != null -> Unit
            opened.changed -> tools.drafts.keep(key, Draft(text, opened.expected, tools.clock.nowMillis()))
            else -> tools.drafts.drop(key)
        }
    }

    /** The draft keeps the version it was based on, so a change of the file since then is a conflict at the save. */
    private fun restore() {
        val opened = document ?: return
        draft?.let {
            opened.expected = it.baseSha256
            opened.input.setTextAndPlaceCursorAtEnd(it.text)
        }
        draft = null
        current.update { it.copy(question = null) }
    }

    private suspend fun forgetDraft() {
        watching?.takeIf { draft == null }?.cancel()
        draft = null
        tools.drafts.drop(key)
    }

    /** One save at a time; the person can go on typing meanwhile. */
    private fun save(write: suspend (EditedDocument) -> SaveResult) {
        val opened = document
        when {
            opened == null || current.value.saving -> Unit

            opened.needsConsent -> current.update {
                it.copy(question = EditorQuestion.SaveLinked(opened.path, outside = !opened.inProject))
            }

            else -> {
                current.update { it.copy(saving = true, question = null, notice = null) }
                viewModelScope.launch {
                    var result = write(opened)
                    while (result == SaveResult.Unknown) {
                        current.update { it.copy(notice = EditorNotice.Unknown) }
                        delay(LOOK_EVERY)
                        result = opened.lookAgain()
                    }
                    settle(opened, result)
                }
            }
        }
    }

    private suspend fun settle(opened: EditedDocument, result: SaveResult) {
        if (result is SaveResult.Saved && !opened.changed) tools.drafts.drop(key)
        val closes = leaving && !opened.changed && result == SaveResult.Saved(null)
        leaving = false
        if (closes) return close()
        current.update {
            it.copy(
                saving = false,
                changed = opened.changed,
                question = (result as? SaveResult.Conflict)?.let { found -> EditorQuestion.Conflict(found.difference) },
                notice = result.toNotice(),
            )
        }
    }

    /** The changes are safe in the new file, so the editor goes on with the version of the computer. */
    private suspend fun saveBeside() {
        val saved = document?.saveBeside() ?: return
        if (saved is Outcome.Success) {
            forgetDraft()
            load()
        }
        val notice = when (saved) {
            is Outcome.Success -> EditorNotice.SavedBeside(saved.value)
            is Outcome.Failure -> saved.error.toNotice()
        }
        current.update { it.copy(question = null, notice = notice) }
    }
}

private fun SaveResult.toNotice(): EditorNotice? = when (this) {
    is SaveResult.Saved -> otherVersion?.let(EditorNotice::OtherVersionKept) ?: EditorNotice.Saved
    is SaveResult.NoCharacter -> EditorNotice.NoCharacter(charset)
    is SaveResult.Refused -> EditorNotice.NotSaved(problem)
    is SaveResult.Conflict -> null
    SaveResult.Unknown -> EditorNotice.Unknown
}
