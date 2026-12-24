package com.vibeskoding.familiar.host.update

import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.update.ManifestReader
import com.vibeskoding.familiar.core.update.ReleaseChannel
import com.vibeskoding.familiar.core.update.UpdateManifest
import com.vibeskoding.familiar.host.data.PhoneState
import kotlinx.coroutines.flow.first

/** The [PhoneState] namespace of the updater. */
internal const val UPDATE_NAMESPACE: String = "updates"

/**
 * Finds the manifest of a channel: asks the addresses of [urls] in order and takes the first text that verifies.
 *
 * It keeps the last verified text, because a server may answer "not modified", and the newest date of every channel,
 * so that an old manifest is recognised when it is played back. The kept text is verified again every time.
 */
public class ManifestLookup(
    private val urls: Map<ReleaseChannel, List<String>>,
    private val source: ManifestSource,
    private val reader: ManifestReader,
    private val phoneState: PhoneState,
) {
    private class Keys(channel: ReleaseChannel) {
        val text = channel.key + ".text"
        val etag = channel.key + ".etag"
        val url = channel.key + ".url"
        val newest = channel.key + ".newest"
    }

    /** The verified manifest of [channel], or null when no address gives one. */
    public suspend fun fetch(channel: ReleaseChannel): UpdateManifest? {
        val kept = keptValues()
        return urls[channel].orEmpty().firstNotNullOfOrNull { url -> ask(url, channel, kept) }
    }

    /** The last verified manifest of [channel], without a request. */
    public suspend fun kept(channel: ReleaseChannel): UpdateManifest? =
        keptValues()[Keys(channel).text]?.let(::verified)

    /** The newest date seen so far for each channel. */
    public suspend fun newestIssued(): Map<ReleaseChannel, Long> {
        val kept = keptValues()
        return ReleaseChannel.entries.mapNotNull { channel ->
            kept[Keys(channel).newest]?.toLongOrNull()?.let { channel to it }
        }.toMap()
    }

    private suspend fun ask(url: String, channel: ReleaseChannel, kept: Map<String, String>): UpdateManifest? {
        val keys = Keys(channel)
        val text = kept[keys.text]
        val etag = kept[keys.etag].takeIf { text != null && kept[keys.url] == url }
        return when (val answer = source.fetch(url, etag)) {
            ManifestAnswer.Unavailable -> null
            ManifestAnswer.NotModified -> text?.let(::verified)
            is ManifestAnswer.Body -> verified(answer.text)?.also { keep(it, channel, url, answer) }
        }
    }

    private suspend fun keep(
        manifest: UpdateManifest,
        channel: ReleaseChannel,
        url: String,
        body: ManifestAnswer.Body,
    ) {
        val newest = newestIssued()[channel] ?: Long.MIN_VALUE
        if (manifest.channel != channel || manifest.issuedAtMillis < newest) return
        val keys = Keys(channel)
        phoneState.write(
            UPDATE_NAMESPACE,
            mapOf(
                keys.text to body.text,
                keys.etag to body.etag,
                keys.url to url,
                keys.newest to manifest.issuedAtMillis.toString(),
            ),
        )
    }

    private fun verified(text: String): UpdateManifest? = reader.read(text).getOrNull()

    private suspend fun keptValues(): Map<String, String> =
        phoneState.entries(UPDATE_NAMESPACE).first().getOrNull().orEmpty()
}
