package com.zmanimapp.app

import android.graphics.Typeface
import android.graphics.drawable.Animatable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class ZmanimSelectionActivity : AppCompatActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(ScreenFit.wrap(newBase))
    }


    private lateinit var settings: ZmanimSettings

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun color(res: Int): Int = ContextCompat.getColor(this, res)

    private fun roundRect(fillColor: Int, radiusDp: Int, strokeColor: Int? = null, strokeWidthDp: Int = 0): GradientDrawable {
        val d = GradientDrawable()
        d.shape = GradientDrawable.RECTANGLE
        d.cornerRadius = dp(radiusDp).toFloat()
        d.setColor(fillColor)
        if (strokeColor != null) d.setStroke(dp(strokeWidthDp), strokeColor)
        return d
    }

    private fun iconView(drawableRes: Int, sizeDp: Int, tintColor: Int): ImageView {
        return ImageView(this).apply {
            setImageResource(drawableRes)
            setColorFilter(tintColor)
            layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
        }
    }

    /** One line that scrolls sideways when it doesn't fit. */
    private fun scrollingText(value: String, size: Float, colorRes: Int): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color(colorRes))
            setSingleLine(true)
            ellipsize = TextUtils.TruncateAt.MARQUEE
            marqueeRepeatLimit = -1
        }
    }

    override fun onPause() {
        super.onPause()
        // So the status bar shows the newly picked zmanim right away.
        NextZmanNotification.update(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsManager.load(this)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(color(R.color.zg_background))

        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        header.background = ContextCompat.getDrawable(this, R.drawable.bg_header_gradient)
        header.setPadding(dp(12), dp(8), dp(12), dp(8))
        val backBtn = iconView(R.drawable.ic_chevron_left, 20, color(R.color.zg_white)).apply {
            layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(10) }
            isClickable = true
            isFocusable = true
            foreground = ContextCompat.getDrawable(this@ZmanimSelectionActivity, R.drawable.focus_outline)
            setOnClickListener { finish() }
        }
        val title = TextView(this).apply {
            text = "Displayed Zmanim"
            setTextColor(color(R.color.zg_white))
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        header.addView(backBtn)
        header.addView(title)
        root.addView(header)

        val scroll = CenteringScrollView(this)
        scroll.isFocusable = false
        val content = LinearLayout(this)
        content.orientation = LinearLayout.VERTICAL
        content.setPadding(dp(10), dp(8), dp(10), dp(10))

        val subtitle = TextView(this).apply {
            text = "Choose which zmanim appear on the main screen."
            textSize = 10f
            setTextColor(color(R.color.zg_muted_foreground))
            setPadding(dp(4), 0, 0, dp(5))
        }
        content.addView(subtitle)

        var firstRow: View? = null
        for ((group, zmanim) in ZmanimConfig.ALL_ZMANIM.groupBy { it.group }) {
            content.addView(TextView(this).apply {
                text = group
                textSize = 11f
                setTextColor(color(R.color.zg_primary))
                setTypeface(typeface, Typeface.BOLD)
                setPadding(dp(4), dp(6), 0, dp(3))
            })

            val card = LinearLayout(this)
            card.orientation = LinearLayout.VERTICAL
            card.background = roundRect(color(R.color.zg_card), 12, color(R.color.zg_border), 1)
            card.setPadding(dp(3), dp(3), dp(3), dp(3))

            for (z in zmanim) {
                val row = LinearLayout(this)
                row.orientation = LinearLayout.HORIZONTAL
                row.gravity = Gravity.CENTER_VERTICAL
                row.setPadding(dp(8), dp(4), dp(8), dp(4))
                row.isClickable = true
                row.isFocusable = true
                row.foreground = ContextCompat.getDrawable(this, R.drawable.focus_outline)

                val names = LinearLayout(this)
                names.orientation = LinearLayout.VERTICAL
                names.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    .apply { marginEnd = dp(8) }
                val name = scrollingText(ZmanimConfig.labelFor(z.key, settings.customDegrees), 12f, R.color.zg_foreground)
                val note = scrollingText(ZmanimConfig.noteFor(z, settings.customDegrees), 10f, R.color.zg_muted_foreground)
                names.addView(name)
                names.addView(note)

                var checked = settings.mainScreenZmanim.contains(z.key)
                val checkDot = ImageView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(20), dp(20))
                    setImageResource(if (checked) R.drawable.vd_toggle_on else R.drawable.vd_toggle_off)
                }

                row.setOnClickListener {
                    checked = !checked
                    checkDot.setImageResource(if (checked) R.drawable.avd_toggle_to_on else R.drawable.avd_toggle_to_off)
                    (checkDot.drawable as? Animatable)?.start()
                    val updated = if (checked) settings.mainScreenZmanim + z.key else settings.mainScreenZmanim - z.key
                    settings = settings.copy(mainScreenZmanim = updated)
                    SettingsManager.save(this, settings)
                }
                // Only the selected row scrolls its text, which keeps the page light.
                row.setOnFocusChangeListener { _, focused ->
                    name.isSelected = focused
                    note.isSelected = focused
                }
                row.addView(names)
                row.addView(checkDot)
                card.addView(row)
                if (firstRow == null) firstRow = row
            }
            content.addView(card)
        }

        scroll.addView(content)
        root.addView(scroll)
        setContentView(root); ScreenFit.padForSystemBars(this)
        content.post { firstRow?.requestFocus() }
    }
}