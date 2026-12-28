package com.klee.volumelockr.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class VolumeScheduleTest {

    private val media = 3

    private fun at(hour: Int, minute: Int = 0) = hour * VolumeSchedule.MINUTES_PER_HOUR + minute

    private fun schedule(start: Int, end: Int, max: Int = 5, days: Set<Int> = VolumeSchedule.ALL_DAYS) =
        VolumeSchedule(startMinute = start, endMinute = end, days = days, maxVolumes = mapOf(media to max))

    private fun mondayAt(hour: Int): Calendar = Calendar.getInstance().apply {
        set(2026, Calendar.DECEMBER, 28, hour, 0, 0)
    }

    @Test
    fun disabledSchedule_isNeverActive() {
        val schedule = schedule(at(19), at(7)).copy(isEnabled = false)
        assertFalse(schedule.isActiveAt(Calendar.MONDAY, at(20)))
    }

    @Test
    fun sameDayWindow_excludesEndAndOtherDays() {
        val schedule = schedule(at(8), at(13), days = setOf(Calendar.MONDAY))
        assertFalse(schedule.isActiveAt(Calendar.MONDAY, at(7, 59)))
        assertTrue(schedule.isActiveAt(Calendar.MONDAY, at(8)))
        assertFalse(schedule.isActiveAt(Calendar.MONDAY, at(13)))
        assertFalse(schedule.isActiveAt(Calendar.TUESDAY, at(8)))
    }

    @Test
    fun overnightWindow_belongsToItsStartDay() {
        val schedule = schedule(at(22), at(7), days = setOf(Calendar.SATURDAY))
        assertFalse(schedule.isActiveAt(Calendar.SATURDAY, at(6)))
        assertTrue(schedule.isActiveAt(Calendar.SATURDAY, at(22)))
        assertTrue(schedule.isActiveAt(Calendar.SUNDAY, at(6, 59)))
        assertFalse(schedule.isActiveAt(Calendar.SUNDAY, at(7)))
        assertFalse(schedule.isActiveAt(Calendar.SUNDAY, at(22)))
    }

    @Test
    fun identicalStartAndEnd_coversTwentyFourHours() {
        val schedule = schedule(at(8), at(8), days = setOf(Calendar.MONDAY))
        assertFalse(schedule.isActiveAt(Calendar.MONDAY, at(7)))
        assertTrue(schedule.isActiveAt(Calendar.MONDAY, at(8)))
        assertTrue(schedule.isActiveAt(Calendar.TUESDAY, at(7, 59)))
    }

    @Test
    fun overlaps_detectsCommonMinutes() {
        assertTrue(schedule(at(19), at(21)).overlaps(schedule(at(20), at(22))))
        assertTrue(schedule(at(19), at(7)).overlaps(schedule(at(20), at(21))))
        assertTrue(schedule(at(20), at(21)).overlaps(schedule(at(19), at(7))))
        assertFalse(schedule(at(19), at(21)).overlaps(schedule(at(21), at(7))))
        assertFalse(schedule(at(19), at(7)).overlaps(schedule(at(7), at(19))))
        assertTrue(schedule(at(8), at(8)).overlaps(schedule(at(12), at(13))))
    }

    @Test
    fun overlaps_respectsDaysAndEndOfWeek() {
        val saturdayNight = schedule(at(22), at(7), days = setOf(Calendar.SATURDAY))
        assertTrue(saturdayNight.overlaps(schedule(at(6), at(8), days = setOf(Calendar.SUNDAY))))
        assertTrue(schedule(at(6), at(8), days = setOf(Calendar.SUNDAY)).overlaps(saturdayNight))
        assertFalse(saturdayNight.overlaps(schedule(at(6), at(8), days = setOf(Calendar.SATURDAY))))
        assertFalse(saturdayNight.overlaps(schedule(at(22), at(7), days = setOf(Calendar.FRIDAY))))
    }

    @Test
    fun overlappingSchedules_useStrictestLimit() {
        val schedules = listOf(schedule(at(19), at(7), max = 8), schedule(at(21), at(7), max = 3))
        assertEquals(mapOf(media to 8), schedules.activeLimits(mondayAt(20)))
        assertEquals(mapOf(media to 3), schedules.activeLimits(mondayAt(22)))
        assertEquals(emptyMap<Int, Int>(), schedules.activeLimits(mondayAt(12)))
    }

    @Test
    fun scheduleLimit_capsButAlwaysAllowsLowering() {
        assertEquals(5, VolumePolicy.targetVolume(12, null, 5, false))
        assertEquals(2, VolumePolicy.targetVolume(2, null, 5, false))
        assertEquals(0, VolumePolicy.targetVolume(0, 8, 5, false))
        assertEquals(4, VolumePolicy.targetVolume(12, 4, 5, false))
    }

    @Test
    fun manualLock_keepsItsBehaviourWithoutSchedule() {
        assertEquals(12, VolumePolicy.targetVolume(12, null, null, false))
        assertEquals(8, VolumePolicy.targetVolume(3, 8, null, false))
        assertEquals(3, VolumePolicy.targetVolume(3, 8, null, true))
        assertEquals(8, VolumePolicy.targetVolume(12, 8, null, true))
    }
}
