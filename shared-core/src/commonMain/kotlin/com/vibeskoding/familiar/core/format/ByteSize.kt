package com.vibeskoding.familiar.core.format

private const val STEP = 1_024L
private const val DECIMAL_BELOW = 10L
private val units = listOf("KiB", "MiB", "GiB", "TiB")

/** A size in bytes: "512 B", "1.5 KiB", "20 MiB"; one decimal below 10. A missing or negative size reads "0 B". */
public fun formatBytes(bytes: Long?): String {
    val size = (bytes ?: 0L).coerceAtLeast(0L)
    if (size < STEP) return "$size B"
    var unit = STEP
    var index = 0
    while (wholeUnits(size, unit) >= STEP && index < units.lastIndex) {
        unit *= STEP
        index++
    }
    val number = if (roundedTenths(size, unit) < DECIMAL_BELOW * DECIMAL_BELOW) {
        withTenth(size, unit)
    } else {
        wholeUnits(size, unit).toString()
    }
    return "$number ${units[index]}"
}

/** Rounded half up, so that 1,023.9 KiB becomes 1.0 MiB and never "1024 KiB". */
private fun wholeUnits(size: Long, unit: Long): Long = size / unit + (size % unit + unit / 2) / unit
