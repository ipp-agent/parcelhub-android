package com.example.parcelhub.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.parcelhub.R
import com.example.parcelhub.data.*
import com.example.parcelhub.widget.WidgetRefreshHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DetailActivity : AppCompatActivity() {
    private lateinit var parcel: Parcel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "快递详情"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val id = intent.getStringExtra("id")
        val found = ParcelStore.load(this).find { it.id == id }
        if (found == null) { Toast.makeText(this, "快递不存在", Toast.LENGTH_SHORT).show(); finish(); return }
        parcel = found

        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(90))
        }
        scroll.addView(root)

        val cm = Meta.company(parcel.company, parcel.companyName)
        val color = Color.parseColor(Meta.STATUS_COLOR[parcel.status] ?: "#3B82F6")

        // 状态卡片
        val statusCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(240, 244, 255))
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(TextView(this).apply {
            text = cm.short; textSize = 13f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { setMargins(0,0,dp(10),0) }
            setBackgroundColor(Color.parseColor(cm.color)); gravity = Gravity.CENTER
            // 圆角背景
            background = roundedBg(cm.color)
        })
        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        info.addView(TextView(this).apply { text = cm.name; textSize = 17f; setTextColor(Color.parseColor("#16213E")); typeface = Typeface.DEFAULT_BOLD })
        info.addView(TextView(this).apply { text = parcel.number; textSize = 12f; setTextColor(Color.parseColor("#64748B")) })
        head.addView(info)
        statusCard.addView(head)
        statusCard.addView(TextView(this).apply {
            text = "当前状态：${parcel.statusText}"; textSize = 16f; setTextColor(color); typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(14), 0, dp(2))
        })
        statusCard.addView(TextView(this).apply {
            text = "更新于 ${parcel.updateTime}"; textSize = 11f; setTextColor(Color.parseColor("#94A3B8"))
        })
        if (parcel.note.isNotBlank()) {
            statusCard.addView(TextView(this).apply {
                text = "📌 ${parcel.note}"; textSize = 13f; setTextColor(Color.parseColor("#16213E")); setPadding(0, dp(10), 0, 0)
            })
        }
        root.addView(statusCard)

        // 轨迹标题
        root.addView(TextView(this).apply {
            text = "物流轨迹"; textSize = 15f; setTextColor(Color.parseColor("#16213E")); typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(18), 0, dp(10))
        })

        // 轨迹时间线
        parcel.traces.forEachIndexed { i, t ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.TOP; setPadding(0, dp(6), 0, dp(6)) }
            val dot = TextView(this).apply {
                text = if (i == 0) "●" else "○"; textSize = 16f
                setTextColor(if (i == 0) color else Color.parseColor("#94A3B8"))
                layoutParams = LinearLayout.LayoutParams(dp(26), MATCH)
            }
            row.addView(dot)
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            col.addView(TextView(this).apply { text = t.time; textSize = 11f; setTextColor(if (i == 0) color else Color.parseColor("#94A3B8")) })
            col.addView(TextView(this).apply {
                text = t.text; textSize = 12.5f; setTextColor(if (i == 0) Color.parseColor("#16213E") else Color.parseColor("#64748B"))
                setPadding(0, dp(2), 0, 0)
            })
            row.addView(col)
            root.addView(row)
        }

        // 操作按钮
        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        btnRow.addView(actionBtn("复制单号") {
            val cb = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cb.setPrimaryClip(ClipData.newPlainText("单号", parcel.number))
            Toast.makeText(this, "已复制", Toast.LENGTH_SHORT).show()
        })
        btnRow.addView(actionBtn("刷新") {
            CoroutineScope(Dispatchers.Main).launch {
                Toast.makeText(this@DetailActivity, "刷新中…", Toast.LENGTH_SHORT).show()
                val res = ApiClient.query(parcel.number, parcel.company, parcel.phone)
                if (res.ok && res.info != null) {
                    val info = res.info
                    parcel.status = info.status; parcel.statusText = info.statusText
                    parcel.updateTime = info.updateTime; parcel.traces = info.traces.toMutableList()
                    val all = ParcelStore.load(this@DetailActivity)
                    all.find { it.id == parcel.id }?.let {
                        it.status = parcel.status; it.statusText = parcel.statusText
                        it.updateTime = parcel.updateTime; it.traces = parcel.traces
                    }
                    ParcelStore.save(this@DetailActivity, all)
                    WidgetRefreshHelper.refresh(this@DetailActivity)
                    recreate()
                    Toast.makeText(this@DetailActivity, "已更新", Toast.LENGTH_SHORT).show()
                } else Toast.makeText(this@DetailActivity, res.msg, Toast.LENGTH_SHORT).show()
            }
        })
        root.addView(btnRow)

        val btnRow2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        btnRow2.addView(actionBtn(if (parcel.archived) "取消归档" else "归档") {
            val all = ParcelStore.load(this@DetailActivity)
            all.find { it.id == parcel.id }?.archived = !parcel.archived
            ParcelStore.save(this@DetailActivity, all); WidgetRefreshHelper.refresh(this@DetailActivity)
            Toast.makeText(this@DetailActivity, if (parcel.archived) "已取消归档" else "已归档", Toast.LENGTH_SHORT).show()
            finish()
        })
        btnRow2.addView(actionBtn("编辑备注") { showEditNote() })
        root.addView(btnRow2)

        btnRow2.addView(actionBtn("删除") {
            AlertDialog.Builder(this).setTitle("确认删除").setMessage("删除快递 ${parcel.number}？")
                .setPositiveButton("删除") { _, _ ->
                    val all = ParcelStore.load(this@DetailActivity).filter { it.id != parcel.id }
                    ParcelStore.save(this@DetailActivity, all); WidgetRefreshHelper.refresh(this@DetailActivity)
                    finish()
                }.setNegativeButton("取消", null).show()
        })

        setContentView(scroll)
    }

    private fun showEditNote() {
        val et = EditText(this).apply { setText(parcel.note); hint = "备注名称" }
        AlertDialog.Builder(this).setTitle("编辑备注").setView(et)
            .setPositiveButton("保存") { _, _ ->
                val all = ParcelStore.load(this)
                all.find { it.id == parcel.id }?.note = et.text.toString()
                ParcelStore.save(this, all); recreate()
            }.setNegativeButton("取消", null).show()
    }

    private fun actionBtn(text: String, action: () -> Unit) = Button(this).apply {
        this.text = text; layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply { setMargins(0, dp(5), dp(4), dp(5)) }
        setBackgroundColor(Color.WHITE); setTextColor(Color.parseColor("#2563EB")); setAllCaps(false)
        setOnClickListener { action() }
    }

    private fun roundedBg(color: String) = android.graphics.drawable.GradientDrawable().apply {
        shape = android.graphics.drawable.GradientDrawable.RECTANGLE
        setColor(Color.parseColor(color)); cornerRadius = dp(10).toFloat()
    }

    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}
