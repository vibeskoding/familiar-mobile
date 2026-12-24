package com.vibeskoding.familiar.app.adapter.approvals

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.signing.P256PublicKey
import com.vibeskoding.familiar.host.security.AnswerKey
import com.vibeskoding.familiar.host.security.ApprovalKeys
import com.vibeskoding.familiar.host.security.KeyError
import com.vibeskoding.familiar.host.security.KeySignature
import com.vibeskoding.familiar.host.security.PersonCheckError
import com.vibeskoding.familiar.host.security.PersonProof
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.security.GeneralSecurityException
import java.security.InvalidAlgorithmParameterException
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.ProviderException
import java.security.Signature
import java.security.spec.ECGenParameterSpec

/**
 * The two answer keys in the Android Keystore (TE-46): made on the phone and never readable. The system itself refuses
 * every use of the approve key without a fresh confirmation of the person, so no code path of the app can skip it. The
 * deny key needs none; the computer accepts it for a plain denial only (DEC-04).
 */
internal class KeystoreApprovalKeys(private val prompt: PersonPrompt, private val io: CoroutineDispatcher) :
    ApprovalKeys {
    private val creation = Mutex()

    override suspend fun publicKey(key: AnswerKey): Outcome<P256PublicKey, KeyError> = onKeyStore { store ->
        store.getCertificate(key.alias) ?: generate(key)
        publicOf(store, key)
    }

    override suspend fun renewApproveKey(): Outcome<P256PublicKey, KeyError> = onKeyStore { store ->
        store.deleteEntry(AnswerKey.Approve.alias)
        generate(AnswerKey.Approve)
        publicOf(store, AnswerKey.Approve)
    }

    override suspend fun sign(key: AnswerKey, data: ByteArray, reason: String): Outcome<KeySignature, KeyError> =
        onKeyStore { store -> Outcome.Success(signer(store, key)) }.flatMap { signer ->
            when (key) {
                AnswerKey.Deny -> finish(signer, data, PersonProof.None)

                AnswerKey.Approve -> prompt.confirm(reason, signer).mapError(KeyError::NotConfirmed).flatMap { person ->
                    // Only the signature that this very confirmation unlocked is used.
                    person.signature?.let { finish(it, data, person.proof) } ?: Outcome.Failure(KeyError.Unusable)
                }
            }
        }

    private suspend fun finish(
        signer: Signature,
        data: ByteArray,
        proof: PersonProof,
    ): Outcome<KeySignature, KeyError> = onKeyStore {
        signer.update(data)
        Outcome.Success(KeySignature(signer.sign(), proof))
    }

    /** A missing key throws like an invalid one: it is never made anew here, because the computer would not know it. */
    private fun signer(store: KeyStore, key: AnswerKey): Signature {
        val private = store.getKey(key.alias, null) as? PrivateKey ?: throw ProviderException("no key")
        return Signature.getInstance(ALGORITHM).apply { initSign(private) }
    }

    private fun publicOf(store: KeyStore, key: AnswerKey): Outcome<P256PublicKey, KeyError> =
        store.getCertificate(key.alias)?.publicKey?.let(::p256Of)
            ?.let { Outcome.Success(it) }
            ?: Outcome.Failure(KeyError.Unusable)

    private fun generate(key: AnswerKey) {
        val spec = KeyGenParameterSpec.Builder(key.alias, KeyProperties.PURPOSE_SIGN)
            .setAlgorithmParameterSpec(ECGenParameterSpec(CURVE))
            .setDigests(KeyProperties.DIGEST_SHA256)
        if (key == AnswerKey.Approve) {
            spec.setUserAuthenticationRequired(true)
                .setUserAuthenticationParameters(
                    EVERY_USE,
                    KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL,
                )
                .setInvalidatedByBiometricEnrollment(true)
        }
        KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, ANDROID_KEYSTORE)
            .apply { initialize(spec.build()) }
            .generateKeyPair()
    }

    /** The Keystore reports failures as exceptions; their messages stay here, because they may name internals. */
    private suspend fun <T> onKeyStore(use: (KeyStore) -> Outcome<T, KeyError>): Outcome<T, KeyError> =
        withContext(io) {
            creation.withLock {
                try {
                    use(KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) })
                } catch (_: InvalidAlgorithmParameterException) {
                    // The approve key can only be made on a phone with a screen lock.
                    Outcome.Failure(KeyError.NotConfirmed(PersonCheckError.NotSetUp))
                } catch (_: GeneralSecurityException) {
                    Outcome.Failure(KeyError.Unusable)
                } catch (_: ProviderException) {
                    Outcome.Failure(KeyError.Unusable)
                }
            }
        }

    private val AnswerKey.alias: String
        get() = when (this) {
            AnswerKey.Approve -> "familiar.approve"
            AnswerKey.Deny -> "familiar.deny"
        }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val ALGORITHM = "SHA256withECDSA"
        const val CURVE = "secp256r1"

        /** A validity of 0 s: every single use needs the person. */
        const val EVERY_USE = 0
    }
}
