package com.zmanimapp.app

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

/** Full screen while an alarm rings: one big Stop button. */
class AlarmRingActivity : AppCompatActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(ScreenFit.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.gravity = Gravity.CENTER
        root.setBackgroundColor(ContextCompat.getColor(this, R.color.zg_background))
        for ((value, size) in listOf(intent.getStringExtra("title") to 20f, intent.getStringExtra("text") to 16f)) {
            root.addView(TextView(this).apply {
                text = value
                textSize = size
                gravity = Gravity.CENTER
                setTextColor(ContextCompat.getColor(this@AlarmRingActivity, R.color.zg_foreground))
            })
        }
        val stop = Button(this).apply {
            text = "Stop"
            setOnClickListener { finish() }
        }
        root.addView(stop)
        setContentView(root)
        stop.requestFocus()
    }

    override fun onDestroy() {
        if (isFinishing) ZmanAlarms.stop(this)
        super.onDestroy()
    }
}
