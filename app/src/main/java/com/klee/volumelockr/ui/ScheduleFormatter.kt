package com.klee.volumelockr.ui

import android.content.Context
import android.text.format.DateFormat
import android.widget.Toast
import com.klee.volumelockr.R
import com.klee.volumelockr.schedule.VolumeSchedule
import java.text.DateFormatSymbols
import java.util.Calendar

object ScheduleFormatter {

    fun formatTime(context: Context, minuteOfDay: Int): String {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, minuteOfDay / VolumeSchedule.MINUTES_PER_HOUR)
            set(Calendar.MINUTE, minuteOfDay % VolumeSchedule.MINUTES_PER_HOUR)
        }
        return DateFormat.getTimeFormat(context).format(calendar.time)
    }

    fun formatPeriod(context: Context, schedule: VolumeSchedule): String = context.getString(
        R.string.schedule_period,
        formatTime(context, schedule.startMinute),
        formatTime(context, schedule.endMinute)
    )

    fun showConflict(context: Context, conflict: VolumeSchedule) {
        val name = conflict.name.ifBlank { formatPeriod(context, conflict) }
        val message = context.getString(R.string.schedule_overlap, name)
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }

    fun formatDay(day: Int): String = DateFormatSymbols.getInstance().shortWeekdays[day]

    fun formatDays(context: Context, days: Set<Int>): String =
        if (days.size == VolumeSchedule.DAYS_PER_WEEK) {
            context.getString(R.string.schedule_every_day)
        } else {
            orderedDays().filter { it in days }.joinToString(", ") { formatDay(it) }
        }

    /** Days of the week, starting with the first one in the current locale. */
    fun orderedDays(): List<Int> {
        val first = Calendar.getInstance().firstDayOfWeek
        return (0 until VolumeSchedule.DAYS_PER_WEEK).map {
            (first - 1 + it) % VolumeSchedule.DAYS_PER_WEEK + 1
        }
    }
}
