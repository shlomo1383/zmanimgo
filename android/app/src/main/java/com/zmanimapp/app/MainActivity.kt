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

class MainActivity : AppCompatActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(ScreenFit.wrap(newBase))
    }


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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main); ScreenFit.padForSystemBars(this)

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
        addDayArrows(); findViewById<View>(R.id.dateRow).setOnClickListener {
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

    private fun shiftDay(days: Int) {
        selectedDate = Calendar.getInstance().apply { time = selectedDate; add(Calendar.DAY_OF_MONTH, days) }.time
        followingToday = isSameDay(selectedDate, Date())
        loadZmanim()
    }

    private fun addDayArrows() {
        val row = findViewById<LinearLayout>(R.id.dateRow)
        row.removeViewAt(0) // the calendar icon, to make room
        row.layoutDirection = View.LAYOUT_DIRECTION_LTR
        row.setPadding(0, 0, 0, 0)
        fun arrow(icon: Int, label: String, days: Int) = ImageView(this).apply {
            setImageResource(icon)
            setColorFilter(color(R.color.zg_gold_text))
            setPadding(dp(4), dp(4), dp(4), dp(4))
            contentDescription = label
            setOnClickListener { shiftDay(days) }
            isFocusable = false
        }
        row.addView(arrow(R.drawable.ic_chevron_left, "Previous day", -1), 0, LinearLayout.LayoutParams(dp(28), dp(28)))
        row.addView(arrow(R.drawable.ic_chevron_right, "Next day", 1), LinearLayout.LayoutParams(dp(28), dp(28)))
    }

    private var downX = 0f
    private var downY = 0f
    private var swiping = false

    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        val dx = ev.x - downX
        val dy = ev.y - downY
        when (ev.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                swiping = false
            }
            android.view.MotionEvent.ACTION_MOVE ->
                if (!swiping && abs(dx) > dp(24) && abs(dx) > abs(dy) * 1.5f) {
                    swiping = true
                    // So the swipe doesn't also count as a tap on whatever is under it.
                    val cancel = android.view.MotionEvent.obtain(ev)
                    cancel.action = android.view.MotionEvent.ACTION_CANCEL
                    super.dispatchTouchEvent(cancel)
                    cancel.recycle()
                }
            android.view.MotionEvent.ACTION_UP ->
                if (swiping) {
                    swiping = false
                    if (abs(dx) > dp(50)) shiftDay(if (dx < 0) 1 else -1)
                    return true
                }
        }
        return if (swiping) true else super.dispatchTouchEvent(ev)
    }

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        val k = event.keyCode
        val sideways = k == android.view.KeyEvent.KEYCODE_DPAD_LEFT || k == android.view.KeyEvent.KEYCODE_DPAD_RIGHT
        if (sideways && (currentFocus?.id == R.id.dateRow || recyclerView.hasFocus())) {
            if (event.action == android.view.KeyEvent.ACTION_DOWN) {
                shiftDay(if (k == android.view.KeyEvent.KEYCODE_DPAD_LEFT) -1 else 1)
            }
            return true
        }
        return super.dispatchKeyEvent(event)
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
        recyclerView.postDelayed(prepareDatePopup, 400)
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

    /** A bare number is a postal code in many countries: try the phone's country, then the US. */
    private fun searchPostalCode(query: String) {
        Toast.makeText(this, "Searching...", Toast.LENGTH_SHORT).show()
        val code = query.substringBefore('-')
        val phone = getSystemService(TELEPHONY_SERVICE) as android.telephony.TelephonyManager
        val home = listOf(phone.networkCountryIso, phone.simCountryIso, Locale.getDefault().country)
            .firstOrNull { !it.isNullOrBlank() }?.lowercase(Locale.US) ?: "us"
        val countries = if (code.length == 5) listOf(home, "us").distinct() else listOf(home)
        Thread {
            var found: Pair<Double, Double>? = null
            for (country in countries) {
                found = lookUpPostalCode(code, country)
                if (found != null) break
            }
            val spot = found
            val name = spot?.let { reverseGeocode(it.first, it.second) }
            runOnUiThread {
                if (spot != null) onLocationResolved(spot.first, spot.second, name)
                else toast("Zip code not found. Check the internet, or add the country after a comma.")
            }
        }.start()
    }

    private fun lookUpPostalCode(code: String, country: String): Pair<Double, Double>? {
        try {
            val url = "https://nominatim.openstreetmap.org/search?postalcode=$code&countrycodes=$country&format=json&limit=1"
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.setRequestProperty("User-Agent", "ZmanimGoApp/1.0 (Android)")
            val arr = org.json.JSONArray(conn.inputStream.bufferedReader().use { it.readText() })
            if (arr.length() > 0) {
                val obj = arr.getJSONObject(0)
                return obj.getString("lat").toDouble() to obj.getString("lon").toDouble()
            }
        } catch (e: Exception) { }
        return try {
            val countryName = Locale("", country).getDisplayCountry(Locale.US)
            @Suppress("DEPRECATION")
            val result = Geocoder(this, Locale.US).getFromLocationName("$code, $countryName", 1)?.firstOrNull()
            result?.takeIf { it.countryCode.equals(country, true) }?.let { it.latitude to it.longitude }
        } catch (e: Exception) { null }
    }

    private fun searchCity(query: String) {
        if (query.matches(Regex("\\d{4,7}|\\d{5}-\\d{4}"))) {
            searchPostalCode(query)
            return
        }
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

    /** One square of the calendar. Days from the neighbouring months are shown faded and can't be picked. */
    private class CalDay(val label: String, val date: Date, val inMonth: Boolean)

    /** One month as the calendar shows it, always 42 squares (six weeks) so the pop-up never changes size. */
    private class CalendarMonth(val title: String, val days: List<CalDay>)

    private fun buildHebrewDatePicker(): DatePopup {
        val formatter = com.kosherjava.zmanim.hebrewcalendar.HebrewDateFormatter().apply { isHebrewFormat = true }
        val view = com.kosherjava.zmanim.hebrewcalendar.JewishDate()
        view.setDate(Calendar.getInstance().apply { time = selectedDate })
        view.setJewishDate(view.jewishYear, view.jewishMonth, 1)

        val month = {
            val day = com.kosherjava.zmanim.hebrewcalendar.JewishDate()
            day.setJewishDate(view.jewishYear, view.jewishMonth, 1)
            repeat(day.gregorianCalendar.get(Calendar.DAY_OF_WEEK) - 1) { day.back() }
            val days = mutableListOf<CalDay>()
            repeat(42) {
                val inMonth = day.jewishMonth == view.jewishMonth && day.jewishYear == view.jewishYear
                days.add(CalDay(formatter.formatHebrewNumber(day.jewishDayOfMonth), day.gregorianCalendar.time, inMonth))
                day.forward(Calendar.DATE, 1)
            }
            CalendarMonth(formatter.formatMonth(view) + " " + formatter.formatHebrewNumber(view.jewishYear), days)
        }
        val move = { step: Int ->
            if (step > 0) {
                val length = view.daysInJewishMonth
                for (i in 0 until length) view.forward(Calendar.DATE, 1)
            } else {
                view.back()
            }
            view.setJewishDate(view.jewishYear, view.jewishMonth, 1)
        }
        val weekdays = listOf("\u05D0\u05F3", "\u05D1\u05F3", "\u05D2\u05F3", "\u05D3\u05F3", "\u05D4\u05F3", "\u05D5\u05F3", "\u05E9\u05F3")
        return buildCalendar(true, weekdays, HebrewDateHelper.getInfo(selectedDate).hebrewText, month, move)
    }

    private fun buildCustomDatePicker(): DatePopup {
        val view = Calendar.getInstance()
        view.time = selectedDate
        view.set(Calendar.DAY_OF_MONTH, 1)

        val month = {
            val day = view.clone() as Calendar
            day.add(Calendar.DAY_OF_MONTH, -(day.get(Calendar.DAY_OF_WEEK) - 1))
            val days = mutableListOf<CalDay>()
            repeat(42) {
                val inMonth = day.get(Calendar.MONTH) == view.get(Calendar.MONTH)
                days.add(CalDay(day.get(Calendar.DAY_OF_MONTH).toString(), day.time, inMonth))
                day.add(Calendar.DAY_OF_MONTH, 1)
            }
            CalendarMonth(SimpleDateFormat("MMMM yyyy", Locale.US).format(view.time), days)
        }
        val move = { step: Int -> view.add(Calendar.MONTH, step) }
        val selected = SimpleDateFormat("EEE, MMM d, yyyy", Locale.US).format(selectedDate)
        return buildCalendar(false, listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa"), selected, month, move)
    }

    private fun calendarText(value: String, size: Float, textColor: Int): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(textColor)
            gravity = Gravity.CENTER
        }

    private fun oval(fillColor: Int, strokeColor: Int? = null): GradientDrawable {
        val d = GradientDrawable()
        d.shape = GradientDrawable.OVAL
        d.setColor(fillColor)
        if (strokeColor != null) d.setStroke(dp(1), strokeColor)
        return d
    }

    private fun buildCalendar(
        rtl: Boolean,
        weekdays: List<String>,
        selectedText: String,
        month: () -> CalendarMonth,
        move: (Int) -> Unit
    ): DatePopup {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.background = roundRect(color(R.color.zg_card), 14, color(R.color.zg_border), 1)
        root.setPadding(dp(6), dp(10), dp(6), dp(8))

        fun arrow(icon: Int, description: String) = ImageButton(this).apply {
            setImageResource(icon)
            setColorFilter(color(R.color.zg_primary))
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(7), dp(7), dp(7), dp(7))
            background = oval(color(R.color.zg_secondary))
            foreground = ContextCompat.getDrawable(this@MainActivity, R.drawable.focus_outline_circle)
            contentDescription = description
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
        }

        // Hebrew months run right to left, so there the left arrow goes forward.
        val left = arrow(R.drawable.ic_chevron_left, if (rtl) "Next month" else "Previous month")
        val right = arrow(R.drawable.ic_chevron_right, if (rtl) "Previous month" else "Next month")

        val titles = LinearLayout(this)
        titles.orientation = LinearLayout.VERTICAL
        titles.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        val monthTitle = calendarText("", 15f, color(R.color.zg_primary))
        monthTitle.setTypeface(monthTitle.typeface, android.graphics.Typeface.BOLD)
        titles.addView(monthTitle)
        titles.addView(calendarText(selectedText, 11f, color(R.color.zg_muted_foreground)))

        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.addView(left)
        bar.addView(titles)
        bar.addView(right)
        root.addView(bar)

        val divider = View(this)
        divider.setBackgroundColor(color(R.color.zg_border))
        root.addView(divider, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
            .apply { setMargins(dp(2), dp(8), dp(2), dp(4)) })

        val grid = LinearLayout(this)
        grid.orientation = LinearLayout.VERTICAL
        root.addView(grid)

        val dialog = DatePopup(this, root)

        fun weekRow() = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }

        fun render() {
            val shown = month()
            monthTitle.text = shown.title
            grid.removeAllViews()

            val header = weekRow()
            for (name in weekdays) {
                header.addView(
                    calendarText(name, 11f, color(R.color.zg_gold_text)),
                    LinearLayout.LayoutParams(0, dp(20), 1f)
                )
            }
            grid.addView(header)

            val today = Date()
            val weeks = (shown.days.size + 6) / 7
            for (week in 0 until weeks) {
                val row = weekRow()
                for (column in 0 until 7) {
                    val slot = FrameLayout(this)
                    val day = shown.days.getOrNull(week * 7 + column)
                    if (day != null) {
                        val date = day.date
                        val circle = calendarText(day.label, 12f, color(R.color.zg_foreground))
                        if (!day.inMonth) {
                            circle.setTextColor(color(R.color.zg_faded))
                            slot.addView(circle, FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER))
                        } else {
                        if (isSameDay(date, selectedDate)) {
                            circle.background = oval(color(R.color.zg_primary))
                            circle.setTextColor(color(R.color.zg_white))
                            circle.tag = "selected"
                        } else if (isSameDay(date, today)) {
                            circle.background = oval(Color.TRANSPARENT, color(R.color.zg_primary))
                            circle.setTextColor(color(R.color.zg_primary))
                        }
                        circle.isClickable = true
                        circle.isFocusable = true
                        circle.foreground = ContextCompat.getDrawable(this, R.drawable.focus_outline_circle)
                        circle.setOnClickListener {
                            selectedDate = date
                            followingToday = isSameDay(date, Date())
                            loadZmanim()
                            dialog.dismiss()
                        }
                        slot.addView(circle, FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER))
                        }
                    }
                    row.addView(slot, LinearLayout.LayoutParams(0, dp(30), 1f))
                }
                grid.addView(row)
            }
        }

        left.setOnClickListener { move(if (rtl) 1 else -1); render() }
        right.setOnClickListener { move(if (rtl) -1 else 1); render() }

        render()
        return dialog
    }

    private fun loadZmanim() {
        val lat = currentLat ?: return
        val lng = currentLng ?: return

        val dateFmt = SimpleDateFormat("EEE, MMM d, yyyy", Locale.US)
        dateText.text = SimpleDateFormat(if (Calendar.getInstance().apply { time = selectedDate }.get(Calendar.YEAR) == Calendar.getInstance().get(Calendar.YEAR)) "EEE, MMM d" else "MMM d, yyyy", Locale.US).format(selectedDate)

        val hebrewInfo = HebrewDateHelper.getInfo(selectedDate)
        hebrewDateText.text = hebrewInfo.hebrewText

        val settings = SettingsManager.load(this)
        val times = ZmanimCalculator.calculate(lat, lng, selectedDate, customDegrees = settings.customDegrees)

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
                if (parsha != null && fetchDate == selectedDate) {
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
                    label = ZmanimConfig.labelFor(config.key, settings.customDegrees),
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
