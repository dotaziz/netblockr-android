package io.github.dotaziz.netblockr.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.dotaziz.netblockr.Catalog
import io.github.dotaziz.netblockr.Schedule

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScheduleEditor(onDismiss: () -> Unit, onAdd: (Schedule) -> Unit) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var open by remember { mutableStateOf(true) }
    var sites by remember { mutableStateOf(emptySet<String>()) }
    var days by remember { mutableStateOf(Catalog.days.take(5).toSet()) }
    var start by remember { mutableIntStateOf(19 * 60) }
    var end by remember { mutableIntStateOf(20 * 60) }
    val valid = sites.isNotEmpty() && days.isNotEmpty() && start != end

    fun pick(initial: Int, set: (Int) -> Unit) =
        TimePickerDialog(context, { _, h, m -> set(h * 60 + m) }, initial / 60, initial % 60, true).show()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New schedule") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, placeholder = { Text("Evening LinkedIn") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(open, { open = true }, SegmentedButtonDefaults.itemShape(0, 2)) { Text("Open") }
                    SegmentedButton(!open, { open = false }, SegmentedButtonDefaults.itemShape(1, 2)) { Text("Block") }
                }
                Text("Sites", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Catalog.sites.filter { !it.alwaysBlocked }.forEach { site ->
                        FilterChip(site.key in sites, { sites = if (site.key in sites) sites - site.key else sites + site.key }, label = { Text(site.label.substringBefore(" (")) })
                    }
                }
                Text("Days", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Catalog.days.forEach { day ->
                        FilterChip(day in days, { days = if (day in days) days - day else days + day }, label = { Text(day.replaceFirstChar(Char::uppercase)) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton({ pick(start) { start = it } }, Modifier.weight(1f)) { Text("From ${time(start)}") }
                    OutlinedButton({ pick(end) { end = it } }, Modifier.weight(1f)) { Text("Until ${time(end)}") }
                }
                if (end < start) Text("Runs overnight, ending the next day.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                onAdd(Schedule(name.trim().ifEmpty { if (open) "Open window" else "Block window" }, start, end, days, open, sites))
            }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
