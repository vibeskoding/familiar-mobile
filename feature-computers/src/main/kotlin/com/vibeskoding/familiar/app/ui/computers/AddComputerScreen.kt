package com.vibeskoding.familiar.app.ui.computers

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.vibeskoding.familiar.app.computers.R
import com.vibeskoding.familiar.app.presentation.computers.SaveResult
import com.vibeskoding.familiar.core.computer.ComputerField
import com.vibeskoding.familiar.core.computer.ComputerForm
import com.vibeskoding.familiar.core.computer.FieldProblem
import com.vibeskoding.familiar.core.computer.isTailscaleAddress
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.ErrorLine
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.FieldTexts
import com.vibeskoding.familiar.ui.system.component.LabelledField
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import kotlinx.coroutines.launch
import com.vibeskoding.familiar.ui.system.R as SystemR

/** The fields as the user types; the form is read from them when it is saved. */
private class FormFields(
    val label: TextFieldState,
    val host: TextFieldState,
    val port: TextFieldState,
    val username: TextFieldState,
) {
    fun form() = ComputerForm(
        label = label.text.toString(),
        host = host.text.toString(),
        port = port.text.toString(),
        username = username.text.toString(),
    )
}

/** Names and addresses are not words: no capitals, no corrections. */
private fun plainKeyboard(type: KeyboardType, action: ImeAction = ImeAction.Next) =
    KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = type, imeAction = action)

/** What the form starts with. It never changes, which the compiler cannot see for a class of another module. */
@Immutable
data class FormStart(val form: ComputerForm = ComputerForm())

/**
 * The Add computer form (US-001), which starts with [start]. What was typed survives a rotation, a fold and the end
 * of the process.
 */
@Composable
fun AddComputerScreen(actions: AddComputerActions, modifier: Modifier = Modifier, start: FormStart = FormStart()) {
    val fields = FormFields(
        label = rememberTextFieldState(start.form.label),
        host = rememberTextFieldState(start.form.host),
        port = rememberTextFieldState(start.form.port),
        username = rememberTextFieldState(start.form.username),
    )
    var result by remember { mutableStateOf<SaveResult?>(null) }
    val scope = rememberCoroutineScope()
    val submit: () -> Unit = {
        scope.launch {
            val answer = actions.save(fields.form())
            result = answer
            if (answer is SaveResult.Saved) actions.saved(answer.computer)
        }
    }
    Panel(
        title = stringResource(SystemR.string.add_computer),
        modifier = modifier,
        onBack = actions.cancel,
        actions = {
            FamiliarButton(stringResource(SystemR.string.save_and_connect), submit, weight = ButtonWeight.Primary)
        },
    ) {
        ComputerFields(fields, result, submit)
        if (result == SaveResult.StorageFailed) {
            ErrorLine(stringResource(SystemR.string.problem_storage))
        }
    }
}

@Composable
private fun ComputerFields(fields: FormFields, result: SaveResult?, onSubmit: () -> Unit) {
    val problems = (result as? SaveResult.Invalid)?.problems.orEmpty()
    val labelProblem = if (result == SaveResult.LabelTaken) {
        stringResource(SystemR.string.problem_name_taken)
    } else {
        textOf(problems[ComputerField.Label])
    }
    LabelledField(
        state = fields.label,
        texts = FieldTexts(
            stringResource(SystemR.string.field_name),
            stringResource(SystemR.string.field_name_hint),
            labelProblem,
        ),
        keyboard = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Next),
    )
    LabelledField(
        state = fields.host,
        texts = FieldTexts(
            stringResource(SystemR.string.field_address),
            stringResource(SystemR.string.field_address_hint),
            textOf(problems[ComputerField.Host]),
        ),
        keyboard = plainKeyboard(KeyboardType.Uri),
    )
    if (isTailscaleAddress(fields.host.text.toString())) {
        FamiliarText(
            text = stringResource(R.string.computers_tailscale),
            role = TextRole.Meta,
            colour = FamiliarTheme.palette.surface.foregroundMuted,
        )
    }
    LabelledField(
        state = fields.port,
        texts = FieldTexts(
            stringResource(SystemR.string.field_port),
            stringResource(SystemR.string.field_port_hint),
            textOf(problems[ComputerField.Port]),
        ),
        keyboard = plainKeyboard(KeyboardType.Number),
    )
    LabelledField(
        state = fields.username,
        texts = FieldTexts(
            stringResource(SystemR.string.field_user),
            stringResource(SystemR.string.field_user_hint),
            textOf(problems[ComputerField.Username]),
        ),
        keyboard = plainKeyboard(KeyboardType.Ascii, ImeAction.Done),
        onSubmit = onSubmit,
    )
}

@Composable
private fun textOf(problem: FieldProblem?): String? = when (problem) {
    null -> null
    FieldProblem.Missing -> stringResource(SystemR.string.problem_missing)
    FieldProblem.NotAnAddress -> stringResource(SystemR.string.problem_address)
    FieldProblem.NotAPort -> stringResource(SystemR.string.problem_port)
    FieldProblem.NotAUsername -> stringResource(SystemR.string.problem_user)
    FieldProblem.TooLong -> stringResource(SystemR.string.problem_too_long)
}
