package com.objectives.tracker

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
private fun Section(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = Orange, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Text(body, color = Dim, fontSize = 13.sp, lineHeight = 19.sp)
    }
}

@Composable
fun HelpDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        title = { Text("How EMBER works", color = Orange) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Section(
                    "The idea",
                    "EMBER keeps your deadlines, study time and shopping in one place. The closer a deadline gets, the harder EMBER nudges you. It works fully offline and nothing leaves your phone."
                )
                Section(
                    "Reminders tab",
                    "Tap + to add an exam, quiz, assignment, presentation or personal goal. Pick the exact date and time, optionally add a note (room, chapters) and a repeat (daily, weekly, monthly).\n\n" +
                        "Tap a card to edit it. Tick it when finished. The arrow icon shares it with a classmate. Use the chips on top to filter by type."
                )
                Section(
                    "How the reminders escalate",
                    "• 7 days or more left: 2 notifications a day.\n" +
                        "• 3 to 7 days left: 4 notifications a day, spread across your wake hours.\n" +
                        "• Under 3 days: one pinned notification with a live countdown. If you swipe it away it comes back. Tap Done on it when you have finished.\n" +
                        "• At the deadline: a \"due now\" alert.\n\n" +
                        "Every notification shows the name of your objective. Reminder notifications also have Done and Snooze 1h buttons.\n\n" +
                        "Repeating objectives get one reminder 30 minutes before and one at the time, then move to the next date by themselves. Ticking one skips to its next date."
                )
                Section(
                    "Study tab",
                    "Choose a length (or type your own minutes), optionally name what you are studying, and tap Start. A notification with a live countdown stays on until the timer ends, then you get a \"session complete\" alert. Stop ends it early and still records the time you studied. The tab shows today's and this week's study time."
                )
                Section(
                    "Shopping tab",
                    "A simple check-off list. Type an item, choose Groceries, Household or Other, and add it. Tap an item to check it off, use the bin to remove it, and Clear checked to tidy up."
                )
                Section(
                    "Bulk add and sharing",
                    "Bulk add lets you paste many objectives at once, one per line:\nyyyy-MM-dd HH:mm | Type | Name | optional note\nWhen a classmate shares an objective with you, it arrives in this same format, so you can paste it straight into Bulk add."
                )
                Section(
                    "Settings and backup",
                    "The gear icon sets your wake hours, turns the Sunday evening \"week ahead\" summary on or off, and exports or imports a backup file. Everything is stored only on this phone, so export a backup now and then. Importing replaces what is currently in the app."
                )
                Section(
                    "Widget",
                    "Long-press your home screen, choose Widgets, and add EMBER to see your next three deadlines at a glance."
                )
                Section(
                    "If notifications are late or missing",
                    "• Allow notifications when asked.\n" +
                        "• Allow \"Alarms & reminders\" for EMBER if the orange banner appears.\n" +
                        "• On Xiaomi, Oppo, Vivo, Samsung and similar phones, set EMBER's battery usage to Unrestricted and allow autostart."
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Got it") } }
    )
}

@Composable
fun SettingsDialog(onDismiss: () -> Unit, onExport: () -> Unit, onImport: () -> Unit, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    var s by remember { mutableIntStateOf(Store.wakeStart(ctx)) }
    var e by remember { mutableIntStateOf(Store.wakeEnd(ctx)) }
    var weekly by remember { mutableStateOf(Store.weekly(ctx)) }
    var confirmImport by remember { mutableStateOf(false) }
    fun hm(m: Int) = "%02d:%02d".format(m / 60, m % 60)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        title = { Text("Settings", color = Orange) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Wake hours: the 4-a-day reminders are spread between these times (at least 2 hours apart).", color = Dim, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        TimePickerDialog(ctx, { _, h, m -> s = h * 60 + m }, s / 60, s % 60, true).show()
                    }) { Text("From ${hm(s)}") }
                    OutlinedButton(onClick = {
                        TimePickerDialog(ctx, { _, h, m -> e = h * 60 + m }, e / 60, e % 60, true).show()
                    }) { Text("To ${hm(e)}") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Sunday 6 pm \"week ahead\" summary", color = Dim, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Switch(checked = weekly, onCheckedChange = { weekly = it })
                }
                Text("Backup", color = Orange, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onExport) { Text("Export") }
                    OutlinedButton(onClick = { confirmImport = true }) { Text("Import") }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = e - s >= 120, onClick = {
                Store.setWake(ctx, s, e)
                Store.setWeekly(ctx, weekly)
                Scheduler.syncAll(ctx, false)
                onChanged()
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (confirmImport) AlertDialog(
        onDismissRequest = { confirmImport = false },
        containerColor = Panel,
        title = { Text("Import backup?", color = Orange) },
        text = { Text("This replaces all objectives, shopping items and study history currently in the app.", color = Dim) },
        confirmButton = {
            TextButton(onClick = {
                confirmImport = false
                onImport()
                onDismiss()
            }) { Text("Choose file") }
        },
        dismissButton = { TextButton(onClick = { confirmImport = false }) { Text("Cancel") } }
    )
}
