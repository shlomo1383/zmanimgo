package com.zmanimapp.app

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class SettingsActivity : AppCompatActivity() {

    private lateinit var settings: ZmanimSettings
    private lateinit var zmanimCountLabel: TextView

    private val notifPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                settings = settings.copy(nextZmanNotification = true)
                SettingsManager.save(this, settings)
                startNotificationService()
            } else {
                settings = settings.copy(nextZmanNotification = false)
                SettingsManager.save(this, settings)
                Toast.makeText(this, "Notification permission is needed for this feature", Toast.LENGTH_LONG).show()
            }
        }

    private val shabbosPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) Toast.makeText(this, "Allow notifications, or the reminder can't show", Toast.LENGTH_LONG).show()
        }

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

    private fun oval(fillColor: Int): GradientDrawable {
        val d = GradientDrawable()
        d.shape = GradientDrawable.OVAL
        d.setColor(fillColor)
        return d
    }

    private fun iconView(drawableRes: Int, sizeDp: Int, tintColor: Int): ImageView {
        return ImageView(this).apply {
            setImageResource(drawableRes)
            setColorFilter(tintColor)
            layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
        }
    }

    private fun customToggle(initialChecked: Boolean, onChange: (Boolean) -> Unit): FrameLayout {
        val track = FrameLayout(this)
        track.layoutParams = LinearLayout.LayoutParams(dp(40), dp(23))
        track.isClickable = true
        track.isFocusable = true
        track.foreground = ContextCompat.getDrawable(this, R.drawable.focus_outline)

        val thumb = View(this)
        thumb.background = oval(color(R.color.zg_white))
        track.addView(thumb)

        var checked = initialChecked

        val trackWidthPx = dp(40)
        val thumbWidthPx = dp(17)
        val marginPx = dp(3)
        fun render() {
            track.background = roundRect(
                if (checked) color(R.color.zg_primary) else color(R.color.zg_border),
                12
            )
            thumb.layoutParams = FrameLayout.LayoutParams(thumbWidthPx, thumbWidthPx).apply {
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
            }
            thumb.x = if (checked) (trackWidthPx - thumbWidthPx - marginPx).toFloat() else marginPx.toFloat()
        }
        render()

        track.setOnClickListener {
            checked = !checked
            track.background = roundRect(if (checked) color(R.color.zg_primary) else color(R.color.zg_border), 12)
            val targetX = if (checked) (trackWidthPx - thumbWidthPx - marginPx).toFloat() else marginPx.toFloat()
            thumb.animate()
                .x(targetX)
                .setDuration(180)
                .start()
            onChange(checked)
        }

        return track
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
        header.setPadding(dp(12), dp(6), dp(12), dp(6))
        val backBtn = iconView(R.drawable.ic_chevron_left, 20, color(R.color.zg_white)).apply {
            layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(10) }
            isClickable = true
            isFocusable = true
            foreground = ContextCompat.getDrawable(this@SettingsActivity, R.drawable.focus_outline)
            setOnClickListener { finish() }
        }
        val title = TextView(this).apply {
            text = "Settings"
            setTextColor(color(R.color.zg_white))
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        header.addView(backBtn)
        header.addView(title)
        root.addView(header)

        val content = LinearLayout(this)
        content.orientation = LinearLayout.VERTICAL
        content.setPadding(dp(8), dp(2), dp(8), dp(4))

        content.addView(sectionHeader("Zmanim"))
        val zmanimNavRow = LinearLayout(this)
        zmanimNavRow.orientation = LinearLayout.HORIZONTAL
        zmanimNavRow.gravity = Gravity.CENTER_VERTICAL
        zmanimNavRow.background = roundRect(color(R.color.zg_card), 12, color(R.color.zg_border), 1)
        zmanimNavRow.setPadding(dp(8), dp(6), dp(8), dp(6))
        zmanimNavRow.isClickable = true
        zmanimNavRow.isFocusable = true
        zmanimNavRow.foreground = ContextCompat.getDrawable(this, R.drawable.focus_outline)

        val zmanimNavTextCol = LinearLayout(this)
        zmanimNavTextCol.orientation = LinearLayout.VERTICAL
        zmanimNavTextCol.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        zmanimNavTextCol.addView(TextView(this).apply {
            text = "Displayed Zmanim"
            textSize = 12f
            setTextColor(color(R.color.zg_foreground))
        })
        zmanimCountLabel = TextView(this).apply {
            text = "${settings.mainScreenZmanim.size} selected"
            textSize = 10.5f
            setTextColor(color(R.color.zg_muted_foreground))
            setPadding(0, dp(1), 0, 0)
        }
        zmanimNavTextCol.addView(zmanimCountLabel)

        val chevron = iconView(R.drawable.ic_chevron_right, 16, color(R.color.zg_muted_foreground))

        zmanimNavRow.addView(zmanimNavTextCol)
        zmanimNavRow.addView(chevron)
        zmanimNavRow.setOnClickListener {
            startActivity(Intent(this, ZmanimSelectionActivity::class.java))
        }
        content.addView(zmanimNavRow)

        val hebrewCalRow = settingsSwitchRow(
            "Hebrew Calendar Date Picker",
            "Navigate dates by Hebrew months",
            settings.useHebrewCalendar
        ) { checked ->
            settings = settings.copy(useHebrewCalendar = checked)
            SettingsManager.save(this, settings)
        }
        hebrewCalRow.background = roundRect(color(R.color.zg_card), 12, color(R.color.zg_border), 1)
        hebrewCalRow.setPadding(dp(8), dp(6), dp(8), dp(6))
        hebrewCalRow.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) }
        content.addView(hebrewCalRow)

        content.addView(sectionHeader("Notifications"))
        val notifCard = LinearLayout(this)
        notifCard.orientation = LinearLayout.VERTICAL
        notifCard.background = roundRect(color(R.color.zg_card), 12, color(R.color.zg_border), 1)

        val nextZmanRow = settingsSwitchRow(
            "Next Zman in Status Bar",
            "Shows the upcoming zman as a notification",
            settings.nextZmanNotification
        ) { checked ->
            if (checked) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    settings = settings.copy(nextZmanNotification = true)
                    SettingsManager.save(this, settings)
                    startNotificationService()
                }
            } else {
                settings = settings.copy(nextZmanNotification = false)
                SettingsManager.save(this, settings)
                cancelNotificationService()
            }
        }
        notifCard.addView(nextZmanRow)

        val divider = TextView(this).apply {
            setBackgroundColor(color(R.color.zg_border))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
        }
        notifCard.addView(divider)

        val shabbosRow = settingsSwitchRow(
            "Shabbos Reminder",
            "18 minutes before Shabbos starts",
            settings.shabbatReminderMinutes == 18
        ) { checked ->
            settings = settings.copy(shabbatReminderMinutes = if (checked) 18 else 0)
            SettingsManager.save(this, settings)
            if (checked) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    shabbosPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                ShabbosReminder.scheduleNext(this)
            } else {
                ShabbosReminder.cancel(this)
            }
        }
        notifCard.addView(shabbosRow)

        content.addView(notifCard)

        root.addView(content)
        setContentView(root)
        zmanimNavRow.post { zmanimNavRow.requestFocus() }
    }

    override fun onResume() {
        super.onResume()
        settings = SettingsManager.load(this)
        zmanimCountLabel.text = "${settings.mainScreenZmanim.size} selected"
    }

    private fun sectionHeader(text: String): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = 11f
            setTextColor(color(R.color.zg_muted_foreground))
            setTypeface(typeface, Typeface.BOLD)
            letterSpacing = 0.05f
            setPadding(dp(4), dp(4), 0, dp(2))
        }
    }

    private fun settingsSwitchRow(title: String, subtitle: String, initialChecked: Boolean, onChange: (Boolean) -> Unit): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(dp(8), dp(6), dp(6), dp(6))

        val textCol = LinearLayout(this)
        textCol.orientation = LinearLayout.VERTICAL
        textCol.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        textCol.addView(TextView(this).apply {
            text = title
            textSize = 12f
            setTextColor(color(R.color.zg_foreground))
        })
        textCol.addView(TextView(this).apply {
            text = subtitle
            textSize = 10.5f
            setTextColor(color(R.color.zg_muted_foreground))
            setPadding(0, dp(1), 0, 0)
        })

        val toggle = customToggle(initialChecked, onChange)

        row.addView(textCol)
        row.addView(toggle)
        return row
    }

    private fun startNotificationService() {
        val intent = Intent(this, ZmanimNotificationService::class.java)
        intent.putExtra("forceEnabled", true)
        ContextCompat.startForegroundService(this, intent)
    }
    private fun cancelNotificationService() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(9001)
        nm.cancel(9002)
        val am = getSystemService(ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, ZmanimAlarmReceiver::class.java)
        var flags = PendingIntent.FLAG_UPDATE_CURRENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) flags = flags or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getBroadcast(this, 0, intent, flags)
        am.cancel(pendingIntent)
    }
}