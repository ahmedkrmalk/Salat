package com.salatiplus.app.prayer

import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.*

data class PrayerTimes(val fajr:String, val sunrise:String, val dhuhr:String, val asr:String, val maghrib:String, val isha:String)

enum class CalculationMethod(val fajrAngle: Double, val ishaAngle: Double?) {
    EGYPT(19.5, 17.5), MUSLIM_WORLD_LEAGUE(18.0, 17.0), UMM_AL_QURA(18.5, null), KARACHI(18.0, 18.0)
}

object PrayerTimesCalculator {
    fun calculate(date: LocalDate, latitude: Double, longitude: Double,
                  method: CalculationMethod = CalculationMethod.EGYPT, hanafiAsr: Boolean = false,
                  zoneId: ZoneId = ZoneId.systemDefault()): PrayerTimes {
        val day = date.dayOfYear.toDouble()
        val gamma = 2.0 * Math.PI / 365.0 * (day - 1.0)
        val eq = 229.18 * (0.000075 + 0.001868*cos(gamma) - 0.032077*sin(gamma) - 0.014615*cos(2*gamma) - 0.040849*sin(2*gamma))
        val decl = 0.006918 - 0.399912*cos(gamma) + 0.070257*sin(gamma) - 0.006758*cos(2*gamma) + 0.000907*sin(2*gamma) - 0.002697*cos(3*gamma) + 0.00148*sin(3*gamma)
        val tz = zoneId.rules.getOffset(date.atTime(12,0)).totalSeconds / 3600.0
        val noon = 12.0 + tz - longitude/15.0 - eq/60.0
        val lat = Math.toRadians(latitude.coerceIn(-89.8, 89.8))
        fun angleHour(angle: Double): Double {
            val c = (sin(Math.toRadians(angle)) - sin(lat)*sin(decl)) / (cos(lat)*cos(decl))
            return Math.toDegrees(acos(c.coerceIn(-1.0,1.0))) / 15.0
        }
        fun fmt(hours: Double): String {
            val mins = ((hours * 60).roundToInt() + 2880) % 1440
            return "%02d:%02d".format(mins/60, mins%60)
        }
        val sunrise = noon - angleHour(-0.833)
        val sunset = noon + angleHour(-0.833)
        val fajr = noon - angleHour(-method.fajrAngle)
        val isha = if (method.ishaAngle == null) sunset + 1.5 else noon + angleHour(-method.ishaAngle)
        val factor = if (hanafiAsr) 2.0 else 1.0
        val asrAltitude = Math.toDegrees(atan(1.0 / (factor + tan(abs(lat - decl)))))
        val asr = noon + angleHour(asrAltitude)
        return PrayerTimes(fmt(fajr), fmt(sunrise), fmt(noon), fmt(asr), fmt(sunset), fmt(isha))
    }
}
