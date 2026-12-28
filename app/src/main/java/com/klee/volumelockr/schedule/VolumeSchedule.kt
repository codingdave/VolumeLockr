package com.klee.volumelockr.schedule

import java.util.Calendar
import java.util.UUID

/**
 * Weekly time window capping the volume of some streams.
 * Times are minutes since midnight, the end is exclusive. A window crossing midnight belongs to
 * the day it starts on. Identical start and end cover 24 hours.
 */
data class VolumeSchedule(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val isEnabled: Boolean = true,
    val startMinute: Int = DEFAULT_START_MINUTE,
    val endMinute: Int = DEFAULT_END_MINUTE,
    /** [Calendar.DAY_OF_WEEK] values */
    val days: Set<Int> = ALL_DAYS,
    /** Highest allowed volume by audio stream */
    val maxVolumes: Map<Int, Int> = emptyMap()
) {

    companion object {
        const val MINUTES_PER_HOUR = 60
        const val DAYS_PER_WEEK = 7
        const val DEFAULT_START_MINUTE = 19 * MINUTES_PER_HOUR
        const val DEFAULT_END_MINUTE = 7 * MINUTES_PER_HOUR
        val ALL_DAYS: Set<Int> = (Calendar.SUNDAY..Calendar.SATURDAY).toSet()
    }

    fun isActive(now: Calendar): Boolean = isActiveAt(
        now.get(Calendar.DAY_OF_WEEK),
        now.get(Calendar.HOUR_OF_DAY) * MINUTES_PER_HOUR + now.get(Calendar.MINUTE)
    )

    fun isActiveAt(day: Int, minuteOfDay: Int): Boolean = when {
        !isEnabled -> false
        startMinute < endMinute -> day in days && minuteOfDay in startMinute until endMinute
        minuteOfDay >= startMinute -> day in days
        else -> previousDay(day) in days && minuteOfDay < endMinute
    }

    private fun previousDay(day: Int) = if (day == Calendar.SUNDAY) Calendar.SATURDAY else day - 1
}

/** Strictest limit by stream among the schedules active at [now]. */
fun List<VolumeSchedule>.activeLimits(now: Calendar = Calendar.getInstance()): Map<Int, Int> {
    val limits = HashMap<Int, Int>()
    for (schedule in this) {
        if (schedule.isActive(now)) {
            for ((stream, max) in schedule.maxVolumes) {
                limits[stream] = minOf(max, limits[stream] ?: max)
            }
        }
    }
    return limits
}
