package com.zmanimapp.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

/** A list of zmanim, each with one choice: its alarm, or its degrees. */
class ZmanOptionsActivity : AppCompatActivity() {
    companion object {
        const val MODE = "mode"
        const val ALARMS = "alarms"
        const val DEGREES = "degrees"

        private val degreeNames = mapOf(
            "alosBaalHatanya" to "Alos (Alter Rebbe)",
            "alotHaShachar" to "Alos (standard)",
            "misheyakirMachmir" to "Misheyakir (earliest)",
            "misheyakir" to "Misheyakir (stringent)",
            "tzaisBaalHatanya" to "Tzeis (Alter Rebbe)",
            "tzeit85deg" to "Tzeis (main)",
            "tzeit7083deg" to "Tzeis (3 stars)"
        )
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(ScreenFit.wrap(newBase))
    }

    private lateinit var settings: ZmanimSettings

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) Toast.makeText(this, "Allow notifications, or alarms can't ring", Toast.LENGTH_LONG).show()
        }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun color(res: Int): Int = ContextCompat.getColor(this, res)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsManager.load(this)
        val alarms = intent.getStringExtra(MODE) == ALARMS

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(color(R.color.zg_background))
        root.addView(TextView(this).apply {
            text = if (alarms) "Zman Alarms" else "Custom Degrees"
            textSize = 14f
            setTextColor(color(R.color.zg_white))
            background = ContextCompat.getDrawable(this@ZmanOptionsActivity, R.drawable.bg_header_gradient)
            setPadding(dp(12), dp(8), dp(12), dp(8))
        })

        val content = LinearLayout(this)
        content.orientation = LinearLayout.VERTICAL
        content.setPadding(dp(8), dp(4), dp(8), dp(8))
        content.addView(TextView(this).apply {
            text = if (alarms) "Alarms move with the zman every day."
                else "Degrees of the sun below the horizon. Ask your Rav which to use."
            textSize = 10f
            setTextColor(color(R.color.zg_muted_foreground))
        })

        var first: View? = null
        if (alarms) {
            fun skipText() = if (settings.alarmsSkipShabbos) "On" else "Off"
            first = addRow(content, "Silent on Shabbos and Yom Tov", skipText()) { value ->
                settings = settings.copy(alarmsSkipShabbos = !settings.alarmsSkipShabbos)
                save()
                value.text = skipText()
            }
        }
        val zmanim = ZmanimConfig.ALL_ZMANIM.filter { alarms || it.key in ZmanimConfig.DEFAULT_DEGREES }
        for (zman in zmanim) {
            // The degrees page names each one without a number, since the value shows it.
            val label = if (alarms) ZmanimConfig.labelFor(zman.key, settings.customDegrees)
                else degreeNames[zman.key] ?: zman.label
            val row = addRow(content, label, valueText(zman.key, alarms)) { value ->
                if (alarms) pickAlarm(zman.key, label, value) else pickDegrees(zman.key, label, value)
            }
            if (first == null) first = row
        }

        val scroll = CenteringScrollView(this)
        scroll.isFocusable = false
        scroll.addView(content)
        root.addView(scroll)
        setContentView(root); ScreenFit.padForSystemBars(this)
        content.post { first?.requestFocus() }
    }

    override fun onPause() {
        super.onPause()
        // Resets the alarms, the widget and the status bar to match.
        NextZmanNotification.update(this)
    }

    private fun save() = SettingsManager.save(this, settings)

    private fun valueText(key: String, alarms: Boolean): String {
        if (!alarms) {
            val custom = settings.customDegrees[key]
            val degrees = custom ?: ZmanimConfig.DEFAULT_DEGREES.getValue(key)
            return ZmanimConfig.degreesText(degrees) + "\u00B0" + if (custom == null) " (usual)" else " (yours)"
        }
        return when (val minutes = settings.zmanAlarms[key]) {
            null -> "Off"
            0 -> "At the zman"
            else -> "$minutes min before"
        }
    }

    private fun addRow(parent: LinearLayout, title: String, value: String, onClick: (TextView) -> Unit): View {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.VERTICAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.background = GradientDrawable().apply {
            cornerRadius = dp(12).toFloat()
            setColor(color(R.color.zg_card))
            setStroke(dp(1), color(R.color.zg_border))
        }
        row.setPadding(dp(8), dp(5), dp(8), dp(5))
        row.isClickable = true
        row.isFocusable = true
        row.foreground = ContextCompat.getDrawable(this, R.drawable.focus_outline)
        row.addView(TextView(this).apply {
            text = title
            textSize = 12f
            setTextColor(color(R.color.zg_foreground))
        })
        val valueView = TextView(this).apply {
            text = value
            textSize = 10.5f
            setTextColor(color(R.color.zg_primary))
        }
        row.addView(valueView)
        row.setOnClickListener { onClick(valueView) }
        parent.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) })
        return row
    }

    private fun pickAlarm(key: String, title: String, value: TextView) {
        val choices = listOf<Int?>(null, 0, 5, 10, 15, 30, 60)
        val names = choices.map {
            when (it) { null -> "Off"; 0 -> "At the zman"; else -> "$it minutes before" }
        } + "Other..."

        fun set(minutes: Int?) {
            val updated = if (minutes == null) settings.zmanAlarms - key else settings.zmanAlarms + (key to minutes)
            settings = settings.copy(zmanAlarms = updated)
            save()
            value.text = valueText(key, true)
            if (minutes != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        AlertDialog.Builder(this)
            .setTitle(title)
            .setItems(names.toTypedArray()) { _, which ->
                if (which < choices.size) set(choices[which])
                else askNumber("Minutes before", InputType.TYPE_CLASS_NUMBER) { text ->
                    val minutes = text.toIntOrNull()
                    if (minutes != null && minutes in 0..720) set(minutes)
                    else Toast.makeText(this, "Enter 0 to 720", Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    private fun pickDegrees(key: String, title: String, value: TextView) {
        val presets = when {
            key.startsWith("alo") -> listOf(16.1, 16.9, 18.0, 19.8)
            key.startsWith("misheyakir") -> listOf(10.2, 11.0, 11.5)
            else -> listOf(6.0, 7.083, 8.5)
        }
        val usual = ZmanimConfig.DEFAULT_DEGREES.getValue(key)
        val names = listOf("Usual (${ZmanimConfig.degreesText(usual)}\u00B0)") +
            presets.map { ZmanimConfig.degreesText(it) + "\u00B0" } + "Other..."

        fun set(degrees: Double?) {
            val updated = if (degrees == null || degrees == usual) settings.customDegrees - key
                else settings.customDegrees + (key to degrees)
            settings = settings.copy(customDegrees = updated)
            save()
            value.text = valueText(key, false)
        }

        AlertDialog.Builder(this)
            .setTitle(title)
            .setItems(names.toTypedArray()) { _, which ->
                when {
                    which == 0 -> set(null)
                    which <= presets.size -> set(presets[which - 1])
                    else -> askNumber("Degrees",
                        InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL) { text ->
                        val degrees = text.toDoubleOrNull()
                        if (degrees != null && degrees >= 1 && degrees <= 26) set(degrees)
                        else Toast.makeText(this, "Enter 1 to 26", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .show()
    }

    private fun askNumber(title: String, type: Int, done: (String) -> Unit) {
        val input = EditText(this).apply { inputType = type }
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(input)
            .setPositiveButton("OK") { _, _ -> done(input.text.toString().trim()) }
            .setNegativeButton("Cancel", null)
            .show()
        input.requestFocus()
    }
}
