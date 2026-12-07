package com.akapower.monitor.data

import java.util.Locale

object Formatters {
    /**
     * Decimal units (1 MB = 1,000,000 bytes), matching Android's own data-usage
     * screens since Android 8.
     */
    fun bytes(value: Long): String {
        if (value < 1000) return "$value B"
        val units = arrayOf("kB", "MB", "GB", "TB")
        var v = value / 1000.0
        var i = 0
        while (v >= 999.95 && i < units.lastIndex) {
            v /= 1000.0
            i++
        }
        val pattern = if (v >= 100) "%.0f %s" else if (v >= 10) "%.1f %s" else "%.2f %s"
        return String.format(Locale.US, pattern, v, units[i])
    }

    /** Text for a cell: real zero shows "0 B"; an unavailable network shows a dash. */
    fun cell(value: Long, available: Boolean): String = if (available) bytes(value) else "—"
}
