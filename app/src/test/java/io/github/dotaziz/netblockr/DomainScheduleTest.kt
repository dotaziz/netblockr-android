package io.github.dotaziz.netblockr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class DomainScheduleTest {
    // 2026-12-07 is a Monday.
    private fun monday(hour: Int) = LocalDateTime.of(2026, 12, 7, hour, 0)

    private fun config(vararg schedules: Schedule, own: List<String> = emptyList()) =
        Config(emptySet(), blockBrowsers = false, locked = false, schedules = schedules.toList(), blockedDomains = own)

    private fun window(open: Boolean, domains: Set<String>, paused: Boolean = false) =
        Schedule("t", 19 * 60, 20 * 60, setOf("mon"), open, emptySet(), domains, paused)

    @Test
    fun openScheduleBlocksWebsiteOutsideItsWindow() {
        val c = config(window(open = true, domains = setOf("youtube.com")))
        assertEquals(setOf("youtube.com"), c.blockedDomainsAt(monday(18)))
        assertEquals(emptySet<String>(), c.blockedDomainsAt(monday(19)))
    }

    @Test
    fun blockScheduleBlocksWebsiteOnlyInItsWindow() {
        val c = config(window(open = false, domains = setOf("news.example")))
        assertEquals(emptySet<String>(), c.blockedDomainsAt(monday(18)))
        assertEquals(setOf("news.example"), c.blockedDomainsAt(monday(19)))
    }

    @Test
    fun ownListAlwaysBlockedAndBlockingWins() {
        val c = config(window(open = true, domains = setOf("a.com")), window(open = false, domains = setOf("a.com")), own = listOf("b.com"))
        assertEquals(setOf("a.com", "b.com"), c.blockedDomainsAt(monday(19)))
    }

    @Test
    fun pausedScheduleDoesNothing() {
        val c = config(window(open = true, domains = setOf("youtube.com"), paused = true))
        assertEquals(emptySet<String>(), c.blockedDomainsAt(monday(18)))
    }

    @Test
    fun normalizesWhatPeopleType() {
        assertEquals("youtube.com", normalizeDomain(" https://www.YouTube.com/watch?v=1 "))
        assertEquals("m.example.co.uk", normalizeDomain("m.example.co.uk:443"))
        assertNull(normalizeDomain("not a site"))
        assertNull(normalizeDomain("localhost"))
    }
}
