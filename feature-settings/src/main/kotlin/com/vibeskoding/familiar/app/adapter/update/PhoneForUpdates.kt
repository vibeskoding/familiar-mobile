package com.vibeskoding.familiar.app.adapter.update

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.storage.StorageManager
import android.provider.Settings
import com.vibeskoding.familiar.host.update.UpdateNetwork
import java.io.File
import java.io.IOException

/** What the updater needs to know from the phone, and the page where the person allows installs. */
internal class PhoneForUpdates(private val context: Context) {
    val network = UpdateNetwork {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val active = manager.getNetworkCapabilities(manager.activeNetwork)
        active?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true
    }

    /** The bytes Android would give to [folder], including what it can clear from caches; none when it cannot say. */
    // reason: a phone that cannot tell its free space gets no download, and the person reads "not enough space"
    @Suppress("SwallowedException")
    fun freeBytes(folder: File): Long = try {
        val storage = context.getSystemService(StorageManager::class.java)
        storage.getAllocatableBytes(storage.getUuidForPath(folder))
    } catch (_: IOException) {
        0L
    }

    fun mayInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    /** Android's page "Install unknown apps" for this app (US-074.1). */
    fun permissionPage(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.fromParts("package", context.packageName, null))
}
