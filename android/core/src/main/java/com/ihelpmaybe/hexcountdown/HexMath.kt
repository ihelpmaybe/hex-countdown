package com.ihelpmaybe.hexcountdown

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** Port of HEX-watch hexMath — day 0 = 2019-12-03 UTC, grace = 14. */
object HexMath {
    const val LATE_PENALTY_GRACE_DAYS = 14
    private const val DAY_MS = 86_400_000L
    private val DAY_ZERO_MS: Long = run {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.clear()
        cal.set(2019, Calendar.DECEMBER, 3)
        cal.timeInMillis
    }

    enum class Status { SCHEDULED, ACTIVE, MATURE, LATE, ENDED }

    fun estimateHexDay(nowMs: Long = System.currentTimeMillis()): Int =
        ((nowMs - DAY_ZERO_MS) / DAY_MS).toInt().coerceAtLeast(0)

    fun hexDayToEpochMs(day: Int): Long = DAY_ZERO_MS + day * DAY_MS

    fun formatDayDate(day: Int): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = hexDayToEpochMs(day)
        return String.format(
            Locale.US,
            "%s %d, %d",
            cal.getDisplayName(Calendar.MONTH, Calendar.SHORT, Locale.US),
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.YEAR),
        )
    }

    fun endDay(lockedDay: Int, stakedDays: Int): Int = lockedDay + stakedDays

    fun graceEndDay(lockedDay: Int, stakedDays: Int): Int =
        endDay(lockedDay, stakedDays) + LATE_PENALTY_GRACE_DAYS

    fun deriveStatus(
        currentDay: Int,
        lockedDay: Int,
        stakedDays: Int,
        unlockedDay: Int,
    ): Status {
        if (unlockedDay > 0) return Status.ENDED
        val end = endDay(lockedDay, stakedDays)
        val grace = end + LATE_PENALTY_GRACE_DAYS
        return when {
            currentDay < lockedDay -> Status.SCHEDULED
            currentDay < end -> Status.ACTIVE
            currentDay <= grace -> Status.MATURE
            else -> Status.LATE
        }
    }

    fun daysUntil(targetDay: Int, currentDay: Int = estimateHexDay()): Int = targetDay - currentDay
}
