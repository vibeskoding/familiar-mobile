package com.vibeskoding.familiar.app.journey

import org.bouncycastle.jce.provider.BouncyCastleProvider
import java.io.InputStream
import java.io.OutputStream
import java.security.Key
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyPairGeneratorSpi
import java.security.KeyStoreSpi
import java.security.Provider
import java.security.SecureRandom
import java.security.Security
import java.security.cert.Certificate
import java.security.spec.AlgorithmParameterSpec
import java.security.spec.ECGenParameterSpec
import java.util.Collections
import java.util.Date
import java.util.Enumeration

private const val NAME = "AndroidKeyStore"

/** Stands in for the Android Keystore, which a JVM does not have: one key in memory, made at its first use. */
internal object SoftwareKeyStore {
    val pair: KeyPair by lazy {
        KeyPairGenerator.getInstance("EC", BouncyCastleProvider()).apply {
            initialize(ECGenParameterSpec("secp256r1"))
        }.generateKeyPair()
    }

    fun install() {
        if (Security.getProvider(NAME) == null) Security.addProvider(SoftwareProvider())
    }
}

@Suppress("DEPRECATION") // reason: the constructor the Android library offers
private class SoftwareProvider : Provider(NAME, 1.0, "a key store for tests") {
    init {
        put("KeyStore.$NAME", EmptyStore::class.java.name)
        put("KeyPairGenerator.EC", OnePair::class.java.name)
    }
}

/** Gives the one key pair whenever a new one is asked for. */
internal class OnePair : KeyPairGeneratorSpi() {
    override fun initialize(size: Int, random: SecureRandom?) = Unit

    override fun initialize(params: AlgorithmParameterSpec?, random: SecureRandom?) = Unit

    override fun generateKeyPair(): KeyPair = SoftwareKeyStore.pair
}

/** A key store that never has an entry, so the app generates its key; nothing else is asked of it. */
internal class EmptyStore : KeyStoreSpi() {
    override fun engineLoad(stream: InputStream?, password: CharArray?) = Unit

    override fun engineGetKey(alias: String?, password: CharArray?): Key? = null

    override fun engineGetCertificate(alias: String?): Certificate? = null

    override fun engineGetCertificateChain(alias: String?): Array<Certificate>? = null

    override fun engineGetCreationDate(alias: String?): Date? = null

    override fun engineAliases(): Enumeration<String> = Collections.emptyEnumeration()

    override fun engineContainsAlias(alias: String?): Boolean = false

    override fun engineSize(): Int = 0

    override fun engineIsKeyEntry(alias: String?): Boolean = false

    override fun engineIsCertificateEntry(alias: String?): Boolean = false

    override fun engineGetCertificateAlias(cert: Certificate?): String? = null

    override fun engineSetKeyEntry(alias: String?, key: Key?, password: CharArray?, chain: Array<out Certificate>?) =
        throw UnsupportedOperationException()

    override fun engineSetKeyEntry(alias: String?, key: ByteArray?, chain: Array<out Certificate>?) =
        throw UnsupportedOperationException()

    override fun engineSetCertificateEntry(alias: String?, cert: Certificate?) = throw UnsupportedOperationException()

    override fun engineDeleteEntry(alias: String?) = throw UnsupportedOperationException()

    override fun engineStore(stream: OutputStream?, password: CharArray?) = throw UnsupportedOperationException()
}
