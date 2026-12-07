package io.github.dotaziz.netblockr

import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/** ADB-only control: guarded by the DUMP permission, which only the ADB shell holds. */
class ControlReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        var config = ConfigStore.load(context)
        if (intent.getBooleanExtra("log", false)) {
            resultData = ActivityLog.recent(context, 40).joinToString("\n") {
                "${java.text.DateFormat.getDateTimeInstance().format(it.time)}  ${it.type}  ${it.message}"
            }
            return
        }
        // Loosening a locked setup needs the password, when one is set. Tightening never does.
        val loosens = intent.getBooleanExtra("release", false) ||
            (intent.hasExtra("locked") && !intent.getBooleanExtra("locked", true)) ||
            (intent.hasExtra("enabled") && !intent.getBooleanExtra("enabled", true)) ||
            (intent.hasExtra("block_browsers") && !intent.getBooleanExtra("block_browsers", false))
        if (loosens && config.locked && !ConfigStore.checkPassword(context, intent.getStringExtra("password"))) {
            ActivityLog.add(context, "setup", "ADB change refused: wrong or missing password")
            resultData = "error=wrong_password"
            return
        }
        if (intent.hasExtra("block_browsers")) config = config.copy(blockBrowsers = intent.getBooleanExtra("block_browsers", false))
        if (intent.hasExtra("locked")) {
            config = config.copy(locked = intent.getBooleanExtra("locked", true))
            ActivityLog.add(context, "setup", if (config.locked) "Setup locked over ADB" else "Setup unlocked over ADB")
        }
        if (intent.hasExtra("enabled")) {
            // A locked setup is always on, so switching off also unlocks it.
            val on = intent.getBooleanExtra("enabled", true)
            config = config.copy(enabled = on, locked = config.locked && on)
            ActivityLog.add(context, "setup", if (on) "Protection switched on over ADB" else "Protection switched off over ADB")
        }
        ConfigStore.save(context, config)
        if (intent.getBooleanExtra("release", false)) {
            // Dropping its own device admin is what lets `adb uninstall` remove the app.
            context.getSystemService(DevicePolicyManager::class.java)
                .removeActiveAdmin(ComponentName(context, AdminReceiver::class.java))
            ActivityLog.add(context, "setup", "Released for removal over ADB")
        }
        FilterVpnService.sync(context)
        resultData = "locked=${config.locked} lock_mode=${config.lockMode} enabled=${config.enabled || config.locked} " +
            "password=${ConfigStore.hasPassword(context)} block_browsers=${config.blockBrowsers} " +
            "filter_running=${FilterVpnService.running} blocked_domains=${Rules.current?.size ?: 0} " +
            "categories=${Catalog.listName(config.categories)} social=${config.socialSites.sorted().joinToString(",")} " +
            "blocked_now=${Rules.current?.blockedSites?.sorted()?.joinToString(",")} dns=${config.dnsProvider} " +
            "whitelist=${config.whitelist.joinToString(",")} own_blocked=${config.blockedDomains.joinToString(",")} schedules=${config.schedules.size}"
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = FilterVpnService.ensureRunning(context)
}

/**
 * Opens NetBlockr from the dialer code. Starting an activity from the background is allowed
 * because the guard is a bound accessibility service.
 */
class SecretCodeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        runCatching {
            context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { android.util.Log.w("NetBlockr", "Could not open from the dialer code", it) }
    }
}
