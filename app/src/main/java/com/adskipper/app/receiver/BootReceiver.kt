package com.adskipper.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.adskipper.app.data.PrefsManager
import com.adskipper.app.service.KeepAliveService
import com.adskipper.app.worker.KeepAliveWorker

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_USER_PRESENT
        ) {
            if (PrefsManager.isKeepAliveEnabled) {
                KeepAliveService.start(context)
            }
            KeepAliveWorker.schedule(context)
        }
    }
}
