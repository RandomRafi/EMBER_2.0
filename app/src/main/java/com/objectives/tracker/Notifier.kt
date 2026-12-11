package com.objectives.tracker

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

@SuppressLint("MissingPermission")
object Notifier {
    private const val CH = "reminders"
    private const val CH_URGENT = "urgent"
    private const val CH_STUDY = "study"
    private const val CH_SUMMARY = "summary"
    private const val ORANGE = 0xFFFF8A00.toInt()
    private val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    private fun ensure(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, "Reminders", NotificationManager.IMPORTANCE_HIGH))
        nm.createNotificationChannel(NotificationChannel(CH_URGENT, "Final 3 days (pinned)", NotificationManager.IMPORTANCE_HIGH))
        nm.createNotificationChannel(NotificationChannel(CH_STUDY, "Study session", NotificationManager.IMPORTANCE_HIGH))
        nm.createNotificationChannel(NotificationChannel(CH_SUMMARY, "Weekly summary", NotificationManager.IMPORTANCE_DEFAULT))
    }

    private fun open(c: Context, code: Int) = PendingIntent.getActivity(
        c, code, Intent(c, MainActivity::class.java), FLAGS
    )

    private fun act(c: Context, id: Int, action: String) = PendingIntent.getBroadcast(
        c, id, Intent(c, ActionReceiver::class.java).setAction(action).putExtra("id", id), FLAGS
    )

    private fun base(c: Context, id: Int, channel: String, title: String): NotificationCompat.Builder {
        ensure(c)
        return NotificationCompat.Builder(c, channel)
            .setSmallIcon(R.drawable.ic_stat)
            .setColor(ORANGE)
            .setContentTitle(title)
            .setContentIntent(open(c, id))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
    }

    private fun withNote(o: Objective, text: String) = if (o.note.isNotBlank()) text + "\n" + o.note else text

    private fun post(c: Context, id: Int, n: android.app.Notification) =
        NotificationManagerCompat.from(c).notify(id, n)

    /** Stages 1 and 2 (and recurring pre-reminders). Dismissible. Title is the objective's name. */
    fun regular(c: Context, o: Objective) {
        val left = Fmt.left(o.due - System.currentTimeMillis())
        val text = withNote(o, "${o.type} · $left left · due ${Fmt.dateTime(o.due)}")
        val n = base(c, o.id, CH, o.title)
            .setContentText(text.lines().first())
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .addAction(0, "Done", act(c, o.id, ActionReceiver.DONE))
            .addAction(0, "Snooze 1h", act(c, o.id, ActionReceiver.SNOOZE))
            .build()
        post(c, o.id, n)
    }

    /** Final 3 days: ongoing, live countdown, re-posted if swiped away. "Done" clears it. */
    fun persistent(c: Context, o: Objective, alert: Boolean) {
        val text = withNote(o, "${o.type} · due ${Fmt.dateTime(o.due)}")
        val n = base(c, o.id, CH_URGENT, o.title)
            .setContentText(text.lines().first())
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOngoing(true)
            .setAutoCancel(false)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setWhen(o.due)
            .setOnlyAlertOnce(true)
            .setSilent(!alert)
            .setDeleteIntent(act(c, o.id, ActionReceiver.REPOST))
            .addAction(0, "Done", act(c, o.id, ActionReceiver.DONE))
            .build()
        post(c, o.id, n)
    }

    fun due(c: Context, o: Objective) {
        val text = withNote(o, "${o.type} is due now")
        val b = base(c, o.id, CH, o.title)
            .setContentText(text.lines().first())
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
        if (o.repeat == "none") {
            b.addAction(0, "Done", act(c, o.id, ActionReceiver.DONE))
            b.addAction(0, "Snooze 1h", act(c, o.id, ActionReceiver.SNOOZE))
        }
        post(c, o.id, b.build())
    }

    /** Study timer: stays on until the session ends (re-posted if swiped away). */
    fun study(c: Context, s: StudySession, alert: Boolean) {
        val title = if (s.label.isBlank()) "Study session" else "Studying: ${s.label}"
        val n = base(c, Scheduler.STUDY_ID, CH_STUDY, title)
            .setContentText("Ends at ${Fmt.time(s.end)}")
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setOngoing(true)
            .setAutoCancel(false)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setWhen(s.end)
            .setOnlyAlertOnce(true)
            .setSilent(!alert)
            .setDeleteIntent(act(c, Scheduler.STUDY_ID, ActionReceiver.STUDY_REPOST))
            .addAction(0, "Stop", act(c, Scheduler.STUDY_ID, ActionReceiver.STUDY_STOP))
            .build()
        post(c, Scheduler.STUDY_ID, n)
    }

    fun studyDone(c: Context, label: String, minutes: Int) {
        val what = if (label.isBlank()) "Study session" else label
        val n = base(c, Scheduler.STUDY_ID, CH_STUDY, "Session complete")
            .setContentText("$what · ${Fmt.minutes(minutes)}. Time for a break!")
            .setAutoCancel(true)
            .build()
        post(c, Scheduler.STUDY_ID, n)
    }

    fun weekly(c: Context) {
        val now = System.currentTimeMillis()
        val list = Store.load(c).filter { !it.done && it.due in now..(now + 7 * Scheduler.DAY) }.sortedBy { it.due }
        val body = if (list.isEmpty()) "Nothing due in the next 7 days."
        else list.joinToString("\n") { "• ${it.title} — ${Fmt.short(it.due)}" }
        val n = base(c, Scheduler.WEEKLY_ID, CH_SUMMARY, "Week ahead: ${list.size} due")
            .setContentText(body.lines().first())
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .build()
        post(c, Scheduler.WEEKLY_ID, n)
    }

    fun cancel(c: Context, id: Int) = NotificationManagerCompat.from(c).cancel(id)
}
