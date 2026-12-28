package com.klee.volumelockr.schedule

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class ScheduleStore(private val mContext: Context) {

    companion object {
        private const val TAG = "ScheduleStore"
        private const val SCHEDULE_PREFERENCES = "volumelockr_schedules"
        private const val SCHEDULES_KEY = "schedules_key"
    }

    fun load(): List<VolumeSchedule> {
        class Token : TypeToken<List<VolumeSchedule>>()

        val value = preferences().getString(SCHEDULES_KEY, "")
        if (value.isNullOrBlank()) {
            return emptyList()
        }

        return runCatching {
            Gson().fromJson<List<VolumeSchedule>>(value, Token().type)
        }.onFailure {
            Log.w(TAG, "Dropping corrupted schedules", it)
        }.getOrNull() ?: emptyList()
    }

    fun save(schedules: List<VolumeSchedule>) {
        preferences().edit {
            putString(SCHEDULES_KEY, Gson().toJson(schedules))
        }
    }

    fun hasEnabledSchedules(): Boolean = load().any { it.isEnabled }

    private fun preferences() =
        mContext.getSharedPreferences(SCHEDULE_PREFERENCES, Context.MODE_PRIVATE)
}
