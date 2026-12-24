package com.vibeskoding.familiar.app.adapter.ssh

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.host.transport.PhoneKeyError
import com.vibeskoding.familiar.host.transport.PhoneKeys
import com.vibeskoding.familiar.host.transport.PhonePublicKey
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import net.schmizz.sshj.common.Buffer
import net.schmizz.sshj.common.KeyType
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.ProviderException
import java.security.spec.ECGenParameterSpec
import java.time.LocalDate
import java.time.ZoneId

/**
 * This phone's SSH key in the Android Keystore (SR-01): made on the phone, in its secure hardware, and never readable;
 * the private half that leaves this class is only a handle. It needs no unlock, so a reconnect works while the phone is
 * locked. The type is ECDSA P-256, the documented alternative to Ed25519 for the Keystore (architecture section 8).
 */
internal class KeystoreIdentity(private val io: CoroutineDispatcher, private val device: () -> String) :
    DeviceIdentity,
    PhoneKeys {
    private val creation = Mutex()

    override suspend fun keyPair(): Outcome<KeyPair, PhoneKeyError> = withKeyStore(::pairIn)

    override suspend fun publicKey(): Outcome<PhonePublicKey, PhoneKeyError> = withKeyStore { store ->
        val public = pairIn(store).public
        val created = store.getCreationDate(ALIAS).toInstant().atZone(ZoneId.systemDefault()).toLocalDate()
        lineOf(public, created)
    }.map(::PhonePublicKey)

    private fun lineOf(public: java.security.PublicKey, created: LocalDate): String = authorizedKeysLine(
        keyType = KeyType.fromKey(public).toString(),
        blob = Buffer.PlainBuffer().putPublicKey(public).compactData,
        device = device(),
        created = created,
    )

    /** The Keystore reports failures as [GeneralSecurityException], [ProviderException] or [IOException]. */
    private suspend fun <T> withKeyStore(read: (KeyStore) -> T): Outcome<T, PhoneKeyError> = withContext(io) {
        creation.withLock {
            try {
                SshCrypto.installProvider()
                Outcome.Success(read(KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }))
            } catch (refused: GeneralSecurityException) {
                refusal(refused)
            } catch (refused: ProviderException) {
                refusal(refused)
            } catch (refused: IOException) {
                refusal(refused)
            }
        }
    }

    /** Only the kind of failure: a message of the key store may name internals. */
    private fun refusal(cause: Exception): Outcome.Failure<PhoneKeyError> =
        Outcome.Failure(PhoneKeyError.KeyStoreFailed(cause.javaClass.simpleName))

    private fun pairIn(store: KeyStore): KeyPair {
        val private = store.getKey(ALIAS, null) as? PrivateKey
        val certificate = store.getCertificate(ALIAS)
        return if (private == null || certificate == null) generate() else KeyPair(certificate.publicKey, private)
    }

    private fun generate(): KeyPair {
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN)
            .setAlgorithmParameterSpec(ECGenParameterSpec(CURVE))
            .setDigests(KeyProperties.DIGEST_SHA256)
            .build()
        return KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, ANDROID_KEYSTORE)
            .apply { initialize(spec) }
            .generateKeyPair()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "familiar.ssh"
        const val CURVE = "secp256r1"
    }
}
