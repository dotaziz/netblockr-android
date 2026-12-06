package io.github.dotaziz.netblockr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LockTest {
    @Test
    fun passwordMatchesOnlyItself() {
        val salt = Passwords.newSalt()
        val hash = Passwords.hash("correct horse", salt)
        assertTrue(Passwords.matches("correct horse", salt, hash))
        assertFalse(Passwords.matches("correct horsE", salt, hash))
        assertFalse(Passwords.matches("", salt, hash))
    }

    @Test
    fun saltsMakeHashesDiffer() {
        assertNotEquals(Passwords.hash("same", Passwords.newSalt()), Passwords.hash("same", Passwords.newSalt()))
    }

    @Test
    fun profilesKeepForcedSettingsAndSetDns() {
        val base = Config(socialSites = emptySet(), blockBrowsers = false, locked = false)
        val work = base.withProfile(Catalog.profiles.first { it.id == "work" })
        assertEquals("system", work.dnsProvider)
        assertTrue(Catalog.categories.filter { it.alwaysOn }.all { it.key in work.categories })
        assertTrue(Catalog.sites.filter { it.alwaysBlocked }.all { it.key in work.socialSites })
        val focus = base.withProfile(Catalog.profiles.first { it.id == "focus" })
        assertEquals(Catalog.sites.map { it.key }.toSet(), focus.socialSites)
    }
}
