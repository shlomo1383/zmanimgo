package com.zmanimapp.app

import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Rect
import android.view.FocusFinder
import android.view.animation.DecelerateInterpolator
import android.widget.ScrollView

/**
 * Keeps the d-pad selection in the middle with one smooth scroll per press.
 * A plain ScrollView also scrolls by itself on every focus change, and the two fight.
 */
class CenteringScrollView(context: Context) : ScrollView(context) {

    private var scroller: ObjectAnimator? = null

    // Turns off the built-in "jump to the focused view" scrolling.
    override fun computeScrollDeltaToGetChildRectOnScreen(rect: Rect): Int = 0

    override fun arrowScroll(direction: Int): Boolean {
        val next = FocusFinder.getInstance().findNextFocus(this, findFocus(), direction) ?: return false
        next.requestFocus(direction)

        val bounds = Rect()
        next.getDrawingRect(bounds)
        offsetDescendantRectToMyCoords(next, bounds)
        val furthest = maxOf(0, getChildAt(0).height - height)
        val target = (bounds.centerY() - height / 2).coerceIn(0, furthest)

        scroller?.cancel()
        scroller = ObjectAnimator.ofInt(this, "scrollY", scrollY, target).apply {
            duration = 130
            interpolator = DecelerateInterpolator()
            start()
        }
        return true
    }
}
