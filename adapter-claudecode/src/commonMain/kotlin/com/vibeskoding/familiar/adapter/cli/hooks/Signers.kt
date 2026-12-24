package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.signing.P256PublicKey
import com.vibeskoding.familiar.core.signing.Sha256
import com.vibeskoding.familiar.host.approval.InstallError
import com.vibeskoding.familiar.host.approval.PairedPhone
import com.vibeskoding.familiar.host.security.AnswerKey
import com.vibeskoding.familiar.host.security.ApprovalKeys
import kotlin.io.encoding.Base64

/** The name under which every phone signs; `ssh-keygen` looks it up in the signers file. */
private const val PRINCIPAL = "familiar-phone"
private const val LEAST_FIELDS = 5

/** The two answer keys of this phone. */
internal class PhoneSigner(val approve: P256PublicKey, val deny: P256PublicKey, private val name: String) {
    /** Its two lines of the signers file. */
    val lines: List<String>
        get() = listOf(line(AnswerKey.Approve, approve), line(AnswerKey.Deny, deny))

    private fun line(key: AnswerKey, public: P256PublicKey): String {
        val comment = name.filter { it in ' '..'~' }.trim().ifEmpty { "phone" }
        return "$PRINCIPAL namespaces=\"${key.namespace}\" ${public.keyFileFields()} $comment"
    }
}

/** The public halves of this phone's answer keys under its [name]. */
internal suspend fun ApprovalKeys.phoneSigner(name: String): Outcome<PhoneSigner, InstallError> =
    publicKey(AnswerKey.Approve)
        .flatMap { approve -> publicKey(AnswerKey.Deny).map { PhoneSigner(approve, it, name) } }
        .mapError(InstallError::Key)

/** The lines of `allowed_signers`: every key that the hook accepts an answer from. */
internal data class SignerFile(val lines: List<String>) {
    val text: String get() = lines.joinToString("") { "$it\n" }

    /** The keys that can allow something. A deny line gives nobody more than a refusal, so it needs no question. */
    fun phones(sha256: Sha256): List<PairedPhone> =
        lines.filterNot { it.startsWith(DENY_START) }.map { phoneOf(it, sha256) }

    /** Without every line that can allow something and whose key is not in [fingerprints]. */
    fun keeping(fingerprints: Set<String>, sha256: Sha256): SignerFile =
        SignerFile(lines.filter { it.startsWith(DENY_START) || phoneOf(it, sha256).fingerprint in fingerprints })

    companion object {
        private val DENY_START = "$PRINCIPAL namespaces=\"${AnswerKey.Deny.namespace}\" "

        fun parse(text: String): SignerFile = SignerFile(text.lines().filter(String::isNotBlank))

        /** Any line that is not understood is shown as it is: it may still be a key that the hook accepts. */
        private fun phoneOf(line: String, sha256: Sha256): PairedPhone {
            val fields = line.split(' ', limit = LEAST_FIELDS)
            val blob = fields.getOrNull(LEAST_FIELDS - 2)?.let(::decoded)
            return if (blob == null || !line.startsWith("$PRINCIPAL namespaces=")) {
                PairedPhone(name = "", fingerprint = line)
            } else {
                val digest = Base64.encode(sha256.digest(blob)).trimEnd('=')
                PairedPhone(fields.getOrNull(LEAST_FIELDS - 1).orEmpty(), "SHA256:$digest")
            }
        }

        private fun decoded(text: String): ByteArray? = try {
            Base64.decode(text)
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
