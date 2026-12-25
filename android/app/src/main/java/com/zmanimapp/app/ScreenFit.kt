package com.zmanimapp.app

import android.content.Context
import android.content.res.Configuration
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The UI was designed for 240x320 dp. Pick a density so that area fills the real screen. */
object ScreenFit {
    private const val BASE_W = 240f
    private const val BASE_H = 320f

    /** Android 15+ draws apps behind the system bars, so keep the content clear of them. */
    fun padForSystemBars(activity: android.app.Activity) {
        if (android.os.Build.VERSION.SDK_INT < 35) {
            val w = activity.window
            w.addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            w.statusBarColor = activity.getColor(R.color.zg_primary)
            w.decorView.systemUiVisibility =
                w.decorView.systemUiVisibility and android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
            return
        }
        val content = activity.findViewById<android.view.View>(android.R.id.content)
        val header = activity.getColor(R.color.zg_primary)
        val page = activity.getColor(R.color.zg_background)
        content.setOnApplyWindowInsetsListener { v, insets ->
            val b = insets.getInsets(
                android.view.WindowInsets.Type.systemBars() or
                    android.view.WindowInsets.Type.displayCutout() or
                    android.view.WindowInsets.Type.ime()
            )
            v.setPadding(b.left, b.top, b.right, b.bottom)
            v.background = android.graphics.drawable.LayerDrawable(
                arrayOf<android.graphics.drawable.Drawable>(
                    android.graphics.drawable.ColorDrawable(header),
                    android.graphics.drawable.ColorDrawable(page)
                )
            ).apply { setLayerInset(1, 0, b.top, 0, 0) }
            android.view.WindowInsets.CONSUMED
        }
        val light = android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        val both = light or android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
        activity.window.insetsController?.setSystemBarsAppearance(light, both)
    }

    fun wrap(base: Context): Context {
        val dm = base.resources.displayMetrics
        val w = min(dm.widthPixels, dm.heightPixels).toFloat()
        val h = max(dm.widthPixels, dm.heightPixels).toFloat()
        val scale = min(w / BASE_W, h / BASE_H).coerceIn(0.75f, 4f)
        val cfg = Configuration(base.resources.configuration)
        cfg.densityDpi = (160 * scale).roundToInt()
        return base.createConfigurationContext(cfg)
    }
}