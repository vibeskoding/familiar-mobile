package com.vibeskoding.familiar.core.update

import kotlin.io.encoding.Base64

internal const val PACKAGE = "com.vibeskoding.familiar"
internal const val RELEASES = "https://github.com/vibeskoding/familiar-mobile/releases/"
internal const val ISSUED_SECONDS = 1_800_000_000L
internal const val DAY_SECONDS = 86_400L
internal const val NOW_MILLIS = (ISSUED_SECONDS + DAY_SECONDS) * 1_000

internal val FILE_HASH = "ab".repeat(32)
internal val SIGNER_PIN = "cd".repeat(32)
internal val CURRENT_KEY = byteArrayOf(1, 1)
internal val NEXT_KEY = byteArrayOf(2, 2)

/** Stands for Ed25519: only the key and the exact message together give the signature. */
internal val testSignatures = SignatureCheck { key, message, signature -> signature.contentEquals(key + message) }

internal val testTrust = UpdateTrust(PACKAGE, listOf(CURRENT_KEY, NEXT_KEY), setOf(SIGNER_PIN), listOf(RELEASES))

/** The fields of a valid payload as JSON source text; [changes] replaces or adds one, null removes it. */
internal fun payload(vararg changes: Pair<String, String?>): String = json(
    mapOf(
        "schema" to "1",
        "channel" to "\"stable\"",
        "versionCode" to "11",
        "versionName" to "\"1.1.0\"",
        "minSdk" to "33",
        "apks" to files("arm64-v8a" to apk()),
        "issuedAt" to "$ISSUED_SECONDS",
        "validUntil" to "${ISSUED_SECONDS + 90 * DAY_SECONDS}",
        "notesUrl" to "\"${RELEASES}tag/v1.1.0\"",
    ) + changes,
)

internal fun files(vararg files: Pair<String, String?>): String = json(mapOf(*files))

internal fun apk(vararg changes: Pair<String, String?>): String = json(
    mapOf(
        "url" to "\"${RELEASES}download/v1.1.0/familiar.apk\"",
        "size" to "15000000",
        "sha256" to "\"$FILE_HASH\"",
        "signerCertSha256" to "\"$SIGNER_PIN\"",
        "packageName" to "\"$PACKAGE\"",
    ) + changes,
)

private fun json(fields: Map<String, String?>): String =
    fields.filterValues { it != null }.entries.joinToString(",", "{", "}") { (name, value) -> "\"$name\":$value" }

/** The envelope of [payload], signed with [key]. */
internal fun envelope(payload: String, key: ByteArray = CURRENT_KEY): String {
    val bytes = payload.encodeToByteArray()
    return envelope(bytes, key + MANIFEST_CONTEXT.encodeToByteArray() + bytes)
}

internal fun envelope(payload: ByteArray, signature: ByteArray): String =
    """{"payload":"${Base64.encode(payload)}","signature":"${Base64.encode(signature)}"}"""

internal fun manifest(
    versionCode: Long = 11,
    channel: ReleaseChannel = ReleaseChannel.Stable,
    halt: Boolean = false,
    blocked: List<BlockedVersion> = emptyList(),
): UpdateManifest = UpdateManifest(
    channel = channel,
    versionCode = versionCode,
    versionName = "1.1.0",
    minSdk = 33,
    file = ReleaseFile("${RELEASES}download/v1.1.0/familiar.apk", 15_000_000, FILE_HASH, SIGNER_PIN, PACKAGE),
    issuedAtMillis = ISSUED_SECONDS * 1_000,
    validUntilMillis = (ISSUED_SECONDS + 90 * DAY_SECONDS) * 1_000,
    halt = halt,
    blocked = blocked,
    notesUrl = "${RELEASES}tag/v1.1.0",
    notes = "",
)
