@file:OptIn(ExperimentalMaterial3Api::class)

package com.objectives.tracker

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun RemindersTab(
    all: List<Objective>,
    now: Long,
    pad: PaddingValues,
    onEdit: (Objective) -> Unit,
    onDelete: (Objective) -> Unit,
    onBulk: () -> Unit,
    onChanged: () -> Unit
) {
    val ctx = LocalContext.current
    var filter by remember { mutableStateOf("All") }
    val shown = all.filter { filter == "All" || it.type == filter }
        .sortedWith(compareBy({ it.done }, { it.due }))
    val doneCount = all.count { it.done }

    LazyColumn(
        Modifier.padding(pad).fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!Scheduler.canExact(ctx)) item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF2A1700))) {
                Column(Modifier.padding(16.dp)) {
                    Text("Allow exact alarms so reminders arrive on time.", color = Color.White)
                    TextButton(onClick = {
                        if (Build.VERSION.SDK_INT >= 31) ctx.startActivity(
                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}"))
                        )
                    }) { Text("Open settings") }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("$doneCount of ${all.size} done", color = Dim)
                TextButton(onClick = onBulk) { Text("Bulk add") }
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (listOf("All") + Types).forEach { t ->
                    FilterChip(selected = filter == t, onClick = { filter = t }, label = { Text(t) })
                }
            }
        }
        if (shown.isEmpty()) item {
            Text("Nothing here yet. Tap + to add an exam, quiz, assignment, presentation or goal.", color = Dim)
        }
        items(shown, key = { it.id }) { o ->
            ObjectiveCard(
                o, now,
                onClick = { onEdit(o) },
                onDone = { Scheduler.complete(ctx, o.id); onChanged() },
                onDelete = { onDelete(o) },
                onShare = {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, Bulk.line(o))
                    ctx.startActivity(Intent.createChooser(send, "Share objective"))
                }
            )
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun ObjectiveCard(
    o: Objective, now: Long,
    onClick: () -> Unit, onDone: () -> Unit, onDelete: () -> Unit, onShare: () -> Unit
) {
    val left = o.due - now
    val tier = when {
        o.done -> "Completed"
        o.repeat != "none" -> "Repeats ${o.repeat}"
        left <= 0 -> "Overdue"
        left >= 7 * Scheduler.DAY -> "2 reminders/day"
        left >= 3 * Scheduler.DAY -> "4 reminders/day"
        else -> "Pinned notification"
    }
    val remaining = if (left > 0) Fmt.left(left) + " left" else "time's up"
    val shape = RoundedCornerShape(20.dp)
    Card(
        colors = CardDefaults.cardColors(containerColor = Panel),
        shape = shape,
        modifier = Modifier.fillMaxWidth().alpha(if (o.done) 0.5f else 1f).clip(shape).clickable { onClick() }
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(Fmt.time(o.due), fontSize = 36.sp, fontWeight = FontWeight.Light, color = Orange)
                    Text(Fmt.date(o.due), color = Dim, fontSize = 13.sp)
                }
                IconButton(onClick = onShare) { Icon(Icons.Default.Share, "Share", tint = Dim) }
                if (!o.done) IconButton(onClick = onDone) { Icon(Icons.Default.Check, "Mark done", tint = Orange) }
                IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "Delete", tint = Color(0xFF888888)) }
            }
            Spacer(Modifier.height(8.dp))
            Text(o.title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            Text("${o.type} · $remaining · $tier", color = Dim, fontSize = 12.sp)
            if (o.note.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(o.note, color = Dim, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun ObjectiveDialog(
    initial: Objective?,
    onDismiss: () -> Unit,
    onSave: (title: String, type: String, due: Long, note: String, repeat: String) -> Unit
) {
    val ctx = LocalContext.current
    val zone = ZoneId.systemDefault()
    val start = initial?.let { Instant.ofEpochMilli(it.due).atZone(zone).toLocalDateTime() }
        ?: LocalDate.now().plusDays(1).atTime(9, 0)
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var type by remember { mutableStateOf(initial?.type ?: Types[0]) }
    var date by remember { mutableStateOf(start.toLocalDate()) }
    var time by remember { mutableStateOf(start.toLocalTime().withSecond(0).withNano(0)) }
    var repeat by remember { mutableStateOf(initial?.repeat ?: "none") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    val due = date.atTime(time).atZone(zone).toInstant().toEpochMilli()
    val valid = title.isNotBlank() && due > System.currentTimeMillis()
    val typeOptions = if (type in Types) Types else Types + type

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        title = { Text(if (initial == null) "New objective" else "Edit objective", color = Orange) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text("Name") }, singleLine = true
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    typeOptions.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        DatePickerDialog(
                            ctx, { _, y, m, d -> date = LocalDate.of(y, m + 1, d) },
                            date.year, date.monthValue - 1, date.dayOfMonth
                        ).show()
                    }) { Text(date.format(DateTimeFormatter.ofPattern("d MMM yyyy"))) }
                    OutlinedButton(onClick = {
                        TimePickerDialog(
                            ctx, { _, h, mi -> time = LocalTime.of(h, mi) },
                            time.hour, time.minute, DateFormat.is24HourFormat(ctx)
                        ).show()
                    }) { Text(time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))) }
                }
                Text("Repeat", color = Dim, fontSize = 12.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Repeats.forEach { r ->
                        FilterChip(
                            selected = repeat == r, onClick = { repeat = r },
                            label = { Text(if (r == "none") "Never" else r.replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("Note (room, chapters, details)") }, minLines = 2
                )
                if (!valid && title.isNotBlank()) Text("Pick a time in the future.", color = Dim, fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onSave(title.trim(), type, due, note.trim(), repeat) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun BulkDialog(onDismiss: () -> Unit, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    var text by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        title = { Text("Bulk add", color = Orange) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "One objective per line:\nyyyy-MM-dd HH:mm | Type | Name | optional note\n\n" +
                        "Types: ${Types.joinToString(", ")}\n\n" +
                        "Example:\n2026-12-20 09:00 | Exam | Data Structures | Room 301\n\n" +
                        "Lines shared from another EMBER user can be pasted straight in.",
                    color = Dim, fontSize = 12.sp
                )
                OutlinedTextField(value = text, onValueChange = { text = it }, minLines = 5)
                if (msg.isNotEmpty()) Text(msg, color = Orange, fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(enabled = text.isNotBlank(), onClick = {
                val (ok, bad) = Bulk.parse(ctx, text)
                if (ok.isNotEmpty()) {
                    Store.save(ctx, Store.load(ctx) + ok)
                    ok.forEach { Scheduler.activate(ctx, it, false) }
                    onChanged()
                }
                if (bad.isEmpty()) {
                    onDismiss()
                } else {
                    msg = "Added ${ok.size}. ${bad.size} line(s) could not be read (check the date, type and that the time is in the future). They are kept above."
                    text = bad.joinToString("\n")
                }
            }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
