package com.vibeskoding.familiar.app.adapter.update

import com.vibeskoding.familiar.core.update.ReleaseChannel
import com.vibeskoding.familiar.core.update.UpdateTrust

/**
 * Where this build looks for updates, and whom it trusts. Without a key and a signer there is nobody to trust, so such
 * a build never looks ([isOn]).
 */
internal class UpdateSource(val trust: UpdateTrust, val manifests: Map<ReleaseChannel, List<String>>) {
    val isOn: Boolean get() = trust.manifestKeys.isNotEmpty() && trust.signerPins.isNotEmpty()
}

private const val RELEASES = "https://github.com/vibeskoding/familiar-mobile/releases"

/** Raw Ed25519 keys of the manifest, 64 hex digits each: the current one and the next. Public; the owner adds them. */
private val manifestKeys: List<String> = emptyList()

/** SHA-256 of the certificates that sign the APK, 64 hex digits each. Public; the owner adds them (TE-152). */
private val signerPins: Set<String> = emptySet()

/** The updates of a published app. No setting, intent or file can change them (TE-162). */
internal fun publishedReleases(packageName: String): UpdateSource = UpdateSource(
    trust = UpdateTrust(
        packageName = packageName,
        manifestKeys = manifestKeys.map(String::hexToByteArray),
        signerPins = signerPins,
        filePrefixes = listOf("$RELEASES/download/"),
    ),
    manifests = mapOf(ReleaseChannel.Stable to listOf("$RELEASES/latest/download/update.json")),
)
