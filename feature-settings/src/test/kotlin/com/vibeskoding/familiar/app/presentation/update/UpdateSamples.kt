package com.vibeskoding.familiar.app.presentation.update

import com.vibeskoding.familiar.core.update.BlockedVersion
import com.vibeskoding.familiar.core.update.ReleaseChannel
import com.vibeskoding.familiar.core.update.ReleaseFile
import com.vibeskoding.familiar.core.update.UpdateManifest
import com.vibeskoding.familiar.core.update.UpdateOffer
import com.vibeskoding.familiar.core.update.UpdateState
import com.vibeskoding.familiar.host.update.AppUpdates
import kotlinx.coroutines.flow.MutableStateFlow

/** A verified manifest for tests of what the app shows about it. */
internal fun sampleManifest(versionCode: Long = 11, notes: String = "Better") = UpdateManifest(
    channel = ReleaseChannel.Stable,
    versionCode = versionCode,
    versionName = "1.1",
    minSdk = 33,
    file = ReleaseFile("https://one.example/a.apk", 2_000_000, "ab".repeat(32), "cd".repeat(32), "com.example.app"),
    issuedAtMillis = 1,
    validUntilMillis = 2,
    halt = false,
    blocked = emptyList(),
    notesUrl = "https://one.example/notes",
    notes = notes,
)

internal val sampleOffer = UpdateOffer.Available(sampleManifest(), stale = false)

/** Updates whose state the test sets; it writes down what was asked. */
internal class FakeUpdates(state: UpdateState = UpdateState.Idle) : AppUpdates {
    override val state = MutableStateFlow(state)
    override val warning = MutableStateFlow<BlockedVersion?>(null)
    val asked = mutableListOf<String>()

    override suspend fun check() {
        asked += "check"
    }

    override suspend fun download() {
        asked += "download"
    }

    override suspend fun install() {
        asked += "install"
    }
}
