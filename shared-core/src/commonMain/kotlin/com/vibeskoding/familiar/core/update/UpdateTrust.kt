package com.vibeskoding.familiar.core.update

/** Checks an Ed25519 signature of a message with a raw 32-byte public key. False for anything it cannot read. */
public fun interface SignatureCheck {
    public fun isValid(publicKey: ByteArray, message: ByteArray, signature: ByteArray): Boolean
}

/**
 * What is compiled into the app and decides alone whom it trusts. A manifest can never add to it.
 *
 * @property packageName the running app; a release of any other package is refused.
 * @property manifestKeys raw Ed25519 public keys: the current one, and the next one for a rotation.
 * @property signerPins SHA-256 of the certificates that may sign an update, 64 lower-case hex digits each.
 * @property filePrefixes the addresses a release may be downloaded from; each one ends inside a path, not a host name.
 */
public class UpdateTrust(
    public val packageName: String,
    public val manifestKeys: List<ByteArray>,
    public val signerPins: Set<String>,
    public val filePrefixes: List<String>,
)
