package com.zmanimapp.app

import android.Manifest
import android.animation.ObjectAnimator
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import android.text.InputType
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.OneShotPreDrawListener
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

class MainActivity : AppCompatActivity() {

    private lateinit var locationText: TextView
    private lateinit var dateText: TextView
    private lateinit var hebrewDateText: TextView
    private lateinit var recyclerView: RecyclerView
    private lateinit var shabbatBanner: LinearLayout
    private lateinit var parshahText: TextView
    private lateinit var omerBanner: LinearLayout
    private lateinit var omerText: TextView
    private lateinit var adapter: ZmanAdapter
    private var spinAnimator: ObjectAnimator? = null

    private var currentLat: Double? = null
    private var currentLng: Double? = null
    private var selectedDate: Date = Date()

    private var refreshAfterPermission = false
    private var followingToday = true
    private var cancelSearch: (() -> Unit)? = null
    private val ticker = android.os.Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            onTick()
            ticker.postDelayed(this, 1000 - System.currentTimeMillis() % 1000)
        }
    }
    private var focusFirstZman = true

    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            val granted = results.values.any { it }
            when {
                granted -> findLocation(refreshAfterPermission)
                refreshAfterPermission -> toast("Location permission is off. Allow it in the phone's app settings.")
            }
            refreshAfterPermission = false
        }

    private val locationPermissions =
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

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

    private fun oval(fillColor: Int?, strokeColor: Int? = null, strokeWidthDp: Int = 0): GradientDrawable {
        val d = GradientDrawable()
        d.shape = GradientDrawable.OVAL
        d.setColor(fillColor ?: Color.TRANSPARENT)
        if (strokeColor != null) d.setStroke(dp(strokeWidthDp), strokeColor)
        return d
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        locationText = findViewById(R.id.locationText)
        locationText.isSelected = true
        dateText = findViewById(R.id.dateText)
        hebrewDateText = findViewById(R.id.hebrewDateText)
        recyclerView = findViewById(R.id.zmanimRecyclerView)
        shabbatBanner = findViewById(R.id.shabbatBanner)
        parshahText = findViewById(R.id.parshahText)
        omerBanner = findViewById(R.id.omerBanner)
        omerText = findViewById(R.id.omerText)

        adapter = ZmanAdapter(emptyList())
        // No change animations: rows are reloaded in place and the d-pad focus stays put.
        recyclerView.itemAnimator = null
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        findViewById<View>(R.id.refreshButtonBox).setOnClickListener { handleReload() }
        findViewById<View>(R.id.locationRow).setOnClickListener { showLocationDialog() }
        findViewById<View>(R.id.zmanimCard).clipToOutline = true
        findViewById<ImageButton>(R.id.settingsButton).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<View>(R.id.dateRow).setOnClickListener {
            val pressed = SystemClock.uptimeMillis()
            val prebuilt = datePopup != null && datePopupKey == currentDatePopupKey()
            if (!prebuilt) buildDatePopup()
            datePopup?.show()
            window.decorView.post {
                Log.d("ZmanimPerf", "calendar opened in ${SystemClock.uptimeMillis() - pressed} ms, prebuilt=$prebuilt")
            }
        }

        startWithSavedLocation()
    }

    // The calendar is built ahead of time so it opens as soon as the date is pressed.
    private var datePopup: DatePopup? = null
    private var datePopupKey = ""
    private val prepareDatePopup = Runnable {
        if (datePopup?.isShowing != true && datePopupKey != currentDatePopupKey()) buildDatePopup()
    }

    /** Changes whenever the calendar would look different. */
    private fun currentDatePopupKey(): String {
        val day = SimpleDateFormat("yyyyMMdd", Locale.US)
        return "${day.format(selectedDate)} ${day.format(Date())} ${SettingsManager.load(this).useHebrewCalendar}"
    }

    private fun scheduleDatePopupBuild() {
        recyclerView.removeCallbacks(prepareDatePopup)
        recyclerView.post(prepareDatePopup)
    }

    private fun buildDatePopup() {
        datePopup?.remove()
        datePopupKey = currentDatePopupKey()
        val popup = if (SettingsManager.load(this).useHebrewCalendar) buildHebrewDatePicker() else buildCustomDatePicker()
        // Rebuild after closing, in case another month was being viewed.
        popup.onClosed = {
            datePopupKey = ""
            scheduleDatePopupBuild()
        }
        datePopup = popup
    }

    override fun onResume() {
        super.onResume()
        focusFirstZman = true
        if (currentLat != null && currentLng != null) {
            loadZmanim()
        }
        ticker.post(tick)
        ShabbosReminder.scheduleNext(this)
        NextZmanNotification.update(this)
    }

    override fun onPause() {
        ticker.removeCallbacks(tick)
        super.onPause()
    }

    override fun onDestroy() {
        cancelSearch?.invoke()
        super.onDestroy()
    }

    /** Runs once a second while the screen is showing. */
    private fun onTick() {
        val now = Date()
        if (followingToday && !isSameDay(selectedDate, now)) {
            selectedDate = now
            loadZmanim()
        } else if (adapter.nextHasPassed(now)) {
            loadZmanim()
        }
        adapter.updateCountdowns(recyclerView)
    }


    private fun hasLocationPermission(): Boolean =
        locationPermissions.any { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }

    private fun locationPrefs() = getSharedPreferences("CapacitorStorage", MODE_PRIVATE)

    /** Shows zmanim right away from the last known place, then looks for a newer one. */
    private fun startWithSavedLocation() {
        val prefs = locationPrefs()
        val lat = prefs.getString("zgo_last_lat", null)?.toDoubleOrNull()
        val lng = prefs.getString("zgo_last_lng", null)?.toDoubleOrNull()

        if (lat != null && lng != null) {
            currentLat = lat
            currentLng = lng
            locationText.text = prefs.getString("zgo_last_name", null) ?: "Saved location"
        } else {
            currentLat = 40.7128
            currentLng = -74.0060
            locationText.text = "New York, NY (default)"
        }
        loadZmanim()

        // A city the user typed in stays until they press refresh.
        if (prefs.getBoolean("zgo_manual", false)) return

        if (hasLocationPermission()) findLocation(false)
        else locationPermissionLauncher.launch(locationPermissions)
    }

    private fun handleReload() {
        selectedDate = Date()
        followingToday = true
        focusFirstZman = true
        loadZmanim()

        if (!hasLocationPermission()) {
            refreshAfterPermission = true
            locationPermissionLauncher.launch(locationPermissions)
            return
        }
        findLocation(true)
    }

    /** Looks for the phone's location in the background. Zmanim stay on screen meanwhile. */
    private fun findLocation(userAsked: Boolean) {
        cancelSearch?.invoke()

        val lm = getSystemService(LOCATION_SERVICE) as LocationManager
        val fineGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val wanted = mutableListOf("fused", LocationManager.NETWORK_PROVIDER)
        if (fineGranted) wanted.add(LocationManager.GPS_PROVIDER)
        val providers = wanted.filter { it in lm.allProviders && lm.isProviderEnabled(it) }
        if (providers.isEmpty()) {
            if (userAsked) toast("Location is turned off on this phone.")
            return
        }

        fun lastKnown(): Location? = try {
            providers.mapNotNull { lm.getLastKnownLocation(it) }.maxByOrNull { it.time }
        } catch (e: SecurityException) { null }

        // The phone's last position is instant, so use it while waiting for a fresh one.
        lastKnown()?.let { onLocationResolved(it.latitude, it.longitude) }

        val refreshIcon = findViewById<ImageView>(R.id.refreshIcon)
        val handler = android.os.Handler(Looper.getMainLooper())
        var listener: LocationListener? = null
        var timeout: Runnable? = null

        fun stop() {
            listener?.let { lm.removeUpdates(it) }
            timeout?.let { handler.removeCallbacks(it) }
            spinAnimator?.cancel()
            spinAnimator = null
            refreshIcon.rotation = 0f
            cancelSearch = null
        }

        // Every method is written out: older Android versions have no defaults for them.
        val newListener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                stop()
                onLocationResolved(location.latitude, location.longitude)
                if (userAsked) toast("Location updated")
            }
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        }
        listener = newListener
        timeout = Runnable {
            stop()
            if (userAsked) toast("Couldn't get a new location. Using the last one.")
        }
        cancelSearch = { stop() }

        spinAnimator = ObjectAnimator.ofFloat(refreshIcon, "rotation", 0f, 360f).apply {
            duration = 700
            repeatCount = ObjectAnimator.INFINITE
            interpolator = LinearInterpolator()
            start()
        }

        try {
            for (provider in providers) {
                lm.requestLocationUpdates(provider, 0L, 0f, newListener, Looper.getMainLooper())
            }
            handler.postDelayed(timeout!!, 60000)
        } catch (e: SecurityException) {
            stop()
        }
    }

    private fun onLocationResolved(lat: Double, lng: Double, typedName: String? = null) {
        val prefs = locationPrefs()
        val savedName = prefs.getString("zgo_last_name", null)
        val distance = FloatArray(1)
        currentLat?.let { Location.distanceBetween(it, currentLng!!, lat, lng, distance) }
        val samePlace = savedName != null && currentLat != null && distance[0] < 2000f

        currentLat = lat
        currentLng = lng
        prefs.edit()
            .putString("zgo_last_lat", lat.toString())
            .putString("zgo_last_lng", lng.toString())
            .putBoolean("zgo_manual", typedName != null)
            .apply()

        fun showName(name: String) {
            locationText.text = name
            prefs.edit().putString("zgo_last_name", name).apply()
            NextZmanNotification.update(this)
        }

        if (typedName != null) {
            showName(typedName)
        } else {
            if (!samePlace) {
                prefs.edit().remove("zgo_last_name").apply()
                locationText.text = "Current location"
            }
            Thread {
                val name = reverseGeocode(lat, lng)
                runOnUiThread {
                    // Ignore a late answer for an older position, and don't replace a
                    // good name with bare coordinates when there is no internet.
                    val coordinatesOnly = name == "%.3f, %.3f".format(lat, lng)
                    if (currentLat == lat && currentLng == lng && !(coordinatesOnly && samePlace)) showName(name)
                }
            }.start()
        }
        loadZmanim()
    }

    private fun reverseGeocode(lat: Double, lng: Double): String {
        try {
            val geocoder = Geocoder(this, Locale.getDefault())
            @Suppress("DEPRECATION")
            val addr = geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()
            if (addr != null) {
                val locality = addr.locality ?: addr.subAdminArea ?: addr.adminArea
                if (locality != null) {
                    val region = addr.adminArea
                    val parts = listOfNotNull(locality, if (region != locality) region else null)
                    if (parts.isNotEmpty()) return parts.joinToString(", ")
                }
            }
        } catch (e: Exception) { }

        return try {
            val urlStr = "https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=$lat&longitude=$lng&localityLanguage=en"
            val conn = URL(urlStr).openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.requestMethod = "GET"
            val reader = BufferedReader(InputStreamReader(conn.inputStream))
            val sb = StringBuilder()
            var line: String?
            while (reader.readLine().also { line = it } != null) sb.append(line)
            reader.close()
            conn.disconnect()
            val obj = JSONObject(sb.toString())
            val city = obj.optString("city", "").ifBlank { obj.optString("locality", "") }
            val region = obj.optString("principalSubdivision", "")
            val parts = listOfNotNull(
                city.ifBlank { null },
                region.ifBlank { null }.takeIf { it != city }
            )
            if (parts.isNotEmpty()) parts.joinToString(", ") else "%.3f, %.3f".format(lat, lng)
        } catch (e: Exception) {
            "%.3f, %.3f".format(lat, lng)
        }
    }

    private fun showLocationDialog() {
        val input = EditText(this)
        input.hint = "City or zip code"
        input.inputType = InputType.TYPE_CLASS_TEXT
        AlertDialog.Builder(this)
            .setTitle("Enter Location")
            .setView(input)
            .setPositiveButton("Search") { _, _ ->
                val query = input.text.toString().trim()
                if (query.isNotEmpty()) {
                    cancelSearch?.invoke()
                    searchCity(query)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun searchCity(query: String) {
        Toast.makeText(this, "Searching...", Toast.LENGTH_SHORT).show()
        Thread {
            var foundLat: Double? = null
            var foundLng: Double? = null
            var foundName: String? = null

            try {
                val geocoder = Geocoder(this, Locale.getDefault())
                @Suppress("DEPRECATION")
                val result = geocoder.getFromLocationName(query, 1)?.firstOrNull()
                if (result != null) {
                    foundLat = result.latitude
                    foundLng = result.longitude
                    foundName = listOfNotNull(result.locality, result.adminArea)
                        .filter { it.isNotBlank() }
                        .joinToString(", ")
                }
            } catch (e: Exception) { }

            if (foundLat == null || foundLng == null) {
                try {
                    val urlStr = "https://nominatim.openstreetmap.org/search?q=" +
                        java.net.URLEncoder.encode(query, "UTF-8") + "&format=json&limit=1"
                    val conn = URL(urlStr).openConnection() as HttpURLConnection
                    conn.connectTimeout = 8000
                    conn.readTimeout = 8000
                    conn.requestMethod = "GET"
                    conn.setRequestProperty("User-Agent", "ZmanimGoApp/1.0 (Android)")
                    val reader = BufferedReader(InputStreamReader(conn.inputStream))
                    val sb = StringBuilder()
                    var line: String?
                    while (reader.readLine().also { line = it } != null) sb.append(line)
                    reader.close()
                    conn.disconnect()
                    val arr = org.json.JSONArray(sb.toString())
                    if (arr.length() > 0) {
                        val obj = arr.getJSONObject(0)
                        foundLat = obj.getString("lat").toDouble()
                        foundLng = obj.getString("lon").toDouble()
                        val display = obj.optString("display_name", query)
                        foundName = display.split(",").take(2).joinToString(",").trim()
                    }
                } catch (e: Exception) { }
            }

            runOnUiThread {
                if (foundLat != null && foundLng != null) {
                    onLocationResolved(foundLat, foundLng, if (!foundName.isNullOrBlank()) foundName else query)
                } else {
                    Toast.makeText(this, "Location not found", Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
    }

    private fun navCircle(iconRes: Int): FrameLayout {
        val fl = FrameLayout(this)
        fl.layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
        fl.background = oval(color(R.color.zg_secondary))
        fl.isClickable = true
        fl.isFocusable = true
        fl.foreground = ContextCompat.getDrawable(this, R.drawable.focus_outline_circle)
        val icon = ImageView(this).apply {
            setImageResource(iconRes)
            setColorFilter(color(R.color.zg_primary))
            layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
        }
        fl.addView(icon)
        return fl
    }

    private fun buildHebrewDatePicker(): DatePopup {
        val jFormatter = com.kosherjava.zmanim.hebrewcalendar.HebrewDateFormatter().apply { isHebrewFormat = true }
        val viewJewish = com.kosherjava.zmanim.hebrewcalendar.JewishDate()
        val selCal = Calendar.getInstance()
        selCal.time = selectedDate
        viewJewish.setDate(selCal)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.background = roundRect(color(R.color.zg_card), 16)
        root.setPadding(dp(10), dp(8), dp(10), dp(8))
        val titleText = TextView(this).apply {
            text = "Select Date"
            textSize = 14f
            setTextColor(color(R.color.zg_foreground))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(2))
        }
        root.addView(titleText)
        val currentLabel = TextView(this).apply {
            text = HebrewDateHelper.getInfo(selectedDate).hebrewText
            textSize = 12f
            setTextColor(color(R.color.zg_muted_foreground))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(8))
        }
        root.addView(currentLabel)
        val monthRow = LinearLayout(this)
        monthRow.orientation = LinearLayout.HORIZONTAL
        monthRow.gravity = Gravity.CENTER_VERTICAL
        monthRow.setPadding(0, 0, 0, dp(6))
        val prevMonthBtn = navCircle(R.drawable.ic_chevron_left)
        val monthLabel = TextView(this).apply {
            textSize = 13f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(color(R.color.zg_foreground))
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val nextMonthBtn = navCircle(R.drawable.ic_chevron_right)
        monthRow.addView(prevMonthBtn)
        monthRow.addView(monthLabel)
        monthRow.addView(nextMonthBtn)
        root.addView(monthRow)
        val gridContainer = LinearLayout(this)
        gridContainer.orientation = LinearLayout.VERTICAL
        root.addView(gridContainer)

        val dialog = DatePopup(this, root)
        fun selectDate(d: Date) {
            selectedDate = d
            followingToday = isSameDay(d, Date())
            loadZmanim()
            dialog.dismiss()
        }
        lateinit var refreshGrid: () -> Unit
        refreshGrid = {
            val monthCopy = com.kosherjava.zmanim.hebrewcalendar.JewishDate()
            monthCopy.setJewishDate(viewJewish.jewishYear, viewJewish.jewishMonth, 1)
            monthLabel.text = jFormatter.formatMonth(monthCopy) + " " + jFormatter.formatHebrewNumber(monthCopy.jewishYear)
            gridContainer.removeAllViews()
            val headerRow = LinearLayout(this)
            headerRow.orientation = LinearLayout.HORIZONTAL
            headerRow.layoutDirection = View.LAYOUT_DIRECTION_RTL
            for (h in listOf("\u05E8\u05D0\u05E9\u05D5\u05DF", "\u05E9\u05E0\u05D9", "\u05E9\u05DC\u05D9\u05E9\u05D9", "\u05E8\u05D1\u05D9\u05E2\u05D9", "\u05D7\u05DE\u05D9\u05E9\u05D9", "\u05E9\u05D9\u05E9\u05D9", "\u05E9\u05D1\u05EA")) {
                headerRow.addView(TextView(this).apply {
                    text = h
                    gravity = Gravity.CENTER
                    textSize = 8f
                    setTextColor(color(R.color.zg_muted_foreground))
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
            }
            gridContainer.addView(headerRow)
            val firstOfMonth = com.kosherjava.zmanim.hebrewcalendar.JewishDate()
            firstOfMonth.setJewishDate(monthCopy.jewishYear, monthCopy.jewishMonth, 1)
            val firstDayCal = firstOfMonth.gregorianCalendar
            val firstDayOfWeek = firstDayCal.get(Calendar.DAY_OF_WEEK) - 1
            val daysInMonth = firstOfMonth.daysInJewishMonth
            val weeksNeeded = ceil((firstDayOfWeek + daysInMonth) / 7.0).toInt()
            val cursor = com.kosherjava.zmanim.hebrewcalendar.JewishDate()
            cursor.setJewishDate(monthCopy.jewishYear, monthCopy.jewishMonth, 1)
            repeat(firstDayOfWeek) { cursor.back() }
            val today = Date()
            var monthStarted = false
            for (week in 0 until weeksNeeded) {
                val weekRow = LinearLayout(this)
                weekRow.orientation = LinearLayout.HORIZONTAL
                weekRow.layoutDirection = View.LAYOUT_DIRECTION_RTL
                for (dow in 0 until 7) {
                    val dayDate = cursor.gregorianCalendar.time
                    val inMonth = cursor.jewishMonth == monthCopy.jewishMonth && cursor.jewishYear == monthCopy.jewishYear
                    if (inMonth) monthStarted = true
                    val isTrailing = !inMonth && monthStarted
                    val isSelected = isSameDay(dayDate, selectedDate)
                    val isToday = isSameDay(dayDate, today)
                    val dayNum = cursor.jewishDayOfMonth
                    val cell = TextView(this).apply {
                        text = if (isTrailing) "" else jFormatter.formatHebrewNumber(dayNum)
                        textSize = 11f
                        gravity = Gravity.CENTER
                        layoutParams = LinearLayout.LayoutParams(0, dp(28), 1f)
                        isClickable = inMonth
                        isFocusable = inMonth
                        foreground = if (inMonth) ContextCompat.getDrawable(this@MainActivity, R.drawable.focus_outline_circle) else null
                        when {
                            isSelected -> {
                                background = oval(color(R.color.zg_primary))
                                setTextColor(color(R.color.zg_white))
                            }
                            isToday -> {
                                background = oval(null, color(R.color.zg_primary), 1)
                                setTextColor(color(R.color.zg_primary))
                            }
                            !inMonth -> {
                                background = null
                                setTextColor(color(R.color.zg_muted_foreground))
                            }
                            else -> {
                                background = null
                                setTextColor(color(R.color.zg_foreground))
                            }
                        }
                        if (isSelected) tag = "selected"
                        setOnClickListener { selectDate(dayDate) }
                    }
                    weekRow.addView(cell)
                    cursor.forward(Calendar.DATE, 1)
                }
                gridContainer.addView(weekRow)
            }
        }
        prevMonthBtn.setOnClickListener {
            val daysThisMonth = viewJewish.daysInJewishMonth
            viewJewish.setJewishDate(viewJewish.jewishYear, viewJewish.jewishMonth, 1)
            for (i in 0 until daysThisMonth) viewJewish.forward(Calendar.DATE, 1)
            refreshGrid()
        }
        nextMonthBtn.setOnClickListener {
            viewJewish.setJewishDate(viewJewish.jewishYear, viewJewish.jewishMonth, 1)
            viewJewish.back()
            refreshGrid()
        }
        refreshGrid()
        return dialog
    }

    private fun buildCustomDatePicker(): DatePopup {
        val viewMonth = Calendar.getInstance()
        viewMonth.time = selectedDate
        viewMonth.set(Calendar.DAY_OF_MONTH, 1)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.background = roundRect(color(R.color.zg_card), 16)
        root.setPadding(dp(10), dp(8), dp(10), dp(8))

        val titleText = TextView(this).apply {
            text = "Select Date"
            textSize = 14f
            setTextColor(color(R.color.zg_foreground))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(2))
        }
        root.addView(titleText)

        val currentLabel = TextView(this).apply {
            text = SimpleDateFormat("EEE, MMM d, yyyy", Locale.US).format(selectedDate)
            textSize = 12f
            setTextColor(color(R.color.zg_muted_foreground))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(8))
        }
        root.addView(currentLabel)

        val monthRow = LinearLayout(this)
        monthRow.orientation = LinearLayout.HORIZONTAL
        monthRow.gravity = Gravity.CENTER_VERTICAL
        monthRow.setPadding(0, 0, 0, dp(6))
        val prevMonthBtn = navCircle(R.drawable.ic_chevron_left)
        val monthLabel = TextView(this).apply {
            textSize = 13f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(color(R.color.zg_foreground))
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val nextMonthBtn = navCircle(R.drawable.ic_chevron_right)
        monthRow.addView(prevMonthBtn)
        monthRow.addView(monthLabel)
        monthRow.addView(nextMonthBtn)
        root.addView(monthRow)

        val gridContainer = LinearLayout(this)
        gridContainer.orientation = LinearLayout.VERTICAL
        root.addView(gridContainer)


        val dialog = DatePopup(this, root)

        fun selectDate(d: Date) {
            selectedDate = d
            followingToday = isSameDay(d, Date())
            loadZmanim()
            dialog.dismiss()
        }

        lateinit var refreshGrid: () -> Unit
        refreshGrid = {
            monthLabel.text = SimpleDateFormat("MMMM yyyy", Locale.US).format(viewMonth.time)
            gridContainer.removeAllViews()

            val headerRow = LinearLayout(this)
            headerRow.orientation = LinearLayout.HORIZONTAL
                        for (h in listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")) {
                headerRow.addView(TextView(this).apply {
                    text = h
                    gravity = Gravity.CENTER
                    textSize = 10f
                    setTextColor(color(R.color.zg_muted_foreground))
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
            }
            gridContainer.addView(headerRow)

            val gridCal = Calendar.getInstance()
            gridCal.time = viewMonth.time
            gridCal.set(Calendar.DAY_OF_MONTH, 1)
            val firstDayOfWeek = gridCal.get(Calendar.DAY_OF_WEEK) - 1
            val daysInMonth = viewMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
            val weeksNeeded = ceil((firstDayOfWeek + daysInMonth) / 7.0).toInt()
            gridCal.add(Calendar.DAY_OF_MONTH, -firstDayOfWeek)

            val today = Date()
            for (week in 0 until weeksNeeded) {
                val weekRow = LinearLayout(this)
                weekRow.orientation = LinearLayout.HORIZONTAL
                for (dow in 0 until 7) {
                    val dayDate = gridCal.time
                    val inMonth = gridCal.get(Calendar.MONTH) == viewMonth.get(Calendar.MONTH)
                    val isSelected = isSameDay(dayDate, selectedDate)
                    val isToday = isSameDay(dayDate, today)
                    val dayNum = gridCal.get(Calendar.DAY_OF_MONTH)
                    val cell = TextView(this).apply {
                        text = if (!inMonth && gridCal.get(Calendar.MONTH) != (viewMonth.get(Calendar.MONTH) - 1 + 12) % 12) "" else dayNum.toString()
                        textSize = 11f
                        gravity = Gravity.CENTER
                        layoutParams = LinearLayout.LayoutParams(0, dp(28), 1f)
                        isClickable = inMonth
                        isFocusable = inMonth
                        foreground = if (inMonth) ContextCompat.getDrawable(this@MainActivity, R.drawable.focus_outline_circle) else null
                        when {
                            isSelected -> {
                                background = oval(color(R.color.zg_primary))
                                setTextColor(color(R.color.zg_white))
                            }
                            isToday -> {
                                background = oval(null, color(R.color.zg_primary), 1)
                                setTextColor(color(R.color.zg_primary))
                            }
                            !inMonth -> {
                                background = null
                                setTextColor(color(R.color.zg_muted_foreground))
                            }
                            else -> {
                                background = null
                                setTextColor(color(R.color.zg_foreground))
                            }
                        }
                        if (isSelected) tag = "selected"
                        setOnClickListener { selectDate(dayDate) }
                    }
                    weekRow.addView(cell)
                    gridCal.add(Calendar.DAY_OF_MONTH, 1)
                }
                gridContainer.addView(weekRow)
            }
        }

        prevMonthBtn.setOnClickListener {
            viewMonth.add(Calendar.MONTH, -1)
            refreshGrid()
        }
        nextMonthBtn.setOnClickListener {
            viewMonth.add(Calendar.MONTH, 1)
            refreshGrid()
        }

        refreshGrid()
        return dialog
    }

    private fun loadZmanim() {
        val lat = currentLat ?: return
        val lng = currentLng ?: return

        val dateFmt = SimpleDateFormat("EEE, MMM d, yyyy", Locale.US)
        dateText.text = dateFmt.format(selectedDate)

        val hebrewInfo = HebrewDateHelper.getInfo(selectedDate)
        hebrewDateText.text = hebrewInfo.hebrewText

        val times = ZmanimCalculator.calculate(lat, lng, selectedDate)
        val settings = SettingsManager.load(this)

        val timeFmt = SimpleDateFormat("h:mm a", Locale.US)
        val now = Date()
        val isToday = isSameDay(selectedDate, now)

        var soonestKey: String? = null
        var soonestDiff = Long.MAX_VALUE
        if (isToday) {
            for (key in settings.mainScreenZmanim) {
                val t = times[key] ?: continue
                val diff = t.time - now.time
                if (diff > 0 && diff < soonestDiff) {
                    soonestDiff = diff
                    soonestKey = key
                }
            }
        }

        val cal = Calendar.getInstance()
        cal.time = selectedDate
        if (cal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY && times["candleLighting"] != null) {
            val candleTimeStr = timeFmt.format(times["candleLighting"]!!)
            shabbatBanner.visibility = View.VISIBLE
            parshahText.text = "Erev Shabbos  \u2022  Candle Lighting: $candleTimeStr"
            parshahText.isSelected = true
            val fetchLat = lat
            val fetchLng = lng
            val fetchDate = selectedDate
            Thread {
                val parsha = fetchParshaName(fetchLat, fetchLng, fetchDate)
                if (parsha != null) {
                    runOnUiThread {
                        parshahText.text = "Parshas $parsha  \u2022  Candle Lighting: $candleTimeStr"
                        parshahText.isSelected = true
                    }
                }
            }.start()
        } else {
            shabbatBanner.visibility = View.GONE
        }

        val omerDay = hebrewInfo.omerDay
        if (omerDay != null) {
            omerBanner.visibility = View.VISIBLE
            omerText.text = "Today is $omerDay days to the Omer  \u2022  ${hebrewInfo.hebrewText}"
            omerText.isSelected = true
        } else {
            omerBanner.visibility = View.GONE
        }

        val rows = ZmanimConfig.ALL_ZMANIM
            .filter { settings.mainScreenZmanim.contains(it.key) && times[it.key] != null }
            .map { config ->
                val t = times[config.key]!!
                ZmanRowItem(
                    label = config.label,
                    time = timeFmt.format(t),
                    rawTime = t,
                    isNext = config.key == soonestKey
                )
            }
            .sortedBy { it.rawTime }

        adapter.updateItems(rows)
        if (focusFirstZman && rows.isNotEmpty()) {
            recyclerView.scrollToPosition(0)
            OneShotPreDrawListener.add(recyclerView) {
                focusFirstZman = false
                recyclerView.layoutManager?.findViewByPosition(0)?.requestFocus()
            }
        }
        scheduleDatePopupBuild()
    }

    private fun isSameDay(a: Date, b: Date): Boolean {
        val ca = Calendar.getInstance(); ca.time = a
        val cb = Calendar.getInstance(); cb.time = b
        return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) && ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
    }
}
