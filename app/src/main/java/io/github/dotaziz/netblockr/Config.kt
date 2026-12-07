package io.github.dotaziz.netblockr

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime

object Catalog {
    private fun keys(value: String) = value.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    private val alwaysBlockedKeys = keys(BuildConfig.ALWAYS_BLOCKED)
    private val alwaysCategoryKeys = keys(BuildConfig.ALWAYS_CATEGORIES)

    /** StevenBlack extensions on top of the unified ads and malware list, which every variant includes. */
    class Category(val key: String, val label: String, val description: String) {
        val alwaysOn get() = key in alwaysCategoryKeys
    }

    val categories = listOf(
        Category("fakenews", "Fake news", "Known fake news and disinformation sites"),
        Category("gambling", "Gambling", "Betting, casino and lottery sites"),
        Category("porn", "Adult content", "Pornography and adult sites"),
    )

    /** StevenBlack publishes every combination as its own file, named in this order, e.g. "fakenews-porn". */
    fun listName(categories: Set<String>) = this.categories.map { it.key }.filter { it in categories }.joinToString("-").ifEmpty { "unified" }

    /**
     * [allowWhenOpen]: domains kept reachable when the site isn't blocked, even if another list blocks them.
     * [domains]: the site's main domains, blocked with every subdomain when the build marks it always blocked.
     */
    class Site(
        val key: String,
        val label: String,
        val sections: List<String>,
        val allowWhenOpen: List<String> = emptyList(),
        val domains: List<String> = emptyList(),
    ) {
        val alwaysBlocked get() = key in alwaysBlockedKeys
    }

    // Each site maps to the "# Section" headers of StevenBlack's social list.
    val sites = listOf(
        Site("facebook", "Facebook", listOf("Facebook")),
        Site("instagram", "Instagram", listOf("Instagram")),
        Site("whatsapp", "WhatsApp", listOf("Whatsapp"), allowWhenOpen = listOf("whatsapp.com", "whatsapp.net", "wa.me", "whatsapp-*.fbcdn.net")),
        Site("threads", "Threads", listOf("Threads")),
        Site("twitter", "X / Twitter", listOf("Twitter"), domains = listOf("twitter.com", "x.com", "t.co", "twimg.com")),
        Site("reddit", "Reddit", listOf("Reddit"), domains = listOf("reddit.com", "redd.it", "redditmedia.com", "redditstatic.com")),
        Site("linkedin", "LinkedIn", listOf("LinkedIn")),
        Site("tiktok", "TikTok", listOf("TikTok")),
        Site("snapchat", "Snapchat", listOf("Snapchat")),
        Site("pinterest", "Pinterest", listOf("Pinterest")),
        Site("tumblr", "Tumblr", listOf("Tumblr")),
        Site("twitch", "Twitch", listOf("twitch")),
        Site("bluesky", "Bluesky", listOf("Bluesky")),
        Site("dating", "Dating sites", listOf("Dating sites", "issues/2023")),
        Site("other", "Other (MySpace, Clubhouse, DateMeme)", listOf("MySpace", "DateMeme", "clubhouse", "Other")),
    )

    fun site(key: String) = sites.firstOrNull { it.key == key }

    fun siteForSection(header: String) = sites.firstOrNull { site -> site.sections.any { header.contains(it, ignoreCase = true) } }

    /** Blocked with every subdomain, whatever the setup says. */
    val alwaysBlockedDomains = sites.filter { it.alwaysBlocked }.flatMap { it.domains }.toSet()

    /** Same providers as NetBlockr desktop. */
    class DnsProvider(val id: String, val name: String, val servers: List<String>)

    val dnsProviders = listOf(
        DnsProvider("quad9", "Quad9", listOf("9.9.9.9", "149.112.112.112")),
        DnsProvider("system", "System Default (your network's DNS)", emptyList()),
        DnsProvider("cloudflare", "Cloudflare", listOf("1.1.1.1", "1.0.0.1")),
        DnsProvider("cloudflare-family", "Cloudflare Family", listOf("1.1.1.3", "1.0.0.3")),
        DnsProvider("google", "Google", listOf("8.8.8.8", "8.8.4.4")),
        DnsProvider("opendns", "OpenDNS", listOf("208.67.222.222", "208.67.220.220")),
        DnsProvider("opendns-family", "OpenDNS FamilyShield", listOf("208.67.222.123", "208.67.220.123")),
        DnsProvider("cleanbrowsing-family", "CleanBrowsing Family", listOf("185.228.168.168", "185.228.169.168")),
        DnsProvider("adguard", "AdGuard DNS", listOf("94.140.14.14", "94.140.15.15")),
        DnsProvider("custom", "Custom", emptyList()),
    )

    val days = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")

    /** How firmly a saved setup is held. */
    object LockMode {
        const val NONE = "none" // on/off switch and editing stay on the phone
        const val PASSWORD = "password" // changes and switching off need the password, on the phone
        const val ADB = "adb" // changes and removal only from a computer over ADB (plus the password, if set)
    }

    /** Personal builds can require ADB lock-in. */
    val forcedLockMode: String? = if (BuildConfig.FORCE_LOCK) LockMode.ADB else null

    /** Starting points matching NetBlockr desktop's profiles, plus Focus. All sites/categories are keys. */
    class Profile(val id: String, val name: String, val description: String, val categories: Set<String>, val blockAllSocial: Boolean, val dns: String)

    val profiles = listOf(
        Profile("home", "Home", "Adult content blocked, social media open", setOf("porn"), false, "cloudflare"),
        Profile("focus", "Focus", "Everything blocked, including all social media", setOf("fakenews", "gambling", "porn"), true, "quad9"),
        Profile("kids", "Kids", "Maximum protection with a family DNS", setOf("fakenews", "gambling", "porn"), true, "cleanbrowsing-family"),
        Profile("work", "Work", "Ads and malware only", emptySet(), false, "system"),
        Profile("guest", "Guest", "Ads, malware and gambling", setOf("gambling"), false, "cloudflare"),
    )
}

/**
 * During [startMinute]..[endMinute] on [days], [sites] (catalog keys) and [domains] (any website) are opened ([open])
 * or blocked. A website in an open schedule is blocked outside its windows. Overnight windows work. [paused] ones never run.
 */
data class Schedule(
    val name: String,
    val startMinute: Int,
    val endMinute: Int,
    val days: Set<String>,
    val open: Boolean,
    val sites: Set<String>,
    val domains: Set<String> = emptySet(),
    val paused: Boolean = false,
) {
    fun activeAt(now: LocalDateTime): Boolean {
        if (paused) return false
        val minute = now.hour * 60 + now.minute
        val today = Catalog.days[now.dayOfWeek.value - 1]
        val yesterday = Catalog.days[now.minusDays(1).dayOfWeek.value - 1]
        return if (startMinute <= endMinute) today in days && minute >= startMinute && minute < endMinute
        else (today in days && minute >= startMinute) || (yesterday in days && minute < endMinute)
    }

    fun describe(): String {
        fun time(m: Int) = "%02d:%02d".format(m / 60, m % 60)
        val siteNames = (sites.mapNotNull { Catalog.site(it)?.label } + domains.sorted()).joinToString()
        val dayNames = if (days.size == 7) "every day" else Catalog.days.filter { it in days }.joinToString { it.replaceFirstChar(Char::uppercase) }
        return "$name: ${if (open) "open" else "block"} $siteNames, $dayNames ${time(startMinute)}–${time(endMinute)}"
    }

    fun toJson() = JSONObject()
        .put("name", name).put("start", startMinute).put("end", endMinute)
        .put("days", JSONArray(days.toList())).put("open", open).put("sites", JSONArray(sites.toList()))
        .put("domains", JSONArray(domains.toList())).put("paused", paused)

    companion object {
        fun fromJson(o: JSONObject) = Schedule(
            name = o.getString("name"),
            startMinute = o.getInt("start"),
            endMinute = o.getInt("end"),
            days = o.getJSONArray("days").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() },
            open = o.getBoolean("open"),
            sites = o.getJSONArray("sites").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() },
            domains = o.optJSONArray("domains")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }.orEmpty(),
            paused = o.optBoolean("paused", false),
        )
    }
}

data class Config(
    val socialSites: Set<String>,
    val enabled: Boolean = true,
    val categories: Set<String> = Catalog.categories.map { it.key }.toSet(),
    val blockBrowsers: Boolean,
    val locked: Boolean,
    val lockMode: String = Catalog.LockMode.NONE,
    val setupDone: Boolean = false,
    val whitelist: List<String> = emptyList(),
    val dnsProvider: String = "quad9",
    val customDns: List<String> = emptyList(),
    val schedules: List<Schedule> = emptyList(),
    /** Extra websites the person blocks, with every subdomain. */
    val blockedDomains: List<String> = emptyList(),
) {
    /** Social sites blocked right now: the setup, adjusted by active schedules (blocking wins over opening). */
    fun blockedSitesAt(now: LocalDateTime): Set<String> {
        val active = schedules.filter { it.activeAt(now) }
        val opened = active.filter { it.open }.flatMap { it.sites }.toSet()
        val blocked = active.filter { !it.open }.flatMap { it.sites }.toSet()
        val always = Catalog.sites.filter { it.alwaysBlocked }.map { it.key }
        return (socialSites - opened) + blocked + always
    }

    /**
     * Websites (beyond the lists) blocked right now: the person's own list, plus websites in open schedules
     * outside their windows, plus active block schedules. Blocking wins over opening.
     */
    fun blockedDomainsAt(now: LocalDateTime): Set<String> {
        val live = schedules.filter { !it.paused }
        val active = live.filter { it.activeAt(now) }
        val opened = active.filter { it.open }.flatMap { it.domains }.toSet()
        val blocked = active.filter { !it.open }.flatMap { it.domains }.toSet()
        val limited = live.filter { it.open }.flatMap { it.domains }.toSet()
        return (blockedDomains.toSet() + limited - opened) + blocked
    }

    /** Applies a profile, keeping whatever this build forces on. */
    fun withProfile(profile: Catalog.Profile) = copy(
        categories = profile.categories + Catalog.categories.filter { it.alwaysOn }.map { it.key },
        socialSites = (if (profile.blockAllSocial) Catalog.sites.map { it.key } else emptyList()).toSet() +
            Catalog.sites.filter { it.alwaysBlocked }.map { it.key },
        dnsProvider = profile.dns,
    )

    fun dnsServers(): List<String> =
        if (dnsProvider == "custom") customDns else Catalog.dnsProviders.firstOrNull { it.id == dnsProvider }?.servers.orEmpty()
}

object ConfigStore {
    private fun prefs(context: Context) = context.getSharedPreferences("config", Context.MODE_PRIVATE)

    fun load(context: Context): Config {
        val p = prefs(context)
        return Config(
            socialSites = (p.getStringSet("social", null) ?: Catalog.sites.filter { it.key != "whatsapp" }.map { it.key }.toSet()) +
                Catalog.sites.filter { it.alwaysBlocked }.map { it.key },
            categories = (p.getStringSet("categories", null) ?: Catalog.categories.map { it.key }.toSet()) +
                Catalog.categories.filter { it.alwaysOn }.map { it.key },
            enabled = p.getBoolean("enabled", true),
            blockBrowsers = p.getBoolean("block_browsers", false),
            locked = p.getBoolean("locked", false),
            lockMode = Catalog.forcedLockMode ?: p.getString("lock_mode", null)
                ?: if (p.getBoolean("locked", false)) Catalog.LockMode.ADB else Catalog.LockMode.NONE,
            setupDone = p.getBoolean("setup_done", p.getBoolean("locked", false)),
            whitelist = p.getString("whitelist", "")!!.lines().map { it.trim().lowercase() }.filter { it.isNotEmpty() },
            dnsProvider = p.getString("dns_provider", "quad9")!!,
            customDns = p.getString("custom_dns", "")!!.split(',').map { it.trim() }.filter { it.isNotEmpty() },
            schedules = JSONArray(p.getString("schedules", "[]")).let { a -> (0 until a.length()).map { Schedule.fromJson(a.getJSONObject(it)) } },
            blockedDomains = p.getString("blocked_domains", "")!!.lines().map { it.trim().lowercase() }.filter { it.isNotEmpty() },
        )
    }

    fun save(context: Context, config: Config) {
        prefs(context).edit()
            .putStringSet("social", config.socialSites)
            .putStringSet("categories", config.categories)
            .putBoolean("enabled", config.enabled || config.locked)
            .putBoolean("block_browsers", config.blockBrowsers)
            .putBoolean("locked", config.locked)
            .putString("lock_mode", config.lockMode)
            .putBoolean("setup_done", config.setupDone)
            .putString("whitelist", config.whitelist.joinToString("\n"))
            .putString("dns_provider", config.dnsProvider)
            .putString("custom_dns", config.customDns.joinToString(","))
            .putString("schedules", JSONArray(config.schedules.map { it.toJson() }).toString())
            .putString("blocked_domains", config.blockedDomains.joinToString("\n"))
            .commit()
    }

    fun blockBrowsers(context: Context) = prefs(context).getBoolean("block_browsers", false)

    fun enabled(context: Context) = prefs(context).getBoolean("enabled", true)

    fun hasPassword(context: Context) = prefs(context).contains("password_hash")

    fun setPassword(context: Context, password: String) {
        val salt = Passwords.newSalt()
        prefs(context).edit().putString("password_salt", salt).putString("password_hash", Passwords.hash(password, salt)).commit()
    }

    fun clearPassword(context: Context) {
        prefs(context).edit().remove("password_salt").remove("password_hash").commit()
    }

    /** True when no password is set, or [password] matches it. */
    fun checkPassword(context: Context, password: String?): Boolean {
        val p = prefs(context)
        val hash = p.getString("password_hash", null) ?: return true
        val salt = p.getString("password_salt", null) ?: return false
        return password != null && Passwords.matches(password, salt, hash)
    }
}

object Passwords {
    private const val ITERATIONS = 120_000

    fun newSalt(): String = java.util.Base64.getEncoder().encodeToString(ByteArray(16).also { java.security.SecureRandom().nextBytes(it) })

    fun hash(password: String, salt: String): String {
        val spec = javax.crypto.spec.PBEKeySpec(password.toCharArray(), java.util.Base64.getDecoder().decode(salt), ITERATIONS, 256)
        val key = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return java.util.Base64.getEncoder().encodeToString(key)
    }

    fun matches(password: String, salt: String, expected: String) =
        java.security.MessageDigest.isEqual(hash(password, salt).toByteArray(), expected.toByteArray())
}

/** Turns what someone types ("https://www.YouTube.com/watch?v=1") into a domain ("youtube.com"), or null if it isn't one. */
fun normalizeDomain(input: String): String? {
    val host = input.trim().lowercase()
        .substringAfter("://").substringBefore('/').substringBefore('?').substringBefore('#').substringBefore(':')
        .removePrefix("www.").trimEnd('.')
    return host.takeIf { DOMAIN.matches(it) }
}

private val DOMAIN = Regex("""([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z][a-z0-9-]{1,62}""")

/** App preferences that aren't part of the protected setup, so they never need the lock password. */
object UiPrefs {
    private fun prefs(context: Context) = context.getSharedPreferences("ui", Context.MODE_PRIVATE)

    /** Technical mode: shows domains, DNS, lists and engine details. Off by default. */
    fun technical(context: Context) = prefs(context).getBoolean("technical", false)

    fun setTechnical(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean("technical", on).apply()
    }
}
