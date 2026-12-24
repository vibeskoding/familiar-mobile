package com.vibeskoding.familiar.app.adapter.approvals

import android.content.Context
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG
import android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.host.security.PersonCheck
import com.vibeskoding.familiar.host.security.PersonCheckError
import com.vibeskoding.familiar.host.security.PersonProof
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.security.Signature
import kotlin.coroutines.resume

/** The person was confirmed with [proof]. [signature] is the one that this confirmation unlocked, if one was given. */
internal class Confirmed(val signature: Signature?, val proof: PersonProof)

/**
 * The system's own prompt for a strong biometric or the screen lock (SEC-03). The app never sees the biometric. The
 * prompt ends when the caller is cancelled, for example because its screen went away.
 */
internal class PersonPrompt(private val context: Context, private val title: String) : PersonCheck {
    override suspend fun confirm(reason: String): Outcome<Unit, PersonCheckError> =
        confirm(reason, signature = null).map { }

    /** Asks for the person and unlocks [signature] for one use. */
    suspend fun confirm(reason: String, signature: Signature?): Outcome<Confirmed, PersonCheckError> =
        withContext(Dispatchers.Main.immediate) {
            suspendCancellableCoroutine { waiting ->
                val cancel = CancellationSignal()
                waiting.invokeOnCancellation { cancel.cancel() }
                val answer = Answer { if (waiting.isActive) waiting.resume(it) }
                val prompt = BiometricPrompt.Builder(context)
                    .setTitle(title)
                    .setDescription(reason)
                    .setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
                    .build()
                val executor = context.mainExecutor
                if (signature == null) {
                    prompt.authenticate(cancel, executor, answer)
                } else {
                    prompt.authenticate(BiometricPrompt.CryptoObject(signature), cancel, executor, answer)
                }
            }
        }

    /** A rejected finger is no end: the prompt stays open and the person can try again. */
    private class Answer(private val finish: (Outcome<Confirmed, PersonCheckError>) -> Unit) :
        BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            val byBiometric = result.authenticationType == BiometricPrompt.AUTHENTICATION_RESULT_TYPE_BIOMETRIC
            val proof = if (byBiometric) PersonProof.Biometric else PersonProof.ScreenLock
            finish(Outcome.Success(Confirmed(result.cryptoObject?.signature, proof)))
        }

        override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
            finish(Outcome.Failure(personCheckErrorOf(errorCode)))
        }
    }
}

/** Only the codes that need another step of the person are told apart; every other one means "not confirmed". */
internal fun personCheckErrorOf(code: Int): PersonCheckError = when (code) {
    BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT,
    BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT_PERMANENT,
    -> PersonCheckError.LockedOut

    BiometricPrompt.BIOMETRIC_ERROR_NO_DEVICE_CREDENTIAL,
    BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS,
    BiometricPrompt.BIOMETRIC_ERROR_HW_NOT_PRESENT,
    -> PersonCheckError.NotSetUp

    else -> PersonCheckError.Cancelled
}
