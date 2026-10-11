package com.zmanimapp.app

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class ZmanimSelectionActivity : AppCompatActivity() {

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

    private fun ovalToggle(checked: Boolean): GradientDrawable {
        val d = GradientDrawable()
        d.shape = GradientDrawable.OVAL
        if (checked) {
            d.setColor(color(R.color.zg_primary))
        } else {
            d.setColor(Color.TRANSPARENT)
            d.setStroke(dp(1), color(R.color.zg_border))
        }
        return d
    }

    private fun iconView(drawableRes: Int, sizeDp: Int, tintColor: Int): ImageView {
        return ImageView(this).apply {
            setImageResource(drawableRes)
            setColorFilter(tintColor)
            layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
        }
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

        val scroll = ScrollView(this)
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

        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.background = roundRect(color(R.color.zg_card), 12, color(R.color.zg_border), 1)
        card.setPadding(dp(4), dp(4), dp(4), dp(4))

        for (z in ZmanimConfig.ALL_ZMANIM) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.setPadding(dp(8), dp(6), dp(8), dp(6))
            row.isClickable = true
            row.isFocusable = true
            row.foreground = ContextCompat.getDrawable(this, R.drawable.focus_outline)

            val label = TextView(this).apply {
                text = z.settingsLabel
                textSize = 12f
                setTextColor(color(R.color.zg_foreground))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }

            val checked0 = settings.mainScreenZmanim.contains(z.key)
            val checkDot = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(20), dp(20))
                background = ovalToggle(checked0)
                tag = checked0
            }
            val checkIcon = ImageView(this).apply {
                setImageResource(R.drawable.ic_check)
                setColorFilter(color(R.color.zg_white))
                layoutParams = FrameLayout.LayoutParams(dp(11), dp(11), Gravity.CENTER)
                visibility = if (checked0) View.VISIBLE else View.GONE
            }
            checkDot.addView(checkIcon)

            row.setOnClickListener {
                val nowChecked = !(checkDot.tag as Boolean)
                checkDot.tag = nowChecked
                checkDot.background = ovalToggle(nowChecked)
                checkIcon.visibility = if (nowChecked) View.VISIBLE else View.GONE
                val updated = if (nowChecked) settings.mainScreenZmanim + z.key else settings.mainScreenZmanim - z.key
                settings = settings.copy(mainScreenZmanim = updated)
                SettingsManager.save(this, settings)
            }
            row.addView(label)
            row.addView(checkDot)
            card.addView(row)
        }
        content.addView(card)

        scroll.addView(content)
        root.addView(scroll)
        setContentView(root)
    }
}