package com.example.parcelhub.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object ParcelStore {
    private const val PREF = "parcelhub_prefs"
    private const val KEY_PARCELS = "parcels"
    private const val KEY_INIT = "initialized"
    private const val KEY_NOTIFY = "notify_enabled"
    private const val KEY_KEEPALIVE = "keepalive_enabled"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun isNotifyEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_NOTIFY, true)
    fun setNotifyEnabled(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_NOTIFY, enabled).apply()
    }

    fun isKeepAlive(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_KEEPALIVE, false)
    fun setKeepAlive(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_KEEPALIVE, enabled).apply()
    }

    fun load(ctx: Context): MutableList<Parcel> {
        val p = prefs(ctx)
        if (!p.getBoolean(KEY_INIT, false)) {
            val list = demoParcels()
            save(ctx, list)
            p.edit().putBoolean(KEY_INIT, true).apply()
            return list
        }
        val arr = try { JSONArray(p.getString(KEY_PARCELS, "[]")) } catch (e: Exception) { JSONArray() }
        val list = mutableListOf<Parcel>()
        for (i in 0 until arr.length()) {
            try {
                list.add(parseParcel(arr.getJSONObject(i)))
            } catch (e: Exception) { /* 跳过损坏数据 */ }
        }
        return list
    }

    fun save(ctx: Context, list: List<Parcel>) {
        val arr = JSONArray()
        list.forEach { arr.put(toJson(it)) }
        prefs(ctx).edit().putString(KEY_PARCELS, arr.toString()).apply()
    }

    private fun toJson(p: Parcel): JSONObject = JSONObject().apply {
        put("id", p.id); put("number", p.number); put("company", p.company)
        put("companyName", p.companyName); put("status", p.status); put("statusText", p.statusText)
        put("updateTime", p.updateTime); put("note", p.note); put("phone", p.phone)
        put("notify", p.notify); put("archived", p.archived); put("addedAt", p.addedAt)
        put("traces", JSONArray().apply { p.traces.forEach { put(JSONObject().put("time", it.time).put("text", it.text)) } })
    }

    private fun parseParcel(o: JSONObject): Parcel {
        val traces = mutableListOf<Trace>()
        val ta = o.optJSONArray("traces") ?: JSONArray()
        for (i in 0 until ta.length()) {
            val t = ta.getJSONObject(i)
            traces.add(Trace(t.optString("time"), t.optString("text")))
        }
        return Parcel(
            id = o.optString("id", UUID.randomUUID().toString()),
            number = o.optString("number"), company = o.optString("company"),
            companyName = o.optString("companyName"), status = o.optString("status", "transit"),
            statusText = o.optString("statusText"), updateTime = o.optString("updateTime"),
            traces = traces, note = o.optString("note"), phone = o.optString("phone"),
            notify = o.optBoolean("notify", true), archived = o.optBoolean("archived", false),
            addedAt = o.optLong("addedAt", System.currentTimeMillis()),
        )
    }

    private fun demoParcels(): MutableList<Parcel> {
        fun mk(code: String, number: String, status: String, statusText: String, traces: List<Pair<String, String>>, note: String) = Parcel(
            id = UUID.randomUUID().toString(), number = number, company = code,
            companyName = Meta.company(code).name, status = status, statusText = statusText,
            traces = traces.map { Trace(it.first, it.second) }.toMutableList(),
            updateTime = traces.firstOrNull()?.first ?: "", note = note, notify = false,
        )
        return mutableListOf(
            mk("shunfeng", "SF1583927465102", "delivering", "派送中", listOf(
                "11-29 22:10" to "快件正在派送中，快递员【王师傅 138****5621】正在为您配送，请保持电话畅通",
                "11-29 18:30" to "快件到达【深圳南山科技园营业部】",
                "11-29 13:20" to "快件离开【深圳宝安集散点】，正在发往下一站",
            ), "新电脑"),
            mk("zhongtong", "773016903546482", "signed", "已签收", listOf(
                "11-28 21:06" to "您的快件已派送至【肖皮口邮政快递】，凭取件码领取",
                "11-28 16:08" to "快件正在派送中，请准备签收",
            ), ""),
            mk("jtexpress", "JT9958123746810", "transit", "运输中", listOf(
                "11-29 15:30" to "快件离开【杭州萧山中转场】，发往【成都双流中转场】",
                "11-29 09:12" to "快件到达【杭州萧山中转场】",
            ), "网购"),
        )
    }
}
