package io.github.dotaziz.netblockr.ui

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.net.VpnService
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.dotaziz.netblockr.AdminReceiver
import io.github.dotaziz.netblockr.BlockerService
import io.github.dotaziz.netblockr.FilterVpnService
import io.github.dotaziz.netblockr.R
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation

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

/** The brand gradient: NetBlockr maroon into a deeper wine. */
val BrandBrush = Brush.linearGradient(listOf(Color(0xFF9E1B1B), Color(0xFF800000), Color(0xFF4A0000)))

/** Maroon brand panel with the logo and wordmark, used at the top of the main screens. */
@Composable
fun BrandHeader(subtitle: String, modifier: Modifier = Modifier, large: Boolean = false, trailing: @Composable () -> Unit = {}) {
    Box(
        modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)).background(BrandBrush)
            .statusBarsPadding().padding(horizontal = 24.dp, vertical = if (large) 40.dp else 20.dp),
    ) {
        if (large) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(shape = CircleShape, color = Color.White, modifier = Modifier.size(112.dp)) {
                    Box(contentAlignment = Alignment.Center) { Logo(72.dp, Color(0xFF800000)) }
                }
                Text("NetBlockr", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = Color.White)
                Text(subtitle, style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = Color.White, modifier = Modifier.size(44.dp)) {
                    Box(contentAlignment = Alignment.Center) { Logo(28.dp, Color(0xFF800000)) }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("NetBlockr", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
                }
                trailing()
            }
        }
    }
}

@Composable
fun SectionCard(title: String?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            title?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
            content()
        }
    }
}

/** A requirement with its state and, when missing, a button to fix it. */
@Composable
fun RequirementRow(title: String, description: String, done: Boolean, action: String?, onAction: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = CircleShape,
            color = if (done) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                if (done) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                contentDescription = if (done) "Done" else "Needed",
                tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(8.dp),
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!done && action != null) {
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(onClick = onAction) { Text(action) }
        }
    }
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
        icon = { Icon(Icons.Filled.Lock, contentDescription = null) },
        title = { Text("Unlock NetBlockr") },
        text = { PasswordField(password, { password = it; wrong = false }, "Password", if (wrong) "Wrong password" else null) },
        confirmButton = { PillButton("Unlock", { wrong = !onSubmit(password) }, enabled = password.isNotEmpty(), compact = true) },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
