package io.github.dotaziz.netblockr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class RulesTest {
    private fun hashes(vararg names: String) = names.map { Rules.hash(it) }.toLongArray().also { it.sort() }

    private fun rules(whitelist: Set<String> = emptySet(), globs: List<Regex> = emptyList()) = Rules(
        blocked = hashes("ads.example.com", "casino.example"),
        siteLists = mapOf(
            "facebook" to hashes("facebook.com", "whatsapp-cdn-shv-01-lhr6.fbcdn.net"),
            "linkedin" to hashes("linkedin.com", "www.linkedin.com"),
        ),
        whitelist = whitelist,
        whitelistGlobs = globs,
    )

    private fun config(vararg sites: String) = Config(sites.toSet(), blockBrowsers = false, locked = true)

    private val now = LocalDateTime.of(2026, 12, 7, 12, 0)

    @Test
    fun blocksListedDomainsOnly() {
        val r = rules().apply { applySchedule(config(), now) }
        assertEquals(Verdict.Block("StevenBlack list"), r.verdict("ads.example.com"))
        assertEquals(Verdict.Pass, r.verdict("example.com"))
        assertEquals(Verdict.Pass, r.verdict("sub.ads.example.com"))
    }

    @Test
    fun socialSitesFollowTheSetup() {
        val r = rules()
        r.applySchedule(config("linkedin"), now)
        assertEquals(Verdict.Block("LinkedIn"), r.verdict("www.linkedin.com"))
        assertEquals(Verdict.Pass, r.verdict("facebook.com"))
        r.applySchedule(config("facebook"), now)
        assertEquals(Verdict.Pass, r.verdict("www.linkedin.com"))
        assertEquals(Verdict.Block("Facebook"), r.verdict("facebook.com"))
    }

    @Test
    fun whatsappMediaStaysReachableUnlessWhatsappIsBlocked() {
        val r = rules()
        r.applySchedule(config("facebook"), now)
        assertEquals(Verdict.Pass, r.verdict("whatsapp-cdn-shv-01-lhr6.fbcdn.net"))
        r.applySchedule(config("facebook", "whatsapp"), now)
        assertEquals(Verdict.Block("Facebook"), r.verdict("whatsapp-cdn-shv-01-lhr6.fbcdn.net"))
    }

    @Test
    fun whitelistCoversSubdomainsAndGlobs() {
        val r = rules(setOf("example.com"), listOf(Regex("casino\\.[^.]*")))
        r.applySchedule(config(), now)
        assertEquals(Verdict.Pass, r.verdict("ads.example.com"))
        assertEquals(Verdict.Pass, r.verdict("casino.example"))
    }

    @Test
    fun whitelistCannotOpenEncryptedDnsOrAlwaysBlockedSites() {
        val always = Catalog.alwaysBlockedDomains
        val r = rules(setOf("dns.google") + always)
        r.applySchedule(config(), now)
        assertEquals(Verdict.Block("encrypted DNS"), r.verdict("dns.google"))
        assertEquals(Verdict.Block("encrypted DNS"), r.verdict("use-application-dns.net"))
        always.forEach { assertEquals(Verdict.Block("always blocked"), r.verdict("www.$it")) }
    }

    @Test
    fun forcesSafeSearch() {
        val r = rules().apply { applySchedule(config(), now) }
        assertEquals(Verdict.Rewrite("forcesafesearch.google.com"), r.verdict("www.google.com"))
        assertEquals(Verdict.Rewrite("forcesafesearch.google.com"), r.verdict("google.com.gh"))
        assertEquals(Verdict.Rewrite("strict.bing.com"), r.verdict("bing.com"))
        assertEquals(Verdict.Rewrite("safe.duckduckgo.com"), r.verdict("start.duckduckgo.com"))
        assertEquals(Verdict.Pass, r.verdict("mail.google.com"))
        assertTrue(r.verdict("www.google.com.attacker.net") !is Verdict.Rewrite)
    }
}
