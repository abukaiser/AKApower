package com.akapower.monitor.data

import java.util.Calendar
import java.util.TimeZone

object TimeRanges {
    /** [start, end) in epoch millis, using the phone's current time zone. */
    fun bounds(range: UsageRange, now: Long, tz: TimeZone = TimeZone.getDefault()): Pair<Long, Long> {
        val cal = Calendar.getInstance(tz).apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        when (range) {
            UsageRange.TODAY -> Unit
            // Today plus the 6 previous calendar days.
            UsageRange.LAST_7_DAYS -> cal.add(Calendar.DAY_OF_YEAR, -6)
            UsageRange.THIS_MONTH -> cal.set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.timeInMillis to now
    }

    fun startOfToday(now: Long, tz: TimeZone = TimeZone.getDefault()): Long =
        bounds(UsageRange.TODAY, now, tz).first
}
