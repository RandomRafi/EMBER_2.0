package com.objectives.tracker

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class EmberWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { Widget.draw(context, manager, it) }
    }
}

object Widget {
    fun refresh(c: Context) {
        val m = AppWidgetManager.getInstance(c)
        val ids = m.getAppWidgetIds(ComponentName(c, EmberWidget::class.java))
        ids.forEach { draw(c, m, it) }
    }

    fun draw(c: Context, m: AppWidgetManager, id: Int) {
        val now = System.currentTimeMillis()
        val upcoming = try {
            Store.load(c).filter { !it.done && it.due > now }.sortedBy { it.due }.take(3)
        } catch (e: Exception) {
            emptyList()
        }
        val v = RemoteViews(c.packageName, R.layout.widget)
        val rows = intArrayOf(R.id.w1, R.id.w2, R.id.w3)
        rows.forEachIndexed { i, r ->
            val o = upcoming.getOrNull(i)
            val text = if (o != null) "${Fmt.short(o.due)} · ${o.title}" else if (i == 0) "Nothing scheduled" else ""
            v.setTextViewText(r, text)
        }
        val open = PendingIntent.getActivity(
            c, 0, Intent(c, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        v.setOnClickPendingIntent(R.id.root, open)
        m.updateAppWidget(id, v)
    }
}
