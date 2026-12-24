package com.vibeskoding.familiar.app.ui.computers

import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.computers.R
import com.vibeskoding.familiar.app.presentation.computers.IdentityUi
import com.vibeskoding.familiar.app.presentation.computers.SaveResult
import com.vibeskoding.familiar.ui.system.component.CodeBlock
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.FieldTexts
import com.vibeskoding.familiar.ui.system.component.LabelledField
import com.vibeskoding.familiar.ui.system.theme.TextRole
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import com.vibeskoding.familiar.ui.system.R as SystemR

/** The name of a computer, changed in place (US-009.1). */
@Composable
internal fun RenameComputer(name: String, rename: suspend (String) -> SaveResult) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    if (!isOpen) {
        FamiliarButton(stringResource(R.string.computers_rename), { isOpen = true })
        return
    }
    val field = rememberTextFieldState(name)
    var result by remember { mutableStateOf<SaveResult?>(null) }
    val scope = rememberCoroutineScope()
    val save: () -> Unit = {
        scope.launch {
            val answer = rename(field.text.toString())
            result = answer
            if (answer is SaveResult.Saved) isOpen = false
        }
    }
    LabelledField(
        state = field,
        texts = FieldTexts(
            stringResource(SystemR.string.field_name),
            stringResource(SystemR.string.field_name_hint),
            renameProblem(result),
        ),
        onSubmit = save,
    )
    FamiliarButton(stringResource(R.string.computers_rename_save), save)
    FamiliarButton(stringResource(SystemR.string.cancel), { isOpen = false })
}

@Composable
private fun renameProblem(result: SaveResult?): String? = when (result) {
    null, is SaveResult.Saved -> null

    SaveResult.LabelTaken -> stringResource(SystemR.string.problem_name_taken)

    SaveResult.StorageFailed -> stringResource(SystemR.string.problem_storage)

    // The address is not changed here, so the name itself is what is wrong: a blank one takes the address.
    is SaveResult.Invalid -> stringResource(SystemR.string.problem_too_long)
}

/** The saved identity of the computer, and every time the person replaced it (US-006.5). */
@Composable
internal fun SavedIdentity(identity: IdentityUi) {
    val fingerprint = identity.fingerprint ?: return
    FamiliarText(stringResource(R.string.computers_identity), Modifier.semantics { heading() }, TextRole.Section)
    CodeBlock(fingerprint)
    identity.replaced.forEach {
        val time = localTime(it.atMillis)
        FamiliarText(
            text = stringResource(R.string.computers_identity_replaced, time, it.before, it.after),
            role = TextRole.Meta,
        )
    }
}

internal fun localTime(millis: Long): String = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
    .withZone(ZoneId.systemDefault())
    .format(Instant.ofEpochMilli(millis))
