package com.wattsup.app

import android.app.Application
import com.wattsup.app.data.createNotificationChannel

class WattsApplication : Application() {
    /** Built lazily so screenshot tests and boot receivers only construct what they touch. */
    val container: AppContainer by lazy { AppContainer(this, BuildConfig.SERVER_URL) }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel(this)
    }
}
