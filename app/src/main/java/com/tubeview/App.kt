package com.tubeview

import android.app.Application
import com.tubeview.util.CrashHandler

class App : Application() {
    companion object { lateinit var instance: App; private set }
    override fun onCreate() {
        super.onCreate()
        instance = this
        // Log any uncaught crash to filesDir/crash_logs (view in Settings → Diagnostics)
        CrashHandler.install(this)
    }
}
