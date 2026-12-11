package com.objectives.tracker

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun StudyTab(pad: PaddingValues) {
    val ctx = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var active by remember { mutableStateOf(Store.session(ctx)) }
    var logs by remember { mutableStateOf(Store.loadLogs(ctx)) }
    var label by remember { mutableStateOf("") }
    var mins by remember { mutableStateOf("45") }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = System.currentTimeMillis()
            val s = Store.session(ctx)
            if (s != active) {
                active = s
                logs = Store.loadLogs(ctx)
            }
        }
    }

    val startOfToday = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val today = logs.filter { it.start >= startOfToday }
    val weekMinutes = logs.filter { it.start >= startOfToday - 6 * Scheduler.DAY }.sumOf { it.minutes }

    Column(
        Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        val a = active
        if (a != null) {
            val total = (a.end - a.start).coerceAtLeast(1)
            val frac = ((now - a.start).toFloat() / total).coerceIn(0f, 1f)
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (a.label.isBlank()) "Study session" else a.label, color = Dim, fontSize = 14.sp)
                    Text(Fmt.clock(a.end - now), fontSize = 56.sp, fontWeight = FontWeight.Light, color = Orange)
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth().height(8.dp).background(Color(0xFF2A2A2A), RoundedCornerShape(4.dp))) {
                        Box(Modifier.fillMaxWidth(frac).height(8.dp).background(Orange, RoundedCornerShape(4.dp)))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Ends at ${Fmt.time(a.end)}. A notification stays on until the timer ends.", color = Dim, fontSize = 12.sp)
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = { Study.stop(ctx); active = Store.session(ctx); logs = Store.loadLogs(ctx) }) {
                        Text("Stop session")
                    }
                }
            }
        } else {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Start a study session", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Orange)
                    OutlinedTextField(
                        value = label, onValueChange = { label = it },
                        label = { Text("What are you studying? (optional)") },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(25, 45, 60, 90).forEach { m ->
                            FilterChip(selected = mins == m.toString(), onClick = { mins = m.toString() }, label = { Text("$m min") })
                        }
                    }
                    OutlinedTextField(
                        value = mins, onValueChange = { v -> mins = v.filter { it.isDigit() }.take(3) },
                        label = { Text("Minutes (1 to 600)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    val m = mins.toIntOrNull()
                    Button(
                        enabled = m != null && m in 1..600,
                        onClick = {
                            Study.start(ctx, m ?: 25, label)
                            active = Store.session(ctx)
                            label = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Start session") }
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
            Row(Modifier.padding(20.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Stat(Fmt.minutes(today.sumOf { it.minutes }), "today")
                Stat("${today.size}", "sessions today")
                Stat(Fmt.minutes(weekMinutes), "last 7 days")
            }
        }

        Text("Recent sessions", color = Dim, fontSize = 13.sp)
        if (logs.isEmpty()) Text("Completed sessions will appear here.", color = Dim, fontSize = 13.sp)
        logs.takeLast(8).reversed().forEach { l ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text(if (l.label.isBlank()) "Study session" else l.label, color = Color.White)
                    Text(Fmt.dateTime(l.start), color = Dim, fontSize = 12.sp)
                }
                Text(Fmt.minutes(l.minutes), color = Orange)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Stat(value: String, caption: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Orange)
        Text(caption, fontSize = 11.sp, color = Dim)
    }
}
