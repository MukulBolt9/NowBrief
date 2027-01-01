package com.kakao.taxi

import android.app.Application
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import com.kakao.taxi.di.appModule
import com.kakao.taxi.schedule.BriefScheduler
import com.kakao.taxi.service.NotificationHelper
import com.kakao.taxi.service.NowBriefService

class MainApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        com.kakao.taxi.brief.Lang.load(this)

        startKoin {
            androidLogger()
            androidContext(this@MainApplication)
            modules(appModule)
        }

        NotificationHelper.createNotificationChannel(this)
        NowBriefService.createNotificationChannel(this)

        // Alarms are lost on force-stop; arm them again whenever the process starts.
        get<BriefScheduler>().rescheduleAll()
    }
}
