package com.vibeskoding.familiar.app.presentation.terminal

import com.vibeskoding.familiar.core.terminal.ClipboardRequest
import com.vibeskoding.familiar.core.terminal.isSafeLink
import com.vibeskoding.familiar.host.terminal.PhoneActions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** What the computer wants to do on the phone: it is asked in [shown] and done by [phone] only after a yes. */
class TerminalQuestions internal constructor(
    private val shown: MutableStateFlow<TerminalUi>,
    private val phone: PhoneActions,
) {
    /** The program wants to write the clipboard. */
    fun copyRequested(request: ClipboardRequest) = ask(TerminalQuestion.CopyText(request.text))

    /** The person tapped a link. Only an address that is shown in full and leads to `https` is offered. */
    fun linkTapped(address: String) {
        if (isSafeLink(address)) ask(TerminalQuestion.OpenLink(address))
    }

    /** The person agreed to [question], the one that was on the screen. Returns whether the phone could do it. */
    fun allow(question: TerminalQuestion): Boolean {
        dismiss(question)
        return when (question) {
            is TerminalQuestion.CopyText -> phone.copy(question.text)
            is TerminalQuestion.OpenLink -> phone.openLink(question.address)
        }
    }

    /** The person closed [question] without agreeing. */
    fun dismiss(question: TerminalQuestion) = shown.update {
        if (it.question == question) it.copy(question = null) else it
    }

    /** An open question is never replaced: the person must not agree to a text that changed under the finger. */
    private fun ask(question: TerminalQuestion) = shown.update {
        if (it.question == null) it.copy(question = question) else it
    }
}
