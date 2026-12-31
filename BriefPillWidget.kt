package com.kakao.taxi.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import com.kakao.taxi.R

/** Small capsule that only opens the app, to leave the home screen roomy. */
class BriefPillWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.brief_pill)
        context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            views.setOnClickPendingIntent(R.id.pill_root,
                PendingIntent.getActivity(context, 1, it, PendingIntent.FLAG_IMMUTABLE))
        }
        ids.forEach { manager.updateAppWidget(it, views) }
    }
}
