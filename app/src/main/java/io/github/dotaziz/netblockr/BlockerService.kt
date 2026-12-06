package io.github.dotaziz.netblockr

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast

class BlockerService : AccessibilityService() {
    private val verdicts = HashMap<String, Boolean>()
    private var lastToast = 0L

    private var lastFilterCheck = 0L

    // Screens that can uninstall, deactivate or switch off NetBlockr live in these packages.
    private val guardedPackages = setOf(
        "com.android.settings",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.google.android.permissioncontroller",
    )

    // A screen naming NetBlockr together with one of these controls could disable it.
    private val tamperControls = listOf(
        "Uninstall", "Archive", "Deactivate", "Deactivate this device admin app", "Deactivate & uninstall", "Force stop",
        "Use NetBlockr", "Turn off", "Clear storage", "Clear data", "Forget", "Forget VPN", "Disconnect", "Always-on VPN",
    )

    // Private DNS in strict mode would send lookups past the filter.
    private val tamperScreens = listOf("Private DNS provider hostname")

    // With a schedule that opens sites, changing the clock would open them early.
    private val clockScreens = listOf("Set time automatically", "Set time zone automatically")

    private val packageChanges = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = verdicts.clear()
    }

    override fun onServiceConnected() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(packageChanges, filter, RECEIVER_NOT_EXPORTED)
        else registerReceiver(packageChanges, filter)
        FilterVpnService.ensureRunning(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        // A crash would unbind the service and drop every protection, so log and carry on.
        runCatching { handle(event) }.onFailure { Log.e("NetBlockr", "Event handling failed", it) }
    }

    private fun handle(event: AccessibilityEvent) {
        keepFilterRunning()
        val pkg = event.packageName?.toString() ?: return
        val windowChanged = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        when {
            pkg in guardedPackages || (pkg == "com.android.systemui" && windowChanged) ->
                if (isTamperScreen()) block("NetBlockr can only be changed over ADB")
            windowChanged && ConfigStore.blockBrowsers(this) &&
                verdicts.getOrPut(pkg) { Browsers.isBrowser(packageManager, pkg) } -> block("Browsers are blocked")
        }
    }

    private fun keepFilterRunning() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastFilterCheck < 30_000) return
        lastFilterCheck = now
        FilterVpnService.ensureRunning(this)
    }

    /** Only once the setup is locked: before that, setup itself needs some of these screens. */
    private fun isTamperScreen(): Boolean {
        val config = ConfigStore.load(this)
        if (!config.locked) return false
        val labels = screenLabels()
        if (labels.isEmpty()) return false
        fun contains(text: String) = labels.any { it.contains(text, ignoreCase = true) }
        if (tamperScreens.any(::contains)) return true
        if (config.schedules.any { it.open } && clockScreens.any(::contains)) return true
        // Exact labels, so pages that merely mention NetBlockr (like the VPN summary) stay usable.
        return contains(getString(R.string.app_name)) && tamperControls.any { control -> labels.any { it.equals(control, ignoreCase = true) } }
    }

    /**
     * Every text and description on screen, found by walking the tree. findAccessibilityNodeInfosByText
     * returns nothing in Compose screens, which newer Settings pages like App info are built with.
     */
    private fun screenLabels(): List<String> {
        val labels = ArrayList<String>()
        val pending = ArrayDeque<AccessibilityNodeInfo>()
        rootInActiveWindow?.let(pending::add)
        var visited = 0
        while (pending.isNotEmpty() && visited < MAX_NODES) {
            val node = pending.removeFirst()
            visited++
            node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let(labels::add)
            node.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let(labels::add)
            for (i in 0 until node.childCount) node.getChild(i)?.let(pending::add)
        }
        return labels
    }

    private fun block(message: String) {
        performGlobalAction(GLOBAL_ACTION_HOME)
        val now = SystemClock.elapsedRealtime()
        if (now - lastToast > 3000) {
            lastToast = now
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onInterrupt() = Unit

    private companion object {
        const val MAX_NODES = 1500
    }

    override fun onDestroy() {
        unregisterReceiver(packageChanges)
        super.onDestroy()
    }
}
