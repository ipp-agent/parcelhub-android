package com.example.parcelhub.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.parcelhub.R
import com.example.parcelhub.data.ApiClient
import com.example.parcelhub.data.Meta
import com.example.parcelhub.data.Parcel
import com.example.parcelhub.data.ParcelStore
import com.example.parcelhub.ui.MainActivity
import com.example.parcelhub.widget.WidgetRefreshHelper

class ParcelCheckWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    companion object {
        const val CHANNEL_ID = "parcel_updates"
        const val UNIQUE_NAME = "parcel_periodic_check"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(NotificationManager::class.java)
                val ch = NotificationChannel(CHANNEL_ID, "快递动态", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "快递状态变化时通知"
                    enableVibration(true)
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    override suspend fun doWork(): Result {
        ensureChannel(applicationContext)
        if (!ParcelStore.isNotifyEnabled(applicationContext)) return Result.success()

        val parcels = ParcelStore.load(applicationContext).filter { !it.archived && it.notify }
        if (parcels.isEmpty()) return Result.success()

        var anyChanged = false
        for (p in parcels) {
            val res = ApiClient.query(p.number, p.company, p.phone)
            if (!res.ok || res.info == null) continue
            val info = res.info
            val changed = p.status != info.status || p.statusText != info.statusText
            // 更新本地数据
            p.status = info.status
            p.statusText = info.statusText
            p.updateTime = info.updateTime
            p.traces = info.traces.toMutableList()
            if (changed) {
                anyChanged = true
                sendNotification(p)
            }
        }
        ParcelStore.save(applicationContext, parcels)
        WidgetRefreshHelper.refresh(applicationContext)
        return Result.success()
    }

    private fun sendNotification(p: Parcel) {
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            applicationContext, p.number.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val nm = applicationContext.getSystemService(NotificationManager::class.java)
        val n = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_parcel)
            .setContentTitle("${Meta.company(p.company, p.companyName).name} 快递有更新")
            .setContentText("${p.number}：${p.statusText}")
            .setStyle(NotificationCompat.BigTextStyle().bigText("${p.number}\n${p.traces.firstOrNull()?.text ?: p.statusText}"))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        nm.notify(p.number.hashCode(), n)
    }
}
