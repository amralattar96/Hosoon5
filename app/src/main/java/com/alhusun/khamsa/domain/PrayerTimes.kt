package com.alhusun.khamsa.domain

import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

/** Offline prayer time calculation (standard astronomical method). */
enum class PrayerMethod(val label: String, val fajrAngle: Double, val ishaAngle: Double?, val ishaMinutes: Int = 0) {
    EGYPT("الهيئة المصرية العامة للمساحة", 19.5, 17.5),
    MWL("رابطة العالم الإسلامي", 18.0, 17.0),
    UMM_AL_QURA("أم القرى (مكة المكرمة)", 18.5, null, 90),
    KARACHI("جامعة العلوم الإسلامية بكراتشي", 18.0, 18.0),
    ISNA("الجمعية الإسلامية لأمريكا الشمالية", 15.0, 15.0),
    DUBAI("دبي", 18.2, 18.2),
    KUWAIT("الكويت", 18.0, 17.5),
    QATAR("قطر", 18.0, null, 90),
    TURKEY("رئاسة الشؤون الدينية التركية", 18.0, 17.0),
    ALGERIA("الجزائر", 18.0, 17.0),
    MOROCCO("المغرب", 19.0, 17.0);

    companion object {
        fun of(name: String) = entries.firstOrNull { it.name == name } ?: EGYPT
    }
}

val PRAYER_NAMES = listOf("الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء")

data class City(val name: String, val lat: Double, val lng: Double, val method: PrayerMethod)

val CITIES = listOf(
    City("مكة المكرمة", 21.4225, 39.8262, PrayerMethod.UMM_AL_QURA),
    City("المدينة المنورة", 24.4686, 39.6142, PrayerMethod.UMM_AL_QURA),
    City("الرياض", 24.7136, 46.6753, PrayerMethod.UMM_AL_QURA),
    City("جدة", 21.5433, 39.1728, PrayerMethod.UMM_AL_QURA),
    City("الدمام", 26.4207, 50.0888, PrayerMethod.UMM_AL_QURA),
    City("القاهرة", 30.0444, 31.2357, PrayerMethod.EGYPT),
    City("الإسكندرية", 31.2001, 29.9187, PrayerMethod.EGYPT),
    City("المنصورة", 31.0409, 31.3785, PrayerMethod.EGYPT),
    City("أسيوط", 27.1783, 31.1859, PrayerMethod.EGYPT),
    City("أسوان", 24.0889, 32.8998, PrayerMethod.EGYPT),
    City("دبي", 25.2048, 55.2708, PrayerMethod.DUBAI),
    City("أبوظبي", 24.4539, 54.3773, PrayerMethod.DUBAI),
    City("الدوحة", 25.2854, 51.5310, PrayerMethod.QATAR),
    City("الكويت", 29.3759, 47.9774, PrayerMethod.KUWAIT),
    City("المنامة", 26.2285, 50.5860, PrayerMethod.UMM_AL_QURA),
    City("مسقط", 23.5880, 58.3829, PrayerMethod.MWL),
    City("عمّان", 31.9454, 35.9284, PrayerMethod.MWL),
    City("القدس", 31.7683, 35.2137, PrayerMethod.MWL),
    City("غزة", 31.5017, 34.4668, PrayerMethod.EGYPT),
    City("دمشق", 33.5138, 36.2765, PrayerMethod.EGYPT),
    City("بيروت", 33.8938, 35.5018, PrayerMethod.MWL),
    City("بغداد", 33.3152, 44.3661, PrayerMethod.MWL),
    City("صنعاء", 15.3694, 44.1910, PrayerMethod.MWL),
    City("الخرطوم", 15.5007, 32.5599, PrayerMethod.EGYPT),
    City("طرابلس", 32.8872, 13.1913, PrayerMethod.EGYPT),
    City("تونس", 36.8065, 10.1815, PrayerMethod.MWL),
    City("الجزائر", 36.7538, 3.0588, PrayerMethod.ALGERIA),
    City("الرباط", 34.0209, -6.8416, PrayerMethod.MOROCCO),
    City("الدار البيضاء", 33.5731, -7.5898, PrayerMethod.MOROCCO),
    City("نواكشوط", 18.0735, -15.9582, PrayerMethod.MWL),
    City("إسطنبول", 41.0082, 28.9784, PrayerMethod.TURKEY),
    City("كراتشي", 24.8607, 67.0011, PrayerMethod.KARACHI),
    City("لاهور", 31.5204, 74.3587, PrayerMethod.KARACHI),
    City("جاكرتا", -6.2088, 106.8456, PrayerMethod.MWL),
    City("كوالالمبور", 3.1390, 101.6869, PrayerMethod.MWL),
    City("داكا", 23.8103, 90.4125, PrayerMethod.KARACHI),
    City("لندن", 51.5074, -0.1278, PrayerMethod.MWL),
    City("باريس", 48.8566, 2.3522, PrayerMethod.MWL),
    City("برلين", 52.5200, 13.4050, PrayerMethod.MWL),
    City("نيويورك", 40.7128, -74.0060, PrayerMethod.ISNA),
    City("تورونتو", 43.6532, -79.3832, PrayerMethod.ISNA),
)

object PrayerTimes {
    /**
     * Prayer times for a date as minutes after local midnight:
     * [Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha]. Returns null at extreme latitudes where the sun
     * does not reach the needed angle.
     */
    fun compute(date: LocalDate, lat: Double, lng: Double, method: PrayerMethod, asrHanafi: Boolean = false, zone: ZoneId = ZoneId.systemDefault()): IntArray? {
        val tz = zone.rules.getOffset(date.atTime(12, 0)).totalSeconds / 3600.0
        val jd = julian(date) - lng / (15 * 24.0)
        val (decl, eqt) = sunPosition(jd + 0.5)
        val noon = 12 - eqt
        fun hourAngle(angle: Double): Double? {
            val v = (-sinD(angle) - sinD(decl) * sinD(lat)) / (cosD(decl) * cosD(lat))
            if (v < -1 || v > 1) return null
            return arccosD(v) / 15.0
        }
        val sunAngle = 0.833
        val sunrise = hourAngle(sunAngle)?.let { noon - it } ?: return null
        val sunset = hourAngle(sunAngle)?.let { noon + it } ?: return null
        val fajr = hourAngle(method.fajrAngle)?.let { noon - it } ?: return null
        val asrFactor = if (asrHanafi) 2.0 else 1.0
        val asrAngle = -arccotD(asrFactor + tanD(abs(lat - decl)))
        val asr = hourAngle(asrAngle)?.let { noon + it } ?: return null
        val isha = if (method.ishaAngle != null) hourAngle(method.ishaAngle)?.let { noon + it } ?: return null
        else sunset + method.ishaMinutes / 60.0
        val dhuhr = noon + 1.0 / 60 // a minute after zenith
        return doubleArrayOf(fajr, sunrise, dhuhr, asr, sunset, isha).map { t ->
            val local = t + tz - lng / 15.0
            Math.floorMod(Math.round(local * 60).toInt(), 24 * 60)
        }.toIntArray()
    }

    private fun julian(date: LocalDate): Double {
        var y = date.year
        var m = date.monthValue
        val d = date.dayOfMonth
        if (m <= 2) { y -= 1; m += 12 }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + d + b - 1524.5
    }

    private fun sunPosition(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sinD(g) + 0.020 * sinD(2 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = arctan2D(cosD(e) * sinD(l), cosD(l)) / 15.0
        val eqt = q / 15.0 - fixHour(ra)
        val decl = arcsinD(sinD(e) * sinD(l))
        return decl to eqt
    }

    private fun dtr(d: Double) = d * Math.PI / 180.0
    private fun rtd(r: Double) = r * 180.0 / Math.PI
    private fun sinD(d: Double) = sin(dtr(d))
    private fun cosD(d: Double) = cos(dtr(d))
    private fun tanD(d: Double) = tan(dtr(d))
    private fun arcsinD(x: Double) = rtd(asin(x))
    private fun arccosD(x: Double) = rtd(acos(x))
    private fun arccotD(x: Double) = rtd(atan(1 / x))
    private fun arctan2D(y: Double, x: Double) = rtd(atan2(y, x))
    private fun fixAngle(a: Double) = a - 360.0 * floor(a / 360.0)
    private fun fixHour(a: Double) = a - 24.0 * floor(a / 24.0)
}
