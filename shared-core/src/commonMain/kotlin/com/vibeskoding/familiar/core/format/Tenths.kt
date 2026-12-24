package com.vibeskoding.familiar.core.format

private const val TENTHS = 10L

/** [amount] in tenths of [unit], rounded half up. The remainder is scaled alone, so a huge amount cannot overflow. */
internal fun roundedTenths(amount: Long, unit: Long): Long =
    amount / unit * TENTHS + (amount % unit * TENTHS + unit / 2) / unit

/** [amount] in [unit]s with one decimal. The decimal mark is a period in every language, like in the terminal. */
internal fun withTenth(amount: Long, unit: Long): String {
    val tenths = roundedTenths(amount, unit)
    return "${tenths / TENTHS}.${tenths % TENTHS}"
}
