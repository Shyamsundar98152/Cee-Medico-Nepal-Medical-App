package com.example

import com.example.core.common.NepalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class NepalTimeAndDailyPyqTest {

    @Test
    fun `todayDateKey uses Asia Kathmandu UTC+05_45 rollover`() {
        // 2026-05-10 18:20:00 UTC == 2026-05-11 00:05:00 NST
        val utcSdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val millis = utcSdf.parse("2026-05-10 18:20:00")!!.time
        assertEquals("2026-05-11", NepalTime.todayDateKey(millis))
    }

    @Test
    fun `millisUntilMidnightNepal calculates remaining time accurately`() {
        val nstSdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply {
            timeZone = NepalTime.timeZone
        }
        val millis = nstSdf.parse("2026-05-11 23:50:00")!!.time
        val remaining = NepalTime.millisUntilMidnightNepal(millis)
        assertEquals(10 * 60 * 1000L, remaining)
    }

    @Test
    fun `formatDurationSeconds formats both mm_ss and hh_mm_ss`() {
        assertEquals("05:09", NepalTime.formatDurationSeconds(309L))
        assertEquals("02:00:00", NepalTime.formatDurationSeconds(7200L))
    }

    @Test
    fun `parseIsoOrDateToMillis handles ISO and numeric strings`() {
        val iso = NepalTime.parseIsoOrDateToMillis("2026-06-01T10:00:00Z")
        assertNotNull(iso)
        val epoch = NepalTime.parseIsoOrDateToMillis("1780000000000")
        assertEquals(1780000000000L, epoch)
        assertTrue((iso ?: 0L) > 0L)
    }
}
