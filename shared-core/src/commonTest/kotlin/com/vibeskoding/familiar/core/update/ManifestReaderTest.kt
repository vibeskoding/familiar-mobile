package com.vibeskoding.familiar.core.update

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ManifestReaderTest {
    private val reader = ManifestReader(testTrust, testSignatures, listOf("arm64-v8a", "armeabi-v7a"))

    private fun errorOf(text: String): ManifestError? = reader.read(text).errorOrNull()

    /** The field that a correctly signed [payload] is refused for. */
    private fun badField(payload: String): String? = (errorOf(envelope(payload)) as? ManifestError.Malformed)?.field

    @Test
    fun aSignedManifestIsRead() {
        assertEquals(Outcome.Success(manifest()), reader.read(envelope(payload())))
    }

    @Test
    fun theNextKeyIsAcceptedAndAnyOtherIsNot() {
        assertIs<Outcome.Success<UpdateManifest>>(reader.read(envelope(payload(), NEXT_KEY)))
        assertEquals(ManifestError.BadSignature, errorOf(envelope(payload(), byteArrayOf(3, 3))))
    }

    @Test
    fun aChangedByteBreaksTheSignature() {
        val signature = CURRENT_KEY + MANIFEST_CONTEXT.encodeToByteArray() + payload().encodeToByteArray()
        val changed = payload("versionCode" to "12").encodeToByteArray()
        assertEquals(ManifestError.BadSignature, errorOf(envelope(changed, signature)))
    }

    @Test
    fun aSignatureMadeForAnotherPurposeIsRefused() {
        val bytes = payload().encodeToByteArray()
        assertEquals(ManifestError.BadSignature, errorOf(envelope(bytes, CURRENT_KEY + bytes)))
    }

    @Test
    fun aBadFieldIsNotReadBeforeTheSignature() {
        assertEquals(ManifestError.BadSignature, errorOf(envelope(payload("schema" to "9"), byteArrayOf(3))))
    }

    @Test
    fun textThatIsNotAnEnvelopeIsRefused() {
        val captivePortal = "<html><body>Sign in to the network</body></html>"
        val notText = """{"payload":1,"signature":"AA=="}"""
        val notBase64 = """{"payload":"?","signature":"AA=="}"""
        listOf("", "null", "[]", captivePortal, payload(), """{"payload":"AA=="}""", notText, notBase64).forEach {
            assertEquals(ManifestError.Malformed(), errorOf(it), it)
        }
    }

    @Test
    fun aSignedPayloadMustBeAnObject() {
        listOf("", "[]", "1", "\"a\"", "true", "null").forEach {
            assertEquals(ManifestError.Malformed(), errorOf(envelope(it)), it)
        }
    }

    @Test
    fun theLongestTextIsReadAndOneCharacterMoreIsNot() {
        val text = envelope(payload())
        assertIs<Outcome.Success<UpdateManifest>>(reader.read(text.padEnd(MAX_MANIFEST_CHARS)))
        assertEquals(ManifestError.TooLarge, errorOf(text.padEnd(MAX_MANIFEST_CHARS + 1)))
    }

    @Test
    fun everyRequiredFieldIsNamedWhenItIsMissing() {
        val about = listOf("schema", "channel", "issuedAt", "validUntil", "notesUrl")
        (about + listOf("versionCode", "versionName", "minSdk", "apks"))
            .forEach { assertEquals(it, badField(payload(it to null))) }
        listOf("url", "size", "sha256", "signerCertSha256", "packageName")
            .forEach { assertEquals(it, badField(withApk(it to null))) }
    }

    private fun withApk(change: Pair<String, String?>) = payload("apks" to files("arm64-v8a" to apk(change)))

    @Test
    fun thePhoneTakesTheFileOfItsBestProcessorType() {
        fun taken(vararg names: String): String? {
            val named = names.map { it to apk("url" to "\"$RELEASES$it.apk\"") }.toTypedArray()
            val manifest = reader.read(envelope(payload("apks" to files(*named)))).getOrNull()
            return manifest?.file?.url?.removePrefix(RELEASES)
        }
        assertEquals("arm64-v8a.apk", taken("universal", "x86_64", "armeabi-v7a", "arm64-v8a"))
        assertEquals("armeabi-v7a.apk", taken("armeabi-v7a", "universal"))
        assertEquals("universal.apk", taken("x86_64", "universal"))
        assertEquals(null, taken("x86_64", "x86"))
        listOf("{}", "[]", "\"a\"", files("arm64-v8a" to "[]")).forEach {
            assertEquals("apks", badField(payload("apks" to it)), it)
        }
    }

    @Test
    fun valuesOfTheWrongShapeAreRefused() {
        assertEquals("schema", badField(payload("schema" to "2")))
        assertEquals("channel", badField(payload("channel" to "\"Stable\"")))
        listOf("0", "-1", "1.5", "\"11\"", "1e300").forEach {
            assertEquals("versionCode", badField(payload("versionCode" to it)), it)
        }
        listOf("\"${FILE_HASH.uppercase()}\"", "\"${FILE_HASH.drop(1)}\"", "\"${FILE_HASH}0\"").forEach {
            assertEquals("sha256", badField(withApk("sha256" to it)), it)
        }
        listOf("\"javascript:alert(1)\"", "\"https://a b\"", "\"\"").forEach {
            assertEquals("notesUrl", badField(payload("notesUrl" to it)), it)
        }
        assertEquals("size", badField(withApk("size" to "0")))
        assertEquals("halt", badField(payload("halt" to "\"true\"")))
    }

    @Test
    fun aManifestIsCurrentForAtMostNinetyDays() {
        val limit = ISSUED_SECONDS + 90 * DAY_SECONDS
        assertEquals(null, badField(payload("validUntil" to "$limit")))
        assertEquals("validUntil", badField(payload("validUntil" to "${limit + 1}")))
        assertEquals("validUntil", badField(payload("validUntil" to "$ISSUED_SECONDS")))
    }

    @Test
    fun blockedVersionsAreReadAndAMalformedListIsRefused() {
        val listed = reader.read(
            envelope(payload("blocked" to """[{"versionCode":9},{"versionCode":10,"security":true}]""")),
        )
        assertEquals(listOf(BlockedVersion(9, false), BlockedVersion(10, true)), listed.getOrNull()?.blocked)
        assertEquals("blocked", badField(payload("blocked" to "{}")))
        assertEquals("blocked", badField(payload("blocked" to "[10]")))
        assertEquals("versionCode", badField(payload("blocked" to """[{"security":true}]""")))
    }

    @Test
    fun notesAreKeptAsWritten() {
        val read = reader.read(envelope(payload("notes" to """"Perbaikan: \u05d0 \ud83d\ude80\nBaris dua"""")))
        assertEquals("Perbaikan: \u05d0 \ud83d\ude80\nBaris dua", read.getOrNull()?.notes)
    }
}
