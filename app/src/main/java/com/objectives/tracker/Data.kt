package com.objectives.tracker

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

val Types = listOf("Exam", "Quiz", "Assignment", "Presentation", "Personal goal")
val Repeats = listOf("none", "daily", "weekly", "monthly")
val ShopCats = listOf("Groceries", "Household", "Other")

data class Objective(
    val id: Int,
    val title: String,
    val type: String,
    val due: Long,
    val done: Boolean = false,
    val note: String = "",
    val repeat: String = "none"
)

data class ShopItem(val id: Int, val name: String, val category: String, val checked: Boolean = false)
data class StudySession(val start: Long, val end: Long, val label: String)
data class StudyLog(val start: Long, val minutes: Int, val label: String)

object Store {
    private fun sp(c: Context) = c.getSharedPreferences("objectives", Context.MODE_PRIVATE)

    private fun objToJson(l: List<Objective>): JSONArray {
        val a = JSONArray()
        l.forEach {
            a.put(
                JSONObject().put("id", it.id).put("title", it.title).put("type", it.type)
                    .put("due", it.due).put("done", it.done).put("note", it.note).put("repeat", it.repeat)
            )
        }
        return a
    }

    private fun objFromJson(a: JSONArray): List<Objective> = (0 until a.length()).map {
        val o = a.getJSONObject(it)
        Objective(
            o.getInt("id"), o.getString("title"), o.getString("type"), o.getLong("due"),
            o.optBoolean("done", false), o.optString("note", ""), o.optString("repeat", "none")
        )
    }

    private fun shopToJson(l: List<ShopItem>): JSONArray {
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("id", it.id).put("name", it.name).put("category", it.category).put("checked", it.checked)) }
        return a
    }

    private fun shopFromJson(a: JSONArray): List<ShopItem> = (0 until a.length()).map {
        val o = a.getJSONObject(it)
        ShopItem(o.getInt("id"), o.getString("name"), o.optString("category", "Other"), o.optBoolean("checked", false))
    }

    private fun logsToJson(l: List<StudyLog>): JSONArray {
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("start", it.start).put("minutes", it.minutes).put("label", it.label)) }
        return a
    }

    private fun logsFromJson(a: JSONArray): List<StudyLog> = (0 until a.length()).map {
        val o = a.getJSONObject(it)
        StudyLog(o.getLong("start"), o.getInt("minutes"), o.optString("label", ""))
    }

    // Objectives
    fun load(c: Context): List<Objective> = objFromJson(JSONArray(sp(c).getString("items", "[]")))
    fun save(c: Context, l: List<Objective>) {
        sp(c).edit().putString("items", objToJson(l).toString()).apply()
        Widget.refresh(c)
    }

    // Shopping
    fun loadShop(c: Context): List<ShopItem> = shopFromJson(JSONArray(sp(c).getString("shop", "[]")))
    fun saveShop(c: Context, l: List<ShopItem>) {
        sp(c).edit().putString("shop", shopToJson(l).toString()).apply()
    }

    // Study log + active session
    fun loadLogs(c: Context): List<StudyLog> = logsFromJson(JSONArray(sp(c).getString("logs", "[]")))
    fun addLog(c: Context, log: StudyLog) {
        val l = (loadLogs(c) + log).takeLast(200)
        sp(c).edit().putString("logs", logsToJson(l).toString()).apply()
    }

    fun session(c: Context): StudySession? {
        val e = sp(c).getLong("sEnd", 0L)
        if (e == 0L) return null
        return StudySession(sp(c).getLong("sStart", 0L), e, sp(c).getString("sLabel", "") ?: "")
    }

    fun setSession(c: Context, s: StudySession?) {
        val ed = sp(c).edit()
        if (s == null) ed.remove("sEnd").remove("sStart").remove("sLabel")
        else ed.putLong("sStart", s.start).putLong("sEnd", s.end).putString("sLabel", s.label)
        ed.apply()
    }

    fun nextId(c: Context): Int {
        val n = sp(c).getInt("nextId", 1)
        sp(c).edit().putInt("nextId", n + 1).apply()
        return n
    }

    // Settings
    fun wakeStart(c: Context) = sp(c).getInt("wakeStart", 7 * 60)
    fun wakeEnd(c: Context) = sp(c).getInt("wakeEnd", 21 * 60)
    fun setWake(c: Context, s: Int, e: Int) {
        sp(c).edit().putInt("wakeStart", s).putInt("wakeEnd", e).apply()
    }

    fun weekly(c: Context) = sp(c).getBoolean("weekly", true)
    fun setWeekly(c: Context, v: Boolean) {
        sp(c).edit().putBoolean("weekly", v).apply()
    }

    fun helpSeen(c: Context) = sp(c).getBoolean("helpSeen", false)
    fun setHelpSeen(c: Context) {
        sp(c).edit().putBoolean("helpSeen", true).apply()
    }

    // Backup
    fun exportJson(c: Context): String = JSONObject()
        .put("app", "EMBER").put("version", 1)
        .put("wakeStart", wakeStart(c)).put("wakeEnd", wakeEnd(c)).put("weekly", weekly(c))
        .put("objectives", objToJson(load(c)))
        .put("shopping", shopToJson(loadShop(c)))
        .put("studyLogs", logsToJson(loadLogs(c)))
        .toString(2)

    fun importJson(c: Context, text: String): Boolean {
        try {
            val o = JSONObject(text)
            if (o.optString("app") != "EMBER") return false
            val objs = objFromJson(o.getJSONArray("objectives"))
            val shop = shopFromJson(o.optJSONArray("shopping") ?: JSONArray())
            val logs = logsFromJson(o.optJSONArray("studyLogs") ?: JSONArray())
            load(c).forEach {
                Scheduler.cancel(c, it.id)
                Scheduler.cancelSnooze(c, it.id)
                Notifier.cancel(c, it.id)
            }
            val maxId = (objs.map { it.id } + shop.map { it.id }).maxOrNull() ?: 0
            sp(c).edit()
                .putInt("wakeStart", o.optInt("wakeStart", 7 * 60))
                .putInt("wakeEnd", o.optInt("wakeEnd", 21 * 60))
                .putBoolean("weekly", o.optBoolean("weekly", true))
                .putString("items", objToJson(objs).toString())
                .putString("shop", shopToJson(shop).toString())
                .putString("logs", logsToJson(logs).toString())
                .putInt("nextId", maxOf(sp(c).getInt("nextId", 1), maxId + 1))
                .apply()
            Widget.refresh(c)
            Scheduler.syncAll(c, false)
            return true
        } catch (e: Exception) {
            return false
        }
    }
}

/** One-line text format used for bulk add and for sharing: `yyyy-MM-dd HH:mm | Type | Title | optional note` */
object Bulk {
    private val F = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    fun line(o: Objective): String {
        val t = Instant.ofEpochMilli(o.due).atZone(ZoneId.systemDefault()).toLocalDateTime().format(F)
        return "$t | ${o.type} | ${o.title}" + if (o.note.isNotBlank()) " | ${o.note}" else ""
    }

    fun parse(c: Context, text: String): Pair<List<Objective>, List<String>> {
        val ok = ArrayList<Objective>()
        val bad = ArrayList<String>()
        text.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { ln ->
            val p = ln.split("|").map { it.trim() }
            try {
                val due = LocalDateTime.parse(p[0], F).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                val type = Types.firstOrNull { it.equals(p[1], ignoreCase = true) } ?: throw IllegalArgumentException()
                val title = p[2]
                require(title.isNotEmpty())
                require(due > System.currentTimeMillis())
                ok.add(Objective(Store.nextId(c), title, type, due, note = p.getOrElse(3) { "" }))
            } catch (e: Exception) {
                bad.add(ln)
            }
        }
        return Pair(ok, bad)
    }
}

object Fmt {
    private val zone get() = ZoneId.systemDefault()

    fun left(ms: Long): String {
        if (ms <= 0) return "0m"
        val m = ms / 60_000
        val d = m / 1440
        val h = (m % 1440) / 60
        val mi = m % 60
        return when {
            d > 0 -> "${d}d ${h}h"
            h > 0 -> "${h}h ${mi}m"
            else -> "${mi}m"
        }
    }

    fun clock(ms: Long): String {
        val s = (ms / 1000).coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
    }

    fun minutes(m: Int): String = if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m"

    fun date(ms: Long): String =
        DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.getDefault())
            .format(Instant.ofEpochMilli(ms).atZone(zone))

    fun time(ms: Long): String =
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
            .format(Instant.ofEpochMilli(ms).atZone(zone))

    fun short(ms: Long): String =
        DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
            .format(Instant.ofEpochMilli(ms).atZone(zone)) + ", " + time(ms)

    fun dateTime(ms: Long) = date(ms) + ", " + time(ms)
}
