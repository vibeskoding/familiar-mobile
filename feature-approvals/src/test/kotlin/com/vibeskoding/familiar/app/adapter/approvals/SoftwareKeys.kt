package com.vibeskoding.familiar.app.adapter.approvals

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.signing.P256PublicKey
import com.vibeskoding.familiar.host.security.AnswerKey
import com.vibeskoding.familiar.host.security.ApprovalKeys
import com.vibeskoding.familiar.host.security.KeyError
import com.vibeskoding.familiar.host.security.KeySignature
import com.vibeskoding.familiar.host.security.PersonProof
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec

/** Answer keys without a key store, for tests. [refusal] makes the approve key fail, as when nobody confirms. */
internal class SoftwareKeys(var refusal: KeyError? = null) : ApprovalKeys {
    private val pairs = AnswerKey.entries.associateWith { newPair() }.toMutableMap()

    /** Every key that signed, in order. */
    val used = mutableListOf<AnswerKey>()

    private fun newPair(): KeyPair = KeyPairGenerator.getInstance("EC")
        .apply { initialize(ECGenParameterSpec("secp256r1")) }
        .generateKeyPair()

    fun public(key: AnswerKey): P256PublicKey = checkNotNull(p256Of(pairs.getValue(key).public))

    override suspend fun publicKey(key: AnswerKey): Outcome<P256PublicKey, KeyError> = Outcome.Success(public(key))

    override suspend fun sign(key: AnswerKey, data: ByteArray, reason: String): Outcome<KeySignature, KeyError> {
        val failure = refusal.takeIf { key == AnswerKey.Approve }
        if (failure != null) return Outcome.Failure(failure)
        used += key
        val signer = Signature.getInstance("SHA256withECDSA").apply { initSign(pairs.getValue(key).private) }
        signer.update(data)
        val proof = if (key == AnswerKey.Approve) PersonProof.Biometric else PersonProof.None
        return Outcome.Success(KeySignature(signer.sign(), proof))
    }

    override suspend fun renewApproveKey(): Outcome<P256PublicKey, KeyError> {
        pairs[AnswerKey.Approve] = newPair()
        return publicKey(AnswerKey.Approve)
    }
}
