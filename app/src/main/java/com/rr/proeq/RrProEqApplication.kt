package com.rr.proeq

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging

class RrProEqApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        if (BuildConfig.FCM_API_KEY.isBlank() ||
            BuildConfig.FCM_APP_ID.isBlank() ||
            BuildConfig.FCM_PROJECT_ID.isBlank() ||
            BuildConfig.FCM_SENDER_ID.isBlank()
        ) return

        val firebaseApp = FirebaseApp.getApps(this).firstOrNull() ?: runCatching {
            FirebaseApp.initializeApp(
                this,
                FirebaseOptions.Builder()
                    .setApiKey(BuildConfig.FCM_API_KEY)
                    .setApplicationId(BuildConfig.FCM_APP_ID)
                    .setProjectId(BuildConfig.FCM_PROJECT_ID)
                    .setGcmSenderId(BuildConfig.FCM_SENDER_ID)
                    .build()
            )
        }.getOrNull() ?: return

        runCatching {
            FirebaseMessaging.getInstance(firebaseApp).subscribeToTopic(ANNOUNCEMENTS_TOPIC)
        }
    }

    companion object {
        const val ANNOUNCEMENTS_TOPIC = "rrproeq-all-users"
    }
}
