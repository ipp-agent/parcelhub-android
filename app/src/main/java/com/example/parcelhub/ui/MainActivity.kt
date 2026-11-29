package com.example.parcelhub.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.example.parcelhub.R
import com.example.parcelhub.data.*
import com.example.parcelhub.worker.ParcelCheckWorker
import com.example.parcelhub.worker.ScheduleManager
import com.example.parcelhub.worker.KeepAliveService
import com.example.parcelhub.widget.WidgetRefreshHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class MainActivity : AppCompatActivity() {
    private lateinit var parcels: MutableList<Parcel>
    private lateinit var adapter: ParcelAdapter
    private lateinit var swipe: SwipeRefreshLayout
    private var filter = "all"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        ParcelCheckWorker.ensureChannel(this)
        askNotificationPermission()

        parcels = ParcelStore.load(this)
        setupList()
        setupTabs()
        buildQueryPage()
        buildSettingsPage()
        ScheduleManager.schedule(this)
        if (ParcelStore.isKeepAlive(this)) KeepAliveService.start(this)
        refreshList()
    }

    override fun onResume() {
        super.onResume()
        parcels = ParcelStore.load(this)
        refreshList()
    }

    // ---------- 列表 ----------
    private fun setupList() {
        adapter = ParcelAdapter(parcels) { openDetail(it) }
        findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.recyclerView).apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = this@MainActivity.adapter
        }
        swipe = findViewById(R.id.swipeRefresh)
        swipe.setColorSchemeColors(Color.parseColor("#2563EB"))
        swipe.setOnRefreshListener {
            CoroutineScope(Dispatchers.Main).launch {
                refreshAllFromNetwork()
                swipe.isRefreshing = false
            }
        }
        findViewById<TextView>(R.id.tvRefresh).setOnClickListener {
            CoroutineScope(Dispatchers.Main).launch {
                Toast.makeText(this@MainActivity, "正在刷新…", Toast.LENGTH_SHORT).show()
                refreshAllFromNetwork()
                Toast.makeText(this@MainActivity, "刷新完成", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun refreshList() {
        val list = when (filter) {
            "all" -> parcels.filter { !it.archived }
            "transit", "delivering", "signed", "exception" -> parcels.filter { !it.archived && it.status == filter }
            "archived" -> parcels.filter { it.archived }
            else -> parcels.filter { !it.archived }
        }.sortedByDescending { it.addedAt }.toMutableList()
        adapter.setData(list)

        val active = parcels.filter { !it.archived }
        findViewById<TextView>(R.id.tvStat).text =
            "在管 ${active.size} · 运输 ${active.count { it.status == "transit" }} · 派送 ${active.count { it.status == "delivering" }} · 签收 ${active.count { it.status == "signed" }}"
    }

    private suspend fun refreshAllFromNetwork() {
        val targets = parcels.filter { !it.archived }
        var changed = 0
        for (p in targets) {
            val res = ApiClient.query(p.number, p.company, p.phone)
            if (res.ok && res.info != null) {
                val info = res.info
                val c = p.status != info.status || p.statusText != info.statusText
                p.status = info.status; p.statusText = info.statusText
                p.updateTime = info.updateTime; p.traces = info.traces.toMutableList()
                if (c) changed++
            }
        }
        ParcelStore.save(this, parcels)
        WidgetRefreshHelper.refresh(this)
        refreshList()
        withContext(Dispatchers.Main) { }
    }

    private fun openDetail(p: Parcel) {
        val intent = Intent(this, DetailActivity::class.java).apply {
            putExtra("id", p.id)
        }
        startActivity(intent)
    }

    // ---------- Tabs ----------
    private fun setupTabs() {
        val pages = mapOf(
            R.id.tabList to (R.id.page_list to R.id.tabList),
            R.id.tabQuery to (R.id.page_query to R.id.tabQuery),
            R.id.tabSettings to (R.id.page_settings to R.id.tabSettings),
        )
        val pageIds = listOf(R.id.page_list, R.id.page_query, R.id.page_settings)
        val tabIds = listOf(R.id.tabList, R.id.tabQuery, R.id.tabSettings)
        fun select(tab: Int) {
            pageIds.forEach { findViewById<View>(it).visibility = if (pages[tab]!!.first == it) View.VISIBLE else View.GONE }
            tabIds.forEach {
                val b = findViewById<Button>(it)
                b.setTextColor(if (it == tab) Color.parseColor("#2563EB") else Color.parseColor("#94A3B8"))
            }
        }
        findViewById<Button>(R.id.tabList).setOnClickListener { select(R.id.tabList) }
        findViewById<Button>(R.id.tabQuery).setOnClickListener { select(R.id.tabQuery) }
        findViewById<Button>(R.id.tabSettings).setOnClickListener { select(R.id.tabSettings) }
    }

    // ---------- 查询页 ----------
    private fun buildQueryPage() {
        val box = findViewById<LinearLayout>(R.id.query_container)
        box.removeAllViews()

        val title = TextView(this).apply {
            text = "查询快递"; textSize = 20f; setTextColor(Color.parseColor("#16213E")); typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        val sub = TextView(this).apply {
            text = "输入单号查询真实物流，支持 812 家快递公司"; textSize = 12f; setTextColor(Color.parseColor("#94A3B8"))
        }
        box.addView(title); box.addView(sub)

        val numberEt = editText("快递单号", "粘贴或输入快递单号")
        val companySp = Spinner(this).apply {
            val items = listOf("自动识别","顺丰速运","中通快递","圆通速递","申通快递","韵达快递","极兔速递","京东物流","EMS","中国邮政","德邦快递","跨越速运")
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_item, items).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
        }
        val phoneEt = editText("手机号后四位（顺丰/中通/德邦需要）", "例如 1234")
        phoneEt.inputType = InputType.TYPE_CLASS_NUMBER
        phoneEt.filters = arrayOf(android.text.InputFilter.LengthFilter(4))
        val notifyCb = CheckBox(this).apply { text = "添加后开启状态提醒"; isChecked = true; setTextColor(Color.parseColor("#64748B")); textSize = 13f }

        val queryBtn = Button(this).apply {
            text = "查询并添加"
            setBackgroundColor(Color.parseColor("#2563EB")); setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(MATCH, dp(46)).apply { topMargin = dp(8) }
        }
        val resultBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val tip = TextView(this).apply {
            text = "说明：手机号一键查所有快递需电商平台账号授权，个人应用无法实现。本应用采用单号查询 + 手机号后四位验证，是目前合规可行的方案。"
            textSize = 11f; setTextColor(Color.parseColor("#64748B"))
            setBackgroundColor(Color.parseColor("#EFF4FF")); gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }

        box.addView(sectionLabel("快递单号")); box.addView(numberEt)
        box.addView(sectionLabel("快递公司（可自动识别）")); box.addView(companySp)
        box.addView(sectionLabel("手机号后四位（选填）")); box.addView(phoneEt)
        box.addView(notifyCb); box.addView(queryBtn); box.addView(resultBox)
        box.addView(tip)

        queryBtn.setOnClickListener {
            val num = numberEt.text.toString().trim()
            if (num.isBlank()) { Toast.makeText(this, "请输入快递单号", Toast.LENGTH_SHORT).show(); return@setOnClickListener }
            queryBtn.isEnabled = false; queryBtn.text = "查询中…"
            CoroutineScope(Dispatchers.Main).launch {
                val code = companyCodeFor(companySp.selectedItemPosition)
                val res = ApiClient.query(num, code, phoneEt.text.toString().trim())
                queryBtn.isEnabled = true; queryBtn.text = "查询并添加"
                if (!res.ok || res.info == null) {
                    Toast.makeText(this@MainActivity, res.msg, Toast.LENGTH_LONG).show()
                    resultBox.removeAllViews()
                    resultBox.addView(TextView(this@MainActivity).apply {
                        text = "❌ ${res.msg}"; textSize = 13f; setTextColor(Color.parseColor("#EF4444")); setPadding(0, dp(12), 0, dp(12))
                    })
                    return@launch
                }
                val info = res.info
                val exists = parcels.find { it.number == info.number }
                if (exists != null) {
                    exists.status = info.status; exists.statusText = info.statusText
                    exists.updateTime = info.updateTime; exists.traces = info.traces.toMutableList()
                    if (phoneEt.text.isNotBlank()) exists.phone = phoneEt.text.toString().trim()
                    Toast.makeText(this@MainActivity, "已存在，轨迹已更新", Toast.LENGTH_SHORT).show()
                } else {
                    parcels.add(0, Parcel(
                        id = UUID.randomUUID().toString(), number = info.number, company = info.company,
                        companyName = info.companyName, status = info.status, statusText = info.statusText,
                        updateTime = info.updateTime, traces = info.traces.toMutableList(),
                        phone = phoneEt.text.toString().trim(), notify = notifyCb.isChecked,
                    ))
                    Toast.makeText(this@MainActivity, "已添加到快递列表", Toast.LENGTH_SHORT).show()
                }
                ParcelStore.save(this@MainActivity, parcels)
                refreshList(); WidgetRefreshHelper.refresh(this@MainActivity)
                numberEt.text?.clear()
                showResult(resultBox, info)
            }
        }
    }

    private fun showResult(box: LinearLayout, info: ParcelInfo) {
        box.removeAllViews()
        box.addView(TextView(this).apply {
            text = "✓ ${info.companyName} · ${info.statusText}"
            textSize = 14f; setTextColor(Color.parseColor("#16A34A")); typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(0, dp(16), 0, dp(8))
        })
        info.traces.take(6).forEachIndexed { i, t ->
            box.addView(TextView(this).apply {
                text = "${if (i == 0) "● " else "○ "}${t.time}  ${t.text}"
                textSize = 12f; setTextColor(if (i == 0) Color.parseColor("#16213E") else Color.parseColor("#64748B"))
                setPadding(dp(8), dp(5), 0, dp(5))
            })
        }
    }

    // ---------- 设置页 ----------
    private fun buildSettingsPage() {
        val box = findViewById<LinearLayout>(R.id.settings_container)
        box.removeAllViews()
        box.addView(TextView(this).apply {
            text = "设置与说明"; textSize = 20f; setTextColor(Color.parseColor("#16213E")); typeface = android.graphics.Typeface.DEFAULT_BOLD
        })

        box.addView(infoCard("数据来源", "物流轨迹来自快递100 公共数据接口，覆盖 812 家快递公司。"))
        box.addView(infoCard("后台通知", "APP 每 15 分钟在后台检查一次快递状态，有变化会发送通知。请确保通知权限已开启，并将本应用加入电池优化白名单以获得稳定后台运行。"))

        val notifySw = Switch(this).apply { isChecked = ParcelStore.isNotifyEnabled(this@MainActivity) }
        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        row1.addView(TextView(this).apply { text = "开启后台状态提醒"; textSize = 14f; layoutParams = LinearLayout.LayoutParams(0, MATCH, 1f) })
        row1.addView(notifySw)
        notifySw.setOnCheckedChangeListener { _, checked ->
            ParcelStore.setNotifyEnabled(this@MainActivity, checked)
            if (checked) ScheduleManager.schedule(this@MainActivity) else ScheduleManager.cancel(this@MainActivity)
        }
        box.addView(cardWrap(row1))

        val keepSw = Switch(this).apply { isChecked = ParcelStore.isKeepAlive(this@MainActivity) }
        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        row2.addView(TextView(this).apply { text = "常驻后台模式（更稳定）"; textSize = 14f; layoutParams = LinearLayout.LayoutParams(0, MATCH, 1f) })
        row2.addView(keepSw)
        keepSw.setOnCheckedChangeListener { _, checked ->
            ParcelStore.setKeepAlive(this@MainActivity, checked)
            if (checked) { KeepAliveService.start(this@MainActivity); Toast.makeText(this, "已开启常驻通知", Toast.LENGTH_SHORT).show() }
            else KeepAliveService.stop(this@MainActivity)
        }
        box.addView(cardWrap(row2))

        val btnPerm = button("开启通知权限") {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
            } else Toast.makeText(this, "通知权限已开启", Toast.LENGTH_SHORT).show()
        }
        box.addView(btnPerm)
        box.addView(button("立即刷新全部快递") {
            CoroutineScope(Dispatchers.Main).launch { refreshAllFromNetwork(); Toast.makeText(this@MainActivity, "刷新完成", Toast.LENGTH_SHORT).show() }
        })
        box.addView(button("清空所有数据") {
            AlertDialog.Builder(this).setTitle("确认清空").setMessage("确定删除所有快递数据吗？不可恢复。")
                .setPositiveButton("清空") { _, _ -> parcels.clear(); ParcelStore.save(this, parcels); refreshList(); WidgetRefreshHelper.refresh(this); Toast.makeText(this, "已清空", Toast.LENGTH_SHORT).show() }
                .setNegativeButton("取消", null).show()
        })
        box.addView(TextView(this).apply {
            text = "\n包裹管家 v1.0 · Android 原生版"; textSize = 11f; gravity = Gravity.CENTER; setTextColor(Color.parseColor("#94A3B8"))
        })
    }

    // ---------- 辅助 ----------
    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
        }
    }

    private fun companyCodeFor(pos: Int) = listOf("","shunfeng","zhongtong","yuantong","shentong","yunda","jtexpress","jd","ems","youzhengguonei","debang","kuayue").getOrNull(pos) ?: ""

    private fun editText(hint: String, label: String) = EditText(this).apply {
        this.hint = hint; textSize = 14f
        setBackgroundColor(Color.WHITE); setPadding(dp(14), dp(12), dp(14), dp(12))
        layoutParams = LinearLayout.LayoutParams(MATCH, dp(46))
    }

    private fun sectionLabel(text: String) = TextView(this).apply {
        this.text = text; textSize = 13f; setTextColor(Color.parseColor("#16213E")); typeface = android.graphics.Typeface.DEFAULT_BOLD
        setPadding(0, dp(12), 0, dp(6))
    }

    private fun infoCard(title: String, body: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(Color.WHITE)
        setPadding(dp(14), dp(14), dp(14), dp(14))
        layoutParams = LinearLayout.LayoutParams(MATCH, MATCH).apply { bottomMargin = dp(10) }
        addView(TextView(this@MainActivity).apply { text = title; textSize = 14f; setTextColor(Color.parseColor("#16213E")); typeface = android.graphics.Typeface.DEFAULT_BOLD })
        addView(TextView(this@MainActivity).apply { text = body; textSize = 12f; setTextColor(Color.parseColor("#64748B")); setPadding(0, dp(5), 0, 0) })
    }

    private fun cardWrap(v: View) = FrameLayout(this).apply {
        setBackgroundColor(Color.WHITE); layoutParams = LinearLayout.LayoutParams(MATCH, MATCH).apply { bottomMargin = dp(10) }
        addView(v)
    }

    private fun button(text: String, action: () -> Unit) = Button(this).apply {
        this.text = text; setBackgroundColor(Color.WHITE); setTextColor(Color.parseColor("#2563EB")); setAllCaps(false)
        layoutParams = LinearLayout.LayoutParams(MATCH, dp(44)).apply { bottomMargin = dp(10) }
        setOnClickListener { action() }
    }

    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
