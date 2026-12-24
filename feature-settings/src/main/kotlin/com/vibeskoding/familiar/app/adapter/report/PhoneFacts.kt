package com.vibeskoding.familiar.app.adapter.report

import android.content.Context
import android.os.Build
import android.provider.Settings
import com.vibeskoding.familiar.core.update.AppVersion
import java.util.Locale

/** What a report says about the app and the phone, and the name the person gave the phone. */
internal class PhoneFacts(private val context: Context) {
    /** `name: value` lines; the names of the fields are English in every language, as the issue is. */
    fun environment(version: AppVersion): String = listOf(
        "Familiar" to "${version.name} (build ${version.build})",
        "Android" to "${Build.VERSION.RELEASE} (API level ${Build.VERSION.SDK_INT})",
        "Phone" to "${Build.MANUFACTURER} ${Build.MODEL}",
        "Language" to Locale.getDefault().toLanguageTag(),
    ).joinToString("\n") { (name, value) -> "$name: $value" }

    /** The names by which people and other devices know this phone, so a report can hide them. */
    fun deviceNames(): List<String> = listOfNotNull(
        Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)?.takeIf { it != Build.MODEL },
    )
}
