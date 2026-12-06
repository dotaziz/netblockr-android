package io.github.dotaziz.netblockr

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.dotaziz.netblockr.ui.ActivityScreen
import io.github.dotaziz.netblockr.ui.Dashboard
import io.github.dotaziz.netblockr.ui.DashboardActions
import io.github.dotaziz.netblockr.ui.DashboardData
import io.github.dotaziz.netblockr.ui.NetBlockrTheme
import io.github.dotaziz.netblockr.ui.Protections
import io.github.dotaziz.netblockr.ui.SetupFlow

class MainActivity : ComponentActivity(), DashboardActions {
    // Bumped on resume and after system screens, so the UI re-reads protection state.
    private var refresh by mutableIntStateOf(0)
    private var editing by mutableStateOf(false)

    private val vpnConsent = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        FilterVpnService.ensureRunning(this)
        refresh++
    }

    private val adminConsent = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { refresh++ }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            NetBlockrTheme {
                Surface {
                    @Suppress("UNUSED_EXPRESSION") refresh
                    var showActivity by remember { mutableStateOf(false) }
                    val config = ConfigStore.load(this)
                    val protections = Protections.check(this)
                    when {
                        showActivity -> {
                            BackHandler { showActivity = false }
                            ActivityScreen(ActivityLog.recent(this, 500)) { showActivity = false }
                        }
                        editing || !config.setupDone -> SetupFlow(
                            config, protections, ConfigStore.hasPassword(this), this,
                            onCancel = if (config.setupDone) ({ editing = false }) else null,
                        )
                        else -> Dashboard(
                            DashboardData(config, protections, Rules.current?.size ?: 0, Lists.lastUpdated(this), ActivityLog.recent(this, 500)),
                            this,
                        ) { showActivity = true }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        FilterVpnService.ensureRunning(this)
        refresh++
    }

    override fun allowVpn() {
        val consent = VpnService.prepare(this)
        if (consent != null) vpnConsent.launch(consent) else FilterVpnService.ensureRunning(this).also { refresh++ }
    }

    override fun openGuardSettings() = startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))

    override fun allowAdmin() {
        adminConsent.launch(Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, ComponentName(this@MainActivity, AdminReceiver::class.java))
            putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Stops NetBlockr being uninstalled from the phone. It can still be removed from a computer over ADB.")
        })
    }

    override fun openVpnSettings() = startActivity(Intent(Settings.ACTION_VPN_SETTINGS))

    override fun save(config: Config, password: String) {
        if (config.lockMode == Catalog.LockMode.NONE) ConfigStore.clearPassword(this)
        else if (password.isNotEmpty()) ConfigStore.setPassword(this, password)
        ConfigStore.save(this, config)
        ActivityLog.add(this, "setup", if (config.locked) "Setup saved and locked" else "Setup saved")
        Lists.applyAsync(this)
        FilterVpnService.sync(this)
        Toast.makeText(this, if (config.locked) "NetBlockr is locked" else "Setup saved", Toast.LENGTH_SHORT).show()
        editing = false
        refresh++
    }

    override fun setEnabled(on: Boolean) {
        val config = ConfigStore.load(this)
        if (config.locked) return
        ConfigStore.save(this, config.copy(enabled = on))
        ActivityLog.add(this, "setup", if (on) "Protection switched on" else "Protection switched off")
        if (on) allowVpn() else FilterVpnService.stop(this)
        refresh++
    }

    override fun editSetup() {
        if (!ConfigStore.load(this).locked) editing = true
    }

    override fun lockNow() {
        val config = ConfigStore.load(this)
        if (config.lockMode == Catalog.LockMode.NONE) return
        ConfigStore.save(this, config.copy(locked = true, enabled = true))
        ActivityLog.add(this, "setup", "Setup locked")
        FilterVpnService.sync(this)
        refresh++
    }

    override fun unlock(password: String): Boolean {
        val config = ConfigStore.load(this)
        if (config.lockMode != Catalog.LockMode.PASSWORD || !ConfigStore.hasPassword(this)) return false
        if (!ConfigStore.checkPassword(this, password)) {
            ActivityLog.add(this, "setup", "Wrong password entered")
            return false
        }
        ConfigStore.save(this, config.copy(locked = false))
        ActivityLog.add(this, "setup", "Unlocked with password")
        refresh++
        return true
    }
}
