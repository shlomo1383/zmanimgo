package com.zmanimapp.app

import com.kosherjava.zmanim.ComplexZmanimCalendar
import com.kosherjava.zmanim.util.GeoLocation
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

object ZmanimCalculator {

    @JvmOverloads
    fun calculate(
        lat: Double,
        lng: Double,
        date: Date,
        timeZone: TimeZone = TimeZone.getDefault(),
        customDegrees: Map<String, Double> = emptyMap()
    ): Map<String, Date?> {
        val geo = GeoLocation("", lat, lng, 0.0, timeZone)
        val cal = ComplexZmanimCalendar(geo)
        val calendar = Calendar.getInstance(timeZone)
        calendar.time = date
        cal.calendar = calendar

        val times = linkedMapOf<String, Date?>(
            "alosBaalHatanya" to cal.alosBaalHatanya,
            "alotHaShachar" to cal.alosHashachar,
            "misheyakirMachmir" to cal.misheyakir11Point5Degrees,
            "misheyakir" to cal.misheyakir10Point2Degrees,
            "sunrise" to cal.sunrise,
            "sofZmanShmaBaalHatanya" to cal.sofZmanShmaBaalHatanya,
            "sofZmanShmaMGA" to cal.sofZmanShmaMGA,
            "sofZmanShma" to cal.sofZmanShmaGRA,
            "sofZmanTfilaBaalHatanya" to cal.sofZmanTfilaBaalHatanya,
            "sofZmanTfillaMGA" to cal.sofZmanTfilaMGA,
            "sofZmanTfilla" to cal.sofZmanTfilaGRA,
            "chatzot" to cal.chatzos,
            "chatzotNight" to cal.solarMidnight,
            "minchaGedolaBaalHatanya" to cal.minchaGedolaBaalHatanya,
            "minchaGedola" to cal.minchaGedola,
            "minchaKetanaBaalHatanya" to cal.minchaKetanaBaalHatanya,
            "minchaKetana" to cal.minchaKetana,
            "plagHaminchaBaalHatanya" to cal.plagHaminchaBaalHatanya,
            "plagHaMincha" to cal.plagHamincha,
            "candleLighting" to if (isCandleDay(calendar)) cal.candleLighting else null,
            "sunset" to cal.sunset,
            "tzeit85deg" to cal.tzaisGeonim8Point5Degrees,
            "tzaisBaalHatanya" to cal.tzaisBaalHatanya,
            "tzeit7083deg" to cal.tzaisGeonim7Point083Degrees,
            "tzeit72min" to cal.tzais72
        )

        // The user's own degrees replace the usual ones. 90 degrees is the horizon.
        for ((key, degrees) in customDegrees) {
            if (key !in times) continue
            times[key] = if (key.startsWith("tz")) cal.getSunsetOffsetByDegrees(90 + degrees)
                else cal.getSunriseOffsetByDegrees(90 + degrees)
        }

        // Bein Hashmashos: midpoint of Sunset -> Tzais (Baal HaTanya), same
        // approach as the web app - a transparent default, not a psak.
        val sunset = times["sunset"]
        val tzaisBHT = times["tzaisBaalHatanya"]
        times["beinHaShmashos"] = if (sunset != null && tzaisBHT != null) {
            Date((sunset.time + tzaisBHT.time) / 2)
        } else null

        return times
    }

    /** Friday, or a weekday Erev Yom Tov. */
    private fun isCandleDay(day: Calendar): Boolean {
        val weekday = day.get(Calendar.DAY_OF_WEEK)
        if (weekday == Calendar.FRIDAY) return true
        if (weekday == Calendar.SATURDAY) return false
        val jewish = com.kosherjava.zmanim.hebrewcalendar.JewishCalendar(day)
        return jewish.isErevYomTov && !jewish.isYomTovAssurBemelacha
    }
}