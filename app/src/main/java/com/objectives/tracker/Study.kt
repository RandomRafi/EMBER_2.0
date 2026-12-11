package com.objectives.tracker

import android.content.Context

object Study {
    fun start(c: Context, minutes: Int, label: String) {
        val now = System.currentTimeMillis()
        val s = StudySession(now, now + minutes * 60_000L, label.trim())
        Store.setSession(c, s)
        Scheduler.setAlarm(c, Scheduler.STUDY_ID, s.end)
        Notifier.study(c, s, true)
    }

    /** Stopped early: log the time actually studied. */
    fun stop(c: Context) {
        val s = Store.session(c) ?: return
        val mins = ((minOf(System.currentTimeMillis(), s.end) - s.start) / 60_000).toInt()
        if (mins >= 1) Store.addLog(c, StudyLog(s.start, mins, s.label))
        Store.setSession(c, null)
        Scheduler.cancel(c, Scheduler.STUDY_ID)
        Notifier.cancel(c, Scheduler.STUDY_ID)
    }

    /** Timer reached its end. */
    fun finish(c: Context) {
        val s = Store.session(c) ?: return
        val mins = ((s.end - s.start) / 60_000).toInt()
        Store.addLog(c, StudyLog(s.start, mins, s.label))
        Store.setSession(c, null)
        Scheduler.cancel(c, Scheduler.STUDY_ID)
        Notifier.studyDone(c, s.label, mins)
    }

    /** After reboot / app update: re-arm the running session, or finish it if it already ended. */
    fun restore(c: Context) {
        val s = Store.session(c) ?: return
        if (s.end <= System.currentTimeMillis()) {
            finish(c)
        } else {
            Scheduler.setAlarm(c, Scheduler.STUDY_ID, s.end)
            Notifier.study(c, s, false)
        }
    }
}
