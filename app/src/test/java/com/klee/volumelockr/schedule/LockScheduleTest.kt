package com.klee.volumelockr.schedule

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockScheduleTest {

    private fun at(hour: Int, minute: Int = 0) = hour * LockSchedule.MINUTES_PER_HOUR + minute

    @Test
    fun disabledSchedule_isAlwaysActive() {
        assertTrue(LockSchedule(false, at(19), at(7)).isActiveAt(at(12)))
    }

    @Test
    fun overnightSchedule_isActiveAcrossMidnight() {
        val schedule = LockSchedule(true, at(19), at(7))
        assertFalse(schedule.isActiveAt(at(18, 59)))
        assertTrue(schedule.isActiveAt(at(19)))
        assertTrue(schedule.isActiveAt(at(23, 59)))
        assertTrue(schedule.isActiveAt(at(0)))
        assertTrue(schedule.isActiveAt(at(6, 59)))
        assertFalse(schedule.isActiveAt(at(7)))
    }

    @Test
    fun sameDaySchedule_isActiveOnlyInsideWindow() {
        val schedule = LockSchedule(true, at(8), at(13))
        assertFalse(schedule.isActiveAt(at(7, 59)))
        assertTrue(schedule.isActiveAt(at(8)))
        assertFalse(schedule.isActiveAt(at(13)))
        assertFalse(schedule.isActiveAt(at(0)))
    }

    @Test
    fun identicalStartAndEnd_isAlwaysActive() {
        assertTrue(LockSchedule(true, at(8), at(8)).isActiveAt(at(20)))
    }
}
