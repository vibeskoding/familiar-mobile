package com.vibeskoding.familiar.app.ui.approvals

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.approvals.R
import com.vibeskoding.familiar.app.presentation.approvals.BackupUi
import com.vibeskoding.familiar.app.presentation.approvals.ConsentUi
import com.vibeskoding.familiar.app.presentation.approvals.LineChange
import com.vibeskoding.familiar.app.presentation.approvals.PhoneUi
import com.vibeskoding.familiar.app.presentation.approvals.SettingsLine
import com.vibeskoding.familiar.core.approval.cardLine
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.CheckRow
import com.vibeskoding.familiar.ui.system.component.CodeBlock
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.RowTexts
import com.vibeskoding.familiar.ui.system.component.SectionHeader

/**
 * Everything that an install changes, before it changes anything (US-013.1). Leaving with Back is no answer; "Not now"
 * is one. Other phones start unchecked, so only a phone that the person picks may go on answering.
 */
@Composable
internal fun ConsentPage(consent: ConsentUi, actions: ConsentActions, modifier: Modifier = Modifier) {
    var mine by rememberSaveable(consent) { mutableStateOf(emptyList<String>()) }
    val buttons = @Composable {
        ButtonPair(
            PairButton(stringResource(R.string.approvals_setup_not_now), enabled = true, actions.onDecline),
            PairButton(stringResource(R.string.approvals_setup_install), enabled = true) {
                actions.onInstall(consent, mine.toSet())
            },
        )
    }
    BackHandler(onBack = actions.onClose)
    SetupPage(PageFrame(stringResource(R.string.approvals_consent_title), actions.onClose), buttons, modifier) {
        WhatItDoes(consent.waitMinutes)
        SettingsChange(consent)
        NewFiles(consent)
        if (consent.otherPhones.isNotEmpty()) {
            OtherPhones(consent.otherPhones, mine) { phone ->
                mine = if (phone.fingerprint in mine) mine - phone.fingerprint else mine + phone.fingerprint
            }
        }
        SectionHeader(stringResource(R.string.approvals_consent_remove_title))
        FamiliarText(stringResource(R.string.approvals_consent_remove))
    }
}

@Composable
private fun WhatItDoes(waitMinutes: Int) {
    FamiliarText(stringResource(R.string.approvals_consent_cards))
    FamiliarText(stringResource(R.string.approvals_consent_scope))
    FamiliarText(pluralStringResource(R.plurals.approvals_consent_wait, waitMinutes, waitMinutes))
    FamiliarText(stringResource(R.string.approvals_consent_rules))
}

@Composable
private fun SettingsChange(consent: ConsentUi) {
    SectionHeader(stringResource(R.string.approvals_consent_settings_title))
    CodeBlock(cardLine(consent.settingsPath))
    FamiliarText(stringResource(R.string.approvals_consent_settings))
    consent.lines.forEach { Line(it) }
    FamiliarText(stringResource(R.string.approvals_consent_backup, cardLine(consent.backupFolder)))
}

/** The mark in front says what happens to the line, without any colour. */
@Composable
private fun Line(line: SettingsLine) {
    val word = when (line.change) {
        LineChange.Added -> R.string.approvals_consent_added
        LineChange.Removed -> R.string.approvals_consent_removed
        LineChange.Same -> R.string.approvals_consent_same
    }
    CodeBlock(stringResource(word, cardLine(line.text)))
}

@Composable
private fun NewFiles(consent: ConsentUi) {
    SectionHeader(stringResource(R.string.approvals_consent_files_title))
    consent.files.forEach { file ->
        Column(Modifier.fillMaxWidth()) {
            FamiliarText(stringResource(wordOf(file.use)))
            CodeBlock(cardLine(file.path))
        }
    }
}

@Composable
private fun OtherPhones(phones: List<PhoneUi>, mine: List<String>, onToggle: (PhoneUi) -> Unit) {
    SectionHeader(stringResource(R.string.approvals_consent_phones_title))
    FamiliarText(stringResource(R.string.approvals_consent_phones))
    phones.forEach { phone ->
        CheckRow(
            texts = RowTexts(nameOf(phone), cardLine(phone.fingerprint)),
            checked = phone.fingerprint in mine,
            onChange = { onToggle(phone) },
            enabled = phone.known,
        )
    }
}

/** Asks before a removal. With a [backup] the person chooses between keeping later changes and the old file. */
@Composable
internal fun RemovalPage(backup: BackupUi?, actions: RemovalActions, modifier: Modifier = Modifier) {
    val buttons = @Composable {
        ButtonPair(
            PairButton(stringResource(R.string.approvals_cancel), enabled = true, actions.onClose),
            PairButton(stringResource(R.string.approvals_setup_remove), enabled = true, actions.onRemove),
            ButtonWeight.Danger,
        )
    }
    BackHandler(onBack = actions.onClose)
    SetupPage(PageFrame(stringResource(R.string.approvals_removal_title), actions.onClose), buttons, modifier) {
        FamiliarText(stringResource(R.string.approvals_removal_body))
        if (backup != null) OldSettings(backup, actions)
    }
}

/** Names the two files and their times only: the phone never reads the copy (US-014.3). */
@Composable
private fun OldSettings(backup: BackupUi, actions: RemovalActions) {
    val changed = actions.timeOf(backup.settingsChangedAtMillis)
    val saved = actions.timeOf(backup.savedAtMillis)
    SectionHeader(stringResource(R.string.approvals_removal_backup_title))
    FamiliarText(stringResource(R.string.approvals_removal_settings, cardLine(backup.settingsPath), changed))
    FamiliarText(stringResource(R.string.approvals_removal_copy, backup.name, saved))
    FamiliarText(stringResource(R.string.approvals_removal_backup_body))
    FamiliarButton(
        label = stringResource(R.string.approvals_removal_restore),
        onClick = actions.onRestore,
        weight = ButtonWeight.Danger,
    )
}
