package com.example.parcelhub.ui

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.parcelhub.R
import com.example.parcelhub.data.Meta
import com.example.parcelhub.data.Parcel

class ParcelAdapter(
    private val items: MutableList<Parcel>,
    private val onClick: (Parcel) -> Unit,
) : RecyclerView.Adapter<ParcelAdapter.VH>() {

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val badge: TextView = v.findViewById(R.id.item_badge)
        val company: TextView = v.findViewById(R.id.item_company)
        val number: TextView = v.findViewById(R.id.item_number)
        val status: TextView = v.findViewById(R.id.item_status)
        val latest: TextView = v.findViewById(R.id.item_latest)
        val time: TextView = v.findViewById(R.id.item_time)
        val note: TextView = v.findViewById(R.id.item_note)
        val stripe: View = v.findViewById(R.id.item_stripe)
    }

    override fun onCreateViewHolder(parent: ViewGroup, type: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_parcel, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(h: VH, pos: Int) {
        val p = items[pos]
        val cm = Meta.company(p.company, p.companyName)
        val color = Color.parseColor(Meta.STATUS_COLOR[p.status] ?: "#3B82F6")
        h.badge.text = cm.short
        h.badge.setBackgroundColor(Color.parseColor(cm.color))
        h.company.text = cm.name
        h.number.text = p.number
        h.status.text = p.statusText.ifBlank { Meta.STATUS_LABEL[p.status] ?: "" }
        h.status.setTextColor(color)
        h.status.setBackgroundColor(with(color) { Color.argb(28, Color.red(this), Color.green(this), Color.blue(this)) })
        h.latest.text = p.traces.firstOrNull()?.text ?: "暂无物流轨迹"
        h.time.text = p.updateTime.takeLast(11).trim()
        h.stripe.setBackgroundColor(color)
        if (p.note.isNotBlank()) {
            h.note.visibility = View.VISIBLE
            h.note.text = "📌 ${p.note}"
        } else {
            h.note.visibility = View.GONE
        }
        h.itemView.setOnClickListener { onClick(p) }
    }

    override fun getItemCount() = items.size

    fun setData(list: List<Parcel>) {
        items.clear(); items.addAll(list); notifyDataSetChanged()
    }
}
