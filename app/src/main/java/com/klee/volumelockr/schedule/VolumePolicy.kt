package com.klee.volumelockr.schedule

object VolumePolicy {

    /**
     * Volume a stream must have. While a schedule limits the stream, lowering it is always
     * allowed, even if the stream is also locked at an exact level.
     */
    fun targetVolume(current: Int, lock: Int?, scheduleMax: Int?, allowLower: Boolean): Int = when {
        scheduleMax != null -> minOf(current, scheduleMax, lock ?: scheduleMax)
        lock == null -> current
        allowLower -> minOf(current, lock)
        else -> lock
    }
}
