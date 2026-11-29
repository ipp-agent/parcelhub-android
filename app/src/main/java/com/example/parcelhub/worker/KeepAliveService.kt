package com.example.parcelhub.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.parcelhub.R

/**
 * 可选前台服务：在国产 ROM 上维持后台活跃。
 * 用户主动开启后显示常驻通知，显著降低被系统杀掉的概率。
 */
class KeepAliveService : Service() {
    companion object {
        const val CHANNEL = "parcel_keepalive"
        fun start(ctx: Context) {
            val i = Intent(ctx, KeepAliveService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(i)
            else ctx.startService(i)
        }
        fun stop(ctx: Context) = ctx.stopService(Intent(ctx, KeepAliveService::class.java))
    }

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "后台守护", NotificationManager.IMPORTANCE_LOW))
        }
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_parcel)
            .setContentTitle("包裹管家后台运行中")
            .setContentText("正在后台监测快递动态")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        startForeground(1001, n)
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
