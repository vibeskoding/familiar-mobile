package com.vibeskoding.familiar.app.adapter.about

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.vibeskoding.familiar.app.presentation.about.AppVersion

/** Pages outside the app: the browser and the phone's own settings. */
internal class PhonePages(private val context: Context) {
    /** Opens [address] in the browser; false when the phone has none. */
    fun browse(address: String): Boolean = open(Intent(Intent.ACTION_VIEW, Uri.parse(address)))

    /** The phone's page with the alert types of this app; false when the phone has none. */
    fun alertTypes(): Boolean = open(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
    )

    fun version(): AppVersion {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return AppVersion(info.versionName.orEmpty(), info.longVersionCode)
    }

    /** Opens the page of [intent] over the app; false when the phone has none. */
    fun open(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
