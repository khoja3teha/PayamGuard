package ir.payamguard.sms.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object CalibratedDateFormatter {

    private val jalaliMonthsFa = arrayOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    private val jalaliMonthsEn = arrayOf(
        "Farvardin", "Ordibehesht", "Khordad", "Tir", "Mordad", "Shahrivar",
        "Mehr", "Aban", "Azar", "Dey", "Bahman", "Esfand"
    )

    data class JalaliDate(val year: Int, val month: Int, val day: Int)

    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): JalaliDate {
        val gDaysInMonth = intArrayOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        val jDaysInMonth = intArrayOf(31, 31, 31, 31, 31, 31, 30, 30, 30, 30, 30, 29)
        var gy2 = gy - 1600
        var gm2 = gm - 1
        var gd2 = gd - 1
        var gDayNo = 365 * gy2 + (gy2 + 3) / 4 - (gy2 + 99) / 100 + (gy2 + 399) / 400
        for (i in 0 until gm2) gDayNo += gDaysInMonth[i]
        if (gm2 > 1 && ((gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0))) gDayNo++
        gDayNo += gd2

        var jDayNo = gDayNo - 79
        val jNp = jDayNo / 12053
        jDayNo %= 12053
        var jy = 979 + 33 * jNp + 4 * (jDayNo / 1461)
        jDayNo %= 1461
        if (jDayNo >= 366) {
            jy += (jDayNo - 1) / 365
            jDayNo = (jDayNo - 1) % 365
        }
        var i = 0
        while (i < 11 && jDayNo >= jDaysInMonth[i]) {
            jDayNo -= jDaysInMonth[i]
            i++
        }
        return JalaliDate(jy, i + 1, jDayNo + 1)
    }

    fun dayBucketKey(timestamp: Long, calendarType: String, dayOffset: Int): Long {
        val shifted = timestamp + dayOffset * 86_400_000L
        return if (calendarType == "JALALI") {
            val cal = Calendar.getInstance().apply { timeInMillis = shifted }
            val j = gregorianToJalali(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
            (j.year * 10000L) + (j.month * 100L) + j.day
        } else {
            val cal = Calendar.getInstance().apply { timeInMillis = shifted }
            (cal.get(Calendar.YEAR) * 10000L) + ((cal.get(Calendar.MONTH) + 1) * 100L) + cal.get(Calendar.DAY_OF_MONTH)
        }
    }

    fun formatDayHeader(timestamp: Long, calendarType: String, dayOffset: Int, lang: String): String {
        val shifted = timestamp + dayOffset * 86_400_000L
        return if (calendarType == "JALALI") {
            val cal = Calendar.getInstance().apply { timeInMillis = shifted }
            val j = gregorianToJalali(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
            val mName = if (lang == "en") jalaliMonthsEn.getOrElse(j.month - 1) { "" } else jalaliMonthsFa.getOrElse(j.month - 1) { "" }
            "${j.day} $mName ${j.year}"
        } else {
            val sdf = SimpleDateFormat("EEE, MMM d, yyyy", if (lang == "en") Locale.ENGLISH else Locale.getDefault())
            sdf.format(Date(shifted))
        }
    }

    fun formatListTimestamp(timestamp: Long, calendarType: String, dayOffset: Int, lang: String): String {
        val shifted = timestamp + dayOffset * 86_400_000L
        val now = System.currentTimeMillis() + dayOffset * 86_400_000L
        val sameDay = dayBucketKey(timestamp, calendarType, dayOffset) == dayBucketKey(now, calendarType, 0)
        if (sameDay) {
            val sdf = SimpleDateFormat("HH:mm", Locale.US)
            return sdf.format(Date(shifted))
        }
        return if (calendarType == "JALALI") {
            val cal = Calendar.getInstance().apply { timeInMillis = shifted }
            val j = gregorianToJalali(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
            val mName = if (lang == "en") jalaliMonthsEn.getOrElse(j.month - 1) { "" } else jalaliMonthsFa.getOrElse(j.month - 1) { "" }
            "${j.day} $mName"
        } else {
            val sdf = SimpleDateFormat("MMM d", if (lang == "en") Locale.ENGLISH else Locale.getDefault())
            sdf.format(Date(shifted))
        }
    }

    fun formatFullDateTime(timestamp: Long, calendarType: String, dayOffset: Int, lang: String): String {
        val timePart = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(timestamp))
        val datePart = formatDayHeader(timestamp, calendarType, dayOffset, lang)
        return "$datePart • $timePart"
    }
}
