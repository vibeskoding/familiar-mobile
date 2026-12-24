package com.vibeskoding.familiar.app.adapter.ssh

import net.schmizz.keepalive.KeepAliveProvider
import net.schmizz.sshj.Config
import net.schmizz.sshj.DefaultConfig
import net.schmizz.sshj.SecurityProfile
import net.schmizz.sshj.common.SecurityUtils
import org.bouncycastle.jce.provider.BouncyCastleProvider
import java.security.Security
import com.hierynomus.sshj.key.KeyAlgorithms as Algorithms

/**
 * The algorithms the app offers (SR-05, TE-17), all from the current default profile of the library and then narrowed:
 * no SHA-1, no CBC, no certificates. ChaCha20-Poly1305 is left out because it is the mode the Terrapin attack
 * (CVE-2023-48795) needs when a server lacks strict key exchange; every supported server has AES-GCM. Group exchange is
 * left out because the server would choose the group.
 */
internal object SshCrypto {
    private const val GROUP_EXCHANGE_PREFIX = "diffie-hellman-group-exchange"
    private val cipherFamilies = listOf("aes128-gcm", "aes256-gcm", "aes128-ctr", "aes192-ctr", "aes256-ctr")

    /**
     * Makes the full Bouncy Castle provider the one named "BC". Android ships a cut-down provider under that name,
     * without X25519 and Ed25519, and the SSH library looks providers up by name. It goes last in the list, so nothing
     * else in the process picks it by default. Safe to call again.
     */
    @Synchronized
    fun installProvider() {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) is BouncyCastleProvider) return
        Security.removeProvider(BouncyCastleProvider.PROVIDER_NAME)
        Security.addProvider(BouncyCastleProvider())
        SecurityUtils.setSecurityProvider(BouncyCastleProvider.PROVIDER_NAME)
    }

    /** The settings of one connection. */
    fun config(): Config = KeystoreOnlyConfig().apply {
        keyExchangeFactories = keyExchangeFactories.filterNot { it.name.startsWith(GROUP_EXCHANGE_PREFIX) }
        cipherFactories = cipherFactories.filter { cipher -> cipherFamilies.any { cipher.name.startsWith(it) } }
        keyAlgorithms = listOf(
            Algorithms.EdDSA25519(),
            HardwareKeyAlgorithm.Factory,
            Algorithms.ECDSASHANistp384(),
            Algorithms.ECDSASHANistp521(),
            Algorithms.RSASHA512(),
            Algorithms.RSASHA256(),
        )
        keepAliveProvider = KeepAliveProvider.KEEP_ALIVE
    }
}

/**
 * The default settings without the readers of private key files: this phone's key lives in the Keystore and no key is
 * ever imported (DEC-10). Without them the release build also drops their code, see `docs/decisions/dep-sshj.md`.
 */
private class KeystoreOnlyConfig : DefaultConfig(SecurityProfile.DEFAULT) {
    override fun initFileKeyProviderFactories() = Unit
}
