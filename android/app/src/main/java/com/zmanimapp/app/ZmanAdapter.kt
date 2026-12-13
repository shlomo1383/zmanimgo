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

    init {
        // Lets the list keep d-pad focus on the same zman when it reloads.
        setHasStableIds(true)
    }

    override fun getItemId(position: Int): Long = items[position].label.hashCode().toLong()

    fun nextHasPassed(now: Date): Boolean = items.any { it.isNext && !it.rawTime.after(now) }

    /** Refreshes the text of opened countdowns without rebinding rows. */
    fun updateCountdowns(list: RecyclerView) {
        for (i in 0 until list.childCount) {
            val holder = list.getChildViewHolder(list.getChildAt(i)) as ViewHolder
            val item = items.getOrNull(holder.bindingAdapterPosition) ?: continue
            if (item.label in expandedLabels) holder.timeInfo.text = timeInfoString(item)
        }
    }

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val label: TextView = view.findViewById(R.id.zmanLabel)
        val time: TextView = view.findViewById(R.id.zmanTime)
        val nextBadge: TextView = view.findViewById(R.id.nextBadge)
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
        val totalSeconds = absMs / 1000
        val hours = totalSeconds / 3600
        val minutes = totalSeconds / 60 % 60
        val seconds = totalSeconds % 60
        val durationStr = when {
            hours > 0 -> "${hours}h ${minutes}m ${seconds}s"
            minutes > 0 -> "${minutes}m ${seconds}s"
            else -> "${seconds}s"
        }
        return if (diffMs > 0) "$durationStr left" else "$durationStr ago"
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]
        holder.label.text = item.label
        holder.time.text = item.time
        holder.nextBadge.visibility = if (item.isNext) View.VISIBLE else View.GONE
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