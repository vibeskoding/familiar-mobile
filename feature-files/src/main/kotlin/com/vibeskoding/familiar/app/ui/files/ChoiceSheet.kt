package com.vibeskoding.familiar.app.ui.files

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import com.vibeskoding.familiar.ui.system.component.ActionRow
import com.vibeskoding.familiar.ui.system.component.ContentSheet
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.RowTexts
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon

/** A list with one chosen entry; a tap chooses and closes. */
@Composable
internal fun ChoiceSheet(title: String, choices: List<Choice>, onChoose: (Int) -> Unit, onDismiss: () -> Unit) {
    ContentSheet(title, onDismiss) {
        LazyColumn {
            itemsIndexed(choices) { index, choice ->
                ActionRow(
                    texts = RowTexts(choice.label),
                    onClick = {
                        onChoose(index)
                        onDismiss()
                    },
                    selected = choice.chosen,
                ) {
                    if (choice.chosen) FamiliarIconImage(FamiliarIcon.Check, label = null)
                }
            }
        }
    }
}
