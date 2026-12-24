package com.vibeskoding.familiar.host.security

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.signing.P256PublicKey

/** The two keys that answer a request (architecture section 5.4). */
public enum class AnswerKey {
    /** Signs everything that lets something happen or carries text. Every use needs the person. */
    Approve,

    /** Signs a plain denial and nothing else, without a check, so refusing always works. */
    Deny,
}

/** How the person was confirmed for a signature. */
public enum class PersonProof { Biometric, ScreenLock, None }

/** A DER signature and how the person was confirmed for it. */
public class KeySignature(public val der: ByteArray, public val proof: PersonProof)

/** Why there is no signature or no key. */
public sealed interface KeyError {
    /** The person was not confirmed; nothing was signed. */
    public data class NotConfirmed(val cause: PersonCheckError) : KeyError

    /** The key is gone or no longer valid, for example after the fingerprints changed: pair the approvals again. */
    public data object Unusable : KeyError
}

/** This phone's answer keys. The private halves never leave the key store of the system. */
public interface ApprovalKeys {
    /** The public half of [key], which is made on first use. */
    public suspend fun publicKey(key: AnswerKey): Outcome<P256PublicKey, KeyError>

    /**
     * Signs [data] with ECDSA and SHA-256. For [AnswerKey.Approve] the system asks for the person each time and shows
     * [reason]; no earlier unlock counts.
     */
    public suspend fun sign(key: AnswerKey, data: ByteArray, reason: String): Outcome<KeySignature, KeyError>

    /** Replaces the key [AnswerKey.Approve] by a new one; the old one can never sign again. */
    public suspend fun renewApproveKey(): Outcome<P256PublicKey, KeyError>
}
