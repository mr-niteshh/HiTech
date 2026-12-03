package com.hitech

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class HiTechApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Firebase is initialised here from the project's public client ids (same values as google-services.json),
        // so no Gradle plugin is needed.
        if (BuildConfig.APP_KIND != "student") return // push + alerts are for students only
        runCatching {
            if (com.google.firebase.FirebaseApp.getApps(this).isEmpty()) {
                com.google.firebase.FirebaseApp.initializeApp(
                    this,
                    com.google.firebase.FirebaseOptions.Builder()
                        .setApplicationId("1:1068838122786:android:8f567c7e781a00dd1de17b")
                        .setApiKey("AIzaSyCTXhxAaxFn7Vo7G4WxRH8-Q7K2neW1lkY")
                        .setProjectId("hitech-school-efab1")
                        .setGcmSenderId("1068838122786")
                        .build(),
                )
            }
        }
        com.hitech.notify.NotifyWorker.schedule(this)
    }
}
