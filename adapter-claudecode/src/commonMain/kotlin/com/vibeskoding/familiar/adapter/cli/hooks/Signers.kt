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

/** The name under which every phone signs; `ssh-keygen` looks it up in the signers file. */
private const val PRINCIPAL = "familiar-phone"

/**
 * One line of `allowed_signers` in the only form that the app writes. `ssh-keygen` accepts many other forms (options in
 * quotes, patterns, certificate authorities), so a line that is not exactly this text is never taken for a phone: the
 * app and `ssh-keygen` could read two different keys from it.
 */
internal data class SignerLine(val key: AnswerKey, val public: P256PublicKey, val name: String) {
    val text: String get() = "${startOf(key)}${public.keyFileFields()} $name"

    companion object {
        private val PRINTABLE = ' '..'~'

        /** Key type, key and name. */
        private const val FIELDS = 3

        private fun startOf(key: AnswerKey) = "$PRINCIPAL namespaces=\"${key.namespace}\" "

        fun of(key: AnswerKey, public: P256PublicKey, name: String): SignerLine =
            SignerLine(key, public, name.filter { it in PRINTABLE }.trim().ifEmpty { "phone" })

        /** The line in [text], or null unless writing it again gives exactly the same text. */
        fun parse(text: String): SignerLine? {
            val key = AnswerKey.entries.find { text.startsWith(startOf(it)) } ?: return null
            val fields = text.removePrefix(startOf(key)).split(' ', limit = FIELDS)
            val public = fields.takeIf { it.size == FIELDS }?.let { P256PublicKey.ofKeyFile(it[0], it[1]) }
            return public?.let { of(key, it, fields.last()) }?.takeIf { it.text == text }
        }
    }
}

/** The two answer keys of this phone. */
internal class PhoneSigner(val approve: P256PublicKey, val deny: P256PublicKey, private val name: String) {
    /** Its two lines of the signers file. */
    val lines: List<String>
        get() = listOf(
            SignerLine.of(AnswerKey.Approve, approve, name).text,
            SignerLine.of(AnswerKey.Deny, deny, name).text,
        )
}

/** The public halves of this phone's answer keys under its [name]. */
internal suspend fun ApprovalKeys.phoneSigner(name: String): Outcome<PhoneSigner, InstallError> =
    publicKey(AnswerKey.Approve)
        .flatMap { approve -> publicKey(AnswerKey.Deny).map { PhoneSigner(approve, it, name) } }
        .mapError(InstallError::Key)

/** The lines of `allowed_signers`: every key that the hook accepts an answer from. */
internal data class SignerFile(val lines: List<String>) {
    val text: String get() = lines.joinToString("") { "$it\n" }

    /** True when the computer accepts both keys of [signer], under any name. */
    fun has(signer: PhoneSigner): Boolean {
        val known = lines.mapNotNull(SignerLine::parse).map { it.key to it.public.keyFileFields() }
        val own = listOf(AnswerKey.Approve to signer.approve, AnswerKey.Deny to signer.deny)
        return own.all { (key, public) -> key to public.keyFileFields() in known }
    }

    /**
     * Who the lines let in. A plain deny line gives nobody more than a refusal, so it needs no question. A line that is
     * not in the app's own form stands for itself, whole: it may be a key that the hook accepts, but nobody can say
     * whose, and it can only be removed.
     */
    fun phones(sha256: Sha256): List<PairedPhone> = lines.mapNotNull { line ->
        val known = SignerLine.parse(line)
        when (known?.key) {
            null -> PairedPhone(name = "", fingerprint = line)
            AnswerKey.Approve -> PairedPhone(known.name, known.public.fingerprint(sha256))
            AnswerKey.Deny -> null
        }
    }

    /** The lines without those whose key, as written in a signers line, is one of [publicKeys]. */
    fun without(publicKeys: Set<String>): SignerFile =
        SignerFile(lines.filterNot { SignerLine.parse(it)?.public?.keyFileFields() in publicKeys })

    /**
     * Only the lines that may stay: approve keys that the person confirmed by one of [fingerprints], and deny keys.
     * A line in another form never stays, whatever was confirmed.
     */
    fun keeping(fingerprints: Set<String>, sha256: Sha256): SignerFile = SignerFile(
        lines.mapNotNull(SignerLine::parse)
            .filter { it.key == AnswerKey.Deny || it.public.fingerprint(sha256) in fingerprints }
            .map(SignerLine::text),
    )

    companion object {
        fun parse(text: String): SignerFile = SignerFile(text.split('\n').filter { it.isNotEmpty() })
    }
}
