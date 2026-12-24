package com.vibeskoding.familiar.app.adapter.report

import com.vibeskoding.familiar.core.report.DiagnosticsFile
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** The archive of the diagnostics export, one entry for each file (US-081.1). */
internal fun zipOf(files: List<DiagnosticsFile>): ByteArray {
    val bytes = ByteArrayOutputStream()
    ZipOutputStream(bytes).use { zip ->
        files.forEach { file ->
            zip.putNextEntry(ZipEntry(file.name))
            zip.write(file.text.encodeToByteArray())
            zip.closeEntry()
        }
    }
    return bytes.toByteArray()
}
