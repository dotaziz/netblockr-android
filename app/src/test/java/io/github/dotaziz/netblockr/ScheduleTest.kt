package io.github.dotaziz.netblockr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ScheduleTest {
    // 2026-12-07 is a Monday.
    private fun monday(hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 12, 7, hour, minute)
    private fun tuesday(hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 12, 8, hour, minute)

    private fun schedule(start: Int, end: Int, days: Set<String>, open: Boolean = true, sites: Set<String> = setOf("linkedin")) =
        Schedule("test", start, end, days, open, sites)

    @Test
    fun daytimeWindowCoversStartButNotEnd() {
        val evening = schedule(19 * 60, 20 * 60, setOf("mon"))
        assertTrue(evening.activeAt(monday(19)))
        assertTrue(evening.activeAt(monday(19, 59)))
        assertFalse(evening.activeAt(monday(20)))
        assertFalse(evening.activeAt(monday(18, 59)))
        assertFalse(evening.activeAt(tuesday(19, 30)))
    }

    @Test
    fun overnightWindowBelongsToTheDayItStarts() {
        val night = schedule(22 * 60, 6 * 60, setOf("mon"))
        assertTrue(night.activeAt(monday(23)))
        assertTrue(night.activeAt(tuesday(5, 59)))
        assertFalse(night.activeAt(tuesday(6)))
        assertFalse(night.activeAt(monday(5)))
        assertFalse(night.activeAt(tuesday(23)))
    }

    @Test
    fun openScheduleUnblocksOnlyDuringItsWindow() {
        val config = Config(setOf("linkedin", "facebook"), blockBrowsers = false, locked = true,
            schedules = listOf(schedule(19 * 60, 20 * 60, setOf("mon"))))
        assertTrue("linkedin" in config.blockedSitesAt(monday(18)))
        assertFalse("linkedin" in config.blockedSitesAt(monday(19, 30)))
        assertTrue("facebook" in config.blockedSitesAt(monday(19, 30)))
    }

    @Test
    fun blockScheduleWinsOverOpenSchedule() {
        val config = Config(emptySet(), blockBrowsers = false, locked = true, schedules = listOf(
            schedule(0, 23 * 60, Catalog.days.toSet(), open = true, sites = setOf("whatsapp")),
            schedule(22 * 60, 6 * 60, Catalog.days.toSet(), open = false, sites = setOf("whatsapp")),
        ))
        assertFalse("whatsapp" in config.blockedSitesAt(monday(12)))
        assertTrue("whatsapp" in config.blockedSitesAt(monday(22, 30)))
    }

    @Test
    fun alwaysBlockedSitesCannotBeOpened() {
        val always = Catalog.sites.filter { it.alwaysBlocked }.map { it.key }.toSet()
        val config = Config(emptySet(), blockBrowsers = false, locked = true,
            schedules = listOf(schedule(0, 23 * 60 + 59, Catalog.days.toSet(), open = true, sites = always)))
        assertEquals(always, config.blockedSitesAt(monday(12)) intersect always)
    }

    @Test
    fun allDayWindowCoversTheWholeDay() {
        val allDay = schedule(0, 24 * 60, setOf("mon"))
        assertTrue(allDay.activeAt(monday(0)))
        assertTrue(allDay.activeAt(monday(23, 59)))
        assertFalse(allDay.activeAt(tuesday(0)))
    }
}
