package com.kakao.taxi.ui.home

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalView
import com.kakao.taxi.brief.Lang
import com.kakao.taxi.widget.BriefPillWidget
import com.kakao.taxi.widget.BriefSquareWidget
import com.kakao.taxi.widget.BriefWidget

@Composable
fun LanguageSwitch() {
    val activity = LocalView.current.context as? Activity ?: return
    TextButton(onClick = {
        Lang.set(activity, !Lang.english)
        val manager = AppWidgetManager.getInstance(activity)
        listOf(BriefWidget::class.java, BriefPillWidget::class.java, BriefSquareWidget::class.java).forEach {
            val ids = manager.getAppWidgetIds(ComponentName(activity, it))
            activity.sendBroadcast(Intent(activity, it)
                .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
        }
        activity.recreate()
    }) { Text(if (Lang.english) "เปลี่ยนเป็นภาษาไทย" else "Switch to English") }
}
