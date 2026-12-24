package com.vibeskoding.familiar.app.presentation.update

import com.vibeskoding.familiar.app.presentation.about.AppVersion
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.update.ReleaseChannel
import com.vibeskoding.familiar.core.update.UpdateManifest
import com.vibeskoding.familiar.host.data.PhoneState
import kotlinx.coroutines.flow.first

/** Knows whether the running version came with an update that the person has not read about yet (US-075.3). */
class InstalledVersion(
    val version: AppVersion,
    private val phoneState: PhoneState,
    private val keptManifest: suspend (ReleaseChannel) -> UpdateManifest?,
) {
    /** The notes of the running version, when its manifest is still on the phone and has any. */
    suspend fun notes(): ReleaseNotes? = ReleaseChannel.entries
        .firstNotNullOfOrNull { channel -> keptManifest(channel)?.takeIf { it.versionCode == version.build } }
        ?.takeIf { it.notes.isNotBlank() }
        ?.let { ReleaseNotes(it.versionName, it.notes) }

    /** True after an update until [markSeen]. The first version on a phone is no update. */
    suspend fun isJustUpdated(): Boolean {
        val stored = phoneState.entries(NAMESPACE).first().getOrNull() ?: return false
        val seen = stored[SEEN]?.toLongOrNull()
        if (seen == null) markSeen()
        return seen != null && seen < version.build
    }

    suspend fun markSeen() {
        phoneState.write(NAMESPACE, mapOf(SEEN to version.build.toString()))
    }

    private companion object {
        const val NAMESPACE = "settings.version"
        const val SEEN = "seen"
    }
}
