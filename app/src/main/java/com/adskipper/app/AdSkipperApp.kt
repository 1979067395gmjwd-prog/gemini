package com.adskipper.app

import android.app.Application
import com.adskipper.app.data.PrefsManager
import com.adskipper.app.data.RuleManager
import com.adskipper.app.worker.KeepAliveWorker

class AdSkipperApp : Application() {
    override fun onCreate() {
        super.onCreate()
        PrefsManager.init(this)
        RuleManager.init(this)
        KeepAliveWorker.schedule(this)
    }
}
