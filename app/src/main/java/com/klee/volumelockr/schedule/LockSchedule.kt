package com.klee.volumelockr.schedule

import android.content.SharedPreferences
import java.util.Calendar

/**
 * Daily time window in which the volume locks are enforced.
 * Times are minutes since midnight. The end is exclusive and may be on the next day.
 */
data class LockSchedule(
    val isEnabled: Boolean = false,
    val startMinute: Int = DEFAULT_START_MINUTE,
    val endMinute: Int = DEFAULT_END_MINUTE
) {

    companion object {
        const val ENABLED_PREFERENCE = "schedule_enabled"
        const val START_PREFERENCE = "schedule_start"
        const val END_PREFERENCE = "schedule_end"

        const val MINUTES_PER_HOUR = 60
        const val DEFAULT_START_MINUTE = 19 * MINUTES_PER_HOUR
        const val DEFAULT_END_MINUTE = 7 * MINUTES_PER_HOUR

        fun load(preferences: SharedPreferences) = LockSchedule(
            preferences.getBoolean(ENABLED_PREFERENCE, false),
            preferences.getInt(START_PREFERENCE, DEFAULT_START_MINUTE),
            preferences.getInt(END_PREFERENCE, DEFAULT_END_MINUTE)
        )
    }

    fun isActive(now: Calendar = Calendar.getInstance()): Boolean =
        isActiveAt(now.get(Calendar.HOUR_OF_DAY) * MINUTES_PER_HOUR + now.get(Calendar.MINUTE))

    /** Without a schedule, or with identical start and end, locks are always enforced. */
    fun isActiveAt(minuteOfDay: Int): Boolean = when {
        !isEnabled || startMinute == endMinute -> true
        startMinute < endMinute -> minuteOfDay in startMinute until endMinute
        else -> minuteOfDay >= startMinute || minuteOfDay < endMinute
    }
}
