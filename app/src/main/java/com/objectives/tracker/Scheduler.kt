package com.objectives.tracker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

object Scheduler {
    const val DAY = 86_400_000L
    const val STUDY_ID = 900001
    const val WEEKLY_ID = 900002
    private const val SNOOZE_OFFSET = 500_000
    private val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    /**
     * Next moment something should happen for this objective, or null if nothing more is due.
     *  - one-off, 7+ days left     : 2 reminders/day (wake start, wake end)
     *  - one-off, 3 to 7 days left : 4 reminders/day spread across wake hours
     *  - one-off, under 3 days     : pinned notification at (due - 3 days), then the due alert
     *  - recurring                 : a reminder 30 minutes before, then the due alert
     */
    fun nextTrigger(c: Context, o: Objective, now: Long): Long? {
        if (o.done || now >= o.due) return null
        if (o.repeat != "none") {
            val pre = o.due - 30 * 60_000L
            return if (now < pre) pre else o.due
        }
        val urgentAt = o.due - 3 * DAY
        if (now >= urgentAt) return o.due

        val s = Store.wakeStart(c)
        val e = Store.wakeEnd(c)
        val d = e - s
        val two = listOf(s, e)
        val four = listOf(s, s + d / 3, s + 2 * d / 3, e)
        val zone = ZoneId.systemDefault()

        var day = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val last = Instant.ofEpochMilli(urgentAt).atZone(zone).toLocalDate()
        while (!day.isAfter(last)) {
            val base = day.atStartOfDay(zone)
            val times = ArrayList<Long>()
            for (m in two) {
                val t = base.plusMinutes(m.toLong()).toInstant().toEpochMilli()
                if (o.due - t >= 7 * DAY) times.add(t)
            }
            for (m in four) {
                val t = base.plusMinutes(m.toLong()).toInstant().toEpochMilli()
                if (o.due - t < 7 * DAY) times.add(t)
            }
            val next = times.filter { it > now && it < urgentAt }.minOrNull()
            if (next != null) return next
            day = day.plusDays(1)
        }
        return urgentAt
    }

    /** Next occurrence of a recurring objective strictly after `now`. */
    fun advance(o: Objective, now: Long): Objective {
        val zone = ZoneId.systemDefault()
        val base = Instant.ofEpochMilli(o.due).atZone(zone).toLocalDateTime()
        var n = 0L
        var t: Long
        do {
            n++
            val next = when (o.repeat) {
                "daily" -> base.plusDays(n)
                "weekly" -> base.plusWeeks(n)
                else -> base.plusMonths(n)
            }
            t = next.atZone(zone).toInstant().toEpochMilli()
        } while (t <= now)
        return o.copy(due = t, done = false)
    }

    fun rollOver(c: Context, o: Objective) {
        val n = advance(o, System.currentTimeMillis())
        Store.save(c, Store.load(c).map { if (it.id == o.id) n else it })
        schedule(c, n)
    }

    private fun pending(c: Context, code: Int, id: Int = code, snooze: Boolean = false) =
        PendingIntent.getBroadcast(
            c, code,
            Intent(c, AlarmReceiver::class.java).putExtra("id", id).putExtra("snooze", snooze),
            FLAGS
        )

    fun canExact(c: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    private fun setAt(c: Context, t: Long, pi: PendingIntent) {
        val am = c.getSystemService(AlarmManager::class.java)
        if (canExact(c)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
    }

    /** Alarm for a special id (study timer end, weekly summary). */
    fun setAlarm(c: Context, id: Int, t: Long) = setAt(c, t, pending(c, id))

    fun cancel(c: Context, id: Int) {
        c.getSystemService(AlarmManager::class.java).cancel(pending(c, id))
    }

    fun cancelSnooze(c: Context, id: Int) {
        c.getSystemService(AlarmManager::class.java).cancel(pending(c, id + SNOOZE_OFFSET, id, true))
    }

    fun snooze(c: Context, id: Int, ms: Long) {
        setAt(c, System.currentTimeMillis() + ms, pending(c, id + SNOOZE_OFFSET, id, true))
    }

    fun schedule(c: Context, o: Objective) {
        cancel(c, o.id)
        val t = nextTrigger(c, o, System.currentTimeMillis()) ?: return
        setAt(c, t, pending(c, o.id))
    }

    fun scheduleWeekly(c: Context) {
        if (!Store.weekly(c)) {
            cancel(c, WEEKLY_ID)
            return
        }
        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        var t = now.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
            .withHour(18).withMinute(0).withSecond(0).withNano(0)
        if (!t.isAfter(now)) t = t.plusWeeks(1)
        setAlarm(c, WEEKLY_ID, t.toInstant().toEpochMilli())
    }

    /** Schedule the next alarm and, for one-off objectives inside the final 3 days, pin the notification now. */
    fun activate(c: Context, o: Objective, alert: Boolean) {
        schedule(c, o)
        val left = o.due - System.currentTimeMillis()
        if (!o.done && o.repeat == "none" && left > 0 && left < 3 * DAY) Notifier.persistent(c, o, alert)
    }

    fun syncAll(c: Context, alert: Boolean) {
        val now = System.currentTimeMillis()
        var list = Store.load(c)
        if (list.any { it.repeat != "none" && it.due <= now }) {
            list = list.map { if (it.repeat != "none" && it.due <= now) advance(it, now) else it }
            Store.save(c, list)
        }
        list.filter { !it.done }.forEach { activate(c, it, alert) }
        Study.restore(c)
        scheduleWeekly(c)
    }

    /** One-off: mark completed. Recurring: skip to the next occurrence. */
    fun complete(c: Context, id: Int) {
        val list = Store.load(c)
        val o = list.find { it.id == id } ?: return
        cancel(c, id)
        cancelSnooze(c, id)
        Notifier.cancel(c, id)
        if (o.repeat == "none") {
            Store.save(c, list.map { if (it.id == id) it.copy(done = true) else it })
        } else {
            val n = advance(o, System.currentTimeMillis())
            Store.save(c, list.map { if (it.id == id) n else it })
            schedule(c, n)
        }
    }

    fun remove(c: Context, id: Int) {
        Store.save(c, Store.load(c).filter { it.id != id })
        cancel(c, id)
        cancelSnooze(c, id)
        Notifier.cancel(c, id)
    }
}
