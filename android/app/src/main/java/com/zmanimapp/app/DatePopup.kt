package com.zmanimapp.app

import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity

/**
 * A pop-up card inside the activity's own window. It is built and laid out while hidden,
 * so showing it only has to make it visible.
 */
class DatePopup(private val activity: AppCompatActivity, private val card: View) {

    private val content: ViewGroup = activity.findViewById(android.R.id.content)
    private val page = content.getChildAt(0) as ViewGroup
    private val scrim = FrameLayout(activity)
    private var returnFocus: View? = null
    var onClosed: (() -> Unit)? = null
    val isShowing: Boolean get() = scrim.visibility == View.VISIBLE

    private val backCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = dismiss()
    }

    init {
        val margin = (6 * activity.resources.displayMetrics.density).toInt()
        scrim.setBackgroundColor(0x99000000.toInt())
        scrim.visibility = View.INVISIBLE
        scrim.setOnClickListener { dismiss() }
        scrim.isFocusable = false
        card.isClickable = true
        scrim.addView(card, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER
        ).apply { setMargins(margin, 0, margin, 0) })
        content.addView(scrim, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        activity.onBackPressedDispatcher.addCallback(activity, backCallback)
    }

    fun show() {
        returnFocus = activity.currentFocus
        // Keeps the d-pad inside the calendar while it is open.
        page.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        scrim.visibility = View.VISIBLE
        backCallback.isEnabled = true
        card.post { (card.findViewWithTag<View>("selected") ?: card).requestFocus() }
    }

    fun dismiss() {
        if (!isShowing) return
        scrim.visibility = View.INVISIBLE
        backCallback.isEnabled = false
        page.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
        returnFocus?.requestFocus()
        onClosed?.invoke()
    }

    fun remove() {
        backCallback.remove()
        content.removeView(scrim)
    }
}
