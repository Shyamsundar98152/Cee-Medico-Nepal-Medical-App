package com.example.core.common

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

interface TimeProvider {
    fun nowMillis(): Long
}

object SystemTimeProvider : TimeProvider {
    override fun nowMillis(): Long = System.currentTimeMillis()
}

object NepalTime {
    val timeZone: TimeZone = TimeZone.getTimeZone("Asia/Kathmandu")

    fun todayDateKey(nowMillis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = this@NepalTime.timeZone
        }
        return sdf.format(Date(nowMillis))
    }

    fun formatDateTime(millis: Long): String {
        if (millis <= 0L) return "Not set"
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).apply {
            timeZone = this@NepalTime.timeZone
        }
        return "${sdf.format(Date(millis))} NST"
    }

    fun formatDateOnly(millis: Long): String {
        if (millis <= 0L) return "Not set"
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.US).apply {
            timeZone = this@NepalTime.timeZone
        }
        return sdf.format(Date(millis))
    }

    fun formatTimeOnly(millis: Long): String {
        if (millis <= 0L) return "—"
        val sdf = SimpleDateFormat("hh:mm a", Locale.US).apply {
            timeZone = this@NepalTime.timeZone
        }
        return "${sdf.format(Date(millis))} NST"
    }

    fun formatDurationSeconds(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val minutes = (safe % 3600L) / 60L
        val seconds = safe % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun millisUntilMidnightNepal(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance(timeZone, Locale.US).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return (cal.timeInMillis - nowMillis).coerceAtLeast(0L)
    }

    fun parseIsoOrDateToMillis(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "yyyy-MM-dd"
        )
        for (pattern in formats) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = if (pattern.endsWith("'Z'")) {
                        TimeZone.getTimeZone("UTC")
                    } else {
                        this@NepalTime.timeZone
                    }
                    isLenient = false
                }
                val parsed = sdf.parse(trimmed)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return trimmed.toLongOrNull()
    }
}
