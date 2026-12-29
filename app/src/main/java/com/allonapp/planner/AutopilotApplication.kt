package com.allonapp.planner

import android.app.Application

class AutopilotApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLogger.install(this)
        L.init(this)
        WeatherApi.init(this)
    }
}
