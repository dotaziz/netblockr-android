package io.github.dotaziz.netblockr

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.time.LocalDateTime
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** A DNS-only VPN: just DNS (and encrypted-DNS servers) is routed through it; other traffic is untouched. */
class FilterVpnService : VpnService() {
    private var tunnel: ParcelFileDescriptor? = null
    private var reader: Thread? = null
    private val lookups = Executors.newFixedThreadPool(8)
    private val updates = Executors.newSingleThreadScheduledExecutor()
    private val timers = mutableListOf<ScheduledFuture<*>>()
    @Volatile private var servers: List<InetAddress> = emptyList()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Always-on VPN and boot can start the service while protection is switched off.
        if (intent?.action == ACTION_STOP || !ConfigStore.enabled(this)) {
            if (running) ActivityLog.add(this, "filter", "Filter stopped")
            shutdown()
            stopSelf()
            return START_NOT_STICKY
        }
        synchronized(this) {
            if (reader == null) reader = thread(name = "dns-filter") { serve() }
        }
        return START_STICKY
    }

    private fun serve() {
        try {
            val rules = Rules.current ?: Rules.reload(this)
            Log.i(TAG, "Filtering with ${rules.size} blocked domains")
            val builder = Builder()
                .setSession(getString(R.string.app_name))
                .setBlocking(true)
                .addAddress(TUN_V4, 32)
                .addAddress(TUN_V6, 128)
                .addDnsServer(DNS_V4)
                .addDnsServer(DNS_V6)
                .addRoute(DNS_V4, 32)
                .addRoute(DNS_V6, 128)
                .addDisallowedApplication(packageName)
            Rules.ENCRYPTED_DNS_IPS.forEach { builder.addRoute(it, if (':' in it) 128 else 32) }
            val fd = builder.establish() ?: return // VPN permission not granted
            tunnel = fd
            running = true
            alwaysOn = Build.VERSION.SDK_INT >= 29 && isAlwaysOn
            ActivityLog.add(this, "filter", "Filter started with ${rules.size} domains blocked")
            servers = upstreamServers()
            synchronized(timers) {
                timers += updates.scheduleWithFixedDelay(::refreshLists, 0, 360, TimeUnit.MINUTES)
                timers += updates.scheduleWithFixedDelay(::applySchedules, 1, 1, TimeUnit.MINUTES)
            }
            val input = FileInputStream(fd.fileDescriptor)
            val output = FileOutputStream(fd.fileDescriptor)
            val buffer = ByteArray(32767)
            while (true) {
                val length = input.read(buffer)
                if (length < 0) break
                val datagram = DnsDatagram.parse(buffer, length) ?: continue // drops traffic to encrypted-DNS IPs
                lookups.execute { answer(datagram, output) }
            }
        } catch (e: Exception) {
            if (running) Log.e(TAG, "Filter stopped", e)
        } finally {
            shutdown()
        }
    }

    private fun answer(datagram: DnsDatagram, output: FileOutputStream) {
        val query = datagram.payload
        val question = Dns.question(query) ?: return
        val rules = Rules.current ?: return
        val reply = runCatching {
            when (val verdict = rules.verdict(question.name)) {
                is Verdict.Block -> {
                    ActivityLog.blocked(this, question.name, verdict.reason)
                    Dns.reply(query, question, Dns.RCODE_OK, listOfNotNull(BLOCKED_ADDRESS[question.type]))
                }
                Verdict.Pass -> upstream(query)
                is Verdict.Rewrite ->
                    if (question.type == Dns.TYPE_A || question.type == Dns.TYPE_AAAA) {
                        val records = Dns.answers(upstream(Dns.query(verdict.target, question.type)), question.type)
                        Dns.reply(query, question, Dns.RCODE_OK, records)
                    } else {
                        Dns.reply(query, question, Dns.RCODE_OK) // no HTTPS/SVCB hints pointing past safe search
                    }
            }
        }.getOrElse {
            Log.w(TAG, "Lookup failed for ${question.name}", it)
            return
        }
        val packet = datagram.reply(reply)
        synchronized(output) { runCatching { output.write(packet) } }
    }

    // A scheduled task that throws is silently cancelled, so failures are caught and logged.
    private fun refreshLists() {
        runCatching { if (Lists.refresh(this)) Rules.reload(this) }
            .onFailure { Log.e(TAG, "List refresh failed", it); ActivityLog.add(this, "lists", "List update failed: ${it.message}") }
    }

    private fun applySchedules() {
        runCatching {
            servers = upstreamServers()
            val rules = Rules.current ?: return
            val before = rules.blockedSites
            if (rules.applySchedule(ConfigStore.load(this), LocalDateTime.now())) {
                val labels = { keys: Set<String> -> keys.mapNotNull { Catalog.site(it)?.label }.joinToString() }
                val opened = before - rules.blockedSites
                val closed = rules.blockedSites - before
                if (opened.isNotEmpty()) ActivityLog.add(this, "schedule", "Opened ${labels(opened)}")
                if (closed.isNotEmpty()) ActivityLog.add(this, "schedule", "Blocked ${labels(closed)}")
            }
        }.onFailure { Log.e(TAG, "Schedule check failed", it) }
    }

    /** The chosen provider's servers; System Default uses the network's own DNS. Quad9 if none are known. */
    private fun upstreamServers(): List<InetAddress> {
        val config = ConfigStore.load(this)
        val servers = if (config.dnsProvider == "system") {
            val connectivity = getSystemService(ConnectivityManager::class.java)
            // This app is excluded from its own VPN, so its active network is the real one.
            connectivity.getLinkProperties(connectivity.activeNetwork)?.dnsServers.orEmpty()
        } else {
            config.dnsServers().mapNotNull { runCatching { InetAddress.getByName(it) }.getOrNull() }
        }
        return servers.ifEmpty { FALLBACK_UPSTREAMS.map { InetAddress.getByName(it) } }
    }

    private fun upstream(query: ByteArray): ByteArray {
        var failure: Exception? = null
        // Quad9 backs up the chosen provider, so a provider outage doesn't take browsing down.
        val fallback = FALLBACK_UPSTREAMS.map { InetAddress.getByName(it) }
        for (server in (servers.ifEmpty { upstreamServers() } + fallback).distinct()) {
            try {
                DatagramSocket().use { socket ->
                    protect(socket)
                    socket.soTimeout = 3000
                    socket.send(DatagramPacket(query, query.size, server, 53))
                    val buffer = ByteArray(4096)
                    val response = DatagramPacket(buffer, buffer.size)
                    socket.receive(response)
                    return buffer.copyOf(response.length)
                }
            } catch (e: Exception) {
                failure = e
            }
        }
        throw failure ?: IllegalStateException("No upstream DNS")
    }

    private fun shutdown() {
        running = false
        synchronized(timers) { timers.forEach { it.cancel(false) }; timers.clear() }
        runCatching { tunnel?.close() }
        tunnel = null
        synchronized(this) { reader = null }
    }

    override fun onRevoke() {
        shutdown()
        super.onRevoke()
    }

    override fun onDestroy() {
        shutdown()
        lookups.shutdownNow()
        updates.shutdownNow()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "NetBlockr"
        private const val TUN_V4 = "10.111.222.1"
        private const val DNS_V4 = "10.111.222.2"
        private const val TUN_V6 = "fd00:6e6f:6272::1"
        private const val DNS_V6 = "fd00:6e6f:6272::2"
        private const val ACTION_STOP = "io.github.dotaziz.netblockr.STOP"
        private val FALLBACK_UPSTREAMS = listOf("9.9.9.9", "149.112.112.112")

        // Blocked names point nowhere, like 0.0.0.0 entries in a hosts file; other record types get no answer.
        private val BLOCKED_ADDRESS = mapOf(Dns.TYPE_A to ByteArray(4), Dns.TYPE_AAAA to ByteArray(16))

        @Volatile var running = false
            private set

        @Volatile var alwaysOn = false
            private set

        /** Starts the filter if the VPN permission has been granted. */
        fun ensureRunning(context: Context) {
            if (running || !ConfigStore.enabled(context) || prepare(context) != null) return
            runCatching { context.startService(Intent(context, FilterVpnService::class.java)) }
                .onFailure { Log.w(TAG, "Could not start filter", it) }
        }

        fun stop(context: Context) {
            if (!running) return
            runCatching { context.startService(Intent(context, FilterVpnService::class.java).setAction(ACTION_STOP)) }
                .onFailure { Log.w(TAG, "Could not stop filter", it) }
        }

        /** Starts or stops the filter to match the saved on/off state. */
        fun sync(context: Context) = if (ConfigStore.enabled(context)) ensureRunning(context) else stop(context)
    }
}
