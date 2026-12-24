package com.vibeskoding.familiar.app.ui.computers

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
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
import com.vibeskoding.familiar.app.presentation.computers.SaveResult
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.ComputerField
import com.vibeskoding.familiar.core.computer.ComputerForm
import com.vibeskoding.familiar.core.computer.FieldProblem
import com.vibeskoding.familiar.ui.system.R
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.FieldTexts
import com.vibeskoding.familiar.ui.system.component.LabelledField
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import kotlinx.coroutines.launch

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

/**
 * The Add computer form (US-001); [save] checks it and stores it. What was typed survives a rotation, a fold and the
 * end of the process.
 */
@Composable
fun AddComputerScreen(
    save: suspend (ComputerForm) -> SaveResult,
    onSaved: (Computer) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fields = FormFields(
        label = rememberTextFieldState(),
        host = rememberTextFieldState(),
        port = rememberTextFieldState(),
        username = rememberTextFieldState(),
    )
    var result by remember { mutableStateOf<SaveResult?>(null) }
    val scope = rememberCoroutineScope()
    val submit: () -> Unit = {
        scope.launch {
            val answer = save(fields.form())
            result = answer
            if (answer is SaveResult.Saved) onSaved(answer.computer)
        }
    }
    Panel(
        title = stringResource(R.string.add_computer),
        modifier = modifier,
        actions = {
            FamiliarButton(stringResource(R.string.cancel), onCancel)
            FamiliarButton(stringResource(R.string.save_and_connect), submit, weight = ButtonWeight.Primary)
        },
    ) {
        ComputerFields(fields, result, submit)
        if (result == SaveResult.StorageFailed) {
            FamiliarText(stringResource(R.string.problem_storage), colour = FamiliarTheme.palette.accent.danger)
        }
    }
}

@Composable
private fun ComputerFields(fields: FormFields, result: SaveResult?, onSubmit: () -> Unit) {
    val problems = (result as? SaveResult.Invalid)?.problems.orEmpty()
    val labelProblem = if (result == SaveResult.LabelTaken) {
        stringResource(R.string.problem_name_taken)
    } else {
        textOf(problems[ComputerField.Label])
    }
    LabelledField(
        state = fields.label,
        texts = FieldTexts(stringResource(R.string.field_name), stringResource(R.string.field_name_hint), labelProblem),
        keyboard = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Next),
    )
    LabelledField(
        state = fields.host,
        texts = FieldTexts(
            stringResource(R.string.field_address),
            stringResource(R.string.field_address_hint),
            textOf(problems[ComputerField.Host]),
        ),
        keyboard = plainKeyboard(KeyboardType.Uri),
    )
    LabelledField(
        state = fields.port,
        texts = FieldTexts(
            stringResource(R.string.field_port),
            stringResource(R.string.field_port_hint),
            textOf(problems[ComputerField.Port]),
        ),
        keyboard = plainKeyboard(KeyboardType.Number),
    )
    LabelledField(
        state = fields.username,
        texts = FieldTexts(
            stringResource(R.string.field_user),
            stringResource(R.string.field_user_hint),
            textOf(problems[ComputerField.Username]),
        ),
        keyboard = plainKeyboard(KeyboardType.Ascii, ImeAction.Done),
        onSubmit = onSubmit,
    )
}

@Composable
private fun textOf(problem: FieldProblem?): String? = when (problem) {
    null -> null
    FieldProblem.Missing -> stringResource(R.string.problem_missing)
    FieldProblem.NotAnAddress -> stringResource(R.string.problem_address)
    FieldProblem.NotAPort -> stringResource(R.string.problem_port)
    FieldProblem.NotAUsername -> stringResource(R.string.problem_user)
    FieldProblem.TooLong -> stringResource(R.string.problem_too_long)
}
