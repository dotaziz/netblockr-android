package io.github.dotaziz.netblockr.ui

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.net.VpnService
import android.provider.Settings
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import io.github.dotaziz.netblockr.AdminReceiver
import io.github.dotaziz.netblockr.BlockerService
import io.github.dotaziz.netblockr.FilterVpnService
import io.github.dotaziz.netblockr.R

/** What NetBlockr needs from the system, checked fresh on every resume. */
data class Protections(val vpn: Boolean, val filter: Boolean, val guard: Boolean, val admin: Boolean, val alwaysOn: Boolean) {
    /** Filtering always; the guard and uninstall protection only matter once the setup is locked. */
    fun complete(locked: Boolean) = vpn && filter && (!locked || (guard && admin))

    companion object {
        fun check(context: Context) = Protections(
            vpn = VpnService.prepare(context) == null,
            filter = FilterVpnService.running,
            guard = guardEnabled(context),
            admin = context.getSystemService(DevicePolicyManager::class.java)
                .isAdminActive(ComponentName(context, AdminReceiver::class.java)),
            alwaysOn = FilterVpnService.alwaysOn,
        )

        private fun guardEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            val self = ComponentName(context, BlockerService::class.java)
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == self }
        }
    }
}

@Composable
fun Logo(size: Dp, tint: Color = MaterialTheme.colorScheme.primary) {
    Icon(painterResource(R.drawable.ic_logo), contentDescription = "NetBlockr logo", tint = tint, modifier = Modifier.size(size))
}

fun time(minute: Int) = "%02d:%02d".format(minute / 60, minute % 60)

@Composable
fun PasswordField(value: String, onChange: (String) -> Unit, label: String, error: String? = null) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        isError = error != null, supportingText = error?.let { { Text(it) } },
        shape = MaterialTheme.shapes.medium,
    )
}

/** Asks for the lock password. [onSubmit] returns false when it's wrong. */
@Composable
fun PasswordDialog(onDismiss: () -> Unit, onSubmit: (String) -> Boolean) {
    var password by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
        title = { Text("Unlock NetBlockr") },
        text = { PasswordField(password, { password = it; wrong = false }, "Password", if (wrong) "Wrong password" else null) },
        confirmButton = { PillButton("Unlock", { wrong = !onSubmit(password) }, enabled = password.isNotEmpty(), compact = true) },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
