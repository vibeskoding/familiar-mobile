package com.vibeskoding.familiar.app.adapter.update

import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.PackageManager.PackageInfoFlags
import java.io.File
import java.security.MessageDigest

/** Reads an APK with Android's own parser, which also checks the signature of the file. */
class PackageApkInspector(private val packages: PackageManager) : ApkInspector {
    override fun inspect(apk: File): ApkFacts? {
        val flags = PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
        val info = packages.getPackageArchiveInfo(apk.path, flags) ?: return null
        val signers = signers(info)
        return if (signers.isEmpty()) null else ApkFacts(info.packageName, info.longVersionCode, signers)
    }

    /** The certificates that sign this file now; the older ones of a rotated key do not count. */
    private fun signers(info: PackageInfo): Set<String> = info.signingInfo?.apkContentsSigners.orEmpty()
        .map { MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).toHexString() }
        .toSet()
}
