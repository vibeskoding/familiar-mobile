package com.vibeskoding.familiar.app.adapter.update

import android.content.Context
import com.vibeskoding.familiar.core.update.ReleaseChannel
import com.vibeskoding.familiar.core.update.UpdateTrust
import java.io.File

/** The computer that runs the emulator; the fake update server listens there. */
private const val FAKE_SERVER = "http://10.0.2.2:8099"

/** `publicKeyHex` of `fakehost/update/server.js`: a key anybody can derive, which no release build knows. */
private const val FAKE_SERVER_KEY = "fde3817fbba0e40bf7e7e00949240a66cf68456e077d5d708ec84b1d9566dd4c"

/** A debug build asks the fake update server, and trusts the certificate that signed the debug build itself. */
internal fun buildSource(context: Context): UpdateSource {
    val ownSigners = PackageApkInspector(context.packageManager).inspect(File(context.packageCodePath))?.signerSha256
    return UpdateSource(
        trust = UpdateTrust(
            packageName = context.packageName,
            manifestKeys = listOf(FAKE_SERVER_KEY.hexToByteArray()),
            signerPins = ownSigners.orEmpty(),
            filePrefixes = listOf("$FAKE_SERVER/releases/"),
        ),
        manifests = mapOf(
            ReleaseChannel.Stable to listOf("$FAKE_SERVER/update.json"),
            ReleaseChannel.Pre to listOf("$FAKE_SERVER/update-pre.json"),
        ),
    )
}
