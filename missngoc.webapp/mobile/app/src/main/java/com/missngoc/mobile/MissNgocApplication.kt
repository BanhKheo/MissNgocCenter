package com.missngoc.mobile

import android.app.Application
import android.content.Context

class MissNgocApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notifier.createChannels()
    }
}

val Context.appContainer: AppContainer
    get() = (applicationContext as MissNgocApplication).container
