package com.ven.app.util

import com.ven.app.R
import com.ven.app.core.localization.AppStrings
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.TimeZone

/**
 * Utilitas pemformat tanggal untuk aplikasi VEN.
 * Seluruh tampilan tanggal/jam menggunakan zona waktu lokal perangkat ([ZoneId.systemDefault])
 * dan format 24 jam (`HH:mm`) tanpa AM/PM atau zona waktu hardcoded.
 */
object DateFormatter {

    private val utcDatePatterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSSSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
    )

    private val offsetDatePatterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSSSSXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mmXXX",
    )

    private val localDatePatterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd",
    )

    /**
     * Memformat tanggal menjadi format "Sat, 26 September 2026".
     */
    fun formatRequestMeetingDate(date: LocalDate): String {
        return date.format(DateTimeFormatter.ofPattern("EEE, d MMMM yyyy", AppStrings.locale()))
    }

    /**
     * Memformat YearMonth menjadi format "September 2026".
     */
    fun formatMonthYear(yearMonth: YearMonth): String {
        return yearMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", AppStrings.locale()))
    }

    /**
     * Mengubah format tanggal ISO / SQL datetime menjadi format waktu relatif
     * (mis. "Just now", "2 hours ago", "1 day ago", "3 days ago").
     */
    fun formatRelativeTime(dateString: String?, nowMillis: Long = System.currentTimeMillis()): String {
        if (dateString.isNullOrBlank()) return localized(R.string.time_just_now)

        val parsedMillis = parseIsoToMillis(dateString) ?: return dateString

        val diffMillis = nowMillis - parsedMillis
        if (diffMillis <= 0) return localized(R.string.time_just_now)

        val seconds = diffMillis / 1000
        val minutes = seconds / 60
        val hours = minutes / 60
        val days = hours / 24
        val weeks = days / 7
        val months = days / 30
        val years = days / 365

        return when {
            seconds < 60 -> localized(R.string.time_just_now)
            minutes < 60 -> if (minutes == 1L) {
                localized(R.string.time_minute_ago)
            } else {
                localized(R.string.time_minutes_ago, minutes)
            }
            hours < 24 -> if (hours == 1L) {
                localized(R.string.time_hour_ago)
            } else {
                localized(R.string.time_hours_ago, hours)
            }
            days < 7 -> if (days == 1L) {
                localized(R.string.time_day_ago)
            } else {
                localized(R.string.time_days_ago, days)
            }
            weeks < 4 -> if (weeks == 1L) {
                localized(R.string.time_week_ago)
            } else {
                localized(R.string.time_weeks_ago, weeks)
            }
            months < 12 -> if (months == 1L) {
                localized(R.string.time_month_ago)
            } else {
                localized(R.string.time_months_ago, months)
            }
            else -> if (years == 1L) {
                localized(R.string.time_year_ago)
            } else {
                localized(R.string.time_years_ago, years)
            }
        }
    }

    private fun localized(resId: Int, vararg args: Any): String {
        val value = AppStrings.get(resId, *args)
        if (value.isNotBlank()) return value

        val fallback = when (resId) {
            R.string.time_just_now -> "Just now"
            R.string.time_minute_ago -> "1 minute ago"
            R.string.time_minutes_ago -> "%d minutes ago"
            R.string.time_hour_ago -> "1 hour ago"
            R.string.time_hours_ago -> "%d hours ago"
            R.string.time_day_ago -> "1 day ago"
            R.string.time_days_ago -> "%d days ago"
            R.string.time_week_ago -> "1 week ago"
            R.string.time_weeks_ago -> "%d weeks ago"
            R.string.time_month_ago -> "1 month ago"
            R.string.time_months_ago -> "%d months ago"
            R.string.time_year_ago -> "1 year ago"
            R.string.time_years_ago -> "%d years ago"
            else -> ""
        }

        return if (args.isEmpty()) fallback else String.format(Locale.ENGLISH, fallback, *args)
    }

    /**
     * Mem-parsing string tanggal ISO-8601 (dengan offset seperti `+07:00` atau `Z`)
     * maupun SQL datetime lokal menjadi epoch millis.
     */
    fun parseIsoToMillis(dateString: String?): Long? {
        if (dateString.isNullOrBlank()) return null
        val trimmed = dateString.trim()

        runCatching { return OffsetDateTime.parse(trimmed).toInstant().toEpochMilli() }
        runCatching { return Instant.parse(trimmed).toEpochMilli() }

        if (trimmed.endsWith("Z", ignoreCase = true)) {
            for (pattern in utcDatePatterns) {
                try {
                    val sdf = SimpleDateFormat(pattern, Locale.ENGLISH).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }
                    val date = sdf.parse(trimmed)
                    if (date != null) return date.time
                } catch (_: Exception) {
                }
            }
        }

        for (pattern in offsetDatePatterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.ENGLISH)
                val date = sdf.parse(trimmed)
                if (date != null) return date.time
            } catch (_: Exception) {
            }
        }

        for (pattern in localDatePatterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.getDefault())
                val date = sdf.parse(trimmed)
                if (date != null) return date.time
            } catch (_: Exception) {
            }
        }
        return null
    }

    /**
     * Mengecek apakah string tanggal/waktu yang diberikan sudah lewat dari waktu saat ini.
     */
    fun isPastDateTime(dateString: String?): Boolean {
        val millis = parseIsoToMillis(dateString) ?: return false
        return millis < System.currentTimeMillis()
    }

    /**
     * Mengecek apakah sesi ruang privat sudah melewati batas kadaluarsa 00:00 di akhir hari jadwal.
     */
    fun isExpiredAtMidnight(
        waktu: String?,
        kadaluarsaPada: String? = null,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean {
        val explicitExpiry = parseIsoToMillis(kadaluarsaPada)
        if (explicitExpiry != null) {
            return nowMillis > explicitExpiry
        }
        val waktuMillis = parseIsoToMillis(waktu) ?: return false
        val cal = java.util.Calendar.getInstance().apply {
            timeInMillis = waktuMillis
            set(java.util.Calendar.HOUR_OF_DAY, 23)
            set(java.util.Calendar.MINUTE, 59)
            set(java.util.Calendar.SECOND, 59)
            set(java.util.Calendar.MILLISECOND, 999)
        }
        return nowMillis > cal.timeInMillis
    }

    /**
     * Mengecek apakah jadwal jatuh hari ini atau besok (H-1) dan belum kadaluarsa.
     */
    fun isReminderDue(
        waktu: String?,
        kadaluarsaPada: String? = null,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean {
        if (isExpiredAtMidnight(waktu, kadaluarsaPada, nowMillis)) return false
        val waktuMillis = parseIsoToMillis(waktu) ?: return false
        val nowCal = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
        val targetCal = java.util.Calendar.getInstance().apply { timeInMillis = waktuMillis }
        val dayDiff = ((targetCal.timeInMillis - nowCal.timeInMillis) / (24L * 60 * 60 * 1000))
        val sameDay = nowCal.get(java.util.Calendar.YEAR) == targetCal.get(java.util.Calendar.YEAR) &&
            nowCal.get(java.util.Calendar.DAY_OF_YEAR) == targetCal.get(java.util.Calendar.DAY_OF_YEAR)
        val tomorrowCal = (nowCal.clone() as java.util.Calendar).apply { add(java.util.Calendar.DAY_OF_YEAR, 1) }
        val isTomorrow = tomorrowCal.get(java.util.Calendar.YEAR) == targetCal.get(java.util.Calendar.YEAR) &&
            tomorrowCal.get(java.util.Calendar.DAY_OF_YEAR) == targetCal.get(java.util.Calendar.DAY_OF_YEAR)
        return sameDay || isTomorrow || dayDiff == 0L
    }

    /**
     * Memformat string waktu ke format tanggal ringkas lokal (mis. "24 Sep 2026").
     */
    fun formatScheduleDate(
        dateString: String?,
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = AppStrings.locale(),
    ): String {
        val millis = parseIsoToMillis(dateString) ?: return dateString.orEmpty()
        val zdt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(millis), zoneId)
        return zdt.format(DateTimeFormatter.ofPattern("d MMM yyyy", locale))
    }

    /**
     * Memformat string waktu ke format jam 24 jam lokal (mis. "14:00").
     */
    fun formatScheduleTime(
        dateString: String?,
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = AppStrings.locale(),
    ): String {
        val millis = parseIsoToMillis(dateString) ?: return dateString.orEmpty()
        val zdt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(millis), zoneId)
        return zdt.format(DateTimeFormatter.ofPattern("HH:mm", locale))
    }

    /**
     * Memformat string waktu ke format tanggal + jam 24 jam ringkas lokal (mis. "24 Sep 2026 · 14:00").
     */
    fun formatScheduleDateTime(
        dateString: String?,
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = AppStrings.locale(),
    ): String {
        val millis = parseIsoToMillis(dateString) ?: return dateString.orEmpty()
        val zdt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(millis), zoneId)
        return zdt.format(DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", locale))
    }

    /**
     * Memformat string waktu ke format lengkap 24 jam lokal (mis. "Thursday, 24 September 2026, 14:00").
     */
    fun formatScheduleFull(
        dateString: String?,
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = AppStrings.locale(),
    ): String {
        val millis = parseIsoToMillis(dateString) ?: return dateString.orEmpty()
        val zdt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(millis), zoneId)
        return zdt.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy, HH:mm", locale))
    }
}
