package com.zmanimapp.app

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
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

    /** Refreshes the countdown on the next zman and on opened rows without rebinding them. */
    fun updateCountdowns(list: RecyclerView) {
        for (i in 0 until list.childCount) {
            val holder = list.getChildViewHolder(list.getChildAt(i)) as ViewHolder
            val item = items.getOrNull(holder.bindingAdapterPosition) ?: continue
            if (item.isNext || item.label in expandedLabels) holder.timeInfo.text = timeInfoString(item)
        }
    }

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val label: TextView = view.findViewById(R.id.zmanLabel)
        val time: TextView = view.findViewById(R.id.zmanTime)
        val nextBadge: TextView = view.findViewById(R.id.nextBadge)
        val timeInfo: TextView = view.findViewById(R.id.timeInfoText)
        val detail: View = view.findViewById(R.id.detailLine)
        val divider: View = view.findViewById(R.id.divider)
        val row: View = view
        var animator: ValueAnimator? = null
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
        holder.label.isSelected = true // starts the scrolling of long names
        holder.time.text = item.time
        holder.nextBadge.visibility = if (item.isNext) View.VISIBLE else View.INVISIBLE
        val ctx = holder.row.context
        // Zmanim already behind us (only while today's list has an upcoming one) are shown softer.
        val passed = !item.isNext && items.any { it.isNext } && !item.rawTime.after(Date())
        if (item.isNext) {
            holder.row.setBackgroundResource(R.drawable.bg_row_next)
            holder.divider.visibility = View.INVISIBLE
            holder.label.setTypeface(null, android.graphics.Typeface.BOLD)
            holder.time.setTypeface(null, android.graphics.Typeface.BOLD)
            holder.label.setTextColor(ContextCompat.getColor(ctx, R.color.zg_primary))
            holder.time.setTextColor(ContextCompat.getColor(ctx, R.color.zg_primary))
            holder.timeInfo.setTextColor(ContextCompat.getColor(ctx, R.color.zg_gold_text))
        } else {
            holder.row.setBackgroundColor(0x00000000)
            // No line right above the highlighted row, so nothing touches its edge.
            holder.divider.visibility = if (items.getOrNull(position + 1)?.isNext == true) View.INVISIBLE else View.VISIBLE
            holder.label.setTypeface(null, android.graphics.Typeface.NORMAL)
            holder.time.setTypeface(null, android.graphics.Typeface.NORMAL)
            val text = if (passed) R.color.zg_past else R.color.zg_foreground
            holder.label.setTextColor(ContextCompat.getColor(ctx, text))
            holder.time.setTextColor(ContextCompat.getColor(ctx, if (passed) R.color.zg_past else R.color.zg_primary))
            holder.timeInfo.setTextColor(ContextCompat.getColor(ctx, R.color.zg_muted_foreground))
        }

        holder.animator?.cancel()
        holder.animator = null
        holder.detail.layoutParams = holder.detail.layoutParams.apply { height = ViewGroup.LayoutParams.WRAP_CONTENT }
        // The next zman always shows how long is left; other rows show it when pressed.
        val showInfo = item.isNext || item.label in expandedLabels
        holder.timeInfo.text = if (showInfo) timeInfoString(item) else ""
        holder.detail.visibility = if (showInfo) View.VISIBLE else View.GONE

        holder.row.setOnClickListener {
            if (item.isNext) return@setOnClickListener
            val open = item.label !in expandedLabels
            if (open) expandedLabels.add(item.label) else expandedLabels.remove(item.label)
            slide(holder, item, open)
        }
        holder.row.setOnFocusChangeListener { view, focused ->
            if (focused) center(view)
            hideDividersAround(holder, view, focused)
        }
    }

    /** While a row has d-pad focus, the lines above and below it are hidden so none poke out of its outline. */
    private fun hideDividersAround(holder: ViewHolder, view: View, focused: Boolean) {
        val position = holder.bindingAdapterPosition
        if (position == RecyclerView.NO_POSITION) return
        val list = view.parent as? RecyclerView
        val above = list?.findViewHolderForAdapterPosition(position - 1) as? ViewHolder
        if (above != null && items.getOrNull(position)?.isNext != true) {
            above.divider.visibility = if (focused || items[position].isNext) View.INVISIBLE else View.VISIBLE
        }
        holder.divider.visibility = when {
            focused || items[position].isNext || items.getOrNull(position + 1)?.isNext == true -> View.INVISIBLE
            else -> View.VISIBLE
        }
    }

    /** Scrolls so the given row sits in the middle of the list (as far as the ends allow). */
    private fun center(row: View) {
        row.post {
            val list = row.parent as? RecyclerView ?: return@post
            list.smoothScrollBy(0, row.top + row.height / 2 - list.height / 2)
        }
    }

    /** Opens or closes a row where it is, without moving the list. */
    private fun slide(holder: ViewHolder, item: ZmanRowItem, open: Boolean) {
        val detail = holder.detail
        val from = if (detail.visibility == View.VISIBLE) detail.height else 0
        holder.animator?.cancel()
        if (open) holder.timeInfo.text = timeInfoString(item)

        detail.layoutParams = detail.layoutParams.apply { height = ViewGroup.LayoutParams.WRAP_CONTENT }
        detail.measure(
            View.MeasureSpec.makeMeasureSpec(holder.row.width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val to = if (open) detail.measuredHeight else 0
        detail.layoutParams = detail.layoutParams.apply { height = from }
        detail.visibility = View.VISIBLE

        holder.animator = ValueAnimator.ofInt(from, to).apply {
            duration = 200
            addUpdateListener { step ->
                detail.layoutParams = detail.layoutParams.apply { height = step.animatedValue as Int }
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) { cancelled = true }
                override fun onAnimationEnd(animation: Animator) {
                    if (cancelled) return
                    if (!open) detail.visibility = View.GONE
                    detail.layoutParams = detail.layoutParams.apply { height = ViewGroup.LayoutParams.WRAP_CONTENT }
                    if (open) holder.row.post { revealBottom(holder.row) }
                }
            })
            start()
        }
    }

    /** Only if the opened row is cut off at the bottom: scrolls just enough to show it. */
    private fun revealBottom(row: View) {
        val list = row.parent as? RecyclerView ?: return
        val hidden = row.bottom - list.height
        if (hidden > 0) list.smoothScrollBy(0, hidden)
    }

    override fun getItemCount(): Int = items.size
}