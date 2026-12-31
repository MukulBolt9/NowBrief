package com.kakao.taxi.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews
import com.kakao.taxi.R
import com.kakao.taxi.brief.BANGKOK
import com.kakao.taxi.brief.DayPeriod
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class BriefWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, views(context)) }
        BriefRefreshJob.schedule(context)
    }

    override fun onDisabled(context: Context) = BriefRefreshJob.cancel(context)

    companion object {
        private fun prefs(c: Context) = c.getSharedPreferences("brief_widget", Context.MODE_PRIVATE)

        fun save(context: Context, weather: String, line: String) {
            prefs(context).edit().putString("weather", weather).putString("line", line)
                .putString("day", LocalDate.now(BANGKOK).toString()).apply()
            val manager = AppWidgetManager.getInstance(context)
            manager.getAppWidgetIds(ComponentName(context, BriefWidget::class.java))
                .forEach { manager.updateAppWidget(it, views(context)) }
        }

        private fun views(context: Context) = RemoteViews(context.packageName, R.layout.brief_widget).apply {
            val period = DayPeriod.now()
            val today = LocalDate.now(BANGKOK)
            // Yesterday's saved weather and plans must not look like today's.
            val fresh = prefs(context).getString("day", null) == today.toString()
            val ink = if (period == DayPeriod.MORNING || period == DayPeriod.AFTERNOON) 0xFF17181C.toInt() else -1
            setInt(R.id.widget_root, "setBackgroundResource", when (period) {
                DayPeriod.MORNING -> R.drawable.brief_widget_morning
                DayPeriod.AFTERNOON -> R.drawable.brief_widget_afternoon
                DayPeriod.EVENING -> R.drawable.brief_widget_evening
                DayPeriod.NIGHT -> R.drawable.brief_widget_night
            })
            setTextViewText(R.id.widget_greeting, "${period.greeting} ✨")
            setTextViewText(R.id.widget_date, today.format(DateTimeFormatter.ofPattern("EEEEที่ d MMMM", Locale("th", "TH"))))
            setTextViewText(R.id.widget_weather, if (fresh) prefs(context).getString("weather", "") else "")
            setTextViewText(R.id.widget_line, if (fresh) prefs(context).getString("line", "") else "แตะเพื่ออัปเดตสรุปวันนี้")
            listOf(R.id.widget_greeting, R.id.widget_date, R.id.widget_weather, R.id.widget_line)
                .forEach { setTextColor(it, ink) }
            context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
                setOnClickPendingIntent(R.id.widget_root,
                    PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE))
            }
        }
    }
}
