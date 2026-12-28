package com.klee.volumelockr.service

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.text.format.DateUtils
import com.klee.volumelockr.R

/** What the volume service is doing, to find out why limits are not enforced. */
object ServiceStatus {

    @Volatile
    var runningSince = 0L

    @Volatile
    var lastCorrection = 0L

    /** The system accepted a volume change without applying it. */
    @Volatile
    var isRefused = false

    fun describe(context: Context): String {
        val lines = mutableListOf<String>()
        lines += if (runningSince > 0) {
            context.getString(R.string.status_running, formatTime(context, runningSince))
        } else {
            context.getString(R.string.status_stopped)
        }
        if (lastCorrection > 0) {
            lines += context.getString(R.string.status_correction, formatTime(context, lastCorrection))
        }
        if (isRefused) {
            lines += context.getString(R.string.status_refused)
        }
        lastExit(context)?.let { lines += it }
        return lines.joinToString("\n")
    }

    fun isBatteryOptimized(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return false
        }
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return !powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    private fun lastExit(context: Context): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return null
        }
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val exit = manager.getHistoricalProcessExitReasons(context.packageName, 0, 1).firstOrNull()
            ?: return null
        val reason = listOfNotNull(exit.reason.toString(), exit.description).joinToString(": ")
        return context.getString(R.string.status_exit, formatTime(context, exit.timestamp), reason)
    }

    private fun formatTime(context: Context, time: Long): String = DateUtils.formatDateTime(
        context,
        time,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_NUMERIC_DATE
    )
}
