package com.kakao.taxi.widget

import com.kakao.taxi.brief.tr
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.view.View
import android.widget.RemoteViews
import com.kakao.taxi.R
import com.kakao.taxi.brief.BANGKOK
import com.kakao.taxi.brief.DayPeriod
import java.time.LocalDate

class BriefWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, views(context)) }
        BriefRefreshJob.schedule(context)
    }

    override fun onDisabled(context: Context) = BriefRefreshJob.cancel(context)

    companion object {
        private fun prefs(c: Context) = c.getSharedPreferences("brief_widget", Context.MODE_PRIVATE)

        /** Redraws the cards that are already on the home screen. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            manager.getAppWidgetIds(ComponentName(context, BriefWidget::class.java))
                .forEach { manager.updateAppWidget(it, views(context)) }
        }

        fun save(context: Context, weather: String, line: String) {
            prefs(context).edit().putString("weather", weather).putString("line", line)
                .putString("day", LocalDate.now(BANGKOK).toString()).apply()
            refresh(context)
        }

        private fun views(context: Context) = RemoteViews(context.packageName, R.layout.brief_widget).apply {
            val period = DayPeriod.now()
            val today = LocalDate.now(BANGKOK)
            // Yesterday's saved weather and plans must not look like today's.
            val fresh = prefs(context).getString("day", null) == today.toString()
            // The invitation and its button are only for someone who has not started yet.
            val started = context.getSharedPreferences("intro", Context.MODE_PRIVATE)
                .getBoolean("started", false)
            setViewVisibility(R.id.widget_start, if (started) View.GONE else View.VISIBLE)
            setTextViewText(R.id.widget_start, tr("เริ่ม Now brief", "Start Now brief"))
            setImageViewResource(R.id.widget_badge, period.badge())
            setTextViewText(R.id.widget_greeting, period.greeting)
            setTextViewText(R.id.widget_weather, if (fresh) prefs(context).getString("weather", "") else "")
            val line = when {
                !started -> tr("รับข้อมูลสรุปแบบส่วนตัวที่เปลี่ยนแปลงตลอดทั้งวัน", "A personal brief that changes throughout the day")
                fresh -> prefs(context).getString("line", "")
                else -> tr("รับข้อมูลสรุปส่วนตัวของวันนี้", "Get today's personal brief")
            }
            setTextViewText(R.id.widget_line, line)
            context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
                setOnClickPendingIntent(R.id.widget_root,
                    PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE))
            }
        }
    }
}
