package com.example.parcelhub.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object ApiClient {
    private const val BASE = "https://api.qsxfr.top/API/kdcx.php"

    suspend fun query(number: String, company: String = "", phone: String = ""): QueryResult = withContext(Dispatchers.IO) {
        val normalizedNumber = number.trim()
        val normalizedPhone = phone.trim()
        if (normalizedNumber.isEmpty()) return@withContext QueryResult(false, "请输入快递单号")
        if (normalizedPhone.isNotEmpty() && !normalizedPhone.matches(Regex("\\d{4}"))) {
            return@withContext QueryResult(false, "手机号后四位应为 4 位数字")
        }

        try {
            val params = StringBuilder("num=${URLEncoder.encode(normalizedNumber, "UTF-8")}")
            if (company.isNotBlank()) params.append("&com=${URLEncoder.encode(company.trim(), "UTF-8")}")
            if (normalizedPhone.isNotEmpty()) params.append("&phone=${URLEncoder.encode(normalizedPhone, "UTF-8")}")

            val conn = URL("$BASE?$params").openConnection() as HttpURLConnection
            try {
                conn.requestMethod = "GET"
                conn.connectTimeout = 12000
                conn.readTimeout = 12000
                conn.setRequestProperty("User-Agent", "ParcelHub/1.0")
                val code = conn.responseCode
                if (code != HttpURLConnection.HTTP_OK) {
                    return@withContext QueryResult(false, "查询服务暂时不可用 (HTTP $code)")
                }
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                parse(text)
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            // 不把包含单号、手机号后四位的请求 URL 或异常详情展示到界面。
            QueryResult(false, "网络请求失败，请检查网络连接或稍后重试")
        }
    }

    fun parse(text: String): QueryResult {
        if (text.isBlank()) return QueryResult(false, "接口返回为空")
        if (Regex("未查询到|查询不到|暂无物流|未收录").containsMatchIn(text))
            return QueryResult(false, "未查询到物流信息，请检查单号或补充手机号后四位")

        fun grab(re: Regex): String = re.find(text)?.groupValues?.get(1)?.trim() ?: ""
        val number = grab(Regex("运单号[：:]\\s*([^\\n]+)"))
        val companyFull = grab(Regex("快\\s*递[：:]\\s*([^\\n（]+)")).ifBlank {
            grab(Regex("快递查询\\s*·\\s*([^\\n━]+)"))
        }
        val code = grab(Regex("快\\s*递[：:][^\\n（]*（([^）]+)）"))
        var statusText = grab(Regex("状\\s*态[：:]\\s*([^\\n]+)"))
        val updateTime = grab(Regex("更新时间[：:]\\s*([^\\n]+)"))

        val traces = mutableListOf<Trace>()
        var inTrace = false
        text.lines().forEach { line ->
            if (line.contains("【物流轨迹】")) { inTrace = true; return@forEach }
            if (!inTrace) return@forEach
            val m = Regex("^(\\d{2}-\\d{2}\\s+\\d{2}:\\d{2})[\\u3000\\s]+(.+)$").find(line)
            if (m != null) traces.add(Trace(m.groupValues[1].trim(), m.groupValues[2].trim()))
        }
        if (statusText.isBlank()) statusText = traces.firstOrNull()?.text ?: "运输中"
        if (traces.isEmpty()) return QueryResult(false, "查到单号但暂无轨迹，请稍后再试")

        val cn = if (companyFull.isNotBlank()) Meta.company(code, companyFull).name else Meta.company(code).name
        return QueryResult(true, info = ParcelInfo(
            number = number, company = code, companyName = cn,
            status = Meta.classifyStatus(statusText), statusText = statusText,
            updateTime = updateTime.ifBlank { traces.first().time }, traces = traces,
        ))
    }
}
