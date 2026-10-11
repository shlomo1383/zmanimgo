package com.zmanimapp.app

import com.kosherjava.zmanim.hebrewcalendar.HebrewDateFormatter
import com.kosherjava.zmanim.hebrewcalendar.JewishCalendar
import java.util.Calendar
import java.util.Date

data class HebrewDateInfo(
    val hebrewText: String,
    val omerDay: Int?
)

object HebrewDateHelper {

    private val formatter = HebrewDateFormatter().apply {
        isHebrewFormat = true
    }

    fun getInfo(date: Date): HebrewDateInfo {
        val calendar = Calendar.getInstance()
        calendar.time = date
        val jewishCalendar = JewishCalendar(calendar)

        val hebrewText = formatter.format(jewishCalendar)
        val omer = jewishCalendar.dayOfOmer
        val omerDay = if (omer in 1..49) omer else null

        return HebrewDateInfo(hebrewText, omerDay)
    }
}
fun fetchParshaName(lat: Double, lng: Double, date: Date): String? {
    val calendar = Calendar.getInstance()
    calendar.time = date
    calendar.add(Calendar.DATE, 1) // Friday call -> look up the coming Shabbos
    val jewishCalendar = JewishCalendar(calendar)
    jewishCalendar.inIsrael = (lat in 29.0..33.5 && lng in 34.0..36.0)
    val parshaFormatter = HebrewDateFormatter().apply { isHebrewFormat = false }
    val parsha = parshaFormatter.formatParsha(jewishCalendar)
    return if (parsha.isNotBlank()) parsha else null
}
