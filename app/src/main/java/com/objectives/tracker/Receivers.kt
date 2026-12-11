package com.objectives.tracker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val id = i.getIntExtra("id", -1)
        if (id == Scheduler.STUDY_ID) {
            Study.finish(c)
            return
        }
        if (id == Scheduler.WEEKLY_ID) {
            Notifier.weekly(c)
            Scheduler.scheduleWeekly(c)
            return
        }
        val o = Store.load(c).find { it.id == id } ?: return
        if (o.done) return
        val snooze = i.getBooleanExtra("snooze", false)
        val now = System.currentTimeMillis()
        when {
            now >= o.due -> Notifier.due(c, o)
            o.repeat == "none" && now >= o.due - 3 * Scheduler.DAY -> Notifier.persistent(c, o, true)
            else -> Notifier.regular(c, o)
        }
        if (snooze) return
        if (o.repeat != "none" && now >= o.due) Scheduler.rollOver(c, o) else Scheduler.schedule(c, o)
    }
}

class ActionReceiver : BroadcastReceiver() {
    companion object {
        const val DONE = "com.objectives.tracker.DONE"
        const val REPOST = "com.objectives.tracker.REPOST"
        const val SNOOZE = "com.objectives.tracker.SNOOZE"
        const val STUDY_STOP = "com.objectives.tracker.STUDY_STOP"
        const val STUDY_REPOST = "com.objectives.tracker.STUDY_REPOST"
    }

    override fun onReceive(c: Context, i: Intent) {
        when (i.action) {
            STUDY_STOP -> {
                Study.stop(c)
                return
            }
            STUDY_REPOST -> {
                val s = Store.session(c)
                if (s != null && s.end > System.currentTimeMillis()) Notifier.study(c, s, false)
                return
            }
        }
        val id = i.getIntExtra("id", -1)
        val o = Store.load(c).find { it.id == id } ?: return
        when (i.action) {
            DONE -> Scheduler.complete(c, id)
            REPOST -> if (!o.done && System.currentTimeMillis() < o.due) Notifier.persistent(c, o, false)
            SNOOZE -> {
                Notifier.cancel(c, id)
                Scheduler.snooze(c, id, 60 * 60_000L)
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Scheduler.syncAll(c, false)
    }
}
