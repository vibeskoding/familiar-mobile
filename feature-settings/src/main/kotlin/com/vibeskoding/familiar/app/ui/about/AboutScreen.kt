package com.vibeskoding.familiar.app.ui.about

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.presentation.about.AboutLink
import com.vibeskoding.familiar.app.presentation.about.AboutUi
import com.vibeskoding.familiar.app.settings.R
import com.vibeskoding.familiar.core.design.CapTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.text.LicenceText
import com.vibeskoding.familiar.ui.system.component.ActionRow
import com.vibeskoding.familiar.ui.system.component.AppBar
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.RowTexts
import com.vibeskoding.familiar.ui.system.component.SectionHeader
import com.vibeskoding.familiar.ui.system.icons.ActionIcons
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * Version, connections, stored data, links and licences (SC-65). [browse] answers false when no browser opened.
 * [report] opens the problem report and is null while problem reports are off.
 */
@Composable
fun AboutScreen(
    ui: AboutUi,
    back: () -> Unit,
    browse: (AboutLink) -> Boolean,
    modifier: Modifier = Modifier,
    report: (() -> Unit)? = null,
    tools: AboutTools? = null,
) {
    var reading by rememberSaveable { mutableStateOf<String?>(null) }
    var notOpened by rememberSaveable { mutableStateOf<AboutLink?>(null) }
    val licence = ui.licences.firstOrNull { it.name == reading }
    BackHandler(enabled = licence != null) { reading = null }
    Column(modifier.fillMaxSize()) {
        AppBar(
            title = licence?.name ?: stringResource(R.string.settings_about),
            onBack = { if (licence == null) back() else reading = null },
        )
        // Lines of text stay readable on a wide window; the app bar keeps the whole width.
        val column = Modifier.align(Alignment.CenterHorizontally)
        val page = column.widthIn(max = CapTokens.content.toComposeDp()).fillMaxSize()
        if (licence == null) {
            AboutPage(ui, notOpened, AboutRows({ reading = it.name }, report, tools), page) { link ->
                notOpened = link.takeUnless(browse)
            }
        } else {
            LicencePage(licence, page)
        }
    }
}

/** What the rows of the page that are no links do. */
private class AboutRows(val read: (LicenceText) -> Unit, val report: (() -> Unit)?, val tools: AboutTools?)

@Composable
private fun AboutPage(
    ui: AboutUi,
    notOpened: AboutLink?,
    rows: AboutRows,
    modifier: Modifier,
    onBrowse: (AboutLink) -> Unit,
) {
    LazyColumn(modifier) {
        item {
            Paragraph(
                stringResource(R.string.settings_version, ui.version.name, ui.version.build),
                role = TextRole.Row,
            )
        }
        item { Paragraph(stringResource(R.string.settings_disclaimer)) }
        header(R.string.settings_connects)
        item { Paragraph(stringResource(R.string.settings_connects_computers)) }
        item {
            val updates =
                if (ui.looksForUpdates) R.string.settings_connects_updates else R.string.settings_connects_no_updates
            Paragraph(stringResource(updates))
        }
        header(R.string.settings_stored)
        item { Paragraph(stringResource(R.string.settings_stored_what)) }
        rows.report?.let { report ->
            item(key = "report") {
                val texts = RowTexts(stringResource(R.string.settings_report), icon = FamiliarIcon.BugReport)
                ActionRow(texts, report)
            }
        }
        rows.tools?.let { usageAndDiagnostics(it) }
        header(R.string.settings_links)
        items(AboutLink.entries, key = { it.name }) { link ->
            LinkRow(link) { onBrowse(link) }
            if (notOpened == link) {
                SelectionContainer {
                    Paragraph(
                        text = stringResource(R.string.settings_no_browser, link.address),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        }
        header(R.string.settings_licences)
        items(ui.licences, key = { it.name }) { licence ->
            ActionRow(RowTexts(licence.name, icon = ActionIcons.of(UiAction.Details)), { rows.read(licence) })
        }
    }
}

@Composable
private fun LicencePage(licence: LicenceText, modifier: Modifier) {
    SelectionContainer(modifier) {
        LazyColumn(Modifier.fillMaxSize()) { items(licence.lines) { Paragraph(it) } }
    }
}

private fun LazyListScope.header(@StringRes title: Int) = item(key = title) { SectionHeader(stringResource(title)) }

@Composable
private fun LinkRow(link: AboutLink, onClick: () -> Unit) {
    val (title, icon) = when (link) {
        AboutLink.Sponsors -> R.string.settings_link_sponsors to ActionIcons.of(UiAction.Open)
        AboutLink.Saweria -> R.string.settings_link_saweria to ActionIcons.of(UiAction.Open)
        AboutLink.Source -> R.string.settings_link_source to FamiliarIcon.DataObject
        AboutLink.EditorExtension -> R.string.settings_link_extension to FamiliarIcon.Computer
    }
    ActionRow(RowTexts(stringResource(title), link.address.removePrefix("https://"), icon), onClick)
}

@Composable
internal fun Paragraph(text: String, modifier: Modifier = Modifier, role: TextRole = TextRole.Body) {
    val padding = Modifier.padding(SpacingTokens.padding.toComposeDp(), SpacingTokens.s1.toComposeDp())
    FamiliarText(text, modifier.then(padding), role)
}
