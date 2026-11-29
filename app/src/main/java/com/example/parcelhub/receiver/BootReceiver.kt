package com.example.parcelhub.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.parcelhub.data.ParcelStore
import com.example.parcelhub.worker.ScheduleManager
import com.example.parcelhub.worker.KeepAliveService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == "android.intent.action.MY_PACKAGE_REPLACED"
        ) {
            ScheduleManager.schedule(context)
            if (ParcelStore.isKeepAlive(context)) KeepAliveService.start(context)
        }
    }
}
