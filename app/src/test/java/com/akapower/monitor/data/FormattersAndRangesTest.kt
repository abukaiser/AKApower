package com.akapower.monitor.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class FormattersAndRangesTest {

    @Test
    fun `bytes use decimal units`() {
        assertEquals("0 B", Formatters.bytes(0))
        assertEquals("999 B", Formatters.bytes(999))
        assertEquals("1.00 kB", Formatters.bytes(1_000))
        assertEquals("12.3 MB", Formatters.bytes(12_340_000))
        assertEquals("1.50 GB", Formatters.bytes(1_500_000_000))
    }

    @Test
    fun `unavailable is distinct from zero`() {
        assertEquals("0 B", Formatters.cell(0, available = true))
        assertEquals("—", Formatters.cell(0, available = false))
    }

    private val tz = TimeZone.getTimeZone("Africa/Lagos")
    private fun at(y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0) = Calendar.getInstance(tz).apply {
        clear(); set(y, m - 1, d, h, min)
    }.timeInMillis

    @Test
    fun `range bounds`() {
        val now = at(2026, 12, 7, 15, 30)
        assertEquals(at(2026, 12, 7) to now, TimeRanges.bounds(UsageRange.TODAY, now, tz))
        assertEquals(at(2026, 12, 1) to now, TimeRanges.bounds(UsageRange.LAST_7_DAYS, now, tz))
        assertEquals(at(2026, 12, 1) to now, TimeRanges.bounds(UsageRange.THIS_MONTH, now, tz))
        val early = at(2026, 3, 2, 9)
        assertEquals(at(2026, 2, 24), TimeRanges.bounds(UsageRange.LAST_7_DAYS, early, tz).first)
    }
}
