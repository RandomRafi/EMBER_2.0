@file:OptIn(ExperimentalMaterial3Api::class)

package com.objectives.tracker

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private var rev by mutableIntStateOf(0)

    private val exportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val ok = try {
                contentResolver.openOutputStream(uri)?.use { it.write(Store.exportJson(this).toByteArray()) } != null
            } catch (e: Exception) {
                false
            }
            toast(if (ok) "Backup saved" else "Could not save the backup")
        }
    }

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val text = try {
                contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            } catch (e: Exception) {
                null
            }
            val ok = text != null && Store.importJson(this, text)
            toast(if (ok) "Backup restored" else "That file is not an EMBER backup")
            rev++
        }
    }

    private fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_SHORT).show()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)

        setContent { EmberTheme { Root() } }
    }

    override fun onResume() {
        super.onResume()
        Scheduler.syncAll(this, false)
        rev++
    }

    @Composable
    private fun Root() {
        val ctx = this
        var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
        LaunchedEffect(Unit) {
            while (true) {
                delay(20_000)
                now = System.currentTimeMillis()
            }
        }
        var tab by remember { mutableIntStateOf(0) }
        var showAdd by remember { mutableStateOf(false) }
        var showBulk by remember { mutableStateOf(false) }
        var showSettings by remember { mutableStateOf(false) }
        var showHelp by remember { mutableStateOf(!Store.helpSeen(ctx)) }
        var editing by remember { mutableStateOf<Objective?>(null) }
        var deleting by remember { mutableStateOf<Objective?>(null) }

        val objectives = remember(rev, now) { Store.load(ctx) }
        val shop = remember(rev, now) { Store.loadShop(ctx) }
        val tabs = listOf(
            "Reminders" to Icons.Default.Notifications,
            "Study" to Icons.Default.PlayArrow,
            "Shopping" to Icons.Default.ShoppingCart
        )

        Scaffold(
            containerColor = Ink,
            topBar = {
                TopAppBar(
                    title = { Text("EMBER", fontWeight = FontWeight.Bold) },
                    actions = {
                        IconButton(onClick = { showHelp = true }) { Icon(Icons.Default.Info, "Help", tint = Orange) }
                        IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, "Settings", tint = Orange) }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Ink, titleContentColor = Orange)
                )
            },
            bottomBar = {
                NavigationBar(containerColor = Panel) {
                    tabs.forEachIndexed { i, (label, icon) ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = { tab = i },
                            icon = { Icon(icon, label) },
                            label = { Text(label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Ink, selectedTextColor = Orange, indicatorColor = Orange,
                                unselectedIconColor = Dim, unselectedTextColor = Dim
                            )
                        )
                    }
                }
            },
            floatingActionButton = {
                if (tab == 0) FloatingActionButton(onClick = { showAdd = true }, containerColor = Orange, contentColor = Ink) {
                    Icon(Icons.Default.Add, "Add objective")
                }
            }
        ) { pad: PaddingValues ->
            when (tab) {
                0 -> RemindersTab(
                    all = objectives, now = now, pad = pad,
                    onEdit = { editing = it },
                    onDelete = { deleting = it },
                    onBulk = { showBulk = true },
                    onChanged = { rev++ }
                )
                1 -> StudyTab(pad)
                else -> ShoppingTab(list = shop, pad = pad, onChanged = { rev++ })
            }
        }

        if (showAdd) ObjectiveDialog(null, onDismiss = { showAdd = false }) { title, type, due, note, repeat ->
            val o = Objective(Store.nextId(ctx), title, type, due, false, note, repeat)
            Store.save(ctx, Store.load(ctx) + o)
            Scheduler.activate(ctx, o, true)
            rev++
            showAdd = false
        }

        editing?.let { e ->
            ObjectiveDialog(e, onDismiss = { editing = null }) { title, type, due, note, repeat ->
                val n = e.copy(title = title, type = type, due = due, note = note, repeat = repeat, done = false)
                Store.save(ctx, Store.load(ctx).map { if (it.id == e.id) n else it })
                Notifier.cancel(ctx, e.id)
                Scheduler.cancelSnooze(ctx, e.id)
                Scheduler.activate(ctx, n, true)
                rev++
                editing = null
            }
        }

        deleting?.let { d ->
            AlertDialog(
                onDismissRequest = { deleting = null },
                containerColor = Panel,
                title = { Text("Delete objective?", color = Orange) },
                text = { Text("\"${d.title}\" and its reminders will be removed.", color = Dim) },
                confirmButton = {
                    TextButton(onClick = {
                        Scheduler.remove(ctx, d.id)
                        rev++
                        deleting = null
                    }) { Text("Delete") }
                },
                dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } }
            )
        }

        if (showBulk) BulkDialog(onDismiss = { showBulk = false }, onChanged = { rev++ })

        if (showSettings) SettingsDialog(
            onDismiss = { showSettings = false },
            onExport = { exportLauncher.launch("ember-backup.json") },
            onImport = { importLauncher.launch(arrayOf("*/*")) },
            onChanged = { rev++ }
        )

        if (showHelp) HelpDialog {
            Store.setHelpSeen(ctx)
            showHelp = false
        }
    }
}
