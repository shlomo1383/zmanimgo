package com.zmanimapp.app

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

/** Shown when the widget is added: text color and size. */
class WidgetSettingsActivity : AppCompatActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(ScreenFit.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        pick("Widget text color", arrayOf("White", "Black", "Gold"), "color", 0) {
            pick("Widget text size", arrayOf("Small", "Medium", "Large"), "size", 1) {
                ZmanWidget.update(this)
                finish()
            }
        }
    }

    private fun pick(title: String, options: Array<String>, key: String, fallback: Int, next: () -> Unit) {
        val prefs = getSharedPreferences("widget", MODE_PRIVATE)
        AlertDialog.Builder(this)
            .setTitle(title)
            .setSingleChoiceItems(options, prefs.getInt(key, fallback)) { dialog, which ->
                prefs.edit().putInt(key, which).apply()
                dialog.dismiss()
                next()
            }
            .setOnCancelListener { next() }
            .show()
    }
}