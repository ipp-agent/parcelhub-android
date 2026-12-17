package com.example.parcelhub.data

data class Trace(val time: String, val text: String)

data class Parcel(
    var id: String = "",
    var number: String = "",
    var company: String = "",
    var companyName: String = "",
    var status: String = "transit",
    var statusText: String = "",
    var updateTime: String = "",
    var traces: MutableList<Trace> = mutableListOf(),
    var note: String = "",
    var phone: String = "",
    var notify: Boolean = true,
    var archived: Boolean = false,
    var addedAt: Long = System.currentTimeMillis(),
)

data class ParcelInfo(
    val number: String,
    val company: String,
    val companyName: String,
    val status: String,
    val statusText: String,
    val updateTime: String,
    val traces: List<Trace>,
)

data class QueryResult(val ok: Boolean, val msg: String = "", val info: ParcelInfo? = null)

/** 将查询结果合并到完整列表，避免后台刷新时丢弃未参与查询的包裹。 */
object ParcelUpdater {
    fun apply(parcels: List<Parcel>, updates: Map<String, ParcelInfo>): List<Parcel> {
        val changed = mutableListOf<Parcel>()
        parcels.forEach { parcel ->
            val info = updates[parcel.id] ?: return@forEach
            if (parcel.status != info.status || parcel.statusText != info.statusText) {
                changed.add(parcel)
            }
            parcel.status = info.status
            parcel.statusText = info.statusText
            parcel.updateTime = info.updateTime
            parcel.traces = info.traces.toMutableList()
        }
        return changed
    }
}

object Meta {
    data class Company(val name: String, val short: String, val color: String)

    private val COMPANIES = mapOf(
        "shunfeng" to Company("顺丰速运", "SF", "#111827"),
        "zhongtong" to Company("中通快递", "中通", "#0B67CD"),
        "yuantong" to Company("圆通速递", "YT", "#E60012"),
        "shentong" to Company("申通快递", "STO", "#2F80ED"),
        "yunda" to Company("韵达快递", "YD", "#E4002B"),
        "jtexpress" to Company("极兔速递", "JT", "#D6001C"),
        "jd" to Company("京东物流", "JD", "#E1251B"),
        "ems" to Company("EMS", "EMS", "#00843D"),
        "youzhengguonei" to Company("中国邮政", "邮政", "#00843D"),
        "debang" to Company("德邦快递", "德邦", "#FF7300"),
        "kuayue" to Company("跨越速运", "跨越", "#0B4EA2"),
    )

    fun company(code: String, name: String = ""): Company {
        COMPANIES[code]?.let { return it }
        if (name.isNotBlank()) {
            COMPANIES.values.firstOrNull { name.contains(it.name.take(2)) }?.let { return it }
            return Company(name, name.take(2), "#6366F1")
        }
        return Company("其他快递", "快", "#6366F1")
    }

    fun companyCode(name: String): String =
        COMPANIES.entries.firstOrNull { name.contains(it.value.name.take(2)) }?.key ?: ""

    fun classifyStatus(text: String): String = when {
        Regex("签收|已取件|已领取|完成").containsMatchIn(text) -> "signed"
        Regex("派送|派件|投递|配送|快递员").containsMatchIn(text) -> "delivering"
        Regex("异常|疑难|退回|拒签|丢失|破损|问题|滞留").containsMatchIn(text) -> "exception"
        else -> "transit"
    }

    val STATUS_LABEL = mapOf(
        "transit" to "运输中",
        "delivering" to "派送中",
        "signed" to "已签收",
        "exception" to "异常",
        "archived" to "已归档",
    )
    val STATUS_COLOR = mapOf(
        "transit" to "#3B82F6",
        "delivering" to "#F59E0B",
        "signed" to "#16A34A",
        "exception" to "#EF4444",
        "archived" to "#94A3B8",
    )
}
