package com.vibeskoding.familiar.core.update

/** Where a release is offered (DEC-38, DEC-66). [key] is the word in the manifest. */
public enum class ReleaseChannel(public val key: String) {
    /** Releases for everyone. */
    Stable("stable"),

    /** Releases for acceptance demos; only while "Receive pre-releases" is on. */
    Pre("pre"),

    /** The separate beta package. */
    Beta("beta"),
}

/** The file of a release and what it must turn out to be after the download. */
public data class ReleaseFile(
    val url: String,
    val sizeBytes: Long,
    /** SHA-256 of the file, 64 lower-case hex digits. */
    val sha256: String,
    /** SHA-256 of the signer's certificate, 64 lower-case hex digits. */
    val signerSha256: String,
    val packageName: String,
)

/** A version known to be bad. The warning of a [security] entry cannot be dismissed (US-077.1). */
public data class BlockedVersion(val versionCode: Long, val security: Boolean)

/** A signed statement about one release and about older versions (`02-architecture.md` section 10.2). */
public data class UpdateManifest(
    val channel: ReleaseChannel,
    val versionCode: Long,
    val versionName: String,
    val minSdk: Int,
    val file: ReleaseFile,
    val issuedAtMillis: Long,
    val validUntilMillis: Long,
    /** No update is installed while this is set; the warning about a bad version still shows. */
    val halt: Boolean,
    val blocked: List<BlockedVersion>,
    val notesUrl: String,
    /** The text of "What's new"; empty when the release has none. */
    val notes: String,
)

/** Why a manifest is not used. Each one means: install nothing because of it. */
public sealed interface ManifestError {
    /** Longer than [MAX_MANIFEST_CHARS]. */
    public data object TooLarge : ManifestError

    /** Not our format, for example the page of a captive portal; [field] names the first bad field of a signed one. */
    public data class Malformed(val field: String? = null) : ManifestError

    /** No key of this app signed it. */
    public data object BadSignature : ManifestError
}

/**
 * The longest manifest that is read, 64 KiB. A technical safeguard: the address answers before anything is verified,
 * so any web page could stand there.
 */
public const val MAX_MANIFEST_CHARS: Int = 65_536
