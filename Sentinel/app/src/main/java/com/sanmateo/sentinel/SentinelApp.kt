package com.sanmateo.sentinel

import android.app.Application
import com.sanmateo.sentinel.data.PrefsManager

class SentinelApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Se inicializa el Singleton de preferencias una sola vez al arrancar la app
        PrefsManager.init(this)
    }
}
