package com.vibeskoding.familiar.host.update

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.update.UpdateFailure
import com.vibeskoding.familiar.core.update.UpdateManifest

/** What an address answered when it was asked for a manifest. */
public sealed interface ManifestAnswer {
    /** The same text as the one with the tag that was sent. */
    public data object NotModified : ManifestAnswer

    /** Unverified text; [etag] is null when the server sends none. */
    public data class Body(val text: String, val etag: String?) : ManifestAnswer

    /** No answer, an error or a text that is too long. The next check tries again. */
    public data object Unavailable : ManifestAnswer
}

/** Reads a manifest over the network. The request says nothing about the phone but the version of the app. */
public fun interface ManifestSource {
    /** Asks [url], with the [etag] of the text that is already here. */
    public suspend fun fetch(url: String, etag: String?): ManifestAnswer
}

/** The file of an update on the phone. */
public interface ReleaseFiles {
    /**
     * Brings the file of [manifest] onto the phone and succeeds only when its size, hash, package, version and signer
     * are the ones of the manifest. It goes on after a part that is already here. [onReceived] gets the bytes so far.
     */
    public suspend fun download(manifest: UpdateManifest, onReceived: (Long) -> Unit): Outcome<Unit, UpdateFailure>

    /** Deletes every file of an update. */
    public suspend fun clear()
}

/** Hands a verified file to Android. */
public fun interface ReleaseInstaller {
    /** Returns only when the install did not happen: a successful one ends this process. */
    public suspend fun install(manifest: UpdateManifest): UpdateFailure
}

/** The network the phone uses right now. */
public fun interface UpdateNetwork {
    public suspend fun isUnmetered(): Boolean
}
