package com.example.parcelhub.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 锁住接口返回文本的解析规则。快递100 公共接口的返回是带全角空格的文本块，
 * 一旦解析正则被改动（或上游改版），这里会先红，而不是等装到手机上才发现物流是空的。
 */
class ApiClientTest {

    private val sample = """
        运单号：SF1234567890
        快  递：顺丰速运（shunfeng）
        状  态：已签收
        更新时间：2026-12-01 12:00

        【物流轨迹】
        12-01 12:00　已签收，签收人：本人
        12-01 09:20　派送中，快递员：示例快递员 138****0000
        11-30 21:05　快件已到达【深圳福田集散中心】
    """.trimIndent()

    @Test
    fun parsesFullResponse() {
        val r = ApiClient.parse(sample)
        assertTrue("should parse ok, msg=${r.msg}", r.ok)
        val info = requireNotNull(r.info)
        assertEquals("SF1234567890", info.number)
        assertEquals("shunfeng", info.company)
        assertEquals("顺丰速运", info.companyName)
        assertEquals("signed", info.status)
        assertEquals("已签收", info.statusText)
        assertEquals("2026-12-01 12:00", info.updateTime)
        assertEquals(3, info.traces.size)
        assertEquals("12-01 12:00", info.traces[0].time)
        assertEquals("已签收，签收人：本人", info.traces[0].text)
    }

    @Test
    fun reportsEmptyResult() {
        val r = ApiClient.parse("未查询到运单号 SF1234567890 的物流信息")
        assertFalse(r.ok)
        assertTrue(r.msg.contains("未查询到物流信息"))
    }

    @Test
    fun rejectsBlankResponse() {
        val r = ApiClient.parse("   ")
        assertFalse(r.ok)
        assertTrue(r.msg.isNotBlank())
    }

    @Test
    fun rejectsResponseWithoutTraces() {
        val r = ApiClient.parse("运单号：SF1234567890\n快  递：顺丰速运（shunfeng）\n状  态：已揽收")
        assertFalse(r.ok)
        assertTrue(r.msg.contains("暂无轨迹"))
    }

    @Test
    fun fallsBackToFirstTraceWhenStatusMissing() {
        val r = ApiClient.parse(
            """
            运单号：YT9988776655
            快  递：圆通速递（yuantong）

            【物流轨迹】
            12-02 08:30　快件已发出
            """.trimIndent()
        )
        assertTrue("should parse ok, msg=${r.msg}", r.ok)
        val info = requireNotNull(r.info)
        assertEquals("transit", info.status)
        assertEquals("快件已发出", info.statusText)
        assertEquals("12-02 08:30", info.updateTime)
    }

    @Test
    fun classifiesStatusText() {
        assertEquals("signed", Meta.classifyStatus("已签收，签收人：本人"))
        assertEquals("delivering", Meta.classifyStatus("派送中，快递员正在路上"))
        assertEquals("exception", Meta.classifyStatus("拒签，快件将退回"))
        assertEquals("exception", Meta.classifyStatus("快件丢失"))
        assertEquals("transit", Meta.classifyStatus("快件已到达集散中心"))
    }

    @Test
    fun resolvesCompanyByCodeAndName() {
        assertEquals("顺丰速运", Meta.company("shunfeng").name)
        assertEquals("中通快递", Meta.company("zhongtong").name)
        assertEquals("顺丰速运", Meta.company("", "顺丰速运").name)
        assertEquals("其他快递", Meta.company("").name)
        assertEquals("shunfeng", Meta.companyCode("顺丰速运"))
        assertEquals("", Meta.companyCode("不存在的快递"))
    }
}