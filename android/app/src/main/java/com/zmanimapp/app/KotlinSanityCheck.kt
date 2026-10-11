package com.zmanimapp.app

import com.kosherjava.zmanim.ComplexZmanimCalendar
import com.kosherjava.zmanim.util.GeoLocation

object KotlinSanityCheck {
    fun testCalc(): String {
        val geo = GeoLocation("Test", 40.7128, -74.0060, 0.0, java.util.TimeZone.getTimeZone("America/New_York"))
        val calendar = ComplexZmanimCalendar(geo)
        return "sunrise=" + calendar.sunrise
    }
}
