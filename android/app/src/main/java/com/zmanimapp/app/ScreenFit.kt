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