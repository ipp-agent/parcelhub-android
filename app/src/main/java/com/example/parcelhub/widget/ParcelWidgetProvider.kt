package com.example.parcelhub.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.parcelhub.R
import com.example.parcelhub.data.Meta
import com.example.parcelhub.data.ParcelStore
import com.example.parcelhub.ui.MainActivity

class ParcelWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { updateWidget(context, appWidgetManager, it) }
    }

    override fun onEnabled(context: Context) { super.onEnabled(context) }

    private fun updateWidget(context: Context, awm: AppWidgetManager, id: Int) {
        val views = RemoteViews(context.packageName, R.layout.widget_parcel)
        val parcels = ParcelStore.load(context).filter { !it.archived }
        val active = parcels.filter { it.status == "transit" || it.status == "delivering" }
        val delivering = parcels.count { it.status == "delivering" }

        views.setTextViewText(R.id.widget_count, active.size.toString())
        views.setTextViewText(R.id.widget_sub, "${delivering} 件派送中 · 共 ${parcels.size} 件")

        val latest = active.sortedByDescending { it.addedAt }.firstOrNull()
        if (latest != null) {
            views.setTextViewText(R.id.widget_company, Meta.company(latest.company, latest.companyName).name)
            views.setTextViewText(R.id.widget_status, latest.statusText)
            views.setTextViewText(R.id.widget_traces, latest.traces.firstOrNull()?.text ?: "暂无轨迹")
        } else {
            views.setTextViewText(R.id.widget_company, "暂无在途快递")
            views.setTextViewText(R.id.widget_status, "全部已签收")
            views.setTextViewText(R.id.widget_traces, "添加快递后这里会显示最新动态")
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        views.setOnClickPendingIntent(R.id.widget_root, pi)

        awm.updateAppWidget(id, views)
    }
}
