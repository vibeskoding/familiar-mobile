package com.vibeskoding.familiar.core.update

import com.vibeskoding.familiar.core.digest.DigestJson
import com.vibeskoding.familiar.core.digest.DigestJsonReader
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import kotlin.io.encoding.Base64

/** The first bytes of every signed message, so a signature made for something else never fits a manifest. */
internal const val MANIFEST_CONTEXT: String = "familiar-update-v1\n"

private const val PAYLOAD = "payload"
private const val SIGNATURE = "signature"

/**
 * Turns the text of `update.json` into a manifest, and only when a key of [trust] signed it.
 *
 * The file is an envelope `{"payload": "<base64>", "signature": "<base64>"}`. The signature covers
 * [MANIFEST_CONTEXT] and then the payload bytes exactly as they are, so nothing inside the payload is read before the
 * signature holds and no canonical form is needed. O(n) time and space for n characters.
 */
public class ManifestReader(
    private val trust: UpdateTrust,
    private val signatures: SignatureCheck,
    /** The processor types of this phone, the best first, as Android names them. */
    private val processors: List<String>,
) {
    /** The verified manifest of [text], or why it is refused. */
    public fun read(text: String): Outcome<UpdateManifest, ManifestError> = when {
        text.length > MAX_MANIFEST_CHARS -> Outcome.Failure(ManifestError.TooLarge)
        else -> payload(text).flatMap(::manifest)
    }

    private fun payload(text: String): Outcome<ByteArray, ManifestError> {
        val envelope = DigestJsonReader.read(text) as? DigestJson.Obj
        val payload = envelope?.bytes(PAYLOAD)
        val signature = envelope?.bytes(SIGNATURE)
        return when {
            payload == null || signature == null -> Outcome.Failure(ManifestError.Malformed())
            signedByUs(payload, signature) -> Outcome.Success(payload)
            else -> Outcome.Failure(ManifestError.BadSignature)
        }
    }

    private fun signedByUs(payload: ByteArray, signature: ByteArray): Boolean {
        val message = MANIFEST_CONTEXT.encodeToByteArray() + payload
        return trust.manifestKeys.any { signatures.isValid(it, message, signature) }
    }

    private fun manifest(payload: ByteArray): Outcome<UpdateManifest, ManifestError> =
        when (val fields = DigestJsonReader.read(payload.decodeToString())) {
            is DigestJson.Obj -> ManifestFields(processors).read(fields)

            null,
            DigestJson.Null,
            is DigestJson.Bool,
            is DigestJson.Num,
            is DigestJson.Text,
            is DigestJson.Arr,
            -> Outcome.Failure(ManifestError.Malformed())
        }

    private fun DigestJson.Obj.bytes(name: String): ByteArray? =
        (members[name] as? DigestJson.Text)?.let { decoded(it.value) }

    /** Null for anything that is not Base64; the text is not verified yet. */
    // reason: the exception only means "not Base64"; the caller gets null and there is no cause to keep
    @Suppress("SwallowedException")
    private fun decoded(text: String): ByteArray? = try {
        Base64.decode(text)
    } catch (_: IllegalArgumentException) {
        null
    }
}
