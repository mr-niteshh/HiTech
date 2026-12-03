package com.hitech

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class HiTechApp : Application() {
    override fun onCreate() {
        super.onCreate()
        com.hitech.notify.NotifyWorker.schedule(this)
    }
}
