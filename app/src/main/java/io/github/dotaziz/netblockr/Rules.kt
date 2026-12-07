package io.github.dotaziz.netblockr

import android.content.Context
import android.util.Log
import java.io.BufferedReader
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

sealed interface Verdict {
    data object Pass : Verdict
    data class Block(val reason: String) : Verdict
    data class Rewrite(val target: String) : Verdict
}

/**
 * Order: encrypted DNS and always-blocked sites, then safe search, then the whitelist and open sites'
 * exceptions, then the StevenBlack list and the social sites blocked right now.
 */
class Rules(
    private val blocked: LongArray,
    private val siteLists: Map<String, LongArray>,
    private val whitelist: Set<String>,
    private val whitelistGlobs: List<Regex>,
) {
    val size get() = blocked.size + siteLists.filterKeys { it in blockedSites }.values.sumOf { it.size }

    @Volatile var blockedSites: Set<String> = emptySet()
        private set

    /** The person's own websites blocked right now (own list and schedules), matched with subdomains. */
    @Volatile var blockedDomains: Set<String> = emptySet()
        private set

    @Volatile private var openExceptions: Pair<Set<String>, List<Regex>> = emptySet<String>() to emptyList()

    /** Applies the setup and schedules for [now]; returns whether the blocked sites changed. */
    fun applySchedule(config: Config, now: java.time.LocalDateTime): Boolean {
        val sites = config.blockedSitesAt(now)
        val domains = config.blockedDomainsAt(now)
        if (sites == blockedSites && domains == blockedDomains) return false
        blockedDomains = domains
        val (globs, names) = Catalog.sites.filter { it.key !in sites }.flatMap { it.allowWhenOpen }.partition { '*' in it }
        openExceptions = names.toSet() to globs.map(::globRegex)
        blockedSites = sites
        return true
    }

    fun verdict(name: String): Verdict {
        val names = withParents(name)
        if (names.any { it in ENCRYPTED_DNS_HOSTS }) return Verdict.Block(ENCRYPTED_DNS)
        if (names.any { it in Catalog.alwaysBlockedDomains }) return Verdict.Block(ALWAYS)
        safeSearchTarget(name)?.let { return Verdict.Rewrite(it) }
        if (names.any { it in blockedDomains }) return Verdict.Block(OWN_LIST)
        if (names.any { it in whitelist } || whitelistGlobs.any { it.matches(name) }) return Verdict.Pass
        val (openNames, openGlobs) = openExceptions
        if (names.any { it in openNames } || openGlobs.any { it.matches(name) }) return Verdict.Pass
        val h = hash(name)
        if (blocked.binarySearch(h) >= 0) return Verdict.Block(MAIN_LIST)
        for (site in blockedSites) {
            if ((siteLists[site] ?: continue).binarySearch(h) >= 0) return Verdict.Block(Catalog.site(site)?.label ?: site)
        }
        return Verdict.Pass
    }

    companion object {
        @Volatile var current: Rules? = null
            private set

        /** Block reasons, as logged. Sites from the social list log their label instead. */
        const val OWN_LIST = "your list"
        const val MAIN_LIST = "StevenBlack list"
        const val ENCRYPTED_DNS = "encrypted DNS"
        const val ALWAYS = "always blocked"

        // Browsers' built-in encrypted DNS would skip this filter. Blocking these hosts
        // (and the canary Firefox checks) makes them fall back to system DNS.
        private val ENCRYPTED_DNS_HOSTS = setOf(
            "use-application-dns.net", "dns.google", "dns.google.com", "dns64.dns.google",
            "cloudflare-dns.com", "one.one.one.one", "1dot1dot1dot1.cloudflare-dns.com",
            "dns.quad9.net", "dns9.quad9.net", "dns10.quad9.net", "dns11.quad9.net",
            "doh.opendns.com", "dns.opendns.com", "dns.nextdns.io", "doh.cleanbrowsing.org",
            "dns.adguard.com", "dns.adguard-dns.com", "doh.dns.sb", "dns.mullvad.net",
            "dns.controld.com", "freedns.controld.com", "doh.libredns.gr", "ordns.he.net",
            "dns.alidns.com", "doh.pub", "dns.twnic.tw", "doh.ffmuc.net", "dns.digitale-gesellschaft.ch",
        )

        // Their IP literals are routed into the tunnel and dropped, so "https://1.1.1.1/dns-query" fails too.
        val ENCRYPTED_DNS_IPS = listOf(
            "1.1.1.1", "1.0.0.1", "1.1.1.2", "1.0.0.2", "1.1.1.3", "1.0.0.3",
            "8.8.8.8", "8.8.4.4", "9.9.9.9", "149.112.112.112", "9.9.9.10", "9.9.9.11",
            "208.67.222.222", "208.67.220.220", "94.140.14.14", "94.140.15.15",
            "45.90.28.0", "45.90.30.0", "76.76.2.0", "76.76.10.0", "194.242.2.2", "185.222.222.222",
            "2606:4700:4700::1111", "2606:4700:4700::1001", "2001:4860:4860::8888", "2001:4860:4860::8844",
            "2620:fe::fe", "2620:fe::9", "2620:119:35::35", "2620:119:53::53",
        )

        private val GOOGLE = Regex("""(www\.)?google\.(com|[a-z]{2,3}|co\.[a-z]{2}|com\.[a-z]{2})""")
        private val LOCAL_NAMES = setOf("0.0.0.0", "localhost", "localhost.localdomain", "local", "broadcasthost")

        private fun safeSearchTarget(name: String) = when {
            GOOGLE.matches(name) -> "forcesafesearch.google.com"
            name == "bing.com" || name == "www.bing.com" -> "strict.bing.com"
            name in setOf("duckduckgo.com", "www.duckduckgo.com", "start.duckduckgo.com") -> "safe.duckduckgo.com"
            else -> null
        }

        private fun withParents(name: String) = generateSequence(name) { it.substringAfter('.', "").ifEmpty { null } }.toList()

        internal fun hash(name: String): Long {
            var h = -0x340d631b7bdddcdbL // FNV-1a 64
            for (c in name) { h = h xor c.code.toLong(); h *= 0x100000001b3L }
            return h
        }

        /** The domain of a hosts-file line pointing at 0.0.0.0 or 127.0.0.1, or null. */
        private fun hostsEntry(line: String): String? {
            val rest = when {
                line.startsWith("0.0.0.0 ") -> line.substring(8)
                line.startsWith("127.0.0.1 ") -> line.substring(10)
                else -> return null
            }
            val domain = rest.trim().substringBefore(' ').substringBefore('\t').substringBefore('#').lowercase()
            return domain.takeIf { it.isNotEmpty() && it !in LOCAL_NAMES }
        }

        private fun globRegex(glob: String) = Regex(glob.replace(".", "\\.").replace("*", "[^.]*"))

        private fun HashSet<Long>.toSortedArray() = toLongArray().also { it.sort() }

        fun build(context: Context, config: Config): Rules {
            val base = HashSet<Long>(400_000)
            Lists.mainReader(context, Catalog.listName(config.categories))?.useLines { lines -> lines.forEach { line -> hostsEntry(line)?.let { base += hash(it) } } }
            // Every site is loaded, so schedules can switch sites on and off without a rebuild.
            val sites = HashMap<String, HashSet<Long>>()
            Lists.reader(context, "social")?.useLines { lines ->
                var site: Catalog.Site? = null
                lines.forEach { line ->
                    if (line.startsWith("# ")) Catalog.siteForSection(line)?.let { site = it }
                    else site?.let { s -> hostsEntry(line)?.let { sites.getOrPut(s.key) { HashSet() } += hash(it) } }
                }
            }
            val (globs, names) = config.whitelist.partition { '*' in it }
            return Rules(base.toSortedArray(), sites.mapValues { it.value.toSortedArray() }, names.toSet(), globs.map(::globRegex))
                .also { it.applySchedule(config, java.time.LocalDateTime.now()) }
        }

        fun reload(context: Context): Rules = build(context, ConfigStore.load(context)).also { current = it }
    }
}

/**
 * StevenBlack lists. The main list is the one variant matching the chosen categories ("unified" is ads and
 * malware only); "social" is split into per-site sections. Downloaded on first start and weekly after that.
 */
object Lists {
    private const val REPO = "https://raw.githubusercontent.com/StevenBlack/hosts/master/"
    private const val MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000

    private fun url(name: String) = when (name) {
        "unified" -> REPO + "hosts"
        "social" -> REPO + "extensions/social/sinfonietta/hosts"
        else -> REPO + "alternates/$name/hosts"
    }

    private fun dir(context: Context) = File(context.filesDir, "lists")

    private fun file(context: Context, name: String) = File(dir(context), name)

    fun reader(context: Context, name: String): BufferedReader? =
        file(context, name).takeIf { it.exists() }?.bufferedReader()
            ?: runCatching { context.assets.open("lists/$name").bufferedReader() }.getOrNull()

    /** The chosen main list, or while it downloads, the newest other main list already on the phone. */
    fun mainReader(context: Context, name: String): BufferedReader? =
        reader(context, name) ?: dir(context).listFiles().orEmpty()
            .filter { it.isFile && it.name != "social" && !it.name.endsWith(".tmp") }
            .maxByOrNull { it.lastModified() }?.bufferedReader()
            ?: reader(context, "unified")

    fun lastUpdated(context: Context) = file(context, Catalog.listName(ConfigStore.load(context).categories)).lastModified()

    /** Downloads the lists the setup needs when missing or stale, keeping the current copy if a download looks wrong. */
    fun refresh(context: Context, force: Boolean = false): Boolean {
        val needed = listOf(Catalog.listName(ConfigStore.load(context).categories), "social")
        var changed = false
        for (name in needed) {
            val target = file(context, name)
            if (!force && System.currentTimeMillis() - target.lastModified() < MAX_AGE_MS) continue
            dir(context).mkdirs()
            val tmp = File(target.path + ".tmp")
            try {
                val connection = URL(url(name)).openConnection() as HttpURLConnection
                connection.connectTimeout = 30_000
                connection.readTimeout = 120_000
                connection.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
                val (entries, genuine) = tmp.bufferedReader().useLines { lines ->
                    var count = 0
                    var marker = false
                    lines.forEach {
                        if (it.startsWith("0.0.0.0 ") || it.startsWith("127.0.0.1 ")) count++
                        else if ("StevenBlack" in it || "Social media hosts" in it) marker = true
                    }
                    count to marker
                }
                val minimum = if (name == "social") 1_000 else 50_000
                check(entries >= minimum && genuine) { "download looks wrong ($entries entries)" }
                tmp.renameTo(target)
                changed = true
                Log.i("NetBlockr", "Updated list $name: $entries entries")
                ActivityLog.add(context, "list", "Updated ${if (name == "social") "social list" else "StevenBlack list ($name)"}: $entries entries")
            } catch (e: Exception) {
                Log.w("NetBlockr", "Could not update list $name, keeping current copy", e)
                tmp.delete()
            }
        }
        // Variants for categories no longer chosen just take up space.
        if (file(context, needed.first()).exists()) {
            dir(context).listFiles()?.filter { it.name !in needed && !it.name.endsWith(".tmp") }?.forEach { it.delete() }
        }
        return changed
    }

    /** Refresh lists in the background and apply the current setup. */
    fun applyAsync(context: Context, force: Boolean = false) {
        val app = context.applicationContext
        Thread {
            runCatching {
                Rules.reload(app)
                if (refresh(app, force)) Rules.reload(app)
            }.onFailure { Log.e("NetBlockr", "Applying setup failed", it) }
        }.start()
    }
}
