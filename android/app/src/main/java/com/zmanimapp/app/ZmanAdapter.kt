package com.zmanimapp.app

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.util.Date
import kotlin.math.abs

data class ZmanRowItem(
    val label: String,
    val time: String,
    val rawTime: Date,
    val isNext: Boolean
)

class ZmanAdapter(
    private var items: List<ZmanRowItem>
) : RecyclerView.Adapter<ZmanAdapter.ViewHolder>() {

    private val expandedLabels = mutableSetOf<String>()

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val label: TextView = view.findViewById(R.id.zmanLabel)
        val time: TextView = view.findViewById(R.id.zmanTime)
        val timeInfo: TextView = view.findViewById(R.id.timeInfoText)
        val row: View = view
    }

    fun updateItems(newItems: List<ZmanRowItem>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_zman, parent, false)
        return ViewHolder(view)
    }

    private fun timeInfoString(item: ZmanRowItem): String {
        val now = Date()
        val diffMs = item.rawTime.time - now.time
        val absMs = abs(diffMs)
        val totalMinutes = absMs / 60000
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        val durationStr = when {
            totalMinutes < 1 -> "less than a minute"
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            else -> "${minutes}m"
        }
        return if (diffMs > 0) "$durationStr left" else "$durationStr ago"
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]
        holder.label.text = item.label
        holder.time.text = item.time
        if (item.isNext) {
            holder.row.setBackgroundColor(0xFFFFF3CD.toInt())
            holder.label.setTypeface(null, android.graphics.Typeface.BOLD)
            holder.time.setTypeface(null, android.graphics.Typeface.BOLD)
        } else {
            holder.row.setBackgroundColor(0x00000000)
            holder.label.setTypeface(null, android.graphics.Typeface.NORMAL)
            holder.time.setTypeface(null, android.graphics.Typeface.NORMAL)
        }

        if (expandedLabels.contains(item.label)) {
            holder.timeInfo.text = timeInfoString(item)
            holder.timeInfo.visibility = View.VISIBLE
        } else {
            holder.timeInfo.visibility = View.GONE
        }

        holder.row.setOnClickListener {
            if (expandedLabels.contains(item.label)) {
                expandedLabels.remove(item.label)
            } else {
                expandedLabels.add(item.label)
            }
            notifyItemChanged(position)
        }
    }

    override fun getItemCount(): Int = items.size
}