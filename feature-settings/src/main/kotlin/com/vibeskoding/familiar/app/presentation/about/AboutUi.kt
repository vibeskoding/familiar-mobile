package com.vibeskoding.familiar.app.presentation.about

import androidx.compose.runtime.Immutable

/** The version of the installed app. */
data class AppVersion(val name: String, val build: Long)

/** A licence text or notice that ships inside the app; [name] is its file name. */
data class LicenceText(val name: String, val lines: List<String>)

/** What the About page shows (US-079). [looksForUpdates] is false in a build that never asks for a new version. */
@Immutable
data class AboutUi(val version: AppVersion, val looksForUpdates: Boolean, val licences: List<LicenceText>)

/** The pages the app links to. Each one opens in the browser, and only after a tap (US-079.2). */
enum class AboutLink(val address: String) {
    Sponsors("https://github.com/sponsors/ifundeasy"),
    Saweria("https://saweria.co/ifundeasy"),
    Source("https://github.com/vibeskoding/familiar-mobile"),
    EditorExtension("https://marketplace.visualstudio.com/items?itemName=vibeskoding.familiar"),
}
